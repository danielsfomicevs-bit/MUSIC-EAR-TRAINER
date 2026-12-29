package com.earworm.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.earworm.app.AppViewModel
import com.earworm.app.Finished
import com.earworm.app.SessionHolder
import com.earworm.core.SessionPlan
import com.earworm.core.SessionPlan.Kind
import com.earworm.core.Track
import kotlin.random.Random

@Composable
fun ResultScreen(model: AppViewModel, finished: Finished) {
    val (result, reward) = finished
    val plan = result.plan
    val won = result.passed || !result.hasTest
    val color = plan.level?.track?.color ?: palette.gold
    androidx.activity.compose.BackHandler { model.closeResults() }
    LaunchedEffect(finished) { if (won) model.jukebox.play("fanfare", SessionHolder.FANFARE, after = 200) }

    Box(Modifier.fillMaxSize().background(palette.paper)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).widthIn(max = 520.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(28.dp))
                Worm(color, if (won) Mood.HAPPY else Mood.SAD, Modifier.size(190.dp))
                Spacer(Modifier.height(8.dp))
                Text(headline(finished), color = palette.text, style = MaterialTheme.typography.displayMedium, textAlign = TextAlign.Center)
                Soft(summary(finished), Modifier.padding(top = 8.dp), MaterialTheme.typography.bodyLarge, TextAlign.Center)

                Row(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (result.hasTest) Figure("${result.testRight}/${result.testAsked}", "in the test", Modifier.weight(1f))
                    else Figure("${result.practiceRight}/${result.practiceAsked}", "right", Modifier.weight(1f))
                    Figure("+${reward.xp}", "XP", Modifier.weight(1f))
                    Figure("${reward.profile.streak}", "day streak", Modifier.weight(1f))
                }
                if (reward.goalReached) News(Icons.Bolt, "Daily goal reached", "You hit ${reward.profile.goal.xp} XP today.")
                for (badge in reward.newBadges) News(Icons.Star, badge.title, "New badge: ${badge.how.replaceFirstChar { it.lowercase() }}")

                val missed = result.missed.take(4)
                if (missed.isNotEmpty()) {
                    Heading("Worth another listen", Modifier.fillMaxWidth().padding(top = 26.dp, bottom = 4.dp), MaterialTheme.typography.titleLarge)
                    for (concept in missed) SoundRow(concept, model.jukebox, strength = null)
                }
                Spacer(Modifier.height(20.dp))
            }
            Column(Modifier.padding(horizontal = 24.dp, vertical = 12.dp).widthIn(max = 520.dp)) {
                val next = reward.opened
                when {
                    next != null -> BigButton("Go on to “${next.title}”", { model.start(SessionPlan.level(next)) }, color = color)
                    won -> BigButton("Done", model::closeResults, color = color)
                    plan.kind == Kind.JUMP_AHEAD -> BigButton("Done", model::closeResults, color = color)
                    plan.kind == Kind.LEVEL || plan.kind == Kind.LEVEL_TEST ->
                        BigButton("Practise it again", { model.start(SessionPlan.level(plan.level!!).copy(lessons = emptyList())) }, color = color)
                    else -> BigButton("Go again", { model.start(plan) }, color = color)
                }
                if (next != null || (!won && plan.kind != Kind.JUMP_AHEAD)) {
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                        if (plan.kind == Kind.LEVEL && !won) QuietButton("Retake the test", { model.start(SessionPlan.levelTest(plan.level!!)) }, Modifier.weight(1f))
                        QuietButton("Done", model::closeResults, Modifier.weight(1f))
                    }
                }
            }
        }
        if (result.passed) Confetti(Modifier.fillMaxSize())
    }
}

private fun headline(finished: Finished): String {
    val result = finished.result
    return when {
        !result.hasTest -> "Nice work"
        result.flawlessTest -> "Flawless!"
        result.passed -> "Passed!"
        result.testRight == result.plan.passMark - 1 -> "So close"
        else -> "Not yet"
    }
}

private fun summary(finished: Finished): String {
    val (result, reward) = finished
    val plan = result.plan
    val opened = reward.opened
    return when {
        !result.hasTest -> "Every round tunes your ears a little more."
        result.passed && opened != null -> "“${opened.title}” is now open, and your worm has grown."
        result.passed && plan.level != null -> "You still know “${plan.level!!.title}”."
        result.passed -> "Your ears are getting sharper."
        else -> "You needed ${plan.passMark} right and got ${result.testRight}. A little more practice will do it."
    }
}

@Composable
private fun Figure(value: String, label: String, modifier: Modifier) {
    Column(
        modifier.background(palette.surface, RoundedCornerShape(20.dp)).padding(vertical = 14.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, color = palette.text, style = MaterialTheme.typography.headlineMedium)
        Soft(label, style = MaterialTheme.typography.bodySmall, align = TextAlign.Center)
    }
}

@Composable
private fun News(icon: ImageVector, title: String, text: String) {
    Row(
        Modifier.fillMaxWidth().padding(top = 10.dp).background(palette.surface, RoundedCornerShape(20.dp)).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp).background(palette.gold, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(26.dp), tint = Ink)
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, color = palette.text, style = MaterialTheme.typography.titleMedium)
            Soft(text)
        }
    }
}

private class Flake(random: Random) {
    val x = random.nextFloat()
    val delay = random.nextFloat() * 0.25f
    val speed = 0.8f + random.nextFloat() * 0.7f
    val drift = (random.nextFloat() - 0.5f) * 0.25f
    val spin = random.nextFloat() * 900f - 450f
    val color: Color = Track.entries.random(random).color
}

@Composable
private fun Confetti(modifier: Modifier) {
    val fall = remember { Animatable(0f) }
    val flakes = remember { Random(System.nanoTime()).let { random -> List(70) { Flake(random) } } }
    LaunchedEffect(Unit) { fall.animateTo(1f, tween(2800, easing = LinearEasing)) }
    Canvas(modifier) {
        if (fall.value == 0f || fall.value == 1f) return@Canvas
        val piece = Size(9.dp.toPx(), 15.dp.toPx())
        for (flake in flakes) {
            val t = ((fall.value - flake.delay) / (1 - flake.delay)).coerceAtLeast(0f) * flake.speed
            val center = Offset(size.width * (flake.x + flake.drift * t), -30f + (size.height + 60f) * t * (0.55f + 0.75f * t))
            rotate(flake.spin * t, center) {
                drawRoundRect(flake.color, center - Offset(piece.width / 2, piece.height / 2), piece, CornerRadius(4f))
            }
        }
    }
}
