package com.yourhmusician.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yourhmusician.app.content.CourseLesson
import com.yourhmusician.app.content.PracticeKind
import com.yourhmusician.app.content.Song
import com.yourhmusician.app.content.StudioContent
import com.yourhmusician.app.ui.StudioViewModel
import com.yourhmusician.app.ui.components.AppIcon
import com.yourhmusician.app.ui.components.Pressable
import com.yourhmusician.app.ui.components.PrimaryButton
import com.yourhmusician.app.ui.components.Topline
import com.yourhmusician.app.ui.components.dashedBorder
import com.yourhmusician.app.ui.components.mainContentPadding
import com.yourhmusician.app.ui.icons.AppIcons
import com.yourhmusician.app.ui.theme.YColors
import com.yourhmusician.app.ui.theme.YFonts

@Composable
fun HomeScreen(
    vm: StudioViewModel,
    isLandscape: Boolean,
    modifier: Modifier = Modifier,
) {
    if (isLandscape) {
        HomeLandscape(vm, modifier)
    } else {
        Column(
            modifier = modifier
                .mainContentPadding(false)
                .verticalScroll(rememberScrollState()),
        ) {
            Topline(onAvatarClick = vm::openSettings, avatarLabel = vm.avatarLetter())
            HomeHeading(vm)
            TodayCard(
                vm = vm,
                compact = false,
                modifier = Modifier.padding(top = 16.dp).fillMaxWidth(),
            )
            HomeSectionHeader(compact = false, modifier = Modifier.padding(top = 20.dp))
            HomeTasks(vm, compact = false, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

@Composable
private fun HomeLandscape(vm: StudioViewModel, modifier: Modifier) {
    BoxWithConstraints(modifier.mainContentPadding(true)) {
        val leftWidth = (maxWidth * 0.326f).coerceIn(224.dp, 300.dp)
        Column(Modifier.fillMaxSize()) {
            Topline(onAvatarClick = vm::openSettings, compact = true, avatarLabel = vm.avatarLetter())
            Row(
                modifier = Modifier.fillMaxWidth().weight(1f).padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(19.dp),
            ) {
                Column(Modifier.width(leftWidth).fillMaxHeight().verticalScroll(rememberScrollState())) {
                    HomeHeading(vm, compact = true)
                    HomeSectionHeader(compact = true, modifier = Modifier.padding(top = 14.dp))
                    HomeTasks(vm, compact = true, modifier = Modifier.padding(top = 7.dp, bottom = 12.dp))
                }
                TodayCard(vm = vm, compact = true, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun HomeHeading(vm: StudioViewModel, compact: Boolean = false) {
    Column(Modifier.padding(top = if (compact) 14.dp else 17.dp)) {
        Text(
            text = vm.greeting(),
            color = YColors.Muted,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W700,
            fontSize = if (compact) 10.5.sp else 11.sp,
            lineHeight = if (compact) 14.sp else 15.sp,
            letterSpacing = 0.11.sp,
            maxLines = 2,
        )
        Text(
            text = "План на сегодня",
            modifier = Modifier.padding(top = if (compact) 5.dp else 7.dp),
            color = YColors.Ink,
            fontFamily = YFonts.Literata,
            fontWeight = FontWeight.W400,
            fontSize = if (compact) 28.sp else 32.sp,
            lineHeight = if (compact) 31.5.sp else 36.sp,
            letterSpacing = if (compact) (-0.62).sp else (-0.70).sp,
            // Landscape left columns can be narrower than the 411 dp reference phone. Shrink the
            // type just enough to keep the whole heading, with a two-line fallback for very large
            // accessibility font scales.
            autoSize = if (compact) {
                TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = 28.sp, stepSize = 1.sp)
            } else null,
            maxLines = if (compact) 2 else 1,
        )
    }
}

@Composable
private fun TodayCard(vm: StudioViewModel, compact: Boolean, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(24.dp)
    val lesson = vm.currentLesson()
    val item = StudioContent.lessonAsItem(lesson)
    val isIntro = lesson.exercise.kind == PracticeKind.Theory
    val completed = vm.completedLessonIds()
    val complete = vm.isCourseComplete()
    val currentIndex = StudioContent.lessons.indexOfFirst { it.id == lesson.id }.coerceAtLeast(0)
    Column(
        modifier = modifier
            .shadow(elevation = 6.dp, shape = shape, ambientColor = Color(0x40583A24), spotColor = Color(0x40583A24))
            .background(YColors.Surface, shape)
            .border(1.dp, YColors.Line, shape)
            .padding(start = 18.dp, end = 18.dp, top = if (compact) 15.dp else 19.dp, bottom = if (compact) 16.dp else 18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = when {
                    complete -> "КУРС ПРОЙДЕН"
                    isIntro -> "НУЛЕВОЙ УРОК · ТЕОРИЯ"
                    else -> "ОСНОВНОЕ ЗАНЯТИЕ"
                },
                color = YColors.ClayDark,
                fontFamily = YFonts.Manrope,
                fontWeight = FontWeight.W800,
                fontSize = 9.5.sp,
                lineHeight = 12.sp,
                letterSpacing = 1.425.sp,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(if (isIntro) AppIcons.Info else AppIcons.Clock, contentDescription = null, modifier = Modifier.size(14.dp), tint = YColors.Muted)
                Spacer(Modifier.width(5.dp))
                Text(
                    text = if (isIntro) "Без микрофона" else "≈ ${StudioContent.plannedLabel(item)}",
                    color = YColors.Muted,
                    fontFamily = YFonts.Manrope,
                    fontWeight = FontWeight.W600,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                )
            }
        }
        Text(
            text = lesson.title,
            modifier = Modifier.padding(top = if (compact) 7.dp else 10.dp),
            color = YColors.Ink,
            fontFamily = YFonts.Literata,
            fontWeight = FontWeight.W500,
            fontSize = 26.sp,
            lineHeight = 30.sp,
            letterSpacing = (-0.52).sp,
            maxLines = if (compact) 2 else 2,
        )
        Text(
            text = lesson.description,
            modifier = Modifier.padding(top = if (compact) 6.dp else 8.dp).then(if (compact) Modifier else Modifier.widthIn(max = 310.dp)),
            color = YColors.Ink2,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W500,
            fontSize = if (compact) 12.sp else 12.5.sp,
            lineHeight = if (compact) 18.sp else 19.sp,
            maxLines = if (compact) 3 else 4,
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = if (compact) 11.dp else 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                val barShape = RoundedCornerShape(10.dp)
                for (index in StudioContent.lessons.indices) {
                    val barModifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .then(
                            when {
                                StudioContent.lessons[index].id in completed -> Modifier.background(YColors.Clay, barShape)
                                index == currentIndex && !complete -> Modifier
                                    .background(YColors.ClaySoft, barShape)
                                    .border(1.dp, YColors.ClayDark.copy(alpha = 0.30f), barShape)
                                else -> Modifier.background(YColors.Track, barShape)
                            },
                        )
                    Box(barModifier)
                }
            }
            Text(
                text = "Занятие ${lesson.number} из ${StudioContent.lessons.size}",
                color = YColors.Muted,
                fontFamily = YFonts.Manrope,
                fontWeight = FontWeight.W700,
                fontSize = 10.sp,
                lineHeight = 13.sp,
                maxLines = 1,
            )
        }
        PrimaryButton(
            text = when {
                complete -> "Повторить занятие"
                isIntro -> "Начать нулевой урок"
                else -> "Продолжить занятие"
            },
            onClick = { vm.openLesson(lesson.id) },
            modifier = Modifier.padding(top = if (compact) 11.dp else 16.dp).fillMaxWidth(),
            height = if (compact) 47.dp else 51.dp,
            fontSize = 14,
        )
    }
}

@Composable
private fun HomeSectionHeader(compact: Boolean, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "После занятия",
            color = YColors.Ink,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W800,
            fontSize = 14.5.sp,
            lineHeight = 19.sp,
            letterSpacing = (-0.145).sp,
        )
        Text(
            text = "Ваш план",
            color = YColors.Muted,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W600,
            fontSize = 10.5.sp,
            lineHeight = 14.sp,
        )
    }
}

@Composable
private fun HomeTasks(vm: StudioViewModel, compact: Boolean, modifier: Modifier = Modifier) {
    val song: Song = vm.recommendedSong()
    val nextLesson: CourseLesson? = vm.nextLesson()
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 7.dp else 8.dp),
    ) {
        val shape = RoundedCornerShape(if (compact) 16.dp else 18.dp)
        Pressable(
            onClick = { vm.openSong(song.id) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = if (compact) 57.dp else 66.dp)
                .background(YColors.Surface.copy(alpha = 0.56f), shape)
                .border(1.dp, Color(0x172D2319), shape),
            shape = shape,
            pressScale = 0.985f,
            description = "Открыть песню «${song.title}»",
        ) {
            Row(
                modifier = Modifier.padding(
                    start = 10.dp,
                    end = if (compact) 10.dp else 12.dp,
                    top = if (compact) 8.dp else 10.dp,
                    bottom = if (compact) 8.dp else 10.dp,
                ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TaskIcon(icon = AppIcons.Note, background = YColors.OliveSoft, tint = YColors.OliveDark, compact = compact)
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Закрепить на песне",
                        color = YColors.Ink,
                        fontFamily = YFonts.Manrope,
                        fontWeight = FontWeight.W700,
                        fontSize = if (compact) 12.sp else 12.5.sp,
                        lineHeight = if (compact) 16.sp else 16.5.sp,
                        letterSpacing = (-0.06).sp,
                        maxLines = 1,
                    )
                    Text(
                        text = "«${song.title}» · ${song.techniqueLabel.lowercase()} · ${StudioContent.durationLabel(StudioContent.arrangementSeconds(StudioContent.songAsItem(song)))}",
                        color = YColors.Muted,
                        fontFamily = YFonts.Manrope,
                        fontWeight = FontWeight.W500,
                        fontSize = if (compact) 10.sp else 10.5.sp,
                        lineHeight = if (compact) 14.sp else 14.5.sp,
                        maxLines = 2,
                    )
                }
                AppIcon(AppIcons.ArrowRight, contentDescription = null, modifier = Modifier.size(14.dp), tint = YColors.ClayDark)
            }
        }

        if (nextLesson != null) {
            val nextItem = StudioContent.lessonAsItem(nextLesson)
            Pressable(
                onClick = { vm.openLesson(nextLesson.id) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = if (compact) 57.dp else 66.dp)
                    .background(Color.Transparent, shape)
                    .dashedBorder(Color(0x292D2319), radius = if (compact) 16.dp else 18.dp),
                shape = shape,
                pressScale = 0.985f,
                description = "Открыть следующее занятие «${nextLesson.title}»",
            ) {
                Row(
                    modifier = Modifier.padding(
                        start = 10.dp,
                        end = if (compact) 10.dp else 12.dp,
                        top = if (compact) 8.dp else 10.dp,
                        bottom = if (compact) 8.dp else 10.dp,
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TaskIcon(icon = AppIcons.Metronome, background = YColors.Sand, tint = YColors.ClayDark, compact = compact)
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = nextLesson.title,
                            color = YColors.Ink2,
                            fontFamily = YFonts.Manrope,
                            fontWeight = FontWeight.W700,
                            fontSize = if (compact) 12.sp else 12.5.sp,
                            lineHeight = if (compact) 16.sp else 16.5.sp,
                            letterSpacing = (-0.06).sp,
                            maxLines = 2,
                        )
                        Text(
                            text = "Следующее занятие ≈ ${StudioContent.plannedLabel(nextItem)}",
                            color = YColors.Muted,
                            fontFamily = YFonts.Manrope,
                            fontWeight = FontWeight.W500,
                            fontSize = if (compact) 10.sp else 10.5.sp,
                            lineHeight = if (compact) 14.sp else 14.5.sp,
                            maxLines = 2,
                        )
                    }
                    if (!compact) {
                        Text(
                            text = "Далее",
                            modifier = Modifier.padding(start = 6.dp, end = 2.dp),
                            color = YColors.Muted,
                            fontFamily = YFonts.Manrope,
                            fontWeight = FontWeight.W600,
                            fontSize = 9.5.sp,
                            lineHeight = 13.sp,
                            maxLines = 1,
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = if (compact) 57.dp else 66.dp)
                    .background(YColors.OliveSoft.copy(alpha = 0.55f), shape)
                    .padding(horizontal = 10.dp, vertical = if (compact) 8.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TaskIcon(icon = AppIcons.Check, background = YColors.OliveSoft, tint = YColors.OliveDark, compact = compact)
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Все занятия курса пройдены",
                        color = YColors.Ink,
                        fontFamily = YFonts.Manrope,
                        fontWeight = FontWeight.W700,
                        fontSize = if (compact) 12.sp else 12.5.sp,
                        lineHeight = if (compact) 16.sp else 16.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Можно повторить любой урок или сыграть песню",
                        color = YColors.Muted,
                        fontFamily = YFonts.Manrope,
                        fontWeight = FontWeight.W500,
                        fontSize = if (compact) 10.sp else 10.5.sp,
                        lineHeight = if (compact) 14.sp else 14.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun TaskIcon(icon: ImageVector, background: Color, tint: Color, compact: Boolean) {
    Box(
        modifier = Modifier
            .size(if (compact) 35.dp else 40.dp)
            .background(background, RoundedCornerShape(if (compact) 10.dp else 12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        AppIcon(icon, contentDescription = null, modifier = Modifier.size(19.dp), tint = tint)
    }
}
