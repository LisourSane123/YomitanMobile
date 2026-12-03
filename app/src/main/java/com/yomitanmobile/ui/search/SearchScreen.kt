package com.yomitanmobile.ui.search

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBar
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.yomitanmobile.domain.model.AppLanguage
import com.yomitanmobile.domain.model.MergedWordEntry
import com.yomitanmobile.util.WordCategoryClassifier
import com.yomitanmobile.util.JlptLevelUtil
import com.yomitanmobile.util.PartsOfSpeechFormatter
import kotlinx.coroutines.delay
import com.yomitanmobile.ui.common.SettingsDivider
import androidx.compose.material3.Divider
import com.yomitanmobile.ui.common.rememberTr
import com.yomitanmobile.ui.common.LocalIsEnglish

@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun SearchScreen(
    onWordClick: (Long) -> Unit,
    onSettingsClick: () -> Unit,
    onFavoritesClick: () -> Unit = {},
    onNavigateToStatistics: () -> Unit,
    focusSearch: Boolean = false,
    initialQuery: String? = null,
    initialQueryNonce: Int = 0,
    viewModel: SearchViewModel = hiltViewModel()
) {
    val query by viewModel.query.collectAsState()
    val results by viewModel.searchResults.collectAsState()
    val isSearching by viewModel.isSearching.collectAsState()
    val deconjugationCandidates by viewModel.deconjugationCandidates.collectAsState()
    val searchHistory by viewModel.searchHistory.collectAsState()
    val dailyGoal by viewModel.dailyGoal.collectAsState()
    val importedWordsCount by viewModel.importedWordsCount.collectAsState()
    val categoryStats by viewModel.categoryStats.collectAsState()
    val searchMode by viewModel.searchMode.collectAsState()
    val isEnglish = LocalIsEnglish.current
    val tr = rememberTr()

    // Quick stats icon navigates to Statistics screen
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    // Auto-focus the search bar when the app was launched from the quick
    // search widget — once, at that launch. The flag lives on the Activity
    // for its whole life and this effect runs on every entry into the tab,
    // so without the ViewModel's answer the keyboard came up over the
    // results every time the user came back from Settings.
    LaunchedEffect(Unit) {
        if (focusSearch && viewModel.consumeFocusRequest()) {
            delay(300)
            try {
                focusRequester.requestFocus()
                keyboardController?.show()
            } catch (_: Exception) { }
        }
    }

    // Refresh daily goal every time screen is shown (e.g. returning from detail after export)
    androidx.compose.runtime.LaunchedEffect(Unit) {
        viewModel.refreshDailyGoal()
    }

    // Nonce in the key set: re-sharing the same text is a new event and must
    // re-apply even though the query string itself didn't change. Whether the
    // event has already been acted on is the ViewModel's business — this
    // effect also runs every time the screen is re-entered, and the Activity
    // goes on offering the same share for as long as it lives.
    LaunchedEffect(initialQuery, initialQueryNonce) {
        if (!initialQuery.isNullOrBlank()) {
            viewModel.applyExternalQuery(initialQuery, initialQueryNonce)
        }
    }

    // Quick stats dialog removed; navigation goes to Statistics screen instead

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Yomitan Mobile") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                actions = {
                    // Statistics and settings moved to the bottom bar; only
                    // favourites stays here, being a list of words and so part
                    // of searching rather than a place of its own.
                    IconButton(onClick = onFavoritesClick) {
                        Icon(Icons.Default.Favorite, contentDescription = tr("Ulubione", "Favorites", "お気に入り"))
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            SearchBar(
                query = query,
                onQueryChange = viewModel::onQueryChange,
                onSearch = { },
                active = false,
                onActiveChange = { },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .focusRequester(focusRequester),
                placeholder = {
                    // SearchMode is Japanese-internal machinery (JP / EN gloss
                    // / romaji). It says nothing about which language is being
                    // studied, so outside Japanese the prompt has to come from
                    // the study language or it reads "type a Japanese word" to
                    // someone learning English.
                    Text(
                        when (viewModel.appLanguage) {
                            AppLanguage.ENGLISH -> tr("Wpisz słowo po angielsku lub polsku...", "Type an English or Polish word...", "英語またはポーランド語の単語を入力…")
                            AppLanguage.SPANISH -> tr("Wpisz słowo po hiszpańsku lub angielsku...", "Type a Spanish or English word...", "スペイン語または英語の単語を入力…")
                            AppLanguage.JAPANESE -> when (searchMode) {
                                SearchMode.JAPANESE -> tr("Wpisz słowo po japońsku...", "Type a Japanese word...", "日本語の単語を入力…")
                                SearchMode.ENGLISH -> tr("Wpisz słowo po angielsku...", "Type an English word...", "英語の単語を入力…")
                                SearchMode.ROMAJI -> tr("taberu, nomu, miru...", "taberu, nomu, miru...", "taberu, nomu, miru…")
                            }
                        }
                    )
                },
                trailingIcon = {
                    AnimatedVisibility(visible = query.isNotBlank(), enter = fadeIn(), exit = fadeOut()) {
                        IconButton(onClick = viewModel::clearQuery) {
                            Icon(Icons.Default.Clear, contentDescription = tr("Wyczyść", "Clear", "消去"))
                        }
                    }
                }
            ) { }

            // Daily goal progress bar
            if (dailyGoal.isEnabled) {
                DailyGoalBanner(dailyGoal, isEnglish)
            }

            if (searchMode == SearchMode.JAPANESE && query.isNotBlank() && deconjugationCandidates.isNotEmpty()) {
                DeconjugationHintsCard(
                    candidates = deconjugationCandidates,
                    onCandidateClick = viewModel::onQueryChange,
                    isEnglish = isEnglish
                )
            }

            when {
                query.isBlank() -> {
                    if (searchHistory.isNotEmpty()) {
                        SearchHistorySection(
                            history = searchHistory,
                            onHistoryClick = { query -> viewModel.onQueryChange(query) },
                            onClearHistory = viewModel::clearHistory,
                            isEnglish = isEnglish
                        )
                    } else {
                        EmptySearchState(searchMode, viewModel.appLanguage, isEnglish)
                    }
                }
                results.isEmpty() && isSearching -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                results.isEmpty() -> NoResultsState(query, searchMode, viewModel.appLanguage, isEnglish)
                else -> {
                    // Rows and hairlines, like the settings list: a raised card
                    // per result made ten results ten boxes to read past.
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 8.dp)
                    ) {
                        items(items = results, key = { it.primaryId }) { entry ->
                            MergedWordEntryRow(
                                entry = entry,
                                // Only highlight match terms inside English glosses —
                                // for JP/romaji modes the user's input doesn't appear
                                // verbatim in the definition text.
                                highlightQuery = if (searchMode == SearchMode.ENGLISH) query else "",
                                isEnglish = isEnglish,
                                studyLanguage = viewModel.appLanguage,
                                onClick = {
                                    viewModel.onWordClicked(entry)
                                    onWordClick(entry.primaryId)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

// QuickStatsDialog removed — stats icon now navigates to dedicated Categories screen

@Composable
private fun DeconjugationHintsCard(
    candidates: List<com.yomitanmobile.util.DeconjugationCandidate>,
    onCandidateClick: (String) -> Unit,
    isEnglish: Boolean
) {
    val tr = rememberTr()
    val shown = candidates.take(4)
    if (shown.isEmpty()) return

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = tr("Rozpoznane formy podstawowe", "Detected base forms", "見つかった基本形"),
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onTertiaryContainer
            )
            Spacer(Modifier.height(6.dp))
            shown.forEachIndexed { idx, candidate ->
                if (idx > 0) {
                    Spacer(Modifier.height(6.dp))
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onCandidateClick(candidate.baseForm) }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = candidate.baseForm,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = candidate.reason,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun DailyGoalBanner(dailyGoal: DailyGoalState, isEnglish: Boolean) {
    val tr = rememberTr()
    val containerColor = if (dailyGoal.isCompleted) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
    }
    val contentColor = if (dailyGoal.isCompleted) {
        MaterialTheme.colorScheme.onTertiaryContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.EmojiEvents,
                contentDescription = null,
                tint = if (dailyGoal.isCompleted) MaterialTheme.colorScheme.tertiary else contentColor.copy(alpha = 0.7f),
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (dailyGoal.isCompleted) tr("Cel dzienny osiągnięty!", "Daily goal achieved!", "1日の目標を達成しました！") else tr("Cel dzienny", "Daily goal", "1日の目標"),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = contentColor
                    )
                    Text(
                        text = "${dailyGoal.todayCount}/${dailyGoal.goalCount}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = contentColor
                    )
                }
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = dailyGoal.progress,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    trackColor = contentColor.copy(alpha = 0.15f)
                )
            }
        }
    }
}

@Composable
private fun SearchHistorySection(
    history: List<com.yomitanmobile.data.local.entity.SearchHistory>,
    onHistoryClick: (String) -> Unit,
    onClearHistory: () -> Unit,
    isEnglish: Boolean
) {
    val tr = rememberTr()
    Column(modifier = Modifier.fillMaxSize()) {
        // Styled as a settings section header: the colour and weight are the
        // break, no box needed.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.History,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    tr("Historia wyszukiwań", "Search history", "検索履歴"),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            TextButton(onClick = onClearHistory) {
                Icon(
                    Icons.Default.DeleteSweep,
                    contentDescription = tr("Wyczyść historię", "Clear search history", "検索履歴を消去"),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(tr("Wyczyść", "Clear", "消去"), fontSize = 12.sp)
            }
        }

        LazyColumn {
            items(items = history, key = { it.id }) { item ->
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onHistoryClick(item.query) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.History,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        )
                        Spacer(Modifier.width(14.dp))
                        Text(
                            text = item.query,
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    // Inset to the text, so the clock icons read as a column.
                    Divider(
                        modifier = Modifier.padding(start = 16.dp + 18.dp + 14.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }
            }
        }
    }
}

@Composable
internal fun MergedWordEntryRow(
    entry: MergedWordEntry,
    highlightQuery: String,
    isEnglish: Boolean,
    studyLanguage: AppLanguage,
    onClick: () -> Unit
) {
    val tr = rememberTr()
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.displayText(),
                    fontSize = 28.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (entry.reading.isNotBlank() && entry.reading != entry.primaryExpression) {
                    Text(text = entry.reading, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (entry.alternativeExpressions.isNotEmpty()) {
                    Text(
                        text = tr("Formy: ", "Forms: ", "活用形: ") + entry.alternativeExpressions.joinToString(", "),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                // Usage notes ("usually kana", "formal", "mimetic", …). On the
                // search card we render them on their own line so they stand
                // out alongside the headword rather than getting squeezed in
                // next to the JLPT badge on the right.
                if (entry.usageTags.isNotEmpty()) {
                    Text(
                        text = entry.usageTags.joinToString(" · "),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .background(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(6.dp)
                            )
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                // Show numbered definitions, highlighting the user's English
                // query inside each gloss so a long list of similar meanings
                // is easy to scan ("which entry actually matched what I
                // typed?"). Highlight passes through plain text when the
                // query is blank or in JP/romaji modes.
                val highlightTokens = remember(highlightQuery) {
                    tokenizeForHighlight(highlightQuery)
                }
                entry.definitions.take(3).forEachIndexed { index, definition ->
                    Text(
                        text = highlightTermsInDefinition(
                            text = "${index + 1}. $definition",
                            tokens = highlightTokens
                        ),
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (entry.definitions.size > 3) {
                    Text(
                        text = tr(
                            "…i ${entry.definitions.size - 3} więcej",
                            "…and ${entry.definitions.size - 3} more", "…ほか${entry.definitions.size - 3}件"),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val posLabel = PartsOfSpeechFormatter.format(entry.partsOfSpeech.joinToString(" "))
                if (posLabel.isNotEmpty()) {
                    Text(
                        text = posLabel,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
            // The leading list's own number, named, with its tier. Both come
            // from that list alone: a word it does not rank shows nothing here
            // rather than a badge borrowed from another list's scale. Tapping
            // the word is where the other lists' numbers are.
            val leading = entry.leadingFrequency
            if (leading != null) {
                Spacer(modifier = Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    val tier = com.yomitanmobile.domain.model.FrequencyTier.label(leading.position, leading.value())
                    if (tier.isNotBlank()) {
                        Text(
                            text = tier,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Text(
                        text = "${leading.value()} ${leading.shortDictionary()}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            // The level on the scale of the language being studied — JLPT or
            // CEFR share the stored column, so it is never read directly.
            val jlptLevel = com.yomitanmobile.domain.model.StudyLevel.badge(studyLanguage, entry.jlptLevel)
            if (jlptLevel != null) {
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = jlptLevel.label,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = androidx.compose.ui.graphics.Color.White,
                    modifier = Modifier
                        .background(
                            color = androidx.compose.ui.graphics.Color(jlptLevel.color),
                            shape = RoundedCornerShape(4.dp)
                        )
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        SettingsDivider(inset = false)
    }
}

@Composable
private fun EmptySearchState(
    searchMode: SearchMode,
    appLanguage: AppLanguage,
    isEnglish: Boolean
) {
    val tr = rememberTr()
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Default.Search, contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            )
            Spacer(Modifier.height(16.dp))
            Text(
                when (appLanguage) {
                    AppLanguage.ENGLISH -> tr("Wpisz słowo po angielsku lub polsku", "Type an English or Polish word", "英語またはポーランド語の単語を入力")
                    AppLanguage.SPANISH -> tr("Wpisz słowo po hiszpańsku lub angielsku", "Type a Spanish or English word", "スペイン語または英語の単語を入力")
                    AppLanguage.JAPANESE -> when (searchMode) {
                        SearchMode.JAPANESE -> tr("Wpisz słowo po japońsku", "Type a Japanese word", "日本語の単語を入力")
                        SearchMode.ENGLISH -> tr("Wpisz słowo po angielsku", "Type an English word", "英語の単語を入力")
                        SearchMode.ROMAJI -> tr("Wpisz słowo w romaji", "Type a word in romaji", "ローマ字で単語を入力")
                    }
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Text(
                when (searchMode) {
                    SearchMode.JAPANESE -> tr("漢字、ひらがな、カタカナ", "Kanji, hiragana, katakana", "漢字、ひらがな、カタカナ")
                    SearchMode.ENGLISH -> tr("e.g. eat → 食べる, drink → 飲む", "e.g. eat → 食べる, drink → 飲む", "例: eat → 食べる、drink → 飲む")
                    SearchMode.ROMAJI -> tr("np. taberu → 食べる, nomu → 飲む", "e.g. taberu → 食べる, nomu → 飲む", "例: taberu → 食べる、nomu → 飲む")
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// --- Highlight helpers ------------------------------------------------------
//
// Used by MergedWordEntryCard to colourise the user's English query inside
// each definition. Kept private and local to this file because no other
// screen needs it yet — promote to util/ if a second caller appears.

/**
 * Tokenize the user's raw query into substrings we will try to highlight.
 *
 * We split on whitespace and drop tokens shorter than 2 characters because
 * single-letter highlights end up colouring the entire gloss (the letter
 * "a" appears constantly). Tokens longer than that are lowercased and
 * deduped for the match loop.
 */
private fun tokenizeForHighlight(query: String): List<String> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return emptyList()
    return trimmed.split(Regex("\\s+"))
        .map { it.lowercase() }
        .filter { it.length >= 2 }
        .distinct()
}

/**
 * Build an AnnotatedString that wraps every occurrence of any [tokens] inside
 * [text] in a green SpanStyle. Matching is case-insensitive substring (so
 * "publish" highlights inside "publication"). If [tokens] is empty the input
 * passes through as a plain AnnotatedString — same render path either way,
 * which keeps the caller branch-free.
 */
private fun highlightTermsInDefinition(text: String, tokens: List<String>): AnnotatedString {
    if (tokens.isEmpty()) return AnnotatedString(text)
    val lower = text.lowercase()
    // Collect (start, end) ranges first, then merge overlapping ones, so a
    // query like "publish publication" doesn't double-style overlapping spans.
    val ranges = ArrayList<IntRange>()
    for (token in tokens) {
        var idx = 0
        while (true) {
            val found = lower.indexOf(token, idx)
            if (found < 0) break
            ranges.add(found until (found + token.length))
            idx = found + token.length
        }
    }
    if (ranges.isEmpty()) return AnnotatedString(text)
    val merged = ranges
        .sortedBy { it.first }
        .fold(mutableListOf<IntRange>()) { acc, r ->
            val last = acc.lastOrNull()
            if (last != null && r.first <= last.last + 1) {
                acc[acc.lastIndex] = last.first..maxOf(last.last, r.last)
            } else {
                acc.add(r)
            }
            acc
        }
    // Lighter green than the original — chosen so the highlight is still
    // visible against the muted onSurfaceVariant body colour but doesn't
    // look like a heavy filled chip. No background fill — text-only colour
    // per the user's preference for a more subtle hit.
    val highlight = SpanStyle(
        color = Color(0xFF66BB6A),
        fontWeight = FontWeight.SemiBold
    )
    return buildAnnotatedString {
        var cursor = 0
        for (range in merged) {
            if (range.first > cursor) append(text.substring(cursor, range.first))
            withStyle(highlight) { append(text.substring(range.first, range.last + 1)) }
            cursor = range.last + 1
        }
        if (cursor < text.length) append(text.substring(cursor))
    }
}

@Composable
private fun NoResultsState(
    query: String,
    searchMode: SearchMode,
    appLanguage: AppLanguage,
    isEnglish: Boolean
) {
    val tr = rememberTr()
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(tr("Brak wyników dla:", "No results for:", "検索結果なし:"), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            // Corner brackets are Japanese punctuation; around an English or
            // Spanish word they just look wrong.
            val quoted = if (appLanguage == AppLanguage.JAPANESE) "「${query}」" else "\u201C$query\u201D"
            Text(quoted, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(16.dp))
            Text(
                when (appLanguage) {
                    AppLanguage.ENGLISH -> tr(
                        "Sprawdź pisownię. Formy nieregularne (went, better) wpisz w podstawowej postaci.",
                        "Check the spelling. Type irregular forms (went, better) as the base word.", "綴りを確認してください。不規則な形（went, better）は基本形で入力してください。")
                    AppLanguage.SPANISH -> tr(
                        "Sprawdź pisownię lub zaimportuj słownik",
                        "Check the spelling or import a dictionary", "表記を確認するか、辞書をインポートしてください")
                    AppLanguage.JAPANESE -> when (searchMode) {
                        SearchMode.JAPANESE -> tr("Sprawdź pisownię lub zaimportuj słownik", "Check the spelling or import a dictionary", "表記を確認するか、辞書をインポートしてください")
                        SearchMode.ENGLISH -> tr("Spróbuj innego słowa angielskiego", "Try a different English word", "別の英単語を試してください")
                        SearchMode.ROMAJI -> tr("Sprawdź pisownię romaji", "Check the romaji spelling", "ローマ字の綴りを確認してください")
                    }
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
