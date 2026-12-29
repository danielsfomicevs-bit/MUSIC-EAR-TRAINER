package com.earworm.core

/** The voices the synthesiser can play. */
enum class Instrument { PIANO, GUITAR, FLUTE, ORGAN, VIOLIN, TRUMPET, CLARINET, MARIMBA, BASS }

enum class Drum { KICK, SNARE, HAT, TOM, CRASH, CLICK }

enum class Effect { NONE, VIBRATO, TREMOLO, GLIDE }

sealed interface SoundEvent {
    /** Start time in seconds. */
    val at: Double
    val velocity: Double
}

/**
 * A pitched note. [pitch] is a MIDI number (60 = middle C) and may be fractional for detuned notes.
 * [glideTo] is only used with [Effect.GLIDE].
 */
data class Note(
    override val at: Double,
    val length: Double,
    val pitch: Double,
    override val velocity: Double = 0.8,
    val instrument: Instrument = Instrument.PIANO,
    val effect: Effect = Effect.NONE,
    val glideTo: Double = pitch,
) : SoundEvent {
    init {
        require(length > 0) { "A note needs a positive length" }
    }
}

data class Hit(
    override val at: Double,
    val drum: Drum,
    override val velocity: Double = 0.8,
) : SoundEvent

/**
 * A short piece of music, ready to be synthesised.
 *
 * [levelled] clips are brought to a common loudness. Clips that teach loudness itself turn it off.
 */
data class Score(val events: List<SoundEvent>, val levelled: Boolean = true) {
    val notes: List<Note> get() = events.filterIsInstance<Note>()
    val hits: List<Hit> get() = events.filterIsInstance<Hit>()

    /** When the last event stops being held, before its natural ring-out. */
    val seconds: Double =
        events.maxOfOrNull { if (it is Note) it.at + it.length else it.at + 0.15 } ?: 0.0

    fun shiftedBy(seconds: Double): Score = copy(
        events = events.map {
            when (it) {
                is Note -> it.copy(at = it.at + seconds)
                is Hit -> it.copy(at = it.at + seconds)
            }
        },
    )

    /** Plays [other] after this score, with [gap] seconds of silence between. */
    fun then(other: Score, gap: Double = 0.45): Score =
        Score(events + other.shiftedBy(seconds + gap).events, levelled && other.levelled)
}
