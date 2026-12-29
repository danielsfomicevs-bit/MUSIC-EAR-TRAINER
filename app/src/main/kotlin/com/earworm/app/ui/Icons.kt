package com.earworm.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import com.earworm.core.Track

/** A small hand-drawn icon set: 24-unit grid, round 2.4 strokes, to match the lettering. */
object Icons {
    private fun icon(name: String, stroke: String = "", fill: String = ""): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            val ink = SolidColor(Color.Black)
            if (fill.isNotEmpty()) addPath(addPathNodes(fill), fill = ink)
            if (stroke.isNotEmpty()) {
                addPath(addPathNodes(stroke), stroke = ink, strokeLineWidth = 2.4f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
            }
        }.build()

    private fun dot(x: Double, y: Double, r: Double) = "M${x - r} ${y}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0z"

    val Play = icon("play", stroke = "M8 5.5v13l10.5-6.5z", fill = "M8 5.5v13l10.5-6.5z")
    val Stop = icon("stop", stroke = "M7.5 7.5h9v9h-9z", fill = "M7.5 7.5h9v9h-9z")
    val Check = icon("check", stroke = "M5 12.8l4.6 4.6L19 7")
    val Cross = icon("cross", stroke = "M6.5 6.5l11 11M17.5 6.5l-11 11")
    val Lock = icon("lock", stroke = "M8 11V8a4 4 0 0 1 8 0v3", fill = "M7.5 10.5h9a2 2 0 0 1 2 2v5a2 2 0 0 1-2 2h-9a2 2 0 0 1-2-2v-5a2 2 0 0 1 2-2z")
    val Star = icon("star", fill = "M12 2.8l2.8 5.9 6.4.8-4.7 4.4 1.2 6.4L12 17.2l-5.7 3.1 1.2-6.4L2.8 9.500l6.400-.8z")
    val Flame = icon("flame", fill = "M12.500 2c.8 3.700 5.900 6.300 5.900 11.700A6.400 6.400 0 0 1 12 20.500a6.400 6.400 0 0 1-6.400-6.800c0-2.600 1.400-4.200 2.500-5.500.3 1.500 1 2.400 2 2.900C10 7.700 10.700 4.700 12.500 2z")
    val Bolt = icon("bolt", fill = "M13.500 2.500L5 13.500h5.500L9.500 21.500 19 10h-6z")
    val Undo = icon("undo", stroke = "M9.500 7l-4.500 4.500L9.500 16M5.500 11.500H15a4 4 0 0 1 0 8h-2")
    val Next = icon("next", stroke = "M9 5.500l6.500 6.500L9 18.500")
    val Mute = icon("mute", stroke = "M15.500 9.500l5 5M20.500 9.500l-5 5", fill = "M3.500 9v6h3.500l5.500 4.500v-15L7 9z")

    val Learn = icon("learn", stroke = "M5 5h8.500a3.500 3.500 0 0 1 0 7h-3a3.500 3.500 0 0 0 0 7H19")
    val Practice = icon("practice", stroke = "M6 4v16M12 4v16M18 4v16", fill = dot(6.0, 9.0, 3.0) + dot(12.0, 15.0, 3.0) + dot(18.0, 8.0, 3.0))
    val Sounds = icon("sounds", stroke = "M4 10v4M8 7v10M12 4v16M16 8v8M20 10.500v3")
    val You = icon("you", stroke = "M4.500 20c1-4 4-5.500 7.500-5.500s6.500 1.500 7.500 5.500", fill = dot(12.0, 7.5, 4.2))

    private val Pitch = icon("pitch", stroke = "M3.500 17.500C7 17.500 7 6.500 12 6.500s5 11 8.500 11M17.500 5.500l3 3M20.500 5.500v3h-3")
    private val Notes = icon("notes", stroke = "M10.500 17.500V5l8.500-1.500v11.500", fill = dot(7.7, 17.5, 2.9) + dot(16.2, 15.2, 2.9))
    private val Intervals = icon("intervals", stroke = "M4 19h16M4 14.500h3M17 5h3M12 8v7M9.500 10L12 7.500l2.500 2.500M9.500 13.500L12 16l2.500-2.500")
    private val Chords = icon("chords", fill = dot(9.0, 18.0, 3.0) + dot(9.0, 12.2, 3.0) + dot(9.0, 6.4, 3.0), stroke = "M14.500 18V4")
    private val Scales = icon("scales", stroke = "M3.500 19.500h4.300v-5h4.300v-5h4.300v-5h4.200")
    private val Tempo = icon("tempo", stroke = "M9 3.500h6l3.500 17h-13zM12 15.500L18.500 7")
    private val Meter = icon("meter", stroke = "M4 5v14M20 5v14", fill = dot(8.500, 12.0, 2.3) + dot(13.0, 12.0, 1.5) + dot(16.700, 12.0, 1.5))
    private val Words = icon("words", stroke = "M4.500 4.500h15v11h-8.500l-4.500 4v-4h-2zM8.500 10h.1M12 10h.1M15.500 10h.1")

    fun of(track: Track): ImageVector = when (track) {
        Track.PITCH -> Pitch
        Track.NOTES -> Notes
        Track.INTERVALS -> Intervals
        Track.CHORDS -> Chords
        Track.SCALES -> Scales
        Track.TEMPO -> Tempo
        Track.METER -> Meter
        Track.WORDS -> Words
    }
}
