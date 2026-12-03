package com.yomitanmobile.kindle

/**
 * Reads a note Kanji Study (com.mindtwisted.kanjistudy) exported to Anki —
 * note type `Kanji Study Word Model v3`, fields ID / Entry / EntryFurigana /
 * Meaning — back into the word and reading a Yomitan card is built from.
 *
 * Entry lists every spelling, comma-separated (`しゃべる, 喋る`,
 * `称える, 讃える, 讚える, 賛える`), and EntryFurigana gives each in Anki ruby
 * with the pitch-accent numbers in `<small>` behind it
 * (`疑[うたが]わしい <small>⑤</small> <small>⓪</small>`). The card is fronted
 * with the FIRST spelling, as Kanji Study shows it.
 */
object KanjiStudyNote {

    const val MODEL_PREFIX = "Kanji Study Word Model"
    const val TAG = "kanji_study"

    data class Word(val expression: String, val reading: String, val otherSpellings: List<String>)

    fun parse(entry: String, furigana: String): Word? {
        val spellings = stripTags(entry).split(',', '、').map { it.trim() }.filter { it.isNotEmpty() }
        val expression = spellings.firstOrNull() ?: return null
        val firstRuby = furigana.split(',', '、').firstOrNull().orEmpty()
        return Word(expression, rubyReading(firstRuby).ifEmpty { expression }, spellings.drop(1))
    }

    /** `落[お]ち 着[つ]き` → おちつき; the rule is [ForeignNoteFields.reading], shared with the phone. */
    fun rubyReading(ruby: String): String = com.yomitanmobile.data.anki.ForeignNoteFields.reading(ruby)

    private fun stripTags(html: String) = html.replace(Regex("<[^>]+>"), "").replace("&nbsp;", " ").trim()
}
