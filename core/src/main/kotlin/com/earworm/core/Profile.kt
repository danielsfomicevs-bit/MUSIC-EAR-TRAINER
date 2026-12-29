package com.earworm.core

import kotlinx.serialization.Serializable

@Serializable
data class LevelRecord(val passed: Boolean = false, val bestScore: Int = 0, val attempts: Int = 0)

@Serializable
data class ConceptStat(
    val seen: Int = 0,
    val right: Int = 0,
    /** Recent accuracy from 0 to 1. Newer answers count for more. */
    val strength: Float = 0f,
)

enum class DailyGoal(val xp: Int, val label: String, val pace: String) {
    CASUAL(50, "Casual", "About 5 minutes a day"),
    REGULAR(100, "Regular", "One full session a day"),
    SERIOUS(200, "Serious", "Two sessions a day"),
    INTENSE(350, "Intense", "Three or more sessions a day"),
}

@Serializable
data class Settings(val haptics: Boolean = true, val answerSounds: Boolean = true, val keyLabels: Boolean = true)

/** Everything remembered about a learner. Days are counted as days since 1970-01-01 in local time. */
@Serializable
data class Profile(
    val onboarded: Boolean = false,
    val track: Track = Track.PITCH,
    val goal: DailyGoal = DailyGoal.REGULAR,
    val xp: Int = 0,
    val xpByDay: Map<Long, Int> = emptyMap(),
    val streak: Int = 0,
    val bestStreak: Int = 0,
    val lastDay: Long? = null,
    val sessions: Int = 0,
    val levels: Map<String, LevelRecord> = emptyMap(),
    val stats: Map<String, ConceptStat> = emptyMap(),
    val badges: Set<Badge> = emptySet(),
    val settings: Settings = Settings(),
) {
    val passedIds: Set<String> get() = levels.filterValues { it.passed }.keys
    val levelsPassed: Int get() = passedIds.size
    val answers: Int get() = stats.values.sumOf { it.seen }
    val rightAnswers: Int get() = stats.values.sumOf { it.right }

    fun isPassed(level: Level): Boolean = levels[level.id]?.passed == true

    fun isOpen(level: Level): Boolean =
        level.number == 1 || isPassed(level) || isPassed(Curriculum.levels(level.track)[level.number - 2])

    /** The first level of the track still to be passed, or null when the track is finished. */
    fun nextLevel(track: Track): Level? = Curriculum.levels(track).firstOrNull { !isPassed(it) }

    fun passedIn(track: Track): Int = Curriculum.levels(track).count(::isPassed)

    fun strength(conceptId: String): Float = stats[conceptId]?.strength ?: 0f

    /** Concepts met before and not yet solid, shakiest first. */
    fun weakest(count: Int): List<Concept> = stats.entries
        .filter { it.value.right < it.value.seen && it.value.strength < 0.9f }
        .sortedBy { it.value.strength }
        .mapNotNull { Concepts.find(it.key) }
        .take(count)

    fun xpOn(day: Long): Int = xpByDay[day] ?: 0

    /** The streak as it stands on [today]: it survives until a whole day has been missed. */
    fun streakOn(today: Long): Int = if (lastDay != null && today - lastDay <= 1) streak else 0
}

enum class Badge(val title: String, val how: String) {
    FIRST_PASS("First steps", "Pass your first test"),
    FLAWLESS("Flawless", "Get every test question right"),
    HOT_EARS("Hot ears", "Answer 15 in a row"),
    STREAK_3("Warming up", "Train 3 days in a row"),
    STREAK_7("Weekly regular", "Train 7 days in a row"),
    STREAK_30("Monthly devotion", "Train 30 days in a row"),
    EXPLORER("Explorer", "Pass a level on every track"),
    TRACK_DONE("End of the line", "Finish a whole track"),
    HUNDRED("Hundred club", "Give 100 right answers"),
    THOUSAND("Thousand club", "Give 1,000 right answers"),
    LEAP("Big leap", "Pass a jump-ahead test"),
    LONG_WORM("Long worm", "Pass 25 levels"),
}

/** What a finished session changed, for the results screen. */
data class Reward(
    val profile: Profile,
    val xp: Int,
    val opened: Level?,
    val newBadges: List<Badge>,
    val streakGrew: Boolean,
    val goalReached: Boolean,
)

object Progress {
    private const val KEEP_DAYS = 90
    private const val LEARNING_RATE = 0.28f

    fun xpFor(result: SessionResult): Int =
        result.practiceRight * 5 + result.testRight * 8 +
            (if (result.passed) 20 else 0) + (if (result.flawlessTest) 10 else 0)

    fun apply(before: Profile, result: SessionResult, today: Long): Reward {
        val xp = xpFor(result)
        val stats = before.stats.toMutableMap()
        for ((id, right) in result.evidence) stats[id] = (stats[id] ?: ConceptStat()).updated(right)

        val levels = before.levels.toMutableMap()
        val plan = result.plan
        val level = plan.level
        var opened: Level? = null
        if (level != null && result.hasTest) when (plan.kind) {
            SessionPlan.Kind.LEVEL, SessionPlan.Kind.LEVEL_TEST -> {
                val old = levels[level.id] ?: LevelRecord()
                levels[level.id] = LevelRecord(old.passed || result.passed, maxOf(old.bestScore, result.testRight), old.attempts + 1)
                if (result.passed && !old.passed) opened = Curriculum.after(level)?.takeIf { levels[it.id]?.passed != true }
            }
            SessionPlan.Kind.JUMP_AHEAD -> if (result.passed) {
                Curriculum.levels(level.track).filter { it.number < level.number }.forEach {
                    levels[it.id] = (levels[it.id] ?: LevelRecord()).copy(passed = true)
                }
                opened = level
            }
            else -> Unit
        }

        // Only finished sessions get here, so any of them keeps the streak alive.
        val streak = when (before.lastDay) {
            today -> before.streak
            today - 1 -> before.streak + 1
            else -> 1
        }
        val xpByDay = (before.xpByDay + (today to before.xpOn(today) + xp)).filterKeys { it > today - KEEP_DAYS }
        val after = before.copy(
            xp = before.xp + xp,
            xpByDay = xpByDay,
            streak = streak,
            bestStreak = maxOf(before.bestStreak, streak),
            lastDay = today,
            sessions = before.sessions + 1,
            levels = levels,
            stats = stats,
            track = level?.track ?: before.track,
        )
        val badges = earned(after, result) - before.badges
        return Reward(
            profile = after.copy(badges = before.badges + badges),
            xp = xp,
            opened = opened,
            newBadges = badges.sorted(),
            streakGrew = streak > before.streakOn(today),
            goalReached = before.xpOn(today) < before.goal.xp && after.xpOn(today) >= before.goal.xp,
        )
    }

    private fun ConceptStat.updated(correct: Boolean) = ConceptStat(
        seen = seen + 1,
        right = right + if (correct) 1 else 0,
        strength = strength + ((if (correct) 1f else 0f) - strength) * LEARNING_RATE,
    )

    private fun earned(profile: Profile, result: SessionResult): Set<Badge> = buildSet {
        if (profile.levelsPassed >= 1) add(Badge.FIRST_PASS)
        if (result.flawlessTest) add(Badge.FLAWLESS)
        if (result.bestRun >= 15) add(Badge.HOT_EARS)
        if (profile.streak >= 3) add(Badge.STREAK_3)
        if (profile.streak >= 7) add(Badge.STREAK_7)
        if (profile.streak >= 30) add(Badge.STREAK_30)
        if (Track.entries.all { profile.passedIn(it) > 0 }) add(Badge.EXPLORER)
        if (Track.entries.any { profile.nextLevel(it) == null }) add(Badge.TRACK_DONE)
        if (profile.rightAnswers >= 100) add(Badge.HUNDRED)
        if (profile.rightAnswers >= 1000) add(Badge.THOUSAND)
        if (result.plan.kind == SessionPlan.Kind.JUMP_AHEAD && result.passed) add(Badge.LEAP)
        if (profile.levelsPassed >= 25) add(Badge.LONG_WORM)
    }
}
