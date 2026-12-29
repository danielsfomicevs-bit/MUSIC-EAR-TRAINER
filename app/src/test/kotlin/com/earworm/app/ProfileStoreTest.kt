package com.earworm.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.earworm.core.Profile
import com.earworm.core.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class ProfileStoreTest {
    @get:Rule
    val folder = TemporaryFolder()
    private val file by lazy { File(folder.root, "progress.json") }
    private fun open() = ProfileStore(file, CoroutineScope(Dispatchers.IO + Job()))

    @Test
    fun `progress is still there after a restart`() {
        val store = open()
        repeat(50) { i -> store.update { it.copy(xp = i, track = Track.METER) } }
        val deadline = System.currentTimeMillis() + 5_000
        // Watch the file itself: a second store would disturb a write that is still going on.
        while (!(file.exists() && "\"xp\":49" in file.readText()) && System.currentTimeMillis() < deadline) Thread.sleep(20)
        assertEquals(Profile(xp = 49, track = Track.METER), open().profile.value)
    }

    @Test
    fun `a damaged file is set aside, not lost`() {
        file.writeText("{ not json")
        assertEquals(Profile(), open().profile.value)
        assertTrue(File(folder.root, "progress.json.damaged").readText() == "{ not json")
    }

    @Test
    fun `progress from a newer version still loads`() {
        file.writeText("""{"xp": 12, "somethingNew": true, "track": "THEREMIN"}""")
        assertEquals(Profile(xp = 12), open().profile.value)
    }
}
