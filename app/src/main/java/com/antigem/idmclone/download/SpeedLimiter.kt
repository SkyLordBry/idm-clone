package com.antigem.idmclone.download

/**
 * Token bucket limiter. Used both per-download and globally; sleeps on the calling IO thread
 * so reads simply slow down instead of failing.
 */
object SpeedLimiter {
    private class Bucket(var rate: Double) {
        var tokens: Double = 0.0
        var last: Long = System.nanoTime()
    }

    private val perTask = HashMap<Long, Bucket>()
    private val global = Bucket(0.0)

    @Synchronized
    fun acquire(taskId: Long, bytes: Int, taskLimitBps: Long, globalLimitBps: Long) {
        if (globalLimitBps > 0) consume(global, bytes, globalLimitBps)
        if (taskLimitBps > 0) {
            val bucket = perTask.getOrPut(taskId) { Bucket(0.0) }
            consume(bucket, bytes, taskLimitBps)
        }
    }

    @Synchronized
    fun reset(taskId: Long) {
        perTask.remove(taskId)
    }

    private fun consume(bucket: Bucket, bytes: Int, rate: Long) {
        bucket.rate = rate.toDouble()
        while (bucket.tokens < bytes) {
            val now = System.nanoTime()
            val elapsed = (now - bucket.last) / 1_000_000_000.0
            bucket.tokens = minOf(bucket.rate, bucket.tokens + elapsed * bucket.rate)
            bucket.last = now
            if (bucket.tokens < bytes) {
                val waitMs = ((bytes - bucket.tokens) / bucket.rate * 1000)
                    .toLong().coerceIn(1L, 100L)
                Thread.sleep(waitMs)
            }
        }
        bucket.tokens -= bytes
    }
}
