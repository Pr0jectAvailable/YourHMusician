package com.yourhmusician.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.yourhmusician.app.content.StudioContent
import com.yourhmusician.app.content.midiToFrequency
import com.yourhmusician.app.ui.StudioViewModel
import com.yourhmusician.app.ui.TunerUiState
import com.yourhmusician.app.ui.components.AppIcon
import com.yourhmusician.app.ui.components.Pressable
import com.yourhmusician.app.ui.components.PrimaryButton
import com.yourhmusician.app.ui.components.PulsingDot
import com.yourhmusician.app.ui.components.Topline
import com.yourhmusician.app.ui.components.TunerGauge
import com.yourhmusician.app.ui.components.mainContentPadding
import com.yourhmusician.app.ui.icons.AppIcons
import com.yourhmusician.app.ui.theme.YColors
import com.yourhmusician.app.ui.theme.YFonts
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class DisplayVerdict { InTune, Low, High, Neutral, Outside, Error }

private data class TunerPresentation(
    val message: String,
    val verdict: DisplayVerdict,
    val frequencyLine: String,
    val gaugeCents: Int,
    val pitchLabel: String,
    val pitchName: String,
    val pillLabel: String,
)

@Composable
fun TunerScreen(
    vm: StudioViewModel,
    isLandscape: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var micGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        micGranted = granted
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    val shouldListen = micGranted && !vm.settingsOpen
    LaunchedEffect(Unit) {
        if (!micGranted) launcher.launch(Manifest.permission.RECORD_AUDIO)
    }
    DisposableEffect(lifecycleOwner, shouldListen, vm.tunerCalibrationMode) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START && shouldListen) {
                vm.startTuner(vm.tunerCalibrationMode)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (shouldListen && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            vm.startTuner(vm.tunerCalibrationMode)
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            vm.stopTuner()
        }
    }
    val ui = vm.tunerUi
    val presentation = tunerPresentation(vm, ui, micGranted)
    val onRequestMic = { launcher.launch(Manifest.permission.RECORD_AUDIO) }

    if (isLandscape) {
        BoxWithConstraints(modifier.mainContentPadding(true)) {
            val leftWidth = (maxWidth * 0.37f).coerceIn(268.dp, 330.dp)
            Column(Modifier.fillMaxSize()) {
                Topline(onAvatarClick = vm::openSettings, compact = true, avatarLabel = vm.avatarLetter())
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                    Column(Modifier.width(leftWidth).verticalScroll(rememberScrollState())) {
                        TunerHeading(compact = true, topPadding = 4.dp)
                        AutoBadge(compact = true, modifier = Modifier.padding(top = 10.dp))
                        TunerHintPanel(vm, micGranted, onRequestMic, ui, compact = true, modifier = Modifier.padding(top = 12.dp))
                    }
                    TunerCard(ui = ui, presentation = presentation, compact = true, modifier = Modifier.weight(1f))
                }
            }
        }
    } else {
        Column(
            modifier = modifier.mainContentPadding(false).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Topline(onAvatarClick = vm::openSettings, avatarLabel = vm.avatarLetter())
            TunerHeading(compact = false, topPadding = 17.dp)
            AutoBadge(compact = false, modifier = Modifier.padding(top = 10.dp))
            TunerCard(ui = ui, presentation = presentation, compact = false, modifier = Modifier.padding(top = 11.dp))
            if (!micGranted) {
                PermissionNotice(onRequestMic, modifier = Modifier.padding(top = 10.dp))
            }
            if (vm.tunerCalibrationMode) {
                CalibrationPanel(vm, ui, compact = false, modifier = Modifier.padding(top = 14.dp))
            } else {
                TunerTip(compact = false, modifier = Modifier.padding(top = 16.dp))
            }
        }
    }
}

private fun tunerPresentation(vm: StudioViewModel, ui: TunerUiState, granted: Boolean): TunerPresentation {
    val pill = when {
        !granted -> "Нужен доступ"
        ui.error != null -> "Микрофон недоступен"
        ui.active -> "Слушаю"
        else -> "Ожидание"
    }
    if (ui.error != null) {
        return TunerPresentation(ui.error, DisplayVerdict.Error, "Автотюнер · стандартный строй", 0, "—", "НЕТ СИГНАЛА", pill)
    }
    if (ui.calibrating) {
        return TunerPresentation(
            message = "Измеряю тихий фон…",
            verdict = DisplayVerdict.Neutral,
            frequencyLine = "Уровень входа: ${ui.levelDb.roundToInt()} дБ",
            gaugeCents = 0,
            pitchLabel = "—",
            pitchName = "КАЛИБРОВКА",
            pillLabel = pill,
        )
    }
    val index = ui.detectedStringIndex
    val measured = ui.frequencyHz
    val cents = ui.targetCents
    if (index == null || measured == null || cents == null) {
        if (ui.outsideOpenStrings && measured != null) {
            return TunerPresentation(
                message = "Слышу звук, но это не открытая струна",
                verdict = DisplayVerdict.Outside,
                frequencyLine = "${formatHz(measured)} Гц · сыграйте открытую струну",
                gaugeCents = 0,
                pitchLabel = "?",
                pitchName = "НЕ ОТКРЫТАЯ СТРУНА",
                pillLabel = pill,
            )
        }
        if (ui.calibratedNow && vm.tunerCalibrationMode) {
            val noise = ui.calibrationResultDb ?: vm.settings.noiseFloorDb
            return TunerPresentation(
                message = "Фон измерен: ${noise.roundToInt()} дБ. Слушаю открытую струну.",
                verdict = DisplayVerdict.InTune,
                frequencyLine = vm.settings.signalGateDb.let { "Порог сигнала: ${it.roundToInt()} дБ" },
                gaugeCents = 0,
                pitchLabel = "—",
                pitchName = "ЖДУ СТРУНУ",
                pillLabel = pill,
            )
        }
        val waitingMessage = if (granted) "Слушаю — сыграйте открытую струну" else "Нужен доступ к микрофону"
        return TunerPresentation(
            message = waitingMessage,
            verdict = DisplayVerdict.Neutral,
            frequencyLine = "Стандартный строй · E2 A2 D3 G3 B3 E4",
            gaugeCents = 0,
            pitchLabel = "—",
            pitchName = "ЖДУ СТРУНУ",
            pillLabel = pill,
        )
    }
    val target = StudioContent.tuning.getOrNull(index) ?: StudioContent.tuning.first()
    val frequencyLine = "${target.octave} · ${formatHz(measured)} Гц"
    val (message, verdict) = when {
        abs(cents) <= 5 -> "Точно в ноте" to DisplayVerdict.InTune
        cents < 0 -> "Чуть ниже — подтяните колышек" to DisplayVerdict.Low
        else -> "Чуть выше — ослабьте колышек" to DisplayVerdict.High
    }
    return TunerPresentation(
        message = message,
        verdict = verdict,
        frequencyLine = frequencyLine,
        gaugeCents = cents.coerceIn(-50, 50),
        pitchLabel = target.letter,
        pitchName = target.name,
        pillLabel = pill,
    )
}

private fun formatHz(value: Double): String =
    String.format(Locale.US, "%.2f", value).replace('.', ',')

@Composable
private fun TunerHeading(compact: Boolean, topPadding: Dp) {
    Column(Modifier.fillMaxWidth().padding(top = topPadding)) {
        Text(
            text = "Тюнер · стандартный строй",
            color = YColors.Muted,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W700,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            letterSpacing = 0.11.sp,
        )
        Text(
            text = "Настройка гитары",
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
private fun AutoBadge(compact: Boolean, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.background(YColors.OliveSoft, RoundedCornerShape(100.dp)).padding(
            horizontal = if (compact) 9.dp else 11.dp,
            vertical = if (compact) 4.dp else 5.dp,
        ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        AppIcon(AppIcons.Tune, contentDescription = null, modifier = Modifier.size(if (compact) 12.dp else 13.dp), tint = YColors.OliveDark)
        Text(
            text = "Струна определяется автоматически",
            color = YColors.OliveDark,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W700,
            fontSize = if (compact) 8.8.sp else 9.8.sp,
            lineHeight = 13.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun ListeningPill(label: String) {
    Row(
        modifier = Modifier.height(27.dp).background(YColors.OliveSoft, CircleShape).padding(start = 9.dp, end = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        PulsingDot(YColors.Olive, size = 6.dp)
        Text(
            text = label,
            color = YColors.OliveDark,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W700,
            fontSize = 9.5.sp,
            lineHeight = 13.sp,
            letterSpacing = 0.19.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun NoteOrb(letter: String, name: String, compact: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(if (compact) 132.dp else 142.dp)
            .background(YColors.Surface2, CircleShape)
            .border(1.dp, Color(0x1C2D2319), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Crossfade(
            targetState = letter,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(top = if (compact) 4.dp else 3.dp),
            animationSpec = tween(150, easing = FastOutSlowInEasing),
            label = "tunerLetter",
        ) { current ->
            // The glyph always lives in a full-width centred slot. Crossfade may animate
            // between symbols, but it can no longer resize the text container and pull a
            // freshly detected letter from the left towards the middle of the orb.
            Text(
                text = current,
                modifier = Modifier.fillMaxWidth(),
                style = TextStyle(
                    color = YColors.Ink,
                    fontFamily = YFonts.Literata,
                    fontWeight = FontWeight.W400,
                    fontSize = if (compact) 74.sp else 80.sp,
                    lineHeight = if (compact) 59.sp else 64.sp,
                    letterSpacing = 0.sp,
                    textAlign = TextAlign.Center,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
                maxLines = 1,
            )
        }
        Text(
            text = name.uppercase(),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = if (compact) 20.dp else 29.dp),
            color = YColors.Muted,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W800,
            fontSize = if (compact) 7.3.sp else 8.1.sp,
            lineHeight = if (compact) 10.sp else 11.sp,
            letterSpacing = if (compact) 0.72.sp else 0.8.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun VerdictPill(presentation: TunerPresentation, modifier: Modifier = Modifier) {
    val background by animateColorAsState(
        targetValue = when (presentation.verdict) {
            DisplayVerdict.InTune -> YColors.OliveSoft
            DisplayVerdict.Low -> Color(0xFFF4E9D5)
            DisplayVerdict.High -> YColors.ClaySoft
            DisplayVerdict.Neutral -> YColors.Surface2
            DisplayVerdict.Outside -> YColors.Sand
            DisplayVerdict.Error -> YColors.ClaySoft
        },
        animationSpec = tween(190, easing = FastOutSlowInEasing),
        label = "verdictBackground",
    )
    val foreground by animateColorAsState(
        targetValue = when (presentation.verdict) {
            DisplayVerdict.InTune -> YColors.OliveDark
            DisplayVerdict.Low -> Color(0xFF795C2E)
            DisplayVerdict.High -> YColors.ClayDark
            DisplayVerdict.Neutral -> YColors.Ink2
            DisplayVerdict.Outside -> Color(0xFF795C2E)
            DisplayVerdict.Error -> YColors.ClayDark
        },
        animationSpec = tween(190, easing = FastOutSlowInEasing),
        label = "verdictForeground",
    )
    Row(
        modifier = modifier
            .widthIn(max = 330.dp)
            .heightIn(min = 31.dp)
            .background(background, CircleShape)
            .padding(start = 11.dp, end = 13.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(6.dp).background(foreground, CircleShape))
        Text(
            text = presentation.message,
            modifier = Modifier.weight(1f, fill = false),
            color = foreground,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W700,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            letterSpacing = 0.033.sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

@Composable
private fun TunerCard(ui: TunerUiState, presentation: TunerPresentation, compact: Boolean, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(24.dp)
    val baseModifier = modifier
        .then(if (compact) Modifier else Modifier.fillMaxWidth())
        .shadow(5.dp, shape, ambientColor = Color(0x40583A24), spotColor = Color(0x40583A24))
        .background(YColors.Surface, shape)
        .border(1.dp, YColors.Line, shape)
    if (compact) {
        Column(
            modifier = baseModifier.padding(start = 15.dp, end = 15.dp, top = 11.dp, bottom = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ListeningPill(presentation.pillLabel)
            Spacer(Modifier.height(5.dp))
            Row(verticalAlignment = Alignment.Top) {
                NoteOrb(letter = presentation.pitchLabel, name = presentation.pitchName, compact = true)
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.width(250.dp).padding(top = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    TunerGauge(cents = presentation.gaugeCents, modifier = Modifier.size(width = 250.dp, height = 57.dp))
                    VerdictPill(presentation, modifier = Modifier.padding(top = 1.dp))
                    Text(
                        text = presentation.frequencyLine,
                        modifier = Modifier.padding(top = 4.dp),
                        color = YColors.Muted,
                        fontFamily = YFonts.Manrope,
                        fontWeight = FontWeight.W600,
                        fontSize = 9.5.sp,
                        lineHeight = 13.sp,
                        letterSpacing = 0.18.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    } else {
        Column(
            modifier = baseModifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 15.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ListeningPill(presentation.pillLabel)
            NoteOrb(letter = presentation.pitchLabel, name = presentation.pitchName, compact = false, modifier = Modifier.padding(top = 13.dp))
            TunerGauge(cents = presentation.gaugeCents, modifier = Modifier.padding(top = 9.dp).size(width = 250.dp, height = 57.dp))
            VerdictPill(presentation, modifier = Modifier.padding(top = 4.dp))
            Text(
                text = presentation.frequencyLine,
                modifier = Modifier.padding(top = 5.dp),
                color = YColors.Muted,
                fontFamily = YFonts.Manrope,
                fontWeight = FontWeight.W600,
                fontSize = 9.7.sp,
                lineHeight = 13.sp,
                letterSpacing = 0.2.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PermissionNotice(onRequestMic: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().background(YColors.Sand, RoundedCornerShape(18.dp)).padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            "Для автоматического определения струны нужно разрешение на микрофон. Звук обрабатывается только на телефоне и не записывается в файл.",
            color = YColors.Ink2,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W500,
            fontSize = 10.8.sp,
            lineHeight = 15.8.sp,
            textAlign = TextAlign.Center,
        )
        PrimaryButton(text = "Разрешить микрофон", onClick = onRequestMic, height = 42.dp, fontSize = 12)
    }
}

@Composable
private fun TunerHintPanel(vm: StudioViewModel, micGranted: Boolean, onRequestMic: () -> Unit, ui: TunerUiState, compact: Boolean, modifier: Modifier = Modifier) {
    when {
        !micGranted -> PermissionNotice(onRequestMic, modifier)
        vm.tunerCalibrationMode -> CalibrationPanel(vm, ui, compact, modifier)
        else -> TunerTip(compact = compact, modifier = modifier)
    }
}

@Composable
private fun CalibrationPanel(vm: StudioViewModel, ui: TunerUiState, compact: Boolean, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier.fillMaxWidth().background(YColors.Surface, shape).border(1.dp, YColors.Line, shape).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            "Калибровка микрофона",
            color = YColors.Ink,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W800,
            fontSize = 12.5.sp,
            lineHeight = 16.sp,
        )
        if (ui.calibrating || (ui.active && ui.calibrationProgress < 1f && !ui.calibratedNow)) {
            Text(
                "Сейчас измеряю фон. Не играйте на гитаре и не разговаривайте пару секунд.",
                color = YColors.Ink2,
                fontFamily = YFonts.Manrope,
                fontWeight = FontWeight.W500,
                fontSize = 10.8.sp,
                lineHeight = 15.8.sp,
            )
            Box(Modifier.fillMaxWidth().height(5.dp).background(YColors.Track, RoundedCornerShape(10.dp))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(ui.calibrationProgress.coerceIn(0f, 1f)).background(YColors.Olive, RoundedCornerShape(10.dp)))
            }
            Text("${(ui.calibrationProgress * 100).roundToInt()}%", color = YColors.Muted, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W700, fontSize = 9.5.sp)
        } else {
            val noise = ui.calibrationResultDb ?: vm.settings.noiseFloorDb
            Text(
                "Тихий фон: ${noise.roundToInt()} дБ. Порог сигнала: ${vm.settings.signalGateDb.roundToInt()} дБ. Теперь сыграйте любую открытую струну — автотюнер сам её определит.",
                color = YColors.Ink2,
                fontFamily = YFonts.Manrope,
                fontWeight = FontWeight.W500,
                fontSize = 10.8.sp,
                lineHeight = 15.8.sp,
            )
            Pressable(
                onClick = vm::leaveTunerCalibrationMode,
                modifier = Modifier.height(34.dp).background(YColors.OliveSoft, RoundedCornerShape(100.dp)).padding(horizontal = 14.dp),
                shape = RoundedCornerShape(100.dp),
                pressScale = 0.96f,
                description = "Закончить калибровку",
            ) {
                Box(Modifier.fillMaxHeight(), contentAlignment = Alignment.Center) {
                    Text("Готово", color = YColors.OliveDark, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W700, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun TunerTip(compact: Boolean, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.padding(horizontal = if (compact) 2.dp else 4.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AppIcon(AppIcons.Info, contentDescription = null, modifier = Modifier.padding(top = 1.dp).size(15.dp), tint = YColors.OliveDark)
        Text(
            text = "Просто сыграйте одну открытую струну и дайте ей звучать. Приглушите остальные ладонью — автоматическому тюнеру будет проще определить нужную. Ручной выбор не требуется.",
            modifier = Modifier.widthIn(max = if (compact) 300.dp else 330.dp),
            color = YColors.Muted,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W500,
            fontSize = if (compact) 10.3.sp else 10.5.sp,
            lineHeight = if (compact) 15.2.sp else 15.54.sp,
        )
    }
}
