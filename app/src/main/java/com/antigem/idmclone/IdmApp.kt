package com.antigem.idmclone

import android.app.Application
import com.antigem.idmclone.download.DownloadManager

class IdmApp : Application() {
    override fun onCreate() {
        super.onCreate()
        DownloadManager.init(this)
    }
}
