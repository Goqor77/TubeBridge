package com.liskovsoft.smartyoutubetv2.common.utils

import java.util.concurrent.atomic.AtomicLong

/** Cancellation generation only; no stored URLs, credentials or video metadata. */
class TubeRequestEpoch {
    private val value = AtomicLong()
    fun invalidate() { value.incrementAndGet() }
    fun token(): Long = value.get()
    fun current(token: Long): Boolean = value.get() == token
}
