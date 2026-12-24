package com.yourhmusician.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yourhmusician.app.ui.components.AppIcon
import com.yourhmusician.app.ui.components.Pressable
import com.yourhmusician.app.ui.icons.AppIcons
import com.yourhmusician.app.ui.theme.YColors
import com.yourhmusician.app.ui.theme.YFonts
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Chapter 01. No handset picture and no simulated meter: the orb, halo and bars below are driven
 * exclusively by the RMS energy of real PCM from the microphone while this screen is visible.
 */
@Composable
internal fun GuideMicLiveVisual(
    ui: GuideMicUi,
    compact: Boolean,
    onRetry: () -> Unit,
) {
    val accent by animateColorAsState(
        targetValue = if (ui.heard) YColors.Olive else YColors.Clay,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "micAccent",
    )
    val accentDark by animateColorAsState(
        targetValue = if (ui.heard) YColors.OliveDark else YColors.ClayDark,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "micAccentDark",
    )
    val orbBackground by animateColorAsState(
        targetValue = if (ui.heard) YColors.OliveSoft else YColors.ClaySoft,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "micOrbBackground",
    )
    val level by animateFloatAsState(
        targetValue = if (ui.listening) ui.level.coerceIn(0f, 1f) else 0f,
        animationSpec = tween(durationMillis = 110, easing = FastOutSlowInEasing),
        label = "micInputLevel",
    )
    val orbSize = if (compact) 132.dp else 172.dp
    val haloSize = orbSize + if (compact) 48.dp else 68.dp
    val hasError = ui.error != null && !ui.heard

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(haloSize), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val base = orbSize.toPx() / 2f
                val extra = (size.minDimension / 2f - base).coerceAtLeast(1f)
                // Three quiet rings follow the real input energy: silence keeps them close to the
                // orb, a louder sound pushes them outwards and brightens them.
                for (i in 0..2) {
                    val fraction = (i + 1) / 3f
                    val radius = base + extra * fraction * (0.42f + 0.58f * level)
                    val alpha = (0.15f + 0.34f * level) * (1f - i * 0.20f)
                    drawCircle(
                        color = accent.copy(alpha = alpha.coerceIn(0f, 1f)),
                        radius = radius,
                        center = center,
                        style = Stroke(width = (1.15f + level * 0.60f - i * 0.10f).dp.toPx()),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(orbSize)
                    .shadow(
                        elevation = if (ui.heard) 7.dp else 4.dp,
                        shape = CircleShape,
                        ambientColor = accent.copy(alpha = 0.34f),
                        spotColor = accent.copy(alpha = 0.34f),
                    )
                    .background(orbBackground, CircleShape)
                    .border(1.dp, accent.copy(alpha = 0.28f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                AppIcon(
                    icon = AppIcons.Mic,
                    contentDescription = null,
                    modifier = Modifier.size(if (compact) 52.dp else 68.dp),
                    tint = accentDark,
                )
            }
            if (ui.heard) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(if (compact) 31.dp else 37.dp)
                        .background(YColors.Olive, CircleShape)
                        .border(if (compact) 2.dp else 3.dp, YColors.Bg, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(
                        icon = AppIcons.Check,
                        contentDescription = "Звук услышан",
                        modifier = Modifier.size(if (compact) 15.dp else 18.dp),
                        tint = YColors.CreamSoft,
                    )
                }
            }
        }
        Spacer(Modifier.height(if (compact) 0.dp else 2.dp))
        GuideMicBars(
            level = level,
            accent = accent,
            listening = ui.listening,
            compact = compact,
        )
        Spacer(Modifier.height(if (compact) 5.dp else 10.dp))
        Text(
            text = when {
                hasError -> "Не удалось включить микрофон"
                ui.heard -> "Звук услышан!"
                ui.listening -> "Слушаю микрофон…"
                else -> "Включаю микрофон…"
            },
            color = if (hasError) Color(0xFF8E302B) else accentDark,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W800,
            fontSize = if (compact) 13.sp else 16.sp,
            lineHeight = if (compact) 17.sp else 21.sp,
            letterSpacing = 0.02.sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        Text(
            text = when {
                hasError -> ui.error.orEmpty()
                ui.heard -> "Отлично, микрофон работает. Можно идти дальше."
                ui.listening -> "Скажите «а-а», свистните или сыграйте ноту"
                else -> "Подождите секунду…"
            },
            modifier = Modifier.padding(top = if (compact) 1.dp else 3.dp).widthIn(max = if (compact) 320.dp else 300.dp),
            color = YColors.Ink2,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W500,
            fontSize = if (compact) 10.2.sp else 12.sp,
            lineHeight = if (compact) 14.sp else 18.sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
        if (ui.listening || ui.heard) {
            Text(
                text = "Уровень сигнала: ${ui.levelDb.roundToInt()} дБ",
                modifier = Modifier.padding(top = if (compact) 2.dp else 5.dp),
                color = YColors.Muted,
                fontFamily = YFonts.Manrope,
                fontWeight = FontWeight.W600,
                fontSize = if (compact) 8.6.sp else 9.8.sp,
                lineHeight = if (compact) 11.sp else 13.sp,
                letterSpacing = 0.12.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
        if (hasError) {
            Spacer(Modifier.height(if (compact) 5.dp else 9.dp))
            Pressable(
                onClick = onRetry,
                modifier = Modifier
                    .height(if (compact) 32.dp else 38.dp)
                    .background(YColors.Surface, RoundedCornerShape(100.dp))
                    .border(1.dp, YColors.LineStrong, RoundedCornerShape(100.dp)),
                shape = RoundedCornerShape(100.dp),
                pressScale = 0.96f,
                description = "Попробовать включить микрофон ещё раз",
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AppIcon(AppIcons.Rotate, contentDescription = null, modifier = Modifier.size(if (compact) 13.dp else 15.dp), tint = YColors.Ink2)
                    Text(
                        text = "Попробовать снова",
                        color = YColors.Ink,
                        fontFamily = YFonts.Manrope,
                        fontWeight = FontWeight.W700,
                        fontSize = if (compact) 10.4.sp else 11.5.sp,
                        lineHeight = 15.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun GuideMicBars(level: Float, accent: Color, listening: Boolean, compact: Boolean) {
    val energy = if (listening) level.coerceIn(0f, 1f) else 0f
    Canvas(Modifier.size(width = if (compact) 210.dp else 250.dp, height = if (compact) 32.dp else 44.dp)) {
        val count = 23
        val gap = if (compact) 2.7.dp.toPx() else 3.4.dp.toPx()
        val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(1f)
        val centerIndex = (count - 1) / 2f
        val minHeight = if (compact) 2.6.dp.toPx() else 3.6.dp.toPx()
        val usable = (size.height - minHeight).coerceAtLeast(1f)
        var x = 0f
        for (index in 0 until count) {
            val distance = abs(index - centerIndex) / centerIndex
            val envelope = 0.32f + 0.68f * (1f - distance * distance)
            // A fixed, asymmetric spectrum-like silhouette makes the single real RMS value read
            // as an equalizer instead of one flat bar.
            val silhouette = 0.58f + 0.42f * abs(sin((index + 1) * 2.17)).toFloat()
            val intensity = (energy * envelope * silhouette * 2.05f).coerceIn(0f, 1f)
            val barHeight = minHeight + usable * intensity
            drawRoundRect(
                color = accent.copy(alpha = 0.22f + 0.72f * intensity),
                topLeft = Offset(x, (size.height - barHeight) / 2f),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
            x += barWidth + gap
        }
    }
}

/** Shown only while RECORD_AUDIO is missing or was denied. */
@Composable
internal fun GuideMicPermissionVisual(
    denied: Boolean,
    compact: Boolean,
    onRequest: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 104.dp else 142.dp)
                .background(YColors.ClaySoft, CircleShape)
                .border(1.dp, YColors.Clay.copy(alpha = 0.24f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(
                icon = AppIcons.Mic,
                contentDescription = null,
                modifier = Modifier.size(if (compact) 44.dp else 58.dp),
                tint = YColors.ClayDark,
            )
        }
        Spacer(Modifier.height(if (compact) 8.dp else 14.dp))
        Text(
            text = if (denied) "Микрофон пока не разрешён" else "Нужен доступ к микрофону",
            color = YColors.Ink,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W800,
            fontSize = if (compact) 13.sp else 15.sp,
            lineHeight = if (compact) 17.sp else 20.sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
        Text(
            text = if (denied) {
                "Разрешите доступ в настройках или нажмите кнопку ещё раз — без микрофона гид не услышит звук."
            } else {
                "Нажмите кнопку и разрешите доступ. Гид засчитает шаг только после настоящего звука."
            },
            modifier = Modifier.padding(top = if (compact) 3.dp else 6.dp).widthIn(max = if (compact) 330.dp else 305.dp),
            color = YColors.Ink2,
            fontFamily = YFonts.Manrope,
            fontWeight = FontWeight.W500,
            fontSize = if (compact) 10.2.sp else 12.sp,
            lineHeight = if (compact) 14.sp else 17.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(if (compact) 8.dp else 14.dp))
        val shape = RoundedCornerShape(100.dp)
        Pressable(
            onClick = onRequest,
            modifier = Modifier
                .height(if (compact) 36.dp else 44.dp)
                .background(YColors.ClayDark, shape),
            shape = shape,
            pressScale = 0.96f,
            description = "Разрешить доступ к микрофону",
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                AppIcon(AppIcons.Mic, contentDescription = null, modifier = Modifier.size(if (compact) 14.dp else 16.dp), tint = YColors.CreamSoft)
                Text(
                    text = "Разрешить микрофон",
                    color = YColors.CreamSoft,
                    fontFamily = YFonts.Manrope,
                    fontWeight = FontWeight.W700,
                    fontSize = if (compact) 11.sp else 12.2.sp,
                    lineHeight = 16.sp,
                    maxLines = 1,
                )
            }
        }
        if (denied) {
            Spacer(Modifier.height(if (compact) 2.dp else 4.dp))
            Pressable(
                onClick = onOpenSettings,
                modifier = Modifier.height(if (compact) 28.dp else 34.dp),
                shape = RoundedCornerShape(100.dp),
                pressScale = 0.95f,
                description = "Открыть настройки приложения",
            ) {
                Box(Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Открыть настройки приложения",
                        color = YColors.ClayDark,
                        fontFamily = YFonts.Manrope,
                        fontWeight = FontWeight.W700,
                        fontSize = if (compact) 10.sp else 11.sp,
                        lineHeight = 15.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
