package com.yourhmusician.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.yourhmusician.app.content.ChordSpec
import com.yourhmusician.app.ui.theme.YFonts

private val fretGrid = Color(0xFFD8CBBE)
private val nutColor = Color(0xFF46382F)
private val markerColor = Color(0xFF827266)
private val fingerDot = Color(0xFFB06C50)
private val fingerText = Color(0xFFFFF8ED)

/**
 * Six-string chord diagram. Coordinates follow the SVG geometry of the reference design.
 */
@Composable
fun ChordDiagram(
    chord: ChordSpec,
    modifier: Modifier = Modifier,
    showFingerings: Boolean = true,
) {
    val measurer = rememberTextMeasurer()
    Canvas(modifier) {
        val s = size.height / 118f
        val ox = (size.width - 118f * s) / 2f
        fun x(v: Float) = ox + v * s
        fun y(v: Float) = v * s
        val xs = listOf(17f, 33f, 49f, 65f, 81f, 97f)
        val nutY = 25f
        val gap = 19f

        for (i in 1..4) {
            val yy = y(nutY + i * gap)
            drawLine(fretGrid, Offset(x(xs.first()), yy), Offset(x(xs.last()), yy), strokeWidth = 1f * s, cap = StrokeCap.Butt)
        }
        xs.forEach { xx ->
            drawLine(fretGrid, Offset(x(xx), y(nutY)), Offset(x(xx), y(nutY + 4 * gap)), strokeWidth = 1f * s, cap = StrokeCap.Butt)
        }
        drawLine(nutColor, Offset(x(xs.first()), y(nutY)), Offset(x(xs.last()), y(nutY)), strokeWidth = 3f * s, cap = StrokeCap.Round)

        xs.forEachIndexed { i, xx ->
            if (i in chord.open) {
                drawCircle(
                    color = markerColor,
                    radius = 4f * s,
                    center = Offset(x(xx), y(11f)),
                    style = Stroke(width = 1.3f * s),
                )
            }
            if (i in chord.muted) {
                drawLine(markerColor, Offset(x(xx - 3.2f), y(7.8f)), Offset(x(xx + 3.2f), y(14.2f)), strokeWidth = 1.3f * s, cap = StrokeCap.Round)
                drawLine(markerColor, Offset(x(xx + 3.2f), y(7.8f)), Offset(x(xx - 3.2f), y(14.2f)), strokeWidth = 1.3f * s, cap = StrokeCap.Round)
            }
            val fret = chord.frets[i]
            if (fret > 0) {
                val cy = nutY + (fret - 0.5f) * gap
                drawCircle(fingerDot, radius = 7f * s, center = Offset(x(xx), y(cy)))
                if (showFingerings) {
                    val finger = chord.fingers[i].toString()
                    val layout = measurer.measure(
                        text = finger,
                        style = TextStyle(
                            fontFamily = YFonts.Manrope,
                            fontWeight = FontWeight.W800,
                            fontSize = 9.sp,
                            color = fingerText,
                        ),
                    )
                    val baseline = y(cy + 3.05f)
                    drawText(
                        textLayoutResult = layout,
                        topLeft = Offset(x(xx) - layout.size.width / 2f, baseline - layout.firstBaseline),
                    )
                }
            }
        }
    }
}
