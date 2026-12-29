package com.earworm.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.earworm.app.SessionHolder
import com.earworm.app.SessionMoment
import com.earworm.core.Answer
import com.earworm.core.Choice
import com.earworm.core.Concepts
import com.earworm.core.SessionPlan
import com.earworm.core.Stage
import com.earworm.core.TapTempo

@Composable
fun SessionScreen(session: SessionHolder, onLeave: () -> Unit) {
    val moment = session.moment
    val color = accent(session)
    var leaving by rememberSaveable { mutableStateOf(false) }
    androidx.activity.compose.BackHandler { leaving = true }

    val haptics = LocalHapticFeedback.current
    LaunchedEffect(moment.step, moment.grade != null) {
        val grade = moment.grade
        if (grade != null && session.settings.haptics) {
            haptics.performHapticFeedback(if (grade.correct) HapticFeedbackType.Confirm else HapticFeedbackType.Reject)
        }
    }
    LaunchedEffect(moment.step) { if (moment.grade == null) session.listen(after = 450) }

    Column(
        Modifier.fillMaxSize().background(palette.paper).statusBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TopBar(session, color) { leaving = true }
        if (session.jukebox.muted) MutedNotice(Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
        AnimatedContent(
            moment.step,
            Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = { (slideInHorizontally(tween(260)) { it / 5 } + fadeIn(tween(220))) togetherWith fadeOut(tween(90)) },
            label = "step",
        ) { step ->
            // The outgoing step keeps its place while fading, but its content is already gone.
            if (step == moment.step) {
                val scroll = rememberScrollState()
                // On a small phone the verdict takes room from the options, so bring them back into view.
                LaunchedEffect(moment.grade != null, scroll.maxValue) {
                    if (moment.grade != null) scroll.animateScrollTo(scroll.maxValue)
                }
                Column(
                    Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 20.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Column(Modifier.widthIn(max = 520.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        when (moment.stage) {
                            Stage.LEARN -> LessonCard(session, moment, color)
                            Stage.READY_FOR_TEST -> TestGate(session, color)
                            Stage.PRACTICE, Stage.TEST -> QuestionCard(session, moment, color)
                            Stage.DONE -> Unit
                        }
                    }
                }
            }
        }
        Footer(session, moment, color)
    }

    if (leaving) {
        AlertDialog(
            onDismissRequest = { leaving = false },
            title = { Text("Leave this session?") },
            text = { Text("Your answers so far will not be counted.") },
            confirmButton = { TextButton({ leaving = false }) { Text("Keep going") } },
            dismissButton = { TextButton(onLeave) { Text("Leave", color = palette.wrong) } },
            containerColor = palette.surface,
        )
    }
}

@Composable
private fun accent(session: SessionHolder): Color =
    (session.plan.level?.track ?: session.moment.question?.concept?.track)?.color ?: palette.gold

@Composable
private fun TopBar(session: SessionHolder, color: Color, onClose: () -> Unit) {
    val moment = session.moment
    Row(
        Modifier.fillMaxWidth().padding(start = 8.dp, end = 20.dp, top = 6.dp, bottom = 6.dp).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconKey(Icons.Cross, "Leave session", onClose)
        Spacer(Modifier.width(6.dp))
        when (moment.stage) {
            Stage.TEST, Stage.READY_FOR_TEST -> Row(
                Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = "Test, ${moment.testResults.size} of ${session.plan.testLength} answered" },
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                repeat(session.plan.testLength) { i ->
                    val fill = when (moment.testResults.getOrNull(i)) {
                        true -> palette.right
                        false -> palette.wrong
                        null -> palette.tunnel
                    }
                    Box(Modifier.weight(1f).height(if (moment.testResults.getOrNull(i) == false) 6.dp else 12.dp).align(Alignment.CenterVertically).background(fill, CircleShape))
                }
            }
            Stage.LEARN -> Meter(0f, color, Modifier.weight(1f))
            else -> Meter(moment.practiceDone, color, Modifier.weight(1f))
        }
        if (moment.run >= 3) {
            Spacer(Modifier.width(12.dp))
            Icon(Icons.Bolt, null, Modifier.size(20.dp), tint = palette.gold)
            Text("${moment.run} in a row", color = palette.text, style = MaterialTheme.typography.labelMedium)
        }
    }
}

// region Learning

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LessonCard(session: SessionHolder, moment: SessionMoment, color: Color) {
    val concept = moment.lesson ?: return
    val jukebox = session.jukebox
    Worm(color, if (jukebox.playing != null) Mood.LISTENING else Mood.CALM, Modifier.size(150.dp))
    Spacer(Modifier.height(4.dp))
    Soft(if (concept.group == com.earworm.core.Group.KEY) "New note" else "New sound")
    Text(concept.name, color = palette.text, style = MaterialTheme.typography.displayMedium, textAlign = TextAlign.Center)
    Soft(concept.meaning, Modifier.padding(top = 4.dp), MaterialTheme.typography.bodyLarge, TextAlign.Center)
    Spacer(Modifier.height(22.dp))
    PlayKey(jukebox.playing == concept.id, { session.hear(concept) }, color, "Play ${concept.name}")
    Spacer(Modifier.height(22.dp))
    Text(concept.tip, color = palette.text, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 8.dp))

    val earlier = session.plan.lessons.take(moment.lessonIndex)
    if (earlier.isNotEmpty()) {
        Spacer(Modifier.height(26.dp))
        Soft("Compare it with")
        FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (other in earlier) SmallPlay(other.name, jukebox.playing == other.id) { session.hear(other) }
        }
    }
}

@Composable
private fun SmallPlay(label: String, playing: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Key(onClick, palette.surface, modifier, lip = palette.edge, border = BorderStroke(2.dp, palette.edge), shape = RoundedCornerShape(14.dp), depth = 3.dp) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (playing) Bars(palette.text, Modifier.size(18.dp)) else Icon(Icons.Play, null, Modifier.size(18.dp), tint = palette.text)
            Spacer(Modifier.width(8.dp))
            Text(label, color = palette.text, style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
private fun TestGate(session: SessionHolder, color: Color) {
    val plan = session.plan
    Spacer(Modifier.height(24.dp))
    Worm(color, Mood.CALM, Modifier.size(200.dp))
    Spacer(Modifier.height(12.dp))
    Text(if (plan.kind == SessionPlan.Kind.JUMP_AHEAD) "Jump test" else "Test time", color = palette.text, style = MaterialTheme.typography.displayMedium)
    Spacer(Modifier.height(10.dp))
    Soft(
        "${plan.testLength} questions, one try each. " + when (plan.kind) {
            SessionPlan.Kind.LEVEL, SessionPlan.Kind.LEVEL_TEST -> "Get ${plan.passMark} right to pass this level."
            SessionPlan.Kind.JUMP_AHEAD -> "Get ${plan.passMark} right to open “${plan.level?.title}”."
            else -> "Get ${plan.passMark} right to pass."
        },
        style = MaterialTheme.typography.bodyLarge, align = TextAlign.Center,
    )
}

// endregion

// region Questions

@Composable
private fun QuestionCard(session: SessionHolder, moment: SessionMoment, color: Color) {
    val question = moment.question ?: return
    val jukebox = session.jukebox
    Text(question.prompt, color = palette.text, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
    question.term?.let { term ->
        Spacer(Modifier.height(28.dp))
        Text(term, color = palette.text, style = MaterialTheme.typography.displayLarge, textAlign = TextAlign.Center)
    }
    val mood = when {
        moment.grade?.correct == true -> Mood.HAPPY
        moment.grade != null -> Mood.SAD
        jukebox.playing != null -> Mood.LISTENING
        else -> Mood.CALM
    }
    Spacer(Modifier.height(20.dp))
    val roomy = LocalConfiguration.current.screenHeightDp >= 640
    if (question.score == null) {
        Worm(color, mood, Modifier.size(if (roomy) 132.dp else 84.dp))
    } else {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Worm(color, mood, Modifier.size(if (roomy) 132.dp else 84.dp))
            PlayKey(jukebox.playing == SessionHolder.MAIN, { session.listen() }, color, "Play the sound again", size = if (roomy) 104.dp else 76.dp)
        }
        if (question.anchor != null) {
            Spacer(Modifier.height(10.dp))
            SmallPlay("Hear C", jukebox.playing == SessionHolder.ANCHOR) { session.hearAnchor() }
        }
    }
    Spacer(Modifier.height(24.dp))
    when (val answer = question.answer) {
        is Answer.Names -> Names(answer, session, moment)
        is Answer.Sounds -> SoundChoices(answer, session, moment, color)
        is Answer.Keys -> Keyboard(answer, session, moment, color)
        is Answer.Taps -> TapPad(session, moment, color)
    }
    Spacer(Modifier.height(12.dp))
}

/** How an option looks once the answer is known. */
@Composable
private fun optionColors(index: Int, correct: Int, moment: SessionMoment): Pair<Color, Color> = when {
    moment.grade == null -> palette.surface to palette.edge
    index == correct -> palette.rightSoft to palette.right
    index == moment.picked -> palette.wrongSoft to palette.wrong
    else -> palette.surface to palette.edge
}

@Composable
private fun Names(answer: Answer.Names, session: SessionHolder, moment: SessionMoment) {
    val wide = answer.options.any { it.label.length > 17 }
    val rows = answer.options.withIndex().chunked(if (wide || answer.options.size == 3) 1 else 2)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (row in rows) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for ((i, option) in row) NameOption(option, i, answer.correct, session, moment, Modifier.weight(1f))
        }
    }
    if (moment.grade != null && answer.options.any { it.score != null }) {
        Soft("Tap any answer to hear how it would have sounded.", Modifier.padding(top = 14.dp), MaterialTheme.typography.bodySmall, TextAlign.Center)
    }
}

@Composable
private fun NameOption(option: Choice, index: Int, correct: Int, session: SessionHolder, moment: SessionMoment, modifier: Modifier) {
    val (fill, edge) = optionColors(index, correct, moment)
    Key({ session.pickName(index) }, fill, modifier, lip = edge, border = BorderStroke(2.dp, edge)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 66.dp).padding(horizontal = 12.dp, vertical = 10.dp), Arrangement.Center, Alignment.CenterVertically) {
            when {
                session.jukebox.playing == SessionHolder.optionKey(index) -> Bars(palette.text, Modifier.padding(end = 8.dp).size(20.dp))
                moment.grade != null && index == correct -> Icon(Icons.Check, "Right answer", Modifier.padding(end = 8.dp).size(20.dp), tint = palette.right)
                moment.grade != null && index == moment.picked -> Icon(Icons.Cross, "Your answer", Modifier.padding(end = 8.dp).size(20.dp), tint = palette.wrong)
            }
            Text(option.label, color = palette.text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun SoundChoices(answer: Answer.Sounds, session: SessionHolder, moment: SessionMoment, color: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        answer.options.forEachIndexed { i, option ->
            val (fill, edge) = optionColors(i, answer.correct, moment)
            val chosen = moment.picked == i && moment.grade == null
            val letter = ('A' + i).toString()
            Key(
                { session.pickSound(i) }, fill, Modifier.weight(1f).semantics { contentDescription = "Sound $letter${if (chosen) ", chosen" else ""}" },
                lip = if (chosen) color.shaded() else edge, border = BorderStroke(if (chosen) 4.dp else 2.dp, if (chosen) color else edge), shape = RoundedCornerShape(24.dp),
            ) {
                Column(Modifier.fillMaxWidth().heightIn(min = 190.dp).padding(12.dp), Arrangement.Center, Alignment.CenterHorizontally) {
                    Box(Modifier.size(76.dp).background(color, CircleShape), contentAlignment = Alignment.Center) {
                        if (session.jukebox.playing == SessionHolder.optionKey(i)) Bars(Ink, Modifier.size(36.dp))
                        else Icon(Icons.Play, null, Modifier.size(38.dp), tint = Ink)
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        if (moment.grade == null) letter else option.label,
                        color = palette.text, style = if (moment.grade == null) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

private val whiteKeys = listOf(0, 2, 4, 5, 7, 9, 11)
/** Black keys and how many white keys lie to their left. */
private val blackKeys = listOf(1 to 1, 3 to 2, 6 to 4, 8 to 5, 10 to 6)

@Composable
private fun Keyboard(answer: Answer.Keys, session: SessionHolder, moment: SessionMoment, color: Color) {
    if (answer.melody.size > 1) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(answer.melody.size) { i ->
                val pressed = moment.keys.getOrNull(i)
                val fill = when {
                    pressed == null -> palette.tunnel
                    moment.grade == null -> color
                    pressed == answer.melody[i] -> palette.rightSoft
                    else -> palette.wrongSoft
                }
                Box(Modifier.size(46.dp).background(fill, CircleShape), contentAlignment = Alignment.Center) {
                    if (pressed != null) Text(Concepts.noteNames[pressed], color = if (moment.grade == null) Ink else palette.text, style = MaterialTheme.typography.titleSmall)
                }
            }
            if (moment.grade == null) IconKey(Icons.Undo, "Undo last note", session::undoKey)
        }
        Spacer(Modifier.height(18.dp))
    }

    fun shade(key: Int, plain: Color, palette: Palette): Color {
        val graded = moment.grade != null
        return when {
            graded && answer.melody.size == 1 && key == answer.melody[0] -> if (palette.text == Ink) Color(0xFF55D6A5) else palette.right
            graded && answer.melody.size == 1 && key in moment.keys -> Color(0xFFFF8FB3)
            !graded && key == moment.keys.lastOrNull() -> color
            else -> plain
        }
    }

    val colors = palette
    BoxWithConstraints(Modifier.fillMaxWidth().height(210.dp).background(Ink, RoundedCornerShape(18.dp)).padding(start = 6.dp, end = 6.dp, top = 12.dp, bottom = 6.dp)) {
        val step = maxWidth / 7
        whiteKeys.forEachIndexed { i, key ->
            PianoKey(key, key in answer.enabled, session, shade(key, Color.White, colors), Modifier.offset(x = step * i).width(step).fillMaxHeight().padding(horizontal = 1.5.dp), labelled = session.settings.keyLabels)
        }
        for ((key, left) in blackKeys) {
            PianoKey(key, key in answer.enabled, session, shade(key, Color(0xFF3D3158), colors), Modifier.offset(x = step * left - step * 0.32f).width(step * 0.64f).height(118.dp), labelled = session.settings.keyLabels)
        }
    }
    if (moment.stage == Stage.TEST && moment.grade == null) {
        Soft("The keys are silent during the test.", Modifier.padding(top = 10.dp), MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun PianoKey(key: Int, enabled: Boolean, session: SessionHolder, fill: Color, modifier: Modifier, labelled: Boolean) {
    val black = key !in whiteKeys
    val name = Concepts.noteNames[key]
    Key(
        { session.pressKey(key) },
        color = if (enabled || !black) fill else Color(0xFF5B5074),
        modifier = modifier.semantics { contentDescription = "$name key" },
        lip = if (black) Color(0xFF120C20) else Color(0xFFCFC6E2),
        shape = RoundedCornerShape(bottomStart = 9.dp, bottomEnd = 9.dp, topStart = 3.dp, topEnd = 3.dp),
        enabled = enabled,
    ) {
        Box(Modifier.fillMaxSize().then(if (!enabled && !black) Modifier.background(Color(0x55241B3A)) else Modifier), contentAlignment = Alignment.BottomCenter) {
            if (labelled && enabled) {
                Text(
                    name, Modifier.padding(bottom = 10.dp),
                    color = if (black && fill == Color(0xFF3D3158)) Color.White else Ink,
                    style = if (black) MaterialTheme.typography.labelSmall else MaterialTheme.typography.titleMedium, maxLines = 1, softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun TapPad(session: SessionHolder, moment: SessionMoment, color: Color) {
    val haptics = LocalHapticFeedback.current
    val count = moment.taps.size
    val done = moment.grade != null
    Box(
        Modifier
            .fillMaxWidth().height(230.dp)
            .background(if (done) palette.tunnel else color, RoundedCornerShape(32.dp))
            .semantics {
                contentDescription = "Tap pad, $count of ${TapTempo.TAPS_NEEDED} taps"
                onClick("Tap") { session.tapBeat(android.os.SystemClock.uptimeMillis()); true }
            }
            .pointerInput(session, moment.step) {
                // Timed from the touch itself rather than from a click, which would only register on release.
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    session.tapBeat(down.uptimeMillis)
                    if (session.settings.haptics) haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (done) "Done" else if (count == 0) "Tap here on every beat" else "Keep going", color = if (done) palette.textSoft else Ink, style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(TapTempo.TAPS_NEEDED) { i ->
                    Box(Modifier.size(16.dp).alpha(if (i < count) 1f else 0.25f).background(if (done) palette.textSoft else Ink, CircleShape))
                }
            }
        }
    }
}

// endregion

@Composable
private fun Footer(session: SessionHolder, moment: SessionMoment, color: Color) {
    val grade = moment.grade
    val fill = when {
        grade == null -> palette.paper
        grade.correct -> palette.rightSoft
        else -> palette.wrongSoft
    }
    Column(
        Modifier.fillMaxWidth().background(fill, RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)).navigationBarsPadding().padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 520.dp)) {
            AnimatedVisibility(grade != null, enter = slideInVertically(tween(200)) { it / 2 } + fadeIn(), exit = fadeOut(tween(0))) {
                if (grade != null) Verdict(grade.correct, grade.headline, grade.detail)
            }
            when {
                grade != null -> BigButton("Continue", session::advance)
                moment.stage == Stage.LEARN -> BigButton(if (moment.lessonIndex == session.plan.lessons.lastIndex) "Start practising" else "Got it", session::advance, color = color)
                moment.stage == Stage.READY_FOR_TEST -> BigButton("Start the test", session::advance, color = color)
                moment.question?.answer is Answer.Sounds || moment.question?.answer is Answer.Keys -> BigButton("Check", session::check, color = color, enabled = session.canCheck)
                else -> Spacer(Modifier.height(4.dp))
            }
        }
    }
}

@Composable
private fun ColumnScope.Verdict(correct: Boolean, headline: String, detail: String) {
    Row(Modifier.fillMaxWidth().padding(bottom = 14.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
        val color = if (correct) palette.right else palette.wrong
        Icon(if (correct) Icons.Check else Icons.Cross, if (correct) "Right" else "Wrong", Modifier.padding(top = 2.dp).size(26.dp), tint = color)
        Spacer(Modifier.width(10.dp))
        Column {
            Text(headline, color = color, style = MaterialTheme.typography.titleLarge)
            Text(detail, Modifier.padding(top = 2.dp), color = palette.text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
