package com.antigem.idmclone.ui.torrent

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TorrentScreen() {
    var target by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }

    Scaffold(topBar = { TopAppBar(title = { Text("Torrents") }) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("BitTorrent downloads", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Magnet links, .torrent URLs and local .torrent files are supported by " +
                            "1DM+. This open-source rebuild currently ships the interface and " +
                            "entry points only — integrate a torrent library to enable transfers.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
            OutlinedTextField(
                value = target,
                onValueChange = { target = it },
                label = { Text("Magnet link or .torrent URL") },
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                minLines = 2
            )
            Row(Modifier.padding(top = 8.dp)) {
                Button(onClick = { message = TorrentManager.add(target) }) {
                    Text("Add torrent")
                }
            }
            if (message.isNotBlank()) {
                Text(message, modifier = Modifier.padding(top = 12.dp))
            }
        }
    }
}
