package com.earworm.core

import com.earworm.core.Concepts as C

/**
 * One step on a track's path. A session at this level introduces [introduces], practises [pool], and ends with a test.
 */
class Level(
    val id: String,
    val track: Track,
    val number: Int,
    val title: String,
    val introduces: List<Concept>,
    val pool: List<Concept>,
    val drill: Drill,
) {
    override fun toString() = id
}

/** How hard a self-made practice session should be. */
enum class Difficulty(val label: String) { GENTLE("Gentle"), NORMAL("Normal"), TOUGH("Tough") }

object Curriculum {
    const val TEST_LENGTH = 8

    private class Builder(val track: Track) {
        val levels = mutableListOf<Level>()

        fun level(title: String, new: List<Concept>, review: List<Concept> = emptyList(), drill: Drill = Drill()) {
            val number = levels.size + 1
            levels += Level("${track.name.lowercase()}.$number", track, number, title, new, (review + new).distinct(), drill)
        }
    }

    private fun track(track: Track, build: Builder.() -> Unit) = Builder(track).apply(build).levels.toList()

    private val nameOnly = listOf(Format.NAME_IT)
    private val withMeaning = listOf(Format.NAME_IT, Format.NAME_IT, Format.FIND_IT, Format.DEFINE_IT)
    private val band = listOf(Instrument.PIANO, Instrument.GUITAR, Instrument.ORGAN)
    private val melodic = listOf(Instrument.PIANO, Instrument.GUITAR, Instrument.FLUTE, Instrument.CLARINET)

    private fun notes(vararg semitones: Int) = semitones.map { C.notes[it] }
    private fun intervals(vararg semitones: Int) = semitones.map { C.interval(it) }
    private fun bpms(vararg values: Int) = values.map { C.bpm(it) }

    val levels: Map<Track, List<Level>> = mapOf(
        Track.PITCH to track(Track.PITCH) {
            level("Big leaps", listOf(C.higher, C.lower), drill = Drill(gap = 7..12))
            level("Smaller steps", emptyList(), listOf(C.higher, C.lower), Drill(gap = 2..4))
            level("Same or different?", listOf(C.same), listOf(C.higher, C.lower), Drill(gap = 1..2, instruments = melodic, formats = nameOnly))
            level("Melody shapes", listOf(C.rising, C.falling, C.arch, C.valley), drill = Drill(instruments = melodic))
            level("Count the notes", listOf(C.oneNote, C.twoNotes, C.threeNotes), drill = Drill(formats = nameOnly))
            level("In tune?", listOf(C.flat, C.inTune, C.sharp), drill = Drill(cents = 60, formats = nameOnly))
            level("Thicker chords", listOf(C.fourNotes), listOf(C.oneNote, C.twoNotes, C.threeNotes), Drill(instruments = band, formats = nameOnly))
            level("Golden ears", emptyList(), listOf(C.flat, C.inTune, C.sharp), Drill(cents = 30, instruments = melodic, formats = nameOnly))
        },
        Track.NOTES to track(Track.NOTES) {
            level("C, D and E", notes(0, 2, 4))
            level("Up to G", notes(5, 7), notes(0, 2, 4))
            level("All the white keys", notes(9, 11), notes(0, 2, 4, 5, 7))
            level("Two in a row", emptyList(), notes(0, 2, 4, 5, 7), Drill(melody = 2))
            level("Black keys", notes(1, 3, 6, 8, 10))
            level("All twelve", emptyList(), C.notes)
            level("Three-note tunes", emptyList(), notes(0, 2, 4, 5, 7, 9, 11), Drill(melody = 3, instruments = melodic))
            level("Play it by ear", emptyList(), C.notes, Drill(melody = 4, instruments = melodic))
        },
        Track.INTERVALS to track(Track.INTERVALS) {
            level("Three landmarks", intervals(4, 7, 12))
            level("Tiny steps", intervals(1, 2), intervals(7))
            level("Sad and sunny 3rds", intervals(3), intervals(2, 4))
            level("4ths and 5ths", intervals(5), intervals(4, 7, 12))
            level("Wide 6ths", intervals(8, 9), intervals(7, 12))
            level("Tense ones", intervals(6, 10, 11), intervals(12))
            level("All going up", emptyList(), C.intervals, Drill(instruments = melodic))
            level("Going down", emptyList(), intervals(1, 2, 3, 4, 5, 7, 12), Drill(motions = listOf(Motion.DOWN)))
            level("Both together", emptyList(), intervals(1, 3, 4, 5, 6, 7, 12), Drill(motions = listOf(Motion.TOGETHER), instruments = band))
            level("Any interval, any way", emptyList(), C.intervals, Drill(motions = Motion.entries, instruments = band))
        },
        Track.CHORDS to track(Track.CHORDS) {
            level("Major or minor?", listOf(C.major, C.minor), drill = Drill(spellOut = true))
            level("Major or minor, no help", emptyList(), listOf(C.major, C.minor), Drill(instruments = band))
            level("Tense triads", listOf(C.diminished, C.augmented), listOf(C.major, C.minor), Drill(spellOut = true))
            level("Suspended", listOf(C.sus2, C.sus4), listOf(C.major, C.minor), Drill(spellOut = true))
            level("Every triad", emptyList(), listOf(C.major, C.minor, C.diminished, C.augmented, C.sus2, C.sus4), Drill(instruments = band))
            level("How phrases end", listOf(C.perfectCadence, C.halfCadence), drill = Drill(formats = withMeaning))
            level("Sevenths", listOf(C.dominant7, C.major7, C.minor7), drill = Drill(spellOut = true))
            level("Four cadences", listOf(C.plagalCadence, C.deceptiveCadence), listOf(C.perfectCadence, C.halfCadence), Drill(formats = withMeaning))
            level("Famous progressions", listOf(C.popProgression, C.doowop, C.minorStart), drill = Drill(instruments = band))
            level("Inversions", listOf(C.rootPosition, C.firstInversion, C.secondInversion), drill = Drill(spellOut = true, formats = nameOnly))
            level("Dark sevenths", listOf(C.halfDim, C.dim7, C.minorMajor7), listOf(C.minor7))
            level("Jazz and rock moves", listOf(C.twoFiveOne, C.rockProgression), listOf(C.popProgression, C.doowop, C.minorStart), Drill(instruments = band))
            level("Rich colours", listOf(C.six, C.add9, C.nine, C.minor9), listOf(C.major7))
            level("Chord master", emptyList(), C.all.filter { it.group == Group.CHORD }, Drill(instruments = band))
        },
        Track.SCALES to track(Track.SCALES) {
            level("Major or minor?", listOf(C.majorScale, C.minorScale))
            level("Five-note scales", listOf(C.majorPentatonic, C.minorPentatonic), listOf(C.majorScale, C.minorScale))
            level("Get the blues", listOf(C.blues), listOf(C.majorPentatonic, C.minorPentatonic), Drill(instruments = melodic))
            level("Three kinds of minor", listOf(C.harmonicMinor, C.melodicMinor), listOf(C.minorScale))
            level("Folk and rock modes", listOf(C.dorian, C.mixolydian), listOf(C.majorScale, C.minorScale))
            level("Dreamlike scales", listOf(C.wholeTone, C.chromatic), listOf(C.majorScale))
            level("Bright and dark modes", listOf(C.lydian, C.phrygian, C.locrian), listOf(C.majorScale, C.minorScale))
            level("Scale master", emptyList(), C.all.filter { it.group == Group.SCALE }, Drill(instruments = melodic))
        },
        Track.TEMPO to track(Track.TEMPO) {
            level("Faster or slower?", listOf(C.faster, C.slower))
            level("Tap along", listOf(C.pulse), drill = Drill(tapTolerance = 0.1))
            level("Slow, walking, fast", listOf(C.largo, C.andante, C.allegro), drill = Drill(formats = withMeaning))
            level("Speeding up, slowing down", listOf(C.accelerando, C.steady, C.ritardando), drill = Drill(formats = withMeaning))
            level("A closer race", emptyList(), listOf(C.faster, C.slower), Drill(speedRatio = 1.12..1.18, formats = nameOnly))
            level("Five tempo words", listOf(C.moderato, C.presto), listOf(C.largo, C.andante, C.allegro), Drill(formats = withMeaning))
            level("Guess the bpm", bpms(60, 90, 120, 180))
            level("Steady hands", emptyList(), listOf(C.pulse), Drill(tapTolerance = 0.05))
            level("Human metronome", bpms(75, 105, 135, 150), bpms(60, 90, 120, 180), Drill(formats = nameOnly))
        },
        Track.METER to track(Track.METER) {
            level("Waltz or not?", listOf(C.threeFour, C.fourFour))
            level("March, waltz, pop", listOf(C.twoFour), listOf(C.threeFour, C.fourFour))
            level("Splitting the beat", listOf(C.straight, C.triplets, C.sixteenths))
            level("Rolling along", listOf(C.sixEight), listOf(C.threeFour, C.fourFour))
            level("Swing it", listOf(C.swing), listOf(C.straight, C.triplets, C.sixteenths))
            level("Odd ones out", listOf(C.fiveFour, C.sevenEight), listOf(C.threeFour, C.fourFour))
            level("Rolling in threes", listOf(C.nineEight, C.twelveEight), listOf(C.sixEight))
            level("Any time at all", emptyList(), C.all.filter { it.group == Group.METER }, Drill(instruments = band))
        },
        Track.WORDS to track(Track.WORDS) {
            level("Soft and loud", listOf(C.piano, C.mezzo, C.forte), drill = Drill(formats = withMeaning))
            level("Four instruments", listOf(C.pianoVoice, C.guitar, C.flute, C.organ))
            level("Growing and fading", listOf(C.crescendo, C.evenVolume, C.diminuendo), drill = Drill(formats = withMeaning))
            level("Smooth or spiky", listOf(C.legato, C.staccato, C.accented), drill = Drill(formats = withMeaning, instruments = listOf(Instrument.CLARINET, Instrument.ORGAN, Instrument.FLUTE)))
            level("The drum kit", listOf(C.kick, C.snare, C.hat, C.tom, C.crash))
            level("Wobbles and slides", listOf(C.vibrato, C.tremolo, C.trill, C.glissando, C.arpeggio), drill = Drill(formats = withMeaning))
            level("The whole band", listOf(C.violin, C.trumpet, C.clarinet, C.marimba), listOf(C.pianoVoice, C.guitar, C.flute, C.organ))
            level("Woven together", listOf(C.soloLine, C.accompanied, C.drone, C.round), drill = Drill(formats = withMeaning))
        },
    )

    val all: List<Level> = Track.entries.flatMap { levels.getValue(it) }
    private val byId = all.associateBy { it.id }

    fun find(id: String): Level? = byId[id]
    fun levels(track: Track): List<Level> = levels.getValue(track)
    fun after(level: Level): Level? = levels(level.track).getOrNull(level.number)

    /** Concepts of a track in the order they are taught, grouped by what they can be compared with. */
    fun concepts(track: Track): Map<Group, List<Concept>> = C.all.filter { it.track == track }.groupBy { it.group }

    /**
     * A test is eight questions. With only two or three answers to choose from, lucky guesses are common,
     * so those levels ask for seven right; the rest ask for six.
     */
    fun passMark(level: Level): Int {
        val choices = level.pool.groupBy { it.group }.values.minOf { it.size }
        val guessable = choices <= 3 && level.pool.none { it.group == Group.PULSE } && level.drill.melody == 1
        return if (guessable) 7 else 6
    }

    fun passMark(length: Int): Int = (length * 3 + 3) / 4

    /** Settings for practice the learner puts together themselves. */
    fun drill(difficulty: Difficulty): Drill = when (difficulty) {
        Difficulty.GENTLE -> Drill(spellOut = true, gap = 6..12, cents = 60, speedRatio = 1.4..1.7, tapTolerance = 0.12)
        Difficulty.NORMAL -> Drill(instruments = band, gap = 2..5, cents = 45, speedRatio = 1.2..1.35, tapTolerance = 0.08)
        Difficulty.TOUGH -> Drill(
            instruments = melodic, motions = Motion.entries, gap = 1..2, cents = 25,
            speedRatio = 1.08..1.14, tapTolerance = 0.05, melody = 3, formats = nameOnly,
        )
    }
}
