package com.earworm.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.earworm.app.audio.Jukebox
import com.earworm.app.audio.Sounds
import com.earworm.core.Concept
import com.earworm.core.DailyGoal
import com.earworm.core.Difficulty
import com.earworm.core.Level
import com.earworm.core.Profile
import com.earworm.core.Progress
import com.earworm.core.Reward
import com.earworm.core.SessionPlan
import com.earworm.core.SessionResult
import com.earworm.core.Settings
import com.earworm.core.Track
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate

enum class Tab(val label: String) { LEARN("Learn"), PRACTICE("Practice"), SOUNDS("Sounds"), YOU("You") }

/** What a self-made practice session is made of. */
data class Mix(
    val track: Track = Track.PITCH,
    val concepts: Set<Concept> = emptySet(),
    val difficulty: Difficulty = Difficulty.NORMAL,
    val length: Int = 10,
    val withTest: Boolean = true,
)

data class Finished(val result: SessionResult, val reward: Reward)

class AppViewModel(
    private val store: ProfileStore,
    sounds: Sounds,
    private val today: () -> Long = { LocalDate.now().toEpochDay() },
) : ViewModel() {
    val jukebox = Jukebox(sounds, viewModelScope)
    val profile: StateFlow<Profile> = store.profile

    var tab: Tab by mutableStateOf(Tab.LEARN)
        private set
    var session: SessionHolder? by mutableStateOf(null)
        private set
    var finished: Finished? by mutableStateOf(null)
        private set
    var mix: Mix by mutableStateOf(Mix(track = store.profile.value.track))
    var libraryTrack: Track by mutableStateOf(store.profile.value.track)

    /** How far the worm reached the last time each path was drawn, so new growth can be animated. */
    val wormSeen = mutableMapOf<Track, Int>()

    fun day(): Long = today()

    fun open(tab: Tab) {
        jukebox.stop()
        this.tab = tab
    }

    /** Switches track everywhere, so the practice and sounds tabs open on what is being learned. */
    fun choose(track: Track) {
        store.update { it.copy(track = track) }
        mix = mix.copy(track = track)
        libraryTrack = track
    }

    fun choose(goal: DailyGoal) = store.update { it.copy(goal = goal) }
    fun change(settings: Settings) = store.update { it.copy(settings = settings) }

    fun finishOnboarding(track: Track, goal: DailyGoal, firstLevel: Level) {
        choose(track)
        store.update { it.copy(onboarded = true, goal = goal) }
        start(SessionPlan.level(firstLevel))
    }

    fun start(plan: SessionPlan) {
        jukebox.stop()
        finished = null
        val known = profile.value
        session = SessionHolder(plan, known::strength, jukebox, known.settings, ::finish)
    }

    fun startMix() {
        val mix = mix
        if (mix.concepts.isNotEmpty()) {
            start(SessionPlan.custom(mix.concepts.toList(), mix.difficulty, mix.length, mix.withTest))
        }
    }

    /** Leaves a session half way. Unfinished sessions do not count. */
    fun abandon() {
        jukebox.stop()
        session = null
    }

    fun closeResults() {
        jukebox.stop()
        finished = null
        tab = if (tab == Tab.PRACTICE) Tab.PRACTICE else Tab.LEARN
    }

    fun forgetEverything() {
        wormSeen.clear()
        store.update { Profile(settings = it.settings) }
        tab = Tab.LEARN
    }

    private fun finish(result: SessionResult) {
        val reward = Progress.apply(profile.value, result, today())
        store.update { reward.profile }
        session = null
        finished = Finished(result, reward)
    }

    override fun onCleared() = jukebox.release()
}
