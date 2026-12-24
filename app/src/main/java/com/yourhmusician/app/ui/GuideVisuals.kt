package com.yourhmusician.app.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yourhmusician.app.ui.components.AppIcon
import com.yourhmusician.app.ui.components.Pressable
import com.yourhmusician.app.ui.icons.AppIcons
import com.yourhmusician.app.ui.theme.YColors
import com.yourhmusician.app.ui.theme.YFonts
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

// ---------------------------------------------------------------------------------------------
// Welcome cover: a flat, editorial guitar rosette on an ink-coloured sleeve.
// ---------------------------------------------------------------------------------------------

@Composable
internal fun GuideWelcomeArt(compact: Boolean, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "welcomeRosette")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3600, easing = LinearEasing), RepeatMode.Restart),
        label = "welcomeRosettePulse",
    )
    val shape = RoundedCornerShape(if (compact) 26.dp else 32.dp)
    Box(
        modifier = modifier
            .shadow(8.dp, shape, ambientColor = Color(0x40583A24), spotColor = Color(0x40583A24))
            .clip(shape)
            .background(YColors.Ink),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * 0.66f
            val cy = h * 0.52f
            val r = min(h * 0.375f, w * 0.315f).coerceAtLeast(1f)

            // Quiet concentric echoes in the background, kept very low contrast.
            drawCircle(YColors.Clay.copy(alpha = 0.10f), radius = r * 1.44f, center = Offset(cx, cy), style = Stroke(1.dp.toPx()))
            drawCircle(YColors.ClaySoft.copy(alpha = 0.065f), radius = r * 1.72f, center = Offset(cx, cy), style = Stroke(1.dp.toPx()))

            // One slow ripple leaves the soundhole.
            drawCircle(
                color = YColors.Clay.copy(alpha = (1f - phase) * 0.34f),
                radius = r * (1.06f + 0.28f * phase),
                center = Offset(cx, cy),
                style = Stroke(1.25.dp.toPx()),
            )

            // Rosette: terracotta disc, dotted inlay and a dark soundhole.
            drawCircle(Color(0xFF7E4831), radius = r, center = Offset(cx, cy))
            drawCircle(YColors.Clay, radius = r * 0.95f, center = Offset(cx, cy))
            for (i in 0 until 22) {
                val angle = i * (2.0 * PI / 22.0)
                val dx = (cx + cos(angle).toFloat() * r * 0.862f)
                val dy = (cy + sin(angle).toFloat() * r * 0.862f)
                drawCircle(
                    color = if (i % 2 == 0) YColors.Sand.copy(alpha = 0.58f) else YColors.Ink.copy(alpha = 0.36f),
                    radius = r * if (i % 2 == 0) 0.018f else 0.012f,
                    center = Offset(dx, dy),
                )
            }
            drawCircle(YColors.Ink.copy(alpha = 0.86f), radius = r * 0.79f, center = Offset(cx, cy), style = Stroke(r * 0.055f))
            drawCircle(YColors.Sand.copy(alpha = 0.52f), radius = r * 0.712f, center = Offset(cx, cy), style = Stroke(r * 0.018f))
            drawCircle(Color(0xFF1C1714), radius = r * 0.62f, center = Offset(cx, cy))
            drawCircle(YColors.Clay.copy(alpha = 0.62f), radius = r * 0.628f, center = Offset(cx, cy), style = Stroke(r * 0.024f))

            // Six strings run across the whole sleeve and brighten over the rosette.
            for (i in 0 until 6) {
                val y = cy + (-0.35f + i * 0.14f) * r
                val thickness = (0.82f + i * 0.17f).dp.toPx()
                drawLine(
                    color = YColors.Cream.copy(alpha = 0.235f),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = thickness,
                    cap = StrokeCap.Round,
                )
                val dy = y - cy
                val chord = kotlin.math.sqrt((r * r - dy * dy).coerceAtLeast(0f))
                drawLine(
                    color = YColors.Cream.copy(alpha = if (dy * dy < (r * 0.62f) * (r * 0.62f)) 0.75f else 0.47f),
                    start = Offset(cx - chord * 0.96f, y),
                    end = Offset(cx + chord * 0.96f, y),
                    strokeWidth = thickness,
                    cap = StrokeCap.Round,
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = if (compact) 16.dp else 20.dp, top = if (compact) 15.dp else 20.dp),
        ) {
            Text(
                text = "ТИХАЯ СТУДИЯ",
                color = YColors.ClaySoft.copy(alpha = 0.74f),
                fontFamily = YFonts.Manrope,
                fontWeight = FontWeight.W800,
                fontSize = if (compact) 7.6.sp else 8.5.sp,
                lineHeight = 11.sp,
                letterSpacing = if (compact) 1.25.sp else 1.45.sp,
                maxLines = 1,
            )
            Text(
                text = "Am",
                modifier = Modifier.padding(top = if (compact) 2.dp else 4.dp),
                color = YColors.Cream,
                fontFamily = YFonts.LiterataChord,
                fontWeight = FontWeight.W500,
                fontSize = if (compact) 35.sp else 47.sp,
                lineHeight = if (compact) 36.sp else 48.sp,
                letterSpacing = (-0.8).sp,
                maxLines = 1,
            )
            Text(
                text = "с этого начнём",
                color = YColors.Sand.copy(alpha = 0.80f),
                fontFamily = YFonts.Manrope,
                fontWeight = FontWeight.W600,
                fontSize = if (compact) 8.8.sp else 10.3.sp,
                lineHeight = 14.sp,
                letterSpacing = 0.16.sp,
                maxLines = 1,
            )
        }
    }
}

// 02 — Five tabs: a real, tappable miniature of the app's main navigation.
// ---------------------------------------------------------------------------------------------

private data class GuideTabInfo(
    val label: String,
    val icon: ImageVector,
    val eyebrow: String,
    val title: String,
    val summary: String,
    val bullets: List<String>,
    val tint: Color,
    val tintBackground: Color,
)

private val guideTabs = listOf(
    GuideTabInfo(
        label = "Сегодня",
        icon = AppIcons.Home,
        eyebrow = "ПЛАН НА ДЕНЬ",
        title = "План на сегодня",
        summary = "Главный экран: что делать сегодня.",
        bullets = listOf(
            "Основное занятие дня и продолжение курса",
            "Следующие задачи и рекомендация песни",
            "Аватар в правом углу открывает настройки",
        ),
        tint = YColors.ClayDark,
        tintBackground = YColors.ClaySoft,
    ),
    GuideTabInfo(
        label = "Занятия",
        icon = AppIcons.Lessons,
        eyebrow = "ВАШ КУРС",
        title = "Акустика с нуля",
        summary = "Пошаговый путь от первой ноты до игры.",
        bullets = listOf(
            "Нулевой урок + 5 практик: от первой ноты до песни",
            "Пройденные занятия отмечаются в списке",
            "Пункты «Скоро» — анонсы будущих уроков",
        ),
        tint = YColors.OliveDark,
        tintBackground = YColors.OliveSoft,
    ),
    GuideTabInfo(
        label = "Песни",
        icon = AppIcons.Note,
        eyebrow = "БИБЛИОТЕКА",
        title = "Учебные этюды",
        summary = "Оригинальные пьесы для закрепления техники.",
        bullets = listOf(
            "Поиск по названию, технике и аккордам",
            "Фильтры и сортировка по сложности",
            "Каждую песню можно послушать или сыграть",
        ),
        tint = YColors.ClayDark,
        tintBackground = YColors.Sand,
    ),
    GuideTabInfo(
        label = "Прогресс",
        icon = AppIcons.Chart,
        eyebrow = "ВАША ПРАКТИКА",
        title = "Зеркало практики",
        summary = "Реальные минуты занятий, а не рекорды.",
        bullets = listOf(
            "Минуты активной игры за неделю и серия дней",
            "Навыки за 30 дней: ноты, ритм, ровность",
            "Нажмите на навык, чтобы открыть подробности",
        ),
        tint = YColors.OliveDark,
        tintBackground = YColors.OliveSoft,
    ),
    GuideTabInfo(
        label = "Тюнер",
        icon = AppIcons.Tune,
        eyebrow = "НАСТРОЙКА ГИТАРЫ",
        title = "Автотюнер шести струн",
        summary = "Слушает открытую струну и сам узнаёт её.",
        bullets = listOf(
            "Струна определяется автоматически: E2–E4",
            "Частота и отклонение в центах на шкале",
            "Калибровка фона — в настройках по аватару",
        ),
        tint = YColors.ClayDark,
        tintBackground = YColors.ClaySoft,
    ),
)

@Composable
internal fun GuideTabsDemo(selected: Int, visited: Int, compact: Boolean, onSelect: (Int) -> Unit) {
    val shape = RoundedCornerShape(if (compact) 24.dp else 28.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .shadow(if (compact) 4.dp else 6.dp, shape, ambientColor = Color(0x40583A24), spotColor = Color(0x40583A24))
            .background(YColors.Bg, shape)
            .clip(shape)
            .border(1.dp, YColors.Line, shape),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = if (compact) 15.dp else 18.dp, vertical = if (compact) 10.dp else 16.dp),
        ) {
            Crossfade(targetState = selected, animationSpec = tween(210, easing = FastOutSlowInEasing), label = "guideTabInfo") { index ->
                GuideTabInfoPanel(info = guideTabs[index], compact = compact)
            }
        }
        Column(Modifier.fillMaxWidth().background(YColors.TabBarBg)) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(YColors.Line))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (compact) 45.dp else 58.dp)
                    .padding(start = if (compact) 4.dp else 6.dp, end = if (compact) 4.dp else 6.dp),
            ) {
                guideTabs.forEachIndexed { index, tab ->
                    val isSelected = index == selected
                    val wasVisited = visited and (1 shl index) != 0
                    val tint by animateColorAsState(
                        targetValue = if (isSelected) YColors.ClayDark else Color(0xFF8B7E72),
                        animationSpec = tween(170, easing = FastOutSlowInEasing),
                        label = "guideTabTint",
                    )
                    val iconBackground by animateColorAsState(
                        targetValue = if (isSelected) YColors.ClaySoft else Color.Transparent,
                        animationSpec = tween(170, easing = FastOutSlowInEasing),
                        label = "guideTabIconBackground",
                    )
                    Pressable(
                        onClick = { onSelect(index) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        shape = RoundedCornerShape(14.dp),
                        pressScale = 0.94f,
                        description = "Вкладка ${tab.label}",
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(top = if (compact) 0.dp else 5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = if (compact) Arrangement.Center else Arrangement.Top,
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(if (compact) 37.dp else 45.dp)
                                    .height(if (compact) 24.dp else 29.dp)
                                    .background(iconBackground, RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                AppIcon(tab.icon, contentDescription = null, modifier = Modifier.size(if (compact) 18.dp else 21.dp), tint = tint)
                                if (wasVisited && !isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .offset(x = 1.dp, y = (-1).dp)
                                            .size(if (compact) 4.5.dp else 5.5.dp)
                                            .background(YColors.Olive, CircleShape)
                                            .border(1.dp, YColors.TabBarBg, CircleShape),
                                    )
                                }
                            }
                            Spacer(Modifier.height(if (compact) 1.dp else 3.dp))
                            Text(
                                text = tab.label,
                                color = tint,
                                fontFamily = YFonts.Manrope,
                                fontWeight = if (isSelected) FontWeight.W700 else FontWeight.W600,
                                fontSize = if (compact) 8.2.sp else 10.sp,
                                lineHeight = if (compact) 10.sp else 12.sp,
                                letterSpacing = 0.04.sp,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideTabInfoPanel(info: GuideTabInfo, compact: Boolean) {
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(if (compact) 34.dp else 41.dp)
                    .background(info.tintBackground, RoundedCornerShape(if (compact) 11.dp else 13.dp)),
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(info.icon, contentDescription = null, modifier = Modifier.size(if (compact) 18.dp else 22.dp), tint = info.tint)
            }
            Spacer(Modifier.width(if (compact) 10.dp else 12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = info.eyebrow,
                    color = info.tint,
                    fontFamily = YFonts.Manrope,
                    fontWeight = FontWeight.W800,
                    fontSize = if (compact) 7.6.sp else 8.6.sp,
                    lineHeight = 11.sp,
                    letterSpacing = if (compact) 0.88.sp else 1.05.sp,
                    maxLines = 1,
                )
                Text(
                    text = info.title,
                    modifier = Modifier.padding(top = 1.dp),
                    color = YColors.Ink,
                    fontFamily = YFonts.Literata,
                    fontWeight = FontWeight.W500,
                    fontSize = if (compact) 20.sp else 24.sp,
                    lineHeight = if (compact) 23.5.sp else 28.sp,
                    letterSpacing = (-0.36).sp,
                    maxLines = 2,
                )
            }
        }
        Text(
            text = info.summary,
            modifier = Modifier.padding(top = if (compact) 6.dp else 9.dp),
            color = YColors.Ink2,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W600,
            fontSize = if (compact) 10.8.sp else 12.2.sp,
            lineHeight = if (compact) 15.4.sp else 18.sp,
        )
        Column(
            modifier = Modifier.padding(top = if (compact) 7.dp else 11.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 7.dp),
        ) {
            info.bullets.forEach { bullet ->
                Row(verticalAlignment = Alignment.Top) {
                    Box(
                        modifier = Modifier
                            .padding(top = if (compact) 4.6.dp else 5.8.dp)
                            .size(if (compact) 4.5.dp else 5.dp)
                            .background(info.tint, CircleShape),
                    )
                    Spacer(Modifier.width(if (compact) 7.dp else 9.dp))
                    Text(
                        text = bullet,
                        color = YColors.Ink2,
                        fontFamily = YFonts.Manrope,
                        fontWeight = FontWeight.W500,
                        fontSize = if (compact) 10.4.sp else 11.7.sp,
                        lineHeight = if (compact) 14.6.sp else 17.sp,
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 05 — Feedback: tap each grading colour and each end-of-lesson action.
// ---------------------------------------------------------------------------------------------

private data class GuideGradeInfo(
    val label: String,
    val color: Color,
    val textColor: Color,
    val title: String,
    val detail: String,
    val bit: Int,
)

private val guideGrades = listOf(
    GuideGradeInfo(
        label = "Верно",
        color = YColors.GradeGood,
        textColor = YColors.Cream,
        title = "Зелёный — верно и в темп",
        detail = "Нужная нота или удар прозвучали вовремя. Такой токен идёт в зачёт.",
        bit = GuideProgress.GradeGood,
    ),
    GuideGradeInfo(
        label = "Неточно",
        color = YColors.GradeAlmost,
        textColor = YColors.Ink,
        title = "Оранжевый — верно, но не точно",
        detail = "Нота верная, но не в темп — или звук слышен, а нота распознана неуверенно.",
        bit = GuideProgress.GradeAlmost,
    ),
    GuideGradeInfo(
        label = "Ошибка",
        color = YColors.GradeBad,
        textColor = YColors.Cream,
        title = "Красный — ошибка или пропуск",
        detail = "Уверенно не та нота, не тот удар или пропуск в нужный момент.",
        bit = GuideProgress.GradeBad,
    ),
)

private data class GuideActionInfo(
    val label: String,
    val icon: ImageVector,
    val detail: String,
)

private val guideActions = listOf(
    GuideActionInfo(
        label = "С начала",
        icon = AppIcons.Repeat,
        detail = "«С начала» — вернуться к первой доле, исходному темпу и включённому метроному.",
    ),
    GuideActionInfo(
        label = "Итог",
        icon = AppIcons.Check,
        detail = "«Итог» — завершить занятие и открыть результат с разбором сыгранного.",
    ),
    GuideActionInfo(
        label = "Назад",
        icon = AppIcons.ChevronLeft,
        detail = "«Назад» — выйти к списку занятий или песен; звук и занятие остановятся.",
    ),
)

@Composable
internal fun GuideFeedbackDemo(
    openedMask: Int,
    selectedGrade: Int,
    selectedAction: Int,
    compact: Boolean,
    onOpenGrade: (Int, Int) -> Unit,
    onAction: (Int) -> Unit,
) {
    val shape = RoundedCornerShape(if (compact) 23.dp else 27.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(if (compact) 4.dp else 6.dp, shape, ambientColor = Color(0x40583A24), spotColor = Color(0x40583A24))
            .background(YColors.Surface, shape)
            .border(1.dp, YColors.Line, shape)
            .padding(horizontal = if (compact) 12.dp else 16.dp, vertical = if (compact) 8.dp else 14.dp),
    ) {
        if (!compact) {
            Text(
                text = "ЧТО ОЗНАЧАЕТ ЦВЕТ",
                color = YColors.ClayDark,
                fontFamily = YFonts.Manrope,
                fontWeight = FontWeight.W800,
                fontSize = 8.4.sp,
                lineHeight = 11.sp,
                letterSpacing = 1.12.sp,
                maxLines = 1,
            )
            Spacer(Modifier.height(7.dp))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Top,
        ) {
            guideGrades.forEachIndexed { index, grade ->
                val active = selectedGrade == index
                val opened = openedMask and grade.bit != 0
                val token = if (compact) 41.dp else 53.dp
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(token + 8.dp), contentAlignment = Alignment.Center) {
                        if (active) {
                            Box(
                                Modifier
                                    .matchParentSize()
                                    .border(if (opened) 1.8.dp else 1.dp, if (opened) grade.color else YColors.LineStrong, CircleShape),
                            )
                        }
                        Pressable(
                            onClick = { onOpenGrade(index, grade.bit) },
                            modifier = Modifier
                                .size(token)
                                .background(grade.color, CircleShape),
                            shape = CircleShape,
                            pressScale = 0.90f,
                            description = "Цвет оценки: ${grade.label}",
                        ) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                when (index) {
                                    0 -> AppIcon(AppIcons.Check, contentDescription = null, modifier = Modifier.size(if (compact) 20.dp else 25.dp), tint = grade.textColor)
                                    1 -> Text("!", color = grade.textColor, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W800, fontSize = if (compact) 21.sp else 26.sp, lineHeight = if (compact) 22.sp else 27.sp)
                                    else -> AppIcon(AppIcons.Close, contentDescription = null, modifier = Modifier.size(if (compact) 18.dp else 23.dp), tint = grade.textColor)
                                }
                            }
                        }
                    }
                    Text(
                        text = grade.label,
                        modifier = Modifier.padding(top = if (compact) 2.dp else 4.dp),
                        color = when (index) {
                            0 -> YColors.OliveDark
                            1 -> Color(0xFF79501C)
                            else -> Color(0xFF8E302B)
                        },
                        fontFamily = YFonts.Manrope,
                        fontWeight = FontWeight.W700,
                        fontSize = if (compact) 9.2.sp else 10.2.sp,
                        lineHeight = 13.sp,
                        maxLines = 1,
                    )
                }
            }
        }
        Spacer(Modifier.height(if (compact) 4.dp else 8.dp))
        val selectedInfo = guideGrades.getOrNull(selectedGrade)
        val captionBg by animateColorAsState(
            targetValue = when (selectedGrade) {
                0 -> YColors.OliveSoft
                1 -> Color(0xFFF8EAD3)
                2 -> YColors.ClaySoft
                else -> YColors.Surface2
            },
            animationSpec = tween(180, easing = FastOutSlowInEasing),
            label = "gradeCaptionBackground",
        )
        val captionTitleColor = when (selectedGrade) {
            0 -> YColors.OliveDark
            1 -> Color(0xFF79501C)
            2 -> Color(0xFF8E302B)
            else -> YColors.Ink2
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = if (compact) 47.dp else 63.dp)
                .background(captionBg, RoundedCornerShape(if (compact) 14.dp else 17.dp))
                .padding(horizontal = if (compact) 10.dp else 13.dp, vertical = if (compact) 6.dp else 9.dp),
        ) {
            Crossfade(targetState = selectedGrade, animationSpec = tween(160), label = "gradeCaption") { selected ->
                val info = guideGrades.getOrNull(selected)
                Column {
                    Text(
                        text = info?.title ?: "Что скажет цвет?",
                        color = if (info == null) YColors.Ink2 else captionTitleColor,
                        fontFamily = YFonts.Manrope,
                        fontWeight = FontWeight.W800,
                        fontSize = if (compact) 10.1.sp else 11.4.sp,
                        lineHeight = if (compact) 13.5.sp else 15.5.sp,
                        maxLines = 1,
                    )
                    Text(
                        text = info?.detail ?: "Коснитесь каждого кружка — и узнаете, как микрофон оценивает вашу игру.",
                        modifier = Modifier.padding(top = if (compact) 1.dp else 2.dp),
                        color = YColors.Ink2,
                        fontFamily = YFonts.Manrope,
                        fontWeight = FontWeight.W500,
                        fontSize = if (compact) 9.4.sp else 10.8.sp,
                        lineHeight = if (compact) 13.sp else 15.8.sp,
                        maxLines = 2,
                    )
                }
            }
        }
        Spacer(Modifier.height(if (compact) 5.dp else 10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(YColors.Sand.copy(alpha = 0.78f), RoundedCornerShape(if (compact) 14.dp else 16.dp))
                .padding(horizontal = if (compact) 8.dp else 10.dp, vertical = if (compact) 5.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 22.dp else 26.dp)
                    .background(YColors.Surface, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(AppIcons.ArrowRight, contentDescription = null, modifier = Modifier.size(if (compact) 11.dp else 13.dp), tint = YColors.ClayDark)
            }
            Spacer(Modifier.width(if (compact) 7.dp else 9.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "ПОДСКАЗКА «ДАЛЕЕ»",
                    color = YColors.ClayDark,
                    fontFamily = YFonts.Manrope,
                    fontWeight = FontWeight.W800,
                    fontSize = if (compact) 7.2.sp else 8.sp,
                    lineHeight = 10.sp,
                    letterSpacing = if (compact) 0.78.sp else 0.94.sp,
                    maxLines = 1,
                )
                Text(
                    text = "За одну долю до смены аккорда под текущей схемой появится следующий.",
                    modifier = Modifier.padding(top = 1.dp),
                    color = YColors.Ink2,
                    fontFamily = YFonts.Manrope,
                    fontWeight = FontWeight.W500,
                    fontSize = if (compact) 9.1.sp else 10.2.sp,
                    lineHeight = if (compact) 12.4.sp else 14.4.sp,
                    maxLines = 2,
                )
            }
        }
        Spacer(Modifier.height(if (compact) 5.dp else 10.dp))
        if (!compact) {
            Text(
                text = "УПРАВЛЕНИЕ ЗАНЯТИЕМ",
                color = YColors.ClayDark,
                fontFamily = YFonts.Manrope,
                fontWeight = FontWeight.W800,
                fontSize = 8.4.sp,
                lineHeight = 11.sp,
                letterSpacing = 1.12.sp,
                maxLines = 1,
            )
            Spacer(Modifier.height(6.dp))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
        ) {
            guideActions.forEachIndexed { index, action ->
                val active = selectedAction == index
                val background by animateColorAsState(
                    targetValue = if (active) YColors.ClaySoft else YColors.Bg.copy(alpha = 0.72f),
                    animationSpec = tween(180, easing = FastOutSlowInEasing),
                    label = "guideActionBackground",
                )
                val outline by animateColorAsState(
                    targetValue = if (active) YColors.ClayDark.copy(alpha = 0.38f) else YColors.LineStrong,
                    animationSpec = tween(180, easing = FastOutSlowInEasing),
                    label = "guideActionOutline",
                )
                val tint = if (active) YColors.ClayDark else YColors.Ink2
                val buttonShape = RoundedCornerShape(100.dp)
                Pressable(
                    onClick = { onAction(index) },
                    modifier = Modifier
                        .weight(1f)
                        .height(if (compact) 34.dp else 40.dp)
                        .background(background, buttonShape)
                        .border(1.dp, outline, buttonShape),
                    shape = buttonShape,
                    pressScale = 0.96f,
                    description = "Кнопка занятия: ${action.label}",
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        AppIcon(action.icon, contentDescription = null, modifier = Modifier.size(if (compact) 13.dp else 15.dp), tint = tint)
                        Spacer(Modifier.width(if (compact) 3.dp else 5.dp))
                        Text(
                            text = action.label,
                            color = tint,
                            fontFamily = YFonts.Manrope,
                            fontWeight = FontWeight.W700,
                            fontSize = if (compact) 9.8.sp else 11.sp,
                            lineHeight = 14.sp,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(if (compact) 4.dp else 7.dp))
        Crossfade(targetState = selectedAction, animationSpec = tween(160), label = "guideActionHint") { selected ->
            val detail = guideActions.getOrNull(selected)?.detail ?: "Нажмите на любую из трёх кнопок — расскажем, за что она отвечает."
            Text(
                text = detail,
                modifier = Modifier.fillMaxWidth().heightIn(min = if (compact) 21.dp else 0.dp),
                color = if (selected < 0) YColors.Muted else YColors.Ink2,
                fontFamily = YFonts.Manrope,
                fontWeight = FontWeight.W500,
                fontSize = if (compact) 9.2.sp else 10.4.sp,
                lineHeight = if (compact) 12.6.sp else 15.sp,
                maxLines = 2,
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 06 — Orientation: an animated schematic that reflows when turned.
// ---------------------------------------------------------------------------------------------

@Composable
internal fun GuideOrientationDemo(mockLandscape: Boolean, compact: Boolean, onToggle: () -> Unit) {
    val shape = RoundedCornerShape(if (compact) 24.dp else 28.dp)
    val targetW = if (mockLandscape) (if (compact) 222.dp else 288.dp) else (if (compact) 96.dp else 148.dp)
    val targetH = if (mockLandscape) (if (compact) 138.dp else 182.dp) else (if (compact) 150.dp else 248.dp)
    val frameW by animateDpAsState(targetW, tween(430, easing = FastOutSlowInEasing), label = "guideMockWidth")
    val frameH by animateDpAsState(targetH, tween(430, easing = FastOutSlowInEasing), label = "guideMockHeight")
    val frameShape = RoundedCornerShape(if (compact) 21.dp else 28.dp)
    val innerShape = RoundedCornerShape(if (compact) 18.dp else 24.dp)
    val accent by animateColorAsState(if (mockLandscape) YColors.OliveDark else YColors.ClayDark, tween(260), label = "orientationAccent")
    val accentBackground by animateColorAsState(if (mockLandscape) YColors.OliveSoft else YColors.ClaySoft, tween(260), label = "orientationBackground")
    val buttonShape = RoundedCornerShape(100.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .shadow(if (compact) 4.dp else 6.dp, shape, ambientColor = Color(0x40583A24), spotColor = Color(0x40583A24))
            .background(YColors.Surface, shape)
            .border(1.dp, YColors.Line, shape),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = if (compact) 8.dp else 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Row(
                modifier = Modifier
                    .height(if (compact) 23.dp else 27.dp)
                    .background(accentBackground, RoundedCornerShape(100.dp))
                    .padding(horizontal = if (compact) 9.dp else 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(Modifier.size(5.dp).background(if (mockLandscape) YColors.Olive else YColors.Clay, CircleShape))
                Text(
                    text = if (mockLandscape) "Ландшафт · меню слева" else "Портрет · меню внизу",
                    color = accent,
                    fontFamily = YFonts.Manrope,
                    fontWeight = FontWeight.W700,
                    fontSize = if (compact) 8.8.sp else 9.7.sp,
                    lineHeight = 13.sp,
                    letterSpacing = 0.12.sp,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.height(if (compact) 6.dp else 11.dp))
            Box(
                modifier = Modifier
                    .size(frameW, frameH)
                    .shadow(
                        elevation = if (compact) 6.dp else 9.dp,
                        shape = frameShape,
                        ambientColor = Color(0x66352718),
                        spotColor = Color(0x66352718),
                    )
                    .background(YColors.Ink, frameShape)
                    .padding(if (compact) 3.5.dp else 4.5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(innerShape)
                        .background(YColors.Bg),
                ) {
                    Crossfade(targetState = mockLandscape, animationSpec = tween(280), label = "orientationSchematic") { land ->
                        OrientationMockScreen(landscape = land, modifier = Modifier.fillMaxSize())
                    }
                }
            }
            Spacer(Modifier.height(if (compact) 7.dp else 12.dp))
            Pressable(
                onClick = onToggle,
                modifier = Modifier
                    .height(if (compact) 34.dp else 44.dp)
                    .background(accentBackground, buttonShape)
                    .border(1.dp, accent.copy(alpha = 0.22f), buttonShape),
                shape = buttonShape,
                pressScale = 0.96f,
                description = "Повернуть макет телефона",
            ) {
                Row(
                    modifier = Modifier.fillMaxHeight().padding(horizontal = if (compact) 12.dp else 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    AppIcon(
                        icon = AppIcons.Rotate,
                        contentDescription = null,
                        modifier = Modifier
                            .size(if (compact) 13.dp else 16.dp)
                            .graphicsLayer { rotationZ = if (mockLandscape) 180f else 0f },
                        tint = accent,
                    )
                    Spacer(Modifier.width(if (compact) 5.dp else 7.dp))
                    Text(
                        text = if (mockLandscape) "Вернуть портрет" else "Повернуть макет",
                        color = accent,
                        fontFamily = YFonts.Manrope,
                        fontWeight = FontWeight.W700,
                        fontSize = if (compact) 10.sp else 11.6.sp,
                        lineHeight = 15.sp,
                        letterSpacing = 0.08.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun OrientationMockScreen(landscape: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        if (landscape) drawLandscapeSchematic() else drawPortraitSchematic()
    }
}

private fun DrawScope.drawPortraitSchematic() {
    val w = size.width
    val h = size.height
    val ink = YColors.Ink
    val clay = YColors.Clay
    val clayDark = YColors.ClayDark
    val cream = YColors.CreamSoft
    val muted = Color(0xFF8B7E72)
    val one = 1.dp.toPx()
    fun rr(color: Color, x: Float, y: Float, ww: Float, hh: Float, r: Float) {
        drawRoundRect(color = color, topLeft = Offset(x, y), size = Size(ww, hh), cornerRadius = CornerRadius(r, r))
    }

    // Brand row.
    val markC = Offset(w * 0.115f, h * 0.068f)
    val markR = w * 0.033f
    drawCircle(ink, radius = markR, center = markC)
    drawArc(clay, -90f, 180f, useCenter = true, topLeft = Offset(markC.x - markR, markC.y - markR), size = Size(markR * 2f, markR * 2f))
    drawCircle(YColors.Bg, radius = markR * 0.36f, center = markC)
    rr(ink, w * 0.16f, h * 0.058f, w * 0.33f, h * 0.021f, h * 0.0105f)
    drawCircle(YColors.ClaySoft, radius = w * 0.045f, center = Offset(w * 0.875f, h * 0.068f))
    drawCircle(clay.copy(alpha = 0.35f), radius = w * 0.045f, center = Offset(w * 0.875f, h * 0.068f), style = Stroke(0.7.dp.toPx()))

    // Heading on the paper.
    rr(muted.copy(alpha = 0.58f), w * 0.105f, h * 0.132f, w * 0.25f, h * 0.012f, h * 0.006f)
    rr(ink, w * 0.10f, h * 0.165f, w * 0.59f, h * 0.031f, h * 0.010f)

    // Today card.
    val cX = w * 0.075f
    val cW = w * 0.85f
    val cT = h * 0.235f
    val cH = h * 0.475f
    val cR = w * 0.085f
    rr(ink.copy(alpha = 0.055f), cX + w * 0.008f, cT + h * 0.012f, cW, cH, cR)
    rr(YColors.Surface, cX, cT, cW, cH, cR)
    drawRoundRect(color = YColors.Line, topLeft = Offset(cX, cT), size = Size(cW, cH), cornerRadius = CornerRadius(cR, cR), style = Stroke(0.8.dp.toPx()))
    val ix = cX + cW * 0.085f
    val iw = cW * 0.83f
    rr(clayDark, ix, cT + cH * 0.085f, iw * 0.33f, h * 0.0105f, h * 0.015f)
    drawCircle(clay, radius = h * 0.007f, center = Offset(ix + iw * 0.33f + w * 0.07f, cT + cH * 0.085f + h * 0.005f))
    rr(ink, ix, cT + cH * 0.165f, iw * 0.68f, h * 0.019f, h * 0.012f)
    rr(ink, ix, cT + cH * 0.235f, iw * 0.43f, h * 0.019f, h * 0.012f)
    rr(muted.copy(alpha = 0.48f), ix, cT + cH * 0.34f, iw * 0.92f, h * 0.0105f, h * 0.015f)
    rr(muted.copy(alpha = 0.32f), ix, cT + cH * 0.395f, iw * 0.72f, h * 0.0105f, h * 0.015f)

    val gap = iw * 0.028f
    val barW = (iw - gap * 4f) / 5f
    for (i in 0 until 5) {
        rr(
            when (i) {
                0 -> clay
                1 -> clay.copy(alpha = 0.55f)
                2 -> YColors.Track.copy(alpha = 0.85f)
                else -> YColors.Track.copy(alpha = 0.55f)
            },
            ix + i * (barW + gap),
            cT + cH * 0.49f,
            barW,
            h * 0.011f,
            h * 0.006f,
        )
    }
    val btnT = cT + cH * 0.63f
    val btnH = h * 0.058f
    rr(clayDark.copy(alpha = 0.32f), ix, btnT + h * 0.008f, iw, btnH, btnH / 2f)
    rr(clayDark, ix, btnT, iw, btnH, btnH / 2f)
    val labelW = iw * 0.44f
    rr(cream, ix + (iw - labelW) / 2f - h * 0.018f, btnT + btnH * 0.42f, labelW, h * 0.015f, h * 0.012f)
    val arrowX = ix + (iw + labelW) / 2f - h * 0.004f
    val arrowY = btnT + btnH * 0.50f
    drawLine(cream, Offset(arrowX, arrowY), Offset(arrowX + h * 0.027f, arrowY), 1.3.dp.toPx(), cap = StrokeCap.Round)
    drawLine(cream, Offset(arrowX + h * 0.018f, arrowY - h * 0.012f), Offset(arrowX + h * 0.029f, arrowY), 1.3.dp.toPx(), cap = StrokeCap.Round)
    drawLine(cream, Offset(arrowX + h * 0.018f, arrowY + h * 0.012f), Offset(arrowX + h * 0.029f, arrowY), 1.3.dp.toPx(), cap = StrokeCap.Round)

    // Next tasks peek under the card.
    rr(ink.copy(alpha = 0.82f), w * 0.105f, h * 0.755f, w * 0.32f, h * 0.017f, h * 0.011f)
    val taskY = h * 0.835f
    drawCircle(YColors.ClaySoft, radius = h * 0.024f, center = Offset(w * 0.13f, taskY))
    drawCircle(clay, radius = h * 0.008f, center = Offset(w * 0.13f, taskY))
    rr(ink.copy(alpha = 0.75f), w * 0.175f, taskY - h * 0.016f, w * 0.42f, h * 0.014f, h * 0.010f)
    rr(muted.copy(alpha = 0.40f), w * 0.175f, taskY + h * 0.009f, w * 0.25f, h * 0.010f, h * 0.008f)

    // Bottom tab bar.
    val navTop = h * 0.885f
    val navH = h - navTop
    drawRect(YColors.TabBarBg, Offset(0f, navTop), Size(w, navH))
    drawLine(YColors.Line, Offset(0f, navTop), Offset(w, navTop), 1.dp.toPx())
    val pillW = w * 0.13f
    val pillH = h * 0.050f
    val iconY = navTop + navH * 0.36f
    val labelY = navTop + navH * 0.68f
    for (i in 0..4) {
        val cx = w * (0.10f + i * 0.20f)
        val active = i == 0
        if (active) rr(YColors.ClaySoft, cx - pillW / 2f, iconY - pillH / 2f, pillW, pillH, pillH / 2f)
        val tint = if (active) clayDark else muted
        // Icons are deliberately replaced by simple text-like dashes; no tiny pictograms.
        val dashW = w * 0.095f
        val dashH = h * 0.011f
        rr(tint, cx - dashW / 2f, iconY - dashH / 2f, dashW, dashH, dashH / 2f)
        rr(tint.copy(alpha = if (active) 1f else 0.8f), cx - w * 0.043f, labelY, w * 0.086f, h * 0.008f, h * 0.006f)
    }
}

private fun DrawScope.drawLandscapeSchematic() {
    val w = size.width
    val h = size.height
    val ink = YColors.Ink
    val clay = YColors.Clay
    val clayDark = YColors.ClayDark
    val cream = YColors.CreamSoft
    val muted = Color(0xFF8B7E72)
    val unit = h / 138f
    fun rr(color: Color, x: Float, y: Float, ww: Float, hh: Float, r: Float) {
        drawRoundRect(color = color, topLeft = Offset(x, y), size = Size(ww, hh), cornerRadius = CornerRadius(r, r))
    }

    // Left navigation rail.
    val railW = w * 0.158f
    drawRect(YColors.TabBarBg, Offset(0f, 0f), Size(railW, h))
    drawLine(YColors.LineStrong, Offset(railW, 0f), Offset(railW, h), 1.dp.toPx())
    val pillW = railW * 0.64f
    val pillH = unit * 14.5f
    for (i in 0..4) {
        val cy = h * (0.145f + i * 0.178f)
        val active = i == 0
        if (active) rr(YColors.ClaySoft, railW / 2f - pillW / 2f, cy - pillH / 2f, pillW, pillH, unit * 5.5f)
        val tint = if (active) clayDark else muted
        val cx = railW / 2f
        // Menu entries use the same anonymous placeholder language as the copy: plain dashes.
        val dashW = railW * 0.40f
        val dashH = unit * 2.0f
        rr(tint, cx - dashW / 2f, cy - dashH / 2f, dashW, dashH, dashH / 2f)
        rr(tint.copy(alpha = if (active) 1f else 0.8f), cx - railW * 0.20f, cy + pillH * 0.52f + unit * 1.4f, railW * 0.40f, unit * 1.65f, unit * 0.825f)
    }

    // Content header.
    val left = railW + w * 0.055f
    val right = w - w * 0.052f
    val contentW = right - left
    val markC = Offset(left + unit * 3.7f, h * 0.086f)
    drawCircle(ink, radius = unit * 3.4f, center = markC)
    drawArc(clay, -90f, 180f, useCenter = true, topLeft = Offset(markC.x - unit * 3.4f, markC.y - unit * 3.4f), size = Size(unit * 6.8f, unit * 6.8f))
    drawCircle(YColors.Bg, radius = unit * 1.2f, center = markC)
    rr(ink, left + unit * 8.8f, h * 0.086f - unit * 1.7f, contentW * 0.275f, unit * 3.5f, unit * 1.4f)
    drawCircle(YColors.ClaySoft, radius = unit * 4.25f, center = Offset(right - unit * 4.25f, h * 0.086f))
    drawCircle(clay.copy(alpha = 0.35f), radius = unit * 4.25f, center = Offset(right - unit * 4.25f, h * 0.086f), style = Stroke(0.7.dp.toPx()))

    // Left column: heading and a short task list.
    val leftColW = contentW * 0.37f
    rr(muted.copy(alpha = 0.58f), left, h * 0.205f, leftColW * 0.60f, unit * 2.4f, unit * 1.2f)
    rr(ink, left, h * 0.247f, leftColW * 0.92f, unit * 6.0f, unit * 2.1f)
    rr(clayDark.copy(alpha = 0.88f), left, h * 0.398f, leftColW * 0.43f, unit * 2.1f, unit * 1.5f)
    for (row in 0..1) {
        val rowCy = h * (if (row == 0) 0.485f else 0.625f)
        val circleBg = if (row == 0) YColors.ClaySoft else YColors.OliveSoft
        val dotColor = if (row == 0) clay else YColors.Olive
        drawCircle(circleBg, radius = unit * 5.2f, center = Offset(left + unit * 5.2f, rowCy))
        drawCircle(dotColor, radius = unit * 1.8f, center = Offset(left + unit * 5.2f, rowCy))
        val tx = left + unit * 13.5f
        rr(ink.copy(alpha = 0.78f), tx, rowCy - unit * 3.2f, leftColW * (if (row == 0) 0.72f else 0.60f), unit * 2.7f, unit * 1.3f)
        rr(muted.copy(alpha = 0.42f), tx, rowCy + unit * 1.4f, leftColW * (if (row == 0) 0.52f else 0.44f), unit * 1.9f, unit * 0.95f)
    }

    // Right column: the main lesson card reflows beside the tasks.
    val gap = contentW * 0.048f
    val cX = left + leftColW + gap
    val cW = right - cX
    val cT = h * 0.205f
    val cH = h * 0.742f
    val cR = unit * 9f
    rr(ink.copy(alpha = 0.055f), cX + unit * 1.2f, cT + unit * 2.2f, cW, cH, cR)
    rr(YColors.Surface, cX, cT, cW, cH, cR)
    drawRoundRect(YColors.Line, Offset(cX, cT), Size(cW, cH), CornerRadius(cR, cR), style = Stroke(0.8.dp.toPx()))
    val ix = cX + cW * 0.085f
    val iw = cW * 0.83f
    rr(clayDark, ix, cT + cH * 0.085f, iw * 0.34f, unit * 2.2f, unit * 1.2f)
    drawCircle(clay, radius = unit * 1.35f, center = Offset(ix + iw * 0.34f + unit * 3.1f, cT + cH * 0.085f + unit * 1.1f))
    rr(ink, ix, cT + cH * 0.165f, iw * 0.66f, unit * 4.3f, unit * 1.8f)
    rr(ink, ix, cT + cH * 0.245f, iw * 0.43f, unit * 4.3f, unit * 1.8f)
    rr(muted.copy(alpha = 0.48f), ix, cT + cH * 0.35f, iw * 0.92f, unit * 2.2f, unit * 1.2f)
    rr(muted.copy(alpha = 0.32f), ix, cT + cH * 0.412f, iw * 0.70f, unit * 2.2f, unit * 1.2f)
    val bGap = iw * 0.028f
    val barW = (iw - bGap * 4f) / 5f
    for (i in 0 until 5) {
        rr(
            when (i) {
                0 -> clay
                1 -> clay.copy(alpha = 0.55f)
                else -> YColors.Track.copy(alpha = if (i == 2) 0.85f else 0.55f)
            },
            ix + i * (barW + bGap),
            cT + cH * 0.51f,
            barW,
            unit * 2.3f,
            unit * 1.15f,
        )
    }
    val btnT = cT + cH * 0.68f
    val btnH = unit * 14.5f
    rr(clayDark.copy(alpha = 0.30f), ix, btnT + unit * 1.5f, iw, btnH, btnH / 2f)
    rr(clayDark, ix, btnT, iw, btnH, btnH / 2f)
    val labelW = iw * 0.46f
    rr(cream, ix + (iw - labelW) / 2f - unit * 3.2f, btnT + btnH * 0.44f, labelW, unit * 2.8f, unit * 1.4f)
    val arrowX = ix + (iw + labelW) / 2f - unit * 0.5f
    val arrowY = btnT + btnH * 0.5f
    drawLine(cream, Offset(arrowX, arrowY), Offset(arrowX + unit * 4.0f, arrowY), 1.2.dp.toPx(), cap = StrokeCap.Round)
    drawLine(cream, Offset(arrowX + unit * 2.8f, arrowY - unit * 1.8f), Offset(arrowX + unit * 4.3f, arrowY), 1.2.dp.toPx(), cap = StrokeCap.Round)
    drawLine(cream, Offset(arrowX + unit * 2.8f, arrowY + unit * 1.8f), Offset(arrowX + unit * 4.3f, arrowY), 1.2.dp.toPx(), cap = StrokeCap.Round)
}

// Fix the unused-import warning for text alignment in older Compose baselines while keeping
// the guide's custom token labels explicit about their centre alignment.
@Suppress("unused")
private val guideCenteredLabel: TextAlign = TextAlign.Center
