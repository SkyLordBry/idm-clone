package com.antigem.idmclone.ui.scheduler

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.antigem.idmclone.data.ScheduleEntity
import com.antigem.idmclone.download.DownloadManager
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SchedulerViewModel(application: Application) : AndroidViewModel(application) {
    val schedules = DownloadManager.repo.observeSchedules()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    var showAdd by mutableStateOf(false)
    var hour by mutableStateOf(8)
    var minute by mutableStateOf(0)
    var days by mutableStateOf("2,3,4,5,6")
    var action by mutableStateOf("START_ALL")

    fun setShowAdd(value: Boolean) { showAdd = value }
    fun setHour(value: Int) { hour = value.coerceIn(0, 23) }
    fun setMinute(value: Int) { minute = value.coerceIn(0, 59) }
    fun setAction(value: String) { action = value }

    fun toggleDay(day: Int) {
        val current = days.split(',').mapNotNull { it.toIntOrNull() }.toMutableSet()
        if (day in current) current.remove(day) else current.add(day)
        days = current.sorted().joinToString(",")
    }

    fun selectedDays(): Set<Int> = days.split(',').mapNotNull { it.toIntOrNull() }.toSet()

    fun add() = viewModelScope.launch {
        val entity = ScheduleEntity(
            hour = hour, minute = minute, days = days, action = action, enabled = true
        )
        val id = DownloadManager.repo.addSchedule(entity)
        ScheduleUtils.enqueue(getApplication(), entity.copy(id = id))
        showAdd = false
    }

    fun delete(item: ScheduleEntity) = viewModelScope.launch {
        DownloadManager.repo.deleteSchedule(item)
        ScheduleUtils.cancel(getApplication(), item.id)
    }

    fun toggle(item: ScheduleEntity) = viewModelScope.launch {
        val next = item.copy(enabled = !item.enabled)
        DownloadManager.repo.addSchedule(next)
        if (next.enabled) ScheduleUtils.enqueue(getApplication(), next)
        else ScheduleUtils.cancel(getApplication(), next.id)
    }
}
