package com.yourhmusician.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yourhmusician.app.audio.PluckGrade
import com.yourhmusician.app.ui.theme.YColors
import com.yourhmusician.app.ui.theme.YFonts
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

enum class PickingMode { Lesson, Song }

/**
 * Pure horizontal viewport maths for the scrolling ribbon. Zoom changes only how many beats
 * fit across the available width; lane heights, token radii and typography never see this value.
 */
object TrackViewport {
    const val MinZoom = 0.5f
    const val MaxZoom = 3f

    fun clampZoom(value: Float): Float = if (value.isFinite()) value.coerceIn(MinZoom, MaxZoom) else 1f

    fun viewportWidth(totalWidthPx: Float, cardScale: Float): Float =
        (totalWidthPx - (TRACK_LEFT_DP + TRACK_RIGHT_INSET_DP) * cardScale).coerceAtLeast(1f)

    fun pxPerBeat(viewportWidthPx: Float, zoom: Float): Float =
        viewportWidthPx.coerceAtLeast(1f) * clampZoom(zoom) / VISIBLE_BEATS

    /**
     * While paused the ribbon behaves like a sheet of paper under the finger: dragging it left
     * reveals later beats under the fixed playhead, dragging right reveals earlier ones.
     */
    fun beatAfterDrag(
        startBeat: Float,
        dragPx: Float,
        viewportWidthPx: Float,
        zoom: Float,
        totalBeats: Float,
    ): Float = (startBeat - dragPx / pxPerBeat(viewportWidthPx, zoom))
        .coerceIn(0f, totalBeats.coerceAtLeast(0f))

    internal const val TRACK_LEFT_DP = 28f
    internal const val TRACK_RIGHT_INSET_DP = 10f
    internal const val VISIBLE_BEATS = 8.5f
}

/** One stroke on the scrolling accompaniment ribbon. */
data class DiagramToken(
    val label: String,
    /** Visual lane: 0 high e … 5 low E. Fractional values are allowed for strumming. */
    val lane: Float,
    val chord: String? = null,
    /** Position on the musical timeline, in beats from the first played beat. */
    val beat: Float,
)

private const val PlayheadAnchor = 0.105f
private const val ActiveHighlightBeats = 0.42f

/**
 * A continuously scrolling picking/strumming ribbon driven by the audio clock.
 *
 * The playhead stays at a fixed anchor while every token from the whole exercise travels through
 * the viewport. There is no page reset on chord, bar or section boundaries: future strokes enter
 * from the right and played ones drift behind the playhead.
 */
@Composable
fun PickingDiagram(
    mode: PickingMode,
    tokens: List<DiagramToken>,
    currentBeat: Float,
    modifier: Modifier = Modifier,
    scale: Float = 1f,
    /** Live microphone grades for each token; empty in listening and guided modes. */
    grades: List<PluckGrade?> = emptyList(),
    /** Real chord changes; each gets a large amber flag naming the incoming chord. */
    transitions: List<com.yourhmusician.app.content.ChordTransition> = emptyList(),
    /** Horizontal-only magnification of the ribbon around the fixed playhead. */
    zoom: Float = 1f,
    totalBeats: Float = 1f,
    /** One-finger drag-to-seek is armed only while the transport is paused. */
    scrubbingEnabled: Boolean = false,
    onZoomChange: (Float) -> Unit = {},
    onScrubPreview: (Float) -> Unit = {},
    onScrubCommit: () -> Unit = {},
    /** Receives the beat that was current when the cancelled drag began. */
    onScrubCancel: (Float) -> Unit = {},
) {
    val measurer = rememberTextMeasurer()
    val song = mode == PickingMode.Song
    val horizontalZoom = TrackViewport.clampZoom(zoom)
    val latestZoom by rememberUpdatedState(horizontalZoom)
    val latestBeat by rememberUpdatedState(currentBeat)
    val latestScale by rememberUpdatedState(scale)
    val latestScrubEnabled by rememberUpdatedState(scrubbingEnabled)
    val latestTotalBeats by rememberUpdatedState(totalBeats)
    val latestOnZoom by rememberUpdatedState(onZoomChange)
    val latestOnPreview by rememberUpdatedState(onScrubPreview)
    val latestOnCommit by rememberUpdatedState(onScrubCommit)
    val latestOnCancel by rememberUpdatedState(onScrubCancel)
    val gestureModifier = Modifier.pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            val gestureStartBeat = latestBeat.coerceAtLeast(0f)
            var localZoom = latestZoom
            var draggingPx = 0f
            var scrubbing = false
            var pinchSeen = false
            try {
                while (true) {
                    val event = awaitPointerEvent()
                    val pressed = event.changes.filter { it.pressed }
                    if (pressed.size >= 2) {
                        if (scrubbing) {
                            // The second finger turns the gesture into a pinch: discard preview.
                            scrubbing = false
                            latestOnCancel(gestureStartBeat)
                        }
                        pinchSeen = true
                        val factor = event.calculateZoom()
                        if (factor.isFinite() && factor > 0f && factor != 1f) {
                            val next = TrackViewport.clampZoom(localZoom * factor)
                            if (abs(next - localZoom) > 0.0001f) {
                                localZoom = next
                                latestOnZoom(next)
                            }
                        }
                        pressed.forEach { it.consume() }
                    } else if (pressed.size == 1 && !pinchSeen && latestScrubEnabled) {
                        val change = pressed.first()
                        draggingPx += change.position.x - change.previousPosition.x
                        if (!scrubbing && abs(draggingPx) > viewConfiguration.touchSlop) {
                            scrubbing = true
                        }
                        if (scrubbing) {
                            val viewport = TrackViewport.viewportWidth(size.width.toFloat(), latestScale)
                            val target = TrackViewport.beatAfterDrag(
                                startBeat = gestureStartBeat,
                                dragPx = draggingPx,
                                viewportWidthPx = viewport,
                                zoom = localZoom,
                                totalBeats = latestTotalBeats,
                            )
                            latestOnPreview(target)
                            change.consume()
                        }
                    }
                    if (event.changes.none { it.pressed }) {
                        if (scrubbing) {
                            scrubbing = false
                            latestOnCommit()
                        }
                        break
                    }
                }
            } finally {
                if (scrubbing) latestOnCancel(gestureStartBeat)
            }
        }
    }
    Canvas(modifier.then(gestureModifier)) {
        val k = scale
        fun d(value: Float) = value.dp.toPx() * k
        fun fs(value: Float) = (value * k).sp

        val trackLeft = d(TrackViewport.TRACK_LEFT_DP)
        val trackRightInset = d(TrackViewport.TRACK_RIGHT_INSET_DP)
        val viewportWidth = (size.width - trackLeft - trackRightInset).coerceAtLeast(1f)
        val lanesTop = d(12f)
        val lanesBottom = size.height - d(8f)
        val lanesHeight = (lanesBottom - lanesTop).coerceAtLeast(1f)
        val laneHeight = lanesHeight / 6f
        // Horizontal zoom only: y positions, radii and font sizes below stay untouched.
        val pxPerBeat = TrackViewport.pxPerBeat(viewportWidth, horizontalZoom)
        val playX = trackLeft + viewportWidth * PlayheadAnchor
        val beatBottom = size.height - d(2f)
        val activeIndex = if (currentBeat < -0.001f) -1 else {
            var found = -1
            for (index in tokens.indices) {
                if (tokens[index].beat <= currentBeat + 0.001f) found = index else break
            }
            found
        }

        // Subtle beat grid travels with the music; every fourth beat is stronger.
        val leftBeats = (playX - trackLeft) / pxPerBeat
        val rightBeats = (size.width - playX) / pxPerBeat
        val firstBeat = floor((currentBeat - leftBeats).toDouble()).toInt() - 1
        val lastBeat = ceil((currentBeat + rightBeats).toDouble()).toInt() + 1
        clipRect(left = trackLeft, top = 0f, right = size.width, bottom = size.height) {
            for (beat in firstBeat..lastBeat) {
                val x = playX + (beat - currentBeat) * pxPerBeat
                if (x < trackLeft - 1f || x > size.width + 1f) continue
                val strong = beat % 4 == 0
                drawLine(
                    color = YColors.Ink.copy(alpha = if (strong) 0.055f else 0.032f),
                    start = Offset(x, lanesTop),
                    end = Offset(x, beatBottom),
                    strokeWidth = d(if (strong) 1.2f else 1f),
                    cap = StrokeCap.Butt,
                )
            }
        }

        // Amber change markers: a gold guide line plus a small caption above the lanes. They
        // scroll with the music and sit behind tokens, so coloured scoring circles stay readable.
        if (transitions.isNotEmpty()) {
            val transitionColor = Color(0xFFD9A21B)
            val transitionInk = Color(0xFF3D2A07)
            val pillHeight = d(20f)
            val pillTop = d(1f)
            clipRect(left = trackLeft, top = 0f, right = size.width, bottom = size.height) {
                for (transition in transitions) {
                    val x = playX + (transition.beat - currentBeat) * pxPerBeat
                    if (x < trackLeft - d(55f) || x > size.width + d(55f)) continue
                    val label = measurer.measure(
                        text = transition.chord,
                        style = TextStyle(
                            fontFamily = YFonts.LiterataChord,
                            fontWeight = FontWeight.W600,
                            fontSize = fs(16f),
                            color = transitionInk,
                        ),
                    )
                    val pillWidth = label.size.width + d(13f)
                    drawRoundRect(
                        color = transitionColor.copy(alpha = 0.10f),
                        topLeft = Offset(x - d(3.5f), pillTop + pillHeight * 0.5f),
                        size = Size(d(7f), (lanesBottom - pillTop - pillHeight * 0.5f).coerceAtLeast(1f)),
                        cornerRadius = CornerRadius(d(3.5f)),
                    )
                    drawLine(
                        color = transitionColor,
                        start = Offset(x, pillTop + pillHeight * 0.5f),
                        end = Offset(x, lanesBottom),
                        strokeWidth = d(2f),
                        cap = StrokeCap.Round,
                    )
                    drawRoundRect(
                        color = transitionColor,
                        topLeft = Offset(x - pillWidth / 2f, pillTop),
                        size = Size(pillWidth, pillHeight),
                        cornerRadius = CornerRadius(d(8f)),
                    )
                    drawText(
                        textLayoutResult = label,
                        topLeft = Offset(x - label.size.width / 2f, pillTop + (pillHeight - label.size.height) / 2f),
                    )
                }
            }
        }

        // Fixed string lanes.
        for (i in 0..5) {
            val y = lanesTop + (i + 0.5f) * laneHeight
            val color = when (i) {
                0, 1 -> YColors.Ink.copy(alpha = 0.12f)
                4, 5 -> YColors.Ink.copy(alpha = 0.21f)
                else -> YColors.Ink.copy(alpha = 0.15f)
            }
            drawLine(
                color = color,
                start = Offset(trackLeft, y),
                end = Offset(size.width, y),
                strokeWidth = if (i >= 4) d(1.5f) else d(1f),
                cap = StrokeCap.Butt,
            )
        }
        drawLine(
            color = YColors.Ink.copy(alpha = 0.11f),
            start = Offset(trackLeft, lanesTop),
            end = Offset(trackLeft, lanesBottom),
            strokeWidth = d(1f),
            cap = StrokeCap.Butt,
        )

        listOf("e", "B", "G", "D", "A", "E").forEachIndexed { i, name ->
            val layout = measurer.measure(
                text = name,
                style = TextStyle(
                    fontFamily = YFonts.Literata,
                    fontWeight = FontWeight.W500,
                    fontStyle = FontStyle.Italic,
                    fontSize = fs(12f),
                    color = YColors.Muted,
                ),
            )
            val y = lanesTop + (i + 0.5f) * laneHeight
            drawText(textLayoutResult = layout, topLeft = Offset(0f, y - layout.size.height / 2f))
        }

        // The scroll viewport. Upcoming and already played tokens are clipped at its edges.
        clipRect(left = trackLeft, top = 0f, right = size.width, bottom = size.height) {
            val baseRadius = if (song) d(13f) else d(12.5f)
            tokens.forEachIndexed { index, token ->
                val x = playX + (token.beat - currentBeat) * pxPerBeat
                if (x < trackLeft - baseRadius * 2f || x > size.width + baseRadius * 2f) return@forEachIndexed
                val y = lanesTop + (token.lane.coerceIn(0f, 5f) + 0.5f) * laneHeight
                val sinceBeat = currentBeat - token.beat
                val now = index == activeIndex && sinceBeat in 0f..ActiveHighlightBeats
                val done = index < activeIndex || (index == activeIndex && !now)
                val next = index == activeIndex + 1
                val grade = grades.getOrNull(index)
                val highlighted = now && grade == null
                val radius = if (highlighted) baseRadius * 1.16f else baseRadius
                if (highlighted) drawCircle(YColors.Clay.copy(alpha = 0.13f), radius = radius + d(5f), center = Offset(x, y))
                val background: Color
                val border: Color
                val borderWidth: Float
                val textColor: Color
                when {
                    grade == PluckGrade.Good -> {
                        background = YColors.GradeGood
                        border = background
                        borderWidth = d(1.5f)
                        textColor = YColors.Cream
                    }
                    grade == PluckGrade.Almost -> {
                        background = YColors.GradeAlmost
                        border = background
                        borderWidth = d(1.5f)
                        textColor = YColors.Ink
                    }
                    grade == PluckGrade.Bad -> {
                        background = YColors.GradeBad
                        border = background
                        borderWidth = d(1.5f)
                        textColor = YColors.Cream
                    }
                    done -> {
                        // Listening/guided progress and a brief pending window are neutral:
                        // they must not look like a green/orange/red performance judgement.
                        background = YColors.NeutralPassed
                        border = background
                        borderWidth = d(1.5f)
                        textColor = YColors.Ink2
                    }
                    now -> {
                        background = YColors.Surface
                        border = YColors.ClayDark
                        borderWidth = d(2f)
                        textColor = YColors.ClayDark
                    }
                    next -> {
                        background = YColors.Surface
                        border = Color(0x47655143)
                        borderWidth = d(1.5f)
                        textColor = YColors.Ink2
                    }
                    else -> {
                        background = YColors.Surface
                        border = Color(0x3D785D4C)
                        borderWidth = d(1.5f)
                        textColor = YColors.Ink2
                    }
                }
                drawCircle(background, radius = radius, center = Offset(x, y))
                drawCircle(border, radius = radius, center = Offset(x, y), style = Stroke(width = borderWidth))
                val labelSize = if (token.label.length > 1) 10.5f else 12f
                val layout = measurer.measure(
                    text = token.label,
                    style = TextStyle(
                        fontFamily = YFonts.Manrope,
                        fontWeight = FontWeight.W800,
                        fontSize = fs(labelSize),
                        color = textColor,
                    ),
                )
                drawText(
                    textLayoutResult = layout,
                    topLeft = Offset(x - layout.size.width / 2f, y - layout.size.height / 2f),
                )
            }

            // Fixed playhead needle at the anchor.
            val playTop = d(4f)
            val playBottom = size.height - d(3f)
            drawLine(
                brush = Brush.verticalGradient(
                    colors = listOf(YColors.Clay.copy(alpha = 0.10f), YColors.ClayDark.copy(alpha = 0.68f)),
                    startY = playTop,
                    endY = playBottom,
                ),
                start = Offset(playX, playTop),
                end = Offset(playX, playBottom),
                strokeWidth = d(1.6f),
                cap = StrokeCap.Butt,
            )
            drawCircle(YColors.Clay.copy(alpha = 0.13f), radius = d(7.5f), center = Offset(playX, playTop + d(1f)))
            drawCircle(YColors.ClayDark, radius = d(3.5f), center = Offset(playX, playTop + d(1f)))
        }
    }
}
