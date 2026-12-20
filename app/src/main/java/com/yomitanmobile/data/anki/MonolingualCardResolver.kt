package com.yomitanmobile.data.anki

import com.yomitanmobile.data.settings.PreferenceKeys
import android.content.Context
import android.util.Log
import com.yomitanmobile.dataStore
import com.yomitanmobile.data.settings.LanguageSettings
import com.yomitanmobile.domain.model.AppLanguage
import com.yomitanmobile.domain.model.WordEntry
import com.yomitanmobile.domain.repository.DictionaryRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Rewrites card content for the monolingual (JP-JP) card engine.
 *
 * Sits between "what the search found" and "what gets written to Anki", so
 * both export paths — the detail screen's single card and the bulk JLPT deck
 * generator — produce the same thing, and neither has to know the setting
 * exists.
 *
 * The rules themselves are [MonolingualChain]'s, shared with the desktop
 * Kindle program; this class supplies the settings and the Room lookup.
 *
 * Everything else on the card (kanji meanings from KANJIDIC, part-of-speech
 * labels) has no Japanese source installed, so it is left untouched.
 */
@Singleton
class MonolingualCardResolver @Inject constructor(
    private val repository: DictionaryRepository,
    @ApplicationContext private val context: Context,
    private val languageSettings: LanguageSettings
) {

    data class Settings(
        val language: CardMeaningLanguage,
        /** Asked in this order; the first that has the word supplies it. */
        val dictionaryNames: List<String>,
        val selected: List<String>? = null
    ) {
        val isMonolingual: Boolean
            get() = language == CardMeaningLanguage.JAPANESE && dictionaryNames.isNotEmpty()
    }

    suspend fun readSettings(): Settings {
        val prefs = context.dataStore.data.first()
        prefs[PreferenceKeys.CARD_DICTIONARIES]?.let { raw ->
            val selected = MonolingualChain.parse(raw)
            val japanese = selected.filterNot(::isEnglishGloss)
            return Settings(if (japanese.isEmpty()) CardMeaningLanguage.ENGLISH else CardMeaningLanguage.JAPANESE,
                japanese, selected)
        }
        return Settings(
            language = CardMeaningLanguage.fromStorage(prefs[PreferenceKeys.CARD_MEANING_LANGUAGE]),
            dictionaryNames = prefs[PreferenceKeys.CARD_MONOLINGUAL_DICTIONARY]?.let(MonolingualChain::parse)
                ?: defaultDictionaries(repository.getImportedDictionaries().first())
        )
    }

    /** Convenience for the single-card export path. */
    suspend fun apply(entry: WordEntry): WordEntry = apply(listOf(entry)).firstOrNull()
        ?: error(when (context.resources.configuration.locales[0].language) {
            "pl" -> "Brak definicji w słownikach wybranych do fiszek."
            "ja" -> "カード用の辞書に定義がありません。"
            else -> "No definition in the selected card dictionaries."
        })

    /** Preserve positions for the converter, which must keep each original note paired with its result. */
    suspend fun applyKeepingPositions(entries: List<WordEntry>): List<WordEntry> = resolve(entries)

    suspend fun apply(entries: List<WordEntry>): List<WordEntry> =
        resolve(entries).filter { it.definitions.any(String::isNotBlank) }

    private suspend fun selectedMeanings(entries: List<WordEntry>, names: List<String>): List<WordEntry> {
        // Never use the merged screen text as a fallback, even for an English card.
        val clean = entries.map { it.copy(definitions = emptyList(), dictionarySummary = "", meaningSource = "") }
        val resolved = MonolingualChain.apply(clean, names, lookup = { name, expressions ->
            repository.getEntriesForExpressionsFromDictionary(expressions, name)
        })
        return resolved.mapIndexed { i, result ->
            if (isEnglishGloss(result.meaningSource)) entries[i].copy(
                definitions = result.definitions, dictionaryName = result.meaningSource,
                meaningSource = "", dictionarySummary = ""
            ) else result.copy(dictionaryName = result.meaningSource)
        }
    }

    /**
     * Applies the engine to a whole batch with ONE database round trip, which
     * is what makes this usable for a 2000-card JLPT deck.
     */
    private suspend fun resolve(entries: List<WordEntry>): List<WordEntry> {
        if (entries.isEmpty()) return entries
        val language = languageSettings.current
        if (!language.hasJapaneseFeatures) {
            return applyPreferredGlossFirst(entries, language)
        }
        val settings = readSettings()
        settings.selected?.let { return selectedMeanings(entries, it) }
        if (!settings.isMonolingual) return entries

        val resolved = MonolingualChain.apply(
            entries,
            settings.dictionaryNames,
            lookup = { name, expressions -> repository.getEntriesForExpressionsFromDictionary(expressions, name) },
            onFailure = { name, error -> Log.w(TAG, "Monolingual lookup in $name failed; trying the next one", error) }
        )
        val encyclopedias = settings.dictionaryNames.filter {
            it.contains("pixiv", ignoreCase = true) || it.contains("encyclopedia", ignoreCase = true)
        }
        if (encyclopedias.isEmpty()) return resolved
        val indices = resolved.indices.filter { resolved[it].meaningSource !in encyclopedias }
        val summaries = MonolingualChain.summaries(
            indices.map { entries[it] }, encyclopedias,
            lookup = { name, expressions -> repository.getEntriesForExpressionsFromDictionary(expressions, name) },
            onFailure = { name, error -> Log.w(TAG, "Summary lookup in $name failed", error) }
        )
        val result = resolved.toMutableList()
        indices.forEachIndexed { i, index -> result[index] = resolved[index].copy(dictionarySummary = summaries[i]) }
        return result
    }

    /**
     * Non-Japanese cards: the bilingual gloss if there is one, whatever
     * search found if there isn't.
     *
     * "Preferred" is the dictionary that is the point of the language —
     * kty-en-pl for English, kty-es-en for Spanish. Its monolingual
     * companion (kty-en-en, kty-es-es) is installed alongside it and search
     * returns whichever matched, so without this a card could come out with
     * both languages' definitions interleaved, or with the monolingual one
     * on top purely because of insertion order. Naming the preferred source
     * makes it deterministic: a word it covers gets a purely bilingual back,
     * and only a word it never reached falls through.
     *
     * The fallback is not an error path — for English it is the expected
     * outcome for rarer words, since kty-en-pl has ~79 000 headwords against
     * a much larger vocabulary, and a monolingual definition beats a blank
     * card. With no companion installed either, what the preferred
     * dictionary had stays untouched.
     */
    private suspend fun applyPreferredGlossFirst(
        entries: List<WordEntry>,
        language: AppLanguage
    ): List<WordEntry> {
        val preferredPrefix = language.preferredGlossDictionary ?: return entries
        val glossDictionary = runCatching { findGlossDictionary(preferredPrefix) }.getOrElse {
            Log.w(TAG, "Listing dictionaries failed; leaving definitions as found", it)
            return entries
        } ?: return entries

        val preferred = runCatching {
            repository.getEntriesForExpressionsFromDictionary(
                entries.map { it.expression.ifBlank { it.reading } },
                glossDictionary
            )
        }.getOrElse {
            Log.w(TAG, "Polish gloss lookup failed; keeping what search found", it)
            return entries
        }

        val byExpression = HashMap<String, List<String>>(preferred.size)
        for (row in preferred) {
            val definitions = row.definitions.filter { it.isNotBlank() }
            if (definitions.isEmpty()) continue
            byExpression.putIfAbsent(row.expression.trim(), definitions)
        }
        if (byExpression.isEmpty()) return entries

        return entries.map { entry ->
            val expression = entry.expression.ifBlank { entry.reading }.trim()
            val preferredDefinitions = byExpression[expression]
            if (preferredDefinitions == null) entry else entry.copy(definitions = preferredDefinitions)
        }
    }

    /**
     * The installed English-Polish dictionary, by index.json title.
     *
     * Matched on a prefix rather than an exact string so a re-release
     * ("kty-en-pl-2026") still resolves, and so a user who imported the zip
     * by hand instead of downloading it in-app gets the same behaviour.
     */
    private suspend fun findGlossDictionary(prefix: String): String? =
        repository.getImportedDictionaries().first()
            .map { it.name }
            .firstOrNull { it.trim().lowercase().startsWith(prefix) }

    companion object {
        fun isEnglishGloss(name: String): Boolean =
            name.startsWith("Jitendex", true) || name.startsWith("JMdict", true)

        private const val TAG = "MonolingualCard"

        // Match Kindle's default archives by index.json title, preferring cleaned editions.
        fun defaultDictionaries(installed: List<com.yomitanmobile.data.local.entity.DictionaryInfo>): List<String> {
            val names = installed.filter { it.enabled && it.language == "ja" }.map { it.name }
            return listOfNotNull(
                names.firstOrNull { it == "デジタル大辞泉" },
                names.firstOrNull { it == "旺文社国語辞典 第十一版 (clean)" }
                    ?: names.firstOrNull { it == "旺文社国語辞典 第十一版" },
                names.firstOrNull { it == "Encyclopedia Light (clean)" }
                    ?: names.firstOrNull { it.startsWith("Pixiv Light", ignoreCase = true) }
            )
        }

        fun parseDictionaryChain(raw: String?): List<String> = MonolingualChain.parse(raw)

        fun serializeDictionaryChain(names: List<String>): String = MonolingualChain.serialize(names)
    }
}
