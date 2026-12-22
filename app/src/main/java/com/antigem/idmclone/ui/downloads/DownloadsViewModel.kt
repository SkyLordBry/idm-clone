package com.antigem.idmclone.ui.downloads

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.antigem.idmclone.data.DownloadEntity
import com.antigem.idmclone.download.DownloadManager
import com.antigem.idmclone.download.FileUtils
import com.antigem.idmclone.util.SortMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class DownloadsViewModel(application: Application) : AndroidViewModel(application) {
    val downloads = DownloadManager.repo.observeDownloads()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val settings = DownloadManager.settings.flow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    var query by mutableStateOf("")
    var tab by mutableStateOf(0)
    var sortMode by mutableStateOf(SortMode.DATE_DESC)

    fun setQuery(value: String) { query = value }
    fun setTab(value: Int) { tab = value }
    fun setSort(value: SortMode) { sortMode = value }

    fun add(url: String, fileName: String?, referer: String?, headers: String?, parts: Int) {
        val trimmed = url.trim()
        if (trimmed.isBlank()) return
        DownloadManager.enqueue(
            DownloadEntity(
                url = trimmed,
                fileName = fileName?.takeIf { it.isNotBlank() } ?: FileUtils.fileNameFromUrl(trimmed),
                filePath = "",
                parts = parts.coerceIn(1, 32),
                referer = referer?.takeIf { it.isNotBlank() },
                headers = headers?.takeIf { it.isNotBlank() }
            )
        )
    }

    fun clipboardText(): String? = runCatching {
        val manager = getApplication<Application>()
            .getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        manager.primaryClip?.getItemAt(0)?.text?.toString()
    }.getOrNull()

    fun importFromUri(uri: Uri) = viewModelScope.launch(Dispatchers.IO) {
        runCatching {
            val text = getApplication<Application>().contentResolver.openInputStream(uri)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            text.lines()
                .map { it.trim() }
                .filter { it.startsWith("http://", true) || it.startsWith("https://", true) }
                .forEach { add(it, null, null, null, 8) }
        }
    }

    suspend fun exportLinks(): Uri? = withContext(Dispatchers.IO) {
        val body = downloads.value.joinToString("\n") { it.url }
        val file = File(FileUtils.defaultFolder(getApplication()), "idm-links.txt")
        runCatching {
            file.writeText(body)
            FileProvider.getUriForFile(
                getApplication(), "${getApplication<Application>().packageName}.fileprovider", file
            )
        }.getOrNull()
    }

    fun pause(id: Long) = DownloadManager.pause(id)
    fun resume(id: Long) = DownloadManager.resume(id)
    fun cancel(id: Long) = DownloadManager.cancel(id)
    fun remove(id: Long) = DownloadManager.remove(id)
    fun retry(id: Long) = DownloadManager.retry(id)
    fun startAll() = DownloadManager.startAll()
    fun pauseAll() = DownloadManager.pauseAll()
    fun removeAll() = DownloadManager.removeAll()
    fun removeCompleted() = DownloadManager.removeCompleted()

    fun open(context: Context, item: DownloadEntity) {
        val uri = uriFor(context, item) ?: return
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, item.mimeType ?: "*/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { context.startActivity(intent) }
    }

    fun share(context: Context, item: DownloadEntity) {
        val uri = uriFor(context, item) ?: return
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = item.mimeType ?: "*/*"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Share file"))
        }
    }

    private fun uriFor(context: Context, item: DownloadEntity): Uri? = runCatching {
        if (item.filePath.startsWith("content://")) Uri.parse(item.filePath)
        else FileProvider.getUriForFile(
            context, "${context.packageName}.fileprovider", File(item.filePath)
        )
    }.getOrNull()
}
