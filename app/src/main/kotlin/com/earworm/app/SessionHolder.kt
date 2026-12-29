package com.earworm.app

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.earworm.app.audio.Jukebox
import com.earworm.core.Answer
import com.earworm.core.Concept
import com.earworm.core.Drum
import com.earworm.core.Grade
import com.earworm.core.Hit
import com.earworm.core.Instrument
import com.earworm.core.Note
import com.earworm.core.Question
import com.earworm.core.Response
import com.earworm.core.Score
import com.earworm.core.SessionPlan
import com.earworm.core.SessionResult
import com.earworm.core.Settings
import com.earworm.core.Stage
import com.earworm.core.TapTempo
import com.earworm.core.TrainingSession

/** One moment of a session, as the screen sees it. */
data class SessionMoment(
    val step: Int,
    val stage: Stage,
    val lesson: Concept?,
    val lessonIndex: Int,
    val question: Question?,
    val grade: Grade?,
    val run: Int,
    val practiceDone: Float,
    val testResults: List<Boolean>,
    /** The option the learner has touched. */
    val picked: Int? = null,
    val keys: List<Int> = emptyList(),
    val taps: List<Long> = emptyList(),
)

/** Connects a [TrainingSession] to the screen and the speaker. */
class SessionHolder(
    val plan: SessionPlan,
    strength: (String) -> Float,
    val jukebox: Jukebox,
    val settings: Settings,
    private val onFinished: (SessionResult) -> Unit,
) {
    private val session = TrainingSession(plan, strength)
    private val startedAt = SystemClock.elapsedRealtime()

    var moment: SessionMoment by mutableStateOf(look(0))
        private set

    private fun look(step: Int) = SessionMoment(
        step = step,
        stage = session.stage,
        lesson = session.lesson,
        lessonIndex = session.lessonIndex,
        question = session.question,
        grade = session.grade,
        run = session.run,
        practiceDone = if (session.practiceTotal == 0) 1f else session.practiceAsked / session.practiceTotal.toFloat(),
        testResults = session.testResults.toList(),
    )

    fun advance() {
        jukebox.stop()
        session.advance()
        if (session.stage == Stage.DONE) {
            onFinished(session.result(((SystemClock.elapsedRealtime() - startedAt) / 1000).toInt()))
        } else {
            moment = look(moment.step + 1)
        }
    }

    // region Listening

    /** Plays whatever the current step is about. Called when a step appears and by the big play button. */
    fun listen(after: Long = 0) {
        val question = moment.question
        val answer = question?.answer
        when {
            moment.lesson != null -> hear(moment.lesson!!, after)
            question?.score != null -> jukebox.play(MAIN, question.score!!, after)
            answer is Answer.Sounds -> jukebox.playAll(answer.options.mapIndexed { i, option -> optionKey(i) to option.score!! }, after)
        }
    }

    fun hear(concept: Concept, after: Long = 0) = jukebox.play(concept.id, concept.play(), after)

    fun hearAnchor() = moment.question?.anchor?.let { jukebox.play(ANCHOR, it) }

    fun hearOption(index: Int) {
        val options = when (val answer = moment.question?.answer) {
            is Answer.Names -> answer.options
            is Answer.Sounds -> answer.options
            else -> return
        }
        options[index].score?.let { jukebox.play(optionKey(index), it) }
    }

    // endregion

    // region Answering

    /** A name was touched. That is the answer; afterwards, touching names plays them for comparison. */
    fun pickName(index: Int) {
        if (moment.grade != null) hearOption(index) else {
            moment = moment.copy(picked = index)
            submit(Response.Picked(index))
        }
    }

    /** A sound was touched. It plays, and becomes the answer only once confirmed. */
    fun pickSound(index: Int) {
        if (moment.grade == null) moment = moment.copy(picked = index)
        hearOption(index)
    }

    fun pressKey(key: Int) {
        val answer = moment.question?.answer as? Answer.Keys ?: return
        // In the test the keys stay silent, or the answer could be found by trying them all.
        if (moment.stage != Stage.TEST || moment.grade != null) {
            jukebox.tap(Score(listOf(Note(0.0, 0.5, 60.0 + key))))
        }
        if (moment.grade != null) return
        moment = moment.copy(
            keys = when {
                answer.melody.size == 1 -> listOf(key)
                moment.keys.size < answer.melody.size -> moment.keys + key
                else -> moment.keys
            },
        )
    }

    fun undoKey() {
        if (moment.grade == null) moment = moment.copy(keys = moment.keys.dropLast(1))
    }

    fun tapBeat(uptimeMillis: Long) {
        if (moment.grade != null || moment.question?.answer !is Answer.Taps) return
        val last = moment.taps.lastOrNull()
        val restarted = last != null && uptimeMillis - last > TapTempo.RESET_MILLIS
        moment = moment.copy(taps = (if (restarted) emptyList() else moment.taps) + uptimeMillis)
        if (moment.taps.size >= TapTempo.TAPS_NEEDED) submit(Response.Tapped(TapTempo.bpm(moment.taps)!!))
    }

    val canCheck: Boolean
        get() = moment.grade == null && when (val answer = moment.question?.answer) {
            is Answer.Sounds -> moment.picked != null
            is Answer.Keys -> moment.keys.size == answer.melody.size
            else -> false
        }

    fun check() {
        if (!canCheck) return
        when (moment.question?.answer) {
            is Answer.Sounds -> submit(Response.Picked(moment.picked!!))
            is Answer.Keys -> submit(Response.Played(moment.keys))
            else -> Unit
        }
    }

    private fun submit(response: Response) {
        jukebox.stop()
        val grade = session.submit(response)
        moment = look(moment.step).copy(picked = moment.picked, keys = moment.keys, taps = moment.taps)
        if (settings.answerSounds) jukebox.tap(if (grade.correct) RIGHT else WRONG)
    }

    // endregion

    companion object {
        const val MAIN = "main"
        const val ANCHOR = "anchor"
        fun optionKey(index: Int) = "option$index"

        // Deliberately unpitched: a chime would leave a stray note in the learner's ear.
        private val RIGHT = Score(listOf(Hit(0.0, Drum.CLICK, 0.35), Hit(0.08, Drum.CLICK, 0.6)), levelled = false)
        private val WRONG = Score(listOf(Hit(0.0, Drum.TOM, 0.45)), levelled = false)

        val FANFARE = Score(
            listOf(0, 4, 7, 12, 16).mapIndexed { i, offset -> Note(i * 0.1, 0.5, 60.0 + offset, 0.7, Instrument.MARIMBA) } +
                listOf(48, 60, 64, 67, 72).map { Note(0.55, 1.0, it.toDouble(), 0.6) } +
                Hit(0.55, Drum.CRASH, 0.25),
        )
    }
}
