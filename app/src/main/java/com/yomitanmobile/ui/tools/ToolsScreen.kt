package com.yomitanmobile.ui.tools

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.yomitanmobile.domain.model.LevelScale
import com.yomitanmobile.ui.common.LocalStudyLanguage
import com.yomitanmobile.ui.common.tr

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsScreen(
    onNavigateToJlptDeck: () -> Unit,
    onNavigateToTextScan: () -> Unit,
    onNavigateToAnkiScan: () -> Unit,
    onNavigateToDictionaries: () -> Unit,
    onNavigateToDownload: () -> Unit,
    onNavigateToFavorites: () -> Unit,
    onNavigateToKanji: () -> Unit,
    onNavigateToConvertDeck: () -> Unit = {}
) {
    val language = LocalStudyLanguage.current
    val scale = LevelScale.forLanguage(language)
    Scaffold(
        topBar = { TopAppBar(title = { Text(tr("Narzędzia", "Tools", "ツール")) }) }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp).padding(bottom = 16.dp)
        ) {
            SectionLabel(tr("Twórz fiszki", "Create cards", "カードを作成"))
            val actions = listOfNotNull(
                Tool(Icons.Outlined.MenuBook, tr("Z tekstu", "From text", "テキストから"),
                    onNavigateToTextScan, tr("Książki i napisy", "Books and subtitles", "本・字幕")),
                scale?.let {
                    Tool(Icons.Outlined.School, tr("Według poziomu", "By level", "レベル別"),
                        onNavigateToJlptDeck, it.displayName)
                }
            )
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                if (maxWidth < 300.dp || LocalDensity.current.fontScale > 1.25f) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        actions.forEach { Action(it, Modifier.fillMaxWidth()) }
                    }
                } else {
                    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        actions.forEach { Action(it, Modifier.weight(1f).fillMaxHeight()) }
                    }
                }
            }
            ToolGroup(
                tr("Biblioteka", "Library", "ライブラリ"),
                listOfNotNull(
                    if (language.hasJapaneseFeatures) Tool(Icons.Outlined.Translate,
                        tr("Przeglądaj kanji", "Browse kanji", "漢字一覧"), onNavigateToKanji) else null,
                    Tool(Icons.Outlined.FavoriteBorder, tr("Ulubione", "Favorites", "お気に入り"), onNavigateToFavorites),
                    Tool(Icons.Outlined.LibraryBooks, tr("Moje słowniki", "My dictionaries", "マイ辞書"), onNavigateToDictionaries),
                    Tool(Icons.Outlined.Download, tr("Pobierz słowniki", "Download dictionaries", "辞書をダウンロード"), onNavigateToDownload)
                )
            )
            ToolGroup(
                "Anki",
                listOfNotNull(
                    Tool(Icons.Outlined.Search, tr("Skanuj kolekcję", "Scan collection", "コレクションをスキャン"), onNavigateToAnkiScan),
                    if (language.hasJapaneseFeatures) Tool(Icons.Outlined.Sync,
                        tr("Konwertuj talię", "Convert deck", "デッキを変換"), onNavigateToConvertDeck) else null
                )
            )
        }
    }
}

private data class Tool(val icon: ImageVector, val title: String, val open: () -> Unit, val hint: String = "")

@Composable
private fun SectionLabel(title: String) {
    Text(title, Modifier.padding(top = 12.dp, bottom = 8.dp),
        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun Action(tool: Tool, modifier: Modifier) {
    Surface(
        modifier = modifier, shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Column(Modifier.clickable(onClick = tool.open).padding(14.dp)) {
            Icon(tool.icon, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(10.dp))
            Text(tool.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(tool.hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ToolGroup(title: String, tools: List<Tool>) {
    SectionLabel(title)
    Surface(shape = RoundedCornerShape(14.dp)) {
        Column {
            tools.forEachIndexed { index, tool ->
                if (index > 0) Divider(Modifier.padding(start = 52.dp), color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    Modifier.fillMaxWidth().clickable(onClick = tool.open).heightIn(min = 52.dp)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(tool.icon, null, tint = MaterialTheme.colorScheme.primary)
                    Text(tool.title, Modifier.weight(1f).padding(horizontal = 14.dp),
                        style = MaterialTheme.typography.bodyLarge)
                    Icon(Icons.Outlined.ChevronRight, null, Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
