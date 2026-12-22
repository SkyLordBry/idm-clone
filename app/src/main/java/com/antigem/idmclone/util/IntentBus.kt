package com.antigem.idmclone.util

import kotlinx.coroutines.flow.MutableSharedFlow

/** Carries URLs shared/counted from outside (share sheet, browser, clipboard action) to the UI. */
object IntentBus {
    val incomingUrl = MutableSharedFlow<String>(extraBufferCapacity = 4)

    fun post(url: String) {
        incomingUrl.tryEmit(url)
    }
}
