package com.yomitanmobile.data.anki

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Field values copied from the user's collection (2026-12-03). */
class ForeignNoteFieldsTest {

    @Test
    fun `desktop Yomitan's Lapis note`() {
        val w = ForeignNoteFields.read(mapOf(
            "Expression" to "唸る",
            "ExpressionFurigana" to "<ruby>唸<rt>うな</rt></ruby>る",
            "ExpressionReading" to "うなる",
            "Sentence" to "唸るぜ",
            "Glossary" to "<div class=\"yomitan-glossary\"><ol><li>to groan</li></ol></div>"
        ))!!
        assertEquals(ForeignNoteFields.Word("唸る", "うなる", emptyList(), "唸るぜ"), w)
    }

    @Test
    fun `reading from HTML ruby when there is no plain reading field`() {
        val w = ForeignNoteFields.read(mapOf("Expression" to "唸る", "ExpressionFurigana" to "<ruby>唸<rt>うな</rt></ruby>る"))!!
        assertEquals("うなる", w.reading)
    }

    @Test
    fun `Kanji Study's note`() {
        val w = ForeignNoteFields.read(mapOf(
            "ID" to "123", "Entry" to "取り計らう, 取計らう",
            "EntryFurigana" to "取[と]り 計[はか]らう <small>⑤</small> <small>⓪</small>,  取[とり] 計[はか]らう <small>⑤</small>",
            "Meaning" to "to manage"
        ))!!
        assertEquals("取り計らう", w.expression)
        assertEquals("とりはからう", w.reading)
        assertEquals(listOf("取計らう"), w.otherSpellings)
        assertEquals("", w.sentence)
    }

    @Test
    fun `ruby sentence is read as its written text`() {
        val w = ForeignNoteFields.read(mapOf("Word" to "道中", "Sentence" to "革命[かくめい] 道中[どうちゅう]だって<b>君</b>に夢中"))!!
        assertEquals("革命道中だって君に夢中", w.sentence)
        assertEquals("道中", w.reading)
    }

    @Test
    fun `kana before a kanji in one ruby block is kept`() {
        assertEquals("おちゃ", ForeignNoteFields.reading("お茶[ちゃ]"))
        assertEquals("おちつき", ForeignNoteFields.reading("落[お]ち 着[つ]き"))
    }

    @Test
    fun `a sentence field holding something else is not a sentence`() {
        assertEquals("", ForeignNoteFields.read(mapOf("Expression" to "雑草", "Sentence" to "Chwast (雑草)"))!!.sentence)
        assertEquals("", ForeignNoteFields.read(mapOf("Expression" to "お袋", "Sentence" to "What does お袋 (Ofukuro) mean in Japanese?"))!!.sentence)
        assertEquals("", ForeignNoteFields.read(mapOf("Expression" to "唸る", "Sentence" to "他の文"))!!.sentence)
        assertEquals("唸るぜ", ForeignNoteFields.read(mapOf("Expression" to "唸る", "Sentence" to "唸るぜ"))!!.sentence)
    }

    @Test
    fun `no word field, no word`() {
        assertNull(ForeignNoteFields.read(mapOf("Text" to "something", "Back Extra" to "")))
    }
}
