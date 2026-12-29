package com.earworm.core

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CurriculumTest {
    private val writer = QuestionWriter(Random(1))

    @Test
    fun `everything that is taught is introduced exactly once, before it is reviewed`() {
        for (track in Track.entries) {
            val met = mutableSetOf<Concept>()
            for (level in Curriculum.levels(track)) {
                for (concept in level.introduces) assertTrue(met.add(concept), "$concept is introduced twice")
                assertTrue(met.containsAll(level.pool), "${level.id} tests ${level.pool - met} before teaching it")
                assertTrue(level.pool.all { it.track == track }, "${level.id} mixes tracks")
            }
            assertEquals(Concepts.all.filter { it.track == track }.toSet(), met, "$track leaves something untaught")
        }
    }

    @Test
    fun `every level can write fair questions`() {
        for (level in Curriculum.all) for (concept in level.pool) repeat(12) {
            val question = writer.write(concept, level.pool, level.drill)
            when (val answer = question.answer) {
                is Answer.Names -> checkOptions(level, answer.options, answer.correct, question, 2..4)
                is Answer.Sounds -> checkOptions(level, answer.options, answer.correct, question, 2..2)
                is Answer.Keys -> {
                    assertEquals(level.drill.melody, answer.melody.size)
                    assertTrue(answer.enabled.containsAll(answer.melody))
                }
                is Answer.Taps -> assertTrue(answer.bpm in 60.0..160.0)
            }
        }
    }

    private fun checkOptions(level: Level, options: List<Choice>, correct: Int, question: Question, size: IntRange) {
        assertTrue(options.size in size, "${level.id} offers ${options.size} options")
        assertEquals(options.size, options.map { it.label }.toSet().size, "${level.id} repeats a label")
        assertEquals(options.size, options.map { it.score }.toSet().size, "${level.id}: two options of ${question.concept} sound identical")
        assertTrue(question.grade(Response.Picked(correct)).correct)
        assertTrue(!question.grade(Response.Picked((correct + 1) % options.size)).correct)
        question.score?.let { assertEquals(it, options[correct].score) }
    }

    @Test
    fun `chords and scales with different names never share the same notes`() {
        for (group in listOf(Group.CHORD, Group.SCALE, Group.INVERSION, Group.METER, Group.CADENCE, Group.PROGRESSION)) {
            val scores = Concepts.all.filter { it.group == group }.associateBy { it.play(Playing(root = 60)) }
            assertEquals(Concepts.all.count { it.group == group }, scores.size, "$group has twins")
        }
    }

    @Test
    fun `a time signature sounds as long as it says`() {
        fun barLength(concept: Concept) = concept.play(Playing(bpm = 120.0)).hits
            .filter { it.drum == Drum.KICK && it.velocity == 1.0 }.map { it.at }.zipWithNext { a, b -> b - a }.toSet().single()
        assertEquals(1.5, barLength(Concepts.threeFour), 1e-9)
        assertEquals(1.5, barLength(Concepts.sixEight), 1e-9)
        assertEquals(1.75, barLength(Concepts.sevenEight), 1e-9)
        assertEquals(2.5, barLength(Concepts.fiveFour), 1e-9)
    }

    @Test
    fun `accelerando speeds up and ritardando slows down`() {
        fun gaps(concept: Concept) = concept.play().hits.filter { it.drum == Drum.HAT }.map { it.at }.zipWithNext { a, b -> b - a }
        assertTrue(gaps(Concepts.accelerando).zipWithNext().all { (a, b) -> b < a })
        assertTrue(gaps(Concepts.ritardando).zipWithNext().all { (a, b) -> b > a })
    }

    @Test
    fun `keyboard answers are marked note by note`() {
        val question = Question(Concepts.notes[0], "", score = null, answer = Answer.Keys(listOf(0, 4, 7), setOf(0, 4, 7)))
        assertTrue(question.grade(Response.Played(listOf(0, 4, 7))).correct)
        val grade = question.grade(Response.Played(listOf(0, 7, 7)))
        assertTrue(!grade.correct)
        assertEquals(listOf(true, false, true), grade.evidence.map { it.second })
    }

    @Test
    fun `tapping forgives one missed beat but not the wrong speed`() {
        val steady = List(8) { it * 500L }
        assertEquals(120.0, TapTempo.bpm(steady)!!, 0.01)
        assertEquals(120.0, TapTempo.bpm(steady - 1500L)!!, 0.01)
        assertNull(TapTempo.bpm(listOf(0)))
        val question = Question(Concepts.pulse, "", score = null, answer = Answer.Taps(120.0, 0.05))
        assertTrue(question.grade(Response.Tapped(125.0)).correct)
        assertTrue(!question.grade(Response.Tapped(130.0)).correct)
        assertTrue(!question.grade(Response.Tapped(60.0)).correct)
    }
}

class SessionTest {
    private val firstChords = Curriculum.levels(Track.CHORDS).first()

    private fun TrainingSession.right(): Response = when (val a = question!!.answer) {
        is Answer.Names -> Response.Picked(a.correct)
        is Answer.Sounds -> Response.Picked(a.correct)
        is Answer.Keys -> Response.Played(a.melody)
        is Answer.Taps -> Response.Tapped(a.bpm)
    }

    private fun TrainingSession.wrong(): Response = when (val a = question!!.answer) {
        is Answer.Names -> Response.Picked((a.correct + 1) % a.options.size)
        is Answer.Sounds -> Response.Picked((a.correct + 1) % a.options.size)
        is Answer.Keys -> Response.Played(a.melody.map { it + 1 })
        is Answer.Taps -> Response.Tapped(a.bpm * 1.5)
    }

    /** Plays a session through; [answer] says whether to be right, given the stage and question number. */
    private fun play(session: TrainingSession, answer: (Stage, Int) -> Boolean = { _, _ -> true }): SessionResult {
        val asked = mutableMapOf<Stage, Int>()
        var steps = 0
        while (session.stage != Stage.DONE) {
            check(steps++ < 200) { "The session never ends" }
            if (session.question != null) {
                val n = asked.merge(session.stage, 1, Int::plus)!! - 1
                session.submit(if (answer(session.stage, n)) session.right() else session.wrong())
            }
            session.advance()
        }
        return session.result(60)
    }

    @Test
    fun `every level can be played from start to finish`() {
        for (level in Curriculum.all) repeat(3) { seed ->
            val result = play(TrainingSession(SessionPlan.level(level), random = Random(seed)))
            assertEquals(8, result.practiceAsked, level.id)
            assertEquals(8, result.testAsked, level.id)
            assertTrue(result.passed && result.flawlessTest, level.id)
        }
    }

    @Test
    fun `a session teaches, practises and then tests`() {
        val session = TrainingSession(SessionPlan.level(firstChords), random = Random(3))
        assertEquals(Stage.LEARN, session.stage)
        assertEquals(Concepts.major, session.lesson)
        session.advance(); session.advance()
        assertEquals(Stage.PRACTICE, session.stage)
        assertNotNull(session.question)
    }

    @Test
    fun `mistakes come back in practice, but not for ever`() {
        val result = play(TrainingSession(SessionPlan.level(firstChords), random = Random(3))) { stage, _ -> stage == Stage.TEST }
        assertEquals(12, result.practiceAsked)
        assertEquals(0, result.practiceRight)
        assertTrue(result.passed, "only the test decides")
    }

    @Test
    fun `failing the test keeps the next level shut, passing opens it`() {
        val second = Curriculum.levels(Track.CHORDS)[1]
        val fail = play(TrainingSession(SessionPlan.level(firstChords), random = Random(3))) { stage, n -> stage != Stage.TEST || n > 1 }
        assertEquals(6, fail.testRight)
        val afterFail = Progress.apply(Profile(), fail, today = 100)
        assertNull(afterFail.opened)
        assertTrue(!afterFail.profile.isOpen(second))

        val pass = play(TrainingSession(SessionPlan.level(firstChords), random = Random(3))) { stage, n -> stage != Stage.TEST || n > 0 }
        val afterPass = Progress.apply(afterFail.profile, pass, today = 100)
        assertEquals(second, afterPass.opened)
        assertTrue(afterPass.profile.isOpen(second))
        assertEquals(LevelRecord(passed = true, bestScore = 7, attempts = 2), afterPass.profile.levels[firstChords.id])

        val laterFail = Progress.apply(afterPass.profile, fail, today = 100)
        assertTrue(laterFail.profile.isPassed(firstChords), "a level stays passed")
    }

    @Test
    fun `jumping ahead passes everything skipped`() {
        val target = Curriculum.levels(Track.INTERVALS)[4]
        val plan = SessionPlan.jumpTo(target, emptySet())
        val reward = Progress.apply(Profile(), play(TrainingSession(plan, random = Random(5))), today = 1)
        assertEquals(4, reward.profile.passedIn(Track.INTERVALS))
        assertTrue(reward.profile.isOpen(target))
        assertEquals(target, reward.opened)
        assertTrue(Badge.LEAP in reward.newBadges)
    }

    @Test
    fun `custom practice works for any single concept and for all of them`() {
        for (concept in Concepts.all) for (difficulty in Difficulty.entries) {
            val result = play(TrainingSession(SessionPlan.custom(listOf(concept), difficulty, 5, withTest = false), random = Random(2)))
            assertEquals(5, result.practiceAsked)
            assertTrue(!result.hasTest && !result.passed)
        }
        assertTrue(play(TrainingSession(SessionPlan.custom(Concepts.all, Difficulty.TOUGH, 20, true), random = Random(2))).passed)
    }

    @Test
    fun `weak spots pick what was missed`() {
        assertNull(SessionPlan.weakSpots(Profile()))
        val profile = Profile(stats = mapOf("chord.dim" to ConceptStat(6, 1, 0.1f), "chord.major" to ConceptStat(6, 6, 0.9f), "note.4" to ConceptStat(4, 3, 0.5f)))
        val plan = SessionPlan.weakSpots(profile)!!
        assertEquals(listOf("chord.dim", "note.4"), plan.exercises.map { it.concept.id })
        play(TrainingSession(plan, random = Random(4)))
    }

    @Test
    fun `streaks count days, not sessions`() {
        val result = play(TrainingSession(SessionPlan.level(firstChords), random = Random(3)))
        var profile = Profile()
        val streaks = listOf(10L, 10L, 11L, 12L, 14L).map { day ->
            Progress.apply(profile, result, day).also { profile = it.profile }.profile.streak
        }
        assertEquals(listOf(1, 1, 2, 3, 1), streaks)
        assertEquals(3, profile.bestStreak)
        assertEquals(1, profile.streakOn(15))
        assertEquals(0, profile.streakOn(16))
        assertTrue(Badge.STREAK_3 in profile.badges)
    }

    @Test
    fun `a profile survives saving and loading`() {
        val result = play(TrainingSession(SessionPlan.level(firstChords), random = Random(3)))
        val profile = Progress.apply(Profile(onboarded = true, track = Track.WORDS), result, 20_000).profile
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        assertEquals(profile, json.decodeFromString<Profile>(json.encodeToString(Profile.serializer(), profile)))
        assertNotEquals(0, profile.xp)
    }

    @Test
    fun `practice keeps mixing the answers`() {
        val session = TrainingSession(SessionPlan.custom(listOf(Concepts.major, Concepts.minor), Difficulty.NORMAL, 60, false), random = Random(9))
        val seen = mutableListOf<Concept>()
        while (session.stage != Stage.DONE) {
            seen += session.question!!.concept
            session.submit(session.right())
            session.advance()
        }
        assertTrue(seen.windowed(4).none { it.toSet().size == 1 })
        assertIs<Concept>(seen.first())
        assertTrue(seen.count { it == Concepts.major } in 20..40)
    }
}
