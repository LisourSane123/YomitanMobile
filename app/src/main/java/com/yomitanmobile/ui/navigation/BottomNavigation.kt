package com.yomitanmobile.ui.navigation

import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.yomitanmobile.ui.common.tr
import com.yomitanmobile.ui.download.DownloadQueueStrip

enum class BottomDestination(
    val screen: Screen,
    val icon: ImageVector,
    val pl: String,
    val en: String,
    val ja: String
) {
    SEARCH(Screen.Search, Icons.Outlined.Search, "Szukaj", "Search", "検索"),
    TOOLS(Screen.Tools, Icons.Outlined.GridView, "Narzędzia", "Tools", "ツール"),
    SETTINGS(Screen.Settings, Icons.Outlined.Settings, "Ustawienia", "Settings", "設定")
}

/** Routes that show the bar. Anything deeper is a detail view and hides it. */
val BOTTOM_ROUTES: Set<String> = BottomDestination.entries.mapTo(HashSet()) { it.screen.route }

@Composable
fun AppBottomBar(navController: NavHostController, modifier: Modifier = Modifier) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    Column(modifier = modifier.fillMaxWidth()) {
        // Whatever is installing right now, visible from every tab — the point
        // of a background queue is that you can walk away from it.
        DownloadQueueStrip()
        NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
            for (destination in BottomDestination.entries) {
                val label = tr(destination.pl, destination.en, destination.ja)
                NavigationBarItem(
                    selected = currentRoute == destination.screen.route,
                    onClick = {
                        if (currentRoute != destination.screen.route) {
                            navController.navigate(destination.screen.route) {
                                // One entry per tab, and the back button always
                                // leads home rather than through a history of
                                // taps.
                                popUpTo(Screen.Search.route) {
                                    inclusive = destination == BottomDestination.SEARCH
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    },
                    icon = { Icon(destination.icon, contentDescription = label) },
                    label = { Text(label) }
                )
            }
        }
    }
}
