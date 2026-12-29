package com.earworm.core

import kotlin.random.Random

/** Something to be asked about, together with the pool of alternatives and difficulty it is asked with. */
data class Exercise(val concept: Concept, val pool: List<Concept>, val drill: Drill)

/** Everything needed to run a session, decided up front. */
data class SessionPlan(
    val kind: Kind,
    val title: String,
    val level: Level?,
    val lessons: List<Concept>,
    val exercises: List<Exercise>,
    val practiceLength: Int,
    val testLength: Int,
    val passMark: Int,
    val maxOptions: Int = 4,
) {
    enum class Kind {
        /** Learn, practise, then the test that opens the next level. */
        LEVEL,

        /** Only the test of a level, for learners who already know it. */
        LEVEL_TEST,

        /** One test over everything before a locked level. */
        JUMP_AHEAD,

        /** Concepts the learner picked. */
        CUSTOM,

        /** Concepts the learner gets wrong most. */
        WEAK_SPOTS,
    }

    companion object {
        fun level(level: Level) = SessionPlan(
            kind = Kind.LEVEL,
            title = level.title,
            level = level,
            lessons = level.introduces,
            exercises = level.exercises(),
            practiceLength = 8,
            testLength = Curriculum.TEST_LENGTH,
            passMark = Curriculum.passMark(level),
        )

        fun levelTest(level: Level) = level(level).copy(kind = Kind.LEVEL_TEST, lessons = emptyList(), practiceLength = 0)

        /** A test that covers every level before [target] that has not been [passed]. */
        fun jumpTo(target: Level, passed: Set<String>): SessionPlan {
            val skipped = Curriculum.levels(target.track).filter { it.number < target.number && it.id !in passed }
            require(skipped.isNotEmpty()) { "${target.id} is already open" }
            return SessionPlan(
                kind = Kind.JUMP_AHEAD,
                title = "Jump to ${target.title}",
                level = target,
                lessons = emptyList(),
                exercises = skipped.flatMap { it.exercises() },
                practiceLength = 0,
                testLength = 12,
                passMark = 10,
            )
        }

        fun custom(concepts: List<Concept>, difficulty: Difficulty, length: Int, withTest: Boolean): SessionPlan {
            val drill = Curriculum.drill(difficulty)
            return SessionPlan(
                kind = Kind.CUSTOM,
                title = "Your mix",
                level = null,
                lessons = emptyList(),
                exercises = concepts.map { Exercise(it, rivals(it, concepts), drill) },
                practiceLength = length,
                testLength = if (withTest) Curriculum.TEST_LENGTH else 0,
                passMark = Curriculum.passMark(Curriculum.TEST_LENGTH),
            )
        }

        /** Drills the [count] shakiest concepts at the difficulty they were last met. Null until something has been missed. */
        fun weakSpots(profile: Profile, count: Int = 6): SessionPlan? {
            val exercises = profile.weakest(count).map { concept ->
                val level = Curriculum.levels(concept.track).filter { concept in it.pool }
                    .let { homes -> homes.lastOrNull { profile.isPassed(it) } ?: homes.first() }
                Exercise(concept, level.pool, level.drill)
            }
            if (exercises.isEmpty()) return null
            return SessionPlan(
                kind = Kind.WEAK_SPOTS,
                title = "Weak spots",
                level = null,
                lessons = emptyList(),
                exercises = exercises,
                practiceLength = 8,
                testLength = Curriculum.TEST_LENGTH,
                passMark = Curriculum.passMark(Curriculum.TEST_LENGTH),
            )
        }

        private fun Level.exercises() = pool.map { Exercise(it, pool, drill) }

        /** A concept picked on its own still needs something to be compared with. */
        private fun rivals(concept: Concept, picked: List<Concept>): List<Concept> {
            val sameGroup = picked.filter { it.group == concept.group }
            if (sameGroup.size > 1) return sameGroup
            return Curriculum.concepts(concept.track).getValue(concept.group)
        }
    }
}

enum class Stage { LEARN, PRACTICE, READY_FOR_TEST, TEST, DONE }

data class SessionResult(
    val plan: SessionPlan,
    val practiceRight: Int,
    val practiceAsked: Int,
    val testRight: Int,
    val testAsked: Int,
    val bestRun: Int,
    val seconds: Int,
    /** Every answer in the order it was given, as concept id and whether it was right. */
    val evidence: List<Pair<String, Boolean>>,
) {
    val hasTest: Boolean get() = testAsked > 0
    val passed: Boolean get() = hasTest && testRight >= plan.passMark
    val flawlessTest: Boolean get() = hasTest && testRight == testAsked
    /** Concepts missed at least once, most missed first. */
    val missed: List<Concept> get() = evidence.filter { !it.second }.groupingBy { it.first }.eachCount()
        .entries.sortedByDescending { it.value }.mapNotNull { Concepts.find(it.key) }
}

/**
 * Runs one session: learn the new sounds, practise them, then sit a test.
 *
 * Practice comes back to whatever was missed. The test gives every question exactly one chance.
 */
class TrainingSession(
    val plan: SessionPlan,
    /** How well each concept is known, from 0 to 1, by concept id. */
    private val strength: (String) -> Float = { 0f },
    private val random: Random = Random.Default,
) {
    private val writer = QuestionWriter(random)
    private val retry = ArrayDeque<Exercise>()
    private var recent = listOf<Concept>()
    private var testDeck = ArrayDeque<Exercise>()
    private val evidence = mutableListOf<Pair<String, Boolean>>()
    private var exercise: Exercise? = null

    var stage: Stage = Stage.DONE
        private set
    var lessonIndex = 0
        private set
    var question: Question? = null
        private set
    var grade: Grade? = null
        private set
    var run = 0
        private set
    var bestRun = 0
        private set
    var practiceRight = 0
        private set
    var practiceAsked = 0
        private set
    var practiceTotal = plan.practiceLength
        private set
    val testResults = mutableListOf<Boolean>()

    val lesson: Concept? get() = plan.lessons.getOrNull(lessonIndex).takeIf { stage == Stage.LEARN }

    init {
        enter(
            when {
                plan.lessons.isNotEmpty() -> Stage.LEARN
                plan.practiceLength > 0 -> Stage.PRACTICE
                else -> Stage.READY_FOR_TEST
            },
        )
    }

    /** Answers the current question. */
    fun submit(response: Response): Grade {
        val asked = checkNotNull(question) { "There is no question to answer" }
        check(grade == null) { "This question has been answered" }
        val result = asked.grade(response)
        grade = result
        evidence += result.evidence
        run = if (result.correct) run + 1 else 0
        bestRun = maxOf(bestRun, run)
        if (stage == Stage.TEST) {
            testResults += result.correct
        } else {
            practiceAsked++
            if (result.correct) practiceRight++ else exercise?.let(::repeatLater)
        }
        return result
    }

    /** Moves on: to the next lesson card, the next question, or the next stage. */
    fun advance() {
        when (stage) {
            Stage.LEARN -> if (lessonIndex < plan.lessons.lastIndex) lessonIndex++ else enter(Stage.PRACTICE)
            Stage.PRACTICE -> {
                checkNotNull(grade) { "Answer the question first" }
                if (practiceAsked < practiceTotal) ask(nextPractice())
                else enter(if (plan.testLength > 0) Stage.READY_FOR_TEST else Stage.DONE)
            }
            Stage.READY_FOR_TEST -> enter(Stage.TEST)
            Stage.TEST -> {
                checkNotNull(grade) { "Answer the question first" }
                if (testDeck.isNotEmpty()) ask(testDeck.removeFirst()) else enter(Stage.DONE)
            }
            Stage.DONE -> Unit
        }
    }

    fun result(seconds: Int) = SessionResult(
        plan, practiceRight, practiceAsked, testResults.count { it }, testResults.size, bestRun, seconds, evidence.toList(),
    )

    private fun enter(next: Stage) {
        stage = next
        question = null
        grade = null
        when (next) {
            Stage.PRACTICE -> ask(nextPractice())
            Stage.TEST -> {
                run = 0
                testDeck = ArrayDeque(dealTest())
                ask(testDeck.removeFirst())
            }
            else -> Unit
        }
    }

    private fun ask(next: Exercise) {
        exercise = next
        recent = (recent + next.concept).takeLast(SAME_IN_A_ROW)
        grade = null
        question = writer.write(next.concept, next.pool, next.drill, plan.maxOptions)
    }

    private fun repeatLater(missed: Exercise) {
        // Extra turns are capped, so a hard level cannot trap anyone in practice.
        if (practiceTotal < plan.practiceLength + MAX_EXTRA) practiceTotal++
        retry += missed
    }

    private fun nextPractice(): Exercise {
        if (retry.isNotEmpty() && (retry.first().concept != recent.lastOrNull() || practiceTotal - practiceAsked <= retry.size)) {
            return retry.removeFirst()
        }
        // Meet each new sound once before anything else, then lean towards the shakiest.
        val asked = evidence.map { it.first }.toSet()
        plan.exercises.firstOrNull { it.concept in plan.lessons && it.concept.id !in asked }?.let { return it }
        // A long run of the same answer feels broken even when it is fair.
        val stuck = recent.size == SAME_IN_A_ROW && recent.toSet().size == 1 && plan.exercises.size > 1
        val candidates = if (stuck) plan.exercises.filter { it.concept != recent.last() }.ifEmpty { plan.exercises } else plan.exercises
        val weights = candidates.map { 0.35 + (1 - strength(it.concept.id)) + if (it.concept in plan.lessons) 0.4 else 0.0 }
        var spot = random.nextDouble() * weights.sum()
        candidates.forEachIndexed { i, candidate ->
            spot -= weights[i]
            if (spot <= 0) return candidate
        }
        return candidates.last()
    }

    /** Covers the pool as evenly as the test length allows, new sounds first, in shuffled order. */
    private fun dealTest(): List<Exercise> {
        val deck = mutableListOf<Exercise>()
        while (deck.size < plan.testLength) {
            val (fresh, known) = plan.exercises.shuffled(random).partition { it.concept in plan.lessons }
            deck += (fresh + known).take(plan.testLength - deck.size)
        }
        return deck.shuffled(random)
    }

    private companion object {
        const val MAX_EXTRA = 4
        const val SAME_IN_A_ROW = 3
    }
}
