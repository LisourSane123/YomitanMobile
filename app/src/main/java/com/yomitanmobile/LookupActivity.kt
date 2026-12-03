package com.yomitanmobile

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.yomitanmobile.data.settings.PreferenceKeys
import com.yomitanmobile.ui.common.LocalIsEnglish
import com.yomitanmobile.ui.common.rememberTr
import com.yomitanmobile.ui.detail.DetailScreen
import com.yomitanmobile.ui.navigation.Screen
import com.yomitanmobile.ui.search.MergedWordEntryRow
import com.yomitanmobile.ui.search.SearchViewModel
import com.yomitanmobile.ui.theme.YomitanMobileTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first

/**
 * What the text-selection toolbar opens: a panel over the app the word was
 * selected in, instead of the whole dictionary app.
 *
 * Opening MainActivity meant a back press walked back through its screens —
 * word, results, the tab the app was last left on — before reaching the
 * reader or AnkiDroid again. Here the system back (button or edge swipe)
 * closes the panel from wherever it is, so one gesture returns to the app the
 * word came from; the arrow in the word screen's own bar is what goes back to
 * the result list. Tapping outside the panel closes it too.
 *
 * It runs in the caller's task (PROCESS_TEXT is started from there) and is
 * kept out of Recents, so it never leaves a dictionary window behind.
 */
@AndroidEntryPoint
class LookupActivity : ComponentActivity() {

    @javax.inject.Inject
    lateinit var languageSettings: com.yomitanmobile.data.settings.LanguageSettings

    private var query: String? by mutableStateOf(null)
    private var nonce: Int by mutableStateOf(0)

    override fun attachBaseContext(newBase: android.content.Context) {
        val language = newBase.getSharedPreferences(MainActivity.LANG_PREFS_NAME, MODE_PRIVATE)
            .getString(MainActivity.LANG_PREFS_KEY, "system") ?: "system"
        val locale = when (language) {
            "pl", "en", "ja" -> java.util.Locale(language)
            else -> java.util.Locale.getDefault()
        }
        val config = android.content.res.Configuration(newBase.resources.configuration)
        config.setLocale(locale)
        super.attachBaseContext(newBase.createConfigurationContext(config))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        query = selectedText(intent)
        if (query == null) {
            finish()
            return
        }

        setContent {
            var themeMode by remember { mutableStateOf<String?>(null) }
            LaunchedEffect(Unit) {
                themeMode = dataStore.data.first()[PreferenceKeys.THEME_MODE] ?: "system"
            }
            val dark = when (themeMode) {
                "light" -> false
                "dark" -> true
                else -> isSystemInDarkTheme()
            }
            YomitanMobileTheme(darkTheme = dark) {
                val ui = com.yomitanmobile.ui.common.uiLanguage()
                com.yomitanmobile.util.LocaleHelper.active = ui
                CompositionLocalProvider(
                    com.yomitanmobile.ui.common.LocalUiLanguage provides ui,
                    LocalIsEnglish provides (ui != com.yomitanmobile.util.UiLanguage.POLISH),
                    com.yomitanmobile.ui.common.LocalStudyLanguage provides languageSettings.current
                ) {
                    LookupPanel(query = query.orEmpty(), nonce = nonce, onClose = ::finish)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        selectedText(intent)?.let {
            query = it
            nonce++
        }
    }

    private fun selectedText(intent: Intent?): String? {
        val raw = when (intent?.action) {
            Intent.ACTION_PROCESS_TEXT -> intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
            else -> null
        } ?: return null
        return raw.lineSequence().firstOrNull { it.isNotBlank() }?.trim()?.take(80)?.ifBlank { null }
    }
}

@Composable
private fun LookupPanel(query: String, nonce: Int, onClose: () -> Unit) {
    val navController = rememberNavController()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.35f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClose
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                // Swallow taps so only the scrim closes the panel.
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            tonalElevation = 2.dp
        ) {
            NavHost(navController = navController, startDestination = "lookup") {
                composable("lookup") {
                    LookupResults(
                        query = query,
                        nonce = nonce,
                        onWordClick = { id -> navController.navigate(Screen.Detail.createRoute(id)) }
                    )
                }
                composable(
                    route = Screen.Detail.route,
                    arguments = listOf(navArgument("entryId") { type = NavType.LongType })
                ) {
                    DetailScreen(onNavigateBack = { navController.popBackStack() })
                }
            }
        }
    }

    // Composed AFTER the NavHost, so its callback is registered later and is
    // asked first: system back closes the panel even from the word screen,
    // instead of stepping back to the result list.
    BackHandler(onBack = onClose)

    // A new selection while the panel is open starts again from its results.
    LaunchedEffect(nonce) {
        if (nonce > 0) navController.popBackStack("lookup", inclusive = false)
    }
}

@Composable
private fun LookupResults(
    query: String,
    nonce: Int,
    onWordClick: (Long) -> Unit,
    viewModel: SearchViewModel = hiltViewModel()
) {
    val tr = rememberTr()
    val results by viewModel.searchResults.collectAsState()
    val searching by viewModel.isSearching.collectAsState()
    var autoOpened by remember(nonce) { mutableStateOf(false) }

    LaunchedEffect(query, nonce) { viewModel.onQueryChange(query) }

    // One answer needs no list: go straight to the word, where the card is
    // one tap away. Only once per selection, so the arrow back to the list
    // does not bounce forward again.
    LaunchedEffect(results, searching) {
        if (!autoOpened && !searching && results.size == 1) {
            autoOpened = true
            viewModel.onWordClicked(results.first())
            onWordClick(results.first().primaryId)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = query,
            fontSize = 20.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
        )
        Divider()
        when {
            results.isEmpty() && searching -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            results.isEmpty() -> Text(
                tr("Brak wyników.", "No results.", "見つかりませんでした。"),
                modifier = Modifier.padding(16.dp)
            )
            else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(results, key = { it.primaryId }) { entry ->
                    MergedWordEntryRow(
                        entry = entry,
                        highlightQuery = "",
                        isEnglish = LocalIsEnglish.current,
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
