package com.yomitanmobile.domain.usecase

import com.yomitanmobile.data.anki.MonolingualChain
import com.yomitanmobile.domain.model.DefinitionSource
import com.yomitanmobile.domain.model.WordEntry

/**
 * Picks which dictionary rows a search result or word screen shows its
 * definitions from, before [com.yomitanmobile.domain.model.MergedWordEntry.mergeEntries]
 * merges them. Without it every installed dictionary's text is shown at once,
 * the English gloss and the 国語辞典 article side by side.
 *
 * BILINGUAL: a monolingual row is dropped whenever a bilingual row has the
 * same written form. A word only a monolingual dictionary knows keeps its
 * row on the word screen (it may be the word that was opened), but in a
 * result LIST ([wholeList]) it is shown only when no bilingual dictionary
 * found anything: Pixiv's 724 000 titles otherwise fill the list under
 * 食べた with 食べたいふともも and 食べたものに名前が決まるシリーズ.
 *
 * MONOLINGUAL: where a monolingual dictionary has the word, the bilingual
 * rows give up their definitions and their examples' translations, and keep
 * everything else (parts of speech, frequency, pitch, the Japanese example
 * sentences) — those rows are where that data lives. A word no monolingual
 * dictionary has keeps its English, the same rule the card engine follows.
 * A monolingual row that is only a pointer or an article about something else
 * ([MonolingualChain]'s "lacks the word" rules) does not count as having it.
 *
 * Rows are merged by (written form, reading), and a 国語辞典 often writes the
 * reading differently or not at all, so a monolingual row whose written form
 * has exactly one bilingual reading takes that reading — otherwise it would
 * be a second result for the same word.
 */
object DefinitionDisplay {

    fun select(
        entries: List<WordEntry>,
        source: DefinitionSource,
        monolingualDictionaries: Collection<String>,
        /** True for a search result list, false for one word's rows. */
        wholeList: Boolean = false
    ): List<WordEntry> {
        if (entries.isEmpty() || monolingualDictionaries.isEmpty()) return entries
        val mono = monolingualDictionaries.toHashSet()
        fun isMono(e: WordEntry) = e.dictionaryName in mono
        fun written(e: WordEntry) = e.expression.ifBlank { e.reading }.trim()

        val bilingualReadings = HashMap<String, MutableSet<String>>()
        for (e in entries) if (!isMono(e)) {
            bilingualReadings.getOrPut(written(e)) { LinkedHashSet() }.add(e.reading.ifBlank { e.expression })
        }

        return when (source) {
            DefinitionSource.BILINGUAL ->
                if (wholeList && bilingualReadings.isNotEmpty()) entries.filter { !isMono(it) }
                else entries.filter { !isMono(it) || written(it) !in bilingualReadings }

            DefinitionSource.MONOLINGUAL -> {
                val aligned = entries.map { e ->
                    if (!isMono(e)) return@map e
                    val readings = bilingualReadings[written(e)] ?: return@map e
                    val own = e.reading.ifBlank { e.expression }
                    if (own in readings || readings.size != 1) e else e.copy(reading = readings.first())
                }
                val covered = aligned.filter { isMono(it) && hasRealDefinition(it) }
                    .mapTo(HashSet()) { pairKey(it) }
                aligned.map { e ->
                    if (isMono(e) || pairKey(e) !in covered) e
                    else e.copy(
                        definitions = emptyList(),
                        examples = e.examples.map { it.copy(en = "") },
                        exampleSentenceTranslation = ""
                    )
                }
            }
        }
    }

    private fun hasRealDefinition(e: WordEntry): Boolean {
        val definitions = e.definitions.filter { it.isNotBlank() }
        return definitions.isNotEmpty() &&
            !definitions.all(MonolingualChain::isSpellingPointer) &&
            !MonolingualChain.isWorkEntry(definitions) &&
            !MonolingualChain.isOffTopic(definitions)
    }

    private fun pairKey(e: WordEntry): Pair<String, String> =
        e.expression.ifBlank { e.reading } to e.reading.ifBlank { e.expression }
}
