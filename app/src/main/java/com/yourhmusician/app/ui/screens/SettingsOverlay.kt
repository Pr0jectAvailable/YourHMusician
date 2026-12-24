package com.yourhmusician.app.ui.screens

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import com.yourhmusician.app.content.StudioContent
import com.yourhmusician.app.data.PracticeLatency
import com.yourhmusician.app.ui.StudioViewModel
import com.yourhmusician.app.ui.components.AppIcon
import com.yourhmusician.app.ui.components.AppSwitch
import com.yourhmusician.app.ui.components.Pressable
import com.yourhmusician.app.ui.icons.AppIcons
import com.yourhmusician.app.ui.theme.YColors
import com.yourhmusician.app.ui.theme.YFonts
import java.util.Locale

private val SheetEasing = CubicBezierEasing(0.2f, 0.8f, 0.3f, 1f)

@Composable
fun SettingsOverlay(
    vm: StudioViewModel,
    isLandscape: Boolean,
    modifier: Modifier = Modifier,
) {
    var reminderDenied by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        reminderDenied = !granted
        vm.setRemindersEnabled(granted)
    }
    val onRemindersChange: (Boolean) -> Unit = { enabled ->
        reminderDenied = false
        if (!enabled) {
            vm.setRemindersEnabled(false)
        } else if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            vm.setRemindersEnabled(true)
        }
    }
    Box(modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = vm.settingsOpen,
            modifier = Modifier.fillMaxSize(),
            enter = fadeIn(tween(180, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(150, easing = FastOutSlowInEasing)),
        ) {
            val interaction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (isLandscape) YColors.BackdropLandscape else YColors.Backdrop)
                    .clickable(interactionSource = interaction, indication = null, onClick = vm::closeSettings),
            )
        }
        if (isLandscape) {
            AnimatedVisibility(
                visible = vm.settingsOpen,
                modifier = Modifier.align(Alignment.CenterEnd),
                enter = slideInHorizontally(tween(230, easing = SheetEasing)) { it } + fadeIn(tween(170, easing = FastOutSlowInEasing)),
                exit = slideOutHorizontally(tween(180, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(130, easing = FastOutSlowInEasing)),
            ) {
                SettingsSheet(
                    vm = vm,
                    compact = true,
                    onRemindersChange = onRemindersChange,
                    reminderDenied = reminderDenied,
                    modifier = Modifier.width(360.dp).fillMaxHeight(),
                )
            }
        } else {
            AnimatedVisibility(
                visible = vm.settingsOpen,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(tween(240, easing = SheetEasing)) { it } + fadeIn(tween(170, easing = FastOutSlowInEasing)),
                exit = slideOutVertically(tween(190, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(130, easing = FastOutSlowInEasing)),
            ) {
                SettingsSheet(
                    vm = vm,
                    compact = false,
                    onRemindersChange = onRemindersChange,
                    reminderDenied = reminderDenied,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun SettingsSheet(
    vm: StudioViewModel,
    compact: Boolean,
    onRemindersChange: (Boolean) -> Unit,
    reminderDenied: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val settings = vm.settings
    var editNameOpen by remember { mutableStateOf(false) }
    var editName by remember { mutableStateOf("") }
    var resetConfirmOpen by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    // The landscape drawer is docked to the right only. Keep its controls clear of a right-hand
    // or bottom system navigation bar; a left-hand system bar cannot overlap this drawer.
    val navEnd = if (compact) with(density) { WindowInsets.navigationBars.getRight(this, layoutDirection).toDp() } else 0.dp
    val navBottom = if (compact) with(density) { WindowInsets.navigationBars.getBottom(this).toDp() } else 0.dp
    val shape = if (compact) RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp)
    else RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(YColors.Bg)
            .then(if (compact) Modifier.padding(end = navEnd, bottom = navBottom) else Modifier.navigationBarsPadding())
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(
                start = if (compact) 16.dp else 20.dp,
                end = if (compact) 16.dp else 20.dp,
                top = if (compact) 12.dp else 19.dp,
                bottom = if (compact) 12.dp else 16.dp,
            ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(if (compact) 34.dp else 38.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Настройки",
                color = YColors.Ink,
                fontFamily = YFonts.Literata,
                fontWeight = FontWeight.W400,
                fontSize = if (compact) 26.sp else 29.sp,
                lineHeight = if (compact) 28.6.sp else 32.sp,
                letterSpacing = if (compact) (-0.572).sp else (-0.638).sp,
                maxLines = 1,
            )
            Pressable(
                onClick = vm::closeSettings,
                modifier = Modifier.size(if (compact) 33.dp else 36.dp).background(YColors.Surface, CircleShape).border(1.dp, YColors.Line, CircleShape),
                shape = CircleShape,
                pressScale = 0.93f,
                description = "Закрыть настройки",
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    AppIcon(AppIcons.Close, contentDescription = null, modifier = Modifier.size(if (compact) 16.dp else 17.dp), tint = YColors.Ink2)
                }
            }
        }

        val profileShape = RoundedCornerShape(if (compact) 16.dp else 18.dp)
        Pressable(
            onClick = {
                editName = settings.name
                editNameOpen = true
            },
            modifier = Modifier
                .padding(top = if (compact) 7.dp else 13.dp)
                .fillMaxWidth()
                .background(YColors.Surface, profileShape)
                .border(1.dp, YColors.Line, profileShape),
            shape = profileShape,
            pressScale = 0.99f,
            description = "Изменить имя профиля",
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(
                    horizontal = if (compact) 11.dp else 13.dp,
                    vertical = if (compact) 7.dp else 12.dp,
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 11.dp),
            ) {
                val avatarSize = if (compact) 37.dp else 44.dp
                Box(
                    modifier = Modifier.size(avatarSize).background(YColors.ClaySoft, CircleShape).border(1.dp, Color(0x2B97563C), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = vm.avatarLetter(),
                        color = YColors.ClayDark,
                        fontFamily = YFonts.Literata,
                        fontWeight = FontWeight.W600,
                        fontSize = if (compact) 17.sp else 19.sp,
                        lineHeight = if (compact) 21.sp else 23.sp,
                    )
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = settings.name,
                        color = YColors.Ink,
                        fontFamily = YFonts.Manrope,
                        fontWeight = FontWeight.W800,
                        fontSize = if (compact) 13.sp else 14.sp,
                        lineHeight = if (compact) 16.3.sp else 17.5.sp,
                        letterSpacing = if (compact) (-0.13).sp else (-0.14).sp,
                        maxLines = 2,
                    )
                    Text(
                        text = "Профиль ученика · изменить имя",
                        color = YColors.Muted,
                        fontFamily = YFonts.Manrope,
                        fontWeight = FontWeight.W600,
                        fontSize = if (compact) 9.1.sp else 10.2.sp,
                        lineHeight = if (compact) 12.6.sp else 14.2.sp,
                        maxLines = 2,
                    )
                }
                AppIcon(AppIcons.ArrowRight, contentDescription = null, modifier = Modifier.size(if (compact) 16.dp else 17.dp), tint = YColors.Muted.copy(alpha = 0.7f))
            }
        }

        SettingsGroupLabel("Занятия", compact)
        val firstListShape = RoundedCornerShape(if (compact) 17.dp else 20.dp)
        Column(
            modifier = Modifier.fillMaxWidth().background(YColors.Surface, firstListShape).border(1.dp, YColors.Line, firstListShape),
        ) {
            SettingRow(
                icon = AppIcons.Clock,
                iconBackground = YColors.OliveSoft,
                iconTint = YColors.OliveDark,
                title = "Цель на неделю",
                subtitle = "Минут осознанной практики",
                compact = compact,
            ) {
                GoalStepper(value = settings.weeklyGoalMinutes, onValueChange = vm::updateGoal, compact = compact)
            }
            SettingsDivider(compact)
            SettingRow(
                icon = AppIcons.Metronome,
                iconBackground = YColors.Sand,
                iconTint = YColors.ClayDark,
                title = "Звук метронома",
                subtitle = "Короткий клик на каждую долю",
                compact = compact,
            ) {
                AppSwitch(checked = settings.metroSound, onCheckedChange = vm::setMetronomeSound, compact = compact)
            }
            SettingsDivider(compact)
            SettingRow(
                icon = AppIcons.Repeat,
                iconBackground = YColors.ClaySoft,
                iconTint = YColors.ClayDark,
                title = "Задержка звука",
                subtitle = "Для игры с оценкой: + — позже, − — раньше",
                compact = compact,
            ) {
                LatencyStepper(
                    valueMs = settings.latencyCompensationMs,
                    onStep = vm::changeLatencyCompensation,
                    compact = compact,
                )
            }
            SettingsDivider(compact)
            SettingRow(
                icon = AppIcons.Bell,
                iconBackground = YColors.OliveSoft,
                iconTint = YColors.OliveDark,
                title = "Напоминания",
                subtitle = when {
                    reminderDenied -> "Разрешите уведомления в настройках телефона"
                    settings.remindersEnabled -> "Ежедневно, если сегодня ещё не занимались"
                    else -> "Мягкое напоминание о занятии"
                },
                compact = compact,
            ) {
                AppSwitch(checked = settings.remindersEnabled, onCheckedChange = onRemindersChange, compact = compact)
            }
            if (settings.remindersEnabled) {
                SettingsDivider(compact)
                val formatted = String.format(Locale.US, "%02d:%02d", settings.reminderMinutes / 60, settings.reminderMinutes % 60)
                val showPicker: () -> Unit = {
                    TimePickerDialog(
                        context,
                        { _, hour, minute -> vm.setReminderMinutes(hour * 60 + minute) },
                        settings.reminderMinutes / 60,
                        settings.reminderMinutes % 60,
                        true,
                    ).show()
                }
                SettingRow(
                    icon = AppIcons.Clock,
                    iconBackground = YColors.Sand,
                    iconTint = YColors.ClayDark,
                    title = "Время напоминания",
                    subtitle = "Нажмите, чтобы изменить время",
                    compact = compact,
                    onClick = showPicker,
                ) {
                    Text(
                        text = formatted,
                        color = YColors.ClayDark,
                        fontFamily = YFonts.Manrope,
                        fontWeight = FontWeight.W800,
                        fontSize = if (compact) 12.sp else 13.sp,
                        lineHeight = 17.sp,
                        maxLines = 1,
                    )
                }
            }
        }

        SettingsGroupLabel("Микрофон и экран", compact)
        val secondListShape = RoundedCornerShape(if (compact) 17.dp else 20.dp)
        Column(
            modifier = Modifier.fillMaxWidth().background(YColors.Surface, secondListShape).border(1.dp, YColors.Line, secondListShape),
        ) {
            SettingRow(
                icon = AppIcons.Mic,
                iconBackground = YColors.Sand,
                iconTint = YColors.ClayDark,
                title = "Калибровка микрофона",
                subtitle = "Измерить тихий фон в тюнере",
                compact = compact,
                onClick = vm::openTunerForCalibration,
            ) {
                AppIcon(AppIcons.ArrowRight, contentDescription = null, modifier = Modifier.size(16.dp), tint = YColors.Muted)
            }
            SettingsDivider(compact)
            SettingRow(
                icon = AppIcons.Rotate,
                iconBackground = YColors.OliveSoft,
                iconTint = YColors.OliveDark,
                title = "Автоповорот экрана",
                subtitle = if (settings.autoRotate) "Подстраивать интерфейс под телефон" else "Ориентация закреплена",
                compact = compact,
            ) {
                AppSwitch(checked = settings.autoRotate, onCheckedChange = vm::setAutoRotate, compact = compact)
            }
        }

        SettingsGroupLabel("Знакомство", compact)
        val guideShape = RoundedCornerShape(if (compact) 17.dp else 20.dp)
        Column(
            modifier = Modifier.fillMaxWidth().background(YColors.Surface, guideShape).border(1.dp, YColors.Line, guideShape),
        ) {
            SettingRow(
                icon = AppIcons.Info,
                iconBackground = YColors.ClaySoft,
                iconTint = YColors.ClayDark,
                title = "Как пользоваться приложением",
                subtitle = "Пройти интерактивный гид ещё раз",
                compact = compact,
                onClick = vm::openGuide,
            ) {
                AppIcon(AppIcons.ArrowRight, contentDescription = null, modifier = Modifier.size(if (compact) 16.dp else 17.dp), tint = YColors.Muted)
            }
        }

        SettingsGroupLabel("Данные и прогресс", compact)
        val resetShape = RoundedCornerShape(if (compact) 17.dp else 20.dp)
        Pressable(
            onClick = { resetConfirmOpen = true },
            modifier = Modifier
                .fillMaxWidth()
                .background(YColors.ClaySoft.copy(alpha = 0.55f), resetShape)
                .border(1.dp, YColors.Clay.copy(alpha = 0.40f), resetShape),
            shape = resetShape,
            pressScale = 0.985f,
            description = "Сбросить весь учебный прогресс",
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(
                    horizontal = if (compact) 11.dp else 13.dp,
                    vertical = if (compact) 9.dp else 11.dp,
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (compact) 9.dp else 11.dp),
            ) {
                Box(
                    modifier = Modifier.size(if (compact) 30.dp else 34.dp).background(YColors.ClaySoft, RoundedCornerShape(if (compact) 9.dp else 11.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(AppIcons.Repeat, contentDescription = null, modifier = Modifier.size(if (compact) 16.dp else 18.dp), tint = YColors.ClayDark)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "Сбросить прогресс",
                        color = YColors.ClayDark,
                        fontFamily = YFonts.Manrope,
                        fontWeight = FontWeight.W800,
                        fontSize = if (compact) 11.8.sp else 12.4.sp,
                        lineHeight = if (compact) 15.3.sp else 16.1.sp,
                        maxLines = 2,
                    )
                    Text(
                        "Удалить историю занятий и проценты",
                        color = YColors.Ink2,
                        fontFamily = YFonts.Manrope,
                        fontWeight = FontWeight.W500,
                        fontSize = if (compact) 9.1.sp else 9.8.sp,
                        lineHeight = if (compact) 12.3.sp else 13.2.sp,
                        maxLines = 3,
                    )
                }
            }
        }
    }

    if (editNameOpen) {
        NameDialog(
            initial = editName,
            onDismiss = { editNameOpen = false },
            onSave = { value ->
                vm.updateName(value)
                editNameOpen = false
            },
        )
    }
    if (resetConfirmOpen) {
        ResetProgressDialog(
            onDismiss = { resetConfirmOpen = false },
            onConfirm = {
                vm.resetLearningProgress()
                resetConfirmOpen = false
            },
        )
    }
}

@Composable
private fun ResetProgressDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        val shape = RoundedCornerShape(24.dp)
        Column(
            modifier = Modifier
                .widthIn(max = 370.dp)
                .fillMaxWidth()
                .shadow(14.dp, shape, ambientColor = Color(0x40583A24), spotColor = Color(0x40583A24))
                .background(YColors.Bg, shape)
                .border(1.dp, YColors.Line, shape)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                "Сбросить весь прогресс?",
                color = YColors.Ink,
                fontFamily = YFonts.Literata,
                fontWeight = FontWeight.W500,
                fontSize = 23.sp,
                lineHeight = 28.sp,
            )
            Text(
                "Будут удалены все попытки, минуты практики, серия дней, пройденные занятия и песни, проценты и советы навыков. Восстановить эти данные не получится.",
                color = YColors.Ink2,
                fontFamily = YFonts.Manrope,
                fontWeight = FontWeight.W500,
                fontSize = 11.8.sp,
                lineHeight = 17.sp,
            )
            Text(
                "Имя, цель на неделю, звук, напоминания, автоповорот, калибровка микрофона и задержка звука сохранятся.",
                color = YColors.OliveDark,
                fontFamily = YFonts.Manrope,
                fontWeight = FontWeight.W600,
                fontSize = 11.sp,
                lineHeight = 16.sp,
            )
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                Pressable(
                    onClick = onDismiss,
                    modifier = Modifier.height(40.dp).background(YColors.Surface, RoundedCornerShape(100.dp)).border(1.dp, YColors.Line, RoundedCornerShape(100.dp)).padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(100.dp),
                    pressScale = 0.96f,
                ) {
                    Box(Modifier.fillMaxHeight(), contentAlignment = Alignment.Center) {
                        Text("Отмена", color = YColors.Ink2, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W700, fontSize = 12.sp)
                    }
                }
                Pressable(
                    onClick = onConfirm,
                    modifier = Modifier.height(40.dp).background(YColors.ClayDark, RoundedCornerShape(100.dp)).padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(100.dp),
                    pressScale = 0.96f,
                    description = "Подтвердить сброс прогресса",
                ) {
                    Box(Modifier.fillMaxHeight(), contentAlignment = Alignment.Center) {
                        Text("Сбросить навсегда", color = YColors.CreamSoft, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W700, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun NameDialog(initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    Dialog(onDismissRequest = onDismiss) {
        val shape = RoundedCornerShape(24.dp)
        Column(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .shadow(14.dp, shape, ambientColor = Color(0x40583A24), spotColor = Color(0x40583A24))
                .background(YColors.Bg, shape)
                .border(1.dp, YColors.Line, shape)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Как вас называть?", color = YColors.Ink, fontFamily = YFonts.Literata, fontWeight = FontWeight.W500, fontSize = 23.sp, lineHeight = 28.sp)
            Text(
                "Имя показывается в приветствии и профиле. Его можно изменить в любой момент. Пустое значение вернёт «${StudioContent.DefaultName}».",
                color = YColors.Ink2,
                fontFamily = YFonts.Manrope,
                fontWeight = FontWeight.W500,
                fontSize = 11.8.sp,
                lineHeight = 17.sp,
            )
            BasicTextField(
                value = text,
                onValueChange = { text = it.replace("\n", " ").take(24) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .focusRequester(focusRequester)
                    .background(YColors.Surface, RoundedCornerShape(14.dp))
                    .border(1.dp, YColors.LineStrong, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp),
                singleLine = true,
                textStyle = TextStyle(color = YColors.Ink, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W700, fontSize = 15.sp),
                cursorBrush = SolidColor(YColors.ClayDark),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    focusManager.clearFocus()
                    onSave(text)
                }),
                decorationBox = { inner ->
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                        if (text.isEmpty()) Text(StudioContent.DefaultName, color = YColors.Muted, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W500, fontSize = 15.sp)
                        inner()
                    }
                },
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                Pressable(
                    onClick = onDismiss,
                    modifier = Modifier.height(40.dp).background(YColors.Surface, RoundedCornerShape(100.dp)).border(1.dp, YColors.Line, RoundedCornerShape(100.dp)).padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(100.dp),
                    pressScale = 0.96f,
                ) {
                    Box(Modifier.fillMaxHeight(), contentAlignment = Alignment.Center) {
                        Text("Отмена", color = YColors.Ink2, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W700, fontSize = 12.sp)
                    }
                }
                Pressable(
                    onClick = { onSave(text) },
                    modifier = Modifier.height(40.dp).background(YColors.ClayDark, RoundedCornerShape(100.dp)).padding(horizontal = 18.dp),
                    shape = RoundedCornerShape(100.dp),
                    pressScale = 0.96f,
                    description = "Сохранить имя",
                ) {
                    Box(Modifier.fillMaxHeight(), contentAlignment = Alignment.Center) {
                        Text("Сохранить", color = YColors.CreamSoft, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W700, fontSize = 12.sp)
                    }
                }
            }
        }
    }
    LaunchedEffect(Unit) {
        try {
            focusRequester.requestFocus()
        } catch (_: Throwable) {
        }
    }
}

@Suppress("DEPRECATION")
@Composable
private fun GoalStepper(value: Int, onValueChange: (Int) -> Unit, compact: Boolean) {
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    var text by remember { mutableStateOf(value.toString()) }
    var focused by remember { mutableStateOf(false) }

    fun applyValue(newValue: Int) {
        val clamped = newValue.coerceIn(StudioContent.MinWeeklyGoalMinutes, StudioContent.MaxWeeklyGoalMinutes)
        text = clamped.toString()
        if (clamped != value) onValueChange(clamped)
    }

    fun commitText() {
        applyValue(text.toIntOrNull() ?: value)
    }

    LaunchedEffect(value, focused) {
        if (!focused) {
            val formatted = value.toString()
            if (text != formatted) text = formatted
        }
    }

    val canDecrease = value > StudioContent.MinWeeklyGoalMinutes
    val canIncrease = value < StudioContent.MaxWeeklyGoalMinutes
    val shape = RoundedCornerShape(100.dp)
    Row(
        modifier = Modifier.height(if (compact) 32.dp else 36.dp).background(YColors.Bg, shape).border(1.dp, YColors.Line, shape).padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GoalStepButton(label = "−", description = "Уменьшить цель на неделю", enabled = canDecrease, compact = compact, onClick = { applyValue(value - StudioContent.GoalStepMinutes) })
        BasicTextField(
            value = text,
            onValueChange = { raw ->
                val digits = raw.filter { it.isDigit() }.take(3)
                text = digits
                val parsed = digits.toIntOrNull()
                if (parsed != null && parsed in StudioContent.MinWeeklyGoalMinutes..StudioContent.MaxWeeklyGoalMinutes) onValueChange(parsed)
            },
            modifier = Modifier
                .width(if (compact) 50.dp else 56.dp)
                .height(if (compact) 32.dp else 36.dp)
                .focusRequester(focusRequester)
                .onFocusChanged { state ->
                    focused = state.isFocused
                    if (!state.isFocused) commitText()
                },
            singleLine = true,
            textStyle = TextStyle(
                color = YColors.Ink,
                fontFamily = YFonts.Manrope,
                fontWeight = FontWeight.W800,
                fontSize = if (compact) 10.5.sp else 11.5.sp,
                lineHeight = 14.sp,
                letterSpacing = 0.1.sp,
                textAlign = TextAlign.Center,
            ),
            cursorBrush = SolidColor(YColors.ClayDark),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            decorationBox = { innerTextField ->
                Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    Box(Modifier.width(if (compact) 24.dp else 27.dp), contentAlignment = Alignment.Center) { innerTextField() }
                    Spacer(Modifier.width(2.dp))
                    Text("мин", color = YColors.Muted, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W700, fontSize = if (compact) 9.sp else 9.6.sp, lineHeight = 12.sp, maxLines = 1)
                }
            },
        )
        GoalStepButton(label = "+", description = "Увеличить цель на неделю", enabled = canIncrease, compact = compact, onClick = { applyValue(value + StudioContent.GoalStepMinutes) })
    }
}

@Composable
private fun LatencyStepper(valueMs: Int, onStep: (Int) -> Unit, compact: Boolean) {
    val canDecrease = valueMs > PracticeLatency.MinMs
    val canIncrease = valueMs < PracticeLatency.MaxMs
    val shape = RoundedCornerShape(100.dp)
    Row(
        modifier = Modifier.height(if (compact) 32.dp else 36.dp).background(YColors.Bg, shape).border(1.dp, YColors.Line, shape).padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GoalStepButton(label = "−", description = "Уменьшить компенсацию задержки звука", enabled = canDecrease, compact = compact) {
            onStep(-PracticeLatency.StepMs)
        }
        Text(
            text = PracticeLatency.format(valueMs),
            modifier = Modifier.width(if (compact) 55.dp else 61.dp),
            color = if (valueMs == 0) YColors.Ink else YColors.ClayDark,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W800,
            fontSize = if (compact) 10.2.sp else 11.1.sp,
            lineHeight = 14.sp,
            letterSpacing = 0.04.sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        GoalStepButton(label = "+", description = "Увеличить компенсацию задержки звука", enabled = canIncrease, compact = compact) {
            onStep(PracticeLatency.StepMs)
        }
    }
}

@Composable
private fun GoalStepButton(label: String, description: String, enabled: Boolean, compact: Boolean, onClick: () -> Unit) {
    Pressable(onClick = onClick, modifier = Modifier.size(if (compact) 28.dp else 32.dp), enabled = enabled, shape = CircleShape, pressScale = 0.88f, description = description) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(label, color = if (enabled) YColors.ClayDark else YColors.Muted.copy(alpha = 0.42f), fontFamily = YFonts.Manrope, fontWeight = FontWeight.W500, fontSize = if (compact) 17.sp else 18.sp, lineHeight = if (compact) 17.sp else 18.sp, maxLines = 1)
        }
    }
}

@Composable
private fun SettingsGroupLabel(text: String, compact: Boolean) {
    Text(
        text = text.uppercase(),
        modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = if (compact) 11.dp else 17.dp, bottom = if (compact) 5.dp else 7.dp),
        color = YColors.Muted,
        fontFamily = YFonts.Manrope,
        fontWeight = FontWeight.W800,
        fontSize = if (compact) 8.2.sp else 8.7.sp,
        lineHeight = if (compact) 10.7.sp else 11.3.sp,
        letterSpacing = if (compact) 1.148.sp else 1.218.sp,
        maxLines = 1,
    )
}

@Composable
private fun SettingsDivider(compact: Boolean) {
    Box(Modifier.fillMaxWidth().padding(start = if (compact) 50.dp else 57.dp, end = if (compact) 12.dp else 14.dp).height(1.dp).background(Color(0x162D2319)))
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    iconBackground: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    compact: Boolean,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit,
) {
    val rowModifier = Modifier.fillMaxWidth().heightIn(min = if (compact) 49.dp else 61.dp)
    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = if (compact) 49.dp else 61.dp).padding(
                horizontal = if (compact) 11.dp else 13.dp,
                vertical = if (compact) 7.dp else 10.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 9.dp else 11.dp),
        ) {
            Box(Modifier.size(if (compact) 30.dp else 34.dp).background(iconBackground, RoundedCornerShape(if (compact) 9.dp else 11.dp)), contentAlignment = Alignment.Center) {
                AppIcon(icon, contentDescription = null, modifier = Modifier.size(if (compact) 16.dp else 18.dp), tint = iconTint)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, color = YColors.Ink, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W700, fontSize = if (compact) 11.8.sp else 12.4.sp, lineHeight = if (compact) 15.3.sp else 16.1.sp, letterSpacing = if (compact) (-0.071).sp else (-0.074).sp, maxLines = 2)
                Text(subtitle, color = YColors.Muted, fontFamily = YFonts.Manrope, fontWeight = FontWeight.W500, fontSize = if (compact) 9.1.sp else 9.8.sp, lineHeight = if (compact) 12.3.sp else 13.2.sp, maxLines = if (compact) 3 else 2)
            }
            trailing()
        }
    }
    if (onClick != null) {
        Pressable(onClick = onClick, modifier = rowModifier, shape = RoundedCornerShape(0.dp), pressScale = 0.992f) { content() }
    } else {
        Box(rowModifier) { content() }
    }
}
