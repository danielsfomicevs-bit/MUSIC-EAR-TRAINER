package com.earworm.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.earworm.app.AppViewModel
import com.earworm.core.Badge
import com.earworm.core.Curriculum
import com.earworm.core.DailyGoal
import com.earworm.core.Profile
import com.earworm.core.Track
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun YouScreen(model: AppViewModel, profile: Profile) {
    var forgetting by rememberSaveable { mutableStateOf(false) }
    val today = model.day()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                val length = profile.levelsPassed
                Heading(if (length == 0) "A very small worm" else "Your worm is $length ${plural(length, "segment")} long")
                Soft(if (length == 0) "Pass your first test to grow it." else "It grows with every test you pass. ${Curriculum.all.size - length} to go.", Modifier.padding(top = 4.dp))
            }
            Worm(profile.track.color, Mood.HAPPY, Modifier.size(120.dp))
        }

        Week(profile, today)

        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val streak = profile.streakOn(today)
            Fact("$streak", "day streak, best ${profile.bestStreak}", Modifier.weight(1f))
            Fact("${profile.xp}", "XP in total", Modifier.weight(1f))
            Fact(if (profile.answers == 0) "–" else "${profile.rightAnswers * 100 / profile.answers}%", "right answers", Modifier.weight(1f))
        }

        Label("Tracks")
        for (track in Track.entries) {
            val total = Curriculum.levels(track).size
            val passed = profile.passedIn(track)
            Row(
                Modifier.fillMaxWidth().padding(vertical = 5.dp).semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TrackBadge(track, size = 36.dp)
                Text(track.title, Modifier.padding(start = 12.dp).width(134.dp), color = palette.text, style = MaterialTheme.typography.titleSmall)
                Meter(passed / total.toFloat(), track.color, Modifier.weight(1f), height = 10.dp)
                Text("$passed/$total", Modifier.width(44.dp), color = palette.textSoft, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.End)
            }
        }

        Label("Badges")
        for (row in Badge.entries.chunked(3)) {
            Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (badge in row) BadgeCell(badge, badge in profile.badges, Modifier.weight(1f))
            }
        }

        Label("Daily goal")
        Segments(DailyGoal.entries, profile.goal, { it.label }, model::choose)
        Soft("${profile.goal.xp} XP. ${profile.goal.pace}.", Modifier.padding(top = 8.dp))

        Label("Settings")
        val settings = profile.settings
        ToggleRow("Vibration", "Feel right and wrong answers", settings.haptics) { model.change(settings.copy(haptics = it)) }
        ToggleRow("Answer sounds", "A short click or thud after each answer", settings.answerSounds) { model.change(settings.copy(answerSounds = it)) }
        ToggleRow("Names on the keys", "Show C, D, E on the piano keyboard", settings.keyLabels) { model.change(settings.copy(keyLabels = it)) }
        QuietButton("Reset my progress", { forgetting = true }, Modifier.padding(top = 8.dp), color = palette.wrong)
        Soft("Your progress is stored on this phone.", Modifier.padding(start = 14.dp, bottom = 28.dp), MaterialTheme.typography.bodySmall)
    }

    if (forgetting) {
        AlertDialog(
            onDismissRequest = { forgetting = false },
            title = { Text("Reset your progress?") },
            text = { Text("Levels, XP, streak and badges will be erased. This cannot be undone.") },
            confirmButton = { TextButton({ forgetting = false; model.forgetEverything() }) { Text("Reset", color = palette.wrong) } },
            dismissButton = { TextButton({ forgetting = false }) { Text("Cancel") } },
            containerColor = palette.surface,
        )
    }
}

/** The last seven days. A filled day had training, a star means the goal was met. */
@Composable
private fun Week(profile: Profile, today: Long) {
    Row(
        Modifier.fillMaxWidth().padding(top = 18.dp).background(palette.surface, RoundedCornerShape(24.dp)).padding(vertical = 16.dp, horizontal = 10.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        for (day in today - 6..today) {
            val xp = profile.xpOn(day)
            val name = LocalDate.ofEpochDay(day).dayOfWeek
            Column(
                Modifier.semantics(mergeDescendants = true) { contentDescription = "${name.getDisplayName(TextStyle.FULL, Locale.ENGLISH)}: $xp XP" },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(34.dp).background(if (xp > 0) palette.gold else palette.tunnel, CircleShape), contentAlignment = Alignment.Center) {
                    if (xp >= profile.goal.xp) Icon(Icons.Star, null, Modifier.size(20.dp), tint = Ink)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    if (day == today) "Today" else name.getDisplayName(TextStyle.SHORT, Locale.ENGLISH),
                    color = if (day == today) palette.text else palette.textSoft, style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}

@Composable
private fun Fact(value: String, label: String, modifier: Modifier) {
    Column(modifier.background(palette.surface, RoundedCornerShape(20.dp)).padding(14.dp)) {
        Text(value, color = palette.text, style = MaterialTheme.typography.headlineMedium)
        Soft(label, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun BadgeCell(badge: Badge, earned: Boolean, modifier: Modifier) {
    Column(
        modifier.semantics(mergeDescendants = true) { contentDescription = "${badge.title}, ${if (earned) "earned" else "not earned yet"}" },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(56.dp).background(if (earned) palette.gold else palette.tunnel, CircleShape), contentAlignment = Alignment.Center) {
            Icon(if (earned) Icons.Star else Icons.Lock, null, Modifier.size(26.dp).alpha(if (earned) 1f else 0.55f), tint = if (earned) Ink else palette.textSoft)
        }
        Text(badge.title, Modifier.padding(top = 6.dp), color = palette.text, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
        Soft(badge.how, style = MaterialTheme.typography.labelSmall, align = TextAlign.Center)
    }
}
