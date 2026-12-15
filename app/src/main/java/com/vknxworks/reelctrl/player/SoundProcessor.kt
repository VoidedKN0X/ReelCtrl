package com.vknxworks.reelctrl.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import com.vknxworks.reelctrl.data.settings.EQ_BANDS
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/** What the sound processor does: the equalizer (dB per band and preamp), extra volume and the audio delay. */
data class SoundParams(
    val eqOn: Boolean = false,
    val bands: List<Double> = List(10) { 0.0 },
    val preampDb: Double = 0.0,
    /** 1 = as it is; up to 2 with "Volume up to 200 %". */
    val gain: Float = 1f,
    /** Positive: the sound later than the picture; negative: earlier. */
    val delayMs: Long = 0,
)

/**
 * ReelCtrl's own sound stage inside the player, before the sound reaches Android: a 10-band equalizer (the same
 * bands as ReelCtrl for Linux, peaking filters about an octave wide) with a preamp, volume above 100 %, and
 * the audio delay. The delay works on the player's clock: silence put in front makes the sound later than the
 * picture, sound left out makes it earlier, and the picture keeps following the sound. 16-bit and float sound.
 */
class SoundProcessor : BaseAudioProcessor() {
    @Volatile var params = SoundParams()

    private var applied: SoundParams? = null
    private var channels = 0
    private var rate = 0
    private var float = false
    /** Biquad coefficients per band (b0, b1, b2, a1, a2), and state per band and channel (x1, x2, y1, y2). */
    private var coef = Array(0) { DoubleArray(5) }
    private var state = Array(0) { DoubleArray(0) }
    private var activeBands = IntArray(0)
    private var linear = 1.0
    /** Delay frames already in effect for this stretch of sound (since the last flush). */
    private var delayFrames = 0L

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT && inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val fmt = inputAudioFormat
        if (fmt.channelCount != channels || fmt.sampleRate != rate || (fmt.encoding == C.ENCODING_PCM_FLOAT) != float) {
            channels = fmt.channelCount
            rate = fmt.sampleRate
            float = fmt.encoding == C.ENCODING_PCM_FLOAT
            applied = null
        }
        val p = params
        if (p != applied) setUp(p)
        val bytesPerSample = if (float) 4 else 2
        val frameBytes = bytesPerSample * channels
        if (frameBytes == 0) {
            inputBuffer.position(inputBuffer.limit())
            return
        }
        // The delay: silence in front, or sound left out, until the wanted delay is in effect.
        val wanted = p.delayMs * rate / 1000
        var silence = 0L
        if (wanted > delayFrames) {
            silence = wanted - delayFrames
            delayFrames = wanted
        } else if (wanted < delayFrames) {
            val drop = minOf(delayFrames - wanted, (inputBuffer.remaining() / frameBytes).toLong())
            inputBuffer.position(inputBuffer.position() + (drop * frameBytes).toInt())
            delayFrames -= drop
        }
        val frames = inputBuffer.remaining() / frameBytes
        val out = replaceOutputBuffer(((silence + frames) * frameBytes).toInt()).order(ByteOrder.nativeOrder())
        repeat((silence * frameBytes).toInt()) { out.put(0) }
        val input = inputBuffer.order(ByteOrder.nativeOrder())
        val process = activeBands.isNotEmpty() || linear != 1.0
        for (f in 0 until frames) {
            for (ch in 0 until channels) {
                var x = if (float) input.getFloat().toDouble() else input.getShort() / 32768.0
                if (process) {
                    for (bi in activeBands.indices) {
                        val b = activeBands[bi]
                        val c = coef[b]
                        val s = state[b]
                        val o = ch * 4
                        val y = c[0] * x + c[1] * s[o] + c[2] * s[o + 1] - c[3] * s[o + 2] - c[4] * s[o + 3]
                        s[o + 1] = s[o]; s[o] = x
                        s[o + 3] = s[o + 2]; s[o + 2] = y
                        x = y
                    }
                    x *= linear
                }
                if (float) {
                    out.putFloat(x.toFloat())
                } else {
                    out.putShort((x * 32768.0).coerceIn(-32768.0, 32767.0).toInt().toShort())
                }
            }
        }
        input.position(input.limit())
        out.flip()
    }

    private fun setUp(p: SoundParams) {
        val keepState = applied?.let { it.eqOn == p.eqOn && it.bands == p.bands } == true && state.size == EQ_BANDS.size && state[0].size == channels * 4
        applied = p
        val eq = p.eqOn
        val preamp = if (eq) p.preampDb else 0.0
        linear = 10.0.pow(preamp / 20.0) * p.gain
        if (!eq || rate <= 0) {
            activeBands = IntArray(0)
            return
        }
        coef = Array(EQ_BANDS.size) { i -> peaking(EQ_BANDS[i].toDouble(), p.bands.getOrElse(i) { 0.0 }) }
        if (!keepState) state = Array(EQ_BANDS.size) { DoubleArray(channels * 4) }
        // Bands above what the sample rate can carry, and flat ones, are left out.
        activeBands = EQ_BANDS.indices.filter { kotlin.math.abs(p.bands.getOrElse(it) { 0.0 }) > 0.05 && EQ_BANDS[it] < rate / 2.2 }.toIntArray()
    }

    /** RBJ peaking filter at [f] Hz with [db] gain, about an octave wide (as GStreamer's 10-band equalizer). */
    private fun peaking(f: Double, db: Double): DoubleArray {
        val a = 10.0.pow(db / 40.0)
        val w0 = 2 * PI * f / rate
        val alpha = sin(w0) / (2 * Q)
        val a0 = 1 + alpha / a
        return doubleArrayOf((1 + alpha * a) / a0, (-2 * cos(w0)) / a0, (1 - alpha * a) / a0, (-2 * cos(w0)) / a0, (1 - alpha / a) / a0)
    }

    override fun onFlush() {
        // After a seek the sound starts afresh: the delay is put in again, the filters start from silence.
        delayFrames = 0
        for (s in state) s.fill(0.0)
    }

    override fun onReset() {
        applied = null
        channels = 0
        rate = 0
        delayFrames = 0
        state = Array(0) { DoubleArray(0) }
        activeBands = IntArray(0)
    }

    private companion object {
        const val Q = 1.41
    }
}
