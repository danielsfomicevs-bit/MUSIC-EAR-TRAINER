package com.earworm.app.audio

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.earworm.core.Score
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Plays one thing at a time and remembers what it is, so the screen can show it. */
class Jukebox(private val sounds: Sounds, private val scope: CoroutineScope) {
    private var job: Job? = null

    /** The key of the clip that is sounding, if any. */
    var playing: String? by mutableStateOf(null)
        private set

    /** Becomes true when something was played with the media volume at zero. */
    var muted: Boolean by mutableStateOf(false)
        private set

    fun play(key: String, score: Score, after: Long = 0) = playAll(listOf(key to score), after)

    /** Plays several clips in turn. Anything already playing stops first. */
    fun playAll(clips: List<Pair<String, Score>>, after: Long = 0) {
        job?.cancel()
        muted = sounds.isMuted()
        clips.forEach { sounds.prepare(it.second) }
        // Started lazily so that `job` is set before the block can compare itself with it.
        job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                delay(after)
                for ((key, score) in clips) {
                    playing = key
                    sounds.play(score)
                }
            } finally {
                // A newer job may already have taken over.
                if (job === coroutineContext[Job]) playing = null
            }
        }.also { it.start() }
    }

    fun tap(score: Score) = sounds.tap(score)

    fun stop() {
        job?.cancel()
        job = null
        playing = null
    }

    fun release() {
        stop()
        sounds.release()
    }
}
