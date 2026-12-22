package com.antigem.idmclone.ui.browser

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.antigem.idmclone.data.AppSettings
import com.antigem.idmclone.data.BookmarkEntity
import com.antigem.idmclone.data.HistoryEntity
import com.antigem.idmclone.download.DownloadManager
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.ByteArrayInputStream

class BrowserViewModel(application: Application) : AndroidViewModel(application) {
    class Tab(val webView: WebView) {
        var title by mutableStateOf("New tab")
        var url by mutableStateOf("about:blank")
    }

    var tabs by mutableStateOf(listOf<Tab>())
    var currentIndex by mutableStateOf(0)
    var addressBar by mutableStateOf("https://")
    var showBookmarks by mutableStateOf(false)
    var showHistory by mutableStateOf(false)

    val bookmarks = DownloadManager.repo.observeBookmarks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val history = DownloadManager.repo.observeHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var settings = AppSettings()

    init {
        viewModelScope.launch { DownloadManager.settings.flow.collect { settings = it } }
        newTab()
    }

    private val currentTab: Tab? get() = tabs.getOrNull(currentIndex)

    fun newTab() {
        val webView = WebView(getApplication<Application>().applicationContext)
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            useWideViewPort = true
            loadWithOverviewMode = true
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            mediaPlaybackRequiresUserGesture = false
        }
        val tab = Tab(webView)
        webView.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                tab.url = url ?: "about:blank"
                if (currentIndex == tabs.indexOf(tab)) addressBar = tab.url
            }

            override fun onPageFinished(view: WebView, url: String) {
                tab.title = view.title?.ifBlank { url } ?: url
                tab.url = url
                if (currentIndex == tabs.indexOf(tab)) addressBar = url
                if (!settings.incognito && url.startsWith("http")) {
                    viewModelScope.launch {
                        DownloadManager.repo.addHistory(
                            HistoryEntity(title = tab.title, url = url)
                        )
                    }
                }
            }

            override fun shouldOverrideUrlLoading(
                view: WebView, request: WebResourceRequest
            ): Boolean {
                val url = request.url.toString()
                return if (isDownload(url)) {
                    DownloadManager.enqueue(
                        com.antigem.idmclone.data.DownloadEntity(
                            url = url,
                            fileName = FileName.from(url),
                            filePath = "",
                            referer = tab.url
                        )
                    )
                    true
                } else false
            }

            override fun shouldInterceptRequest(
                view: WebView, request: WebResourceRequest
            ): WebResourceResponse? {
                val host = request.url.host ?: ""
                return if (settings.adBlocker && AD_HOSTS.any { host.endsWith(it) }) {
                    WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(ByteArray(0)))
                } else {
                    super.shouldInterceptRequest(view, request)
                }
            }
        }
        webView.setDownloadListener { url, userAgent, _, mimeType, _ ->
            if (url.startsWith("http") || url.startsWith("magnet")) {
                DownloadManager.enqueue(
                    com.antigem.idmclone.data.DownloadEntity(
                        url = url,
                        fileName = FileName.from(url),
                        filePath = "",
                        mimeType = mimeType,
                        userAgent = userAgent
                    )
                )
            }
        }
        webView.loadUrl("about:blank")
        tabs = tabs + tab
        currentIndex = tabs.lastIndex
    }

    fun closeTab(index: Int) {
        if (tabs.size == 1) return
        val removed = tabs[index]
        removed.webView.destroy()
        tabs = tabs.filterIndexed { i, _ -> i != index }
        if (currentIndex >= tabs.size) currentIndex = tabs.lastIndex
    }

    fun selectTab(index: Int) {
        currentIndex = index
        tabs.getOrNull(index)?.let { addressBar = it.url }
    }

    fun load(input: String) {
        val url = when {
            input.startsWith("http://") || input.startsWith("https://") ||
                input.startsWith("magnet:") -> input
            input.contains('.') -> "https://$input"
            input.isBlank() -> "https://www.google.com"
            else -> "https://www.google.com/search?q=" + Uri.encode(input)
        }
        addressBar = url
        currentTab?.webView?.loadUrl(url)
    }

    fun setAddress(value: String) { addressBar = value }
    fun goBack() = currentTab?.webView?.goBack()
    fun goForward() = currentTab?.webView?.goForward()
    fun reload() = currentTab?.webView?.reload()
    fun home() = load("https://www.google.com")

    fun addBookmark() {
        val tab = currentTab ?: return
        viewModelScope.launch {
            DownloadManager.repo.addBookmark(
                BookmarkEntity(title = tab.title, url = tab.url)
            )
        }
    }

    fun deleteBookmark(item: BookmarkEntity) = viewModelScope.launch {
        DownloadManager.repo.deleteBookmark(item)
    }

    fun clearHistory() = viewModelScope.launch { DownloadManager.repo.clearHistory() }

    fun setBookmarksVisible(value: Boolean) { showBookmarks = value }
    fun setHistoryVisible(value: Boolean) { showHistory = value }

    fun toggleIncognito() = viewModelScope.launch {
        DownloadManager.settings.update { it.copy(incognito = !it.incognito) }
    }

    private fun isDownload(url: String): Boolean {
        if (url.startsWith("magnet:")) return true
        val name = Uri.parse(url).lastPathSegment ?: return false
        val ext = name.substringAfterLast('.', "").lowercase()
        return ext in DOWNLOAD_EXTENSIONS
    }

    private object FileName {
        fun from(url: String): String = com.antigem.idmclone.download.FileUtils.fileNameFromUrl(url)
    }

    companion object {
        private val DOWNLOAD_EXTENSIONS = setOf(
            "zip", "rar", "7z", "tar", "gz", "bz2", "xz", "iso",
            "mp4", "mkv", "avi", "mov", "webm", "flv", "m4v",
            "mp3", "m4a", "flac", "wav", "ogg", "aac",
            "pdf", "apk", "exe", "msi", "deb", "doc", "docx", "xls", "xlsx", "ppt", "pptx"
        )
        private val AD_HOSTS = listOf(
            "doubleclick.net", "googlesyndication.com", "googleadservices.com",
            "adservice.google.com", "facebook.net", "ads.twitter.com", "adnxs.com"
        )
    }
}
