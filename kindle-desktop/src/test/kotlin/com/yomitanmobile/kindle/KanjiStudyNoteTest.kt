package com.yomitanmobile.kindle

import org.junit.Assert.assertEquals
import org.junit.Test

/** Field values copied from the user's collection (2026-12-03). */
class KanjiStudyNoteTest {

    @Test
    fun `plain compound`() {
        assertEquals(KanjiStudyNote.Word("奉納", "ほうのう", emptyList()), KanjiStudyNote.parse("奉納", "奉[ほう] 納[のう]"))
    }

    @Test
    fun `okurigana and pitch numbers`() {
        assertEquals("うたがわしい", KanjiStudyNote.parse("疑わしい", "疑[うたが]わしい <small>⑤</small> <small>⓪</small>")!!.reading)
        assertEquals("みちびきいれる", KanjiStudyNote.parse("導き入れる", "導[みちび]き 入[い]れる <small>⑥</small>")!!.reading)
    }

    @Test
    fun `several spellings - the first fronts the card`() {
        val w = KanjiStudyNote.parse("しゃべる, 喋る", "しゃべる,  喋[しゃべ]る")!!
        assertEquals("しゃべる", w.expression)
        assertEquals("しゃべる", w.reading)
        assertEquals(listOf("喋る"), w.otherSpellings)
        val t = KanjiStudyNote.parse("取り計らう, 取計らう", "取[と]り 計[はか]らう <small>⑤</small> <small>⓪</small>,  取[とり] 計[はか]らう <small>⑤</small> <small>⓪</small>")!!
        assertEquals("取り計らう" to "とりはからう", t.expression to t.reading)
    }

    @Test
    fun `kana before the kanji in one block is kept`() {
        assertEquals("おちゃ", KanjiStudyNote.rubyReading("お茶[ちゃ]"))
    }
}
