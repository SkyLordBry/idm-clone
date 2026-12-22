package com.antigem.idmclone.ui.downloads

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.launch

@Composable
fun AddDownloadDialog(
    initialUrl: String,
    viewModel: DownloadsViewModel,
    onDismiss: () -> Unit
) {
    var url by remember { mutableStateOf(initialUrl) }
    var name by remember { mutableStateOf("") }
    var referer by remember { mutableStateOf("") }
    var headers by remember { mutableStateOf("") }
    var parts by remember { mutableStateOf("8") }
    var showAdvanced by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val text = context.contentResolver.openInputStream(uri)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                text.lines().firstOrNull { it.isNotBlank() }?.let { url = it.trim() }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add download") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Link (http, https, magnet)") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 4
                )
                Row {
                    TextButton(onClick = { viewModel.clipboardText()?.let { url = it.trim() } }) {
                        Text("Paste from clipboard")
                    }
                    TextButton(onClick = { pickFile.launch("text/*") }) {
                        Text("Import file")
                    }
                }
                TextButton(onClick = { showAdvanced = !showAdvanced }) {
                    Text(if (showAdvanced) "Hide advanced" else "Advanced options")
                }
                if (showAdvanced) {
                    OutlinedTextField(
                        value = name, onValueChange = { name = it },
                        label = { Text("File name (optional)") },
                        modifier = Modifier.fillMaxWidth(), singleLine = true
                    )
                    OutlinedTextField(
                        value = referer, onValueChange = { referer = it },
                        label = { Text("Referer") },
                        modifier = Modifier.fillMaxWidth(), singleLine = true
                    )
                    OutlinedTextField(
                        value = headers, onValueChange = { headers = it },
                        label = { Text("Headers (JSON)") },
                        placeholder = { Text("{\"Authorization\":\"Bearer ...\"}", overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2, maxLines = 3
                    )
                    OutlinedTextField(
                        value = parts, onValueChange = { parts = it },
                        label = { Text("Parts per download (1–32)") },
                        modifier = Modifier.fillMaxWidth(), singleLine = true
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                viewModel.add(
                    url = url,
                    fileName = name,
                    referer = referer,
                    headers = headers,
                    parts = parts.toIntOrNull() ?: 8
                )
                onDismiss()
            }) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
