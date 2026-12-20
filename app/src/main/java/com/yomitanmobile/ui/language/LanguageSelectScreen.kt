package com.yomitanmobile.ui.language

import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.yomitanmobile.domain.model.AppLanguage
import com.yomitanmobile.ui.common.rememberTr
import com.yomitanmobile.ui.common.LocalIsEnglish

/**
 * First-run language picker.
 *
 * Shown once, before the dictionary setup, because the answer decides what
 * setup then offers to download. It is not a preference among preferences:
 * the whole app — search, cards, the text scanner — is built around one
 * language at a time, so this is the question that has to be answered before
 * anything else can be.
 */
@Composable
fun LanguageSelectScreen(
    onLanguageChosen: () -> Unit,
    viewModel: LanguageSelectViewModel = hiltViewModel()
) {
    val saved by viewModel.saved.collectAsState()
    val isEnglish = LocalIsEnglish.current
    val tr = rememberTr()

    LaunchedEffect(saved) {
        if (saved) onLanguageChosen()
    }

    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = tr("Czego się uczysz?", "What are you learning?", "何を勉強しますか？"),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = tr(
                    "Wybór decyduje o słownikach, wyszukiwaniu i formacie fiszek. " +
                        "Możesz go później zmienić w ustawieniach.",
                    "This decides the dictionaries, the search, and the card format. " +
                        "You can change it later in settings.", "ここで選んだ言語で、辞書、検索、カードの形式が決まります。あとで設定から変更できます。"
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(32.dp))

            LanguageCard(
                flag = "🇯🇵",
                title = tr("Japoński", "Japanese", "日本語"),
                subtitle = tr(
                    "Kanji, furigana, akcent tonalny, poziomy JLPT. Znaczenia po angielsku.",
                    "Kanji, furigana, pitch accent, JLPT levels. English meanings.", "漢字、ふりがな、ピッチアクセント、JLPTレベル。意味は英語。"),
                onClick = { viewModel.choose(AppLanguage.JAPANESE) }
            )
            Spacer(modifier = Modifier.height(16.dp))
            LanguageCard(
                flag = "🇬🇧",
                title = tr("Angielski", "English", "英語"),
                subtitle = tr(
                    "Znaczenia po polsku, wymowa IPA, przykłady zdań z tłumaczeniem.",
                    "Polish meanings, IPA pronunciation, example sentences with translations.", "ポーランド語の意味、IPA発音、訳付きの例文。"),
                onClick = { viewModel.choose(AppLanguage.ENGLISH) }
            )
            Spacer(modifier = Modifier.height(16.dp))
            LanguageCard(
                flag = "🇪🇸",
                title = tr("Hiszpański", "Spanish", "スペイン語"),
                subtitle = tr(
                    "Znaczenia po angielsku, wymowa IPA, formy odmienione (hablando → hablar).",
                    "English meanings, IPA pronunciation, inflected forms (hablando → hablar).", "英語の意味、IPA発音、活用形（hablando → hablar）。"),
                onClick = { viewModel.choose(AppLanguage.SPANISH) }
            )
        }
    }
}

@Composable
private fun LanguageCard(
    flag: String,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = flag, fontSize = 40.sp)
            Spacer(modifier = Modifier.width(20.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
