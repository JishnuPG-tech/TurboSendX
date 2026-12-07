package com.example.core.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.ui.theme.InterFamily
import com.example.core.ui.theme.LocalReducedMotion
import com.example.core.ui.theme.LocalTsColors
import com.example.core.ui.theme.LocalTsType
import com.example.core.ui.theme.TsEasing
import com.example.core.ui.theme.TsFailedRed
import com.example.core.ui.theme.TsQrBackground
import com.example.core.ui.theme.TsQrModule
import com.example.core.ui.theme.TsSuccessBadgeContent
import com.example.core.ui.theme.tsStyle
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.delay

/**
 * Root phone-centered frame per PRD Section 5 (centers a max-430dp column on wide screens > 600dp).
 */
@Composable
fun TsScreenFrame(
    modifier: Modifier = Modifier,
    applyStatusBarPadding: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = LocalTsColors.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(c.bg)
            .then(if (applyStatusBarPadding) Modifier.statusBarsPadding() else Modifier),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = 430.dp)
                .fillMaxWidth(),
            content = content
        )
    }
}

@Composable
fun TsIconTile(
    @DrawableRes iconRes: Int,
    modifier: Modifier = Modifier,
    green: Boolean = false,
    size: Dp = 36.dp,
    iconTint: Color? = null,
    contentDescription: String? = null
) {
    val c = LocalTsColors.current
    val resolvedTint = iconTint ?: if (green) c.sec else c.pri
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(11.dp))
            .background(c.s2),
        contentAlignment = Alignment.Center
    ) {
        TsIcon(
            resId = iconRes,
            contentDescription = contentDescription,
            size = 20.dp,
            tint = resolvedTint
        )
    }
}

@Composable
fun TsCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    testTag: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = LocalTsColors.current
    val shape = RoundedCornerShape(16.dp)
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val reduced = LocalReducedMotion.current
    val bg by animateColorAsState(
        targetValue = if (onClick != null && pressed) c.s2 else c.s1,
        animationSpec = tween(if (reduced) 0 else 200, easing = TsEasing.CssEase),
        label = "card_bg"
    )
    Column(
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clip(shape)
            .background(bg)
            .border(1.dp, c.line, shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = src,
                        indication = null,
                        role = Role.Button,
                        onClick = onClick
                    )
                } else {
                    Modifier
                }
            )
            .padding(15.dp),
        content = content
    )
}

@Composable
fun TsList(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = LocalTsColors.current
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 14.dp)
            .clip(shape)
            .background(c.s1)
            .border(1.dp, c.line, shape),
        content = content
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TsRow(
    @DrawableRes iconRes: Int,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    greenIcon: Boolean = false,
    showDivider: Boolean = true,
    riseIndex: Int? = null,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    testTag: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val c = LocalTsColors.current
    val t = LocalTsType.current
    val reduced = LocalReducedMotion.current
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val bg by animateColorAsState(
        targetValue = if ((onClick != null || onLongClick != null) && pressed) c.s2 else Color.Transparent,
        animationSpec = tween(if (reduced) 0 else 200, easing = TsEasing.CssEase),
        label = "row_bg"
    )

    val riseProgress = remember(riseIndex) {
        Animatable(if (riseIndex != null && !reduced) 0f else 1f)
    }
    if (riseIndex != null && !reduced) {
        LaunchedEffect(riseIndex) {
            if (riseProgress.value < 1f) {
                delay(riseIndex * 90L)
                riseProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 500, easing = TsEasing.Page)
                )
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = riseProgress.value
                translationY = (1f - riseProgress.value) * 10.dp.toPx()
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = if (subtitle.isNullOrEmpty()) 60.dp else 63.dp)
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
                .background(bg)
                .then(
                    when {
                        onLongClick != null -> Modifier.combinedClickable(
                            interactionSource = src,
                            indication = null,
                            onClick = { onClick?.invoke() },
                            onLongClick = onLongClick
                        )
                        onClick != null -> Modifier.clickable(
                            interactionSource = src,
                            indication = null,
                            role = Role.Button,
                            onClick = onClick
                        )
                        else -> Modifier
                    }
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TsIconTile(iconRes = iconRes, green = greenIcon)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = t.rowTitle,
                    color = c.on,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrEmpty()) {
                    Text(
                        text = subtitle,
                        style = t.rowSub,
                        color = c.on2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (trailing != null) {
                trailing()
            }
        }
        if (showDivider) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(c.line)
            )
        }
    }
}

@Composable
fun TsHomeTile(
    title: String,
    subtitle: String,
    @DrawableRes iconRes: Int,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    val c = LocalTsColors.current
    val t = LocalTsType.current
    val reduced = LocalReducedMotion.current
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduced) 0.96f else 1f,
        animationSpec = tween(if (reduced) 0 else 250, easing = TsEasing.Pop),
        label = "tile_scale"
    )
    val shape = RoundedCornerShape(18.dp)
    val bg = if (primary) c.pri else c.s1
    val fg = if (primary) c.onPri else c.on

    Column(
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(bg)
            .then(if (!primary) Modifier.border(1.dp, c.line, shape) else Modifier)
            .clickable(
                interactionSource = src,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(if (primary) 16.dp else 17.dp),
        verticalArrangement = Arrangement.spacedBy(26.dp)
    ) {
        TsIcon(resId = iconRes, contentDescription = null, size = 26.dp, tint = fg)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = t.tile,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = t.tileSub,
                color = fg.copy(alpha = 0.75f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun TsPickCell(
    name: String,
    sizeLabel: String,
    @DrawableRes iconRes: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    val c = LocalTsColors.current
    val t = LocalTsType.current
    val reduced = LocalReducedMotion.current
    val bg by animateColorAsState(
        targetValue = if (selected) c.glow else c.s1,
        animationSpec = tween(if (reduced) 0 else 200, easing = TsEasing.CssEase),
        label = "cell_bg"
    )
    val border by animateColorAsState(
        targetValue = if (selected) c.pri else c.line,
        animationSpec = tween(if (reduced) 0 else 200, easing = TsEasing.CssEase),
        label = "cell_border"
    )
    val shape = RoundedCornerShape(14.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 109.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clip(shape)
            .background(bg)
            .border(1.5.dp, border, shape)
            .semantics { this.selected = selected }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Checkbox,
                onClick = onClick
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 7.5.dp, vertical = 11.5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // PRD 3.7: Cell icon color is on2, stays on2 when selected
            TsIconTile(
                iconRes = iconRes,
                size = 44.dp,
                iconTint = c.on2
            )
            Text(
                text = name,
                style = t.cellName,
                color = c.on,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Text(
                text = sizeLabel,
                style = t.cellSize,
                color = c.on2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }

        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.5.dp, end = 6.5.dp)
                    .size(17.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(c.pri),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "✓",
                    style = tsStyle(InterFamily, FontWeight.Bold, 11f),
                    color = c.onPri
                )
            }
        }
    }
}

@Composable
fun TsBasket(
    selectedCount: Int,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalTsColors.current
    val t = LocalTsType.current
    val shape = RoundedCornerShape(16.dp)
    val title = if (selectedCount > 0) {
        stringResource(R.string.pick_n_selected, selectedCount)
    } else {
        stringResource(R.string.pick_nothing_selected)
    }
    val sub = if (selectedCount > 0) {
        stringResource(R.string.pick_ready_to_send)
    } else {
        stringResource(R.string.pick_tap_to_add)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 18.dp, bottom = 12.dp)
            .clip(shape)
            .background(c.s2)
            .border(1.dp, c.line, shape)
            .padding(start = 17.dp, end = 11.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = t.basketTitle,
                color = c.on,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = sub,
                style = t.caption,
                color = c.on2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        TsButton(
            text = actionLabel,
            kind = TsButtonKind.Primary,
            onClick = onAction,
            enabled = selectedCount > 0,
            compact = true,
            testTag = "basket_send_button"
        )
    }
}

enum class TsBadgeVariant {
    Success,
    Tonal,
    Primary,
    Connected
}

@Composable
fun TsBadge(
    @DrawableRes iconRes: Int,
    iconSize: Dp,
    variant: TsBadgeVariant,
    modifier: Modifier = Modifier
) {
    val c = LocalTsColors.current
    val reduced = LocalReducedMotion.current
    val anim = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reduced) {
            anim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 700, easing = TsEasing.Pop)
            )
        }
    }

    val (bg, fg, border) = when (variant) {
        TsBadgeVariant.Success -> Triple(c.sec, TsSuccessBadgeContent, null)
        TsBadgeVariant.Tonal -> Triple(c.glow, c.pri, c.pri)
        TsBadgeVariant.Primary -> Triple(c.pri, c.onPri, null)
        TsBadgeVariant.Connected -> Triple(c.s1, c.sec, c.sec)
    }
    val shape = RoundedCornerShape(
        topStart = 28.dp,
        topEnd = 42.dp,
        bottomEnd = 28.dp,
        bottomStart = 42.dp
    )

    Box(
        modifier = modifier
            .padding(top = 20.dp, bottom = 16.dp)
            .size(84.dp)
            .graphicsLayer {
                val p = anim.value
                val s = 0.3f + 0.7f * p
                scaleX = s
                scaleY = s
                rotationZ = -30f * (1f - p)
            }
            .clip(shape)
            .background(bg)
            .then(if (border != null) Modifier.border(1.dp, border, shape) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        TsIcon(resId = iconRes, contentDescription = null, size = iconSize, tint = fg)
    }
}

@Composable
fun TsSkeletonBox(
    modifier: Modifier = Modifier,
    radius: Dp = 8.dp
) {
    val c = LocalTsColors.current
    val reduced = LocalReducedMotion.current
    val shift = if (reduced) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "shimmer")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = -2f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1300, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "shimmer_x"
        ).value
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(radius))
            .drawWithCache {
                val w = size.width.coerceAtLeast(1f)
                onDrawBehind {
                    if (reduced) {
                        drawRect(c.s2)
                    } else {
                        val startX = shift * w
                        val brush = Brush.linearGradient(
                            colorStops = arrayOf(
                                0.0f to c.s2,
                                0.25f to c.s2,
                                0.50f to c.line,
                                0.75f to c.s2,
                                1.0f to c.s2
                            ),
                            start = Offset(startX, 0f),
                            end = Offset(startX + w * 2f, 0f)
                        )
                        drawRect(brush)
                    }
                }
            }
    )
}

@Composable
fun TsSkeletonRow(
    showDivider: Boolean = true,
    modifier: Modifier = Modifier
) {
    val c = LocalTsColors.current
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 63.dp)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TsSkeletonBox(modifier = Modifier.size(36.dp), radius = 11.dp)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                TsSkeletonBox(
                    modifier = Modifier
                        .fillMaxWidth(0.55f)
                        .height(12.dp),
                    radius = 8.dp
                )
                TsSkeletonBox(
                    modifier = Modifier
                        .fillMaxWidth(0.38f)
                        .height(10.dp),
                    radius = 8.dp
                )
            }
        }
        if (showDivider) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(c.line)
            )
        }
    }
}

@Composable
fun TsSpeedPill(
    label: String,
    modifier: Modifier = Modifier
) {
    val c = LocalTsColors.current
    val t = LocalTsType.current
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier = modifier
            .widthIn(min = 104.dp)
            .heightIn(min = 27.dp)
            .clip(shape)
            .background(c.glow)
            .border(1.dp, c.speedPillBorder, shape)
            .padding(horizontal = 11.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TsIcon(resId = R.drawable.ic_ts_send, contentDescription = null, size = 14.dp, tint = c.pri)
        Text(
            text = label,
            style = t.speed,
            color = c.pri,
            maxLines = 1
        )
    }
}

@Composable
fun TsProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    completed: Boolean = false,
    height: Dp = 8.dp
) {
    val c = LocalTsColors.current
    val reduced = LocalReducedMotion.current
    val clamped = progress.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = clamped,
        animationSpec = tween(durationMillis = if (reduced) 0 else 300, easing = LinearEasing),
        label = "pb_w"
    )
    val sheenOffset = if (reduced || completed || animatedProgress <= 0.01f) {
        -2f
    } else {
        val transition = rememberInfiniteTransition(label = "pb_sheen")
        transition.animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "pb_sheen_x"
        ).value
    }

    val barShape = RoundedCornerShape(4.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(barShape)
            .background(c.s2)
    ) {
        if (animatedProgress > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(animatedProgress)
                    .clip(barShape)
                    .background(if (completed) c.sec else c.pri)
                    .drawWithCache {
                        onDrawWithContent {
                            drawContent()
                            if (!completed && !reduced && size.width > 1f) {
                                val startX = sheenOffset * size.width
                                drawRect(
                                    brush = Brush.linearGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color.White.copy(alpha = 0.35f),
                                            Color.Transparent
                                        ),
                                        start = Offset(startX, 0f),
                                        end = Offset(startX + size.width, 0f)
                                    )
                                )
                            }
                        }
                    }
            )
        }
    }
}

@Composable
fun TsSummaryCard(
    percentText: String,
    speedLabel: String,
    sentLabel: String,
    totalLabel: String,
    progress: Float,
    filesLabel: String,
    etaLabel: String,
    completed: Boolean,
    modifier: Modifier = Modifier
) {
    val c = LocalTsColors.current
    val t = LocalTsType.current
    val shape = RoundedCornerShape(16.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 14.dp)
            .clip(shape)
            .background(c.s1)
            .border(1.dp, c.line, shape)
            .padding(start = 17.dp, end = 17.dp, top = 17.dp, bottom = 15.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = percentText,
                style = t.percent,
                color = c.on2
            )
            TsSpeedPill(label = speedLabel)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = sentLabel,
                style = t.tot,
                color = c.on,
                maxLines = 1
            )
            Text(
                text = stringResource(R.string.transfer_of_total, totalLabel),
                style = t.totUnit,
                color = c.on2,
                maxLines = 1,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }

        TsProgressBar(
            progress = progress,
            completed = completed,
            height = 8.dp
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = filesLabel,
                style = t.captionTnum,
                color = c.on2
            )
            Text(
                text = etaLabel,
                style = t.captionTnum,
                color = c.on2
            )
        }
    }
}

@Composable
fun TsFileRow(
    name: String,
    sizeLabel: String,
    @DrawableRes iconRes: Int,
    progress: Float,
    statusLabel: String,
    percentLabel: String?,
    isActive: Boolean,
    isCompleted: Boolean,
    isFailed: Boolean,
    showDivider: Boolean,
    modifier: Modifier = Modifier
) {
    val c = LocalTsColors.current
    val t = LocalTsType.current
    val reduced = LocalReducedMotion.current
    val bg by animateColorAsState(
        targetValue = if (isActive) c.glow else Color.Transparent,
        animationSpec = tween(if (reduced) 0 else 300, easing = TsEasing.CssEase),
        label = "file_row_bg"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 83.dp)
                .background(bg)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TsIconTile(iconRes = iconRes)
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = name,
                        style = t.rowTitle,
                        color = c.on,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = sizeLabel,
                        style = t.fileSize,
                        color = c.on2,
                        maxLines = 1
                    )
                }
                Spacer(Modifier.height(7.dp))
                TsProgressBar(
                    progress = if (isCompleted) 1f else progress,
                    completed = isCompleted,
                    height = 6.dp
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = statusLabel,
                        style = t.rowSub,
                        color = if (isFailed) TsFailedRed else c.on2
                    )
                    if (percentLabel != null) {
                        Text(
                            text = percentLabel,
                            style = t.filePct,
                            color = c.on2
                        )
                    }
                }
            }
        }
        if (showDivider) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(c.line)
            )
        }
    }
}

@Composable
fun TsQr(
    content: String,
    modifier: Modifier = Modifier
) {
    val cd = stringResource(R.string.cd_qr_code)
    val matrix = remember(content) {
        if (content.isBlank()) {
            null
        } else {
            runCatching {
                val hints = mapOf(
                    EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                    EncodeHintType.MARGIN to 0
                )
                QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 0, 0, hints)
            }.getOrNull()
        }
    }

    Box(
        modifier = modifier
            .size(180.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(TsQrBackground)
            .padding(10.dp)
            .semantics { contentDescription = cd }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val m = matrix ?: return@Canvas
            val cols = m.width
            val rows = m.height
            if (cols <= 0 || rows <= 0) return@Canvas
            val cellW = size.width / cols
            val cellH = size.height / rows
            for (y in 0 until rows) {
                for (x in 0 until cols) {
                    if (m.get(x, y)) {
                        drawRect(
                            color = TsQrModule,
                            topLeft = Offset(x * cellW, y * cellH),
                            size = Size(cellW + 0.5f, cellH + 0.5f)
                        )
                    }
                }
            }
        }
    }
}
