package com.vknxworks.reelctrl.player

import com.vknxworks.reelctrl.data.settings.Settings
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * "Save playback diagnostics" (off by default): a small technical log of playback problems in ReelCtrl's
 * private storage (decoders, dropped frames, errors, what the watchdog did); never names, titles or addresses.
 * Saved to a file of your choice from Settings, to attach to a bug report.
 */
class Diagnostics(dir: File) {
    val file = File(dir, "playback.log")
    private val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT)

    @Synchronized
    fun log(s: Settings, line: String) {
        if (!s.playbackDiagnostics) return
        runCatching {
            if (file.length() > MAX_BYTES) {
                val keep = file.readText().takeLast((MAX_BYTES / 2).toInt())
                file.writeText(keep.substringAfter('\n'))
            }
            file.appendText("${time.format(Date())} $line\n")
        }
    }

    @Synchronized
    fun text(): String = runCatching { file.readText() }.getOrDefault("")

    @Synchronized
    fun clear() {
        file.delete()
    }

    private companion object {
        const val MAX_BYTES = 256 * 1024L
    }
}
