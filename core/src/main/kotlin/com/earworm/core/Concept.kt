package com.earworm.core

import kotlin.random.Random

/** The eight things a learner can choose to train. */
enum class Track(val title: String, val promise: String) {
    PITCH("Pitch", "High or low, in tune or not"),
    NOTES("Notes", "Name the notes you hear"),
    INTERVALS("Intervals", "Measure the distance between two notes"),
    CHORDS("Chords", "Recognise chords and how they move"),
    SCALES("Scales", "Hear the mood of each scale and mode"),
    TEMPO("Tempo", "Feel, tap and name the speed"),
    METER("Time signatures", "Count the beats in a bar"),
    WORDS("Words & sounds", "Musical terms, instruments and textures"),
}

/** A set of concepts that can be sensibly confused with each other, and how to ask about them. */
enum class Group(val ask: String, private val pickPattern: String = "Which one is %s?") {
    DIRECTION("How does the second note compare?", "Which second note is %s?"),
    SHAPE("What shape does the melody make?"),
    COUNT("How many notes sound together?", "Which one has %s?"),
    TUNING("Is the last note in tune?", "Which last note is %s?"),
    KEY("Which note is this?"),
    INTERVAL("How far apart are the two notes?"),
    CHORD("What kind of chord is this?"),
    INVERSION("Which note is at the bottom of the chord?"),
    CADENCE("How does the phrase end?"),
    PROGRESSION("Which chord progression is this?"),
    SCALE("Which scale is this?"),
    SPEED("How does the second beat compare?", "Which second beat is %s?"),
    PULSE("Tap along with the beat"),
    TEMPO_WORD("Which tempo word fits?"),
    SPEED_CHANGE("What happens to the speed?"),
    BPM("How many beats per minute?"),
    METER("What is the time signature?", "Which one is in %s?"),
    FEEL("How is each beat divided?"),
    LOUDNESS("How loud is the second phrase?"),
    LOUDNESS_CHANGE("What happens to the loudness?"),
    TOUCH("How are the notes played?"),
    INSTRUMENT("Which instrument is this?", "Which one is the %s?"),
    DRUM("Which drum sound is this?", "Which one is the %s?"),
    EFFECT("What is happening to the note?"),
    TEXTURE("How are the parts woven together?"),
    ;

    fun pick(name: String): String = pickPattern.format(name)
}

enum class Motion { UP, DOWN, TOGETHER }

/** The choices a [Concept] needs in order to be turned into sound. Shared by all options of a question. */
data class Playing(
    /** MIDI number the example is built on. */
    val root: Int = 60,
    val instrument: Instrument = Instrument.PIANO,
    val motion: Motion = Motion.UP,
    /** Play chords one note at a time before playing them together. */
    val spellOut: Boolean = true,
    /** How far apart two notes are, in semitones, when the concept is only about direction. */
    val gap: Int = 7,
    /** How far out of tune an out-of-tune note is. */
    val cents: Int = 50,
    val bpm: Double = 100.0,
    /** How much faster or slower the second beat is. */
    val speedRatio: Double = 1.4,
    /** Picks between equivalent melodies so repeated questions do not sound identical. */
    val variation: Int = 0,
)

/**
 * One thing worth recognising by ear.
 *
 * [meaning] is a short definition; [tip] says what to listen for.
 */
class Concept internal constructor(
    val id: String,
    val track: Track,
    val group: Group,
    val name: String,
    val meaning: String,
    val tip: String,
    /** Where a comfortable root lies for this concept. */
    val roots: IntRange,
    private val compose: (Playing) -> Score,
) {
    fun play(playing: Playing = defaultPlaying): Score = compose(playing)

    val defaultPlaying: Playing get() = Playing(root = if (60 in roots) 60 else roots.first)

    override fun equals(other: Any?) = other is Concept && other.id == id
    override fun hashCode() = id.hashCode()
    override fun toString() = id
}

internal fun <T> List<T>.cycled(index: Int): T = this[index.mod(size)]

internal fun IntRange.pick(random: Random): Int = random.nextInt(first, last + 1)
