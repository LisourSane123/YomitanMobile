package com.yomitanmobile.ui.convert

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yomitanmobile.data.anki.AnkiCardCreator
import com.yomitanmobile.data.anki.ForeignNoteConverter
import com.yomitanmobile.data.settings.PreferenceKeys
import com.yomitanmobile.dataStore
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * The "convert another tool's cards" screen. The deck chosen here is only the
 * deck converted FROM; the new cards go to the app's usual deck
 * (`ANKI_DECK_NAME`), which this screen never changes.
 */
@HiltViewModel
class ConvertDeckViewModel @Inject constructor(
    private val ankiCardCreator: AnkiCardCreator,
    private val converter: ForeignNoteConverter,
    @ApplicationContext private val context: Context
) : ViewModel() {

    data class Progress(val done: Int, val total: Int, val word: String)

    sealed interface State {
        data object Idle : State
        data object Analysing : State
        data class Planned(val plan: ForeignNoteConverter.Plan) : State
        data class Converting(val progress: Progress) : State
        data class Done(val result: ForeignNoteConverter.Result) : State
        data class Failed(val message: String) : State
    }

    private val _decks = MutableStateFlow<List<String>>(emptyList())
    val decks: StateFlow<List<String>> = _decks.asStateFlow()

    private val _sourceDeck = MutableStateFlow("")
    val sourceDeck: StateFlow<String> = _sourceDeck.asStateFlow()

    private val _targetDeck = MutableStateFlow("")
    val targetDeck: StateFlow<String> = _targetDeck.asStateFlow()

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state.asStateFlow()

    fun load() {
        viewModelScope.launch {
            val target = context.dataStore.data.first()[PreferenceKeys.ANKI_DECK_NAME].orEmpty()
                .ifBlank { AnkiCardCreator.DEFAULT_DECK_NAME }
            _targetDeck.value = target
            val all = runCatching { ankiCardCreator.getAvailableDecks() }.getOrDefault(emptyList())
            _decks.value = all
            if (_sourceDeck.value.isBlank()) {
                // Another tool's cards are in a deck of their own: offer the
                // first one that is not where this app writes.
                _sourceDeck.value = all.firstOrNull { it != target && it != "Default" && !it.startsWith("$target::") }
                    ?: all.firstOrNull { it != target }.orEmpty()
            }
        }
    }

    fun chooseSource(deck: String) {
        _sourceDeck.value = deck
        _state.value = State.Idle
    }

    fun analyse() {
        val deck = _sourceDeck.value.ifBlank { return }
        _state.value = State.Analysing
        viewModelScope.launch {
            val plan = runCatching { converter.plan(deck) }.getOrNull()
            _state.value = if (plan == null) State.Failed("anki") else State.Planned(plan)
        }
    }

    fun convert() {
        val plan = (_state.value as? State.Planned)?.plan ?: return
        if (plan.ready.isEmpty()) return
        _state.value = State.Converting(Progress(0, plan.ready.size, ""))
        viewModelScope.launch {
            val result = runCatching {
                converter.convert(plan, _targetDeck.value) { done, total, word ->
                    _state.value = State.Converting(Progress(done, total, word))
                }
            }
            _state.value = result.fold(
                onSuccess = { State.Done(it) },
                onFailure = { State.Failed(it.message ?: it.javaClass.simpleName) }
            )
        }
    }
}
