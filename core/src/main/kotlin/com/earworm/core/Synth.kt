package com.earworm.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Turns a [Score] into 16-bit mono PCM.
 *
 * Everything is additive synthesis, so every pitch is mathematically exact. That matters here:
 * an ear trainer whose samples are a few cents out teaches the wrong thing.
 */
object Synth {
    const val SAMPLE_RATE = 44_100
    private const val TAIL_SECONDS = 0.7
    private const val HIGHEST_PARTIAL_HZ = 15_000.0
    private const val TARGET_PEAK = 0.82
    private const val INAUDIBLE = 0.0004

    fun hz(pitch: Double): Double = 440.0 * 2.0.pow((pitch - 69.0) / 12.0)

    fun render(score: Score): ShortArray {
        val mix = FloatArray(((score.seconds + TAIL_SECONDS) * SAMPLE_RATE).toInt())
        for (event in score.events) {
            when (event) {
                is Note -> addNote(mix, event)
                is Hit -> addHit(mix, event)
            }
        }
        addRoom(mix)
        return finish(mix, score.levelled)
    }

    // region Pitched voices

    /** One partial: its frequency [ratio] to the fundamental, its level, and how fast it dies away. */
    private class Partial(val ratio: Double, val level: Double, val decay: Double = 0.0)

    private class Patch(
        val gain: Double,
        val attack: Double,
        val release: Double,
        val partials: List<Partial>,
        /** Percussive voices also lose energy faster the higher they are played. */
        val percussive: Boolean,
        /** Upper partials arrive later than the fundamental, as in brass. */
        val slowBloom: Double = 0.0,
        val breath: Double = 0.0,
        val naturalVibrato: Double = 0.0,
        val knock: Double = 0.0,
    )

    private fun pluck(n: Int, position: Double) = abs(sin(n * PI * position)) / n

    private val patches: Map<Instrument, Patch> = mapOf(
        Instrument.PIANO to Patch(
            gain = 0.34, attack = 0.003, release = 0.14, percussive = true, knock = 0.05,
            partials = (1..14).map { n ->
                // Real piano strings are slightly stiff, which stretches the upper partials.
                val stretch = sqrt(1 + 0.00025 * n * n) / sqrt(1 + 0.00025)
                Partial(n * stretch, 1.0 / n.toDouble().pow(1.35), 0.9 + 0.42 * n)
            },
        ),
        Instrument.GUITAR to Patch(
            gain = 0.42, attack = 0.002, release = 0.09, percussive = true, knock = 0.03,
            partials = (1..16).map { n -> Partial(n.toDouble(), pluck(n, 0.21), 1.3 + 0.62 * n) },
        ),
        Instrument.BASS to Patch(
            gain = 0.44, attack = 0.005, release = 0.08, percussive = true,
            partials = (1..8).map { n -> Partial(n.toDouble(), 1.0 / n.toDouble().pow(1.5), 0.8 + 0.7 * n) },
        ),
        Instrument.MARIMBA to Patch(
            gain = 0.5, attack = 0.002, release = 0.25, percussive = true, knock = 0.06,
            partials = listOf(Partial(1.0, 1.0, 5.0), Partial(4.0, 0.28, 12.0), Partial(9.9, 0.08, 28.0)),
        ),
        Instrument.FLUTE to Patch(
            gain = 0.4, attack = 0.06, release = 0.09, percussive = false, breath = 0.05, naturalVibrato = 7.0,
            partials = listOf(Partial(1.0, 1.0), Partial(2.0, 0.24), Partial(3.0, 0.07), Partial(4.0, 0.025)),
        ),
        Instrument.CLARINET to Patch(
            gain = 0.34, attack = 0.035, release = 0.07, percussive = false, breath = 0.012,
            // A clarinet behaves like a closed tube, so odd partials dominate.
            partials = listOf(1 to 1.0, 2 to 0.04, 3 to 0.52, 4 to 0.05, 5 to 0.3, 6 to 0.05, 7 to 0.18, 9 to 0.09, 11 to 0.05)
                .map { (n, level) -> Partial(n.toDouble(), level) },
        ),
        Instrument.ORGAN to Patch(
            gain = 0.22, attack = 0.012, release = 0.05, percussive = false,
            partials = listOf(1 to 1.0, 2 to 0.8, 3 to 0.5, 4 to 0.55, 6 to 0.25, 8 to 0.3)
                .map { (n, level) -> Partial(n.toDouble(), level) },
        ),
        Instrument.VIOLIN to Patch(
            gain = 0.27, attack = 0.11, release = 0.12, percussive = false, naturalVibrato = 14.0, breath = 0.01,
            partials = (1..18).map { n -> Partial(n.toDouble(), (if (n in 3..6) 1.25 else 1.0) / n.toDouble().pow(1.05)) },
        ),
        Instrument.TRUMPET to Patch(
            gain = 0.2, attack = 0.03, release = 0.06, percussive = false, slowBloom = 0.018, naturalVibrato = 4.0,
            partials = (1..16).map { n -> Partial(n.toDouble(), 1.0 / (1 + (n - 3.0).pow(2) * 0.09)) },
        ),
    )

    private const val TABLE_SIZE = 8192
    private val sineTable = FloatArray(TABLE_SIZE + 1) { sin(2 * PI * it / TABLE_SIZE).toFloat() }

    /** Sine of [cycles] full turns. */
    private fun sine(cycles: Double): Float {
        val position = (cycles - floor(cycles)) * TABLE_SIZE
        val index = position.toInt()
        val a = sineTable[index]
        return a + (sineTable[index + 1] - a) * (position - index).toFloat()
    }

    private val noise = Random(7).let { random -> FloatArray(SAMPLE_RATE) { random.nextFloat() * 2 - 1 } }

    private fun addNote(mix: FloatArray, note: Note) {
        val patch = patches.getValue(note.instrument)
        val start = (note.at * SAMPLE_RATE).toInt()
        val ring = note.length + patch.release * 5
        val count = min((ring * SAMPLE_RATE).toInt(), mix.size - start)
        if (count <= 0) return

        val base = hz(note.pitch)
        val phase = DoubleArray(count)
        val vibratoCents = if (note.effect == Effect.VIBRATO) 55.0 else patch.naturalVibrato
        var cycles = 0.0
        for (i in 0 until count) {
            phase[i] = cycles
            val t = i.toDouble() / SAMPLE_RATE
            val glide = if (note.effect == Effect.GLIDE) (note.glideTo - note.pitch) * min(1.0, t / note.length) else 0.0
            val vibratoDepth = vibratoCents / 100 * min(1.0, max(0.0, (t - 0.15) / 0.25))
            val bend = if (vibratoDepth == 0.0 && glide == 0.0) 1.0
            else 2.0.pow((glide + vibratoDepth * sine(t * 5.6)) / 12.0)
            cycles += base * bend / SAMPLE_RATE
        }

        val envelope = FloatArray(count)
        val releaseStart = note.length
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            var level = min(1.0, t / patch.attack)
            if (t > releaseStart) level *= exp(-(t - releaseStart) / patch.release)
            if (note.effect == Effect.TREMOLO) level *= 0.55 + 0.45 * sine(t * 9.0 + 0.25)
            envelope[i] = level.toFloat()
        }

        val registerDecay = if (patch.percussive) (base / 220.0).pow(0.45) else 0.0
        val loudness = patch.gain * note.velocity.pow(1.4)
        val highest = max(base, if (note.effect == Effect.GLIDE) hz(note.glideTo) else base)
        for ((index, partial) in patch.partials.withIndex()) {
            if (partial.ratio * highest > HIGHEST_PARTIAL_HZ) continue
            // Playing harder makes a sound brighter as well as louder.
            val brightness = (0.45 + 0.55 * note.velocity).pow(index * 0.35)
            val level = (loudness * partial.level * brightness).toFloat()
            val slope = exp(-partial.decay * registerDecay / SAMPLE_RATE)
            val bloom = patch.slowBloom * index
            var fade = 1.0
            for (i in 0 until count) {
                val arrive = if (bloom > 0) min(1.0, i / (bloom * SAMPLE_RATE)) else 1.0
                mix[start + i] += sine(phase[i] * partial.ratio) * level * (fade * arrive).toFloat() * envelope[i]
                fade *= slope
                if (fade < INAUDIBLE) break
            }
        }

        if (patch.breath > 0 || patch.knock > 0) {
            var smooth = 0f
            for (i in 0 until count) {
                smooth += (noise[(i + start) % noise.size] - smooth) * 0.25f
                val knock = if (patch.knock > 0) patch.knock * exp(-i / (0.006 * SAMPLE_RATE)) else 0.0
                mix[start + i] += smooth * envelope[i] * ((patch.breath + knock) * note.velocity).toFloat()
            }
        }
    }

    // endregion

    // region Percussion

    private fun addHit(mix: FloatArray, hit: Hit) {
        val start = (hit.at * SAMPLE_RATE).toInt()
        val v = hit.velocity.pow(1.3)
        fun paint(seconds: Double, sample: (t: Double, i: Int) -> Double) {
            val count = min((seconds * SAMPLE_RATE).toInt(), mix.size - start)
            for (i in 0 until count) mix[start + i] += (sample(i.toDouble() / SAMPLE_RATE, i) * v).toFloat()
        }

        /** Phase of a tone that falls from [from] to [to] Hz with time constant [speed]. */
        fun drop(t: Double, from: Double, to: Double, speed: Double) =
            to * t + (from - to) * speed * (1 - exp(-t / speed))

        fun white(i: Int) = noise[(i + start) % noise.size].toDouble()
        fun hiss(i: Int) = (white(i) - noise[(i + start + 1) % noise.size]) * 0.6

        when (hit.drum) {
            Drum.KICK -> paint(0.35) { t, _ -> sine(drop(t, 150.0, 50.0, 0.035)) * exp(-t / 0.09) * 0.85 }
            Drum.TOM -> paint(0.6) { t, _ -> sine(drop(t, 190.0, 115.0, 0.07)) * exp(-t / 0.16) * 0.7 }
            Drum.SNARE -> paint(0.28) { t, i ->
                white(i) * exp(-t / 0.055) * 0.32 + sine(drop(t, 240.0, 185.0, 0.02)) * exp(-t / 0.05) * 0.35
            }
            Drum.HAT -> paint(0.12) { t, i -> hiss(i) * exp(-t / 0.022) * 0.42 }
            Drum.CRASH -> paint(1.6) { t, i -> hiss(i) * exp(-t / 0.42) * 0.42 }
            Drum.CLICK -> paint(0.08) { t, _ -> (sine(1650 * t) + 0.4 * sine(2710 * t)) * exp(-t / 0.012) * 0.55 }
        }
    }

    // endregion

    /** A very light room, so notes do not sound as if they were played inside a box. */
    private fun addRoom(mix: FloatArray) {
        val wet = FloatArray(mix.size)
        for ((delay, feedback) in listOf(1557 to 0.62f, 1617 to 0.61f, 1491 to 0.63f, 1422 to 0.64f)) {
            val line = FloatArray(delay)
            var damp = 0f
            var at = 0
            for (i in mix.indices) {
                val out = line[at]
                damp += (out - damp) * 0.55f
                line[at] = mix[i] + damp * feedback
                wet[i] += out * 0.25f
                if (++at == delay) at = 0
            }
        }
        for ((delay, amount) in listOf(225 to 0.5f, 556 to 0.5f)) {
            val line = FloatArray(delay)
            var at = 0
            for (i in wet.indices) {
                val delayed = line[at]
                val input = wet[i]
                wet[i] = delayed - input * amount
                line[at] = input + wet[i] * amount
                if (++at == delay) at = 0
            }
        }
        for (i in mix.indices) mix[i] += wet[i] * 0.16f
    }

    private fun finish(mix: FloatArray, levelled: Boolean): ShortArray {
        var peak = 0f
        for (sample in mix) peak = max(peak, abs(sample))
        val gain = if (levelled && peak > 0.0001f) TARGET_PEAK / peak else 0.9
        val fade = min(mix.size, SAMPLE_RATE / 20)
        return ShortArray(mix.size) { i ->
            val x = mix[i] * gain
            // Leave normal levels untouched and only round off what would clip.
            val safe = if (abs(x) <= 0.85) x else (if (x > 0) 1 else -1) * (0.85 + 0.14 * tanh((abs(x) - 0.85) / 0.14))
            val out = min(1.0, (mix.size - 1 - i).toDouble() / fade)
            (safe * out * Short.MAX_VALUE).toInt().toShort()
        }
    }
}
