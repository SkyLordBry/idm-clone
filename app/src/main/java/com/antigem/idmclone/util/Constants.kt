package com.antigem.idmclone.util

object Status {
    const val PENDING = "PENDING"
    const val QUEUED = "QUEUED"
    const val WAITING = "WAITING" // waiting for Wi-Fi
    const val DOWNLOADING = "DOWNLOADING"
    const val PAUSED = "PAUSED"
    const val COMPLETED = "COMPLETED"
    const val FAILED = "FAILED"

    val ACTIVE = listOf(PENDING, QUEUED, WAITING, DOWNLOADING)
}

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class SortMode {
    DATE_DESC, DATE_ASC, NAME_ASC, NAME_DESC, SIZE_DESC, SIZE_ASC;

    val sql: String
        get() = when (this) {
            DATE_DESC -> "createdAt DESC"
            DATE_ASC -> "createdAt ASC"
            NAME_ASC -> "fileName COLLATE NOCASE ASC"
            NAME_DESC -> "fileName COLLATE NOCASE DESC"
            SIZE_DESC -> "totalBytes DESC"
            SIZE_ASC -> "totalBytes ASC"
        }
}

object Actions {
    const val ACTION_START_ALL = "com.antigem.idmclone.START_ALL"
    const val ACTION_PAUSE_ALL = "com.antigem.idmclone.PAUSE_ALL"
    const val ACTION_PAUSE = "com.antigem.idmclone.PAUSE"
    const val ACTION_RESUME = "com.antigem.idmclone.RESUME"
    const val ACTION_CANCEL = "com.antigem.idmclone.CANCEL"
    const val ACTION_REMOVE = "com.antigem.idmclone.REMOVE"
    const val EXTRA_ID = "download_id"
}

object Notif {
    const val CHANNEL_PROGRESS = "download_progress"
    const val CHANNEL_COMPLETE = "download_complete"
    const val SUMMARY_ID = 1000
    const val SERVICE_ID = 1001
}
