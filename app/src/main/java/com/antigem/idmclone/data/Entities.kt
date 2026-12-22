package com.antigem.idmclone.data

import androidx.room.Entity
import androidx.room.Ignore
import androidx.room.PrimaryKey
import com.antigem.idmclone.util.Status

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val fileName: String,
    /** Absolute file path, or a content:// tree/document Uri string for SAF (SD card). */
    val filePath: String,
    val totalBytes: Long = -1L,
    val downloadedBytes: Long = 0L,
    val status: String = Status.PENDING,
    /** 0 = use the global "parts per download" setting. */
    val parts: Int = 0,
    val error: String? = null,
    val mimeType: String? = null,
    val userAgent: String? = null,
    val referer: String? = null,
    /** JSON encoded extra headers map. */
    val headers: String? = null,
    val checksum: String? = null,
    val isHidden: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val finishedAt: Long? = null
) {
    @Ignore
    val progress: Float
        get() = if (totalBytes > 0) (downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f

    @Ignore
    val isActive: Boolean get() = status in Status.ACTIVE
}

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val folder: String = "Bookmarks bar"
)

@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val visitedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "schedules")
data class ScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val hour: Int,
    val minute: Int,
    /** Comma separated java.util.Calendar day constants, e.g. "2,3,4,5,6". */
    val days: String,
    /** START_ALL or PAUSE_ALL. */
    val action: String = "START_ALL",
    val enabled: Boolean = true
)
