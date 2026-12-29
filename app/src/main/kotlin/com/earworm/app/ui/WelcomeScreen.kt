package com.earworm.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.earworm.app.AppViewModel
import com.earworm.app.SessionHolder
import com.earworm.core.Curriculum
import com.earworm.core.DailyGoal
import com.earworm.core.Track

/** Three short questions before the first lesson. */
@Composable
fun WelcomeScreen(model: AppViewModel) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    var track by rememberSaveable { mutableStateOf(Track.PITCH) }
    var goal by rememberSaveable { mutableStateOf(DailyGoal.REGULAR) }
    BackHandler(page > 0) { page-- }

    Column(
        Modifier.fillMaxSize().background(palette.paper).statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.weight(1f).widthIn(max = 520.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            when (page) {
                0 -> Hello(model)
                1 -> {
                    Heading("What shall we train first?", Modifier.fillMaxWidth())
                    Soft("You can switch whenever you like.", Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 16.dp))
                    for (option in Track.entries) OptionCard(option == track, { track = option }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TrackBadge(option)
                            Spacer(Modifier.width(14.dp))
                            OptionText(option.title, option.promise)
                        }
                    }
                }
                else -> {
                    Heading("How much each day?", Modifier.fillMaxWidth())
                    Soft("Little and often beats long and rare.", Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 16.dp))
                    for (option in DailyGoal.entries) OptionCard(option == goal, { goal = option }) { OptionText(option.label, "${option.pace}, ${option.xp} XP") }
                }
            }
        }
        BigButton(
            when (page) { 0 -> "Let’s begin"; 1 -> "Next"; else -> "Start my first lesson" },
            {
                model.jukebox.stop()
                if (page < 2) page++ else model.finishOnboarding(track, goal, Curriculum.levels(track).first())
            },
            Modifier.widthIn(max = 520.dp).padding(vertical = 14.dp),
            color = if (page == 0) palette.gold else track.color,
        )
    }
}

@Composable
private fun Hello(model: AppViewModel) {
    val playing = model.jukebox.playing != null
    Spacer(Modifier.height(24.dp))
    Worm(Track.PITCH.color, if (playing) Mood.LISTENING else Mood.HAPPY, Modifier.size(230.dp))
    Text("Earworm", color = palette.text, style = MaterialTheme.typography.displayLarge)
    Soft(
        "Learn to recognise notes, chords, rhythms and more by ear, a few minutes at a time.",
        Modifier.padding(top = 8.dp), MaterialTheme.typography.bodyLarge, TextAlign.Center,
    )
    Spacer(Modifier.height(24.dp))
    PlayKey(playing, { model.jukebox.play("hello", SessionHolder.FANFARE) }, palette.gold, "Test your sound", size = 72.dp)
    Soft("Tap to check your sound", Modifier.padding(top = 8.dp))
    if (model.jukebox.muted) MutedNotice(Modifier.padding(top = 12.dp))
}

@Composable
private fun OptionCard(chosen: Boolean, onClick: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Key(
        onClick, palette.surface, Modifier.fillMaxWidth().padding(bottom = 8.dp).semantics { selected = chosen },
        lip = if (chosen) palette.text else palette.edge, border = BorderStroke(if (chosen) 3.dp else 2.dp, if (chosen) palette.text else palette.edge), role = Role.RadioButton,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.Center, content = content)
    }
}

@Composable
private fun OptionText(title: String, text: String) = Column {
    Text(title, color = palette.text, style = MaterialTheme.typography.titleMedium)
    Soft(text, style = MaterialTheme.typography.bodySmall)
}
