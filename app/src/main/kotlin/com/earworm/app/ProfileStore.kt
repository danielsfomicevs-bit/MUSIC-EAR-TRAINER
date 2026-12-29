package com.earworm.app

import android.util.AtomicFile
import android.util.Log
import com.earworm.core.Profile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException

/** Keeps the learner's progress in one small JSON file. Nothing leaves the phone. */
class ProfileStore(private val path: File, scope: CoroutineScope) {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }
    private val file = AtomicFile(path)
    private val state = MutableStateFlow(load())
    private val pending = Channel<Profile>(Channel.CONFLATED)

    val profile: StateFlow<Profile> = state.asStateFlow()

    init {
        // One writer, so saves can never overtake each other.
        scope.launch(Dispatchers.IO) { for (profile in pending) save(profile) }
    }

    fun update(change: (Profile) -> Profile) {
        state.update(change)
        pending.trySend(state.value)
    }

    private fun load(): Profile = try {
        json.decodeFromString<Profile>(file.readFully().decodeToString())
    } catch (_: FileNotFoundException) {
        Profile()
    } catch (e: SerializationException) {
        // Keep the unreadable file for rescue instead of silently overwriting it.
        Log.e(TAG, "Progress could not be read, starting afresh", e)
        path.copyTo(File(path.path + ".damaged"), overwrite = true)
        Profile()
    }

    private fun save(profile: Profile) {
        val stream = try {
            file.startWrite()
        } catch (e: IOException) {
            Log.e(TAG, "Progress could not be saved", e)
            return
        }
        try {
            stream.write(json.encodeToString(Profile.serializer(), profile).encodeToByteArray())
            file.finishWrite(stream)
        } catch (e: IOException) {
            Log.e(TAG, "Progress could not be saved", e)
            file.failWrite(stream)
        }
    }

    private companion object {
        const val TAG = "ProfileStore"
    }
}
