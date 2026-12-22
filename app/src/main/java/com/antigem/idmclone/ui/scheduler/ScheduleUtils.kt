package com.antigem.idmclone.ui.scheduler

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.antigem.idmclone.data.ScheduleEntity
import java.util.Calendar
import java.util.concurrent.TimeUnit

object ScheduleUtils {
    const val KEY_ID = "id"
    const val KEY_HOUR = "hour"
    const val KEY_MINUTE = "minute"
    const val KEY_DAYS = "days"
    const val KEY_ACTION = "action"

    private fun uniqueName(id: Long) = "idm_schedule_$id"

    fun dataOf(item: ScheduleEntity): Data = workDataOf(
        KEY_ID to item.id,
        KEY_HOUR to item.hour,
        KEY_MINUTE to item.minute,
        KEY_DAYS to item.days,
        KEY_ACTION to item.action
    )

    /** Milliseconds until the next matching time, scanning today and the next 7 days. */
    fun delayMillis(hour: Int, minute: Int, days: String): Long {
        val now = Calendar.getInstance()
        val selected = days.split(',').mapNotNull { it.toIntOrNull() }.toSet()
        for (offset in 0..7) {
            val candidate = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, offset)
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (candidate.timeInMillis <= now.timeInMillis) continue
            if (selected.isEmpty() || candidate.get(Calendar.DAY_OF_WEEK) in selected) {
                return candidate.timeInMillis - now.timeInMillis
            }
        }
        return TimeUnit.DAYS.toMillis(7)
    }

    fun enqueue(context: Context, item: ScheduleEntity) {
        if (!item.enabled) return
        val request = OneTimeWorkRequestBuilder<ScheduleWorker>()
            .setInputData(dataOf(item))
            .setInitialDelay(delayMillis(item.hour, item.minute, item.days), TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            uniqueName(item.id), ExistingWorkPolicy.REPLACE, request
        )
    }

    fun cancel(context: Context, id: Long) {
        WorkManager.getInstance(context).cancelUniqueWork(uniqueName(id))
    }
}
