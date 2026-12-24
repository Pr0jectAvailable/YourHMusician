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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yourhmusician.app.content.SkillLevel
import com.yourhmusician.app.content.SkillMetric
import com.yourhmusician.app.content.StudioContent
import com.yourhmusician.app.ui.StudioViewModel
import com.yourhmusician.app.ui.WeekStats
import com.yourhmusician.app.ui.components.AppIcon
import com.yourhmusician.app.ui.components.Pressable
import com.yourhmusician.app.ui.components.Topline
import com.yourhmusician.app.ui.components.mainContentPadding
import com.yourhmusician.app.ui.components.rememberEntryFraction
import com.yourhmusician.app.ui.formatWeeklyAmount
import com.yourhmusician.app.ui.icons.AppIcons
import com.yourhmusician.app.ui.theme.YColors
import com.yourhmusician.app.ui.theme.YFonts
import java.time.LocalDate

@Composable
fun ProgressScreen(vm: StudioViewModel, isLandscape: Boolean, modifier: Modifier = Modifier) {
    val week = vm.weeklyStats()
    val skills = vm.skills()
    val goalMs = vm.settings.weeklyGoalMinutes * 60_000L
    if (isLandscape) {
        BoxWithConstraints(modifier.mainContentPadding(true)) {
            val leftWidth = (maxWidth * 0.40f).coerceIn(292.dp, 350.dp)
            Column(Modifier.fillMaxSize()) {
                Topline(onAvatarClick = vm::openSettings, compact = true, avatarLabel = vm.avatarLetter())
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    Column(Modifier.width(leftWidth).verticalScroll(rememberScrollState())) {
                        ProgressHeading(compact = true)
                        WeekCard(week = week, goalMs = goalMs, goalMinutes = vm.settings.weeklyGoalMinutes, compact = true, modifier = Modifier.padding(top = 10.dp))
                        Text(
                            "Минуты считаются только во время активной игры в занятиях и песнях. Прослушивание эталона и тюнер не входят в практику.",
                            modifier = Modifier.padding(top = 8.dp, start = 2.dp, end = 2.dp),
                            color = YColors.Muted,
                            fontFamily = YFonts.Manrope,
                            fontWeight = FontWeight.W500,
                            fontSize = 9.8.sp,
                            lineHeight = 14.2.sp,
                        )
                    }
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                        SkillsHeader(Modifier.padding(top = 14.dp))
                        SkillsGrid(skills, compact = true, onSkillClick = { vm.openSkill(it.id) }, modifier = Modifier.padding(top = 6.dp))
                        SkillsFootnote(compact = true, modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }
        }
    } else {
        Column(modifier.mainContentPadding(false).verticalScroll(rememberScrollState())) {
            Topline(onAvatarClick = vm::openSettings, avatarLabel = vm.avatarLetter())
            ProgressHeading(compact = false)
            WeekCard(week = week, goalMs = goalMs, goalMinutes = vm.settings.weeklyGoalMinutes, compact = false, modifier = Modifier.padding(top = 15.dp))
            SkillsHeader(Modifier.padding(top = 19.dp))
            SkillsGrid(skills, compact = false, onSkillClick = { vm.openSkill(it.id) }, modifier = Modifier.padding(top = 8.dp))
            SkillsFootnote(compact = false, modifier = Modifier.padding(top = 10.dp))
        }
    }
}

@Composable
private fun ProgressHeading(compact: Boolean) {
    Column(Modifier.padding(top = if (compact) 8.dp else 17.dp)) {
        Text("Ваша практика", color = YColors.Muted, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W700, fontSize = 11.sp, lineHeight = 15.sp, letterSpacing = 0.11.sp)
        Text("Прогресс", modifier = Modifier.padding(top = if (compact) 5.dp else 7.dp), color = YColors.Ink, fontFamily = YFonts.Literata, fontWeight = FontWeight.W400, fontSize = if (compact) 29.sp else 32.sp, lineHeight = if (compact) 32.5.sp else 36.sp, letterSpacing = (-0.67).sp, maxLines = 1)
        if (!compact) {
            Text("Смотрите на регулярность, а не на рекорды.", modifier = Modifier.padding(top = 5.dp), color = YColors.Muted, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W500, fontSize = 11.sp, lineHeight = 15.sp)
        }
    }
}

@Composable
private fun WeekCard(week: WeekStats, goalMs: Long, goalMinutes: Int, compact: Boolean, modifier: Modifier = Modifier) {
    val fraction = if (goalMs > 0) (week.thisWeekMs.toFloat() / goalMs).coerceIn(0f, 1f) else 0f
    val animated = rememberEntryFraction(fraction, 520)
    val remainingMs = (goalMs - week.thisWeekMs).coerceAtLeast(0L)
    val today = LocalDate.now().dayOfWeek.value - 1
    val maxDay = week.dailyMs.maxOrNull()?.coerceAtLeast(1L) ?: 1L
    val shape = RoundedCornerShape(if (compact) 22.dp else 24.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(6.dp, shape, ambientColor = Color(0x40583A24), spotColor = Color(0x40583A24))
            .background(YColors.Surface, shape)
            .border(1.dp, YColors.Line, shape)
            .padding(start = if (compact) 16.dp else 18.dp, end = if (compact) 16.dp else 18.dp, top = if (compact) 13.dp else 17.dp, bottom = if (compact) 13.dp else 16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("На этой неделе", color = YColors.Muted, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W700, fontSize = if (compact) 9.5.sp else 10.5.sp, lineHeight = 14.sp, letterSpacing = 0.08.sp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (week.deltaPercent != null) {
                    val deltaColor = if (week.deltaPercent >= 0) YColors.OliveDark else YColors.ClayDark
                    Box(Modifier.background(if (week.deltaPercent >= 0) YColors.OliveSoft else YColors.ClaySoft, RoundedCornerShape(100.dp)).padding(horizontal = 8.dp, vertical = 3.dp)) {
                        Text("${if (week.deltaPercent >= 0) "+" else ""}${week.deltaPercent}% к прошлой неделе", color = deltaColor, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W700, fontSize = if (compact) 8.2.sp else 9.sp, lineHeight = 12.sp, maxLines = 1)
                    }
                }
                if (week.streakDays > 0) {
                    Text("Серия: ${week.streakDays} дн.", color = YColors.OliveDark, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W700, fontSize = if (compact) 8.8.sp else 9.6.sp, lineHeight = 12.sp, maxLines = 1)
                }
            }
        }
        Text(formatWeeklyAmount(week.thisWeekMs), modifier = Modifier.padding(top = if (compact) 4.dp else 6.dp), color = YColors.Ink, fontFamily = YFonts.Literata, fontWeight = FontWeight.W500, fontSize = if (compact) 28.sp else 31.sp, lineHeight = if (compact) 31.sp else 35.sp, letterSpacing = (-0.62).sp, maxLines = 1)
        Text(
            "Цель $goalMinutes мин · ${if (remainingMs > 0) "осталось ${formatWeeklyAmount(remainingMs)}" else "выполнено"}",
            modifier = Modifier.padding(top = 3.dp),
            color = YColors.Ink2,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W600,
            fontSize = if (compact) 9.8.sp else 10.6.sp,
            lineHeight = 14.sp,
            maxLines = 1,
        )
        Box(modifier = Modifier.padding(top = if (compact) 8.dp else 10.dp).fillMaxWidth().height(5.dp).background(YColors.Track, RoundedCornerShape(10.dp))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(animated).background(YColors.Olive, RoundedCornerShape(10.dp)))
        }
        Row(modifier = Modifier.padding(top = if (compact) 10.dp else 13.dp).fillMaxWidth().height(if (compact) 62.dp else 80.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp)) {
            week.dailyMs.forEachIndexed { index, ms ->
                val barFraction = (ms.toFloat() / maxDay).coerceIn(0f, 1f)
                Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .fillMaxHeight((0.08f + 0.92f * barFraction).coerceIn(0.08f, 1f))
                                .background(
                                    color = when {
                                        ms <= 0L -> YColors.Track
                                        index == today -> YColors.Clay
                                        else -> YColors.Olive.copy(alpha = 0.74f)
                                    },
                                    shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp),
                                ),
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(StudioContentWeek.days[index], color = if (index == today) YColors.ClayDark else YColors.Muted, fontFamily = YFonts.Manrope, fontWeight = if (index == today) FontWeight.W800 else FontWeight.W600, fontSize = if (compact) 8.sp else 9.sp, lineHeight = 11.sp, maxLines = 1)
                }
            }
        }
    }
}

private object StudioContentWeek {
    val days = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
}

@Composable
private fun SkillsHeader(modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Навыки", color = YColors.Ink, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W800, fontSize = 14.5.sp, lineHeight = 19.sp, letterSpacing = (-0.145).sp)
        Text("За 30 дней", color = YColors.Muted, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W600, fontSize = 10.5.sp, lineHeight = 14.sp)
    }
}

@Composable
private fun SkillsGrid(skills: List<SkillMetric>, compact: Boolean, onSkillClick: (SkillMetric) -> Unit, modifier: Modifier = Modifier) {
    if (compact) {
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            skills.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    row.forEach { skill ->
                        SkillBlock(skill = skill, compact = true, onClick = { onSkillClick(skill) }, modifier = Modifier.weight(1f))
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    } else {
        val shape = RoundedCornerShape(22.dp)
        Column(modifier.fillMaxWidth().background(YColors.Surface, shape).border(1.dp, YColors.Line, shape).padding(horizontal = 16.dp, vertical = 4.dp)) {
            skills.forEachIndexed { index, skill ->
                SkillBlock(skill = skill, compact = false, onClick = { onSkillClick(skill) }, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp))
                if (index != skills.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0x162D2319)))
            }
        }
    }
}

@Composable
private fun SkillsFootnote(compact: Boolean, modifier: Modifier = Modifier) {
    Row(modifier.padding(horizontal = 3.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        AppIcon(AppIcons.Info, contentDescription = null, modifier = Modifier.padding(top = 1.dp).size(14.dp), tint = YColors.OliveDark)
        Text(
            "Проценты считаются только по завершённым упражнениям на перебор, где микрофон уверенно услышал достаточно щипков.",
            color = YColors.Muted,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W500,
            fontSize = if (compact) 9.4.sp else 10.3.sp,
            lineHeight = if (compact) 13.8.sp else 15.2.sp,
        )
    }
}

@Composable
private fun SkillBlock(skill: SkillMetric, compact: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val fraction = (skill.value ?: 0) / 100f
    val progress = rememberEntryFraction(fraction, 520)
    Pressable(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        pressScale = 0.985f,
        description = "Подробнее о показателе ${skill.name}",
    ) {
        if (compact) {
            Column(Modifier.background(YColors.Surface, RoundedCornerShape(18.dp)).border(1.dp, YColors.Line, RoundedCornerShape(18.dp)).padding(11.dp)) {
                SkillContents(skill, progress, compact = true)
            }
        } else {
            Column(Modifier.fillMaxWidth()) { SkillContents(skill, progress, compact = false) }
        }
    }
}

@Composable
private fun SkillContents(skill: SkillMetric, progress: Float, compact: Boolean) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(skill.name, color = YColors.Ink, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W800, fontSize = if (compact) 11.6.sp else 13.sp, lineHeight = 17.sp, letterSpacing = (-0.06).sp, maxLines = 1)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(skill.value?.let { "$it%" } ?: "—", color = skillAccentColor(skill.level), fontFamily = YFonts.Literata, fontWeight = FontWeight.W600, fontSize = if (compact) 17.sp else 19.sp, lineHeight = 21.sp, maxLines = 1)
            if (!compact) AppIcon(AppIcons.ArrowRight, contentDescription = null, modifier = Modifier.size(14.dp), tint = YColors.Muted)
        }
    }
    Row(modifier = Modifier.padding(top = if (compact) 7.dp else 8.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f).height(5.dp).background(YColors.Track, RoundedCornerShape(10.dp))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(progress).background(skillBarColor(skill.level), RoundedCornerShape(10.dp)))
        }
        if (!compact) SkillStatusPill(level = skill.level, compact = false)
    }
    if (compact) {
        Box(Modifier.padding(top = 7.dp)) { SkillStatusPill(level = skill.level, compact = true) }
    }
    Text(skill.tip, modifier = Modifier.padding(top = if (compact) 6.dp else 7.dp), color = YColors.Ink2, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W500, fontSize = if (compact) 9.5.sp else 10.5.sp, lineHeight = if (compact) 14.sp else 15.4.sp, maxLines = if (compact) 5 else 3)
}

internal fun skillAccentColor(level: SkillLevel): Color = when (level) {
    SkillLevel.NeedsWork -> YColors.ClayDark
    SkillLevel.Strong, SkillLevel.Steady -> YColors.OliveDark
    SkillLevel.NoData -> YColors.Ink2
}

internal fun skillBarColor(level: SkillLevel): Color = when (level) {
    SkillLevel.NeedsWork -> YColors.Clay
    SkillLevel.Strong -> YColors.OliveDark
    SkillLevel.Steady -> YColors.Olive
    SkillLevel.NoData -> Color(0xFFBFB3A4)
}

internal fun skillStatusLabel(level: SkillLevel): String = when (level) {
    SkillLevel.Strong -> "Сильная сторона"
    SkillLevel.Steady -> "В норме"
    SkillLevel.NeedsWork -> "Нужно подтянуть"
    SkillLevel.NoData -> "Мало данных"
}

internal fun skillStatusBackground(level: SkillLevel): Color = when (level) {
    SkillLevel.Strong -> YColors.OliveSoft
    SkillLevel.Steady -> YColors.Sage
    SkillLevel.NeedsWork -> YColors.ClaySoft
    SkillLevel.NoData -> YColors.Surface2
}

internal fun skillStatusForeground(level: SkillLevel): Color = when (level) {
    SkillLevel.Strong -> YColors.OliveDark
    SkillLevel.Steady -> YColors.OliveDark
    SkillLevel.NeedsWork -> YColors.ClayDark
    SkillLevel.NoData -> YColors.Ink2
}

@Composable
internal fun SkillStatusPill(level: SkillLevel, compact: Boolean) {
    Box(Modifier.background(skillStatusBackground(level), RoundedCornerShape(100.dp)).padding(horizontal = if (compact) 7.dp else 9.dp, vertical = if (compact) 3.dp else 4.dp)) {
        Text(skillStatusLabel(level), color = skillStatusForeground(level), fontFamily = YFonts.Manrope, fontWeight = FontWeight.W700, fontSize = if (compact) 8.sp else 9.2.sp, lineHeight = 11.sp, maxLines = 1)
    }
}
