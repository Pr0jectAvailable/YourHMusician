package com.yourhmusician.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yourhmusician.app.content.PracticeKind
import com.yourhmusician.app.ui.SessionSummary
import com.yourhmusician.app.ui.StudioViewModel
import com.yourhmusician.app.ui.components.AppIcon
import com.yourhmusician.app.ui.components.Pressable
import com.yourhmusician.app.ui.components.PrimaryButton
import com.yourhmusician.app.ui.components.RoundIconButton
import com.yourhmusician.app.ui.components.rememberEntryFraction
import com.yourhmusician.app.ui.formatPracticeDuration
import com.yourhmusician.app.ui.icons.AppIcons
import com.yourhmusician.app.ui.theme.YColors
import com.yourhmusician.app.ui.theme.YFonts

private data class ResultMetric(val label: String, val value: Int?, val color: Color)

@Composable
fun ResultScreen(vm: StudioViewModel, isLandscape: Boolean, modifier: Modifier = Modifier) {
    val summary = vm.result ?: return
    val onClose = vm::closeResultToHome
    val onRepeat = vm::repeatLastResult
    if (isLandscape) {
        BoxWithConstraints(modifier.resultPadding(true)) {
            val leftWidth = (maxWidth * 0.385f).coerceIn(280.dp, 340.dp)
            Column(Modifier.fillMaxSize()) {
                ResultTop(summary = summary, onClose = onClose, compact = true)
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    Column(Modifier.width(leftWidth).verticalScroll(rememberScrollState())) {
                        ResultHeading(summary = summary, compact = true)
                        ResultMeta(summary = summary, compact = true, modifier = Modifier.padding(top = 9.dp))
                        ResultActions(compact = true, alignStart = true, isSong = summary.isSong, onClose = onClose, onRepeat = onRepeat, modifier = Modifier.padding(top = 9.dp))
                    }
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                        ResultCard(summary = summary, compact = true)
                    }
                }
            }
        }
    } else {
        Column(modifier.resultPadding(false).verticalScroll(rememberScrollState())) {
            ResultTop(summary = summary, onClose = onClose, compact = false)
            ResultHeading(summary = summary, compact = false, modifier = Modifier.padding(top = 17.dp))
            ResultCard(summary = summary, compact = false, modifier = Modifier.padding(top = 15.dp))
            ResultMeta(summary = summary, compact = false, modifier = Modifier.padding(top = 12.dp))
            ResultActions(compact = false, alignStart = false, isSong = summary.isSong, onClose = onClose, onRepeat = onRepeat, modifier = Modifier.padding(top = 14.dp))
        }
    }
}

@Composable
private fun Modifier.resultPadding(isLandscape: Boolean): Modifier {
    val density = LocalDensity.current
    val statusTop = with(density) { WindowInsets.statusBars.getTop(this).toDp() }
    val navBottom = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
    val layoutDirection = androidx.compose.ui.platform.LocalLayoutDirection.current
    val navStart = with(density) { WindowInsets.navigationBars.getLeft(this, layoutDirection).toDp() }
    val navEnd = with(density) { WindowInsets.navigationBars.getRight(this, layoutDirection).toDp() }
    return if (isLandscape) {
        this.fillMaxSize().background(YColors.Bg).padding(
            top = statusTop + if (statusTop > 0.dp) 5.dp else 13.dp,
            start = 26.dp + navStart,
            end = 26.dp + navEnd,
            bottom = 6.dp + navBottom,
        )
    } else {
        this.fillMaxSize().background(YColors.Bg).padding(
            top = statusTop + 7.dp,
            start = 20.dp + navStart,
            end = 20.dp + navEnd,
            bottom = navBottom + 24.dp,
        )
    }
}

@Composable
private fun ResultTop(summary: SessionSummary, onClose: () -> Unit, compact: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth().height(if (compact) 38.dp else 42.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        RoundIconButton(icon = AppIcons.Close, contentDescription = "Закрыть", onClick = onClose, size = if (compact) 37.dp else 40.dp, iconSize = if (compact) 18.dp else 19.dp)
        Text(summary.topLabel, modifier = Modifier.padding(top = 1.dp), color = YColors.Ink2, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W800, fontSize = 9.5.sp, lineHeight = 13.sp, letterSpacing = 1.425.sp, maxLines = 1)
        Spacer(Modifier.size(if (compact) 37.dp else 40.dp))
    }
}

@Composable
private fun ResultHeading(summary: SessionSummary, compact: Boolean, modifier: Modifier = Modifier) {
    val accent = if (summary.record.completed) YColors.OliveDark else YColors.ClayDark
    Column(modifier) {
        Text(summary.eyebrow, color = accent, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W700, fontSize = if (compact) 9.3.sp else 10.2.sp, lineHeight = 15.sp, letterSpacing = 0.11.sp, maxLines = 1)
        Text(
            text = summary.heading,
            modifier = Modifier.padding(top = if (compact) 5.dp else 7.dp),
            color = YColors.Ink,
            fontFamily = YFonts.Literata,
            fontWeight = FontWeight.W400,
            fontSize = if (compact) 27.sp else 33.sp,
            lineHeight = if (compact) 31.sp else 37.sp,
            letterSpacing = if (compact) (-0.594).sp else (-0.726).sp,
            maxLines = if (compact) 2 else 3,
        )
        Text(
            text = summary.description,
            modifier = Modifier.padding(top = if (compact) 6.dp else 8.dp).widthIn(max = if (compact) 330.dp else 340.dp),
            color = YColors.Ink2,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W500,
            fontSize = if (compact) 10.8.sp else 12.sp,
            lineHeight = if (compact) 16.4.sp else 18.3.sp,
        )
    }
}

@Composable
private fun AccuracyRing(value: Int, compact: Boolean, label: String = "ВЕРНЫХ НОТ") {
    val progress = rememberEntryFraction(value.coerceIn(0, 100) / 100f, 620)
    val size: Dp = if (compact) 112.dp else 118.dp
    Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val s = this.size.width / 118f
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val radius = 49f * s
            val stroke = 8f * s
            drawCircle(color = Color(0xFFEDE3D6), radius = radius, center = center, style = Stroke(width = stroke))
            drawArc(
                color = YColors.Clay,
                startAngle = -90f,
                sweepAngle = 360f * progress,
                useCenter = false,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.Top) {
                Text("$value", color = YColors.Ink, fontFamily = YFonts.Literata, fontWeight = FontWeight.W500, fontSize = if (compact) 32.sp else 34.sp, lineHeight = if (compact) 32.sp else 34.sp, letterSpacing = if (compact) (-1.28).sp else (-1.36).sp, maxLines = 1)
                Text("%", modifier = Modifier.padding(top = if (compact) 2.dp else 3.dp, start = 1.dp), color = YColors.ClayDark, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W700, fontSize = 14.sp, lineHeight = 17.sp, maxLines = 1)
            }
            Text(label, modifier = Modifier.padding(top = 4.dp), color = YColors.Muted, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W700, fontSize = 7.8.sp, lineHeight = 11.sp, letterSpacing = 0.65.sp, maxLines = 1)
        }
    }
}

@Composable
private fun GuidedRing(completed: Boolean, compact: Boolean, invalidated: Boolean = false) {
    val progress = rememberEntryFraction(if (completed) 1f else 0.36f, 560)
    val size: Dp = if (compact) 112.dp else 118.dp
    Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val s = this.size.width / 118f
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val radius = 49f * s
            val stroke = 8f * s
            drawCircle(color = Color(0xFFEDE3D6), radius = radius, center = center, style = Stroke(width = stroke))
            drawArc(
                color = if (completed) YColors.Olive else YColors.Muted.copy(alpha = 0.55f),
                startAngle = -90f,
                sweepAngle = 360f * progress,
                useCenter = false,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AppIcon(if (completed) AppIcons.Check else AppIcons.Mic, contentDescription = null, modifier = Modifier.size(if (compact) 29.dp else 32.dp), tint = if (completed) YColors.OliveDark else YColors.Muted)
            Text(
                text = when {
                    invalidated -> "БЕЗ ЗАЧЁТА"
                    completed -> "БЕЗ ОЦЕНКИ"
                    else -> "ФРАГМЕНТ"
                },
                modifier = Modifier.padding(top = 6.dp),
                color = YColors.Muted,
                fontFamily = YFonts.Manrope,
                fontWeight = FontWeight.W700,
                fontSize = 7.8.sp,
                lineHeight = 11.sp,
                letterSpacing = 0.65.sp,
                maxLines = 1,
            )
        }
    }
}

private fun metricsFor(summary: SessionSummary): List<ResultMetric> {
    val s = summary.stats
    return if (s.totalExpected > 0) listOf(
        ResultMetric("Ритм", s.rhythmPercent, YColors.Clay),
        ResultMetric("Ровность", s.evennessPercent, Color(0xFF6C826C)),
        ResultMetric("Распознано", s.coveragePercent, Color(0xFFA5937C)),
    ) else listOf(
        ResultMetric("Верных нот", null, YColors.Track),
        ResultMetric("Ритм", null, YColors.Track),
        ResultMetric("Ровность", null, YColors.Track),
    )
}

@Composable
private fun ResultCard(summary: SessionSummary, compact: Boolean, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(24.dp)
    // A scrubbed Practice attempt is uncredited, but its honestly assessed segment is still shown.
    val pickingScored = summary.stats.totalExpected > 0
    val metrics = metricsFor(summary)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(6.dp, shape, ambientColor = Color(0x40583A24), spotColor = Color(0x40583A24))
            .background(YColors.Surface, shape)
            .border(1.dp, YColors.Line, shape)
            .padding(start = if (compact) 17.dp else 18.dp, end = if (compact) 17.dp else 18.dp, top = if (compact) 14.dp else 18.dp, bottom = if (compact) 12.dp else 15.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (compact) 14.dp else 16.dp)) {
            if (pickingScored) AccuracyRing(summary.stats.accuracyPercent, compact, if (summary.kind == PracticeKind.Picking) "ВЕРНЫХ НОТ" else "ВЕРНЫХ УДАРОВ") else GuidedRing(completed = summary.record.completed, compact = compact, invalidated = summary.uncreditedBySeek)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(if (compact) 9.dp else 10.dp)) {
                if (pickingScored) {
                    metrics.forEach { metric ->
                        val progress = rememberEntryFraction((metric.value ?: 0) / 100f, 540)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(metric.label, color = YColors.Ink2, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W600, fontSize = 10.5.sp, lineHeight = 14.sp, letterSpacing = 0.0525.sp, maxLines = 1)
                                Text(metric.value?.let { "$it%" } ?: "—", color = YColors.Ink, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W800, fontSize = 10.5.sp, lineHeight = 14.sp, maxLines = 1)
                            }
                            Box(Modifier.fillMaxWidth().height(4.dp).background(YColors.Track, RoundedCornerShape(10.dp))) {
                                Box(Modifier.fillMaxHeight().fillMaxWidth(progress).background(metric.color, RoundedCornerShape(10.dp)))
                            }
                        }
                    }
                } else {
                    GuidedFacts(summary)
                }
            }
        }

        Row(
            modifier = Modifier
                .padding(top = if (compact) 11.dp else 15.dp)
                .fillMaxWidth()
                .drawBehind { drawLine(Color(0x162D2319), Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = 1.dp.toPx()) }
                .padding(top = if (compact) 10.dp else 13.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.size(28.dp).background(YColors.OliveSoft, RoundedCornerShape(9.dp)), contentAlignment = Alignment.Center) {
                AppIcon(AppIcons.Leaf, contentDescription = null, modifier = Modifier.size(15.dp), tint = YColors.OliveDark)
            }
            Column(Modifier.weight(1f)) {
                Text(if (summary.uncreditedBySeek) "Как получить зачёт" else if (summary.kind == PracticeKind.Picking) "Что улучшить дальше" else if (summary.stats.totalExpected > 0) "Что улучшить в ударах" else "Как заниматься дальше", color = YColors.Ink, fontFamily = YFonts.Literata, fontWeight = FontWeight.W600, fontSize = 15.sp, lineHeight = 18.sp, letterSpacing = (-0.12).sp, maxLines = 2)
                Text(
                    text = buildAnnotatedString {
                        val split = summary.advice.indexOf(". ")
                        if (split > 0) {
                            withStyle(SpanStyle(color = YColors.ClayDark, fontWeight = FontWeight.W700)) {
                                append(summary.advice.substring(0, split + 1))
                            }
                            append(" ")
                            append(summary.advice.substring(split + 2))
                        } else {
                            append(summary.advice)
                        }
                    },
                    modifier = Modifier.padding(top = 3.dp),
                    color = YColors.Ink2,
                    fontFamily = YFonts.Manrope,
                    fontWeight = FontWeight.W500,
                    fontSize = if (compact) 10.3.sp else 10.8.sp,
                    lineHeight = if (compact) 15.1.sp else 15.8.sp,
                )
            }
        }
    }
}

@Composable
private fun GuidedFacts(summary: SessionSummary) {
    val rows = listOf(
        "Длительность" to formatPracticeDuration(summary.record.durationMs),
        "Темп" to "${summary.record.bpm} BPM",
        "Микрофон" to if (summary.uncreditedBySeek) "без оценки" else "не оценивал звук",
    )
    rows.forEach { (label, value) ->
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(label.uppercase(), color = YColors.Muted, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W800, fontSize = 7.8.sp, lineHeight = 10.sp, letterSpacing = 0.7.sp, maxLines = 1)
            Text(value, color = YColors.Ink, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W700, fontSize = 11.2.sp, lineHeight = 15.sp, maxLines = 1)
        }
    }
}

@Composable
private fun ResultMeta(summary: SessionSummary, compact: Boolean, modifier: Modifier = Modifier) {
    val duration = formatPracticeDuration(summary.record.durationMs)
    val text = buildAnnotatedString {
        if (!summary.persisted) {
            append("Попытка не записана в историю")
        } else {
            withStyle(SpanStyle(color = YColors.Ink2, fontWeight = FontWeight.W700)) { append(duration) }
            append(" практики")
            if (summary.streakDays > 0) append(" · серия ${summary.streakDays} дн.")
            if (!summary.record.completed) append(" · без засчитывания завершения")
        }
    }
    Row(modifier.padding(horizontal = 3.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        AppIcon(AppIcons.Clock, contentDescription = null, modifier = Modifier.size(15.dp), tint = YColors.OliveDark)
        Text(text, color = YColors.Muted, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W600, fontSize = 10.5.sp, lineHeight = 15.sp, maxLines = 2)
    }
}

@Composable
private fun ResultActions(compact: Boolean, alignStart: Boolean, isSong: Boolean, onClose: () -> Unit, onRepeat: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = if (alignStart) Alignment.Start else Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 8.dp),
    ) {
        PrimaryButton(
            text = "Продолжить обучение",
            onClick = onClose,
            modifier = if (compact) Modifier.width(272.dp) else Modifier.fillMaxWidth(),
            height = if (compact) 45.dp else 51.dp,
            fontSize = if (compact) 13 else 14,
        )
        Pressable(onClick = onRepeat, modifier = Modifier.padding(horizontal = if (compact) 4.dp else 0.dp), shape = RoundedCornerShape(100.dp), pressScale = 0.96f, description = if (isSong) "Повторить песню" else "Повторить занятие") {
            Row(
                modifier = Modifier.padding(horizontal = if (compact) 9.dp else 12.dp, vertical = if (compact) 4.dp else 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                AppIcon(AppIcons.Repeat, contentDescription = null, modifier = Modifier.size(15.dp), tint = YColors.Ink2)
                Text(if (isSong) "Повторить песню" else "Повторить занятие", color = YColors.Ink2, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W700, fontSize = if (compact) 11.sp else 11.5.sp, lineHeight = 15.sp, maxLines = 1)
            }
        }
    }
}
