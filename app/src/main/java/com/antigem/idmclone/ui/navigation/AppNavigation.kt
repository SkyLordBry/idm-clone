package com.antigem.idmclone.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.antigem.idmclone.ui.browser.BrowserScreen
import com.antigem.idmclone.ui.downloads.DownloadsScreen
import com.antigem.idmclone.ui.scheduler.SchedulerScreen
import com.antigem.idmclone.ui.settings.SettingsScreen
import com.antigem.idmclone.ui.torrent.TorrentScreen

private data class Destination(val route: String, val label: String, val icon: @Composable () -> Unit)

@Composable
fun AppNavigation() {
    val navController = rememberNavController()
    val items = listOf(
        Destination("downloads", "Downloads", { Icon(Icons.Default.Download, null) }),
        Destination("browser", "Browser", { Icon(Icons.Default.Language, null) }),
        Destination("torrents", "Torrents", { Icon(Icons.Default.Download, null) }),
        Destination("scheduler", "Scheduler", { Icon(Icons.Default.Timer, null) }),
        Destination("settings", "Settings", { Icon(Icons.Default.Settings, null) })
    )

    Scaffold(bottomBar = {
        NavigationBar {
            val current = navController.currentBackStackEntryAsState().value?.destination
            items.forEach { item ->
                NavigationBarItem(
                    selected = current?.hierarchy?.any { it.route == item.route } == true,
                    onClick = {
                        navController.navigate(item.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    icon = item.icon,
                    label = { Text(item.label) }
                )
            }
        }
    }) { padding ->
        NavHost(
            navController = navController,
            startDestination = "downloads",
            modifier = Modifier.padding(padding)
        ) {
            composable("downloads") { DownloadsScreen() }
            composable("browser") { BrowserScreen() }
            composable("torrents") { TorrentScreen() }
            composable("scheduler") { SchedulerScreen() }
            composable("settings") { SettingsScreen(navController) }
        }
    }
}
