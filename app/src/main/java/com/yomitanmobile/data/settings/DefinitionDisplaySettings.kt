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
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The "show definitions from" setting and the dictionary list it refers to,
 * read where search and the word screen merge their rows. One DataStore read
 * per search, inside the flow that already runs after the debounce.
 */
@Singleton
class DefinitionDisplaySettings @Inject constructor(
    @ApplicationContext private val context: Context
) {
    data class Value(val source: DefinitionSource, val monolingual: List<String>)

    suspend fun current(): Value {
        val prefs = context.dataStore.data.first()
        return Value(
            source = DefinitionSource.fromStorage(prefs[PreferenceKeys.DISPLAY_DEFINITION_SOURCE]),
            monolingual = MonolingualChain.parse(prefs[PreferenceKeys.CARD_MONOLINGUAL_DICTIONARY])
        )
    }

    suspend fun set(source: DefinitionSource) {
        context.dataStore.edit { it[PreferenceKeys.DISPLAY_DEFINITION_SOURCE] = source.storageValue }
    }

    /** For a search result list (see [DefinitionDisplay.select]'s wholeList). */
    suspend fun selectList(entries: List<WordEntry>): List<WordEntry> {
        val value = runCatching { current() }.getOrNull() ?: return entries
        return DefinitionDisplay.select(entries, value.source, value.monolingual, wholeList = true)
    }
}
