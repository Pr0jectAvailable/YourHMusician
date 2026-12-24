package com.yourhmusician.app.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.yourhmusician.app.ui.components.AppIcon
import com.yourhmusician.app.ui.components.Pressable
import com.yourhmusician.app.ui.icons.AppIcons
import com.yourhmusician.app.ui.screens.HomeScreen
import com.yourhmusician.app.ui.screens.IntroLessonScreen
import com.yourhmusician.app.ui.screens.LessonScreen
import com.yourhmusician.app.ui.screens.LessonsScreen
import com.yourhmusician.app.ui.screens.ProgressScreen
import com.yourhmusician.app.ui.screens.ResultScreen
import com.yourhmusician.app.ui.screens.SettingsOverlay
import com.yourhmusician.app.ui.screens.SkillDetailOverlay
import com.yourhmusician.app.ui.screens.SongScreen
import com.yourhmusician.app.ui.screens.SongsScreen
import com.yourhmusician.app.ui.screens.TunerScreen
import com.yourhmusician.app.ui.theme.YColors
import com.yourhmusician.app.ui.theme.YFonts

private data class TabDestination(val screen: AppScreen, val label: String, val icon: ImageVector)

private val tabs = listOf(
    TabDestination(AppScreen.Home, "Сегодня", AppIcons.Home),
    TabDestination(AppScreen.Lessons, "Занятия", AppIcons.Lessons),
    TabDestination(AppScreen.Songs, "Песни", AppIcons.Note),
    TabDestination(AppScreen.Progress, "Прогресс", AppIcons.Chart),
    TabDestination(AppScreen.Tuner, "Тюнер", AppIcons.Tune),
)

@Composable
fun YourHMusicianApp(vm: StudioViewModel) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.togglePlayback() else vm.onMicrophoneDenied()
    }
    val onPlay: () -> Unit = {
        if (vm.needsMicPermissionToStart() &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED
        ) {
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            vm.togglePlayback()
        }
    }

    LaunchedEffect(vm.settings.autoRotate) {
        val act = activity ?: return@LaunchedEffect
        act.requestedOrientation = if (vm.settings.autoRotate) {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        } else if (act.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }

    if (vm.guideOpen) {
        // The interactive onboarding owns the whole window on first launch. It also replaces
        // the system bars' hidden state if replayed later from a focus screen's settings.
        SystemBarsEffect(hide = false)
        GuideFlow(vm = vm)
        return
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(YColors.Bg)) {
        val isLandscape = maxWidth > maxHeight
        val hideSystemBars = vm.screen == AppScreen.Lesson || vm.screen == AppScreen.Song || (vm.settingsOpen && isLandscape)
        SystemBarsEffect(hideSystemBars)
        BackHandler(enabled = vm.settingsOpen || vm.openSkillId != null || vm.screen != AppScreen.Home) {
            vm.handleBack()
        }
        Box(Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = vm.screen,
                modifier = Modifier.fillMaxSize(),
                transitionSpec = {
                    fadeIn(tween(150, easing = FastOutSlowInEasing)).togetherWith(fadeOut(tween(90, easing = FastOutSlowInEasing)))
                },
                label = "screenTransition",
            ) { screen ->
                when (screen) {
                    AppScreen.Home -> HomeScreen(vm = vm, isLandscape = isLandscape)
                    AppScreen.Lessons -> LessonsScreen(vm = vm, isLandscape = isLandscape)
                    AppScreen.Songs -> SongsScreen(vm = vm, isLandscape = isLandscape)
                    AppScreen.Progress -> ProgressScreen(vm = vm, isLandscape = isLandscape)
                    AppScreen.Tuner -> TunerScreen(vm = vm, isLandscape = isLandscape)
                    AppScreen.Lesson -> LessonScreen(vm = vm, compact = isLandscape, onTogglePlay = onPlay)
                    AppScreen.Song -> SongScreen(vm = vm, compact = isLandscape, onTogglePlay = onPlay)
                    AppScreen.Result -> ResultScreen(vm = vm, isLandscape = isLandscape)
                    AppScreen.Intro -> IntroLessonScreen(vm = vm, compact = isLandscape)
                }
            }
            if (isLandscape) {
                AnimatedVisibility(
                    visible = vm.screen.isMain,
                    modifier = Modifier.align(Alignment.CenterStart),
                    enter = slideInHorizontally(tween(220, easing = FastOutSlowInEasing)) { -it } + fadeIn(tween(180, easing = FastOutSlowInEasing)),
                    exit = slideOutHorizontally(tween(180, easing = FastOutSlowInEasing)) { -it } + fadeOut(tween(130, easing = FastOutSlowInEasing)),
                ) {
                    LandscapeRail(current = vm.screen, onNavigate = vm::navigate)
                }
            } else {
                AnimatedVisibility(
                    visible = vm.screen.isMain,
                    modifier = Modifier.align(Alignment.BottomCenter),
                    enter = slideInVertically(tween(220, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(180, easing = FastOutSlowInEasing)),
                    exit = slideOutVertically(tween(180, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(130, easing = FastOutSlowInEasing)),
                ) {
                    PortraitTabBar(current = vm.screen, onNavigate = vm::navigate)
                }
            }
        }

        SettingsOverlay(vm = vm, isLandscape = isLandscape)
        SkillDetailOverlay(
            skill = vm.skills().firstOrNull { it.id == vm.openSkillId },
            isLandscape = isLandscape,
            onClose = { vm.openSkill(null) },
        )
    }
}

@Composable
private fun PortraitTabBar(current: AppScreen, onNavigate: (AppScreen) -> Unit) {
    Column(Modifier.fillMaxWidth().background(YColors.TabBarBg).navigationBarsPadding()) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(YColors.Line))
        Row(Modifier.fillMaxWidth().height(64.dp).padding(start = 17.dp, end = 17.dp, top = 8.dp)) {
            tabs.forEach { tab ->
                val selected = current == tab.screen
                val tint by animateColorAsState(if (selected) YColors.ClayDark else Color(0xFF8B7E72), tween(170, easing = FastOutSlowInEasing), label = "tabTint")
                val iconBackground by animateColorAsState(if (selected) YColors.ClaySoft else Color.Transparent, tween(170, easing = FastOutSlowInEasing), label = "tabIconBackground")
                Pressable(
                    onClick = { onNavigate(tab.screen) },
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    shape = RoundedCornerShape(14.dp),
                    pressScale = 0.95f,
                    description = tab.label,
                ) {
                    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Top) {
                        Box(Modifier.width(49.dp).height(29.dp).background(iconBackground, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                            AppIcon(tab.icon, contentDescription = null, modifier = Modifier.size(22.dp), tint = tint)
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(tab.label, color = tint, fontFamily = YFonts.Manrope, fontWeight = if (selected) FontWeight.W700 else FontWeight.W600, fontSize = 10.sp, lineHeight = 12.sp, letterSpacing = 0.05.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun LandscapeRail(current: AppScreen, onNavigate: (AppScreen) -> Unit) {
    val density = LocalDensity.current
    val layoutDirection = androidx.compose.ui.platform.LocalLayoutDirection.current
    val statusTop = with(density) { WindowInsets.statusBars.getTop(this).toDp() }
    val navStart = with(density) { WindowInsets.navigationBars.getLeft(this, layoutDirection).toDp() }
    val navBottom = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
    Column(
        modifier = Modifier
            // With three-button navigation on the left, the rail begins to the right of the
            // system bar so no custom menu target can sit underneath Back/Home/Overview.
            .padding(start = navStart)
            .width(76.dp)
            .fillMaxHeight()
            .background(YColors.TabBarBg)
            .drawBehind { drawLine(YColors.Line, Offset(size.width, 0f), Offset(size.width, size.height), strokeWidth = 1.dp.toPx()) }
            .padding(start = 6.dp, end = 6.dp, top = statusTop + if (statusTop > 0.dp) 8.dp else 13.dp, bottom = navBottom + 8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        tabs.forEach { tab ->
            val selected = current == tab.screen
            val tint by animateColorAsState(if (selected) YColors.ClayDark else Color(0xFF8B7E72), tween(170, easing = FastOutSlowInEasing), label = "railTint")
            val iconBackground by animateColorAsState(if (selected) YColors.ClaySoft else Color.Transparent, tween(170, easing = FastOutSlowInEasing), label = "railIconBackground")
            Pressable(
                onClick = { onNavigate(tab.screen) },
                modifier = Modifier.width(64.dp).height(62.dp),
                shape = RoundedCornerShape(14.dp),
                pressScale = 0.95f,
                description = tab.label,
            ) {
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Box(Modifier.width(44.dp).height(28.dp).background(iconBackground, RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                        AppIcon(tab.icon, contentDescription = null, modifier = Modifier.size(22.dp), tint = tint)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(tab.label, color = tint, fontFamily = YFonts.Manrope, fontWeight = if (selected) FontWeight.W700 else FontWeight.W600, fontSize = 9.5.sp, lineHeight = 12.sp, letterSpacing = 0.0475.sp, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun SystemBarsEffect(hide: Boolean) {
    val view = LocalView.current
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    DisposableEffect(hide, activity, view) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        if (controller != null) {
            controller.isAppearanceLightStatusBars = true
            controller.isAppearanceLightNavigationBars = true
            if (hide) {
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose { controller?.show(WindowInsetsCompat.Type.systemBars()) }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
