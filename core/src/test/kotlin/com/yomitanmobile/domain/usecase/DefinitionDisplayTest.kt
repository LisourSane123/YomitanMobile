package com.yomitanmobile.domain.usecase

import com.yomitanmobile.domain.model.DefinitionSource
import com.yomitanmobile.domain.model.ExamplePair
import com.yomitanmobile.domain.model.MergedWordEntry
import com.yomitanmobile.domain.model.WordEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DefinitionDisplayTest {

    private val mono = listOf("デジタル大辞泉")

    private val jitendex = WordEntry(
        id = 1, expression = "奉納", reading = "ほうのう",
        definitions = listOf("dedication; offering"),
        partsOfSpeech = "n, vs", frequency = 9000, dictionaryName = "Jitendex",
        examples = listOf(ExamplePair(jp = "神社に奉納する。", en = "Offer it to the shrine.", definitionIndex = 0))
    )
    private val daijisen = WordEntry(
        id = 2, expression = "奉納", reading = "",
        definitions = listOf("神仏に喜んでもらうために物品を供えたり、芸能を演じたりすること。"),
        dictionaryName = "デジタル大辞泉"
    )

    @Test
    fun `bilingual hides the monolingual row of a word Jitendex has`() {
        val shown = DefinitionDisplay.select(listOf(jitendex, daijisen), DefinitionSource.BILINGUAL, mono)
        assertEquals(listOf(jitendex), shown)
    }

    @Test
    fun `bilingual keeps a word only the monolingual dictionary knows`() {
        val only = daijisen.copy(expression = "走馬灯")
        assertEquals(listOf(jitendex, only), DefinitionDisplay.select(listOf(jitendex, only), DefinitionSource.BILINGUAL, mono))
    }

    @Test
    fun `a result list in bilingual mode drops encyclopedia-only titles when Jitendex found something`() {
        val title = daijisen.copy(id = 9, expression = "食べたいふともも", dictionaryName = "デジタル大辞泉")
        assertEquals(listOf(jitendex), DefinitionDisplay.select(listOf(jitendex, title), DefinitionSource.BILINGUAL, mono, wholeList = true))
        assertEquals(listOf(title), DefinitionDisplay.select(listOf(title), DefinitionSource.BILINGUAL, mono, wholeList = true))
    }

    @Test
    fun `monolingual shows the 国語辞典 text and keeps Jitendex's other data, in one result`() {
        val shown = DefinitionDisplay.select(listOf(jitendex, daijisen), DefinitionSource.MONOLINGUAL, mono)
        val merged = MergedWordEntry.mergeEntries(shown)
        assertEquals(1, merged.size)
        assertEquals(daijisen.definitions, merged[0].definitions)
        assertEquals(9000, merged[0].frequency)
        assertTrue(merged[0].partsOfSpeech.any { "vs" in it })
        assertEquals("", merged[0].examples.single().en)
        assertEquals("神社に奉納する。", merged[0].examples.single().jp)
    }

    @Test
    fun `monolingual keeps English where no monolingual dictionary has the word`() {
        val other = jitendex.copy(id = 3, expression = "鳥居", reading = "とりい", definitions = listOf("torii"))
        val shown = DefinitionDisplay.select(listOf(other, daijisen), DefinitionSource.MONOLINGUAL, mono)
        assertEquals(listOf("torii"), shown.first { it.expression == "鳥居" }.definitions)
    }

    @Test
    fun `a pointer-only article does not count as having the word`() {
        val pointer = daijisen.copy(definitions = listOf("ほうのう【奉納】\n⇒奉献"))
        val shown = DefinitionDisplay.select(listOf(jitendex, pointer), DefinitionSource.MONOLINGUAL, mono)
        assertEquals(jitendex.definitions, shown.first { it.dictionaryName == "Jitendex" }.definitions)
    }

    @Test
    fun `no monolingual list means nothing changes`() {
        val all = listOf(jitendex, daijisen)
        assertEquals(all, DefinitionDisplay.select(all, DefinitionSource.BILINGUAL, emptyList()))
    }
}
