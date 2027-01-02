package com.liskovsoft.smartyoutubetv2.common.utils

/** Kotlin implementation of the existing bounded policies; Java ABI remains in the facades. */
object TubeKotlinPolicy {
    @JvmStatic fun startMs(adaptive: Boolean, eligible: Boolean, profile: String?, measuredBps: Long, recentRebuffer: Boolean): Int {
        if (!adaptive || !eligible || recentRebuffer || (measuredBps > 0 && measuredBps < 8_000_000L)) return 2500
        return when (profile) {
            "lite" -> if (measuredBps >= 25_000_000L) 1500 else 1800
            "balanced", "performance" -> if (measuredBps >= 25_000_000L) 1200 else 1500
            else -> 2500
        }
    }
}
