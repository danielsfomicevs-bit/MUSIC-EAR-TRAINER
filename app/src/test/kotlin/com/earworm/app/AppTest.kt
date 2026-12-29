package com.earworm.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.earworm.app.audio.Sounds
import com.earworm.core.Answer
import com.earworm.core.ConceptStat
import com.earworm.core.Concepts
import com.earworm.core.Curriculum
import com.earworm.core.LevelRecord
import com.earworm.core.Profile
import com.earworm.core.Score
import com.earworm.core.SessionPlan
import com.earworm.core.Stage
import com.earworm.core.TapTempo
import com.earworm.core.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.TimeUnit

class SilentSounds : Sounds {
    val played = mutableListOf<Score>()
    val tapped = mutableListOf<Score>()
    override suspend fun play(score: Score) { played += score }
    override fun tap(score: Score) { tapped += score }
    override fun prepare(score: Score) = Unit
    override fun isMuted() = false
    override fun release() = Unit
}

class SilentApp : EarwormApp() {
    override val sounds = SilentSounds()
}

@RunWith(AndroidJUnit4::class)
class AppTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private val model get() = ViewModelProvider(rule.activity)[AppViewModel::class.java]
    private val app get() = rule.activity.application as SilentApp

    private fun shot(name: String) {
        rule.waitForIdle()
        // Dialogs and sheets live in their own window, so paint every window in turn.
        val windows = rule.onAllNodes(isRoot()).fetchSemanticsNodes().map { (it.root as ViewRootForTest).view.rootView }.distinct()
        val bitmap = Bitmap.createBitmap(windows.first().width, windows.first().height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { windows.forEach { it.draw(Canvas(bitmap)) } }
        File("build/screens").apply { mkdirs() }.resolve("$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun tap(text: String) = rule.onNodeWithText(text).performClick()

    private fun experienced() {
        val passed = Curriculum.levels.values.flatMap { it.take(3) }.associate { it.id to LevelRecord(true, if (it.number == 2) 8 else 7, 1) }
        val stats = Concepts.all.filterIndexed { i, _ -> i % 3 != 0 }.associate { it.id to ConceptStat(8, 5, (it.id.hashCode().mod(80) + 15) / 100f) }
        val today = model.day()
        rule.runOnUiThread { model.choose(Track.CHORDS) }
        app.store.update {
            Profile(
                onboarded = true, track = Track.CHORDS, xp = 1840, streak = 5, bestStreak = 9, lastDay = today - 1,
                xpByDay = mapOf(today - 1 to 140, today - 2 to 60, today - 3 to 155, today - 5 to 125, today to 70),
                levels = passed, stats = stats, badges = setOf(com.earworm.core.Badge.FIRST_PASS, com.earworm.core.Badge.STREAK_3, com.earworm.core.Badge.EXPLORER),
            )
        }
        rule.waitForIdle()
    }

    /** Answers the question on screen by touching the screen, as a learner would. */
    private fun answer(right: Boolean) {
        val session = model.session!!
        when (val a = session.moment.question!!.answer) {
            is Answer.Names -> rule.onNodeWithText(a.options[if (right) a.correct else (a.correct + 1) % a.options.size].label).performScrollTo().performClick()
            is Answer.Sounds -> {
                rule.onNodeWithText("Check").assertIsNotEnabled()
                val pick = if (right) a.correct else 1 - a.correct
                rule.onNodeWithContentDescription("Sound ${'A' + pick}", substring = true).performScrollTo().performClick()
                tap("Check")
            }
            is Answer.Keys -> {
                val keys = if (right) a.melody else a.melody.map { note -> a.enabled.first { it != note } }
                for (key in keys) rule.onNodeWithContentDescription("${Concepts.noteNames[key]} key").performScrollTo().performClick()
                tap("Check")
            }
            is Answer.Taps -> rule.runOnUiThread {
                val gap = 60_000 / (a.bpm * if (right) 1.0 else 1.5)
                repeat(TapTempo.TAPS_NEEDED) { session.tapBeat((it * gap).toLong()) }
            }
        }
        rule.waitForIdle()
        assertEquals(right, session.moment.grade!!.correct)
    }

    private fun playThrough(right: (Stage) -> Boolean = { true }) {
        var guard = 0
        while (model.session != null) {
            check(guard++ < 60)
            val moment = model.session!!.moment
            when (moment.stage) {
                Stage.LEARN -> rule.runOnUiThread { model.session!!.advance() }
                Stage.READY_FOR_TEST -> tap("Start the test")
                else -> {
                    answer(right(moment.stage))
                    tap("Continue")
                }
            }
            rule.waitForIdle()
        }
    }

    @Test
    fun `from first launch to the second level`() {
        shot("01-welcome")
        tap("Let’s begin")
        shot("02-choose-track")
        rule.onNodeWithText("Chords").performScrollTo().performClick()
        tap("Next")
        shot("03-goal")
        tap("Start my first lesson")
        rule.onNodeWithText("Major").assertIsDisplayed()
        tap("Got it")
        shot("04-lesson")
        shadowOf(Looper.getMainLooper()).idleFor(1, TimeUnit.SECONDS)
        assertTrue("the lesson plays by itself", app.sounds.played.contains(Concepts.minor.play()))
        tap("Start practising")
        playThrough()
        rule.onNodeWithText("Flawless!").assertIsDisplayed()
        shot("05-passed")
        assertTrue(model.profile.value.isPassed(Curriculum.levels(Track.CHORDS)[0]))
        tap("Go on to “Major or minor, no help”")
        assertEquals("chords.2", model.session!!.plan.level!!.id)
        assertNull(model.finished)
    }

    @Test
    fun `failing a test does not open the next level`() {
        experienced()
        val level = Curriculum.levels(Track.CHORDS)[3]
        rule.runOnUiThread { model.start(SessionPlan.level(level)) }
        playThrough { it != Stage.TEST }
        rule.onNodeWithText("Not yet").assertIsDisplayed()
        shot("06-failed")
        assertFalse(model.profile.value.isPassed(level))
        tap("Retake the test")
        assertEquals(Stage.READY_FOR_TEST, model.session!!.moment.stage)
        shot("07-test-gate")
    }

    @Test
    fun `every track can be played through the screen`() {
        experienced()
        for (track in Track.entries) {
            rule.runOnUiThread { model.start(SessionPlan.level(Curriculum.levels(track)[1])) }
            rule.waitForIdle()
            playThrough()
            assertTrue(model.finished!!.result.flawlessTest)
        }
    }

    @Test
    fun `the main screens`() {
        experienced()
        shot("10-learn")
        rule.onNodeWithText("Suspended").performScrollTo().performClick()
        shot("11-level")
        tap("Start training")
        assertNotNull(model.session)
        rule.onNodeWithContentDescription("Leave session").performClick()
        tap("Leave")
        assertNull(model.session)
        tap("Practice")
        rule.onNodeWithText("Minor").performClick()
        rule.onNodeWithText("Diminished").performClick()
        shot("12-practice")
        tap("Practise 2 sounds")
        assertEquals(SessionPlan.Kind.CUSTOM, model.session!!.plan.kind)
        rule.runOnUiThread { model.abandon() }
        tap("Sounds")
        rule.onAllNodesWithContentDescription("Play Major").onFirst().performClick()
        shot("13-sounds")
        tap("You")
        shot("14-you")
        rule.onNodeWithText("Reset my progress").performScrollTo()
        shot("15-settings")
    }

    @Test
    fun `a locked level offers a jump test`() {
        experienced()
        rule.onNodeWithText("Every triad").performScrollTo().performClick()
        shot("16-locked")
        tap("Take the jump test")
        assertEquals(SessionPlan.Kind.JUMP_AHEAD, model.session!!.plan.kind)
        playThrough()
        assertTrue(model.profile.value.isOpen(Curriculum.levels(Track.CHORDS)[4]))
        assertEquals(4, model.profile.value.passedIn(Track.CHORDS))
    }

    /** Waits for a question of the wanted kind to come up in [level] and photographs it before and after answering. */
    private inline fun <reified A : Answer> photograph(track: Track, number: Int, name: String, right: Boolean) {
        rule.runOnUiThread { model.start(SessionPlan.level(Curriculum.levels(track)[number - 1]).copy(lessons = emptyList(), practiceLength = 40)) }
        rule.waitForIdle()
        repeat(40) {
            if (model.session!!.moment.question!!.answer is A) {
                shot("$name-asked")
                answer(right)
                shot("$name-answered")
                return
            }
            answer(true)
            tap("Continue")
            rule.waitForIdle()
        }
        error("No such question came up")
    }

    @Test
    fun `each kind of question`() {
        experienced()
        photograph<Answer.Names>(Track.CHORDS, 4, "20-names", right = false)
        photograph<Answer.Sounds>(Track.CHORDS, 2, "21-sounds", right = true)
        photograph<Answer.Keys>(Track.NOTES, 3, "22-key", right = false)
        photograph<Answer.Keys>(Track.NOTES, 8, "23-melody", right = false)
        photograph<Answer.Taps>(Track.TEMPO, 2, "24-taps", right = true)
        photograph<Answer.Names>(Track.WORDS, 6, "25-words", right = false)
    }

    @Test
    @Config(qualifiers = "w320dp-h568dp-night-xhdpi")
    fun `a small phone in the dark`() {
        experienced()
        shot("30-dark-learn")
        photograph<Answer.Names>(Track.INTERVALS, 7, "31-dark-names", right = false)
        photograph<Answer.Keys>(Track.NOTES, 6, "32-dark-keys", right = true)
        rule.runOnUiThread { model.abandon(); model.open(Tab.YOU) }
        shot("33-dark-you")
    }

    @Test
    fun `the keys give nothing away during a test`() {
        experienced()
        rule.runOnUiThread { model.start(SessionPlan.levelTest(Curriculum.levels(Track.NOTES)[0])) }
        tap("Start the test")
        app.sounds.tapped.clear()
        rule.onNodeWithContentDescription("D key").performScrollTo().performClick()
        rule.waitForIdle()
        assertTrue(app.sounds.tapped.isEmpty())
    }
}
