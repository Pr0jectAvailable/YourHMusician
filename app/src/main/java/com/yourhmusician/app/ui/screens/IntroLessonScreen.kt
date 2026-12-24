package com.yourhmusician.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yourhmusician.app.content.ChordTimeline
import com.yourhmusician.app.content.StudioContent
import com.yourhmusician.app.ui.StudioViewModel
import com.yourhmusician.app.ui.components.AppIcon
import com.yourhmusician.app.ui.components.ChordDiagram
import com.yourhmusician.app.ui.components.DiagramToken
import com.yourhmusician.app.ui.components.PickingDiagram
import com.yourhmusician.app.ui.components.PickingMode
import com.yourhmusician.app.ui.components.Pressable
import com.yourhmusician.app.ui.icons.AppIcons
import com.yourhmusician.app.ui.theme.YColors
import com.yourhmusician.app.ui.theme.YFonts

private const val INTRO_PAGES = 8

private val introNextLabels = listOf(
    "Начать: буквы нот",
    "Дальше: названия аккордов",
    "Дальше: лады",
    "Дальше: схема аккорда",
    "Дальше: пример Am",
    "Дальше: струны и пальцы",
    "Дальше: экран приложения",
    "Готово — к занятиям",
)

/**
 * Lesson 00 is a readable primer, not a microphone exercise. It can be left at any moment with
 * «Пропустить урок»; the ViewModel then stores an unscored, zero-minute completion record.
 */
@Composable
fun IntroLessonScreen(vm: StudioViewModel, compact: Boolean) {
    var page by rememberSaveable { mutableIntStateOf(0) }

    BackHandler {
        if (page > 0) page-- else vm.handleBack()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(YColors.Bg)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = if (compact) 22.dp else 22.dp, vertical = if (compact) 2.dp else 4.dp),
    ) {
        IntroTopBar(
            compact = compact,
            onExit = { vm.handleBack() },
            onSkip = vm::completeIntroLesson,
        )
        IntroProgress(page = page, compact = compact)
        Crossfade(
            targetState = page,
            modifier = Modifier.fillMaxWidth().weight(1f),
            animationSpec = tween(220, easing = FastOutSlowInEasing),
            label = "introLessonPage",
        ) { current ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 570.dp)
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(top = if (compact) 6.dp else 10.dp, bottom = if (compact) 8.dp else 16.dp),
                ) {
                    when (current) {
                        0 -> IntroWelcomePage(compact)
                        1 -> IntroNoteLettersPage(compact)
                        2 -> IntroChordNamesPage(compact)
                        3 -> IntroFretsPage(compact)
                        4 -> IntroChordDiagramPage(compact)
                        5 -> IntroAmExamplePage(compact)
                        6 -> IntroStringsAndFingersPage(compact)
                        else -> IntroRealAppPage(compact)
                    }
                }
            }
        }
        IntroFooter(
            compact = compact,
            page = page,
            onPrevious = { if (page > 0) page-- },
            onNext = {
                if (page == INTRO_PAGES - 1) vm.completeIntroLesson() else page++
            },
        )
    }
}

@Composable
private fun IntroTopBar(compact: Boolean, onExit: () -> Unit, onSkip: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().height(if (compact) 32.dp else 42.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val backSize = if (compact) 30.dp else 36.dp
        Pressable(
            onClick = onExit,
            modifier = Modifier.size(backSize).background(YColors.Surface, CircleShape).border(1.dp, YColors.LineStrong, CircleShape),
            shape = CircleShape,
            pressScale = 0.93f,
            description = "Выйти из нулевого урока без завершения",
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                AppIcon(AppIcons.ChevronLeft, contentDescription = null, modifier = Modifier.size(if (compact) 16.dp else 18.dp), tint = YColors.Ink2)
            }
        }
        Spacer(Modifier.width(if (compact) 9.dp else 11.dp))
        Text(
            text = "ЗАНЯТИЕ 00 · ТЕОРИЯ",
            modifier = Modifier.weight(1f),
            color = YColors.Ink2,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W800,
            fontSize = if (compact) 8.2.sp else 9.sp,
            lineHeight = 12.sp,
            letterSpacing = if (compact) 0.92.sp else 1.08.sp,
            maxLines = 1,
        )
        val pill = RoundedCornerShape(100.dp)
        Pressable(
            onClick = onSkip,
            modifier = Modifier
                .height(if (compact) 30.dp else 34.dp)
                .background(YColors.ClaySoft, pill)
                .border(1.dp, YColors.ClayDark.copy(alpha = 0.18f), pill),
            shape = pill,
            pressScale = 0.95f,
            description = "Пропустить урок и отметить его пройденным",
        ) {
            Row(
                modifier = Modifier.fillMaxHeight().padding(horizontal = if (compact) 10.dp else 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "Пропустить урок",
                    color = YColors.ClayDark,
                    fontFamily = YFonts.Manrope,
                    fontWeight = FontWeight.W700,
                    fontSize = if (compact) 9.6.sp else 10.5.sp,
                    lineHeight = 14.sp,
                    maxLines = 1,
                )
                AppIcon(AppIcons.ArrowRight, contentDescription = null, modifier = Modifier.size(if (compact) 11.dp else 12.dp), tint = YColors.ClayDark)
            }
        }
    }
}

@Composable
private fun IntroProgress(page: Int, compact: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = if (compact) 3.dp else 6.dp).height(if (compact) 14.dp else 17.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            repeat(INTRO_PAGES) { index ->
                val active = index <= page
                Box(
                    Modifier
                        .weight(1f)
                        .height(if (compact) 3.dp else 4.dp)
                        .background(
                            if (index == page) YColors.ClayDark else if (active) YColors.Clay.copy(alpha = 0.42f) else YColors.Track,
                            RoundedCornerShape(10.dp),
                        ),
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = "ШАГ ${page + 1} ИЗ $INTRO_PAGES",
            color = YColors.Muted,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W800,
            fontSize = if (compact) 7.8.sp else 8.4.sp,
            lineHeight = 11.sp,
            letterSpacing = 0.92.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun IntroFooter(compact: Boolean, page: Int, onPrevious: () -> Unit, onNext: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().height(if (compact) 42.dp else 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (page > 0) {
            val backSize = if (compact) 40.dp else 48.dp
            Pressable(
                onClick = onPrevious,
                modifier = Modifier.size(backSize).background(YColors.Surface, CircleShape).border(1.dp, YColors.LineStrong, CircleShape),
                shape = CircleShape,
                pressScale = 0.93f,
                description = "Предыдущий шаг урока",
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    AppIcon(AppIcons.ChevronLeft, contentDescription = null, modifier = Modifier.size(if (compact) 19.dp else 21.dp), tint = YColors.Ink2)
                }
            }
            Spacer(Modifier.width(if (compact) 9.dp else 10.dp))
        }
        val shape = RoundedCornerShape(if (compact) 15.dp else 18.dp)
        Pressable(
            onClick = onNext,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .shadow(
                    elevation = if (compact) 3.dp else 5.dp,
                    shape = shape,
                    ambientColor = Color(0x55733E27),
                    spotColor = Color(0x55733E27),
                )
                .background(YColors.ClayDark, shape),
            shape = shape,
            pressScale = 0.978f,
            description = introNextLabels[page],
        ) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = if (compact) 12.dp else 14.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = introNextLabels[page],
                    color = YColors.CreamSoft,
                    fontFamily = YFonts.Manrope,
                    fontWeight = FontWeight.W700,
                    fontSize = if (compact) 12.2.sp else 13.8.sp,
                    lineHeight = 18.sp,
                    letterSpacing = 0.06.sp,
                    maxLines = 1,
                )
                Spacer(Modifier.width(8.dp))
                AppIcon(
                    if (page == INTRO_PAGES - 1) AppIcons.Check else AppIcons.ArrowRight,
                    contentDescription = null,
                    modifier = Modifier.size(if (compact) 15.dp else 17.dp),
                    tint = YColors.CreamSoft,
                )
            }
        }
    }
}

@Composable
private fun IntroHeading(compact: Boolean, eyebrow: String, title: String, lead: String) {
    Text(
        text = eyebrow,
        color = YColors.ClayDark,
        fontFamily = YFonts.Manrope,
        fontWeight = FontWeight.W800,
        fontSize = if (compact) 8.4.sp else 9.4.sp,
        lineHeight = 12.sp,
        letterSpacing = if (compact) 1.0.sp else 1.22.sp,
        maxLines = 1,
    )
    Text(
        text = title,
        modifier = Modifier.padding(top = if (compact) 3.dp else 5.dp),
        color = YColors.Ink,
        fontFamily = YFonts.Literata,
        fontWeight = FontWeight.W400,
        fontSize = if (compact) 25.sp else 30.5.sp,
        lineHeight = if (compact) 28.sp else 34.sp,
        letterSpacing = if (compact) (-0.48).sp else (-0.62).sp,
    )
    Text(
        text = lead,
        modifier = Modifier.padding(top = if (compact) 5.dp else 8.dp),
        color = YColors.Ink2,
        fontFamily = YFonts.Manrope,
        fontWeight = FontWeight.W500,
        fontSize = if (compact) 11.6.sp else 13.sp,
        lineHeight = if (compact) 17.2.sp else 20.sp,
    )
}

@Composable
private fun IntroPanel(
    modifier: Modifier = Modifier,
    background: Color = YColors.Surface,
    borderColor: Color = YColors.Line,
    radius: Int = 22,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(radius.dp)
    Box(
        modifier = modifier
            .shadow(if (radius >= 20) 4.dp else 0.dp, shape, ambientColor = Color(0x33583A24), spotColor = Color(0x33583A24))
            .background(background, shape)
            .border(1.dp, borderColor, shape),
    ) { content() }
}

// ---------------------------------------------------------------------------------------------
// 00 · Welcome / contents
// ---------------------------------------------------------------------------------------------

@Composable
private fun IntroWelcomePage(compact: Boolean) {
    IntroHeading(
        compact = compact,
        eyebrow = "00 · ПЕРЕД ПРАКТИКОЙ",
        title = "Как читать аккорды и лады",
        lead = "Сначала — простыми словами о том, что означают буквы, точки и линии. Этот урок без микрофона и оценок: читайте спокойно. Его можно пропустить в любой момент — в курсе он всё равно отметится как пройденный.",
    )
    Spacer(Modifier.height(if (compact) 10.dp else 16.dp))
    val coverShape = RoundedCornerShape(if (compact) 22.dp else 25.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(YColors.Sand.copy(alpha = 0.66f), coverShape)
            .border(1.dp, YColors.Line, coverShape),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = if (compact) 14.dp else 18.dp, end = if (compact) 12.dp else 16.dp, top = if (compact) 10.dp else 16.dp, bottom = if (compact) 10.dp else 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 9.dp)) {
                Text(
                    "В ЭТОМ УРОКЕ",
                    color = YColors.ClayDark,
                    fontFamily = YFonts.Manrope,
                    fontWeight = FontWeight.W800,
                    fontSize = if (compact) 8.sp else 8.8.sp,
                    lineHeight = 11.sp,
                    letterSpacing = 1.05.sp,
                    maxLines = 1,
                )
                IntroTopic(compact, "01", "Буквы нот и аккордов")
                IntroTopic(compact, "02", "Лады и схема аккорда")
                IntroTopic(compact, "03", "Струны и пальцы")
                IntroTopic(compact, "04", "Как это выглядит у нас")
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = "00",
                color = YColors.ClayDark.copy(alpha = 0.24f),
                fontFamily = YFonts.Literata,
                fontWeight = FontWeight.W600,
                fontSize = if (compact) 58.sp else 82.sp,
                lineHeight = if (compact) 60.sp else 84.sp,
                letterSpacing = (-2.2).sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun IntroTopic(compact: Boolean, number: String, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(if (compact) 20.dp else 23.dp).background(YColors.ClaySoft, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(number, color = YColors.ClayDark, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W800, fontSize = if (compact) 7.2.sp else 8.sp, lineHeight = 10.sp)
        }
        Spacer(Modifier.width(if (compact) 6.dp else 8.dp))
        Text(
            text = text,
            color = YColors.Ink,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W600,
            fontSize = if (compact) 10.5.sp else 12.sp,
            lineHeight = if (compact) 15.sp else 17.5.sp,
        )
    }
}

// ---------------------------------------------------------------------------------------------
// 01 · Note letters
// ---------------------------------------------------------------------------------------------

private data class IntroNote(val letter: String, val russian: String)

private val introNotes = listOf(
    IntroNote("C", "до"),
    IntroNote("D", "ре"),
    IntroNote("E", "ми"),
    IntroNote("F", "фа"),
    IntroNote("G", "соль"),
    IntroNote("A", "ля"),
    IntroNote("B", "си"),
)

@Composable
private fun IntroNoteLettersPage(compact: Boolean) {
    IntroHeading(
        compact = compact,
        eyebrow = "01 · БУКВЫ НОТ",
        title = "Семь букв — семь нот",
        lead = "Каждая нота обозначается латинской буквой. Вот все семь по порядку — от ноты до до ноты си:",
    )
    Spacer(Modifier.height(if (compact) 10.dp else 15.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 5.dp)) {
        introNotes.forEachIndexed { index, note ->
            val shape = RoundedCornerShape(if (compact) 13.dp else 15.dp)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .height(if (compact) 55.dp else 71.dp)
                    .background(if (index == 5) YColors.ClaySoft else YColors.Surface, shape)
                    .border(1.dp, if (index == 5) YColors.Clay.copy(alpha = 0.30f) else YColors.Line, shape),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(note.letter, color = if (index == 5) YColors.ClayDark else YColors.Ink, fontFamily = YFonts.Literata, fontWeight = FontWeight.W600, fontSize = if (compact) 21.sp else 26.sp, lineHeight = if (compact) 23.sp else 28.sp)
                Text(note.russian, color = if (index == 5) YColors.ClayDark else YColors.Muted, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W700, fontSize = if (compact) 8.4.sp else 9.6.sp, lineHeight = 12.sp, maxLines = 1)
            }
        }
    }
    Spacer(Modifier.height(if (compact) 8.dp else 12.dp))
    IntroCallout(
        compact = compact,
        background = YColors.OliveSoft.copy(alpha = 0.80f),
        title = "Как запомнить",
        text = "A — ля, B — си, C — до, D — ре, E — ми, F — фа, G — соль. Эти международные буквы используются и в гитарных аккордах.",
        titleColor = YColors.OliveDark,
    )
    Spacer(Modifier.height(if (compact) 6.dp else 10.dp))
    IntroPanel(Modifier.fillMaxWidth(), background = YColors.Surface, radius = 20) {
        Column(Modifier.padding(horizontal = if (compact) 12.dp else 15.dp, vertical = if (compact) 8.dp else 12.dp)) {
            IntroSmallLabel("ДИЕЗЫ, БЕМОЛИ И ОКТАВЫ")
            Spacer(Modifier.height(5.dp))
            Text(
                "Знак ♯ (диез) повышает ноту на полтона, а ♭ (бемоль) понижает. Например, F♯ — фа-диез. Цифра после буквы — номер октавы: E2 — низкая нота, E4 — высокая.",
                color = YColors.Ink2,
                fontFamily = YFonts.Manrope,
                fontWeight = FontWeight.W500,
                fontSize = if (compact) 10.8.sp else 12.sp,
                lineHeight = if (compact) 15.8.sp else 18.4.sp,
            )
        }
    }
}

@Composable
private fun IntroSmallLabel(text: String, color: Color = YColors.ClayDark) {
    Text(
        text = text,
        color = color,
        fontFamily = YFonts.Manrope,
        fontWeight = FontWeight.W800,
        fontSize = 8.5.sp,
        lineHeight = 11.sp,
        letterSpacing = 1.02.sp,
        maxLines = 1,
    )
}

@Composable
private fun IntroCallout(
    compact: Boolean,
    background: Color,
    title: String,
    text: String,
    titleColor: Color = YColors.ClayDark,
    textColor: Color = YColors.Ink2,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(background, RoundedCornerShape(if (compact) 16.dp else 18.dp))
            .padding(horizontal = if (compact) 11.dp else 14.dp, vertical = if (compact) 8.dp else 11.dp),
    ) {
        Text(title, color = titleColor, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W800, fontSize = if (compact) 10.sp else 11.2.sp, lineHeight = 15.sp)
        Text(text, modifier = Modifier.padding(top = 2.dp), color = textColor, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W500, fontSize = if (compact) 10.4.sp else 11.8.sp, lineHeight = if (compact) 15.2.sp else 17.6.sp)
    }
}

// ---------------------------------------------------------------------------------------------
// 02 · Chord names
// ---------------------------------------------------------------------------------------------

private data class IntroSuffix(val badge: String, val explanation: String)

private val introSuffixes = listOf(
    IntroSuffix("без приставки", "мажорный аккорд: C — до мажор, G — соль мажор, D — ре мажор"),
    IntroSuffix("m", "минорный: Am — ля минор, Em — ми минор"),
    IntroSuffix("7", "малая септима: C7 — до мажор с малой септимой"),
    IntroSuffix("maj7", "большая септима: Fmaj7 — фа мажор с большой септимой"),
    IntroSuffix("m7", "минорный септаккорд: Am7 — ля минор с малой септимой"),
    IntroSuffix("sus2 / sus4", "вместо терции — секунда или кварта: Asus2, Asus4"),
)

@Composable
private fun IntroChordNamesPage(compact: Boolean) {
    IntroHeading(
        compact = compact,
        eyebrow = "02 · НАЗВАНИЯ АККОРДОВ",
        title = "Как читается аккорд",
        lead = "Аккорд — это несколько нот, которые звучат вместе. Первая буква называет главную ноту, а маленькая приставка говорит, какой это аккорд.",
    )
    Spacer(Modifier.height(if (compact) 9.dp else 14.dp))
    IntroPanel(Modifier.fillMaxWidth(), background = Color(0xFFF7E8E0), borderColor = YColors.Clay.copy(alpha = 0.16f), radius = 21) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = if (compact) 8.dp else 12.dp, vertical = if (compact) 7.dp else 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("A", color = YColors.ClayDark, fontFamily = YFonts.LiterataChord, fontWeight = FontWeight.W500, fontSize = if (compact) 34.sp else 43.sp, lineHeight = if (compact) 35.sp else 44.sp)
                Text("нота ля", color = YColors.Muted, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W700, fontSize = if (compact) 8.4.sp else 9.5.sp, lineHeight = 12.sp, maxLines = 1)
            }
            Spacer(Modifier.width(if (compact) 9.dp else 13.dp))
            Text("+", color = YColors.Muted, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W600, fontSize = if (compact) 18.sp else 22.sp, lineHeight = 24.sp)
            Spacer(Modifier.width(if (compact) 9.dp else 13.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("m", color = YColors.OliveDark, fontFamily = YFonts.LiterataChord, fontWeight = FontWeight.W500, fontSize = if (compact) 34.sp else 43.sp, lineHeight = if (compact) 35.sp else 44.sp)
                Text("минор", color = YColors.Muted, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W700, fontSize = if (compact) 8.4.sp else 9.5.sp, lineHeight = 12.sp, maxLines = 1)
            }
            Spacer(Modifier.width(if (compact) 8.dp else 12.dp))
            Text("=", color = YColors.Muted, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W600, fontSize = if (compact) 18.sp else 22.sp, lineHeight = 24.sp)
            Spacer(Modifier.width(if (compact) 8.dp else 12.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Am", color = YColors.Ink, fontFamily = YFonts.LiterataChord, fontWeight = FontWeight.W500, fontSize = if (compact) 41.sp else 52.sp, lineHeight = if (compact) 43.sp else 53.sp, letterSpacing = (-1.2).sp)
                Text("ля минор", color = YColors.Ink2, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W700, fontSize = if (compact) 8.4.sp else 9.5.sp, lineHeight = 12.sp, maxLines = 1)
            }
        }
    }
    Spacer(Modifier.height(if (compact) 8.dp else 12.dp))
    IntroPanel(Modifier.fillMaxWidth(), radius = 20) {
        Column(Modifier.fillMaxWidth().padding(horizontal = if (compact) 10.dp else 13.dp, vertical = if (compact) 4.dp else 5.dp)) {
            introSuffixes.forEachIndexed { index, item ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = if (compact) 4.dp else 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(min = if (compact) 82.dp else 98.dp)
                            .background(YColors.ClaySoft, RoundedCornerShape(8.dp))
                            .padding(horizontal = 7.dp, vertical = if (compact) 3.dp else 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = item.badge,
                            color = YColors.ClayDark,
                            fontFamily = YFonts.Manrope,
                            fontWeight = FontWeight.W800,
                            fontSize = if (compact) 8.5.sp else 9.4.sp,
                            lineHeight = 12.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                        )
                    }
                    Spacer(Modifier.width(if (compact) 8.dp else 10.dp))
                    Text(
                        text = item.explanation,
                        modifier = Modifier.weight(1f),
                        color = YColors.Ink2,
                        fontFamily = YFonts.Manrope,
                        fontWeight = FontWeight.W500,
                        fontSize = if (compact) 10.3.sp else 11.6.sp,
                        lineHeight = if (compact) 14.4.sp else 16.4.sp,
                    )
                }
                if (index != introSuffixes.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(YColors.Line))
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 03 · Frets on the neck
// ---------------------------------------------------------------------------------------------

@Composable
private fun IntroFretsPage(compact: Boolean) {
    IntroHeading(
        compact = compact,
        eyebrow = "03 · ЛАДЫ",
        title = "Что такое лад",
        lead = "Лад — это позиция на грифе: клетка между соседними металлическими порожками. Прижимайте струну в клетке, а не на самой планке. Чем дальше от верхнего порожка, тем выше звук: каждый следующий лад повышает его на один полутон.",
    )
    Spacer(Modifier.height(if (compact) 9.dp else 14.dp))
    IntroNeckDiagram(compact)
    Spacer(Modifier.height(if (compact) 8.dp else 11.dp))
    IntroCallout(
        compact = compact,
        background = YColors.Sand.copy(alpha = 0.78f),
        title = "Как это переносится на схему аккорда",
        text = "На схемах аккордов гриф поворачивают вертикально: верхний порожек становится толстой линией сверху, а лады идут вниз — 1-й, 2-й, 3-й…",
    )
}

@Composable
private fun IntroNeckDiagram(compact: Boolean) {
    val measurer = rememberTextMeasurer()
    val numberStyle = TextStyle(
        fontFamily = YFonts.Manrope,
        fontWeight = FontWeight.W800,
        fontSize = if (compact) 8.6.sp else 9.6.sp,
        color = YColors.ClayDark,
    )
    val zeroStyle = TextStyle(
        fontFamily = YFonts.Manrope,
        fontWeight = FontWeight.W800,
        fontSize = if (compact) 8.6.sp else 9.6.sp,
        color = YColors.OliveDark,
    )
    IntroPanel(Modifier.fillMaxWidth(), radius = 22) {
        Column(Modifier.padding(horizontal = if (compact) 12.dp else 15.dp, vertical = if (compact) 8.dp else 12.dp)) {
            IntroSmallLabel("ГРИФ ГИТАРЫ · 6 СТРУН")
            Spacer(Modifier.height(if (compact) 4.dp else 6.dp))
            Canvas(Modifier.fillMaxWidth().height(if (compact) 102.dp else 124.dp)) {
                val w = size.width
                val h = size.height
                val nutX = 18.dp.toPx()
                val right = w - 4.dp.toPx()
                val top = 25.dp.toPx()
                val bottom = h - 7.dp.toPx()
                val cellCount = 5
                val step = (right - nutX) / cellCount

                // Cell numbers: 0 is the open string, then frets 1…5.
                val zero = measurer.measure("0", zeroStyle)
                drawText(zero, topLeft = Offset((nutX - zero.size.width) / 2f - 3.dp.toPx(), 3.dp.toPx()))
                for (fret in 1..cellCount) {
                    val center = nutX + (fret - 0.5f) * step
                    val layout = measurer.measure(fret.toString(), numberStyle)
                    drawText(layout, topLeft = Offset(center - layout.size.width / 2f, 3.dp.toPx()))
                }

                // Six strings, thin high e on top to thick low E below.
                for (string in 0 until 6) {
                    val y = top + string * (bottom - top) / 5f
                    drawLine(
                        color = if (string == 3) YColors.Ink.copy(alpha = 0.42f) else YColors.Ink.copy(alpha = 0.27f),
                        start = Offset(nutX, y),
                        end = Offset(w, y),
                        strokeWidth = (1.0f + string * 0.22f).dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
                val nutWidth = 4.dp.toPx()
                drawRoundRect(
                    color = YColors.Ink,
                    topLeft = Offset(nutX - nutWidth / 2f, top - 6.dp.toPx()),
                    size = Size(nutWidth, bottom - top + 12.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                )
                val wireColor = YColors.Ink.copy(alpha = 0.18f)
                for (fret in 1..cellCount) {
                    val x = nutX + fret * step
                    drawLine(wireColor, Offset(x, top - 3.dp.toPx()), Offset(x, bottom + 3.dp.toPx()), 1.4.dp.toPx(), cap = StrokeCap.Round)
                }

                // Example press: a filled dot sits in the 2nd-fret cell on the highlighted string.
                val exampleStringY = top + 3 * (bottom - top) / 5f
                val dotX = nutX + 1.5f * step
                drawCircle(YColors.Clay.copy(alpha = 0.16f), radius = 9.dp.toPx(), center = Offset(dotX, exampleStringY))
                drawCircle(YColors.ClayDark, radius = 5.2.dp.toPx(), center = Offset(dotX, exampleStringY))
            }
            Spacer(Modifier.height(if (compact) 3.dp else 6.dp))
            Text(
                text = "Слева направо: 0 — открытая струна (её не зажимают), затем 1-й, 2-й, 3-й… лады. Точка показывает пример: струна зажата на 2-м ладу.",
                color = YColors.Muted,
                fontFamily = YFonts.Manrope,
                fontWeight = FontWeight.W500,
                fontSize = if (compact) 9.4.sp else 10.4.sp,
                lineHeight = if (compact) 13.2.sp else 14.8.sp,
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 04 · Reading a chord diagram
// ---------------------------------------------------------------------------------------------

@Composable
private fun IntroChordDiagramPage(compact: Boolean) {
    val am = StudioContent.chords.getValue("Am")
    IntroHeading(
        compact = compact,
        eyebrow = "04 · СХЕМА АККОРДА",
        title = "Точки, кружки и крестики",
        lead = "На схеме аккорда гриф повёрнут вертикально. Шесть вертикальных линий — шесть струн. Толстая линия сверху — порожек, клетки под ней — лады: первая под порожком — 1-й лад, ниже 2-й и так далее.",
    )
    Spacer(Modifier.height(if (compact) 8.dp else 13.dp))
    IntroPanel(Modifier.fillMaxWidth(), radius = 22) {
        Column(Modifier.fillMaxWidth().padding(horizontal = if (compact) 12.dp else 15.dp, vertical = if (compact) 10.dp else 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val diameter = if (compact) 128.dp else 158.dp
            ChordDiagram(chord = am, modifier = Modifier.size(diameter))
            Spacer(Modifier.height(if (compact) 5.dp else 8.dp))
            Text(
                "Схема Am: слева — 6-я толстая струна, справа — 1-я тонкая.",
                color = YColors.Muted,
                fontFamily = YFonts.Manrope,
                fontWeight = FontWeight.W700,
                fontSize = if (compact) 9.8.sp else 10.8.sp,
                lineHeight = 15.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(if (compact) 7.dp else 10.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(YColors.Line))
            Spacer(Modifier.height(if (compact) 6.dp else 10.dp))
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 9.dp)) {
                IntroLegendRow(compact, symbol = { FingerDot("2") }, title = "Точка на струне", text = "Зажмите струну в этой клетке-ладу. Цифра внутри точки — это палец левой руки, а не номер лада.")
                IntroLegendRow(compact, symbol = { OpenDot() }, title = "Кружок над струной", text = "Открытая струна: играйте её, ничем не зажимая.")
                IntroLegendRow(compact, symbol = { AppIcon(AppIcons.Close, contentDescription = null, modifier = Modifier.size(if (compact) 16.dp else 19.dp), tint = YColors.Ink2) }, title = "Крестик над струной", text = "Эту струну не играйте или приглушите пальцем.")
            }
        }
    }
    Spacer(Modifier.height(if (compact) 8.dp else 11.dp))
    IntroCallout(
        compact = compact,
        background = YColors.OliveSoft.copy(alpha = 0.80f),
        title = "Пальцы левой руки: 1–2–3–4",
        text = "1 — указательный, 2 — средний, 3 — безымянный, 4 — мизинец. Поэтому точка с цифрой «2» на втором ладу значит: зажмите здесь средним пальцем.",
        titleColor = YColors.OliveDark,
    )
}

@Composable
private fun FingerDot(number: String) {
    Box(
        Modifier.size(26.dp).background(YColors.ClayDark, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(number, color = YColors.Cream, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W800, fontSize = 11.sp, lineHeight = 13.sp)
    }
}

@Composable
private fun OpenDot() {
    Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(17.dp).border(1.8.dp, YColors.Muted, CircleShape))
    }
}

@Composable
private fun IntroLegendRow(compact: Boolean, symbol: @Composable () -> Unit, title: String, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(Modifier.width(if (compact) 32.dp else 36.dp).padding(top = 1.dp), contentAlignment = Alignment.CenterStart) { symbol() }
        Column(Modifier.weight(1f)) {
            Text(title, color = YColors.Ink, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W800, fontSize = if (compact) 10.8.sp else 12.sp, lineHeight = 15.sp)
            Text(
                text = text,
                modifier = Modifier.padding(top = 1.dp),
                color = YColors.Ink2,
                fontFamily = YFonts.Manrope,
                fontWeight = FontWeight.W500,
                fontSize = if (compact) 10.1.sp else 11.5.sp,
                lineHeight = if (compact) 14.4.sp else 16.6.sp,
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 05 · Decode Am string by string
// ---------------------------------------------------------------------------------------------

private data class IntroAmRow(val string: String, val action: String, val finger: String, val kind: Int)

private val introAmRows = listOf(
    IntroAmRow("6-я · E", "× не играем", "—", 0),
    IntroAmRow("5-я · A", "○ открытая", "не зажимаем", 1),
    IntroAmRow("4-я · D", "2-й лад", "средний (2)", 2),
    IntroAmRow("3-я · G", "2-й лад", "безымянный (3)", 2),
    IntroAmRow("2-я · B", "1-й лад", "указательный (1)", 2),
    IntroAmRow("1-я · e", "○ открытая", "не зажимаем", 1),
)

@Composable
private fun IntroAmExamplePage(compact: Boolean) {
    val am = StudioContent.chords.getValue("Am")
    IntroHeading(
        compact = compact,
        eyebrow = "05 · ПРИМЕР",
        title = "Разбираем Am",
        lead = "Название говорит: A — ля, m — минор. Значит, Am читается «ля минор». В этом аккорде три ноты: ля, до и ми.",
    )
    Spacer(Modifier.height(if (compact) 8.dp else 13.dp))
    IntroPanel(Modifier.fillMaxWidth(), radius = 22) {
        Column(Modifier.fillMaxWidth().padding(horizontal = if (compact) 11.dp else 14.dp, vertical = if (compact) 9.dp else 13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val diameter = if (compact) 110.dp else 138.dp
                ChordDiagram(am, modifier = Modifier.size(diameter))
                Spacer(Modifier.width(if (compact) 8.dp else 13.dp))
                Column(Modifier.weight(1f)) {
                    Text("Am", color = YColors.Ink, fontFamily = YFonts.LiterataChord, fontWeight = FontWeight.W500, fontSize = if (compact) 39.sp else 49.sp, lineHeight = if (compact) 40.sp else 50.sp, letterSpacing = (-1.2).sp)
                    Text("ля минор", color = YColors.Muted, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W600, fontSize = if (compact) 10.8.sp else 12.sp, lineHeight = 16.sp)
                    Spacer(Modifier.height(if (compact) 4.dp else 7.dp))
                    Box(Modifier.background(YColors.ClaySoft, RoundedCornerShape(100.dp)).padding(horizontal = 9.dp, vertical = 4.dp)) {
                        Text("A + m", color = YColors.ClayDark, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W800, fontSize = if (compact) 9.6.sp else 10.6.sp, lineHeight = 13.sp, maxLines = 1)
                    }
                    Text("Ноты: ля · до · ми", modifier = Modifier.padding(top = if (compact) 5.dp else 8.dp), color = YColors.Ink2, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W600, fontSize = if (compact) 10.sp else 11.2.sp, lineHeight = 15.sp)
                }
            }
            Spacer(Modifier.height(if (compact) 7.dp else 10.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(YColors.Line))
            Spacer(Modifier.height(if (compact) 4.dp else 6.dp))
            introAmRows.forEachIndexed { index, row ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = if (compact) 3.dp else 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(row.string, modifier = Modifier.weight(0.30f), color = YColors.Ink, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W800, fontSize = if (compact) 9.7.sp else 11.sp, lineHeight = 15.sp, maxLines = 1)
                    Text(
                        text = row.action,
                        modifier = Modifier.weight(0.30f),
                        color = when (row.kind) {
                            2 -> YColors.ClayDark
                            1 -> YColors.OliveDark
                            else -> YColors.Muted
                        },
                        fontFamily = YFonts.Manrope,
                        fontWeight = FontWeight.W700,
                        fontSize = if (compact) 9.5.sp else 10.7.sp,
                        lineHeight = 15.sp,
                        maxLines = 1,
                    )
                    Text(
                        text = row.finger,
                        modifier = Modifier.weight(0.40f),
                        color = if (row.kind == 2) YColors.Ink2 else YColors.Muted,
                        fontFamily = YFonts.Manrope,
                        fontWeight = FontWeight.W500,
                        fontSize = if (compact) 9.3.sp else 10.4.sp,
                        lineHeight = 14.sp,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                    )
                }
                if (index != introAmRows.lastIndex) Box(Modifier.fillMaxWidth().height(1.dp).background(YColors.Line))
            }
        }
    }
    Spacer(Modifier.height(if (compact) 8.dp else 11.dp))
    IntroCallout(
        compact = compact,
        background = YColors.Sand.copy(alpha = 0.78f),
        title = "Почему получается именно ля минор",
        text = "Открытые 5-я, 1-я и прижатые 4-я, 3-я, 2-я струны дают ноты ля, ми, до. Это и есть трезвучие ля минор. Шестая струна в схему не входит — её не играем.",
    )
}

// ---------------------------------------------------------------------------------------------
// 06 · Strings and picking-hand letters
// ---------------------------------------------------------------------------------------------

private data class IntroString(val lane: String, val note: String, val detail: String)

private val introStrings = listOf(
    IntroString("e", "ми", "1-я · самая тонкая"),
    IntroString("B", "си", "2-я"),
    IntroString("G", "соль", "3-я"),
    IntroString("D", "ре", "4-я"),
    IntroString("A", "ля", "5-я"),
    IntroString("E", "ми", "6-я · самая толстая"),
)

private data class IntroFinger(val letter: String, val name: String)

private val introFingers = listOf(
    IntroFinger("p", "большой"),
    IntroFinger("i", "указательный"),
    IntroFinger("m", "средний"),
    IntroFinger("a", "безымянный"),
)

@Composable
private fun IntroStringsAndFingersPage(compact: Boolean) {
    IntroHeading(
        compact = compact,
        eyebrow = "06 · СТРУНЫ И ПАЛЬЦЫ",
        title = "Что за буквы на ленте",
        lead = "На ленте перебора строки — это струны. Сверху вниз они идут от самой тонкой к самой толстой. Слева направо лента движется по времени, а буквы в кружках подсказывают, каким пальцем щипнуть.",
    )
    Spacer(Modifier.height(if (compact) 8.dp else 13.dp))
    IntroPanel(Modifier.fillMaxWidth(), radius = 21) {
        Column(Modifier.padding(horizontal = if (compact) 12.dp else 15.dp, vertical = if (compact) 8.dp else 12.dp)) {
            IntroSmallLabel("СТАНДАРТНЫЙ СТРОЙ · СВЕРХУ ВНИЗ, КАК НА ЛЕНТЕ")
            Spacer(Modifier.height(if (compact) 4.dp else 7.dp))
            introStrings.forEachIndexed { index, string ->
                Row(
                    modifier = Modifier.fillMaxWidth().height(if (compact) 20.dp else 25.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.width(if (compact) 30.dp else 36.dp), contentAlignment = Alignment.CenterStart) {
                        Text(
                            text = string.lane,
                            color = if (string.lane == "e") YColors.ClayDark else YColors.Ink,
                            fontFamily = YFonts.Literata,
                            fontWeight = FontWeight.W500,
                            fontStyle = FontStyle.Italic,
                            fontSize = if (compact) 14.sp else 16.sp,
                            lineHeight = 18.sp,
                        )
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .height((1.0f + index * 0.26f).dp)
                            .background(YColors.Ink.copy(alpha = if (index >= 4) 0.24f else 0.15f), RoundedCornerShape(10.dp)),
                    )
                    Spacer(Modifier.width(if (compact) 9.dp else 12.dp))
                    Text(
                        text = string.detail,
                        modifier = Modifier.width(if (compact) 148.dp else 165.dp),
                        color = YColors.Ink2,
                        fontFamily = YFonts.Manrope,
                        fontWeight = FontWeight.W600,
                        fontSize = if (compact) 9.7.sp else 10.8.sp,
                        lineHeight = 14.sp,
                        maxLines = 1,
                    )
                }
            }
            Text(
                "Названия нот: A — ля, D — ре, G — соль, B — си, E — ми.",
                modifier = Modifier.padding(top = if (compact) 3.dp else 6.dp),
                color = YColors.Muted,
                fontFamily = YFonts.Manrope,
                fontWeight = FontWeight.W500,
                fontSize = if (compact) 9.2.sp else 10.sp,
                lineHeight = 14.sp,
            )
        }
    }
    Spacer(Modifier.height(if (compact) 8.dp else 12.dp))
    IntroPanel(Modifier.fillMaxWidth(), radius = 21) {
        Column(Modifier.fillMaxWidth().padding(horizontal = if (compact) 10.dp else 13.dp, vertical = if (compact) 8.dp else 12.dp)) {
            IntroSmallLabel("ПАЛЬЦЫ ПРАВОЙ РУКИ · БУКВЫ В КРУЖКАХ")
            Spacer(Modifier.height(if (compact) 6.dp else 9.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                introFingers.forEach { finger ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.size(if (compact) 34.dp else 40.dp).background(YColors.ClaySoft, CircleShape).border(1.dp, YColors.Clay.copy(alpha = 0.22f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(finger.letter, color = YColors.ClayDark, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W800, fontSize = if (compact) 14.sp else 16.sp, lineHeight = 18.sp)
                        }
                        Text(
                            finger.name,
                            modifier = Modifier.padding(top = 4.dp),
                            color = YColors.Ink2,
                            fontFamily = YFonts.Manrope,
                            fontWeight = FontWeight.W600,
                            fontSize = if (compact) 8.8.sp else 9.8.sp,
                            lineHeight = 13.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
    Spacer(Modifier.height(if (compact) 8.dp else 11.dp))
    IntroCallout(
        compact = compact,
        background = YColors.Sand.copy(alpha = 0.78f),
        title = "Не перепутайте порядок строк",
        text = "На схеме аккорда струны идут слева направо от 6-й толстой к 1-й тонкой. На ленте перебора — сверху вниз от 1-й тонкой к 6-й толстой. В стрелочном бое ↓ значит удар вниз, ↑ — вверх.",
    )
}

// ---------------------------------------------------------------------------------------------
// 07 · Real app components
// ---------------------------------------------------------------------------------------------

@Composable
private fun IntroRealAppPage(compact: Boolean) {
    val lesson = remember { StudioContent.lesson("lesson-03") ?: StudioContent.lessons.last() }
    val item = remember(lesson) { StudioContent.lessonAsItem(lesson) }
    val tokens = remember(item) {
        item.exercise.events.mapNotNull { event ->
            if (event.midi == null) null
            else DiagramToken(label = event.finger ?: "•", lane = event.lane.toFloat(), chord = event.chordName, beat = event.beat)
        }
    }
    val transitions = remember(item) { ChordTimeline.transitions(item) }
    val am = StudioContent.chords.getValue("Am")

    IntroHeading(
        compact = compact,
        eyebrow = "07 · КАК В ПРИЛОЖЕНИИ",
        title = "Так это выглядит в уроке",
        lead = "Откройте занятие — вы увидите те же буквы, схему и ленту. Вот настоящие элементы экрана на примере аккорда Am и перебора p–i–m–a:",
    )
    Spacer(Modifier.height(if (compact) 8.dp else 13.dp))

    val shape = RoundedCornerShape(if (compact) 23.dp else 26.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(6.dp, shape, ambientColor = Color(0x40583A24), spotColor = Color(0x40583A24))
            .background(YColors.Surface, shape)
            .border(1.dp, YColors.Line, shape)
            .padding(start = if (compact) 12.dp else 15.dp, end = if (compact) 10.dp else 13.dp, top = if (compact) 8.dp else 13.dp, bottom = if (compact) 4.dp else 8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.size(5.dp).background(YColors.Clay, CircleShape))
                    Text("СЕЙЧАС", color = YColors.ClayDark, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W800, fontSize = if (compact) 7.8.sp else 8.8.sp, lineHeight = 11.sp, letterSpacing = 1.15.sp, maxLines = 1)
                }
                Text(
                    "Am",
                    modifier = Modifier.padding(top = 1.dp),
                    color = YColors.Ink,
                    fontFamily = YFonts.LiterataChord,
                    fontWeight = FontWeight.W500,
                    fontSize = if (compact) 45.sp else 55.sp,
                    lineHeight = if (compact) 46.sp else 56.sp,
                    letterSpacing = (-2.0).sp,
                    maxLines = 1,
                )
                Text("ля минор · A + m", color = YColors.Muted, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W600, fontSize = if (compact) 9.8.sp else 11.sp, lineHeight = 15.sp, maxLines = 1)
            }
            ChordDiagram(am, modifier = Modifier.size(if (compact) 106.dp else 128.dp))
        }
        Spacer(Modifier.height(if (compact) 3.dp else 5.dp))
        Box(Modifier.fillMaxWidth().padding(end = if (compact) 4.dp else 6.dp).height(1.dp).background(YColors.Line))
        Spacer(Modifier.height(if (compact) 5.dp else 8.dp))
        Text(
            text = "Перебор p–i–m–a",
            modifier = Modifier.padding(start = if (compact) 4.dp else 6.dp),
            color = YColors.Ink2,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W700,
            fontSize = if (compact) 10.8.sp else 12.4.sp,
            lineHeight = 16.sp,
            maxLines = 1,
        )
        Text(
            text = "p большой · i указательный · m средний · a безымянный",
            modifier = Modifier.padding(start = if (compact) 4.dp else 6.dp, top = 2.dp),
            color = YColors.Muted,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W600,
            fontSize = if (compact) 8.6.sp else 9.6.sp,
            lineHeight = 13.sp,
            maxLines = 2,
        )
        PickingDiagram(
            mode = PickingMode.Lesson,
            tokens = tokens,
            currentBeat = 1.35f,
            scale = if (compact) 0.78f else 0.94f,
            transitions = transitions,
            zoom = 1f,
            totalBeats = item.exercise.totalBeats.coerceAtLeast(1f),
            scrubbingEnabled = false,
            modifier = Modifier.padding(top = if (compact) 2.dp else 4.dp).fillMaxWidth().height(if (compact) 124.dp else 164.dp),
        )
    }

    Spacer(Modifier.height(if (compact) 8.dp else 12.dp))
    IntroPanel(Modifier.fillMaxWidth(), background = YColors.Surface2, radius = 19, borderColor = YColors.Line) {
        Column(Modifier.padding(horizontal = if (compact) 12.dp else 14.dp, vertical = if (compact) 8.dp else 11.dp), verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp)) {
            IntroAppHint(compact, YColors.ClayDark, "Слева", "Am — название аккорда, под ним расшифровка «ля минор». Справа — схема: кружки ○ и крестик × над струнами, точки указывают лад, цифры в точках — палец.")
            IntroAppHint(compact, YColors.OliveDark, "В центре", "Лента: её строки e B G D A E — струны. Кружки p, i, m, a — пальцы правой руки. Слева направо идёт время; янтарная метка C подсказывает смену аккорда.")
            IntroAppHint(compact, YColors.ClayDark, "Внизу", "На пульте занятия 70 BPM — темп: 70 долей в минуту. Чем больше число, тем быстрее идут доли и лента.")
        }
    }
    Spacer(Modifier.height(if (compact) 8.dp else 11.dp))
    IntroCallout(
        compact = compact,
        background = YColors.OliveSoft.copy(alpha = 0.82f),
        title = "Теперь вам знакомы все буквы курса",
        text = "C — до мажор · G — соль мажор · D — ре мажор · Am — ля минор · Em — ми минор · Fmaj7 — фа мажор с большой септимой. Можно переходить к занятию 01 — уже с гитарой и микрофоном.",
        titleColor = YColors.OliveDark,
        textColor = YColors.Ink2,
    )
}

@Composable
private fun IntroAppHint(compact: Boolean, accent: Color, title: String, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(Modifier.padding(top = if (compact) 5.dp else 6.dp).size(5.dp).background(accent, CircleShape))
        Spacer(Modifier.width(if (compact) 7.dp else 8.dp))
        Text(
            text = title,
            color = accent,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W800,
            fontSize = if (compact) 9.8.sp else 10.8.sp,
            lineHeight = if (compact) 14.sp else 16.sp,
            maxLines = 1,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            modifier = Modifier.weight(1f),
            color = YColors.Ink2,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W500,
            fontSize = if (compact) 9.9.sp else 11.1.sp,
            lineHeight = if (compact) 14.4.sp else 16.4.sp,
        )
    }
}
