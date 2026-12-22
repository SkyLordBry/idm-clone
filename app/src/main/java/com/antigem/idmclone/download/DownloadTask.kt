package com.antigem.idmclone.download

import android.content.Context
import com.antigem.idmclone.data.AppSettings
import com.antigem.idmclone.data.DownloadEntity
import com.antigem.idmclone.util.Status
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okhttp3.Headers
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/**
 * Downloads one file. Uses up to [AppSettings.maxParts] parallel HTTP Range requests writing at
 * distinct offsets of the same RandomAccessFile. Pause keeps the connection position, cancel
 * aborts, and a restart resumes from the last byte recorded in the database.
 */
class DownloadTask(
    val id: Long,
    private val entity: DownloadEntity,
    private val settings: AppSettings,
    private val context: Context,
    private val callbacks: Callbacks
) {
    interface Callbacks {
        fun networkAllowed(): Boolean
        suspend fun onProgress(id: Long, downloaded: Long, total: Long, speedBps: Float)
        suspend fun onStatus(id: Long, status: String, error: String?, checksum: String?)
    }

    @Volatile var paused = false
    @Volatile var cancelled = false

    private val downloaded = AtomicLong(entity.downloadedBytes)
    private var total = entity.totalBytes
    private var supportsRange = false
    private val lastProgress = AtomicLong(0L)
    private val sampler = SpeedSampler()
    private val client: OkHttpClient = buildClient()

    suspend fun run() {
        try {
            val dest = FileUtils.createDestination(
                context, settings.downloadDirUri, entity.fileName, entity.mimeType
            )
            // Trim our byte count to what is actually on disk (file may have been deleted).
            val onDisk = dest.length()
            if (onDisk < downloaded.get()) downloaded.set(onDisk)

            while (!callbacks.networkAllowed() && !cancelled) {
                callbacks.onStatus(id, Status.WAITING, "Waiting for Wi-Fi", null)
                delay(2_000)
            }
            if (cancelled) return

            val probed = probe()
            if (total <= 0) total = probed.first
            supportsRange = probed.second

            var attempt = 0
            var lastError: String? = null
            while (attempt <= settings.retryCount && !cancelled) {
                try {
                    callbacks.onStatus(id, Status.DOWNLOADING, null, null)
                    val maxParts = entity.parts.takeIf { it > 0 } ?: settings.maxParts
                    if (supportsRange && total > 0 && maxParts > 1 &&
                        dest.supportsRandomAccess
                    ) {
                        downloadMultiPart(dest, maxParts)
                    } else {
                        downloadSingle(dest)
                    }
                    val checksum = if (settings.calculateChecksum) {
                        FileUtils.checksum(context, dest)
                    } else null
                    callbacks.onStatus(id, Status.COMPLETED, null, checksum)
                    return
                } catch (e: CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    lastError = t.message?.take(300) ?: t::class.java.simpleName
                    attempt++
                    if (attempt <= settings.retryCount && !cancelled) {
                        callbacks.onStatus(
                            id, Status.QUEUED,
                            "Retry $attempt/${settings.retryCount}: $lastError", null
                        )
                        delay(settings.retryDelaySec * 1_000L)
                    }
                }
            }
            if (!cancelled) callbacks.onStatus(id, Status.FAILED, lastError, null)
        } catch (e: CancellationException) {
            // stopped by user
        } catch (t: Throwable) {
            if (!cancelled) {
                callbacks.onStatus(id, Status.FAILED, t.message ?: t::class.java.simpleName, null)
            }
        } finally {
            SpeedLimiter.reset(id)
        }
    }

    fun pause() { paused = true }
    fun resume() { paused = false }
    fun stop() { cancelled = true }

    private fun buildClient(): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
        if (settings.proxyEnabled && settings.proxyHost.isNotBlank()) {
            builder.proxy(
                Proxy(Proxy.Type.HTTP, InetSocketAddress(settings.proxyHost, settings.proxyPort))
            )
            if (settings.proxyUser.isNotBlank()) {
                builder.proxyAuthenticator { _, response ->
                    val credentials = okhttp3.Credentials.basic(settings.proxyUser, settings.proxyPass)
                    response.request.newBuilder()
                        .header("Proxy-Authorization", credentials).build()
                }
            }
        }
        return builder.build()
    }

    private fun extraHeaders(): Map<String, String> {
        val raw = entity.headers ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            obj.keys().asSequence().associateWith { obj.getString(it) }
        }.getOrDefault(emptyMap())
    }

    private fun requestBuilder(range: String?): Request.Builder {
        val headers = Headers.Builder()
        headers["User-Agent"] = entity.userAgent?.takeIf { it.isNotBlank() } ?: settings.userAgent
        entity.referer?.takeIf { it.isNotBlank() }?.let { headers["Referer"] = it }
        extraHeaders().forEach { (k, v) -> headers[k] = v }
        range?.let { headers["Range"] = it }
        return Request.Builder().url(entity.url).headers(headers.build())
    }

    /** HEAD first, then a 1-byte GET when we need to confirm Range support. */
    private fun probe(): Pair<Long, Boolean> {
        runCatching {
            client.newCall(requestBuilder(null).head().build()).execute().use { resp ->
                if (resp.isSuccessful) {
                    val length = resp.body?.contentLength() ?: -1L
                    val ranged = resp.header("Accept-Ranges")?.contains("bytes", true) == true
                    if (ranged && length > 0) return length to true
                }
            }
        }
        runCatching {
            client.newCall(requestBuilder("bytes=0-0").build()).execute().use { resp ->
                val contentRange = resp.header("Content-Range")
                if (resp.code == 206 && contentRange != null) {
                    val size = contentRange.substringAfter('/', "").toLongOrNull() ?: -1L
                    if (size > 0) return size to true
                }
                return (resp.body?.contentLength() ?: -1L) to false
            }
        }
        return -1L to false
    }

    private suspend fun downloadSingle(dest: Destination) {
        val start = downloaded.get()
        val range = if (start > 0 && total > 0) "bytes=$start-" else null
        client.newCall(requestBuilder(range).build()).execute().use { resp ->
            if (resp.code !in 200..299) throw IOException("HTTP ${resp.code}")
            val append = resp.code == 206 && start > 0
            if (!append) downloaded.set(0)
            val input = resp.body?.byteStream() ?: throw IOException("Empty response")
            dest.openOutput(append).use { output ->
                val buffer = ByteArray(64 * 1024)
                var read: Int
                while (input.read(buffer).also { read = it } != -1) {
                    waitIfPaused()
                    SpeedLimiter.acquire(id, read, settings.speedLimitKb * 1024L, 0L)
                    output.write(buffer, 0, read)
                    downloaded.addAndGet(read.toLong())
                    publishProgress()
                }
                output.flush()
            }
        }
    }

    private suspend fun downloadMultiPart(dest: Destination, maxParts: Int) {
        val random = dest.randomAccess() ?: throw IOException("Random access unavailable")
        val partCount = minOf(
            maxParts,
            maxOf(1, (total / (1024L * 1024L)).toInt())
        )
        val chunk = total / partCount
        val done = LongArray(partCount)

        // Distribute already-downloaded bytes across parts for resume.
        var remaining = downloaded.get()
        for (i in 0 until partCount) {
            val size = if (i == partCount - 1) total - chunk * (partCount - 1) else chunk
            val take = minOf(remaining, size).coerceAtLeast(0)
            done[i] = take
            remaining -= take
        }

        random.use { file ->
            coroutineScope {
                val jobs = (0 until partCount).map { index ->
                    launch(Dispatchers.IO) {
                        val start = chunk * index + done[index]
                        val end = if (index == partCount - 1) total else chunk * (index + 1)
                        if (start >= end) return@launch
                        val range = "bytes=$start-${end - 1}"
                        client.newCall(requestBuilder(range).build()).execute().use { resp ->
                            if (resp.code != 206) throw IOException("Range refused (HTTP ${resp.code})")
                            val input = resp.body?.byteStream()
                                ?: throw IOException("Empty response")
                            val buffer = ByteArray(64 * 1024)
                            var read: Int
                            while (input.read(buffer).also { read = it } != -1) {
                                waitIfPaused()
                                SpeedLimiter.acquire(id, read, settings.speedLimitKb * 1024L, 0L)
                                synchronized(file) {
                                    file.seek(start + done[index])
                                    file.write(buffer, 0, read)
                                }
                                done[index] += read.toLong()
                                downloaded.addAndGet(read.toLong())
                                publishProgress()
                            }
                        }
                    }
                }
                jobs.forEach { it.join() }
            }
        }
    }

    private suspend fun waitIfPaused() {
        while (paused && !cancelled) delay(100)
    }

    private suspend fun publishProgress() {
        val now = System.currentTimeMillis()
        if (now - lastProgress.get() < 400L) return
        lastProgress.set(now)
        val bytes = downloaded.get()
        callbacks.onProgress(id, bytes, total, sampler.sample(bytes))
    }

    private class SpeedSampler {
        private var lastBytes = 0L
        private var lastTime = System.nanoTime()

        /** Returns -1 when not enough time has elapsed to produce a stable reading. */
        fun sample(bytes: Long): Float {
            val now = System.nanoTime()
            val elapsed = (now - lastTime) / 1_000_000_000f
            return if (elapsed >= 0.5f) {
                val speed = ((bytes - lastBytes) / elapsed).coerceAtLeast(0f).toFloat()
                lastBytes = bytes
                lastTime = now
                speed
            } else -1f
        }
    }
}
