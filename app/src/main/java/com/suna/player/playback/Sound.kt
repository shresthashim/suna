package com.suna.player.playback

import java.nio.ByteBuffer
import kotlin.math.*

val frequencies = listOf(60, 125, 250, 500, 1000, 2000, 4000, 8000, 14000)
val presets = linkedMapOf(
    "Flat" to List(9) { 0 },
    "Bass Boost" to listOf(5, 4, 2, 0, -1, 0, 0, 1, 1),
    "Vocal" to listOf(-3, -2, -1, 1, 2, 3, 2, 1, 0),
    "Acoustic" to listOf(2, 1, 0, -1, 1, 2, 2, 1, 2),
    "Classical" to listOf(2, 1, 0, 0, -1, 0, 1, 2, 3),
    "Electronic" to listOf(4, 3, 0, -2, -1, 1, 1, 3, 3),
    "Hip-Hop" to listOf(5, 3, 1, 0, 1, 2, 0, 1, 2),
    "Rock" to listOf(3, 2, -1, -2, 0, 2, 3, 2, 1),
    "Jazz" to listOf(2, 1, 0, -1, 0, 2, 1, 2, 1),
    "Podcast" to listOf(-6, -4, -2, 0, 2, 3, 2, 0, -2),
)

data class Sound(
    val enabled: Boolean = false,
    val bands: List<Int> = presets.getValue("Flat"),
    val preamp: Int = 0,
    val balance: Int = 0,
    val width: Int = 100,
    val bass: Int = 0,
    val treble: Int = 0,
    val normalize: Boolean = false,
    val loudness: Int = 0,
) {
    val preset get() = presets.entries.find { it.value == bands }?.key ?: "Custom"
    val flat get() = !enabled || (bands.all { it == 0 } && preamp == 0 && balance == 0 &&
        width == 100 && bass == 0 && treble == 0 && !normalize && loudness == 0)
    fun pack() = (bands + listOf(preamp, balance, width, bass, treble, if (normalize) 1 else 0,
        if (enabled) 1 else 0, loudness)).joinToString(",")

    companion object {
        fun parse(value: String): Sound {
            val v = value.split(',').map { it.toIntOrNull() ?: return Sound() }
            if (v.size != 17) return Sound()
            return Sound(v[15] == 1, v.take(9).map { it.coerceIn(-8, 8) }, v[9].coerceIn(-12, 6),
                v[10].coerceIn(-100, 100), v[11].coerceIn(0, 160), v[12].coerceIn(-6, 6),
                v[13].coerceIn(-6, 6), v[14] == 1, v[16].coerceIn(0, 6))
        }
    }
}

/** Direct-form II transposed peaking filter, one independent history per channel. */
private class Peak(sampleRate: Int, hz: Int, gainDb: Int) {
    private val omega = 2 * PI * hz / sampleRate
    private val alpha = sin(omega) / 2.4
    private val gain = 10.0.pow(gainDb / 40.0)
    private val denominator = 1 + alpha / gain
    private val b0 = (1 + alpha * gain) / denominator
    private val b1 = -2 * cos(omega) / denominator
    private val b2 = (1 - alpha * gain) / denominator
    private val a2 = (1 - alpha / gain) / denominator
    private var z1 = 0.0
    private var z2 = 0.0
    fun apply(x: Double): Double {
        val y = x * b0 + z1
        z1 = b1 * (x - y) + z2
        z2 = b2 * x - a2 * y
        return y
    }
}

/** Runs only on the audio thread. No allocations per sample. */
class PcmStage(private val rate: Int, private val channels: Int) {
    private var last: Sound? = null
    private var gainDb: Float? = null
    private var bank = Array(2) { emptyArray<Peak>() }
    private var gain = 1.0
    private var target = 1.0
    private var automatic = 1.0
    private var envelope = 0.0
    private val smooth = 1.0 - exp(-1.0 / (rate * .015))
    private val release = 1.0 - exp(-1.0 / (rate * 1.5))
    private var width = 1.0
    private var pan = 0.0
    private fun configure(sound: Sound, replayGain: Float?) {
        val gains = sound.bands.mapIndexed { index, db ->
            (db + when (index) {
                0, 1 -> sound.bass
                7, 8 -> sound.treble
                else -> 0
            }).coerceIn(-10, 10)
        }
        bank = Array(2) {
            gains.mapIndexedNotNull { i, db ->
                if (db != 0 && frequencies[i] < rate * .48) Peak(rate, frequencies[i], db) else null
            }.toTypedArray()
        }
        val replay = if (sound.normalize) replayGain?.takeIf(Float::isFinite)?.coerceIn(-18f, 6f) ?: 0f else 0f
        val headroom = max(0, gains.max()) * .85
        target = 10.0.pow((sound.preamp + replay + sound.loudness - headroom) / 20.0)
        if (last == null) gain = target
        gainDb = replayGain
        last = sound
    }

    /** Copy dry PCM unchanged, including -32768. Return measured channel peak for the UI. */
    fun process(input: ByteBuffer, output: ByteBuffer, sound: Sound, replayGain: Float?, meter: Boolean): Float {
        if (sound.flat && !meter) {
            output.put(input)
            last = null
            return 0f
        }
        if (last != sound || gainDb != replayGain) configure(sound, replayGain)
        val dry = sound.flat
        val level = sound.normalize && replayGain == null
        var peak = 0.0
        val targetWidth = sound.width / 100.0
        val targetPan = sound.balance / 100.0
        while (input.remaining() >= channels * 2) {
            var l = input.short / 32768.0
            var r = if (channels == 2) input.short / 32768.0 else l
            if (!dry) {
                for (filter in bank[0]) l = filter.apply(l)
                for (filter in bank[1]) r = filter.apply(r)
                gain += smooth * (target - gain)
                width += smooth * (targetWidth - width)
                pan += smooth * (targetPan - pan)
                val mid = (l + r) * .5
                val side = (l - r) * .5 * width
                if (level) {
                    val amplitude = max(abs(l), abs(r))
                    envelope += (amplitude - envelope) * (if (amplitude > envelope) smooth else release)
                    // Never boost a quiet intro or silence. Attenuate dense material gradually.
                    automatic += (min(1.0, .42 / max(.01, envelope)) - automatic) * smooth
                } else automatic = 1.0
                val scale = automatic * gain
                l = limit((mid + side) * scale * (1 - max(0.0, pan)))
                r = limit((mid - side) * scale * (1 + min(0.0, pan)))
            }
            peak = max(peak, max(abs(l), abs(r)))
            output.putShort((l * 32768).roundToInt().coerceIn(-32768, 32767).toShort())
            if (channels == 2) output.putShort((r * 32768).roundToInt().coerceIn(-32768, 32767).toShort())
        }
        if (input.hasRemaining()) output.put(input)
        return peak.toFloat()
    }

    private fun limit(sample: Double): Double {
        val absolute = abs(sample)
        return if (absolute <= .9) sample else sign(sample) * (.9 + .099 * tanh((absolute - .9) / .099))
    }
}
