package com.earworm.app

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.earworm.app.audio.DeviceSounds
import com.earworm.core.Drum
import com.earworm.core.Hit
import com.earworm.core.Score
import com.earworm.core.Synth
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowAudioTrack
import java.nio.ByteBuffer
import java.nio.ByteOrder

@RunWith(AndroidJUnit4::class)
class DeviceSoundsTest {
    @Test
    fun `the whole clip reaches the speaker and is waited for`() {
        val heard = mutableListOf<Byte>()
        ShadowAudioTrack.addAudioDataListener { _, data, _ -> heard += data.toList() }
        val clip = Score(listOf(Hit(0.0, Drum.CLICK)))
        val expected = Synth.render(clip)
        val before = System.nanoTime()
        runBlocking { DeviceSounds(ApplicationProvider.getApplicationContext()).play(clip) }
        val samples = ShortArray(heard.size / 2).also {
            ByteBuffer.wrap(heard.toByteArray()).order(ByteOrder.nativeOrder()).asShortBuffer().get(it)
        }
        assertArrayEquals(expected, samples)
        assertTrue((System.nanoTime() - before) / 1e9 >= expected.size / Synth.SAMPLE_RATE.toDouble())
    }
}
