package com.earworm.core

import kotlin.math.abs
import kotlin.math.max
import kotlin.random.Random

/** How a question may be put to the learner. */
enum class Format {
    /** Hear a sound, choose its name. */
    NAME_IT,

    /** Read a name, choose the sound that matches. */
    FIND_IT,

    /** Read a term, choose what it means. */
    DEFINE_IT,
}

/** How hard the questions of a level are, independent of which concepts it covers. */
data class Drill(
    val instruments: List<Instrument> = listOf(Instrument.PIANO),
    val motions: List<Motion> = listOf(Motion.UP),
    val spellOut: Boolean = false,
    val gap: IntRange = 5..9,
    val cents: Int = 50,
    val speedRatio: ClosedFloatingPointRange<Double> = 1.35..1.6,
    /** How far off a tapped tempo may be, as a fraction. */
    val tapTolerance: Double = 0.1,
    /** How many notes to play back on the keyboard. */
    val melody: Int = 1,
    val formats: List<Format> = listOf(Format.NAME_IT, Format.NAME_IT, Format.FIND_IT),
)

data class Choice(val label: String, val score: Score?)

sealed interface Answer {
    /** Pick one of several names. Each carries its own sound so mistakes can be compared by ear. */
    data class Names(val options: List<Choice>, val correct: Int) : Answer

    /** Pick one of several sounds. Labels are only revealed afterwards. */
    data class Sounds(val options: List<Choice>, val correct: Int) : Answer

    /** Play the notes on a keyboard starting at middle C. Only [enabled] pitch classes may be pressed. */
    data class Keys(val melody: List<Int>, val enabled: Set<Int>) : Answer

    /** Tap in time with the music. */
    data class Taps(val bpm: Double, val tolerance: Double) : Answer
}

sealed interface Response {
    data class Picked(val index: Int) : Response
    /** Semitones above middle C, in the order they were pressed. */
    data class Played(val keys: List<Int>) : Response
    data class Tapped(val bpm: Double) : Response
}

data class Grade(
    val correct: Boolean,
    /** What each concept in the question contributed, by concept id. */
    val evidence: List<Pair<String, Boolean>>,
    val headline: String,
    val detail: String,
)

data class Question(
    val concept: Concept,
    val prompt: String,
    /** A term shown large, for questions that are read rather than heard. */
    val term: String? = null,
    /** The sound to play. Null when the options carry the sound, or the question is about meaning. */
    val score: Score?,
    /** A steadying sound the learner may replay at any time, such as middle C. */
    val anchor: Score? = null,
    val answer: Answer,
) {
    fun grade(response: Response): Grade = when (answer) {
        is Answer.Names -> gradePick(answer.options, answer.correct, (response as Response.Picked).index)
        is Answer.Sounds -> gradePick(answer.options, answer.correct, (response as Response.Picked).index)
        is Answer.Keys -> gradeKeys(answer, (response as Response.Played).keys)
        is Answer.Taps -> gradeTaps(answer, (response as Response.Tapped).bpm)
    }

    private fun gradePick(options: List<Choice>, correct: Int, picked: Int): Grade {
        val right = picked == correct
        return Grade(
            correct = right,
            evidence = listOf(concept.id to right),
            headline = when {
                term != null -> "$term: ${options[correct].label.replaceFirstChar { it.lowercase() }}"
                right -> concept.name
                else -> "That was ${concept.nameInSentence}"
            },
            detail = concept.tip,
        )
    }

    private fun gradeKeys(answer: Answer.Keys, keys: List<Int>): Grade {
        val evidence = answer.melody.mapIndexed { i, note -> Concepts.notes[note].id to (keys.getOrNull(i) == note) }
        val right = keys == answer.melody
        val names = answer.melody.joinToString(" ") { Concepts.noteNames[it] }
        return Grade(right, evidence, if (right) names else "That was $names", concept.tip.takeIf { answer.melody.size == 1 } ?: "Compare each note with the C you hear first.")
    }

    private fun gradeTaps(answer: Answer.Taps, bpm: Double): Grade {
        val drift = (bpm - answer.bpm) / answer.bpm
        val right = abs(drift) <= answer.tolerance
        val target = Math.round(answer.bpm)
        val yours = Math.round(bpm)
        return Grade(
            correct = right,
            evidence = listOf(concept.id to right),
            headline = when {
                right && abs(drift) <= 0.02 -> "Locked in at $yours bpm"
                right -> "In the pocket: $yours bpm"
                drift > 0 -> "A bit fast: $yours bpm"
                else -> "A bit slow: $yours bpm"
            },
            detail = if (right) "The beat was $target bpm." else "The beat was $target bpm. ${concept.tip}",
        )
    }
}

/** Writes questions. Each call draws fresh notes, so nothing can be learned by rote. */
class QuestionWriter(private val random: Random) {

    fun write(concept: Concept, pool: List<Concept>, drill: Drill, maxOptions: Int = 4): Question = when (concept.group) {
        Group.KEY -> keyboard(concept, pool, drill)
        Group.PULSE -> tapping(concept, drill)
        else -> multipleChoice(concept, pool.filter { it.group == concept.group }.distinct(), drill, maxOptions)
    }

    private fun multipleChoice(concept: Concept, rivals: List<Concept>, drill: Drill, maxOptions: Int): Question {
        val others = (rivals - concept).shuffled(random)
        require(others.isNotEmpty()) { "${concept.id} has nothing to be compared with" }
        // Keep the order of the lesson so the buttons do not jump around between questions.
        val options = (others.take(maxOptions - 1) + concept).sortedBy { rivals.indexOf(it) }
        val playing = playing(concept, drill)

        val format = drill.formats.filter { it != Format.DEFINE_IT || options.size >= 3 }.random(random)
        return when (format) {
            Format.NAME_IT -> Question(
                concept = concept,
                prompt = concept.group.ask,
                score = concept.play(playing),
                answer = Answer.Names(options.map { Choice(it.name, it.play(playing)) }, options.indexOf(concept)),
            )

            Format.FIND_IT -> {
                val pair = listOf(concept, others.first()).shuffled(random)
                Question(
                    concept = concept,
                    prompt = concept.group.pick(concept.nameInSentence),
                    score = null,
                    answer = Answer.Sounds(pair.map { Choice(it.name, it.play(playing)) }, pair.indexOf(concept)),
                )
            }

            Format.DEFINE_IT -> {
                val shuffled = options.shuffled(random)
                Question(
                    concept = concept,
                    prompt = "What does this word mean?",
                    term = concept.name,
                    score = null,
                    answer = Answer.Names(shuffled.map { Choice(it.meaning, it.play(playing)) }, shuffled.indexOf(concept)),
                )
            }
        }
    }

    private fun keyboard(concept: Concept, pool: List<Concept>, drill: Drill): Question {
        val notes = Concepts.notes
        val enabled = (pool.filter { it.group == Group.KEY } + concept).map { notes.indexOf(it) }.toSet()
        val melody = mutableListOf(notes.indexOf(concept))
        while (melody.size < drill.melody) {
            // Do not repeat a note straight away; a repeated note is easily mistaken for a single long one.
            val next = (enabled - melody.last()).ifEmpty { enabled }.random(random)
            melody += next
        }
        val instrument = drill.instruments.random(random)
        return Question(
            concept = concept,
            prompt = if (drill.melody == 1) "First you hear C. Which note comes next?" else "First you hear C. Play back the ${drill.melody} notes after it.",
            score = Concepts.noteAfterHome(melody, instrument),
            anchor = Concepts.homeNote(instrument),
            answer = Answer.Keys(melody, enabled),
        )
    }

    private fun tapping(concept: Concept, drill: Drill): Question {
        val playing = playing(concept, drill).copy(bpm = random.nextInt(62, 156).toDouble())
        return Question(
            concept = concept,
            prompt = concept.group.ask,
            score = concept.play(playing),
            answer = Answer.Taps(playing.bpm, drill.tapTolerance),
        )
    }

    private fun playing(concept: Concept, drill: Drill): Playing = Playing(
        root = concept.roots.pick(random),
        instrument = drill.instruments.random(random),
        motion = drill.motions.random(random),
        spellOut = drill.spellOut,
        gap = drill.gap.pick(random),
        cents = drill.cents,
        bpm = random.nextInt(84, 122).toDouble(),
        speedRatio = drill.speedRatio.start + random.nextDouble() * (drill.speedRatio.endInclusive - drill.speedRatio.start),
        variation = random.nextInt(0, 60),
    )
}

private val everydayWords = setOf(
    Group.DIRECTION, Group.SHAPE, Group.COUNT, Group.TUNING, Group.SPEED, Group.INSTRUMENT, Group.DRUM,
)

/** Musical terms keep their capital so they stand out; everyday words do not need one. */
private val Concept.nameInSentence: String
    get() = if (group in everydayWords) name.lowercase() else name

/**
 * Works out a tempo from tap times.
 *
 * Uses the median gap, so one missed or doubled tap does not ruin an otherwise steady run.
 */
object TapTempo {
    const val TAPS_NEEDED = 8
    /** A pause longer than this starts a new count. */
    const val RESET_MILLIS = 2_200L

    fun bpm(tapMillis: List<Long>): Double? {
        val gaps = tapMillis.zipWithNext { a, b -> max(1L, b - a) }.sorted()
        if (gaps.isEmpty()) return null
        val middle = gaps.size / 2
        val median = if (gaps.size % 2 == 1) gaps[middle].toDouble() else (gaps[middle - 1] + gaps[middle]) / 2.0
        // Average the gaps near the median: steadier than the median alone, still immune to outliers.
        val typical = gaps.filter { abs(it - median) <= median * 0.2 }.ifEmpty { listOf(median.toLong()) }
        return 60_000.0 / typical.average()
    }
}
