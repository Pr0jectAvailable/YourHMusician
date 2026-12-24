package com.yourhmusician.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.yourhmusician.app.content.ArtworkKind

/**
 * The small abstract covers used in the song library. They are drawn locally so the demo
 * has no bitmap assets and stays crisp at any density.
 */
@Composable
fun SongArtwork(
    kind: ArtworkKind,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 13.dp,
) {
    Canvas(modifier.clip(RoundedCornerShape(cornerRadius))) {
        when (kind) {
            ArtworkKind.QuietEvening -> drawQuietEvening()
            ArtworkKind.Campfire -> drawCampfire()
            ArtworkKind.FirstSnow -> drawFirstSnow()
            ArtworkKind.RoadHome -> drawRoadHome()
        }
    }
}

private fun DrawScope.drawQuietEvening() {
    val s = size.width / 78f
    fun o(x: Float, y: Float) = Offset(x * s, y * s)
    fun r(v: Float) = v * s

    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFE8D8C0), Color(0xFFD7B79D), Color(0xFFC88F7B)),
            startY = 0f,
            endY = size.height,
        ),
        size = size,
    )
    drawCircle(Color(0xFFF6E7C5), radius = r(19f), center = o(43f, 36f))
    drawCircle(Color(0xFFF6E7C5), radius = r(23.5f), center = o(43f, 36f), alpha = 0.34f, style = Stroke(width = r(1f)))
    val middleHill = Path().apply {
        moveTo(0f, r(55f))
        cubicTo(r(15f), r(46f), r(28f), r(44f), r(41f), r(49f))
        cubicTo(r(55f), r(55f), r(66f), r(53f), r(78f), r(46f))
        lineTo(size.width, size.height)
        lineTo(0f, size.height)
        close()
    }
    drawPath(middleHill, Color(0xFFA06D62), alpha = 0.78f)
    val frontHill = Path().apply {
        moveTo(0f, r(63f))
        cubicTo(r(14f), r(57f), r(29f), r(57f), r(43f), r(64f))
        cubicTo(r(55f), r(70f), r(67f), r(70f), r(78f), r(65f))
        lineTo(size.width, size.height)
        lineTo(0f, size.height)
        close()
    }
    drawPath(
        frontHill,
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF7B8D7B), Color(0xFF435A4C)),
            startY = r(45f),
            endY = r(78f),
        ),
    )
    listOf(14f, 21f, 28f).forEach { y ->
        drawLine(
            color = Color(0xFFF7ECD8),
            start = o(-3f, y),
            end = o(81f, y),
            strokeWidth = r(0.7f),
            alpha = 0.33f,
        )
    }
}

private fun DrawScope.drawCampfire() {
    val s = size.width / 52f
    fun o(x: Float, y: Float) = Offset(x * s, y * s)
    fun r(v: Float) = v * s
    drawRect(Color(0xFF52695C), size = size)
    drawCircle(Color(0xFFE8D8B4), radius = r(10f), center = o(34f, 17f), alpha = 0.94f)
    val farHill = Path().apply {
        moveTo(0f, r(34f))
        cubicTo(r(12f), r(27f), r(21f), r(36f), r(32f), r(31f))
        cubicTo(r(40f), r(27f), r(46f), r(26f), r(52f), r(29f))
        lineTo(size.width, size.height)
        lineTo(0f, size.height)
        close()
    }
    drawPath(farHill, Color(0xFF374F45))
    val nearHill = Path().apply {
        moveTo(0f, r(42f))
        cubicTo(r(14f), r(37f), r(25f), r(45f), r(37f), r(42f))
        cubicTo(r(43f), r(40f), r(47f), r(40f), r(52f), r(41f))
        lineTo(size.width, size.height)
        lineTo(0f, size.height)
        close()
    }
    drawPath(nearHill, Color(0xFF2B4038))
    listOf(Triple(12f, 12f, 0.9f), Triple(21f, 21f, 0.65f), Triple(45f, 27f, 0.7f)).forEach { (x, y, radius) ->
        drawCircle(Color(0xFFF2E6CA), radius = r(radius), center = o(x, y), alpha = 0.72f)
    }
}

private fun DrawScope.drawFirstSnow() {
    val s = size.width / 52f
    fun o(x: Float, y: Float) = Offset(x * s, y * s)
    fun r(v: Float) = v * s
    drawRect(Color(0xFFE5D2C1), size = size)
    val drop = Path().apply {
        moveTo(r(26f), r(9f))
        cubicTo(r(35f), r(20.5f), r(41f), r(28f), r(41f), r(34f))
        cubicTo(r(41f), r(42.3f), r(34.3f), r(49f), r(26f), r(49f))
        cubicTo(r(17.7f), r(49f), r(11f), r(42.3f), r(11f), r(34f))
        cubicTo(r(11f), r(28f), r(17f), r(20.5f), r(26f), r(9f))
        close()
    }
    drawPath(drop, Color(0xFFAD735C))
    val innerDrop = Path().apply {
        moveTo(r(26f), r(22f))
        cubicTo(r(30.5f), r(28f), r(34f), r(32.2f), r(34f), r(35.5f))
        cubicTo(r(34f), r(39.9f), r(30.4f), r(43.5f), r(26f), r(43.5f))
        cubicTo(r(21.6f), r(43.5f), r(18f), r(39.9f), r(18f), r(35.5f))
        cubicTo(r(18f), r(32.2f), r(21.5f), r(28f), r(26f), r(22f))
        close()
    }
    drawPath(innerDrop, Color(0xFFEBD9C9))
    drawCircle(Color(0xFFD6B184), radius = r(3.2f), center = o(26f, 38f))
}

private fun DrawScope.drawRoadHome() {
    val s = size.width / 52f
    fun o(x: Float, y: Float) = Offset(x * s, y * s)
    fun r(v: Float) = v * s
    drawRect(Color(0xFF4A4641), size = size)
    drawCircle(Color(0xFFDCCBAA), radius = r(10.5f), center = o(36f, 18f))
    drawCircle(Color(0xFF4A4641), radius = r(9.6f), center = o(40.5f, 15.5f))
    val hill = Path().apply {
        moveTo(0f, r(38f))
        cubicTo(r(11f), r(30f), r(22f), r(29f), r(32f), r(35f))
        cubicTo(r(40f), r(40f), r(46f), r(40f), r(52f), r(37f))
        lineTo(size.width, size.height)
        lineTo(0f, size.height)
        close()
    }
    drawPath(hill, Color(0xFF2E2A27))
    val wave = Path().apply {
        moveTo(r(8f), r(31f))
        cubicTo(r(15f), r(28f), r(21f), r(28f), r(27f), r(31f))
    }
    drawPath(wave, Color(0xFFD7C19F), alpha = 0.52f, style = Stroke(width = r(1f), cap = StrokeCap.Round))
    val wave2 = Path().apply {
        moveTo(r(34f), r(38f))
        cubicTo(r(39f), r(36f), r(44f), r(36f), r(49f), r(38f))
    }
    drawPath(wave2, Color(0xFFD7C19F), alpha = 0.52f, style = Stroke(width = r(1f), cap = StrokeCap.Round))
    drawCircle(Color(0xFFD9C6A9), radius = r(1f), center = o(17f, 17f))
    drawCircle(Color(0xFFD9C6A9), radius = r(0.7f), center = o(26f, 12f))
}
