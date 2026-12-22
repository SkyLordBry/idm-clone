package com.antigem.idmclone.download

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import com.antigem.idmclone.data.AppDatabase
import com.antigem.idmclone.data.DownloadEntity
import com.antigem.idmclone.data.DownloadRepository
import com.antigem.idmclone.data.SettingsDataStore
import com.antigem.idmclone.util.Status
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicInteger

/** App-wide orchestrator: queueing, concurrency, task lifecycle and notifications. */
object DownloadManager {
    private lateinit var application: Application
    lateinit var repo: DownloadRepository
        private set
    lateinit var settings: SettingsDataStore
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val tasks = ConcurrentHashMap<Long, DownloadTask>()
    private val speeds = ConcurrentHashMap<Long, Float>()
    private val waiting = ConcurrentLinkedQueue<Long>()
    private val running = AtomicInteger(0)
    private var initialized = false

    fun init(app: Application) {
        if (initialized) return
        application = app
        val db = AppDatabase.get(app)
        repo = DownloadRepository(db)
        settings = SettingsDataStore(app)
        NotificationHelper.ensureChannels(app)
        initialized = true
    }

    fun speed(id: Long): Float = speeds[id] ?: 0f

    private fun ensureService() {
        val intent = Intent(application, DownloadService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            application.startForegroundService(intent)
        } else {
            application.startService(intent)
        }
    }

    fun enqueue(draft: DownloadEntity) {
        scope.launch {
            val s = settings.current()
            val mime = draft.mimeType?.takeIf { it.isNotBlank() }
                ?: FileUtils.mimeTypeFor(draft.fileName)
            val destination = FileUtils.createDestination(
                application, s.downloadDirUri, draft.fileName, mime
            )
            val item = draft.copy(
                filePath = destination.path,
                mimeType = mime,
                status = Status.QUEUED
            )
            val id = repo.insert(item)
            ensureService()
            startEntity(repo.get(id) ?: item.copy(id = id))
        }
    }

    fun start(id: Long, fromQueue: Boolean = false) {
        scope.launch {
            val entity = repo.get(id) ?: return@launch
            startEntity(entity, fromQueue)
        }
    }

    private suspend fun startEntity(entity: DownloadEntity, fromQueue: Boolean = false) {
        if (entity.status == Status.COMPLETED) return
        val existing = tasks[entity.id]
        if (existing != null) {
            existing.resume()
            return
        }
        val limit = settings.current().maxConcurrent
        if (!fromQueue && running.get() >= limit) {
            waiting.add(entity.id)
            repo.setStatus(entity.id, Status.QUEUED)
            return
        }
        running.incrementAndGet()

        val s = settings.current()
        val task = DownloadTask(
            id = entity.id,
            entity = entity,
            settings = s,
            context = application,
            callbacks = object : DownloadTask.Callbacks {
                override fun networkAllowed(): Boolean =
                    NetworkUtils.isNetworkAllowed(application, s.wifiOnly)

                override suspend fun onProgress(
                    id: Long, downloaded: Long, total: Long, speedBps: Float
                ) {
                    repo.setProgress(id, downloaded, total)
                    if (speedBps >= 0f) speeds[id] = speedBps
                    val fraction = if (total > 0) downloaded.toFloat() / total else 0f
                    NotificationHelper.notify(
                        application, id.toInt(),
                        NotificationHelper.progress(
                            application, entity.fileName, fraction, speedBps, id, false
                        )
                    )
                }

                override suspend fun onStatus(
                    id: Long, status: String, error: String?, checksum: String?
                ) {
                    val current = repo.get(id) ?: return
                    val bytes = if (status == Status.COMPLETED && current.totalBytes > 0)
                        current.totalBytes else current.downloadedBytes
                    repo.update(
                        current.copy(
                            status = status,
                            error = error,
                            checksum = checksum ?: current.checksum,
                            downloadedBytes = bytes,
                            finishedAt = if (status == Status.COMPLETED)
                                System.currentTimeMillis() else current.finishedAt
                        )
                    )
                    when (status) {
                        Status.COMPLETED -> {
                            speeds.remove(id)
                            NotificationHelper.notify(
                                application, id.toInt(),
                                NotificationHelper.complete(
                                    application, entity.fileName, id,
                                    shareUri(current.filePath),
                                    s.soundOnComplete, s.vibrateOnComplete
                                )
                            )
                        }
                        Status.FAILED -> NotificationHelper.notify(
                            application, id.toInt(),
                            NotificationHelper.failed(application, entity.fileName, error, id)
                        )
                        Status.PAUSED -> NotificationHelper.notify(
                            application, id.toInt(),
                            NotificationHelper.progress(
                                application, entity.fileName, current.progress, 0f, id, true
                            )
                        )
                    }
                }
            }
        )

        tasks[entity.id] = task
        scope.launch {
            try {
                task.run()
            } finally {
                tasks.remove(entity.id)
                speeds.remove(entity.id)
                running.decrementAndGet()
                pumpQueue()
            }
        }
    }

    private fun pumpQueue() {
        scope.launch {
            while (running.get() < settings.current().maxConcurrent) {
                val id = waiting.poll() ?: break
                val entity = repo.get(id) ?: continue
                startEntity(entity, fromQueue = true)
            }
        }
    }

    fun restartIfNeeded(id: Long) {
        scope.launch {
            val entity = repo.get(id) ?: return@launch
            if (entity.status == Status.DOWNLOADING && !tasks.containsKey(id)) {
                startEntity(entity)
            }
        }
    }

    fun pause(id: Long) {
        tasks[id]?.pause()
        scope.launch {
            val entity = repo.get(id) ?: return@launch
            repo.setStatus(id, Status.PAUSED)
            if (settings.current().notifications) {
                NotificationHelper.notify(
                    application, id.toInt(),
                    NotificationHelper.progress(
                        application, entity.fileName, entity.progress, 0f, id, true
                    )
                )
            }
        }
    }

    fun resume(id: Long) {
        val task = tasks[id]
        if (task != null) {
            task.resume()
            scope.launch { repo.setStatus(id, Status.DOWNLOADING) }
        } else {
            start(id)
        }
    }

    fun cancel(id: Long) {
        tasks[id]?.stop()
        tasks.remove(id)
        scope.launch {
            repo.get(id)?.let { repo.update(it.copy(status = Status.PAUSED)) }
            NotificationHelper.cancel(application, id.toInt())
            pumpQueue()
        }
    }

    fun remove(id: Long) {
        tasks[id]?.stop()
        tasks.remove(id)
        scope.launch {
            val entity = repo.get(id) ?: return@launch
            FileUtils.delete(application, entity.filePath)
            repo.delete(entity)
            NotificationHelper.cancel(application, id.toInt())
            pumpQueue()
        }
    }

    fun retry(id: Long) {
        tasks[id]?.stop()
        tasks.remove(id)
        scope.launch {
            repo.get(id)?.let {
                repo.update(
                    it.copy(status = Status.PENDING, error = null, downloadedBytes = 0L)
                )
            }
            start(id)
        }
    }

    fun pauseAll() {
        tasks.values.forEach { it.pause() }
        scope.launch {
            repo.observeActive().first().forEach { repo.setStatus(it.id, Status.PAUSED) }
        }
    }

    fun startAll() {
        ensureService()
        scope.launch {
            repo.observeActive().first().forEach { entity ->
                if (entity.status == Status.PAUSED || entity.status == Status.FAILED) {
                    repo.setStatus(entity.id, Status.QUEUED)
                }
                start(entity.id)
            }
        }
    }

    fun removeAll() {
        tasks.values.forEach { it.stop() }
        tasks.clear()
        scope.launch { repo.deleteAll() }
    }

    fun removeCompleted() {
        scope.launch {
            repo.observeCompleted().first().forEach { FileUtils.delete(application, it.filePath) }
            repo.deleteCompleted()
        }
    }

    private fun shareUri(path: String): Uri? = runCatching {
        if (path.startsWith("content://")) Uri.parse(path)
        else FileProvider.getUriForFile(
            application, "${application.packageName}.fileprovider", File(path)
        )
    }.getOrNull()
}
