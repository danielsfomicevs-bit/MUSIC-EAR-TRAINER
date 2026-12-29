package com.earworm.app

import android.app.Application
import com.earworm.app.audio.DeviceSounds
import com.earworm.app.audio.Sounds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File

open class EarwormApp : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val store: ProfileStore by lazy { ProfileStore(File(filesDir, "progress.json"), scope) }
    open val sounds: Sounds by lazy { DeviceSounds(this) }
}
