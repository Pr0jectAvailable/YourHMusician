package com.yourhmusician.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yourhmusician.app.content.CourseLesson
import com.yourhmusician.app.content.PracticeKind
import com.yourhmusician.app.content.StudioContent
import com.yourhmusician.app.content.UpcomingLesson
import com.yourhmusician.app.ui.StudioViewModel
import com.yourhmusician.app.ui.components.AppIcon
import com.yourhmusician.app.ui.components.Pressable
import com.yourhmusician.app.ui.components.Topline
import com.yourhmusician.app.ui.components.mainContentPadding
import com.yourhmusician.app.ui.components.rememberEntryFraction
import com.yourhmusician.app.ui.icons.AppIcons
import com.yourhmusician.app.ui.theme.YColors
import com.yourhmusician.app.ui.theme.YFonts

@Composable
fun LessonsScreen(vm: StudioViewModel, isLandscape: Boolean, modifier: Modifier = Modifier) {
    val completed = vm.completedLessonIds()
    val anchor = lessonListAnchor(completed)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = anchor)
    // Re-entering the tab (or resetting progress while the drawer is open) opens the list on
    // the most advanced completed lesson; manual scrolling within the tab remains untouched.
    LaunchedEffect(anchor) { listState.scrollToItem(anchor) }
    if (isLandscape) {
        BoxWithConstraints(modifier.mainContentPadding(true)) {
            val leftWidth = (maxWidth * 0.3425f).coerceIn(232.dp, 310.dp)
            Column(Modifier.fillMaxSize()) {
                Topline(onAvatarClick = vm::openSettings, compact = true, avatarLabel = vm.avatarLetter())
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    Column(Modifier.width(leftWidth).fillMaxHeight().verticalScroll(rememberScrollState())) {
                        LessonsHeading(compact = true)
                        CourseCard(vm, compact = true, modifier = Modifier.padding(top = 14.dp))
                    }
                    LessonList(vm, compact = true, listState = listState, modifier = Modifier.weight(1f).fillMaxHeight().padding(top = 12.dp))
                }
            }
        }
    } else {
        Column(modifier.fillMaxSize().mainContentPadding(false)) {
            Topline(onAvatarClick = vm::openSettings, avatarLabel = vm.avatarLetter())
            LessonsHeading()
            CourseCard(vm, compact = false, modifier = Modifier.padding(top = 15.dp))
            LessonList(vm, compact = false, listState = listState, modifier = Modifier.weight(1f).padding(top = 14.dp))
        }
    }
}

/** Highest completed lesson in course order, or the first lesson when nothing is completed. */
internal fun lessonListAnchor(completedIds: Set<String>): Int =
    StudioContent.lessons.indexOfLast { it.id in completedIds }.coerceAtLeast(0)

@Composable
private fun LessonsHeading(compact: Boolean = false) {
    Column(Modifier.padding(top = if (compact) 14.dp else 17.dp)) {
        Text(
            text = "Ваш курс",
            color = YColors.Muted,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W700,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            letterSpacing = 0.11.sp,
        )
        Text(
            text = "Занятия",
            modifier = Modifier.padding(top = if (compact) 5.dp else 7.dp),
            color = YColors.Ink,
            fontFamily = YFonts.Literata,
            fontWeight = FontWeight.W400,
            fontSize = if (compact) 29.sp else 32.sp,
            lineHeight = if (compact) 32.5.sp else 36.sp,
            letterSpacing = if (compact) (-0.638).sp else (-0.70).sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun CourseCard(vm: StudioViewModel, compact: Boolean, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(if (compact) 20.dp else 22.dp)
    val doneCount = vm.completedLessonIds().count { id -> StudioContent.lessons.any { it.id == id } }
    val progress = rememberEntryFraction(doneCount / StudioContent.lessons.size.toFloat())
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(5.dp, shape, ambientColor = Color(0x40583A24), spotColor = Color(0x40583A24))
            .background(YColors.Surface, shape)
            .border(1.dp, YColors.Line, shape)
            .padding(
                start = if (compact) 14.dp else 16.dp,
                end = if (compact) 14.dp else 16.dp,
                top = if (compact) 13.dp else 15.dp,
                bottom = if (compact) 14.dp else 16.dp,
            ),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "КУРС",
                    color = YColors.ClayDark,
                    fontFamily = YFonts.Manrope,
                    fontWeight = FontWeight.W800,
                    fontSize = 8.5.sp,
                    lineHeight = 11.sp,
                    letterSpacing = 1.275.sp,
                )
                Text(
                    text = StudioContent.CourseTitle,
                    color = YColors.Ink,
                    fontFamily = YFonts.Manrope,
                    fontWeight = FontWeight.W800,
                    fontSize = if (compact) 13.5.sp else 14.5.sp,
                    lineHeight = if (compact) 17.sp else 18.sp,
                    letterSpacing = (-0.174).sp,
                    maxLines = 1,
                )
            }
            Box(
                modifier = Modifier.height(26.dp).background(YColors.OliveSoft, CircleShape).padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "$doneCount из ${StudioContent.lessons.size}",
                    color = YColors.OliveDark,
                    fontFamily = YFonts.Manrope,
                    fontWeight = FontWeight.W700,
                    fontSize = 10.sp,
                    lineHeight = 13.sp,
                    maxLines = 1,
                )
            }
        }
        Box(
            modifier = Modifier
                .padding(top = if (compact) 10.dp else 12.dp)
                .fillMaxWidth()
                .height(5.dp)
                .background(YColors.Track, RoundedCornerShape(10.dp)),
        ) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(progress.coerceIn(0f, 1f)).background(YColors.Olive, RoundedCornerShape(10.dp)))
        }
    }
}

@Composable
private fun LessonList(vm: StudioViewModel, compact: Boolean, listState: androidx.compose.foundation.lazy.LazyListState, modifier: Modifier = Modifier) {
    val completed = vm.completedLessonIds()
    val current = vm.currentLesson()
    val completeAll = vm.isCourseComplete()
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 7.dp),
        contentPadding = PaddingValues(bottom = if (compact) 12.dp else 24.dp),
    ) {
        items(StudioContent.lessons, key = { it.id }) { lesson ->
            val done = lesson.id in completed
            val isCurrent = !completeAll && lesson.id == current.id
            LessonRow(
                lesson = lesson,
                done = done,
                current = isCurrent,
                compact = compact,
                onClick = { vm.openLesson(lesson.id) },
            )
        }
        items(StudioContent.upcomingLessons, key = { it.id }) { lesson ->
            UpcomingLessonRow(lesson = lesson, compact = compact)
        }
    }
}

@Composable
private fun UpcomingLessonRow(lesson: UpcomingLesson, compact: Boolean) {
    val shape = RoundedCornerShape(if (compact) 16.dp else 18.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = if (compact) 55.dp else 68.dp)
            .background(YColors.Surface.copy(alpha = 0.38f), shape)
            .border(1.dp, Color(0x172D2319), shape)
            .padding(
                start = if (compact) 11.dp else 12.dp,
                end = if (compact) 10.dp else 11.dp,
                top = if (compact) 7.dp else 9.dp,
                bottom = if (compact) 7.dp else 9.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 11.dp),
    ) {
        Box(
            modifier = Modifier.size(if (compact) 34.dp else 38.dp).background(YColors.Surface2, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = lesson.number,
                color = YColors.Muted,
                fontFamily = YFonts.Manrope,
                fontWeight = FontWeight.W800,
                fontSize = if (compact) 9.5.sp else 10.5.sp,
                lineHeight = 13.sp,
                letterSpacing = 0.12.sp,
                maxLines = 1,
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = lesson.title,
                color = YColors.Ink2,
                fontFamily = YFonts.Manrope,
                fontWeight = FontWeight.W700,
                fontSize = if (compact) 12.4.sp else 13.2.sp,
                lineHeight = if (compact) 16.2.sp else 17.2.sp,
                letterSpacing = (-0.08).sp,
                maxLines = 2,
            )
            Text(
                text = "${lesson.techniqueLabel} · ${lesson.summary}",
                color = YColors.Muted,
                fontFamily = YFonts.Manrope,
                fontWeight = FontWeight.W600,
                fontSize = if (compact) 9.3.sp else 10.2.sp,
                lineHeight = if (compact) 12.5.sp else 13.8.sp,
                maxLines = if (compact) 3 else 2,
            )
        }
        Box(
            modifier = Modifier.background(YColors.Surface2, RoundedCornerShape(100.dp)).padding(horizontal = if (compact) 7.dp else 8.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "СКОРО",
                color = YColors.Muted,
                fontFamily = YFonts.Manrope,
                fontWeight = FontWeight.W800,
                fontSize = if (compact) 7.4.sp else 8.sp,
                lineHeight = 10.sp,
                letterSpacing = if (compact) 0.45.sp else 0.56.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun LessonRow(lesson: CourseLesson, done: Boolean, current: Boolean, compact: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(if (compact) 16.dp else 18.dp)
    val background = if (current) YColors.Surface else YColors.Surface.copy(alpha = 0.60f)
    val borderColor = if (current) Color(0x4A97563C) else Color(0x172D2319)
    var modifier = Modifier.fillMaxWidth().heightIn(min = if (compact) 55.dp else 68.dp)
    if (current) modifier = modifier.shadow(5.dp, shape, ambientColor = Color(0x405C321D), spotColor = Color(0x405C321D))
    val intro = lesson.exercise.kind == PracticeKind.Theory
    val item = StudioContent.lessonAsItem(lesson)
    val technique = when {
        intro -> "Теория"
        lesson.exercise.kind == PracticeKind.Picking -> "Перебор"
        else -> "Аккомпанемент"
    }
    val subtitle = when {
        intro && done -> "Пройдено · можно перечитать в любой момент"
        intro && current -> "Сейчас · без микрофона и оценок"
        intro -> "≈ 1 мин · без микрофона"
        done -> "Пройдено ≈ ${StudioContent.plannedLabel(item)}"
        current -> "Сейчас ≈ ${StudioContent.plannedLabel(item)} · $technique"
        else -> "≈ ${StudioContent.plannedLabel(item)} · $technique"
    }
    Pressable(
        onClick = onClick,
        modifier = modifier.background(background, shape).border(1.dp, borderColor, shape),
        shape = shape,
        pressScale = 0.985f,
        description = "Открыть занятие «${lesson.title}»",
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(
                start = if (compact) 11.dp else 12.dp,
                end = if (compact) 11.dp else 12.dp,
                top = if (compact) 7.dp else 10.dp,
                bottom = if (compact) 7.dp else 10.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 11.dp),
        ) {
            Box(
                modifier = Modifier.size(if (compact) 34.dp else 38.dp).background(
                    color = when {
                        done -> YColors.OliveSoft
                        current -> YColors.ClayDark
                        else -> YColors.Sand
                    },
                    shape = CircleShape,
                ),
                contentAlignment = Alignment.Center,
            ) {
                if (done) {
                    AppIcon(AppIcons.Check, contentDescription = null, modifier = Modifier.size(18.dp), tint = YColors.OliveDark)
                } else {
                    Text(
                        text = lesson.number,
                        color = if (current) YColors.Cream else Color(0xFF776353),
                        fontFamily = YFonts.Manrope,
                        fontWeight = FontWeight.W800,
                        fontSize = if (compact) 9.5.sp else 10.5.sp,
                        lineHeight = 13.sp,
                        letterSpacing = 0.12.sp,
                    )
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = lesson.title,
                    color = if (done || (!current && !done)) YColors.Ink2 else YColors.Ink,
                    fontFamily = YFonts.Manrope,
                    fontWeight = FontWeight.W700,
                    fontSize = if (compact) 12.4.sp else 13.2.sp,
                    lineHeight = if (compact) 16.2.sp else 17.2.sp,
                    letterSpacing = (-0.08).sp,
                    maxLines = 2,
                )
                Text(
                    text = subtitle,
                    color = YColors.Muted,
                    fontFamily = YFonts.Manrope,
                    fontWeight = FontWeight.W600,
                    fontSize = if (compact) 9.3.sp else 10.2.sp,
                    lineHeight = if (compact) 12.5.sp else 13.8.sp,
                    maxLines = 2,
                )
            }
            when {
                done -> Text(
                    text = "ПРОЙДЕНО",
                    color = YColors.OliveDark,
                    fontFamily = YFonts.Manrope,
                    fontWeight = FontWeight.W800,
                    fontSize = 8.sp,
                    lineHeight = 10.sp,
                    letterSpacing = 0.56.sp,
                    maxLines = 1,
                )
                current -> Box(
                    modifier = Modifier.size(if (compact) 26.dp else 28.dp).background(YColors.ClaySoft, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(AppIcons.ArrowRight, contentDescription = null, modifier = Modifier.size(14.dp), tint = YColors.ClayDark)
                }
                else -> AppIcon(AppIcons.ArrowRight, contentDescription = null, modifier = Modifier.size(14.dp), tint = YColors.Muted.copy(alpha = 0.65f))
            }
        }
    }
}
