package com.yourhmusician.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yourhmusician.app.content.ChordSpec
import com.yourhmusician.app.content.StudioContent
import com.yourhmusician.app.ui.PracticeMode
import com.yourhmusician.app.ui.components.AppIcon
import com.yourhmusician.app.ui.components.ChordDiagram
import com.yourhmusician.app.ui.components.DiagramToken
import com.yourhmusician.app.ui.components.PickingDiagram
import com.yourhmusician.app.ui.components.PickingMode
import com.yourhmusician.app.ui.components.Pressable
import com.yourhmusician.app.ui.components.PulsingDot
import com.yourhmusician.app.ui.icons.AppIcons
import com.yourhmusician.app.ui.theme.YColors
import com.yourhmusician.app.ui.theme.YFonts

enum class FeedbackTone { Positive, Neutral, Attention }

@Composable
fun FocusButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    compact: Boolean,
    iconRotationZ: Float = 0f,
) {
    Pressable(
        onClick = onClick,
        modifier = Modifier
            .size(if (compact) 30.dp else 34.dp)
            .background(YColors.Surface, CircleShape)
            .border(1.dp, YColors.Line, CircleShape),
        shape = CircleShape,
        pressScale = 0.93f,
        description = contentDescription,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            AppIcon(
                icon = icon,
                contentDescription = null,
                modifier = Modifier
                    .size(if (compact) 16.dp else 17.dp)
                    .graphicsLayer { rotationZ = iconRotationZ },
                tint = YColors.Ink2,
            )
        }
    }
}

@Composable
fun FocusTopBar(
    compact: Boolean,
    backDescription: String,
    doneDescription: String,
    onBack: () -> Unit,
    onRestart: () -> Unit,
    onDone: () -> Unit,
    meta: @Composable () -> Unit,
) {
    var restartTurns by remember { mutableIntStateOf(0) }
    val restartRotation by animateFloatAsState(
        targetValue = restartTurns * 360f,
        animationSpec = tween(420, easing = FastOutSlowInEasing),
        label = "restartRotation",
    )
    val buttonSize = if (compact) 30.dp else 34.dp
    val buttonGap = if (compact) 6.dp else 8.dp
    // The centre slot is symmetric and leaves clearance for both left buttons. The wider left
    // cluster therefore never overlaps the title, even for long names or large font scales.
    val centreClearance = buttonSize * 2 + buttonGap + if (compact) 8.dp else 10.dp
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (compact) 32.dp else 34.dp),
    ) {
        Row(
            modifier = Modifier.align(Alignment.CenterStart),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(buttonGap),
        ) {
            FocusButton(AppIcons.ChevronLeft, backDescription, onBack, compact)
            FocusButton(
                icon = AppIcons.Repeat,
                contentDescription = "Начать с начала",
                onClick = {
                    restartTurns += 1
                    onRestart()
                },
                compact = compact,
                iconRotationZ = restartRotation,
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .padding(start = centreClearance, end = centreClearance),
            contentAlignment = Alignment.Center,
        ) { meta() }
        Box(modifier = Modifier.align(Alignment.CenterEnd), contentAlignment = Alignment.Center) {
            FocusButton(AppIcons.Check, doneDescription, onDone, compact)
        }
    }
}

@Composable
fun TrainingMeta(compact: Boolean, lessonNumber: String?) {
    val fontSize = if (compact) 8.2.sp else 9.sp
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)) {
        Text(
            text = "ТРЕНИРОВКА",
            color = YColors.Ink2,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W800,
            fontSize = fontSize,
            lineHeight = 12.sp,
            letterSpacing = if (compact) 0.9.sp else 1.2.sp,
            maxLines = 1,
        )
        Box(Modifier.size(3.dp).background(YColors.Clay, CircleShape))
        Text(
            text = "ЗАНЯТИЕ ${lessonNumber.orEmpty()}",
            color = YColors.Ink2,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W800,
            fontSize = fontSize,
            lineHeight = 12.sp,
            letterSpacing = if (compact) 0.9.sp else 1.2.sp,
            maxLines = 1,
        )
    }
}

/**
 * Single-line title that stays still when it fits and slowly travels only when its constrained
 * slot is too narrow. Clipping is handled by basicMarquee inside the given bounds only.
 */
@Composable
private fun TickerText(
    text: String,
    color: Color,
    fontSize: androidx.compose.ui.unit.TextUnit,
    lineHeight: androidx.compose.ui.unit.TextUnit,
    letterSpacing: androidx.compose.ui.unit.TextUnit,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier = modifier.basicMarquee(
            iterations = Int.MAX_VALUE,
            initialDelayMillis = 1_200,
            repeatDelayMillis = 1_500,
            velocity = 24.dp,
        ),
        color = color,
        fontFamily = YFonts.Manrope,
        fontWeight = FontWeight.W800,
        fontSize = fontSize,
        lineHeight = lineHeight,
        letterSpacing = letterSpacing,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
    )
}

@Composable
fun SongMeta(compact: Boolean, title: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        TickerText(
            text = title,
            modifier = Modifier.fillMaxWidth(),
            color = YColors.Ink,
            fontSize = if (compact) 10.5.sp else 11.5.sp,
            lineHeight = if (compact) 14.sp else 15.sp,
            letterSpacing = (-0.09).sp,
        )
        Text(
            text = "Учебная аранжировка",
            color = YColors.Muted,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W600,
            fontSize = if (compact) 8.2.sp else 9.sp,
            lineHeight = if (compact) 10.sp else 12.sp,
            letterSpacing = 0.04.sp,
            maxLines = 1,
        )
    }
}

@Composable
fun SongRoad(
    compact: Boolean,
    progression: List<String>,
    currentIndex: Int,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = if (compact) 4.dp else 9.dp)
            .height(if (compact) 24.dp else 31.dp),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val shape = RoundedCornerShape(if (compact) 8.dp else 10.dp)
        progression.forEachIndexed { index, chord ->
            val current = index == currentIndex
            val passed = index < currentIndex
            val background by animateColorAsState(
                targetValue = when {
                    current -> YColors.ClayDark
                    passed -> YColors.OliveSoft
                    else -> YColors.Surface
                },
                animationSpec = tween(190, easing = FastOutSlowInEasing),
                label = "roadBackground",
            )
            val borderColor by animateColorAsState(
                targetValue = when {
                    current -> YColors.ClayDark
                    passed -> Color(0x33405644)
                    else -> YColors.Line
                },
                animationSpec = tween(190, easing = FastOutSlowInEasing),
                label = "roadBorder",
            )
            val textColor by animateColorAsState(
                targetValue = when {
                    current -> YColors.Cream
                    passed -> YColors.OliveDark
                    else -> YColors.Ink2
                },
                animationSpec = tween(190, easing = FastOutSlowInEasing),
                label = "roadText",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .then(if (current) Modifier.offset(y = (-1).dp) else Modifier)
                    .then(
                        if (current) {
                            Modifier.shadow(4.dp, shape, ambientColor = Color(0x55693922), spotColor = Color(0x55693922))
                        } else Modifier,
                    )
                    .background(background, shape)
                    .border(1.dp, borderColor, shape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = chord,
                    color = textColor,
                    fontFamily = YFonts.Manrope,
                    fontWeight = FontWeight.W800,
                    fontSize = if (compact) 9.2.sp else 10.8.sp,
                    lineHeight = 14.sp,
                    letterSpacing = 0.12.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun FocusChordGroup(chord: ChordSpec, compact: Boolean, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.padding(start = if (compact) 2.dp else 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(Modifier.size(if (compact) 5.dp else 5.5.dp).background(YColors.Clay, CircleShape))
                Text(
                    text = "СЕЙЧАС",
                    color = YColors.ClayDark,
                    fontFamily = YFonts.Manrope,
                    fontWeight = FontWeight.W800,
                    fontSize = if (compact) 9.sp else 9.5.sp,
                    lineHeight = 12.sp,
                    letterSpacing = if (compact) 1.35.sp else 1.425.sp,
                    maxLines = 1,
                )
            }
            Text(
                text = chord.name,
                modifier = Modifier
                    .padding(top = if (compact) 1.dp else 2.dp)
                    .offset(x = if (compact) (-1).dp else (-1.5).dp),
                color = YColors.Ink,
                fontFamily = YFonts.LiterataChord,
                fontWeight = FontWeight.W500,
                fontSize = if (compact) 58.sp else 66.sp,
                lineHeight = if (compact) 57.sp else 65.sp,
                letterSpacing = if (compact) (-2.9).sp else (-3.3).sp,
                maxLines = 1,
            )
            Text(
                text = chord.ru,
                modifier = Modifier.padding(top = if (compact) 2.dp else 4.dp),
                color = YColors.Muted,
                fontFamily = YFonts.Manrope,
                fontWeight = FontWeight.W600,
                fontSize = if (compact) 11.sp else 12.sp,
                lineHeight = if (compact) 14.sp else 16.sp,
                letterSpacing = if (compact) 0.132.sp else 0.144.sp,
                maxLines = 1,
            )
        }
        ChordDiagram(
            chord = chord,
            modifier = if (compact) {
                Modifier
                    .padding(end = 2.dp)
                    .size(width = 124.dp, height = 118.dp)
            } else {
                Modifier.size(width = 154.dp, height = 144.dp)
            },
        )
    }
}

/**
 * Reserves a stable slot for the next-shape announcement so the chord card does not jump
 * when the hint fades in or out.
 */
@Composable
private fun UpcomingChordSlot(chord: ChordSpec?, compact: Boolean, modifier: Modifier = Modifier) {
    val slotHeight = if (compact) 44.dp else 52.dp
    Box(
        modifier = modifier.fillMaxWidth().height(slotHeight),
        contentAlignment = Alignment.CenterStart,
    ) {
        AnimatedContent(
            targetState = chord,
            modifier = Modifier.fillMaxWidth().height(slotHeight),
            contentAlignment = Alignment.CenterStart,
            transitionSpec = {
                fadeIn(tween(190, easing = FastOutSlowInEasing)) togetherWith
                    fadeOut(tween(110, easing = FastOutSlowInEasing))
            },
            label = "upcomingChordHint",
        ) { upcoming ->
            if (upcoming != null) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                    UpcomingChordHint(upcoming, compact)
                }
            }
        }
    }
}

@Composable
private fun UpcomingChordHint(chord: ChordSpec, compact: Boolean) {
    val shape = RoundedCornerShape(100.dp)
    val badge = if (compact) 22.dp else 26.dp
    val diagram = if (compact) 36.dp else 44.dp
    Row(
        modifier = Modifier
            .height(if (compact) 44.dp else 52.dp)
            .background(YColors.Sand, shape)
            .border(1.dp, Color(0x26AE6A4E), shape)
            .padding(start = if (compact) 7.dp else 8.dp, end = if (compact) 4.dp else 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(badge).background(YColors.Surface, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(
                icon = AppIcons.ArrowRight,
                contentDescription = null,
                modifier = Modifier.size(if (compact) 13.dp else 15.dp),
                tint = YColors.ClayDark,
            )
        }
        Spacer(Modifier.width(if (compact) 6.dp else 8.dp))
        Column(verticalArrangement = Arrangement.Center) {
            Text(
                text = "ДАЛЕЕ",
                color = YColors.ClayDark,
                fontFamily = YFonts.Manrope,
                fontWeight = FontWeight.W800,
                fontSize = if (compact) 7.4.sp else 8.1.sp,
                lineHeight = if (compact) 9.sp else 10.sp,
                letterSpacing = if (compact) 0.95.sp else 1.05.sp,
                maxLines = 1,
            )
            Text(
                text = chord.name,
                color = YColors.Ink,
                fontFamily = YFonts.LiterataChord,
                fontWeight = FontWeight.W500,
                fontSize = if (compact) 21.sp else 24.sp,
                lineHeight = if (compact) 22.sp else 25.sp,
                letterSpacing = (-0.3).sp,
                maxLines = 1,
            )
        }
        Spacer(Modifier.width(if (compact) 8.dp else 11.dp))
        ChordDiagram(
            chord = chord,
            modifier = Modifier.size(diagram),
            showFingerings = false,
        )
    }
}

@Composable
fun FocusPatternHeader(compact: Boolean, song: Boolean, title: String, guided: Boolean) {
    val topPadding = if (compact) (if (song) 6.dp else 7.dp) else 10.dp
    val content: @Composable () -> Unit = {
        if (compact) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                PatternTitle(compact = true, title = title)
                if (guided) StrumKey(compact = true) else FingerLegend(compact = true)
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PatternTitle(compact = false, title = title)
                if (guided) StrumKey(compact = false) else FingerLegend(compact = false)
            }
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                drawLine(Color(0x162D2319), Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
            }
            .padding(start = if (compact) 4.dp else 5.dp, end = if (compact) 4.dp else 5.dp, top = topPadding),
    ) { content() }
}

@Composable
private fun PatternTitle(compact: Boolean, title: String) {
    Text(
        text = title,
        color = YColors.Ink2,
        fontFamily = YFonts.Manrope,
        fontWeight = FontWeight.W700,
        fontSize = if (compact) 10.2.sp else 12.sp,
        lineHeight = if (compact) 15.sp else 16.sp,
        letterSpacing = if (compact) 0.04.sp else 0.06.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun FingerLegend(compact: Boolean) {
    val items = listOf("p" to "большой", "i" to "указательный", "m" to "средний", "a" to "безымянный")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 7.dp),
    ) {
        items.forEach { (finger, label) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Box(
                    modifier = Modifier
                        .size(if (compact) 15.5.dp else 18.dp)
                        .background(YColors.ClaySoft, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = finger,
                        color = YColors.ClayDark,
                        fontFamily = YFonts.Manrope,
                        fontWeight = FontWeight.W800,
                        fontSize = if (compact) 8.2.sp else 9.5.sp,
                        lineHeight = if (compact) 10.sp else 11.sp,
                        maxLines = 1,
                    )
                }
                Text(
                    text = label,
                    color = YColors.Muted,
                    fontFamily = YFonts.Manrope,
                    fontWeight = FontWeight.W600,
                    fontSize = if (compact) 8.1.sp else 9.4.sp,
                    lineHeight = if (compact) 11.sp else 12.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun StrumKey(compact: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 11.dp),
    ) {
        Text(
            text = "↓ вниз   ↑ вверх",
            color = YColors.Muted,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W600,
            fontSize = if (compact) 9.2.sp else 10.sp,
            lineHeight = 13.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun AnimatedChordGroup(chord: ChordSpec, compact: Boolean, modifier: Modifier = Modifier) {
    Crossfade(
        targetState = chord.name,
        modifier = modifier,
        animationSpec = tween(180, easing = FastOutSlowInEasing),
        label = "chordChange",
    ) { name ->
        FocusChordGroup(
            chord = StudioContent.chords[name] ?: chord,
            compact = compact,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Compact side caption used only in landscape, where it sits beside instead of above the diagram. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LandscapePatternInfo(
    title: String,
    guided: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        PatternTitle(compact = true, title = title)
        if (guided) {
            StrumKey(compact = true)
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                listOf("p" to "большой", "i" to "указательный", "m" to "средний", "a" to "безымянный").forEach { (finger, label) ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        Box(
                            modifier = Modifier
                                .size(15.5.dp)
                                .background(YColors.ClaySoft, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = finger,
                                color = YColors.ClayDark,
                                fontFamily = YFonts.Manrope,
                                fontWeight = FontWeight.W800,
                                fontSize = 8.2.sp,
                                lineHeight = 10.sp,
                                maxLines = 1,
                            )
                        }
                        Text(
                            text = label,
                            color = YColors.Muted,
                            fontFamily = YFonts.Manrope,
                            fontWeight = FontWeight.W600,
                            fontSize = 8.1.sp,
                            lineHeight = 11.sp,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FocusSheet(
    chord: ChordSpec,
    tokens: List<DiagramToken>,
    currentBeat: Float,
    patternTitle: String,
    guided: Boolean,
    compact: Boolean,
    modifier: Modifier = Modifier,
    upcomingChord: ChordSpec? = null,
    pickingScale: Float? = null,
    song: Boolean = false,
    grades: List<com.yourhmusician.app.audio.PluckGrade?> = emptyList(),
    transitions: List<com.yourhmusician.app.content.ChordTransition> = emptyList(),
    zoom: Float = 1f,
    totalBeats: Float = 1f,
    scrubbingEnabled: Boolean = false,
    onZoomChange: (Float) -> Unit = {},
    onScrubPreview: (Float) -> Unit = {},
    onScrubCommit: () -> Unit = {},
    onScrubCancel: (Float) -> Unit = {},
) {
    val shape = RoundedCornerShape(24.dp)
    val base = modifier
        .fillMaxWidth()
        .shadow(6.dp, shape, ambientColor = Color(0x40583A24), spotColor = Color(0x40583A24))
        .background(YColors.Surface, shape)
        .border(1.dp, YColors.Line, shape)
    val mode = if (song) PickingMode.Song else PickingMode.Lesson
    if (compact) {
        val scale = pickingScale ?: 1.12f
        Row(
            modifier = base.padding(start = 18.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Column(
                modifier = Modifier.width(250.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                AnimatedChordGroup(chord = chord, compact = true, modifier = Modifier.fillMaxWidth())
                UpcomingChordSlot(chord = upcomingChord, compact = true, modifier = Modifier.padding(start = 2.dp))
                LandscapePatternInfo(title = patternTitle, guided = guided)
            }
            PickingDiagram(
                mode = mode,
                tokens = tokens,
                currentBeat = currentBeat,
                scale = scale,
                grades = grades,
                transitions = transitions,
                zoom = zoom,
                totalBeats = totalBeats,
                scrubbingEnabled = scrubbingEnabled,
                onZoomChange = onZoomChange,
                onScrubPreview = onScrubPreview,
                onScrubCommit = onScrubCommit,
                onScrubCancel = onScrubCancel,
                modifier = Modifier
                    .weight(1f)
                    .height(200.dp * scale),
            )
        }
    } else {
        val scale = pickingScale ?: 1.20f
        Column(
            modifier = base.padding(start = 16.dp, end = 16.dp, top = 15.dp, bottom = 14.dp),
        ) {
            AnimatedChordGroup(chord = chord, compact = false, modifier = Modifier.padding(horizontal = 6.dp))
            UpcomingChordSlot(chord = upcomingChord, compact = false, modifier = Modifier.padding(start = 6.dp))
            FocusPatternHeader(compact = false, song = song, title = patternTitle, guided = guided)
            PickingDiagram(
                mode = mode,
                tokens = tokens,
                currentBeat = currentBeat,
                scale = scale,
                grades = grades,
                transitions = transitions,
                zoom = zoom,
                totalBeats = totalBeats,
                scrubbingEnabled = scrubbingEnabled,
                onZoomChange = onZoomChange,
                onScrubPreview = onScrubPreview,
                onScrubCommit = onScrubCommit,
                onScrubCancel = onScrubCancel,
                modifier = Modifier
                    .padding(top = 4.dp)
                    .fillMaxWidth()
                    .height(200.dp * scale),
            )
        }
    }
}

@Composable
fun PracticeFeedback(
    title: String,
    detail: String?,
    tone: FeedbackTone,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val accent = when (tone) {
        FeedbackTone.Positive -> YColors.OliveDark
        FeedbackTone.Neutral -> YColors.Ink2
        FeedbackTone.Attention -> YColors.ClayDark
    }
    val dotColor = when (tone) {
        FeedbackTone.Positive -> YColors.Olive
        FeedbackTone.Neutral -> YColors.Muted
        FeedbackTone.Attention -> YColors.Clay
    }
    Row(
        modifier = modifier.padding(start = if (compact) 4.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        PulsingDot(dotColor, size = 6.dp)
        AppIcon(AppIcons.Mic, contentDescription = null, modifier = Modifier.size(14.dp), tint = accent)
        Text(
            text = title,
            color = accent,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W700,
            fontSize = if (compact) 10.6.sp else 11.sp,
            lineHeight = 15.sp,
            maxLines = 1,
        )
        if (!detail.isNullOrBlank()) {
            Text(
                text = detail,
                modifier = Modifier.weight(1f, fill = false),
                color = if (tone == FeedbackTone.Attention) YColors.ClayDark else Color(0xFF5A705D),
                fontFamily = YFonts.Manrope,
                fontWeight = FontWeight.W600,
                fontSize = if (compact) 10.2.sp else 10.8.sp,
                lineHeight = 15.sp,
                // Only actionable messages (permission, interruption) carry a detail now; keep
                // the two-line allowance for those instead of long idle instructions.
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun FocusTransport(
    bpm: Int,
    compact: Boolean,
    playing: Boolean,
    metroOn: Boolean,
    onTogglePlay: () -> Unit,
    onToggleMetro: () -> Unit,
    onTempoDown: () -> Unit,
    onTempoUp: () -> Unit,
    playDescription: String,
    modifier: Modifier = Modifier,
    layoutWidth: Dp? = null,
) {
    Row(
        modifier = modifier.then(
            when {
                layoutWidth != null -> Modifier.width(layoutWidth)
                compact -> Modifier.width(313.dp)
                else -> Modifier.fillMaxWidth().padding(horizontal = 8.dp)
            },
        ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        TempoControl(bpm, compact, onTempoDown, onTempoUp)
        PlayButton(playing, compact, onTogglePlay, playDescription)
        MetroButton(metroOn, compact, onToggleMetro)
    }
}

@Composable
private fun TempoControl(bpm: Int, compact: Boolean, onTempoDown: () -> Unit, onTempoUp: () -> Unit) {
    val shape = RoundedCornerShape(100.dp)
    Row(
        modifier = Modifier
            .widthIn(min = 125.dp)
            .height(if (compact) 42.dp else 44.dp)
            .background(YColors.Surface, shape)
            .border(1.dp, YColors.Line, shape)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        TempoStepButton(label = "−", description = "Уменьшить темп", onClick = onTempoDown)
        Column(
            modifier = Modifier.widthIn(min = 49.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = "$bpm BPM",
                color = YColors.Ink,
                fontFamily = YFonts.Manrope,
                fontWeight = FontWeight.W800,
                fontSize = 12.sp,
                lineHeight = 14.sp,
                letterSpacing = 0.18.sp,
                maxLines = 1,
            )
            Text(
                text = "ТЕМП",
                color = YColors.Muted,
                fontFamily = YFonts.Manrope,
                fontWeight = FontWeight.W800,
                fontSize = 7.5.sp,
                lineHeight = 9.sp,
                letterSpacing = 1.05.sp,
                maxLines = 1,
            )
        }
        TempoStepButton(label = "+", description = "Увеличить темп", onClick = onTempoUp)
    }
}

@Composable
private fun TempoStepButton(label: String, description: String, onClick: () -> Unit) {
    Pressable(
        onClick = onClick,
        modifier = Modifier.size(31.dp),
        shape = CircleShape,
        pressScale = 0.88f,
        description = description,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = label,
                color = YColors.ClayDark,
                fontFamily = YFonts.Manrope,
                fontWeight = FontWeight.W500,
                fontSize = 18.sp,
                lineHeight = 18.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PlayButton(playing: Boolean, compact: Boolean, onClick: () -> Unit, description: String) {
    val size = if (compact) 64.dp else 68.dp
    Pressable(
        onClick = onClick,
        modifier = Modifier
            .size(size)
            .shadow(
                elevation = 8.dp,
                shape = CircleShape,
                ambientColor = Color(0x66693722),
                spotColor = Color(0x66693722),
            )
            .background(YColors.ClayDark, CircleShape),
        shape = CircleShape,
        pressScale = 0.94f,
        description = description,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            AnimatedContent(
                targetState = playing,
                transitionSpec = {
                    (fadeIn(tween(130, easing = FastOutSlowInEasing)) + scaleIn(tween(130, easing = FastOutSlowInEasing), initialScale = 0.82f))
                        .togetherWith(fadeOut(tween(90, easing = FastOutSlowInEasing)))
                },
                label = "playPauseIcon",
            ) { isPlaying ->
                AppIcon(
                    icon = if (isPlaying) AppIcons.Pause else AppIcons.Play,
                    contentDescription = null,
                    modifier = Modifier
                        .size(if (compact) 25.dp else 27.dp)
                        .offset(y = if (isPlaying) 0.dp else 1.dp),
                    tint = Color(0xFFFFF6EB),
                )
            }
        }
    }
}

@Composable
private fun MetroButton(on: Boolean, compact: Boolean, onClick: () -> Unit) {
    val background by animateColorAsState(
        targetValue = if (on) YColors.ClaySoft else YColors.Surface,
        animationSpec = tween(170, easing = FastOutSlowInEasing),
        label = "metroBackground",
    )
    val border by animateColorAsState(
        targetValue = if (on) Color(0x3D97563C) else YColors.Line,
        animationSpec = tween(170, easing = FastOutSlowInEasing),
        label = "metroBorder",
    )
    val tint by animateColorAsState(
        targetValue = if (on) YColors.ClayDark else YColors.Ink2,
        animationSpec = tween(170, easing = FastOutSlowInEasing),
        label = "metroTint",
    )
    Pressable(
        onClick = onClick,
        modifier = Modifier
            .size(if (compact) 42.dp else 44.dp)
            .background(background, CircleShape)
            .border(1.dp, border, CircleShape),
        shape = CircleShape,
        pressScale = 0.93f,
        description = if (on) "Метроном включён" else "Метроном выключен",
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            AppIcon(AppIcons.Metronome, contentDescription = null, modifier = Modifier.size(21.dp), tint = tint)
        }
    }
}

/** Two clear actions requested for every exercise: listen to the study, then play it yourself. */
@Composable
fun PracticeModeSwitch(
    mode: PracticeMode,
    compact: Boolean,
    onSelect: (PracticeMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(100.dp)
    Row(
        modifier = modifier
            .height(if (compact) 30.dp else 36.dp)
            .background(YColors.Surface.copy(alpha = 0.82f), shape)
            .border(1.dp, YColors.Line, shape)
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        ModeTab(
            text = "Слушать",
            selected = mode == PracticeMode.Listen,
            compact = compact,
            description = "Режим прослушивания композиции",
            onClick = { onSelect(PracticeMode.Listen) },
            modifier = Modifier.weight(1f),
        )
        ModeTab(
            text = if (compact) "Играть" else "Играть самому",
            selected = mode == PracticeMode.Practice,
            compact = compact,
            description = "Режим самостоятельной игры",
            onClick = { onSelect(PracticeMode.Practice) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ModeTab(
    text: String,
    selected: Boolean,
    compact: Boolean,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val background by animateColorAsState(
        targetValue = if (selected) YColors.Ink else Color.Transparent,
        animationSpec = tween(160, easing = FastOutSlowInEasing),
        label = "modeBackground",
    )
    val foreground by animateColorAsState(
        targetValue = if (selected) YColors.ChipSelectedText else YColors.Ink2,
        animationSpec = tween(160, easing = FastOutSlowInEasing),
        label = "modeForeground",
    )
    val shape = RoundedCornerShape(100.dp)
    Pressable(
        onClick = onClick,
        modifier = modifier
            .fillMaxHeight()
            .background(background, shape),
        shape = shape,
        pressScale = 0.96f,
        description = description,
    ) {
        Box(
            modifier = Modifier.fillMaxSize().padding(horizontal = if (compact) 8.dp else 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                color = foreground,
                fontFamily = YFonts.Manrope,
                fontWeight = FontWeight.W700,
                fontSize = if (compact) 9.6.sp else 11.sp,
                lineHeight = 14.sp,
                maxLines = 1,
            )
        }
    }
}
