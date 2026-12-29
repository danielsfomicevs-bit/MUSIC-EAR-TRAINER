package com.earworm.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log2
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SynthTest {
    private fun rms(pcm: ShortArray, from: Double, to: Double): Double {
        val slice = pcm.slice((from * Synth.SAMPLE_RATE).toInt() until (to * Synth.SAMPLE_RATE).toInt())
        return sqrt(slice.sumOf { it.toDouble() * it } / slice.size)
    }

    /** Strength of one exact frequency, using a Hann window. */
    private fun strengthAt(pcm: ShortArray, hz: Double, from: Double, seconds: Double): Double {
        val start = (from * Synth.SAMPLE_RATE).toInt()
        val n = (seconds * Synth.SAMPLE_RATE).toInt()
        var re = 0.0
        var im = 0.0
        for (i in 0 until n) {
            val x = pcm[start + i] * (0.5 - 0.5 * cos(2 * PI * i / n))
            re += x * cos(2 * PI * hz * i / Synth.SAMPLE_RATE)
            im += x * sin(2 * PI * hz * i / Synth.SAMPLE_RATE)
        }
        return sqrt(re * re + im * im) / n
    }

    /** How many cents the strongest frequency near [expectedHz] is away from it. */
    private fun centsOff(pcm: ShortArray, expectedHz: Double, from: Double, seconds: Double): Double =
        (-60..60 step 2).map { it.toDouble() }.maxBy { cents -> strengthAt(pcm, expectedHz * Math.pow(2.0, cents / 1200), from, seconds) }

    @Test
    fun `every instrument plays in tune`() {
        for (instrument in Instrument.entries) for (pitch in listOf(48.0, 60.0, 72.0)) {
            val pcm = Synth.render(Score(listOf(Note(0.0, 1.4, pitch, instrument = instrument))))
            val off = centsOff(pcm, Synth.hz(pitch), 0.05, 1.2)
            assertTrue(abs(off) <= 4, "$instrument at $pitch is $off cents out")
        }
    }

    @Test
    fun `detuned notes are detuned by the amount asked for`() {
        for ((concept, sign) in listOf(Concepts.flat to -1, Concepts.inTune to 0, Concepts.sharp to 1)) {
            val pcm = Synth.render(concept.play(Playing(root = 60, cents = 30)))
            assertEquals(sign * 30.0, centsOff(pcm, Synth.hz(60.0), 1.55, 1.0), 3.0, concept.id)
        }
    }

    @Test
    fun `chords contain their notes`() {
        val pcm = Synth.render(Concepts.minor.play(Playing(root = 57, spellOut = false)))
        fun at(offset: Int) = strengthAt(pcm, Synth.hz(57.0 + offset), 0.1, 1.5)
        for (note in listOf(0, 3, 7)) assertTrue(at(note) > 5 * at(4), "note $note should stand out over the major third")
    }

    @Test
    fun `loudness words differ in loudness`() {
        val phrase = 8 * 0.24 + 0.4
        val levels = listOf(Concepts.piano, Concepts.mezzo, Concepts.forte).map { concept ->
            val pcm = Synth.render(concept.play())
            rms(pcm, phrase + 0.7, 2 * phrase + 0.6) / rms(pcm, 0.0, phrase)
        }
        assertTrue(levels[0] < 0.55, "piano $levels")
        assertEquals(1.0, levels[1], 0.1, "mezzo")
        assertTrue(levels[2] > 1.7, "forte $levels")
    }

    @Test
    fun `glissando arrives an octave higher`() {
        val glide = Concepts.glissando.play(Playing(root = 60)).notes.last()
        assertEquals(12.0, 12 * log2(Synth.hz(glide.glideTo) / Synth.hz(glide.pitch)), 1e-9)
    }

    @Test
    fun `every concept is audible, unclipped and ends in silence`() {
        Concepts.all.parallelStream().forEach { concept ->
            val pcm = Synth.render(concept.play())
            val peak = pcm.maxOf { abs(it.toInt()) }
            assertTrue(peak in 6_000..32_500, "${concept.id} peaks at $peak")
            assertTrue(abs(pcm.last().toInt()) < 40, "${concept.id} ends with a click")
            assertTrue(pcm.size < 14 * Synth.SAMPLE_RATE, "${concept.id} is ${pcm.size / Synth.SAMPLE_RATE}s long")
        }
    }
}
