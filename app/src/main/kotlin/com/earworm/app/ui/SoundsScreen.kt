package com.earworm.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.earworm.app.AppViewModel
import com.earworm.app.audio.Jukebox
import com.earworm.core.Concept
import com.earworm.core.Curriculum
import com.earworm.core.Profile
import kotlin.math.roundToInt

/** A dictionary you can listen to. */
@Composable
fun SoundsScreen(model: AppViewModel, profile: Profile) {
    val track = model.libraryTrack
    Column(Modifier.fillMaxSize()) {
        Heading("Sounds", Modifier.padding(start = 20.dp, top = 16.dp))
        Soft("Everything you can learn here, ready to listen to.", Modifier.padding(horizontal = 20.dp))
        TrackPicker(track, { model.jukebox.stop(); model.libraryTrack = it }, Modifier.padding(top = 16.dp, bottom = 10.dp))
        if (model.jukebox.muted) MutedNotice(Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
        LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp)) {
            items(Curriculum.concepts(track).values.flatten(), key = { it.id }) { concept ->
                SoundRow(concept, model.jukebox, profile.stats[concept.id]?.strength)
            }
        }
    }
}

/** One concept with its sound. [strength] shows how well it is known; null hides that. */
@Composable
fun SoundRow(concept: Concept, jukebox: Jukebox, strength: Float?) {
    val playing = jukebox.playing == concept.id
    fun toggle() = if (playing) jukebox.stop() else jukebox.play(concept.id, concept.play())
    Row(
        Modifier.fillMaxWidth().clickable(onClickLabel = "Listen") { toggle() }.padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlayKey(playing, { toggle() }, concept.track.color, "Play ${concept.name}", size = 48.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(concept.name, Modifier.weight(1f), color = palette.text, style = MaterialTheme.typography.titleMedium)
                if (strength != null) {
                    Box(Modifier.semantics { contentDescription = "Known ${(strength * 100).roundToInt()} percent" }) {
                        Meter(strength, concept.track.color, Modifier.size(56.dp, 8.dp), height = 8.dp)
                    }
                }
            }
            Text(concept.meaning, color = palette.text, style = MaterialTheme.typography.bodySmall)
            Soft(concept.tip, style = MaterialTheme.typography.bodySmall)
        }
    }
}
