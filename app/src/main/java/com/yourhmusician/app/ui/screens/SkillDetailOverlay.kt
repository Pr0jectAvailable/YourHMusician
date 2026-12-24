package com.yourhmusician.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yourhmusician.app.ui.components.RoundIconButton
import com.yourhmusician.app.ui.components.rememberEntryFraction
import com.yourhmusician.app.content.SkillMetric
import com.yourhmusician.app.ui.icons.AppIcons
import com.yourhmusician.app.ui.theme.YColors
import com.yourhmusician.app.ui.theme.YFonts

/**
 * Modal explanation for a measured picking skill. The copy comes from the persisted 30-day
 * sample; when there is not enough confident audio the card explicitly says so.
 */
@Composable
fun SkillDetailOverlay(
    skill: SkillMetric?,
    isLandscape: Boolean,
    onClose: () -> Unit,
) {
    var shownSkill by remember { mutableStateOf(skill) }
    LaunchedEffect(skill) {
        if (skill != null) shownSkill = skill
    }
    val visible = skill != null
    val displaySkill = skill ?: shownSkill

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val maxCardHeight = (maxHeight - if (isLandscape) 48.dp else 96.dp).coerceAtLeast(240.dp)
        val maxCardWidth = if (isLandscape) 580.dp else 380.dp

        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.fillMaxSize(),
            enter = fadeIn(tween(180, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(140, easing = FastOutSlowInEasing)),
        ) {
            val interaction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(YColors.Backdrop)
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = onClose,
                    ),
            )
        }

        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.align(Alignment.Center),
            enter = fadeIn(tween(170, easing = FastOutSlowInEasing)) +
                scaleIn(tween(210, easing = FastOutSlowInEasing), initialScale = 0.95f),
            exit = fadeOut(tween(130, easing = FastOutSlowInEasing)) +
                scaleOut(tween(160, easing = FastOutSlowInEasing), targetScale = 0.97f),
        ) {
            displaySkill?.let { current ->
                val shape = RoundedCornerShape(26.dp)
                SkillDetailCard(
                    skill = current,
                    isLandscape = isLandscape,
                    onClose = onClose,
                    modifier = Modifier
                        .padding(horizontal = if (isLandscape) 32.dp else 22.dp)
                        .widthIn(max = maxCardWidth)
                        .fillMaxWidth()
                        .heightIn(max = maxCardHeight)
                        .shadow(
                            elevation = 14.dp,
                            shape = shape,
                            ambientColor = Color(0x40583A24),
                            spotColor = Color(0x40583A24),
                        )
                        .clip(shape)
                        .background(YColors.Bg)
                        .border(1.dp, YColors.Line, shape)
                        .verticalScroll(rememberScrollState())
                        .padding(
                            start = 22.dp,
                            end = 22.dp,
                            top = if (isLandscape) 18.dp else 20.dp,
                            bottom = if (isLandscape) 20.dp else 22.dp,
                        ),
                )
            }
        }
    }
}

@Composable
private fun SkillDetailCard(
    skill: SkillMetric,
    isLandscape: Boolean,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val progress = rememberEntryFraction((skill.value ?: 0) / 100f, 420)
    Column(modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = skill.name,
                    color = YColors.Ink,
                    fontFamily = YFonts.Literata,
                    fontWeight = FontWeight.W500,
                    fontSize = if (isLandscape) 26.sp else 28.sp,
                    lineHeight = if (isLandscape) 32.sp else 34.sp,
                    letterSpacing = if (isLandscape) (-0.572).sp else (-0.616).sp,
                    maxLines = 1,
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SkillStatusPill(level = skill.level, compact = false)
                    Text(
                        text = if (skill.value != null) "${skill.value}% · за 30 дней" else "Нет процента · мало данных",
                        color = YColors.Muted,
                        fontFamily = YFonts.Manrope,
                        fontWeight = FontWeight.W700,
                        fontSize = if (isLandscape) 10.sp else 10.5.sp,
                        lineHeight = 14.sp,
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            RoundIconButton(
                icon = AppIcons.Close,
                contentDescription = "Закрыть подробности",
                onClick = onClose,
                size = 36.dp,
                iconSize = if (isLandscape) 16.dp else 17.dp,
            )
        }
        Spacer(Modifier.height(if (isLandscape) 12.dp else 14.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(YColors.Track),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(progress)
                    .background(skillBarColor(skill.level), RoundedCornerShape(10.dp)),
            )
        }
        Spacer(Modifier.height(if (isLandscape) 12.dp else 14.dp))
        Text(
            text = skill.summary,
            color = YColors.Ink2,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W500,
            fontSize = if (isLandscape) 11.5.sp else 12.2.sp,
            lineHeight = if (isLandscape) 17.2.sp else 18.5.sp,
        )
        Spacer(Modifier.height(if (isLandscape) 14.dp else 18.dp))
        if (isLandscape) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                IssuesSection(skill = skill, compact = true, modifier = Modifier.weight(1f))
                AdviceSection(skill = skill, compact = true, modifier = Modifier.weight(1f))
            }
        } else {
            IssuesSection(skill = skill, compact = false)
            Spacer(Modifier.height(16.dp))
            AdviceSection(skill = skill, compact = false)
        }
    }
}

@Composable
private fun IssuesSection(
    skill: SkillMetric,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        DetailSectionTitle(text = "Что может быть не так", compact = compact)
        Spacer(Modifier.height(if (compact) 7.dp else 8.dp))
        skill.possibleIssues.forEachIndexed { index, issue ->
            Row(
                modifier = Modifier.padding(bottom = if (index == skill.possibleIssues.lastIndex) 0.dp else if (compact) 6.dp else 8.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(if (compact) 7.dp else 8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = if (compact) 5.dp else 6.dp)
                        .size(if (compact) 4.dp else 5.dp)
                        .background(YColors.Clay, CircleShape),
                )
                Text(
                    text = issue,
                    color = YColors.Ink2,
                    fontFamily = YFonts.Manrope,
                    fontWeight = FontWeight.W500,
                    fontSize = if (compact) 10.6.sp else 11.2.sp,
                    lineHeight = if (compact) 15.6.sp else 16.6.sp,
                )
            }
        }
    }
}

@Composable
private fun AdviceSection(
    skill: SkillMetric,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        DetailSectionTitle(text = "Что делать", compact = compact)
        Spacer(Modifier.height(if (compact) 7.dp else 8.dp))
        skill.advice.forEachIndexed { index, advice ->
            Row(
                modifier = Modifier.padding(bottom = if (index == skill.advice.lastIndex) 0.dp else if (compact) 6.dp else 8.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(if (compact) 7.dp else 8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = if (compact) 0.dp else 1.dp)
                        .size(if (compact) 17.dp else 18.dp)
                        .background(YColors.OliveSoft, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "${index + 1}",
                        color = YColors.OliveDark,
                        fontFamily = YFonts.Manrope,
                        fontWeight = FontWeight.W800,
                        fontSize = if (compact) 8.5.sp else 9.sp,
                        lineHeight = if (compact) 10.sp else 11.sp,
                        maxLines = 1,
                    )
                }
                Text(
                    text = advice,
                    color = YColors.Ink2,
                    fontFamily = YFonts.Manrope,
                    fontWeight = FontWeight.W500,
                    fontSize = if (compact) 10.6.sp else 11.2.sp,
                    lineHeight = if (compact) 15.6.sp else 16.6.sp,
                )
            }
        }
    }
}

@Composable
private fun DetailSectionTitle(text: String, compact: Boolean) {
    Text(
        text = text,
        color = YColors.Ink,
        fontFamily = YFonts.Manrope,
        fontWeight = FontWeight.W800,
        fontSize = if (compact) 12.2.sp else 13.2.sp,
        lineHeight = if (compact) 17.sp else 18.5.sp,
        letterSpacing = (-0.1).sp,
        maxLines = 1,
    )
}
