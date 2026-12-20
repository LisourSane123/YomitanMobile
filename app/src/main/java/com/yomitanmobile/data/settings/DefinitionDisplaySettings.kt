package com.yomitanmobile.data.settings

import android.content.Context
import androidx.datastore.preferences.core.edit
import com.yomitanmobile.data.anki.MonolingualChain
import com.yomitanmobile.dataStore
import com.yomitanmobile.domain.model.DefinitionSource
import com.yomitanmobile.domain.model.WordEntry
import com.yomitanmobile.domain.usecase.DefinitionDisplay
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import com.yomitanmobile.domain.model.AppLanguage
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The "show definitions from" setting and the dictionary list it refers to,
 * read where search and the word screen merge their rows. One DataStore read
 * per search, inside the flow that already runs after the debounce.
 */
@Singleton
class DefinitionDisplaySettings @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dictionaryInfoDao: com.yomitanmobile.data.local.dao.DictionaryInfoDao
) {
    data class Value(val source: DefinitionSource, val monolingual: List<String>, val selected: List<String>? = null) {
        fun select(entries: List<WordEntry>, wholeList: Boolean = false): List<WordEntry> {
            if (selected == null) return DefinitionDisplay.select(entries, source, monolingual, wholeList)
            val visible = entries.filter { it.dictionaryName in selected }
            // Keep the search ranking across headwords. Only reorder senses within one word.
            return visible.groupBy { it.displayText() to it.reading }.values.flatMap { group ->
                group.sortedBy { selected.indexOf(it.dictionaryName) }
            }
        }
    }

    val changes = context.dataStore.data.map { it[PreferenceKeys.DISPLAY_DICTIONARIES] }
        .distinctUntilChanged()

    suspend fun current(): Value {
        val prefs = context.dataStore.data.first()
        val source = DefinitionSource.fromStorage(prefs[PreferenceKeys.DISPLAY_DEFINITION_SOURCE])
        if (AppLanguage.fromStorage(prefs[PreferenceKeys.APP_LANGUAGE]).hasJapaneseFeatures) {
            prefs[PreferenceKeys.DISPLAY_DICTIONARIES]?.let {
                return Value(source, emptyList(), MonolingualChain.parse(it))
            }
        }
        val names = prefs[PreferenceKeys.CARD_MONOLINGUAL_DICTIONARY]?.let(MonolingualChain::parse)
            ?: if (source == DefinitionSource.MONOLINGUAL) {
                com.yomitanmobile.data.anki.MonolingualCardResolver.defaultDictionaries(dictionaryInfoDao.getAllDictionaries().first())
            } else emptyList()
        return Value(source, names)
    }

    suspend fun set(source: DefinitionSource) {
        context.dataStore.edit { it[PreferenceKeys.DISPLAY_DEFINITION_SOURCE] = source.storageValue }
    }

    /** For a search result list (see [DefinitionDisplay.select]'s wholeList). */
    suspend fun selectList(entries: List<WordEntry>): List<WordEntry> {
        val value = runCatching { current() }.getOrNull() ?: return entries
        return value.select(entries, wholeList = true)
    }
}
