package com.earworm.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.util.Log
import android.util.LruCache
import com.earworm.core.Score
import com.earworm.core.Synth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Where sound comes out. Tests replace this with something silent. */
interface Sounds {
    /** Plays [score] and returns once it has rung out. Cancelling stops it. */
    suspend fun play(score: Score)

    /** Plays a short sound on top of whatever is already sounding. */
    fun tap(score: Score)

    /** Renders [score] ahead of time so that playing it later is instant. */
    fun prepare(score: Score)

    /** True when the phone's media volume is all the way down. */
    fun isMuted(): Boolean

    /** Gives the speaker back to other apps. */
    fun release()
}

class DeviceSounds(context: Context) : Sounds {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val manager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()
    // Other audio would make the exercises impossible, so ask for silence instead of ducking.
    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        .setAudioAttributes(attributes)
        .setOnAudioFocusChangeListener { }
        .build()
    private var hasFocus = false

    private val cache = object : LruCache<Score, ShortArray>(CACHE_SAMPLES) {
        override fun sizeOf(key: Score, value: ShortArray) = value.size
    }

    override suspend fun play(score: Score) {
        val pcm = withContext(Dispatchers.Default) { pcm(score) }
        sound(pcm)
    }

    override fun tap(score: Score) {
        scope.launch { sound(pcm(score)) }
    }

    override fun prepare(score: Score) {
        scope.launch { pcm(score) }
    }

    override fun isMuted(): Boolean = manager.getStreamVolume(AudioManager.STREAM_MUSIC) == 0

    @Synchronized
    override fun release() {
        if (hasFocus) manager.abandonAudioFocusRequest(focus)
        hasFocus = false
    }

    @Synchronized
    private fun takeFocus() {
        if (!hasFocus) hasFocus = manager.requestAudioFocus(focus) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    private fun pcm(score: Score): ShortArray =
        cache.get(score) ?: Synth.render(score).also { cache.put(score, it) }

    private suspend fun sound(pcm: ShortArray) {
        takeFocus()
        val track = try {
            newTrack(pcm)
        } catch (e: UnsupportedOperationException) {
            // The system can run out of tracks. A missing sound is better than a crash; it can be replayed.
            Log.w("Sounds", "No audio track available", e)
            return
        }
        try {
            track.write(pcm.toBytes(), 0, pcm.size * Short.SIZE_BYTES)
            track.play()
            delay(pcm.size * 1000L / Synth.SAMPLE_RATE)
        } finally {
            track.setVolume(0f)
            track.release()
        }
    }

    private fun ShortArray.toBytes(): ByteArray =
        ByteArray(size * Short.SIZE_BYTES).also { ByteBuffer.wrap(it).order(ByteOrder.nativeOrder()).asShortBuffer().put(this) }

    private fun newTrack(pcm: ShortArray): AudioTrack =
        AudioTrack.Builder()
            .setAudioAttributes(attributes)
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(Synth.SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(pcm.size * Short.SIZE_BYTES)
            .build()

    private companion object {
        /** About a minute and a half of audio, or 8 MB. */
        const val CACHE_SAMPLES = 4_000_000
    }
}
