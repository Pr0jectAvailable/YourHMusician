package com.yourhmusician.app.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.yourhmusician.app.ui.theme.YColors
import com.yourhmusician.app.ui.theme.YFonts

private val GaugeEasing = CubicBezierEasing(0.2f, 0.8f, 0.3f, 1f)

@Composable
fun TunerGauge(
    cents: Int,
    modifier: Modifier = Modifier,
) {
    val measurer = rememberTextMeasurer()
    val needle by animateFloatAsState(
        targetValue = cents.toFloat(),
        animationSpec = tween(durationMillis = 300, easing = GaugeEasing),
        label = "tunerNeedle",
    )
    Canvas(modifier) {
        val u = size.width / 250f
        val cx = 126f
        val half = 108f
        val base = 29f
        fun px(x: Float) = x * u
        fun py(y: Float) = y * u

        drawRoundRect(
            color = YColors.Olive,
            alpha = 0.15f,
            topLeft = Offset(px(cx - half * 9f / 50f), py(13f)),
            size = Size(px(half * 18f / 50f), py(20f)),
            cornerRadius = CornerRadius(px(6f), px(6f)),
        )
        drawLine(
            color = YColors.Olive,
            alpha = 0.82f,
            start = Offset(px(cx - 8f), py(base)),
            end = Offset(px(cx + 8f), py(base)),
            strokeWidth = px(2f),
            cap = StrokeCap.Round,
        )
        for (c in -50..50 step 5) {
            if (c == 0) continue
            val x = cx + c / 50f * half
            val major = c % 25 == 0
            val mid = c % 10 == 0
            val h = if (major) 11.5f else if (mid) 8.5f else 5.5f
            drawLine(
                color = YColors.Ink.copy(alpha = if (major) 0.42f else 0.20f),
                start = Offset(px(x), py(base)),
                end = Offset(px(x), py(base - h)),
                strokeWidth = px(if (major) 1.4f else 1.05f),
                cap = StrokeCap.Round,
            )
        }
        val labels = listOf(-50 to "−50", -25 to "−25", 0 to "0", 25 to "+25", 50 to "+50")
        labels.forEach { (c, label) ->
            val layout = measurer.measure(
                text = label,
                style = TextStyle(
                    fontFamily = YFonts.Manrope,
                    fontWeight = FontWeight.W700,
                    fontSize = 8.sp,
                    color = if (c == 0) YColors.OliveDark else YColors.Muted,
                ),
            )
            val x = px(cx + c / 50f * half)
            val baseline = py(51f)
            drawText(
                textLayoutResult = layout,
                topLeft = Offset(x - layout.size.width / 2f, baseline - layout.firstBaseline),
            )
        }

        val nx = px(cx + needle / 50f * half)
        val triangle = Path().apply {
            moveTo(nx, py(12f))
            lineTo(nx + px(5.1f), py(3f))
            lineTo(nx - px(5.1f), py(3f))
            close()
        }
        drawPath(triangle, YColors.ClayDark)
        drawLine(
            color = YColors.ClayDark,
            start = Offset(nx, py(12f)),
            end = Offset(nx, py(37f)),
            strokeWidth = px(2f),
            cap = StrokeCap.Round,
        )
    }
}
