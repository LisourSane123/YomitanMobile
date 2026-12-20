package com.yomitanmobile.data.anki

import android.content.Context
import com.yomitanmobile.data.settings.readCardStylePreferences
import com.yomitanmobile.dataStore
import com.yomitanmobile.domain.model.MergedWordEntry
import com.yomitanmobile.domain.repository.DictionaryRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Rewrites the cards another tool made — desktop Yomitan's Lapis notes, Kanji
 * Study's — as this app's cards, from the phone.
 *
 * AnkiDroid's provider cannot change a note's type, so a converted card is a
 * NEW note and the old one is deleted: its review history goes with it. That
 * is why only cards never studied are touched (every card of the note new,
 * none suspended); a studied card stays exactly as it is, on its own type.
 * The desktop program converts studied ones in place (`--convert-kanji-study`).
 *
 * The user picks the deck to convert FROM — another tool's cards live in a
 * deck of their own — and the new cards go to the app's usual deck. The
 * mined sentence comes along as the card's context sentence, the meaning
 * follows the card engine (JP-JP where set), and a word a note of ours
 * already holds is left alone rather than made twice.
 */
@Singleton
class ForeignNoteConverter @Inject constructor(
    private val ankiCardCreator: AnkiCardCreator,
    private val repository: DictionaryRepository,
    private val monolingualCardResolver: MonolingualCardResolver,
    private val ankiCollectionStore: AnkiCollectionStore,
    @ApplicationContext private val context: Context
) {

    enum class Status { READY, UNREADABLE, NOT_IN_DICTIONARY, ALREADY_OURS }

    data class Candidate(
        val noteId: Long,
        val modelName: String,
        val word: ForeignNoteFields.Word?,
        val status: Status,
        val entry: MergedWordEntry? = null
    )

    data class Plan(
        val deck: String,
        val candidates: List<Candidate>,
        /** Notes in the deck left alone because a card of theirs has been studied or is suspended. */
        val studied: Int
    ) {
        val ready get() = candidates.filter { it.status == Status.READY }
    }

    data class Result(val converted: Int, val failed: Int, val oldKept: Int)

    /** Which of the deck's notes would be converted, and why the others would not. Null: AnkiDroid unreadable. */
    suspend fun plan(deck: String): Plan? {
        val ours = ankiCardCreator.ourModelName()
        val base = "deck:\"${deck.replace("\"", "")}\" -\"note:$ours*\" -\"note:${ContextCard.MODEL_NAME}\""
        val all = ankiCardCreator.notesMatching(base) ?: return null
        // A note counts as unstudied only if NONE of its cards has been seen
        // or suspended: the provider's search matches notes through any card.
        val touched = ankiCardCreator.notesMatching("$base (-is:new OR is:suspended)")?.mapTo(HashSet()) { it.id }
            ?: return null
        val fresh = all.filter { it.id !in touched }
        val words = fresh.associate { it.id to ForeignNoteFields.read(it.fields) }

        val monolingual = monolingualCardResolver.readSettings().dictionaryNames.toSet()
        val spellings = words.values.filterNotNull().flatMap { listOf(it.expression) + it.otherSpellings }.distinct()
        val rows = spellings.chunked(400).flatMap { repository.getEntriesForExpressions(it) }
            .filter { it.dictionaryName !in monolingual && it.definitions.any { d -> d.isNotBlank() } }
            .groupBy { it.expression }

        val candidates = fresh.map { note ->
            val w = words[note.id] ?: return@map Candidate(note.id, note.modelName, null, Status.UNREADABLE)
            val found = (listOf(w.expression) + w.otherSpellings).firstNotNullOfOrNull { spelling ->
                val same = rows[spelling].orEmpty()
                same.filter { it.reading == w.reading }.ifEmpty { if (spelling == w.expression) same else emptyList() }.ifEmpty { null }
            } ?: return@map Candidate(note.id, note.modelName, w, Status.NOT_IN_DICTIONARY)
            val merged = MergedWordEntry.mergeEntries(found).first()
            if (hasOurNote(merged.primaryExpression, ours)) {
                Candidate(note.id, note.modelName, w, Status.ALREADY_OURS, merged)
            } else {
                Candidate(note.id, note.modelName, w, Status.READY, merged)
            }
        }
        return Plan(deck, candidates, all.size - fresh.size)
    }

    private suspend fun hasOurNote(word: String, ours: String): Boolean {
        val notes = ankiCardCreator.notesMatching("\"note:$ours*\" \"Front:*${word.replace("\"", "")}*\"") ?: return false
        return notes.any { ForeignNoteFields.plain(it.fields["Front"].orEmpty()) == word }
    }

    /**
     * Writes a new card for each ready candidate and deletes its old note only
     * once the new one is in. An old note AnkiDroid refuses to delete is tagged
     * [OLD_TAG] instead, so it can be found and removed by hand.
     */
    suspend fun convert(
        plan: Plan,
        targetDeck: String,
        onProgress: suspend (done: Int, total: Int, word: String) -> Unit = { _, _, _ -> }
    ): Result {
        val ready = plan.ready
        val prepared = monolingualCardResolver.applyKeepingPositions(ready.map { c ->
            val entry = c.entry!!.toWordEntry()
            val sentence = c.word?.sentence.orEmpty()
            if (sentence.isBlank()) entry else entry.copy(exampleSentence = sentence, exampleSentenceTranslation = "")
        })
        val stored = readCardStylePreferences(context.dataStore.data.first())
        var converted = 0
        var failed = 0
        var oldKept = 0
        val written = ArrayList<String>()
        ready.zip(prepared).forEachIndexed { i, (c, entry) ->
            onProgress(i, ready.size, entry.expression)
            if (entry.definitions.none(String::isNotBlank)) {
                failed++
                return@forEachIndexed
            }
            // The mined sentence belongs on the front, as on a card mined in the app.
            val style = if (c.word?.sentence.isNullOrBlank()) stored else stored.copy(showFrontContextSentence = true)
            val added = ankiCardCreator.exportBatchToAnki(
                entries = listOf(entry),
                deckName = targetDeck,
                stylePrefs = style,
                kanjiProvider = { kanji -> repository.getKanjis(kanji) },
                tags = setOf("yomitan-mobile", CONVERTED_TAG),
                audioWanted = true
            ).getOrNull()?.added ?: 0
            if (added == 0) {
                failed++
                return@forEachIndexed
            }
            converted++
            written += listOf(entry.expression, entry.reading).filter { it.isNotBlank() }
            if (!ankiCardCreator.deleteNote(c.noteId)) {
                oldKept++
                ankiCardCreator.addTagsToNote(c.noteId, setOf(OLD_TAG))
            }
        }
        onProgress(ready.size, ready.size, "")
        if (written.isNotEmpty()) ankiCollectionStore.addWords(written, source = "Yomitan Mobile (konwersja)")
        return Result(converted, failed, oldKept)
    }

    companion object {
        /** On the new cards. */
        const val CONVERTED_TAG = "converted"
        /** On an old note AnkiDroid would not delete: search `tag:converted-old` and delete by hand. */
        const val OLD_TAG = "converted-old"
    }
}
