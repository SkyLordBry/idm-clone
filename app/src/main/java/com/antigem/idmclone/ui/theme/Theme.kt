package com.antigem.idmclone.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.antigem.idmclone.download.DownloadManager
import com.antigem.idmclone.util.ThemeMode

@Composable
fun IdmTheme(content: @Composable () -> Unit) {
    val themeName by DownloadManager.settings.flow
        .collectAsState(initial = ThemeMode.SYSTEM.name)

    val dark = when (themeName) {
        ThemeMode.DARK.name -> true
        ThemeMode.LIGHT.name -> false
        else -> isSystemInDarkTheme()
    }

    val colors = if (dark) {
        darkColorScheme(
            primary = androidx.compose.ui.graphics.Color(0xFF8CAAFF),
            secondary = androidx.compose.ui.graphics.Color(0xFF4DD0E1)
        )
    } else {
        lightColorScheme(
            primary = androidx.compose.ui.graphics.Color(0xFF2962FF),
            secondary = androidx.compose.ui.graphics.Color(0xFF00B0FF)
        )
    }

    MaterialTheme(colorScheme = colors, content = content)
}
