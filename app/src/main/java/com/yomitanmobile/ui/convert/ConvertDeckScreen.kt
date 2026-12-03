package com.yomitanmobile.ui.convert

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.yomitanmobile.data.anki.ForeignNoteConverter
import com.yomitanmobile.data.anki.ForeignNoteConverter.Status
import com.yomitanmobile.ui.common.rememberAnkiPermissionGate
import com.yomitanmobile.ui.common.rememberTr

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConvertDeckScreen(
    onNavigateBack: () -> Unit,
    viewModel: ConvertDeckViewModel = hiltViewModel()
) {
    val tr = rememberTr()
    val withAnki = rememberAnkiPermissionGate()
    val decks by viewModel.decks.collectAsState()
    val source by viewModel.sourceDeck.collectAsState()
    val target by viewModel.targetDeck.collectAsState()
    val state by viewModel.state.collectAsState()
    var deckMenu by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { withAnki { viewModel.load() } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tr("Konwersja fiszek z innej talii", "Convert cards from another deck", "別のデッキのカードを変換")) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = tr("Wstecz", "Back", "戻る"))
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            Text(
                tr(
                    "Przerabia fiszki zrobione innym narzędziem (wtyczka Yomitan, Kanji Study) na format tej aplikacji, " +
                        "ze zdaniem jako kontekstem. Tylko te, których jeszcze nie zacząłeś — AnkiDroid nie pozwala " +
                        "zmienić typu notatki, więc nowa fiszka zastępuje starą i zaczyna od zera. Uczone zostają, " +
                        "jak są (zachowując historię przerobi je program na komputer).",
                    "Rewrites cards another tool made (the Yomitan add-on, Kanji Study) in this app's format, with " +
                        "their sentence as context. Only ones you have not started — AnkiDroid cannot change a note's " +
                        "type, so the new card replaces the old one and starts from zero. Studied ones stay as they " +
                        "are (the desktop program converts those with their history).",
                    "他のツール（Yomitanアドオン、Kanji Study）で作ったカードを、例文を文脈にしてこのアプリの形式に作り直します。" +
                        "まだ学習していないカードだけです — AnkiDroidはノートタイプを変えられないので、新しいカードが古いカードに代わり、最初から学習します。" +
                        "学習済みのカードはそのままです（履歴ごと変換するのはPCのプログラムです）。"
                ),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))

            Text(tr("Talia źródłowa (tylko do konwersji)", "Deck to convert from (for this only)", "変換元のデッキ（変換のみ）"),
                fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { deckMenu = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(source.ifBlank { tr("Wybierz talię…", "Choose a deck…", "デッキを選択…") }, modifier = Modifier.weight(1f))
                    Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                }
                DropdownMenu(expanded = deckMenu, onDismissRequest = { deckMenu = false }) {
                    decks.filter { it != target }.forEach { deck ->
                        DropdownMenuItem(text = { Text(deck) }, onClick = { deckMenu = false; viewModel.chooseSource(deck) })
                    }
                }
            }
            Text(
                tr("Nowe fiszki trafią do: $target", "New cards go to: $target", "新しいカードの追加先: $target"),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))

            when (val s = state) {
                ConvertDeckViewModel.State.Idle -> Button(
                    onClick = { withAnki { viewModel.analyse() } },
                    enabled = source.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) { Text(tr("Sprawdź talię", "Check the deck", "デッキを確認")) }

                ConvertDeckViewModel.State.Analysing -> LinearProgressIndicator(Modifier.fillMaxWidth())

                is ConvertDeckViewModel.State.Planned -> PlanView(s.plan, onConvert = { withAnki { viewModel.convert() } })

                is ConvertDeckViewModel.State.Converting -> {
                    Text(tr("Konwertuję ${s.progress.done}/${s.progress.total} ${s.progress.word}",
                        "Converting ${s.progress.done}/${s.progress.total} ${s.progress.word}",
                        "変換中 ${s.progress.done}/${s.progress.total} ${s.progress.word}"))
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = if (s.progress.total == 0) 0f else s.progress.done / s.progress.total.toFloat(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                is ConvertDeckViewModel.State.Done -> {
                    Text(
                        tr("Przerobiono ${s.result.converted} fiszek.", "Converted ${s.result.converted} cards.", "${s.result.converted}枚のカードを変換しました。"),
                        fontWeight = FontWeight.Medium
                    )
                    if (s.result.failed > 0) Text(tr(
                        "${s.result.failed} nie udało się dodać — ich stare fiszki zostały.",
                        "${s.result.failed} could not be added — their old cards were kept.",
                        "${s.result.failed}枚は追加できず、古いカードは残しました。"))
                    if (s.result.oldKept > 0) Text(tr(
                        "AnkiDroid nie pozwolił usunąć ${s.result.oldKept} starych notatek. Mają tag „${ForeignNoteConverter.OLD_TAG}” — " +
                            "wyszukaj tag:${ForeignNoteConverter.OLD_TAG} w AnkiDroid i usuń je.",
                        "AnkiDroid would not delete ${s.result.oldKept} old notes. They are tagged “${ForeignNoteConverter.OLD_TAG}” — " +
                            "search tag:${ForeignNoteConverter.OLD_TAG} in AnkiDroid and delete them.",
                        "AnkiDroidが古いノート${s.result.oldKept}件の削除を拒否しました。タグ「${ForeignNoteConverter.OLD_TAG}」が付いています — AnkiDroidで tag:${ForeignNoteConverter.OLD_TAG} を検索して削除してください。"
                    ), color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { viewModel.chooseSource(source) }) { Text(tr("OK", "OK", "OK")) }
                }

                is ConvertDeckViewModel.State.Failed -> Text(
                    tr("Nie udało się odczytać AnkiDroida: ${s.message}", "Could not read AnkiDroid: ${s.message}", "AnkiDroidを読み取れませんでした: ${s.message}"),
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun PlanView(plan: ForeignNoteConverter.Plan, onConvert: () -> Unit) {
    val tr = rememberTr()
    val counts = plan.candidates.groupingBy { it.status }.eachCount()
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(tr("Do przerobienia: ${counts[Status.READY] ?: 0}", "To convert: ${counts[Status.READY] ?: 0}", "変換対象: ${counts[Status.READY] ?: 0}"),
                fontWeight = FontWeight.Medium)
            Text(tr("Zaczęte lub zawieszone, zostają: ${plan.studied}", "Started or suspended, kept as they are: ${plan.studied}", "学習済み・保留中（そのまま）: ${plan.studied}"), fontSize = 13.sp)
            counts[Status.ALREADY_OURS]?.let { Text(tr("Słowo już jest w twoich fiszkach: $it", "Word already on a card of ours: $it", "すでにこのアプリのカードにある単語: $it"), fontSize = 13.sp) }
            counts[Status.NOT_IN_DICTIONARY]?.let { Text(tr("Brak w słowniku: $it", "Not in the dictionary: $it", "辞書にない: $it"), fontSize = 13.sp) }
            counts[Status.UNREADABLE]?.let { Text(tr("Nieczytelny typ notatki: $it", "Note type not readable: $it", "読み取れないノートタイプ: $it"), fontSize = 13.sp) }
        }
    }
    Spacer(Modifier.height(8.dp))
    Button(onClick = onConvert, enabled = plan.ready.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
        Text(tr("Przerób ${plan.ready.size} fiszek", "Convert ${plan.ready.size} cards", "${plan.ready.size}枚を変換"))
    }
    Spacer(Modifier.height(8.dp))
    LazyColumn {
        items(plan.candidates, key = { it.noteId }) { c ->
            Column(Modifier.padding(vertical = 6.dp)) {
                Text(
                    "${c.word?.expression ?: "—"}  ${c.word?.reading.orEmpty()}",
                    fontSize = 16.sp,
                    color = if (c.status == Status.READY) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                )
                val note = when (c.status) {
                    Status.READY -> c.word?.sentence.orEmpty()
                    Status.ALREADY_OURS -> tr("już masz tę fiszkę — zostaje", "already a card of ours — kept", "すでにカードあり — そのまま")
                    Status.NOT_IN_DICTIONARY -> tr("brak w słowniku — zostaje", "not in the dictionary — kept", "辞書にない — そのまま")
                    Status.UNREADABLE -> tr("nie umiem odczytać (${c.modelName}) — zostaje", "cannot read it (${c.modelName}) — kept", "読み取れない（${c.modelName}） — そのまま")
                }
                if (note.isNotBlank()) Text(note, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
