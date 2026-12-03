package com.yomitanmobile.data.anki

/**
 * Reads the word, its reading and the mined sentence out of a note some OTHER
 * tool wrote — desktop Yomitan's note types (Lapis: Expression /
 * ExpressionReading / ExpressionFurigana / Sentence), Kanji Study's
 * (Entry / EntryFurigana), and the many hand-rolled ones that follow the same
 * naming. Fields are found by name, case ignored, first name on each list
 * that the note has and fills; a note with no word field is not readable.
 *
 * Values arrive as Anki HTML: a spelling list (`しゃべる, 喋る`), Anki ruby
 * (`疑[うたが]わしい`), HTML ruby (`<ruby>唸<rt>うな</rt></ruby>る`), pitch
 * numbers in `<small>`. All of that is taken off here.
 */
object ForeignNoteFields {

    val WORD_FIELDS = listOf("Expression", "Word", "Vocab", "Vocabulary", "VocabKanji", "Term", "Entry", "Key", "Front")
    val READING_FIELDS = listOf("ExpressionReading", "Reading", "WordReading", "VocabKana", "Kana", "Hiragana",
        "ExpressionFurigana", "EntryFurigana", "Furigana")
    val SENTENCE_FIELDS = listOf("Sentence", "SentenceText", "SentKanji", "Context", "ExampleSentence", "Example")

    data class Word(
        val expression: String,
        val reading: String,
        val otherSpellings: List<String>,
        /** The sentence the word was mined from, plain text; "" when the note has none. */
        val sentence: String
    )

    fun read(fields: Map<String, String>): Word? {
        val byName = fields.entries.associate { (k, v) -> k.trim().lowercase() to v }
        fun first(names: List<String>) = names.firstNotNullOfOrNull { n -> byName[n.lowercase()]?.takeIf { plain(it).isNotBlank() } }

        val wordValue = first(WORD_FIELDS) ?: return null
        val spellings = plain(rubyBase(wordValue)).split(',', '、', ';').map { it.trim() }.filter { it.isNotEmpty() }
        val expression = spellings.firstOrNull() ?: return null
        val reading = first(READING_FIELDS)
            ?.let { reading(it.split(',', '、').first()) }
            ?.takeIf { it.isNotEmpty() && it.none(::isKanji) }
            ?: reading(wordValue.split(',', '、').first()).takeIf { it.isNotEmpty() && it.none(::isKanji) }
            ?: expression
        val sentence = first(SENTENCE_FIELDS)?.let { plain(rubyBase(it)) }
            ?.takeIf { isUsableSentence(it, listOf(expression, reading) + spellings) }
            .orEmpty()
        return Word(expression, reading, spellings.drop(1), sentence)
    }

    /**
     * A sentence goes on the card only when it is Japanese and holds the word.
     * Sentence fields carry whatever the tool was pointed at: one note of the
     * user's has "Chwast (雑草)", another the title of the web page the word
     * was looked up on ("What does お袋 (Ofukuro) mean in Japanese?").
     */
    fun isUsableSentence(sentence: String, forms: List<String>): Boolean {
        if (forms.none { it.isNotBlank() && sentence.contains(it) }) return false
        val japanese = sentence.count { isKana(it) || isKanji(it) }
        val latin = sentence.count { it in 'a'..'z' || it in 'A'..'Z' || it in 'À'..'ž' }
        return japanese > latin && sentence.trim() != forms.first()
    }

    /** The reading a ruby value spells: `落[お]ち 着[つ]き` → おちつき, `<ruby>唸<rt>うな</rt></ruby>る` → うなる. */
    fun reading(value: String): String {
        val noAccents = value.replace(Regex("<small>.*?</small>", RegexOption.IGNORE_CASE), "")
        val htmlRuby = noAccents
            .replace(Regex("<rp>.*?</rp>", RegexOption.IGNORE_CASE), "")
            .replace(Regex("<ruby>(.*?)<rt>(.*?)</rt>\\s*</ruby>", RegexOption.IGNORE_CASE)) { m ->
                plain(m.groupValues[1]).takeWhile(::isKana) + plain(m.groupValues[2])
            }
        return plain(htmlRuby)
            .replace(Regex("""\S+?\[([^\]]*)]""")) { m ->
                m.value.substringBefore('[').takeWhile(::isKana) + m.groupValues[1]
            }
            .replace(Regex("\\s+"), "")
    }

    /** The written text of a ruby value: `疑[うたが]わしい` → 疑わしい, HTML ruby likewise. */
    fun rubyBase(value: String): String = value
        .replace(Regex("<small>.*?</small>", RegexOption.IGNORE_CASE), "")
        .replace(Regex("<rt>.*?</rt>|<rp>.*?</rp>", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""\s?([^\s\[\]]+)\[[^\]]*]""")) { it.groupValues[1] }

    fun plain(html: String): String = html
        .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), " ")
        .replace(Regex("<[^>]+>"), "")
        .replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"")
        .replace(Regex("\\s+"), " ")
        .trim()

    private fun isKana(c: Char) = c in '぀'..'ヿ'
    private fun isKanji(c: Char) = c in '一'..'鿿' || c in '㐀'..'䶿'
}
