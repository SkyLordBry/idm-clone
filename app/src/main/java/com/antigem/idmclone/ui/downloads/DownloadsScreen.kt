package com.antigem.idmclone.ui.downloads

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.antigem.idmclone.data.DownloadEntity
import com.antigem.idmclone.download.DownloadManager
import com.antigem.idmclone.util.IntentBus
import com.antigem.idmclone.util.SortMode
import com.antigem.idmclone.util.Status
import com.antigem.idmclone.util.formatBytes
import com.antigem.idmclone.util.formatSpeed
import kotlinx.coroutines.launch

private val TABS = listOf("All", "Downloading", "Completed")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(viewModel: DownloadsViewModel = viewModel()) {
    val items by viewModel.downloads.collectAsState()
    val query = viewModel.query
    val tab = viewModel.tab
    val sortMode = viewModel.sortMode

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var addUrl by remember { mutableStateOf<String?>(null) }
    var sortExpanded by remember { mutableStateOf(false) }
    var moreExpanded by remember { mutableStateOf(false) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) viewModel.importFromUri(uri)
    }

    LaunchedEffect(Unit) {
        IntentBus.incomingUrl.collect { addUrl = it }
    }

    val visible = remember(items, query, tab, sortMode) {
        val filtered = items.filter { item ->
            val matchesTab = when (tab) {
                1 -> item.isActive
                2 -> item.status == Status.COMPLETED
                else -> true
            }
            matchesTab && (query.isBlank() || item.fileName.contains(query, true) ||
                item.url.contains(query, true))
        }
        when (sortMode) {
            SortMode.DATE_DESC -> filtered.sortedByDescending { it.createdAt }
            SortMode.DATE_ASC -> filtered.sortedBy { it.createdAt }
            SortMode.NAME_ASC -> filtered.sortedBy { it.fileName.lowercase() }
            SortMode.NAME_DESC -> filtered.sortedByDescending { it.fileName.lowercase() }
            SortMode.SIZE_DESC -> filtered.sortedByDescending { it.totalBytes }
            SortMode.SIZE_ASC -> filtered.sortedBy { it.totalBytes }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Downloads") },
                actions = {
                    IconButton(onClick = { sortExpanded = true }) {
                        Icon(Icons.Default.Sort, "Sort")
                    }
                    DropdownMenu(sortExpanded, onDismissRequest = { sortExpanded = false }) {
                        SortMode.entries.forEach { mode ->
                            DropdownMenuItem(
                                text = { Text(mode.name.replace('_', ' ')) },
                                onClick = { viewModel.setSort(mode); sortExpanded = false }
                            )
                        }
                    }
                    IconButton(onClick = { viewModel.startAll() }) {
                        Icon(Icons.Default.PlayArrow, "Start all")
                    }
                    IconButton(onClick = { viewModel.pauseAll() }) {
                        Icon(Icons.Default.Pause, "Pause all")
                    }
                    IconButton(onClick = { moreExpanded = true }) {
                        Icon(Icons.Default.MoreVert, "More")
                    }
                    DropdownMenu(moreExpanded, onDismissRequest = { moreExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text("Remove completed") },
                            onClick = { viewModel.removeCompleted(); moreExpanded = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Remove all") },
                            onClick = { viewModel.removeAll(); moreExpanded = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Import links from file") },
                            onClick = { importLauncher.launch("text/*"); moreExpanded = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Export links") },
                            onClick = {
                                scope.launch {
                                    val uri = viewModel.exportLinks() ?: return@launch
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    runCatching {
                                        context.startActivity(Intent.createChooser(intent, "Export links"))
                                    }
                                }
                                moreExpanded = false
                            }
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { addUrl = "" }) {
                Icon(Icons.Default.Download, "Add download")
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(
                value = query,
                onValueChange = { viewModel.setQuery(it) },
                label = { Text("Search downloads") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
            )
            TabRow(selectedTabIndex = tab) {
                TABS.forEachIndexed { index, label ->
                    Tab(selected = tab == index, onClick = { viewModel.setTab(index) }) {
                        Text(label, modifier = Modifier.padding(8.dp))
                    }
                }
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp)
            ) {
                items(visible, key = { it.id }) { download ->
                    DownloadRow(download, viewModel)
                }
            }
        }
    }

    addUrl?.let { initial ->
        AddDownloadDialog(
            initialUrl = initial,
            viewModel = viewModel,
            onDismiss = { addUrl = null }
        )
    }
}

@Composable
private fun DownloadRow(item: DownloadEntity, viewModel: DownloadsViewModel) {
    val context = LocalContext.current
    val speed = DownloadManager.speed(item.id)
    val percent = (item.progress * 100).toInt().coerceIn(0, 100)

    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(Modifier.padding(12.dp)) {
            Text(
                item.fileName,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                item.url,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { item.progress },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                Text("$percent%", style = MaterialTheme.typography.labelSmall)
                Text(
                    "  ${formatBytes(item.downloadedBytes)} / " +
                        (if (item.totalBytes > 0) formatBytes(item.totalBytes) else "?"),
                    style = MaterialTheme.typography.labelSmall
                )
                Spacer(Modifier.weight(1f))
                Text(
                    when (item.status) {
                        Status.COMPLETED -> "Done"
                        Status.DOWNLOADING -> formatSpeed(speed)
                        else -> item.status
                    },
                    style = MaterialTheme.typography.labelSmall
                )
            }
            if (item.error != null) {
                Text(
                    item.error,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2
                )
            }
            Row(modifier = Modifier.fillMaxWidth()) {
                when (item.status) {
                    Status.DOWNLOADING, Status.QUEUED, Status.PENDING, Status.WAITING -> {
                        IconButton(onClick = { viewModel.pause(item.id) }) {
                            Icon(Icons.Default.Pause, "Pause")
                        }
                        IconButton(onClick = { viewModel.cancel(item.id) }) {
                            Icon(Icons.Default.Delete, "Cancel")
                        }
                    }
                    Status.PAUSED -> {
                        IconButton(onClick = { viewModel.resume(item.id) }) {
                            Icon(Icons.Default.PlayArrow, "Resume")
                        }
                        IconButton(onClick = { viewModel.remove(item.id) }) {
                            Icon(Icons.Default.Delete, "Remove")
                        }
                    }
                    Status.FAILED -> {
                        IconButton(onClick = { viewModel.retry(item.id) }) {
                            Icon(Icons.Default.Refresh, "Retry")
                        }
                        IconButton(onClick = { viewModel.remove(item.id) }) {
                            Icon(Icons.Default.Delete, "Remove")
                        }
                    }
                    Status.COMPLETED -> {
                        IconButton(onClick = { viewModel.open(context, item) }) {
                            Icon(Icons.Default.OpenInNew, "Open")
                        }
                        IconButton(onClick = { viewModel.share(context, item) }) {
                            Icon(Icons.Default.Share, "Share")
                        }
                        IconButton(onClick = { viewModel.remove(item.id) }) {
                            Icon(Icons.Default.Delete, "Delete")
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                if (item.checksum != null) {
                    Text(
                        "MD5 ${item.checksum}",
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
