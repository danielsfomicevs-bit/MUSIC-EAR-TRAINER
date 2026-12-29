package com.earworm.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.earworm.app.AppViewModel
import com.earworm.core.Curriculum
import com.earworm.core.Level
import com.earworm.core.Profile
import com.earworm.core.SessionPlan
import com.earworm.core.Track
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin

private val RowHeight = 118.dp
private val TopSpace = 58.dp

@Composable
fun LearnScreen(model: AppViewModel, profile: Profile) {
    var chosen by remember { mutableStateOf<Level?>(null) }
    val track = profile.track
    Column(Modifier.fillMaxSize()) {
        TodayBar(profile, model.day(), Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp))
        TrackPicker(track, model::choose, Modifier.padding(top = 14.dp, bottom = 14.dp))
        key(track) {
            WormPath(profile, model, onChoose = { chosen = it })
        }
    }
    chosen?.let { level ->
        LevelSheet(level, profile, onDismiss = { chosen = null }) { plan ->
            chosen = null
            model.start(plan)
        }
    }
}

@Composable
private fun TodayBar(profile: Profile, today: Long, modifier: Modifier) {
    val streak = profile.streakOn(today)
    val xp = profile.xpOn(today)
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.semantics(mergeDescendants = true) { contentDescription = "Streak: $streak ${plural(streak, "day")}" },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Flame, null, Modifier.size(26.dp), tint = if (streak > 0) FlameColor else palette.edge)
            Spacer(Modifier.width(4.dp))
            Text("$streak", color = palette.text, style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.width(18.dp))
        Meter(xp / profile.goal.xp.toFloat(), palette.gold, Modifier.weight(1f))
        Spacer(Modifier.width(10.dp))
        Text(
            if (xp >= profile.goal.xp) "Goal reached" else "$xp of ${profile.goal.xp} XP",
            color = palette.text, style = MaterialTheme.typography.labelMedium,
        )
    }
}

private val FlameColor = Track.PITCH.color

internal fun plural(count: Int, noun: String) = if (count == 1) noun else "${noun}s"

/** The heart of the app: the worm digs down through the levels and grows by a stretch with every test passed. */
@Composable
private fun WormPath(profile: Profile, model: AppViewModel, onChoose: (Level) -> Unit) {
    val track = profile.track
    val levels = Curriculum.levels(track)
    val reached = levels.indexOfFirst { !profile.isPassed(it) }.let { if (it == -1) levels.size else it }
    val length = remember { Animatable((model.wormSeen[track] ?: reached).coerceAtMost(reached).toFloat()) }
    LaunchedEffect(reached) {
        length.animateTo(reached.toFloat(), tween(1400, delayMillis = 250, easing = Settle))
        model.wormSeen[track] = reached
    }

    val density = LocalDensity.current
    val scroll = rememberScrollState(with(density) { (RowHeight * (reached - 1).coerceAtLeast(0)).roundToPx() })
    BoxWithConstraints(Modifier.fillMaxSize().verticalScroll(scroll)) {
        val fullWidth = maxWidth.coerceAtMost(560.dp)
        val inset = (maxWidth - fullWidth) / 2
        fun x(index: Int) = inset + fullWidth * (0.25f + 0.1f * sin(index * PI / 2).toFloat())
        fun y(index: Int) = TopSpace + RowHeight * index

        val tunnel = palette.tunnel
        val headphones = palette.headphones
        Canvas(Modifier.fillMaxWidth().height(y(levels.size) + 110.dp)) {
            fun point(index: Int) = Offset(x(index).toPx(), y(index).toPx())
            val whole = Path().apply {
                moveTo(point(0).x, point(0).y - 46.dp.toPx())
                lineTo(point(0).x, point(0).y)
                for (i in 1..levels.size) {
                    val from = point(i - 1)
                    val to = point(i)
                    val middle = (from.y + to.y) / 2
                    cubicTo(from.x, middle, to.x, middle, to.x, to.y)
                }
            }
            val width = 50.dp.toPx()
            drawPath(whole, tunnel, style = Stroke(width, cap = StrokeCap.Round))

            // The body reaches to `length` levels, which may lie between two of them while it grows.
            val measure = PathMeasure().apply { setPath(whole, false) }
            val headY = point(0).y + RowHeight.toPx() * length.value
            val end = distanceToHeight(measure, headY)
            val body = Path()
            measure.getSegment(0f, end, body, true)
            wormBody(body, track.color, width)
            wormHead(measure.getPosition(end), 34.dp.toPx(), track.color, if (reached == levels.size) Mood.HAPPY else Mood.CALM, headphones)
        }

        levels.forEachIndexed { i, level ->
            val open = profile.isOpen(level)
            val passed = profile.isPassed(level)
            Row(
                Modifier
                    .offset(x = x(i) - 36.dp, y = y(i) - 40.dp)
                    .width(fullWidth - (x(i) - inset) + 24.dp)
                    .height(80.dp)
                    .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button) { onChoose(level) }
                    .semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                    when {
                        passed && i < floor(length.value + 0.02f) -> NodeMark(if (profile.levels[level.id]?.bestScore == Curriculum.TEST_LENGTH) Icons.Star else Icons.Check)
                        !open -> Icon(Icons.Lock, "Locked", Modifier.size(26.dp), tint = palette.textSoft)
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        level.title,
                        color = if (open) palette.text else palette.textSoft,
                        style = if (open && !passed) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                    )
                    when {
                        passed -> Soft("Passed", style = MaterialTheme.typography.bodySmall)
                        open -> Text("Start here", color = palette.text, style = MaterialTheme.typography.labelMedium, modifier = Modifier
                            .padding(top = 4.dp).background(track.color.copy(alpha = 0.38f), CircleShape).padding(horizontal = 10.dp, vertical = 3.dp))
                    }
                }
            }
        }
        Column(
            Modifier.offset(x = x(levels.size) + 52.dp, y = y(levels.size) - 24.dp).width(fullWidth - (x(levels.size) - inset) - 64.dp),
        ) {
            Text("Finish", color = if (reached == levels.size) palette.text else palette.textSoft, style = MaterialTheme.typography.titleMedium)
            Soft(if (reached == levels.size) "You finished ${track.title}" else "The end of ${track.title}", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun NodeMark(icon: ImageVector) {
    Box(Modifier.size(38.dp).background(Ink, CircleShape), contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(24.dp), tint = palette.gold)
    }
}

/** How far along the path one has to go to get down to [y]. The path never climbs, so halving works. */
private fun distanceToHeight(measure: PathMeasure, y: Float): Float {
    var low = 0f
    var high = measure.length
    repeat(18) {
        val middle = (low + high) / 2
        if (measure.getPosition(middle).y < y) low = middle else high = middle
    }
    return high
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun LevelSheet(level: Level, profile: Profile, onDismiss: () -> Unit, onStart: (SessionPlan) -> Unit) {
    ModalBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = palette.surface) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(start = 24.dp, end = 24.dp, bottom = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TrackBadge(level.track, size = 52.dp)
                Spacer(Modifier.width(14.dp))
                Column {
                    Soft("${level.track.title}, level ${level.number}")
                    Heading(level.title, style = MaterialTheme.typography.headlineMedium)
                }
            }
            Spacer(Modifier.height(18.dp))
            Soft(if (level.introduces.isEmpty()) "Nothing new here. The same sounds, but harder:" else "New sounds:")
            Spacer(Modifier.height(8.dp))
            val listed = level.introduces.ifEmpty { level.pool }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (concept in listed.take(8)) Tag(concept.name)
                if (listed.size > 8) Tag("${listed.size - 8} more")
            }
            Spacer(Modifier.height(18.dp))
            val record = profile.levels[level.id]
            val passMark = Curriculum.passMark(level)
            when {
                profile.isOpen(level) -> {
                    Text(
                        if (record != null && record.bestScore > 0) "Best test: ${record.bestScore} of ${Curriculum.TEST_LENGTH}. You need $passMark to pass."
                        else "Ends with a test. Get $passMark of ${Curriculum.TEST_LENGTH} right to move on.",
                        color = palette.text, style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(18.dp))
                    BigButton(if (profile.isPassed(level)) "Train again" else "Start training", { onStart(SessionPlan.level(level)) }, color = level.track.color)
                    QuietButton("Skip to the test", { onStart(SessionPlan.levelTest(level)) }, Modifier.fillMaxWidth().padding(top = 6.dp))
                }
                else -> {
                    val jump = remember(level, profile) { SessionPlan.jumpTo(level, profile.passedIds) }
                    Text(
                        "This level is still locked. Pass the ones above it, or prove you already know them: ${jump.testLength} questions, ${jump.passMark} right to jump here.",
                        color = palette.text, style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(18.dp))
                    BigButton("Take the jump test", { onStart(jump) }, color = level.track.color)
                }
            }
        }
    }
}

@Composable
fun Tag(text: String, modifier: Modifier = Modifier) {
    Text(
        text, modifier.background(palette.tunnel, RoundedCornerShape(10.dp)).padding(horizontal = 11.dp, vertical = 6.dp),
        color = palette.text, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center,
    )
}
