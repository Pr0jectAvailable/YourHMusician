package com.yourhmusician.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.yourhmusician.app.ui.icons.AppIcons
import com.yourhmusician.app.ui.theme.YColors
import com.yourhmusician.app.ui.theme.YFonts

@Composable
fun AppIcon(
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        modifier = modifier,
        tint = tint,
    )
}

/**
 * A small, quick press response used for the flat buttons and rows. The only feedback is our
 * own gentle scale and the caller's colour/state animation; Material ripple is intentionally
 * disabled so a second, grey rectangular overlay never appears on press.
 */
@Composable
fun Pressable(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: RoundedCornerShape = RoundedCornerShape(0.dp),
    pressScale: Float = 0.98f,
    description: String? = null,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) pressScale else 1f,
        animationSpec = tween(90, easing = FastOutSlowInEasing),
        label = "pressScale",
    )
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .then(
                if (description != null) {
                    Modifier.semantics { contentDescription = description }
                } else {
                    Modifier
                },
            ),
        content = { content() },
    )
}

@Composable
fun BrandMark(modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier.size(29.dp)) {
        val radius = size.minDimension / 2f
        drawCircle(color = YColors.Ink, radius = radius, center = center)
        drawArc(
            color = YColors.Clay,
            startAngle = -90f,
            sweepAngle = 180f,
            useCenter = true,
            topLeft = Offset.Zero,
            size = Size(size.width, size.height),
        )
        drawCircle(color = YColors.Bg, radius = 4.dp.toPx(), center = center)
    }
}

@Composable
fun BrandWordmark(modifier: Modifier = Modifier) {
    Text(
        text = "YourHMusician",
        modifier = modifier,
        color = YColors.Ink,
        fontFamily = YFonts.Manrope,
        fontWeight = FontWeight.W800,
        fontSize = 17.sp,
        lineHeight = 17.sp,
        letterSpacing = (-0.68).sp,
        maxLines = 1,
    )
}

@Composable
fun AvatarButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 35.dp,
    label: String = "Г",
) {
    Pressable(
        onClick = onClick,
        modifier = modifier
            .size(size)
            .background(YColors.ClaySoft, CircleShape)
            .border(1.dp, Color(0x2B97563C), CircleShape),
        shape = CircleShape,
        pressScale = 0.94f,
        description = "Открыть настройки",
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = label,
                color = YColors.ClayDark,
                fontFamily = YFonts.Literata,
                fontWeight = FontWeight.W600,
                fontSize = 15.sp,
                lineHeight = 15.sp,
            )
        }
    }
}

@Composable
fun Topline(
    onAvatarClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    avatarLabel: String = "Г",
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(if (compact) 32.dp else 34.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BrandMark()
            Spacer(Modifier.width(9.dp))
            BrandWordmark()
        }
        AvatarButton(onClick = onAvatarClick, label = avatarLabel)
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 51.dp,
    fontSize: Int = 14,
    trailingIcon: ImageVector = AppIcons.ArrowRight,
) {
    val shape = RoundedCornerShape(15.dp)
    Pressable(
        onClick = onClick,
        modifier = modifier
            .height(height)
            .shadow(
                elevation = 7.dp,
                shape = shape,
                ambientColor = Color(0x55733E27),
                spotColor = Color(0x55733E27),
            )
            .background(YColors.ClayDark, shape),
        shape = shape,
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = text,
                color = YColors.CreamSoft,
                fontFamily = YFonts.Manrope,
                fontWeight = FontWeight.W700,
                fontSize = fontSize.sp,
                lineHeight = (fontSize + 4).sp,
                letterSpacing = 0.07.sp,
                maxLines = 1,
            )
            Spacer(Modifier.width(8.dp))
            AppIcon(trailingIcon, contentDescription = null, modifier = Modifier.size(17.dp), tint = YColors.CreamSoft)
        }
    }
}

@Composable
fun RoundIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    iconSize: Dp = 19.dp,
) {
    Pressable(
        onClick = onClick,
        modifier = modifier
            .size(size)
            .background(YColors.Surface, CircleShape)
            .border(1.dp, YColors.Line, CircleShape),
        shape = CircleShape,
        pressScale = 0.94f,
        description = contentDescription,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            AppIcon(icon, contentDescription = null, modifier = Modifier.size(iconSize), tint = YColors.Ink2)
        }
    }
}

@Composable
fun AppSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val width = if (compact) 37.dp else 40.dp
    val height = if (compact) 22.dp else 24.dp
    val thumb = if (compact) 16.dp else 18.dp
    val travel = width - 6.dp - thumb
    val offset by animateDpAsState(
        targetValue = if (checked) travel else 0.dp,
        animationSpec = tween(170, easing = FastOutSlowInEasing),
        label = "switchThumb",
    )
    val track by animateColorAsState(
        targetValue = if (checked) YColors.Olive else Color(0xFFD9D0C3),
        animationSpec = tween(170, easing = FastOutSlowInEasing),
        label = "switchTrack",
    )
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(width = width, height = height)
            .clip(CircleShape)
            .background(track)
            .toggleable(
                value = checked,
                interactionSource = interaction,
                indication = null,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .padding(start = 3.dp)
                .offset { IntOffset(offset.roundToPx(), 0) }
                .size(thumb)
                .shadow(1.5.dp, CircleShape, clip = false)
                .background(Color(0xFFFFFDF8), CircleShape),
        )
    }
}

fun Modifier.dashedBorder(
    color: Color,
    radius: Dp,
    strokeWidth: Dp = 1.dp,
    dash: Dp = 4.dp,
    gap: Dp = 3.dp,
): Modifier = drawBehind {
    drawRoundRect(
        color = color,
        cornerRadius = CornerRadius(radius.toPx(), radius.toPx()),
        style = Stroke(
            width = strokeWidth.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash.toPx(), gap.toPx())),
        ),
    )
}

@Composable
fun PulsingDot(
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 6.dp,
) {
    val transition = rememberInfiniteTransition(label = "softPulse")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "softPulsePhase",
    )
    Box(
        modifier
            .size(size)
            .graphicsLayer {
                alpha = lerp(0.48f, 1f, phase)
                scaleX = lerp(0.88f, 1.07f, phase)
                scaleY = lerp(0.88f, 1.07f, phase)
            }
            .background(color, CircleShape),
    )
}

/**
 * Shared edge-to-edge content padding for the five main tabs. Portrait uses a bottom bar,
 * landscape a rail; both keep clear of the real Android system bars.
 */
@Composable
fun Modifier.mainContentPadding(isLandscape: Boolean): Modifier {
    val density = LocalDensity.current
    val statusTop = with(density) { WindowInsets.statusBars.getTop(this).toDp() }
    val navBottom = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
    val layoutDirection = androidx.compose.ui.platform.LocalLayoutDirection.current
    val navStart = with(density) { WindowInsets.navigationBars.getLeft(this, layoutDirection).toDp() }
    val navEnd = with(density) { WindowInsets.navigationBars.getRight(this, layoutDirection).toDp() }
    return if (isLandscape) {
        // The rail is docked after any system navigation buttons on the left; content reserves
        // both that rail (76 + 22 dp gap) and the navigation bar itself.
        this
            .fillMaxSize()
            .background(YColors.Bg)
            .padding(
                top = statusTop + if (statusTop > 0.dp) 5.dp else 14.dp,
                start = navStart + 98.dp,
                end = navEnd + 22.dp,
                bottom = navBottom + 6.dp,
            )
    } else {
        this
            .fillMaxSize()
            .background(YColors.Bg)
            .padding(
                top = statusTop + 7.dp,
                start = navStart + 22.dp,
                end = navEnd + 22.dp,
                bottom = 65.dp + navBottom + 16.dp,
            )
    }
}

/**
 * Starts a progress-like value at zero when its screen appears, then eases quickly to the
 * demo value. Used for rings and bars so a new screen settles gently instead of popping.
 */
@Composable
fun rememberEntryFraction(
    target: Float,
    durationMillis: Int = 460,
): Float {
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val value by animateFloatAsState(
        targetValue = if (started) target else 0f,
        animationSpec = tween(durationMillis = durationMillis, easing = FastOutSlowInEasing),
        label = "entryFraction",
    )
    return value
}

@Composable
fun SingleLineText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = YColors.Ink,
    fontFamily: androidx.compose.ui.text.font.FontFamily = YFonts.Manrope,
    fontWeight: FontWeight = FontWeight.W500,
    fontSize: Int = 12,
    lineHeight: Int = fontSize + 4,
    letterSpacing: Float = 0f,
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontFamily = fontFamily,
        fontWeight = fontWeight,
        fontSize = fontSize.sp,
        lineHeight = lineHeight.sp,
        letterSpacing = letterSpacing.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
