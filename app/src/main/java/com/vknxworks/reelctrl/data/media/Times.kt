package com.vknxworks.reelctrl.data.media

/** Times as the player shows them, as ReelCtrl for Linux (ui/util.rs, player/sheets.rs). */
object Times {
    /** 1:05:30 or 4:07. */
    fun duration(ms: Long): String {
        val s = ms.coerceAtLeast(0) / 1000
        return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s % 3600 / 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
    }

    /** "1:05:30", "12:00" or "90" to milliseconds; null if it isn't a time. */
    fun parse(text: String): Long? {
        val parts = text.trim().split(':', '.', ',')
        if (parts.isEmpty() || parts.size > 3) return null
        return runCatching {
            var total = 0L
            for (p in parts) {
                val v = p.trim().toLongOrNull()?.takeIf { it >= 0 } ?: return null
                total = Math.addExact(Math.multiplyExact(total, 60L), v)
            }
            Math.multiplyExact(total, 1000L)
        }.getOrNull()
    }

    /** A delay in seconds with one decimal: "0.5", "-1.2". */
    fun seconds(ms: Long): String = "%.1f".format(java.util.Locale.ROOT, kotlin.math.abs(ms) / 1000.0)
}
