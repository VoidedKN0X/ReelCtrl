package com.vknxworks.reelctrl.player

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.util.Consumer
import androidx.media3.extractor.text.CuesWithTiming
import androidx.media3.extractor.text.DefaultSubtitleParserFactory
import androidx.media3.extractor.text.SubtitleParser

/**
 * The subtitle delay: Media3 reads text subtitles into timed cues while it reads the file; this moves every
 * cue by the current delay as it's read. A new delay takes effect once the subtitles are read again (the
 * player switches the subtitle track off and on for that).
 */
class SubtitleShift(private val offsetUs: () -> Long) : SubtitleParser.Factory {
    private val base = DefaultSubtitleParserFactory()

    override fun supportsFormat(format: Format) = base.supportsFormat(format)
    override fun getCueReplacementBehavior(format: Format) = base.getCueReplacementBehavior(format)

    override fun create(format: Format): SubtitleParser {
        val p = base.create(format)
        return object : SubtitleParser {
            override fun parse(data: ByteArray, offset: Int, length: Int, outputOptions: SubtitleParser.OutputOptions, output: Consumer<CuesWithTiming>) {
                val o = offsetUs()
                p.parse(data, offset, length, outputOptions) { c ->
                    output.accept(
                        if (o == 0L || c.startTimeUs == C.TIME_UNSET) c
                        else runCatching { CuesWithTiming(c.cues, c.startTimeUs + o, c.durationUs) }.getOrDefault(c),
                    )
                }
            }

            override fun getCueReplacementBehavior() = p.cueReplacementBehavior
            override fun reset() = p.reset()
        }
    }
}
