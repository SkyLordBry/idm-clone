package com.antigem.idmclone.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Card
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.antigem.idmclone.download.FileUtils
import com.antigem.idmclone.util.ThemeMode
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(navController: NavController, viewModel: SettingsViewModel = viewModel()) {
    val settings by viewModel.settings.collectAsState()
    val context = LocalContext.current
    val scroll = rememberScrollState()

    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            viewModel.update { it.copy(downloadDirUri = uri.toString()) }
        }
    }

    Scaffold(topBar = { TopAppBar(title = { Text("Settings") }) }) { padding ->
        Column(
            Modifier.fillMaxWidth().verticalScroll(scroll).padding(padding).padding(12.dp)
        ) {
            Section("Appearance") {
                Label("Theme")
                Row {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.theme == mode.name,
                            onClick = { viewModel.update { it.copy(theme = mode.name) } },
                            label = { Text(mode.name.lowercase()) },
                            modifier = Modifier.padding(end = 6.dp)
                        )
                    }
                }
            }

            Section("General") {
                IntSlider(
                    "Simultaneous downloads", settings.maxConcurrent, 1..30,
                    "up to 30"
                ) { viewModel.update { s -> s.copy(maxConcurrent = it) } }
                IntSlider(
                    "Parts per download", settings.maxParts, 1..32,
                    "multi-part speeds things up"
                ) { viewModel.update { s -> s.copy(maxParts = it) } }
                IntField(
                    "Speed limit (KB/s, 0 = unlimited)", settings.speedLimitKb
                ) { viewModel.update { s -> s.copy(speedLimitKb = it) } }
                Toggle("Wi-Fi only", settings.wifiOnly) {
                    viewModel.update { s -> s.copy(wifiOnly = it) }
                }
                Toggle("Notifications", settings.notifications) {
                    viewModel.update { s -> s.copy(notifications = it) }
                }
                Toggle("Sound on completion", settings.soundOnComplete) {
                    viewModel.update { s -> s.copy(soundOnComplete = it) }
                }
                Toggle("Vibrate on completion", settings.vibrateOnComplete) {
                    viewModel.update { s -> s.copy(vibrateOnComplete = it) }
                }
                Toggle("Calculate MD5 checksum", settings.calculateChecksum) {
                    viewModel.update { s -> s.copy(calculateChecksum = it) }
                }
                Toggle("Hide downloaded files from gallery", settings.hideFiles) {
                    viewModel.update { s -> s.copy(hideFiles = it) }
                }
            }

            Section("Download folder") {
                Text(
                    FileUtils.folderLabel(context, settings.downloadDirUri),
                    style = MaterialTheme.typography.bodySmall
                )
                TextButtonRow("Choose folder (SD card via SAF)") { pickFolder.launch(null) }
                TextButtonRow("Use default folder") {
                    viewModel.update { it.copy(downloadDirUri = "") }
                }
            }

            Section("Advanced") {
                IntField("Retries", settings.retryCount) {
                    viewModel.update { s -> s.copy(retryCount = it) }
                }
                IntField("Retry delay (seconds)", settings.retryDelaySec) {
                    viewModel.update { s -> s.copy(retryDelaySec = it) }
                }
                TextField("User-Agent", settings.userAgent) {
                    viewModel.update { s -> s.copy(userAgent = it) }
                }
                Toggle("Use proxy", settings.proxyEnabled) {
                    viewModel.update { s -> s.copy(proxyEnabled = it) }
                }
                if (settings.proxyEnabled) {
                    TextField("Proxy host", settings.proxyHost) {
                        viewModel.update { s -> s.copy(proxyHost = it) }
                    }
                    IntField("Proxy port", settings.proxyPort) {
                        viewModel.update { s -> s.copy(proxyPort = it) }
                    }
                    TextField("Proxy user", settings.proxyUser) {
                        viewModel.update { s -> s.copy(proxyUser = it) }
                    }
                    TextField("Proxy password", settings.proxyPass) {
                        viewModel.update { s -> s.copy(proxyPass = it) }
                    }
                }
            }

            Section("Browser") {
                Toggle("Incognito (no history)", settings.incognito) {
                    viewModel.update { s -> s.copy(incognito = it) }
                }
                Toggle("Ad blocker", settings.adBlocker) {
                    viewModel.update { s -> s.copy(adBlocker = it) }
                }
            }

            Section("Scheduler") {
                TextButtonRow("Manage scheduled downloads") { navController.navigate("scheduler") }
            }

            Text(
                "Disclaimer: only download content you have the right to. " +
                    "YouTube is not supported.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 16.dp)
            )
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Column(Modifier.padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp))
}

@Composable
private fun Toggle(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun IntSlider(
    title: String, value: Int, range: IntRange, subtitle: String, onChange: (Int) -> Unit
) {
    Label("$title: $value")
    Text(subtitle, style = MaterialTheme.typography.bodySmall)
    Slider(
        value = value.toFloat(),
        onValueChange = { onChange(it.roundToInt()) },
        valueRange = range.first.toFloat()..range.last.toFloat(),
        steps = (range.last - range.first) - 1,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun IntField(title: String, value: Int, onChange: (Int) -> Unit) {
    OutlinedTextField(
        value = value.toString(),
        onValueChange = { onChange(it.toIntOrNull() ?: 0) },
        label = { Text(title) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
    )
}

@Composable
private fun TextField(title: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(title) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
    )
}

@Composable
private fun TextButtonRow(title: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, modifier = Modifier.weight(1f))
        androidx.compose.material3.Icon(Icons.Default.ChevronRight, null)
    }
}

@Composable
private fun DividerSpacer() {
    Divider(Modifier.padding(vertical = 4.dp))
}
