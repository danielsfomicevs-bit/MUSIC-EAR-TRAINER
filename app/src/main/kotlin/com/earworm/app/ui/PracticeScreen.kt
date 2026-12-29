package com.earworm.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.earworm.app.AppViewModel
import com.earworm.core.Concept
import com.earworm.core.Curriculum
import com.earworm.core.Difficulty
import com.earworm.core.Group
import com.earworm.core.Profile
import com.earworm.core.SessionPlan
import com.earworm.core.Track

/** Lets the learner decide exactly what to train. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PracticeScreen(model: AppViewModel, profile: Profile) {
    val mix = model.mix
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 20.dp)) {
            Heading("Practice", Modifier.padding(start = 20.dp, top = 16.dp))
            Soft("Pick any sounds from any track and mix them.", Modifier.padding(horizontal = 20.dp))
            WeakSpots(model, profile)
            TrackPicker(mix.track, { model.mix = mix.copy(track = it) }, Modifier.padding(top = 20.dp))
            for ((group, concepts) in Curriculum.concepts(mix.track)) ConceptGroup(group, concepts, mix.concepts) { model.mix = mix.copy(concepts = it) }

            Column(Modifier.padding(horizontal = 20.dp)) {
                Label("How hard?")
                Segments(Difficulty.entries, mix.difficulty, { it.label }) { model.mix = mix.copy(difficulty = it) }
                Label("How many questions?")
                Segments(listOf(5, 10, 20), mix.length, { "$it" }) { model.mix = mix.copy(length = it) }
                ToggleRow("End with a test", "Eight questions, one try each", mix.withTest, Modifier.padding(top = 14.dp)) { model.mix = mix.copy(withTest = it) }
            }
        }
        Column(Modifier.background(palette.paper).padding(horizontal = 20.dp, vertical = 10.dp)) {
            val count = mix.concepts.size
            BigButton(if (count == 0) "Choose at least one sound" else "Practise $count ${plural(count, "sound")}", model::startMix, enabled = count > 0)
            if (count > 0) QuietButton("Clear choice", { model.mix = mix.copy(concepts = emptySet()) }, Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

@Composable
private fun WeakSpots(model: AppViewModel, profile: Profile) {
    val plan = remember(profile.stats) { SessionPlan.weakSpots(profile) } ?: return
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp).fillMaxWidth().background(palette.surface, RoundedCornerShape(24.dp)).padding(18.dp)) {
        Text("Your weak spots", color = palette.text, style = MaterialTheme.typography.titleLarge)
        Soft(plan.exercises.joinToString(", ") { it.concept.name }, Modifier.padding(top = 2.dp, bottom = 14.dp))
        BigButton("Train weak spots", { model.start(plan) })
    }
}

private val Group.label: String
    get() = when (this) {
        Group.DIRECTION -> "High and low"
        Group.SHAPE -> "Melody shapes"
        Group.COUNT -> "Counting notes"
        Group.TUNING -> "Tuning"
        Group.KEY -> "Notes from C"
        Group.INTERVAL -> "Intervals"
        Group.CHORD -> "Chord types"
        Group.INVERSION -> "Inversions"
        Group.CADENCE -> "Cadences"
        Group.PROGRESSION -> "Progressions"
        Group.SCALE -> "Scales and modes"
        Group.SPEED -> "Comparing speeds"
        Group.PULSE -> "Tapping"
        Group.TEMPO_WORD -> "Tempo words"
        Group.SPEED_CHANGE -> "Changing speed"
        Group.BPM -> "Beats per minute"
        Group.METER -> "Time signatures"
        Group.FEEL -> "Dividing the beat"
        Group.LOUDNESS -> "Loudness"
        Group.LOUDNESS_CHANGE -> "Changing loudness"
        Group.TOUCH -> "Touch"
        Group.INSTRUMENT -> "Instruments"
        Group.DRUM -> "Drums"
        Group.EFFECT -> "Ornaments and effects"
        Group.TEXTURE -> "Textures"
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConceptGroup(group: Group, concepts: List<Concept>, chosen: Set<Concept>, onChange: (Set<Concept>) -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Heading(group.label, Modifier.weight(1f), MaterialTheme.typography.titleMedium)
            val all = chosen.containsAll(concepts)
            QuietButton(if (all) "None" else "All", { onChange(if (all) chosen - concepts.toSet() else chosen + concepts) }, color = palette.textSoft)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (concept in concepts) {
                val on = concept in chosen
                val color = concept.track.color
                Key(
                    { onChange(if (on) chosen - concept else chosen + concept) },
                    if (on) color else palette.surface,
                    Modifier.semantics { selected = on },
                    lip = if (on) color.shaded(0.28f) else palette.edge,
                    border = if (on) null else BorderStroke(2.dp, palette.edge),
                    shape = RoundedCornerShape(14.dp), depth = 3.dp, held = on, role = Role.Checkbox,
                ) {
                    Text(concept.name, Modifier.padding(horizontal = 14.dp, vertical = 12.dp), color = if (on) Ink else palette.text, style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
}

@Composable
fun Label(text: String) = Heading(text, Modifier.padding(top = 24.dp, bottom = 8.dp), MaterialTheme.typography.titleMedium)

/** One choice out of a few, side by side. */
@Composable
fun <T> Segments(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    Row(Modifier.fillMaxWidth().background(palette.tunnel, RoundedCornerShape(16.dp)).padding(4.dp).selectableGroup()) {
        for (option in options) {
            val on = option == selected
            Text(
                label(option),
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (on) palette.surface else palette.tunnel)
                    .selectable(on, role = Role.RadioButton) { onSelect(option) }
                    .heightIn(min = 48.dp)
                    .padding(vertical = 13.dp),
                color = if (on) palette.text else palette.textSoft,
                style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun ToggleRow(title: String, text: String, on: Boolean, modifier: Modifier = Modifier, onChange: (Boolean) -> Unit) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).toggleable(on, role = Role.Switch, onValueChange = onChange).heightIn(min = 56.dp).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = palette.text, style = MaterialTheme.typography.titleMedium)
            Soft(text, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.width(12.dp).height(1.dp))
        Switch(
            on, null,
            colors = SwitchDefaults.colors(
                checkedTrackColor = palette.gold, checkedThumbColor = Ink, checkedBorderColor = palette.gold,
                uncheckedTrackColor = palette.tunnel, uncheckedThumbColor = palette.textSoft, uncheckedBorderColor = palette.edge,
            ),
        )
    }
}
