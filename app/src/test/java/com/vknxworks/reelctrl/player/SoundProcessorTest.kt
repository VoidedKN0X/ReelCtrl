package com.vknxworks.reelctrl.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** The equalizer, volume and audio delay stage. */
class SoundProcessorTest {
    private fun run(p: SoundProcessor, samples: ShortArray): ShortArray {
        val inBuf = ByteBuffer.allocateDirect(samples.size * 2).order(ByteOrder.nativeOrder())
        samples.forEach { inBuf.putShort(it) }
        inBuf.flip()
        p.queueInput(inBuf)
        val out = p.output
        val res = ShortArray(out.remaining() / 2)
        for (i in res.indices) res[i] = out.getShort()
        return res
    }

    private fun processor(params: SoundParams): SoundProcessor = SoundProcessor().apply {
        this.params = params
        configure(AudioProcessor.AudioFormat(48_000, 1, C.ENCODING_PCM_16BIT))
        flush()
    }

    private val tone = ShortArray(4800) { (sin(2 * PI * 1000 * it / 48_000) * 8000).toInt().toShort() }

    @Test
    fun flatPassesThrough() {
        assertEquals(tone.toList(), run(processor(SoundParams()), tone).toList())
    }

    @Test
    fun delayAddsSilenceThenDropsItAgain() {
        val p = processor(SoundParams(delayMs = 100))
        val out = run(p, tone)
        assertEquals(tone.size + 4800, out.size)
        assertEquals(0, out.take(4800).count { it != 0.toShort() })
        assertEquals(tone.toList(), out.drop(4800))
        // Back in step: the next stretch loses as much as was added.
        p.params = SoundParams(delayMs = 0)
        assertEquals(0, run(p, tone).size)
        assertEquals(tone.size, run(p, tone).size)
    }

    @Test
    fun earlierSoundDropsFrames() {
        val p = processor(SoundParams(delayMs = -50))
        assertEquals(tone.size - 2400, run(p, tone).size)
    }

    @Test
    fun gainAndEqualizer() {
        val loud = run(processor(SoundParams(gain = 2f)), tone)
        assertEquals(tone[12] * 2.0, loud[12].toDouble(), 2.0)
        // +12 dB at 947 Hz lifts a 1 kHz tone a lot; -24 dB there cuts it.
        val boost = run(processor(SoundParams(eqOn = true, bands = List(10) { if (it == 5) 12.0 else 0.0 })), tone)
        val cut = run(processor(SoundParams(eqOn = true, bands = List(10) { if (it == 5) -24.0 else 0.0 })), tone)
        fun peak(a: ShortArray) = a.drop(2400).maxOf { abs(it.toInt()) }
        assert(peak(boost) > peak(tone) * 2.5) { "boost ${peak(boost)}" }
        assert(peak(cut) < peak(tone) / 3) { "cut ${peak(cut)}" }
    }
}
