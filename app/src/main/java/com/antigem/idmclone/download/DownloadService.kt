package com.antigem.idmclone.download

import android.app.Service
import android.content.Intent
import android.os.IBinder
import com.antigem.idmclone.util.Actions
import com.antigem.idmclone.util.Notif
import com.antigem.idmclone.util.Status
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/** Keeps downloads alive when the UI is closed and exposes notification actions. */
class DownloadService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var observer: Job? = null

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.ensureChannels(this)
        startForeground(Notif.SERVICE_ID, NotificationHelper.combined(this, 0, 0f))
        observer = scope.launch {
            DownloadManager.repo.observeActive().collect { list ->
                val progress = if (list.isEmpty()) 0f
                else list.map { it.progress }.average().toFloat()
                NotificationHelper.notify(
                    this@DownloadService,
                    Notif.SERVICE_ID,
                    NotificationHelper.combined(this@DownloadService, list.size, progress)
                )
                // Resume anything that was mid-flight when the process was killed.
                list.filter { it.status == Status.DOWNLOADING }.forEach {
                    DownloadManager.restartIfNeeded(it.id)
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            Actions.ACTION_START_ALL -> scope.launch { DownloadManager.startAll() }
            Actions.ACTION_PAUSE_ALL -> scope.launch { DownloadManager.pauseAll() }
            Actions.ACTION_PAUSE -> withId(intent) { DownloadManager.pause(it) }
            Actions.ACTION_RESUME -> withId(intent) { DownloadManager.resume(it) }
            Actions.ACTION_CANCEL -> withId(intent) { DownloadManager.cancel(it) }
            Actions.ACTION_REMOVE -> withId(intent) { DownloadManager.remove(it) }
        }
        return START_STICKY
    }

    private fun withId(intent: Intent, block: (Long) -> Unit) {
        val id = intent.getLongExtra(Actions.EXTRA_ID, -1L)
        if (id > 0) block(id)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        observer?.cancel()
        scope.cancel()
        super.onDestroy()
    }
}
