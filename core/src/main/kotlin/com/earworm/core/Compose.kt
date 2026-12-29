package com.earworm.core

import kotlin.math.pow

/** Small building blocks that write the music for each concept. */
internal object Compose {

    fun line(
        pitches: List<Int>,
        step: Double,
        instrument: Instrument = Instrument.PIANO,
        hold: Double = 1.0,
        velocity: (Int) -> Double = { 0.8 },
        lastExtra: Double = 0.5,
    ): Score = Score(
        pitches.mapIndexed { i, pitch ->
            Note(i * step, step * hold + if (i == pitches.lastIndex) lastExtra else 0.0, pitch.toDouble(), velocity(i), instrument)
        },
    )

    fun together(
        pitches: List<Int>,
        length: Double,
        instrument: Instrument = Instrument.PIANO,
        velocity: Double = 0.72,
    ): Score = Score(pitches.map { Note(0.0, length, it.toDouble(), velocity, instrument) })

    fun pair(first: Double, second: Double, instrument: Instrument): Score =
        Score(listOf(Note(0.0, 0.7, first, 0.8, instrument), Note(0.85, 1.0, second, 0.8, instrument)))

    fun interval(size: Int, p: Playing): Score {
        val low = p.root
        val high = p.root + size
        return when (p.motion) {
            Motion.UP -> pair(low.toDouble(), high.toDouble(), p.instrument)
            Motion.DOWN -> pair(high.toDouble(), low.toDouble(), p.instrument)
            Motion.TOGETHER -> together(listOf(low, high), 1.8, p.instrument)
        }
    }

    fun chord(offsets: List<Int>, p: Playing): Score {
        val pitches = offsets.map { p.root + it }
        val block = together(pitches, 1.9, p.instrument)
        return if (p.spellOut) line(pitches, 0.36, p.instrument, lastExtra = 0.1).then(block, gap = 0.12) else block
    }

    fun scale(offsets: List<Int>, p: Playing): Score {
        val tune = line(offsets.map { p.root + it }, 0.34, p.instrument, lastExtra = 0.6)
        // A quiet held root gives the ear something to measure each step against.
        val home = Note(0.0, tune.seconds, p.root - 12.0, 0.3, Instrument.ORGAN)
        return Score(listOf(home) + tune.events)
    }

    /** Four-part harmony in a major key. Offsets are from the key note; the first is the bass. */
    private val harmony: Map<String, List<Int>> = mapOf(
        "I" to listOf(-12, 0, 4, 7),
        "ii" to listOf(-10, 2, 5, 9),
        "IV" to listOf(-7, 0, 5, 9),
        "V" to listOf(-5, -1, 2, 7),
        "V7" to listOf(-5, -1, 2, 5),
        "vi" to listOf(-3, 0, 4, 9),
        "bVII" to listOf(-2, 2, 5, 10),
        "ii7" to listOf(-10, 0, 5, 9),
        "Imaj7" to listOf(-12, -1, 4, 7),
    )

    fun harmony(chords: List<String>, p: Playing, step: Double = 0.85, rounds: Int = 1, lastExtra: Double = 0.7): Score {
        val all = List(rounds) { chords }.flatten()
        return Score(
            all.flatMapIndexed { i, name ->
                val length = step * 0.96 + if (i == all.lastIndex) lastExtra else 0.0
                harmony.getValue(name).mapIndexed { voice, offset ->
                    if (voice == 0) Note(i * step, length, p.root + offset.toDouble(), 0.8, Instrument.BASS)
                    else Note(i * step, length, p.root + offset.toDouble(), 0.62, p.instrument)
                }
            },
        )
    }

    // region Rhythm

    private val bassWalks = listOf(
        listOf(0, 7, 12, 7, 9, 7, 5, 7),
        listOf(0, 4, 7, 4, 5, 9, 7, 2),
        listOf(0, 0, 7, 7, 5, 5, 7, 7),
    )

    /** A steady groove with exactly one kick or snare on every beat, so the pulse is never in doubt. */
    fun beat(bpm: Double, beats: Int, p: Playing): Score = beatAt(List(beats) { it * 60.0 / bpm }, 60.0 / bpm, p)

    private fun beatAt(times: List<Double>, beatLength: Double, p: Playing): Score {
        val walk = bassWalks.cycled(p.variation)
        return Score(
            times.flatMapIndexed { i, at ->
                listOf(
                    Hit(at, if (i % 2 == 0) Drum.KICK else Drum.SNARE, 0.85),
                    Hit(at, Drum.HAT, 0.5),
                    Note(at, beatLength.coerceAtMost(0.6) * 0.8, 45.0 + walk.cycled(i), 0.7, Instrument.BASS),
                )
            },
        )
    }

    fun changingBeat(factorPerBeat: Double, p: Playing): Score {
        val beats = 13
        // The first beats are always at the given speed, so the opening gives nothing away.
        var length = 60.0 / p.bpm
        var at = 0.0
        val times = List(beats) { at.also { at += length; length *= factorPerBeat } }
        return beatAt(times, 60.0 / p.bpm, p)
    }

    fun compareBeats(ratio: Double, p: Playing): Score =
        beat(p.bpm, 6, p).then(beat(p.bpm * ratio, 6, p), gap = 1.0)

    /**
     * Bars written as eighth-note pulses: 3 = first beat of the bar, 2 = strong beat, 1 = plain beat, 0 = in between.
     * The harmony changes on every first beat, which is what really tells the ear where a bar starts.
     */
    fun bars(pattern: List<Int>, p: Playing): Score {
        val pulse = 60.0 / p.bpm / 2
        val barLength = pattern.size * pulse
        val bars = (8.0 / barLength).toInt().coerceIn(3, 6)
        val changes = listOf(0, 5, 7, 0).let { if (p.variation % 2 == 0) it else listOf(0, -3, 5, 7) }
        val events = mutableListOf<SoundEvent>()
        repeat(bars) { bar ->
            val home = p.root + changes.cycled(bar)
            pattern.forEachIndexed { i, strength ->
                val at = bar * barLength + i * pulse
                events += Hit(at, Drum.HAT, if (strength == 0) 0.32 else 0.5)
                when (strength) {
                    3 -> {
                        events += Hit(at, Drum.KICK, 1.0)
                        events += Note(at, pulse * 1.8, home - 24.0, 0.95, Instrument.BASS)
                    }
                    2 -> {
                        events += Hit(at, Drum.KICK, 0.45)
                        events += listOf(0, 4, 7).map { Note(at, pulse * 0.9, home + it.toDouble(), 0.6, p.instrument) }
                    }
                    1 -> {
                        events += Hit(at, Drum.SNARE, 0.22)
                        events += listOf(0, 4, 7).map { Note(at, pulse * 0.8, home + it.toDouble(), 0.42, p.instrument) }
                    }
                }
            }
        }
        // Land on the next first beat, so the last bar is heard as complete.
        val end = bars * barLength
        events += Hit(end, Drum.KICK, 1.0)
        events += Note(end, 0.8, p.root - 24.0, 0.95, Instrument.BASS)
        return Score(events)
    }

    /** Four beats, each split at the given fractions of a beat. */
    fun divided(splits: List<Double>, p: Playing): Score {
        val beat = 60.0 / p.bpm
        return Score(
            (0 until 8).flatMap { b ->
                splits.mapIndexed { i, split ->
                    if (i == 0) Hit(b * beat, Drum.CLICK, 0.75) else Hit((b + split) * beat, Drum.CLICK, 0.4)
                } + Hit(b * beat, if (b % 2 == 0) Drum.KICK else Drum.SNARE, 0.75)
            },
        )
    }

    fun drums(drum: Drum): Score = Score(
        if (drum == Drum.CRASH) listOf(Hit(0.0, drum), Hit(1.3, drum))
        else listOf(0.0, 0.5, 0.75, 1.0).map { Hit(it, drum) },
    )

    // endregion

    // region Phrases

    private val phrases = listOf(
        listOf(0, 2, 4, 5, 7, 5, 4, 0),
        listOf(0, 4, 7, 4, 5, 2, 4, 0),
        listOf(7, 5, 4, 2, 4, 5, 2, 0),
        listOf(0, 0, 7, 7, 9, 9, 7, 4),
    )

    fun phrase(p: Playing, step: Double = 0.3, hold: Double = 0.95, velocity: (Int) -> Double = { 0.7 }): Score =
        line(phrases.cycled(p.variation).map { p.root + it }, step, p.instrument, hold, velocity, lastExtra = if (hold < 0.6) 0.0 else 0.4)

    fun loudness(velocity: Double, p: Playing): Score {
        val middle = phrase(p, 0.24) { 0.55 }
        return middle.then(phrase(p, 0.24) { velocity }, gap = 0.7).copy(levelled = false)
    }

    fun swell(from: Double, to: Double, p: Playing): Score {
        val notes = phrases.cycled(p.variation) + phrases.cycled(p.variation + 1)
        return line(notes.map { p.root + it }, 0.24, p.instrument, velocity = { i -> from * (to / from).pow(i / 15.0) })
            .copy(levelled = false)
    }

    fun texture(kind: String, p: Playing): Score {
        val step = 0.42
        val tune = phrases.cycled(p.variation)
        fun voice(shift: Int, delay: Int, instrument: Instrument, velocity: Double) = tune.mapIndexed { i, offset ->
            Note((i + delay) * step, step * if (i == tune.lastIndex) 1.8 else 0.95, p.root + offset + shift.toDouble(), velocity, instrument)
        }
        val solo = voice(0, 0, Instrument.FLUTE, 0.8)
        return Score(
            when (kind) {
                "solo" -> solo
                "chords" -> solo + listOf(listOf(-12, -8, -5), listOf(-12, -7, -3), listOf(-13, -10, -5), listOf(-12, -8, -5))
                    .flatMapIndexed { i, chord ->
                        chord.map { Note(i * 2 * step, step * 1.9, p.root + it.toDouble(), 0.6, Instrument.PIANO) }
                    }
                "drone" -> solo + listOf(-12, -5).map { Note(0.0, step * 9, p.root + it.toDouble(), 0.6, Instrument.ORGAN) }
                "round" -> solo + voice(-12, 2, Instrument.CLARINET, 0.8)
                else -> error("Unknown texture $kind")
            },
        )
    }

    // endregion
}
