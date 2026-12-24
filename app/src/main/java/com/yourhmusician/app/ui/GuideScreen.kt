package com.yourhmusician.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.yourhmusician.app.content.ChordTimeline
import com.yourhmusician.app.content.StudioContent
import com.yourhmusician.app.ui.components.AppIcon
import com.yourhmusician.app.ui.components.BrandMark
import com.yourhmusician.app.ui.components.BrandWordmark
import com.yourhmusician.app.ui.components.DiagramToken
import com.yourhmusician.app.ui.components.PickingDiagram
import com.yourhmusician.app.ui.components.PickingMode
import com.yourhmusician.app.ui.components.Pressable
import com.yourhmusician.app.ui.components.PulsingDot
import com.yourhmusician.app.ui.components.TrackViewport
import com.yourhmusician.app.ui.icons.AppIcons
import com.yourhmusician.app.ui.screens.FeedbackTone
import com.yourhmusician.app.ui.screens.FocusTransport
import com.yourhmusician.app.ui.screens.PracticeModeSwitch
import com.yourhmusician.app.ui.theme.YColors
import com.yourhmusician.app.ui.theme.YFonts
import java.util.Locale
import kotlin.math.abs

private object GuidePage {
    const val Welcome = 0
    const val Microphone = 1
    const val Tabs = 2
    const val Controls = 3
    const val Ribbon = 4
    const val Feedback = 5
    const val Orientation = 6
}

private enum class SandboxFocus { Controls, Ribbon }

private data class GuideTaskItem(val label: String, val done: Boolean)

/**
 * The interactive first-launch guide. It is intentionally a real, stateful screen rather than
 * a gallery of static tips: every control in the playable sandbox is wired to the synthesized
 * accompaniment, and the ribbon is the same component used in lessons and songs.
 */
@Composable
fun GuideFlow(vm: StudioViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var step by rememberSaveable { mutableIntStateOf(GuidePage.Welcome) }
    var micPermissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var micPermissionDenied by rememberSaveable { mutableStateOf(false) }
    var micPermissionAsked by rememberSaveable { mutableStateOf(false) }
    val micPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        micPermissionGranted = granted
        if (granted) {
            micPermissionDenied = false
        } else {
            micPermissionDenied = true
            vm.stopGuideMic()
        }
    }
    val requestGuideMic: () -> Unit = {
        micPermissionAsked = true
        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }
    val openAppSettings: () -> Unit = {
        micPermissionAsked = true
        try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (_: Throwable) {
            // The in-guide permission button remains available on unusual OEM settings screens.
        }
    }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    // Home is already on screen when the tab explorer opens, so it counts as the first visit.
    var visitedTabs by rememberSaveable { mutableIntStateOf(1) }
    var controlsMask by rememberSaveable { mutableIntStateOf(0) }
    var gestureMask by rememberSaveable { mutableIntStateOf(0) }
    var gradesMask by rememberSaveable { mutableIntStateOf(0) }
    var gradeFocus by rememberSaveable { mutableIntStateOf(-1) }
    var actionFocus by rememberSaveable { mutableIntStateOf(-1) }
    var orientationTried by rememberSaveable { mutableStateOf(false) }
    var mockLandscape by rememberSaveable { mutableStateOf(false) }
    // Kept here (not inside the ribbon page) so it survives pausing and a real device rotation.
    var guideZoom by rememberSaveable { mutableFloatStateOf(1f) }

    fun seekTo(page: Int) {
        if (step == GuidePage.Controls || step == GuidePage.Ribbon) vm.guideResetSandbox()
        step = page
    }

    BackHandler(enabled = step > GuidePage.Welcome || vm.guideReplay) {
        if (step > GuidePage.Welcome) seekTo(step - 1) else vm.completeGuide()
    }

    // Entering chapter 01 asks for RECORD_AUDIO once if needed; an existing grant starts the meter
    // immediately. Capture belongs only to this visible chapter.
    LaunchedEffect(step) {
        if (step == GuidePage.Microphone) {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
            micPermissionGranted = granted
            if (!granted && !micPermissionAsked) requestGuideMic()
        }
    }
    LaunchedEffect(step, micPermissionGranted) {
        if (step == GuidePage.Microphone && micPermissionGranted) {
            vm.startGuideMic()
        } else if (step != GuidePage.Microphone) {
            vm.stopGuideMic()
        }
    }
    DisposableEffect(lifecycleOwner, step) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> {
                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                        PackageManager.PERMISSION_GRANTED
                    if (step == GuidePage.Microphone) {
                        micPermissionGranted = granted
                        if (granted) vm.startGuideMic()
                    }
                }
                Lifecycle.Event.ON_STOP -> if (step == GuidePage.Microphone) vm.stopGuideMic()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (step == GuidePage.Microphone) vm.stopGuideMic()
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(YColors.Bg)) {
        val compact = maxWidth > maxHeight
        val safe = WindowInsets.safeDrawing
        val headingGap = if (compact) 2.dp else 4.dp
        val horizontal = if (compact) 20.dp else 22.dp

        LaunchedEffect(compact, step) {
            if (compact && step == GuidePage.Orientation) orientationTried = true
        }

        val canContinue = when (step) {
            GuidePage.Welcome -> true
            GuidePage.Microphone -> vm.guideMicUi.heard
            GuidePage.Tabs -> GuideProgress.allTabsVisited(visitedTabs)
            GuidePage.Controls -> GuideProgress.allActionsTried(controlsMask)
            GuidePage.Ribbon -> GuideProgress.allGesturesTried(gestureMask)
            GuidePage.Feedback -> GuideProgress.allGradesOpened(gradesMask)
            else -> orientationTried
        }
        val actionLabel = when (step) {
            GuidePage.Welcome -> "Начать знакомство"
            GuidePage.Microphone -> when {
                canContinue -> "Далее: пять вкладок"
                !micPermissionGranted -> "Разрешите микрофон"
                vm.guideMicUi.error != null -> "Попробуйте ещё раз"
                else -> "Издайте звук"
            }
            GuidePage.Tabs -> if (canContinue) "Далее: управление" else "Изучено ${GuideProgress.tabCount(visitedTabs)} из 5"
            GuidePage.Controls -> if (canContinue) "Далее: жесты ленты" else "Пройдено ${GuideProgress.actionCount(controlsMask)} из 5"
            GuidePage.Ribbon -> if (canContinue) "Далее: обратная связь" else "Пройдено ${GuideProgress.gestureCount(gestureMask)} из 2"
            GuidePage.Feedback -> if (canContinue) "Далее: ориентация" else "Открыто ${GuideProgress.gradeCount(gradesMask)} из 3"
            else -> if (canContinue) "Готово — к практике" else "Попробуйте поворот"
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(safe)
                .padding(horizontal = horizontal, vertical = headingGap),
        ) {
            GuideTopBar(
                compact = compact,
                replay = vm.guideReplay,
                onSkip = vm::completeGuide,
            )
            if (step > GuidePage.Welcome) {
                GuideProgressBar(chapter = step, compact = compact)
            }
            Spacer(Modifier.height(if (compact) 2.dp else 4.dp))
            Crossfade(
                targetState = step,
                modifier = Modifier.fillMaxWidth().weight(1f),
                animationSpec = tween(230, easing = FastOutSlowInEasing),
                label = "guideChapter",
            ) { page ->
                when (page) {
                    GuidePage.Welcome -> GuideWelcome(compact = compact)

                    GuidePage.Microphone -> GuideLessonLayout(
                        compact = compact,
                        eyebrow = "01 · МИКРОФОН",
                        title = "Проверьте микрофон",
                        body = "Сыграйте ноту, свистните или скажите «а-а». Шаг засчитается, когда микрофон действительно услышит звук. Запись не сохраняется.",
                        tasks = {
                            val heard = vm.guideMicUi.heard
                            GuideTaskChips(
                                compact = compact,
                                items = listOf(GuideTaskItem(if (heard) "Звук услышан" else "Издать любой звук", heard)),
                            )
                        },
                    ) {
                        if (micPermissionGranted) {
                            GuideMicLiveVisual(
                                ui = vm.guideMicUi,
                                compact = compact,
                                onRetry = vm::startGuideMic,
                            )
                        } else {
                            GuideMicPermissionVisual(
                                denied = micPermissionDenied,
                                compact = compact,
                                onRequest = requestGuideMic,
                                onOpenSettings = openAppSettings,
                            )
                        }
                    }

                    GuidePage.Tabs -> GuideLessonLayout(
                        compact = compact,
                        eyebrow = "02 · НАВИГАЦИЯ",
                        title = "Пять вкладок —\nпять дел",
                        body = "Нажмите на каждую вкладку в макете — у каждой своя задача. Откройте все пять, чтобы продолжить.",
                        tasks = {
                            val count = GuideProgress.tabCount(visitedTabs)
                            GuideTaskChips(
                                compact = compact,
                                items = listOf(GuideTaskItem("Открыть все вкладки · $count из 5", count == 5)),
                            )
                        },
                    ) {
                        GuideTabsDemo(
                            selected = selectedTab,
                            visited = visitedTabs,
                            compact = compact,
                            onSelect = { index ->
                                selectedTab = index
                                visitedTabs = visitedTabs or (1 shl index)
                            },
                        )
                    }

                    GuidePage.Controls -> GuideLessonLayout(
                        compact = compact,
                        eyebrow = "03 · УПРАВЛЕНИЕ МУЗЫКОЙ",
                        title = "Попробуйте пульт",
                        body = "Нажмите ▶, поставьте паузу, измените темп, переключите метроном и режим. Темп или метроном начинают занятие заново. В «Играть» звучит только метроном: микрофон здесь не записывается.",
                        tasks = {
                            GuideTaskChips(
                                compact = compact,
                                items = listOf(
                                    GuideTaskItem("Запустить", controlsMask and GuideProgress.ActionPlay != 0),
                                    GuideTaskItem("Пауза", controlsMask and GuideProgress.ActionPause != 0),
                                    GuideTaskItem("Темп − / +", controlsMask and GuideProgress.ActionTempo != 0),
                                    GuideTaskItem("Метроном", controlsMask and GuideProgress.ActionMetronome != 0),
                                    GuideTaskItem("Сменить режим", controlsMask and GuideProgress.ActionMode != 0),
                                ),
                            )
                        },
                    ) {
                        GuideSandbox(
                            vm = vm,
                            compact = compact,
                            focus = SandboxFocus.Controls,
                            zoom = guideZoom,
                            onZoomChange = { candidate ->
                                guideZoom = TrackViewport.clampZoom(candidate)
                            },
                            onZoomStep = { delta ->
                                guideZoom = TrackViewport.clampZoom(guideZoom + delta)
                            },
                            onScrubCommit = { vm.guideCommitSeek() },
                            onAction = { bit -> controlsMask = controlsMask or bit },
                        )
                    }

                    GuidePage.Ribbon -> GuideLessonLayout(
                        compact = compact,
                        eyebrow = "04 · ЖЕСТЫ ЛЕНТЫ",
                        title = "Попробуйте жесты",
                        body = "Разведите два пальца на ленте — она увеличится. Поставьте паузу и проведите по ленте одним пальцем: влево — вперёд, вправо — назад.",
                        tasks = {
                            GuideTaskChips(
                                compact = compact,
                                items = listOf(
                                    GuideTaskItem("Изменить масштаб", gestureMask and GuideProgress.GestureZoom != 0),
                                    GuideTaskItem("Перемотать ленту", gestureMask and GuideProgress.GestureScrub != 0),
                                ),
                            )
                        },
                    ) {
                        GuideSandbox(
                            vm = vm,
                            compact = compact,
                            focus = SandboxFocus.Ribbon,
                            zoom = guideZoom,
                            onZoomChange = { candidate ->
                                val clamped = TrackViewport.clampZoom(candidate)
                                if (abs(clamped - guideZoom) >= 0.015f) {
                                    guideZoom = clamped
                                    gestureMask = gestureMask or GuideProgress.GestureZoom
                                }
                            },
                            onZoomStep = { delta ->
                                val next = TrackViewport.clampZoom(guideZoom + delta)
                                if (abs(next - guideZoom) >= 0.005f) {
                                    guideZoom = next
                                    gestureMask = gestureMask or GuideProgress.GestureZoom
                                }
                            },
                            onScrubCommit = {
                                if (vm.guideCommitSeek()) {
                                    gestureMask = gestureMask or GuideProgress.GestureScrub
                                }
                            },
                            onAction = {},
                        )
                    }

                    GuidePage.Feedback -> GuideLessonLayout(
                        compact = compact,
                        eyebrow = "05 · ОБРАТНАЯ СВЯЗЬ",
                        title = "Нажмите на цвета",
                        body = "Во время игры цвет кружка говорит, как сыграна нота. Нажмите на зелёный, оранжевый и красный, чтобы узнать правила. В «Слушать» оценки нет.",
                        tasks = {
                            GuideTaskChips(
                                compact = compact,
                                items = listOf(
                                    GuideTaskItem("Зелёный", gradesMask and GuideProgress.GradeGood != 0),
                                    GuideTaskItem("Оранжевый", gradesMask and GuideProgress.GradeAlmost != 0),
                                    GuideTaskItem("Красный", gradesMask and GuideProgress.GradeBad != 0),
                                ),
                            )
                        },
                    ) {
                        GuideFeedbackDemo(
                            openedMask = gradesMask,
                            selectedGrade = gradeFocus,
                            selectedAction = actionFocus,
                            compact = compact,
                            onOpenGrade = { index, bit ->
                                gradeFocus = index
                                gradesMask = gradesMask or bit
                            },
                            onAction = { index -> actionFocus = index },
                        )
                    }

                    else -> GuideLessonLayout(
                        compact = compact,
                        eyebrow = "06 · ОРИЕНТАЦИЯ",
                        title = "Поверните телефон",
                        body = "Нажмите «Повернуть макет» или поверните устройство. Интерфейс сам перестроится: меню переедет вниз или влево, а ленте занятий станет просторнее. Автоповорот можно выключить в настройках.",
                        tasks = {
                            GuideTaskChips(
                                compact = compact,
                                items = listOf(GuideTaskItem("Попробовать поворот", orientationTried)),
                            )
                        },
                    ) {
                        GuideOrientationDemo(
                            mockLandscape = mockLandscape,
                            compact = compact,
                            onToggle = {
                                mockLandscape = !mockLandscape
                                orientationTried = true
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.height(if (compact) 2.dp else 4.dp))
            GuideFooter(
                compact = compact,
                showBack = step > GuidePage.Welcome,
                enabled = canContinue,
                label = actionLabel,
                finalAction = step == GuidePage.Orientation,
                onBack = { if (step > GuidePage.Welcome) seekTo(step - 1) },
                onAction = {
                    if (!canContinue) return@GuideFooter
                    when (step) {
                        GuidePage.Welcome -> step = GuidePage.Microphone
                        GuidePage.Microphone -> step = GuidePage.Tabs
                        GuidePage.Tabs -> {
                            vm.guideResetSandbox()
                            step = GuidePage.Controls
                        }
                        GuidePage.Controls -> {
                            vm.guideResetSandbox()
                            // A fresh ribbon starts at 1×; the learner's zoom is then preserved
                            // through pause, play and any real orientation change on the next page.
                            guideZoom = 1f
                            step = GuidePage.Ribbon
                        }
                        GuidePage.Ribbon -> {
                            vm.guideResetSandbox()
                            step = GuidePage.Feedback
                        }
                        GuidePage.Feedback -> step = GuidePage.Orientation
                        else -> vm.completeGuide()
                    }
                },
            )
        }
    }
}

@Composable
private fun GuideTopBar(compact: Boolean, replay: Boolean, onSkip: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().height(if (compact) 30.dp else 36.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BrandMark()
            Spacer(Modifier.width(8.dp))
            BrandWordmark()
        }
        Pressable(
            onClick = onSkip,
            modifier = Modifier.height(32.dp).clip(RoundedCornerShape(100.dp)).padding(horizontal = 8.dp),
            shape = RoundedCornerShape(100.dp),
            pressScale = 0.95f,
            description = if (replay) "Закрыть гид" else "Пропустить гид",
        ) {
            Box(Modifier.fillMaxHeight(), contentAlignment = Alignment.Center) {
                Text(
                    text = if (replay) "Закрыть" else "Пропустить",
                    color = YColors.Muted,
                    fontFamily = YFonts.Manrope,
                    fontWeight = FontWeight.W700,
                    fontSize = if (compact) 10.8.sp else 11.3.sp,
                    lineHeight = 14.sp,
                    letterSpacing = 0.04.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun GuideProgressBar(chapter: Int, compact: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = if (compact) 2.dp else 5.dp).height(if (compact) 15.dp else 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 4.dp),
        ) {
            repeat(GuideProgress.ChapterCount) { index ->
                val number = index + 1
                val fill by animateColorAsState(
                    targetValue = when {
                        number < chapter -> YColors.Clay.copy(alpha = 0.42f)
                        number == chapter -> YColors.ClayDark
                        else -> YColors.Track
                    },
                    animationSpec = tween(240, easing = FastOutSlowInEasing),
                    label = "guideProgressSegment",
                )
                Box(Modifier.weight(1f).height(if (compact) 3.dp else 4.dp).background(fill, RoundedCornerShape(10.dp)))
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = "ШАГ $chapter ИЗ ${GuideProgress.ChapterCount}",
            color = YColors.Muted,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W800,
            fontSize = if (compact) 8.2.sp else 8.8.sp,
            lineHeight = 11.sp,
            letterSpacing = 1.02.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun GuideFooter(
    compact: Boolean,
    showBack: Boolean,
    enabled: Boolean,
    label: String,
    finalAction: Boolean,
    onBack: () -> Unit,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().height(if (compact) 42.dp else 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showBack) {
            val backSize = if (compact) 40.dp else 48.dp
            Pressable(
                onClick = onBack,
                modifier = Modifier.size(backSize).background(YColors.Surface, CircleShape).border(1.dp, YColors.LineStrong, CircleShape),
                shape = CircleShape,
                pressScale = 0.93f,
                description = "Назад к предыдущему шагу",
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    AppIcon(AppIcons.ChevronLeft, contentDescription = null, modifier = Modifier.size(if (compact) 19.dp else 21.dp), tint = YColors.Ink2)
                }
            }
            Spacer(Modifier.width(if (compact) 9.dp else 10.dp))
        }
        val shape = RoundedCornerShape(if (compact) 15.dp else 18.dp)
        val background by animateColorAsState(
            targetValue = if (enabled) YColors.ClayDark else YColors.ClaySoft.copy(alpha = 0.72f),
            animationSpec = tween(190, easing = FastOutSlowInEasing),
            label = "guideCtaBackground",
        )
        val foreground by animateColorAsState(
            targetValue = if (enabled) YColors.CreamSoft else YColors.ClayDark.copy(alpha = 0.72f),
            animationSpec = tween(190, easing = FastOutSlowInEasing),
            label = "guideCtaForeground",
        )
        Pressable(
            onClick = onAction,
            enabled = enabled,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .then(
                    if (enabled) {
                        Modifier.shadow(
                            elevation = if (compact) 3.dp else 5.dp,
                            shape = shape,
                            ambientColor = Color(0x55733E27),
                            spotColor = Color(0x55733E27),
                        )
                    } else {
                        Modifier
                    },
                )
                .background(background, shape)
                .then(if (enabled) Modifier else Modifier.border(1.dp, YColors.ClayDark.copy(alpha = 0.16f), shape)),
            shape = shape,
            pressScale = 0.978f,
            description = label,
        ) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = if (compact) 12.dp else 16.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = label,
                    color = foreground,
                    fontFamily = YFonts.Manrope,
                    fontWeight = FontWeight.W700,
                    fontSize = if (compact) 12.2.sp else 14.sp,
                    lineHeight = 18.sp,
                    letterSpacing = 0.07.sp,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                )
                if (enabled) {
                    Spacer(Modifier.width(8.dp))
                    AppIcon(
                        icon = if (finalAction) AppIcons.Check else AppIcons.ArrowRight,
                        contentDescription = null,
                        modifier = Modifier.size(if (compact) 15.dp else 17.dp),
                        tint = foreground,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GuideTaskChips(compact: Boolean, items: List<GuideTaskItem>) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 6.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
    ) {
        items.forEach { item ->
            val background by animateColorAsState(
                targetValue = if (item.done) YColors.OliveSoft else YColors.Surface.copy(alpha = 0.74f),
                animationSpec = tween(180, easing = FastOutSlowInEasing),
                label = "taskBackground",
            )
            val outline by animateColorAsState(
                targetValue = if (item.done) Color.Transparent else YColors.LineStrong,
                animationSpec = tween(180, easing = FastOutSlowInEasing),
                label = "taskOutline",
            )
            val foreground = if (item.done) YColors.OliveDark else YColors.Ink2
            Row(
                modifier = Modifier
                    .height(if (compact) 23.dp else 27.dp)
                    .background(background, RoundedCornerShape(100.dp))
                    .border(1.dp, outline, RoundedCornerShape(100.dp))
                    .padding(start = if (compact) 7.dp else 8.dp, end = if (compact) 8.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 5.dp),
            ) {
                if (item.done) {
                    AppIcon(AppIcons.Check, contentDescription = null, modifier = Modifier.size(if (compact) 10.5.dp else 12.dp), tint = YColors.OliveDark)
                } else {
                    Box(Modifier.size(if (compact) 5.dp else 5.5.dp).background(YColors.Clay.copy(alpha = 0.65f), CircleShape))
                }
                Text(
                    text = item.label,
                    color = foreground,
                    fontFamily = YFonts.Manrope,
                    fontWeight = if (item.done) FontWeight.W700 else FontWeight.W600,
                    fontSize = if (compact) 9.1.sp else 9.9.sp,
                    lineHeight = 13.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun GuideLessonLayout(
    compact: Boolean,
    eyebrow: String,
    title: String,
    body: String,
    tasks: (@Composable () -> Unit)? = null,
    visual: @Composable () -> Unit,
) {
    if (compact) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(0.87f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(top = 2.dp, bottom = 2.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                GuideCopy(compact = true, eyebrow = eyebrow, title = title, body = body)
                if (tasks != null) {
                    Spacer(Modifier.height(7.dp))
                    tasks()
                }
            }
            Box(
                modifier = Modifier.weight(1.13f).fillMaxHeight(),
                contentAlignment = Alignment.Center,
            ) {
                visual()
            }
        }
    } else {
        Column(Modifier.fillMaxSize()) {
            GuideCopy(compact = false, eyebrow = eyebrow, title = title, body = body)
            if (tasks != null) {
                Spacer(Modifier.height(9.dp))
                tasks()
            }
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                visual()
            }
        }
    }
}

@Composable
private fun GuideCopy(compact: Boolean, eyebrow: String, title: String, body: String) {
    Column(Modifier.fillMaxWidth().padding(top = if (compact) 0.dp else 6.dp)) {
        Text(
            text = eyebrow,
            color = YColors.ClayDark,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W800,
            fontSize = if (compact) 8.6.sp else 9.6.sp,
            lineHeight = if (compact) 11.sp else 13.sp,
            letterSpacing = if (compact) 1.05.sp else 1.28.sp,
            maxLines = 1,
        )
        Text(
            text = title,
            modifier = Modifier.padding(top = if (compact) 3.dp else 5.dp),
            color = YColors.Ink,
            fontFamily = YFonts.Literata,
            fontWeight = FontWeight.W400,
            fontSize = if (compact) 24.sp else 31.sp,
            lineHeight = if (compact) 27.5.sp else 35.sp,
            letterSpacing = if (compact) (-0.48).sp else (-0.66).sp,
            maxLines = 3,
        )
        Text(
            text = body,
            modifier = Modifier.padding(top = if (compact) 5.dp else 7.dp),
            color = YColors.Ink2,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W500,
            fontSize = if (compact) 11.4.sp else 13.sp,
            lineHeight = if (compact) 16.8.sp else 19.8.sp,
        )
    }
}

@Composable
private fun GuideWelcome(compact: Boolean) {
    if (compact) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = "ПЕРВОЕ ЗНАКОМСТВО",
                    color = YColors.ClayDark,
                    fontFamily = YFonts.Manrope,
                    fontWeight = FontWeight.W800,
                    fontSize = 8.8.sp,
                    lineHeight = 12.sp,
                    letterSpacing = 1.2.sp,
                )
                Text(
                    text = "Тихая студия\nдля вашей гитары",
                    modifier = Modifier.padding(top = 5.dp),
                    color = YColors.Ink,
                    fontFamily = YFonts.Literata,
                    fontWeight = FontWeight.W400,
                    fontSize = 29.sp,
                    lineHeight = 32.sp,
                    letterSpacing = (-0.6).sp,
                )
                Text(
                    text = "Шесть коротких шагов: проверим микрофон, разберём вкладки и управление музыкой. Всё можно трогать прямо здесь.",
                    modifier = Modifier.padding(top = 7.dp),
                    color = YColors.Ink2,
                    fontFamily = YFonts.Manrope,
                    fontWeight = FontWeight.W500,
                    fontSize = 11.6.sp,
                    lineHeight = 17.sp,
                )
                Spacer(Modifier.height(10.dp))
                WelcomeMetaChips(compact = true)
            }
            GuideWelcomeArt(
                compact = true,
                modifier = Modifier.weight(1.02f).fillMaxHeight(),
            )
        }
    } else {
        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "ПЕРВОЕ ЗНАКОМСТВО",
                color = YColors.ClayDark,
                fontFamily = YFonts.Manrope,
                fontWeight = FontWeight.W800,
                fontSize = 9.8.sp,
                lineHeight = 13.sp,
                letterSpacing = 1.35.sp,
            )
            Text(
                text = "Тихая студия\nдля вашей гитары",
                modifier = Modifier.padding(top = 7.dp),
                color = YColors.Ink,
                fontFamily = YFonts.Literata,
                fontWeight = FontWeight.W400,
                fontSize = 37.sp,
                lineHeight = 39.5.sp,
                letterSpacing = (-0.86).sp,
            )
            Text(
                text = "Шесть коротких шагов: проверим микрофон, разберём вкладки и управление музыкой. Всё можно трогать прямо здесь.",
                modifier = Modifier.padding(top = 10.dp),
                color = YColors.Ink2,
                fontFamily = YFonts.Manrope,
                fontWeight = FontWeight.W500,
                fontSize = 13.1.sp,
                lineHeight = 20.2.sp,
            )
            Spacer(Modifier.height(17.dp))
            GuideWelcomeArt(
                compact = false,
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
            Spacer(Modifier.height(14.dp))
            WelcomeMetaChips(compact = false)
            Spacer(Modifier.height(4.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WelcomeMetaChips(compact: Boolean) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        GuideMetaChip(AppIcons.Lessons, "5 вкладок", YColors.ClayDark, YColors.ClaySoft, compact)
        GuideMetaChip(AppIcons.Info, "6 глав гида", YColors.OliveDark, YColors.OliveSoft, compact)
        GuideMetaChip(AppIcons.Clock, "≈ 2 минуты", YColors.ClayDark, YColors.Surface, compact)
    }
}

@Composable
private fun GuideMetaChip(icon: ImageVector, text: String, tint: Color, background: Color, compact: Boolean) {
    Row(
        modifier = Modifier
            .height(if (compact) 25.dp else 30.dp)
            .background(background, RoundedCornerShape(100.dp))
            .border(1.dp, if (background == YColors.Surface) YColors.Line else Color.Transparent, RoundedCornerShape(100.dp))
            .padding(horizontal = if (compact) 8.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 5.dp),
    ) {
        AppIcon(icon, contentDescription = null, modifier = Modifier.size(if (compact) 11.5.dp else 13.dp), tint = tint)
        Text(
            text = text,
            color = tint,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W700,
            fontSize = if (compact) 9.1.sp else 10.2.sp,
            lineHeight = 13.sp,
            maxLines = 1,
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Playable sandbox: the real transport components and the real ribbon, wired to a private
// guide-only player in StudioViewModel. It never writes records, never opens the microphone.
// ---------------------------------------------------------------------------------------------

@Composable
private fun GuideSandbox(
    vm: StudioViewModel,
    compact: Boolean,
    focus: SandboxFocus,
    zoom: Float,
    onZoomChange: (Float) -> Unit,
    onZoomStep: (Float) -> Unit,
    onScrubCommit: () -> Unit,
    onAction: (Int) -> Unit,
) {
    val ui = vm.guidePracticeUi
    val item = GuideMusic.item
    val tokens = remember {
        item.exercise.events.mapNotNull { event ->
            val midi = event.midi ?: return@mapNotNull null
            DiagramToken(
                label = event.finger ?: "•",
                lane = event.lane.toFloat(),
                chord = event.chordName,
                beat = event.beat,
            )
        }
    }
    val transitions = remember { ChordTimeline.transitions(item) }
    val timelineBeat = ui.elapsedBeats.coerceAtLeast(0f).coerceAtMost(GuideMusic.totalBeats)
    val guide = ChordTimeline.guide(item, timelineBeat)
    val scrubbingEnabled = ui.phase == PracticePhase.Idle || ui.phase == PracticePhase.Paused
    val playing = ui.phase == PracticePhase.Running || ui.phase == PracticePhase.CountIn || ui.phase == PracticePhase.Preparing
    val feedback = guideFeedback(ui)
    val controls = focus == SandboxFocus.Controls

    val onPlay: () -> Unit = {
        when (ui.phase) {
            PracticePhase.Idle -> {
                vm.guideTogglePlayback()
                if (controls) onAction(GuideProgress.ActionPlay)
            }
            PracticePhase.Paused -> vm.guideTogglePlayback()
            PracticePhase.Running, PracticePhase.CountIn -> {
                vm.guideTogglePlayback()
                if (controls) onAction(GuideProgress.ActionPause)
            }
            PracticePhase.Preparing -> Unit
        }
    }
    val onTempo: (Int) -> Unit = { delta ->
        vm.guideChangeTempo(delta)
        if (controls) onAction(GuideProgress.ActionTempo)
    }
    val onMetro: () -> Unit = {
        vm.guideToggleMetronome()
        if (controls) onAction(GuideProgress.ActionMetronome)
    }
    val onMode: (PracticeMode) -> Unit = { mode ->
        if (mode != ui.mode) {
            vm.guideSetMode(mode)
            if (controls) onAction(GuideProgress.ActionMode)
        }
    }
    val onDiagramZoom: (Float) -> Unit = { candidate -> onZoomChange(candidate) }
    val onScrubPreview: (Float) -> Unit = vm::guidePreviewSeek
    val onScrubCancel: (Float) -> Unit = vm::guideCancelPreviewSeek

    val card: @Composable (Dp) -> Unit = { height ->
        GuideRibbonCard(
            ui = ui,
            chordName = guide.current,
            upcoming = guide.upcoming,
            progressionIndex = guide.progressionIndex,
            tokens = tokens,
            transitions = transitions,
            zoom = zoom,
            totalBeats = GuideMusic.totalBeats,
            scrubbingEnabled = scrubbingEnabled,
            compact = compact,
            focus = focus,
            modifier = Modifier.fillMaxWidth().height(height),
            onZoomChange = onDiagramZoom,
            onZoomStep = onZoomStep,
            onScrubPreview = onScrubPreview,
            onScrubCommit = onScrubCommit,
            onScrubCancel = onScrubCancel,
        )
    }

    if (compact) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (controls) {
                PracticeModeSwitch(
                    mode = ui.mode,
                    compact = true,
                    onSelect = onMode,
                    modifier = Modifier.width(190.dp),
                )
                Spacer(Modifier.height(4.dp))
            }
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                val reserve = 68.dp
                val cardHeight = (maxHeight - reserve).coerceAtLeast(118.dp)
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                    card(cardHeight)
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            GuideFeedbackLine(
                                title = feedback.title,
                                detail = feedback.detail,
                                tone = feedback.tone,
                                showMic = ui.mode == PracticeMode.Practice,
                                compact = true,
                            )
                        }
                        FocusTransport(
                            bpm = ui.bpm,
                            compact = true,
                            playing = playing,
                            metroOn = ui.metroOn,
                            onTogglePlay = onPlay,
                            onToggleMetro = onMetro,
                            onTempoDown = { onTempo(-GuideMusic.bpmStep) },
                            onTempoUp = { onTempo(GuideMusic.bpmStep) },
                            playDescription = if (playing) "Поставить на паузу" else if (ui.phase == PracticePhase.Paused) "Продолжить" else "Запустить плеер",
                            layoutWidth = 254.dp,
                        )
                    }
                }
            }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (controls) {
                PracticeModeSwitch(
                    mode = ui.mode,
                    compact = false,
                    onSelect = onMode,
                    modifier = Modifier.width(236.dp),
                )
            }
            Spacer(Modifier.height(if (controls) 10.dp else 0.dp))
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                val reserved = if (controls) 116.dp else 106.dp
                val desired = if (controls) 362.dp else 376.dp
                val maxAvailable = (maxHeight - reserved).coerceAtLeast(168.dp)
                val cardHeight = minOf(desired, maxAvailable)
                Column(
                    modifier = Modifier.fillMaxSize().padding(bottom = if (controls && maxAvailable > desired) 0.dp else 0.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    card(cardHeight)
                    Spacer(Modifier.height(10.dp))
                    GuideFeedbackLine(
                        title = feedback.title,
                        detail = feedback.detail,
                        tone = feedback.tone,
                        showMic = ui.mode == PracticeMode.Practice,
                        compact = true,
                    )
                    Spacer(Modifier.height(7.dp))
                    FocusTransport(
                        bpm = ui.bpm,
                        compact = true,
                        playing = playing,
                        metroOn = ui.metroOn,
                        onTogglePlay = onPlay,
                        onToggleMetro = onMetro,
                        onTempoDown = { onTempo(-GuideMusic.bpmStep) },
                        onTempoUp = { onTempo(GuideMusic.bpmStep) },
                        playDescription = if (playing) "Поставить на паузу" else if (ui.phase == PracticePhase.Paused) "Продолжить" else "Запустить плеер",
                        layoutWidth = 300.dp,
                    )
                }
            }
        }
    }
}

private data class GuideFeedbackCopy(val title: String, val detail: String?, val tone: FeedbackTone)

private fun guideFeedback(ui: GuidePracticeUi): GuideFeedbackCopy {
    if (ui.message != null && ui.phase == PracticePhase.Idle) {
        return GuideFeedbackCopy("Нужно внимание", ui.message, FeedbackTone.Attention)
    }
    return when (ui.phase) {
        PracticePhase.Preparing -> GuideFeedbackCopy("Готовим звук…", null, FeedbackTone.Neutral)
        PracticePhase.CountIn -> GuideFeedbackCopy(
            if (ui.mode == PracticeMode.Practice && !ui.metroOn) "Приготовьтесь" else "Приготовьтесь · отсчёт",
            null,
            FeedbackTone.Positive,
        )
        PracticePhase.Running -> GuideFeedbackCopy(
            when {
                ui.mode == PracticeMode.Listen -> "Звучит эталон"
                ui.metroOn -> "Играйте под метроном"
                else -> "Играйте без метронома"
            },
            null,
            FeedbackTone.Positive,
        )
        PracticePhase.Paused -> GuideFeedbackCopy("Пауза · можно листать", null, FeedbackTone.Attention)
        PracticePhase.Idle -> GuideFeedbackCopy(
            when {
                ui.mode == PracticeMode.Practice && !ui.metroOn -> "Метроном выключен · включите справа"
                ui.mode == PracticeMode.Practice -> "Отсчёт 4 доли, затем метроном"
                ui.elapsedBeats > 0.05f -> "Место старта выбрано"
                else -> "Звук готов · нажмите ▶"
            },
            null,
            FeedbackTone.Neutral,
        )
    }
}

/**
 * Guide-only status line. Unlike the lesson screen it omits the microphone glyph while
 * listening to the reference, so the onboarding never implies that «Слушать» records audio.
 */
@Composable
private fun GuideFeedbackLine(
    title: String,
    detail: String?,
    tone: FeedbackTone,
    showMic: Boolean,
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
        modifier = modifier.padding(horizontal = if (compact) 4.dp else 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        PulsingDot(dotColor, size = 6.dp)
        if (showMic) {
            AppIcon(AppIcons.Mic, contentDescription = null, modifier = Modifier.size(14.dp), tint = accent)
        }
        Text(
            text = title,
            color = accent,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W700,
            fontSize = if (compact) 10.6.sp else 11.sp,
            lineHeight = 15.sp,
            maxLines = 2,
        )
        if (!detail.isNullOrBlank()) {
            Text(
                text = detail,
                modifier = Modifier.weight(1f, fill = false),
                color = if (tone == FeedbackTone.Attention) YColors.ClayDark else YColors.OliveDark,
                fontFamily = YFonts.Manrope,
                fontWeight = FontWeight.W600,
                fontSize = if (compact) 10.2.sp else 10.8.sp,
                lineHeight = 15.sp,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun GuideRibbonCard(
    ui: GuidePracticeUi,
    chordName: String,
    upcoming: String?,
    progressionIndex: Int,
    tokens: List<DiagramToken>,
    transitions: List<com.yourhmusician.app.content.ChordTransition>,
    zoom: Float,
    totalBeats: Float,
    scrubbingEnabled: Boolean,
    compact: Boolean,
    focus: SandboxFocus,
    modifier: Modifier = Modifier,
    onZoomChange: (Float) -> Unit,
    onZoomStep: (Float) -> Unit,
    onScrubPreview: (Float) -> Unit,
    onScrubCommit: () -> Unit,
    onScrubCancel: (Float) -> Unit,
) {
    val chord = StudioContent.chords[chordName] ?: StudioContent.chords.getValue("Am")
    val shape = RoundedCornerShape(if (compact) 22.dp else 25.dp)
    Column(
        modifier = modifier
            .shadow(if (compact) 4.dp else 6.dp, shape, ambientColor = Color(0x40583A24), spotColor = Color(0x40583A24))
            .background(YColors.Surface, shape)
            .border(1.dp, YColors.Line, shape)
            .padding(
                start = if (compact) 12.dp else 15.dp,
                end = if (compact) 10.dp else 12.dp,
                top = if (compact) 7.dp else 12.dp,
                bottom = if (compact) 2.dp else 4.dp,
            ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(if (compact) 39.dp else 67.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (!compact) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(Modifier.size(5.dp).background(YColors.Clay, CircleShape))
                        Text(
                            text = "СЕЙЧАС",
                            color = YColors.ClayDark,
                            fontFamily = YFonts.Manrope,
                            fontWeight = FontWeight.W800,
                            fontSize = 8.4.sp,
                            lineHeight = 11.sp,
                            letterSpacing = 1.22.sp,
                            maxLines = 1,
                        )
                    }
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = chord.name,
                        color = YColors.Ink,
                        fontFamily = YFonts.LiterataChord,
                        fontWeight = FontWeight.W500,
                        fontSize = if (compact) 33.sp else 37.sp,
                        lineHeight = if (compact) 35.sp else 39.sp,
                        letterSpacing = if (compact) (-1.3).sp else (-1.6).sp,
                        maxLines = 1,
                    )
                    if (upcoming != null) {
                        Text(
                            text = "→ $upcoming",
                            modifier = Modifier.padding(start = 7.dp, bottom = if (compact) 2.dp else 4.dp),
                            color = YColors.ClayDark,
                            fontFamily = YFonts.Manrope,
                            fontWeight = FontWeight.W800,
                            fontSize = if (compact) 10.2.sp else 11.5.sp,
                            lineHeight = 14.sp,
                            maxLines = 1,
                        )
                    }
                }
            }
            if (focus == SandboxFocus.Ribbon) {
                GuideZoomStepper(
                    zoom = zoom,
                    compact = compact,
                    onStep = onZoomStep,
                )
            } else {
                GuideChordRoad(
                    progression = GuideMusic.item.progression,
                    currentIndex = progressionIndex,
                    compact = compact,
                )
            }
        }
        PickingDiagram(
            mode = PickingMode.Song,
            tokens = tokens,
            currentBeat = ui.elapsedBeats,
            grades = emptyList(),
            transitions = transitions,
            zoom = zoom,
            totalBeats = totalBeats,
            scrubbingEnabled = scrubbingEnabled,
            onZoomChange = onZoomChange,
            onScrubPreview = onScrubPreview,
            onScrubCommit = onScrubCommit,
            onScrubCancel = onScrubCancel,
            scale = if (compact) 0.78f else 0.96f,
            modifier = Modifier.fillMaxWidth().weight(1f).padding(top = if (compact) 1.dp else 2.dp),
        )
    }
}

@Composable
private fun GuideChordRoad(progression: List<String>, currentIndex: Int, compact: Boolean) {
    Row(
        modifier = Modifier.padding(end = if (compact) 2.dp else 3.dp),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        progression.forEachIndexed { index, chord ->
            val current = index == currentIndex
            val passed = index < currentIndex
            val background by animateColorAsState(
                targetValue = when {
                    current -> YColors.ClayDark
                    passed -> YColors.OliveSoft
                    else -> YColors.Surface2
                },
                animationSpec = tween(180, easing = FastOutSlowInEasing),
                label = "guideRoadBackground",
            )
            val textColor = when {
                current -> YColors.Cream
                passed -> YColors.OliveDark
                else -> YColors.Ink2
            }
            Box(
                modifier = Modifier
                    .height(if (compact) 23.dp else 27.dp)
                    .background(background, RoundedCornerShape(8.dp))
                    .border(1.dp, if (current) Color.Transparent else YColors.Line, RoundedCornerShape(8.dp))
                    .padding(horizontal = if (compact) 8.dp else 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = chord,
                    color = textColor,
                    fontFamily = YFonts.Manrope,
                    fontWeight = FontWeight.W800,
                    fontSize = if (compact) 8.8.sp else 10.sp,
                    lineHeight = 13.sp,
                    letterSpacing = 0.08.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun GuideZoomStepper(zoom: Float, compact: Boolean, onStep: (Float) -> Unit) {
    val shape = RoundedCornerShape(100.dp)
    val canMinus = zoom > TrackViewport.MinZoom + 0.001f
    val canPlus = zoom < TrackViewport.MaxZoom - 0.001f
    Row(
        modifier = Modifier
            .height(if (compact) 32.dp else 36.dp)
            .background(YColors.Surface2, shape)
            .border(1.dp, YColors.Line, shape)
            .padding(horizontal = if (compact) 2.dp else 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GuideZoomButton("−", "Уменьшить масштаб ленты", canMinus, compact) { onStep(-0.25f) }
        Text(
            text = String.format(Locale.US, "%.1f", zoom).replace('.', ',') + "×",
            modifier = Modifier.widthIn(min = if (compact) 37.dp else 44.dp).padding(horizontal = 1.dp),
            color = YColors.Ink,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W800,
            fontSize = if (compact) 10.4.sp else 11.4.sp,
            lineHeight = 14.sp,
            letterSpacing = 0.1.sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        GuideZoomButton("+", "Увеличить масштаб ленты", canPlus, compact) { onStep(0.25f) }
    }
}

@Composable
private fun GuideZoomButton(label: String, description: String, enabled: Boolean, compact: Boolean, onClick: () -> Unit) {
    Pressable(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(if (compact) 29.dp else 32.dp),
        shape = CircleShape,
        pressScale = 0.88f,
        description = description,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = label,
                color = if (enabled) YColors.ClayDark else YColors.Muted.copy(alpha = 0.38f),
                fontFamily = YFonts.Manrope,
                fontWeight = FontWeight.W600,
                fontSize = if (compact) 18.sp else 20.sp,
                lineHeight = 20.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}
