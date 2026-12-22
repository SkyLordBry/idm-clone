package com.antigem.idmclone.ui.scheduler

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.antigem.idmclone.data.ScheduleEntity
import com.antigem.idmclone.download.DownloadManager

class ScheduleWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val id = inputData.getLong(ScheduleUtils.KEY_ID, -1L)
        val hour = inputData.getInt(ScheduleUtils.KEY_HOUR, 8)
        val minute = inputData.getInt(ScheduleUtils.KEY_MINUTE, 0)
        val days = inputData.getString(ScheduleUtils.KEY_DAYS).orEmpty()
        val action = inputData.getString(ScheduleUtils.KEY_ACTION) ?: "START_ALL"

        when (action) {
            "START_ALL" -> DownloadManager.startAll()
            "PAUSE_ALL" -> DownloadManager.pauseAll()
        }

        if (id > 0) {
            ScheduleUtils.enqueue(
                applicationContext,
                ScheduleEntity(id, hour, minute, days, action, true)
            )
        }
        return Result.success()
    }
}
