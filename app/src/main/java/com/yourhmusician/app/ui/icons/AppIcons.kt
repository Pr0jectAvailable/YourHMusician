package com.yourhmusician.app.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Hand-drawn line icons from the Quiet Studio prototype. They are local vectors so the
 * interface keeps its quiet, consistent stroke language without an icon dependency.
 */
object AppIcons {
    val Home: ImageVector by lazy { icon("home") { line("M3.7 10.8 12 3.9l8.3 6.9"); line("M5.6 9.4v9.3a1.3 1.3 0 0 0 1.3 1.3h3.3v-5.4h3.6V20h3.3a1.3 1.3 0 0 0 1.3-1.3V9.4") } }
    val Note: ImageVector by lazy { icon("note") { line("M9.2 17.4V5.8l10-2.1v11.7"); line(circle(6.5f, 17.7f, 2.8f)); line(circle(16.4f, 15.6f, 2.8f)) } }
    val Chart: ImageVector by lazy { icon("chart") { line("M5 20V11.2"); line("M12 20V4.8"); line("M19 20v-6.3"); line("M3.5 20h17") } }
    val Tune: ImageVector by lazy { icon("tune") { line(circle(12f, 12f, 8.3f)); line("m12 12 4.2-4.2"); line("M12 3.7v1.4M20.3 12h-1.4M12 20.3v-1.4M3.7 12h1.4", 1.7f); solid(circle(12f, 12f, 1.4f)) } }
    val ArrowRight: ImageVector by lazy { icon("arrow_right") { line("M4.5 12h15"); line("m13.3 5.8 6.2 6.2-6.2 6.2") } }
    val ChevronLeft: ImageVector by lazy { icon("chevron_left") { line("m14.5 5.3-6.7 6.7 6.7 6.7") } }
    // The triangle is optically centred inside the 24-unit viewport so it lines up
    // with the symmetric pause glyph when the icon changes.
    val Play: ImageVector by lazy { icon("play") { solid("M5.75 4.9c0-.8.9-1.3 1.6-.9l10.2 6.4c.7.4.7 1.5 0 1.9l-10.2 6.4c-.7.4-1.6-.1-1.6-.9V4.9Z") } }
    val Sort: ImageVector by lazy { icon("sort") { line("M8 19V5"); line("M4.5 8.5 8 5l3.5 3.5"); line("M16 5v14"); line("M12.5 15.5 16 19l3.5-3.5") } }
    val Pause: ImageVector by lazy { icon("pause") { line("M8.35 6.2v11.6", 3.7f); line("M15.65 6.2v11.6", 3.7f) } }
    val Search: ImageVector by lazy { icon("search") { line(circle(10.7f, 10.7f, 6.5f)); line("m15.6 15.6 4.7 4.7") } }
    val Clock: ImageVector by lazy { icon("clock") { line(circle(12f, 12f, 8.5f)); line("M12 7.2v5.1l3.2 1.9") } }
    val Mic: ImageVector by lazy { icon("mic") { line("M8.7 6.6a3.3 3.3 0 0 1 6.6 0v4.6a3.3 3.3 0 0 1-6.6 0Z"); line("M5.7 11.3v.7a6.3 6.3 0 0 0 12.6 0v-.7"); line("M12 18.4v2.4"); line("M8.8 20.8h6.4") } }
    val Check: ImageVector by lazy { icon("check") { line("m5 12.7 4.4 4.4L19.2 7") } }
    val Close: ImageVector by lazy { icon("close") { line("m6 6 12 12M18 6 6 18") } }
    val Leaf: ImageVector by lazy { icon("leaf") { line("M19.5 4.5C11.2 4.4 5.2 8 5 14.2c0 2.1 1 4.1 2.9 5.2 4.9 2.5 10.9-1.5 11.6-14.9Z"); line("M5.3 19.2c2.6-4.8 6.2-7.7 10.7-10.2") } }
    val Trend: ImageVector by lazy { icon("trend") { line("M4 15.8 9.3 10l4 3.2L20 5.6"); line("M15.2 5.6H20v4.8") } }
    val Repeat: ImageVector by lazy { icon("repeat") { line("M19.5 9.2A8 8 0 0 0 6 6.4L4.2 8.2"); line("M4.2 4.5v3.7h3.7"); line("M4.5 14.8A8 8 0 0 0 18 17.6l1.8-1.8"); line("M19.8 19.5v-3.7h-3.7") } }
    val Metronome: ImageVector by lazy { icon("metronome") { line("M9.2 3.7h5.6l4.1 16.6H5.1L9.2 3.7Z"); line("M8 14.8h8"); line("m12 15.6 4.8-8.1"); solid(circle(16.8f, 7.5f, 1.15f)) } }
    val Lessons: ImageVector by lazy { icon("lessons") { line(roundedRect(4.5f, 4f, 15f, 16f, 3f)); line("M8.5 9h7M8.5 13h7M8.5 17h4") } }
    val Bell: ImageVector by lazy { icon("bell") { line("M6 9.3a6 6 0 0 1 12 0c0 4.8 2 5.9 2 5.9H4s2-1.1 2-5.9Z"); line("M10 19a2.1 2.1 0 0 0 4 0") } }
    val Rotate: ImageVector by lazy { icon("rotate") { line("M4.4 12a7.6 7.6 0 0 1 13-5.3l2 1.9"); line("M19.8 4.4v4.5h-4.5"); line("M19.6 12a7.6 7.6 0 0 1-13 5.3l-2-1.9"); line("M4.2 19.6v-4.5h4.5") } }
    val Info: ImageVector by lazy { icon("info") { line(circle(12f, 12f, 8.5f)); line("M12 11v5.2"); line("M12 7.6v.25") } }

    private fun icon(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply(block).build()

    private fun ImageVector.Builder.line(pathData: String, width: Float = 1.8f) {
        addPath(
            pathData = addPathNodes(pathData),
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }

    private fun ImageVector.Builder.solid(pathData: String) {
        addPath(
            pathData = addPathNodes(pathData),
            fill = SolidColor(Color.Black),
            stroke = null,
        )
    }

    private fun circle(cx: Float, cy: Float, r: Float): String =
        "M${cx - r},${cy} a${r},${r} 0 1,0 ${2 * r},0 a${r},${r} 0 1,0 ${-2 * r},0 Z"

    private fun roundedRect(x: Float, y: Float, w: Float, h: Float, r: Float): String =
        "M${x + r},${y} H${x + w - r} A${r},${r} 0 0 1 ${x + w},${y + r} " +
            "V${y + h - r} A${r},${r} 0 0 1 ${x + w - r},${y + h} H${x + r} " +
            "A${r},${r} 0 0 1 ${x},${y + h - r} V${y + r} A${r},${r} 0 0 1 ${x + r},${y} Z"
}
