package com.earworm.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.earworm.core.Track
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** A key you can feel: a solid lip underneath that disappears as it is pressed. */
@Composable
fun Key(
    onClick: () -> Unit,
    color: Color,
    modifier: Modifier = Modifier,
    lip: Color = color.shaded(0.28f),
    border: BorderStroke? = null,
    shape: Shape = RoundedCornerShape(18.dp),
    depth: Dp = 5.dp,
    enabled: Boolean = true,
    /** Stays down, for keys that show a choice. */
    held: Boolean = false,
    role: Role = Role.Button,
    content: @Composable BoxScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val sink by animateDpAsState(if (pressed || held) depth - 1.dp else 0.dp, tween(70), label = "sink")
    Box(
        modifier
            .clickable(source, indication = null, enabled = enabled, role = role, onClick = onClick)
            .background(Color.Transparent),
        propagateMinConstraints = true,
    ) {
        Box(Modifier.matchParentSize().padding(top = depth).background(lip, shape))
        Box(
            Modifier
                .padding(bottom = depth)
                .offset(y = sink)
                .background(color, shape)
                .then(if (border != null) Modifier.border(border, shape) else Modifier)
                .clip(shape),
            contentAlignment = Alignment.Center,
            content = content,
        )
    }
}

@Composable
fun BigButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = palette.gold,
    enabled: Boolean = true,
) {
    Key(
        onClick, if (enabled) color else palette.tunnel, modifier.fillMaxWidth(),
        lip = if (enabled) color.shaded(0.28f) else palette.edge, enabled = enabled,
    ) {
        Text(
            text, Modifier.padding(horizontal = 20.dp, vertical = 15.dp),
            color = if (enabled) Ink else palette.textSoft,
            style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center,
        )
    }
}

/** A second choice next to a [BigButton]. */
@Composable
fun QuietButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, color: Color = palette.text) {
    Row(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .defaultMinSize(minHeight = 48.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(20.dp), tint = color)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = color, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
    }
}

@Composable
fun IconKey(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color = palette.textSoft) {
    Box(
        modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, Modifier.size(26.dp), tint = tint) }
}

/** The round button that plays a sound, with bars that dance while it sounds. */
@Composable
fun PlayKey(playing: Boolean, onClick: () -> Unit, color: Color, label: String, modifier: Modifier = Modifier, size: Dp = 112.dp) {
    val depth = if (size > 60.dp) 7.dp else 4.dp
    Key(
        onClick, color, modifier.size(size, size + depth).semantics { contentDescription = label },
        shape = CircleShape, depth = depth, held = playing,
    ) {
        if (playing) Bars(Ink, Modifier.size(size * 0.46f))
        else Icon(Icons.Play, null, Modifier.size(size * 0.5f).offset(x = size * 0.02f), tint = Ink)
    }
}

@Composable
fun Bars(color: Color, modifier: Modifier = Modifier) {
    val time by rememberInfiniteTransition(label = "bars").animateFloat(
        0f, 1f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart), label = "time",
    )
    Canvas(modifier) {
        val count = 5
        val gap = size.width / count
        repeat(count) { i ->
            val wave = abs(sin((time + i * 0.23f) * 2 * PI)).toFloat()
            val height = size.height * (0.25f + 0.7f * wave)
            drawRoundRect(
                color, Offset(gap * i + gap * 0.22f, (size.height - height) / 2), Size(gap * 0.56f, height), CornerRadius(gap),
            )
        }
    }
}

@Composable
fun Meter(progress: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 12.dp) {
    val shown by animateFloatAsState(progress.coerceIn(0f, 1f), tween(450, easing = Settle), label = "meter")
    Box(modifier.height(height).background(palette.tunnel, CircleShape)) {
        Canvas(Modifier.matchParentSize()) {
            val width = (size.width * shown).coerceAtLeast(if (shown > 0.01f) size.height else 0f)
            drawRoundRect(color, size = Size(width, size.height), cornerRadius = CornerRadius(size.height))
        }
    }
}

/** Lets the learner switch between the eight tracks. The chosen one opens up to show its name. */
@Composable
fun TrackPicker(selected: Track, onSelect: (Track) -> Unit, modifier: Modifier = Modifier) {
    val scroll = rememberScrollState()
    val places = remember { mutableStateMapOf<Track, Int>() }
    LaunchedEffect(selected, places[selected]) {
        places[selected]?.let { scroll.animateScrollTo((it - 120).coerceAtLeast(0)) }
    }
    Row(
        modifier.fillMaxWidth().horizontalScroll(scroll).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (track in Track.entries) {
            val chosen = track == selected
            Row(
                Modifier
                    .onGloballyPositioned { places[track] = it.positionInParent().x.toInt() }
                    .height(48.dp)
                    .clip(CircleShape)
                    .background(if (chosen) track.color else palette.tunnel)
                    .selectable(chosen, role = Role.Tab) { onSelect(track) }
                    .padding(horizontal = if (chosen) 16.dp else 12.dp)
                    .then(if (chosen) Modifier else Modifier.semantics { contentDescription = track.title }),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.of(track), null, Modifier.size(24.dp), tint = if (chosen) Ink else palette.text)
                if (chosen) {
                    Spacer(Modifier.width(8.dp))
                    Text(track.title, color = Ink, style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
}

@Composable
fun TrackBadge(track: Track, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    Box(modifier.size(size).background(track.color, RoundedCornerShape(size * 0.32f)), contentAlignment = Alignment.Center) {
        Icon(Icons.of(track), null, Modifier.size(size * 0.56f), tint = Ink)
    }
}

@Composable
fun Heading(text: String, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.typography.headlineLarge) {
    Text(text, modifier, color = palette.text, style = style)
}

@Composable
fun Soft(text: String, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.typography.bodyMedium, align: TextAlign? = null) {
    Text(text, modifier, color = palette.textSoft, style = style, textAlign = align)
}

/** Shown while the media volume is at zero, when every exercise would be silent. */
@Composable
fun MutedNotice(modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().background(palette.wrongSoft, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Mute, null, Modifier.size(22.dp), tint = palette.wrong)
        Spacer(Modifier.width(10.dp))
        Text("Your media volume is off. Turn it up to hear the exercises.", color = palette.text, style = MaterialTheme.typography.bodySmall)
    }
}
