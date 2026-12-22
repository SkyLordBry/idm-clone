package com.antigem.idmclone.ui.browser

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import android.webkit.WebView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(viewModel: BrowserViewModel = viewModel()) {
    val context = LocalContext.current
    val index = viewModel.currentIndex
    val tab = viewModel.tabs.getOrNull(index)
    val address = viewModel.addressBar
    val bookmarks by viewModel.bookmarks.collectAsState()
    val history by viewModel.history.collectAsState()

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(8.dp)) {
            OutlinedTextField(
                value = address,
                onValueChange = { viewModel.setAddress(it) },
                modifier = Modifier.weight(1f),
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go
                ),
                keyboardActions = KeyboardActions(onGo = { viewModel.load(address) })
            )
            IconButton(onClick = { viewModel.load(address) }) {
                Icon(Icons.Default.PlayArrow, "Go")
            }
        }

        LazyRow(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            items(viewModel.tabs, key = { it.webView.hashCode() }) { item ->
                FilterChip(
                    selected = viewModel.tabs.indexOf(item) == index,
                    onClick = { viewModel.selectTab(viewModel.tabs.indexOf(item)) },
                    label = { Text(item.title.take(24)) },
                    trailingIcon = {
                        IconButton(onClick = {
                            viewModel.closeTab(viewModel.tabs.indexOf(item))
                        }) { Icon(Icons.Default.Close, "Close tab") }
                    },
                    modifier = Modifier.padding(end = 4.dp)
                )
            }
        }

        key(index) {
            AndroidView(
                factory = {
                    tab?.webView ?: WebView(context).apply { loadUrl("about:blank") }
                },
                modifier = Modifier.fillMaxWidth().weight(1f)
            )
        }

        BottomAppBar {
            IconButton(onClick = { viewModel.goBack() }) { Icon(Icons.Default.ArrowBack, "Back") }
            IconButton(onClick = { viewModel.goForward() }) { Icon(Icons.Default.ArrowForward, "Forward") }
            IconButton(onClick = { viewModel.reload() }) { Icon(Icons.Default.Refresh, "Reload") }
            IconButton(onClick = { viewModel.home() }) { Icon(Icons.Default.Home, "Home") }
            IconButton(onClick = { viewModel.newTab() }) { Icon(Icons.Default.Add, "New tab") }
            IconButton(onClick = { viewModel.addBookmark() }) { Icon(Icons.Default.Save, "Bookmark") }
            IconButton(onClick = { viewModel.setBookmarksVisible(true) }) {
                Icon(Icons.Default.Save, "Bookmarks")
            }
            IconButton(onClick = { viewModel.setHistoryVisible(true) }) {
                Icon(Icons.Default.History, "History")
            }
            IconButton(onClick = { viewModel.toggleIncognito() }) {
                Icon(Icons.Default.VisibilityOff, "Incognito")
            }
        }
    }

    if (viewModel.showBookmarks) {
        AlertDialog(
            onDismissRequest = { viewModel.setBookmarksVisible(false) },
            title = { Text("Bookmarks") },
            text = {
                LazyColumn {
                    items(bookmarks) { bookmark ->
                        Row(Modifier.fillMaxWidth().padding(8.dp)) {
                            TextButton(
                                onClick = {
                                    viewModel.load(bookmark.url)
                                    viewModel.setBookmarksVisible(false)
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text(bookmark.title) }
                            IconButton(onClick = { viewModel.deleteBookmark(bookmark) }) {
                                Icon(Icons.Default.Delete, "Delete bookmark")
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.setBookmarksVisible(false) }) { Text("Close") }
            }
        )
    }

    if (viewModel.showHistory) {
        AlertDialog(
            onDismissRequest = { viewModel.setHistoryVisible(false) },
            title = {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text("History", modifier = Modifier.weight(1f))
                    TextButton(onClick = { viewModel.clearHistory() }) { Text("Clear") }
                }
            },
            text = {
                LazyColumn {
                    items(history) { entry ->
                        TextButton(
                            onClick = {
                                viewModel.load(entry.url)
                                viewModel.setHistoryVisible(false)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(entry.title.take(60)) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.setHistoryVisible(false) }) { Text("Close") }
            }
        )
    }
}
