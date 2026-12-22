package com.antigem.idmclone.data

import kotlinx.coroutines.flow.Flow

/** Single entry point to all persistence. Keeps ViewModels independent of Room. */
class DownloadRepository(private val db: AppDatabase) {
    private val downloads = db.downloadDao()
    private val browser = db.browserDao()
    private val schedules = db.scheduleDao()

    fun observeDownloads(): Flow<List<DownloadEntity>> = downloads.observeAll()
    fun observeActive(): Flow<List<DownloadEntity>> = downloads.observeActive()
    fun observeCompleted(): Flow<List<DownloadEntity>> = downloads.observeCompleted()

    suspend fun get(id: Long) = downloads.get(id)
    suspend fun insert(item: DownloadEntity): Long = downloads.insert(item)
    suspend fun update(item: DownloadEntity) = downloads.update(item)
    suspend fun delete(item: DownloadEntity) = downloads.delete(item)
    suspend fun deleteAll() = downloads.deleteAll()
    suspend fun deleteCompleted() = downloads.deleteCompleted()
    suspend fun setStatus(id: Long, status: String) = downloads.setStatus(id, status)
    suspend fun setProgress(id: Long, bytes: Long, total: Long) = downloads.setProgress(id, bytes, total)

    fun observeBookmarks(): Flow<List<BookmarkEntity>> = browser.observeBookmarks()
    suspend fun addBookmark(item: BookmarkEntity) = browser.insertBookmark(item)
    suspend fun deleteBookmark(item: BookmarkEntity) = browser.deleteBookmark(item)

    fun observeHistory(): Flow<List<HistoryEntity>> = browser.observeHistory()
    suspend fun addHistory(item: HistoryEntity) = browser.insertHistory(item)
    suspend fun clearHistory() = browser.clearHistory()

    fun observeSchedules(): Flow<List<ScheduleEntity>> = schedules.observeSchedules()
    suspend fun addSchedule(item: ScheduleEntity): Long = schedules.insert(item)
    suspend fun deleteSchedule(item: ScheduleEntity) = schedules.delete(item)
}
