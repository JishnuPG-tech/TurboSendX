package com.example.core.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.ui.theme.LocalReducedMotion
import com.example.core.ui.theme.LocalTsColors
import com.example.core.ui.theme.LocalTsType
import com.example.core.ui.theme.TsEasing
import com.example.core.ui.theme.TsFailedRed
import com.example.core.ui.theme.TsPlaceholder

@Composable
fun TsIcon(
    @DrawableRes resId: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    tint: Color = LocalTsColors.current.on
) {
    Icon(
        painter = painterResource(id = resId),
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier.size(size)
    )
}

/**
 * Exact TurboSend leaf + paper-plane logo from PRD Appendix C (viewBox 100 100 312 312).
 */
@Composable
fun TsLogo(
    modifier: Modifier = Modifier,
    size: Dp = 96.dp
) {
    val c = LocalTsColors.current
    val cd = stringResource(R.string.cd_logo)
    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = cd }
    ) {
        val scale = this.size.width / 312f
        withTransform({
            scale(scale, scale, pivot = androidx.compose.ui.geometry.Offset.Zero)
            translate(left = -100f, top = -100f)
        }) {
            // Leaf body: M180 116 H296 A100 100 0 0 1 396 216 V332 A64 64 0 0 1 332 396 H216 A100 100 0 0 1 116 296 V180 A64 64 0 0 1 180 116 Z
            val leaf = Path().apply {
                moveTo(180f, 116f)
                lineTo(296f, 116f)
                arcTo(
                    rect = androidx.compose.ui.geometry.Rect(196f, 116f, 396f, 316f),
                    startAngleDegrees = 270f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false
                )
                lineTo(396f, 332f)
                arcTo(
                    rect = androidx.compose.ui.geometry.Rect(268f, 268f, 396f, 396f),
                    startAngleDegrees = 0f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false
                )
                lineTo(216f, 396f)
                arcTo(
                    rect = androidx.compose.ui.geometry.Rect(116f, 196f, 316f, 396f),
                    startAngleDegrees = 90f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false
                )
                lineTo(116f, 180f)
                arcTo(
                    rect = androidx.compose.ui.geometry.Rect(116f, 116f, 244f, 244f),
                    startAngleDegrees = 180f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false
                )
                close()
            }
            drawPath(leaf, color = c.pri, style = Fill)

            val wing1 = Path().apply {
                moveTo(336f, 176f)
                lineTo(180f, 244f)
                lineTo(236f, 268f)
                close()
            }
            drawPath(wing1, color = c.onPri, style = Fill)
            drawPath(
                wing1,
                color = c.onPri,
                style = Stroke(width = 14f, join = StrokeJoin.Round)
            )

            val wing2 = Path().apply {
                moveTo(336f, 176f)
                lineTo(236f, 268f)
                lineTo(262f, 336f)
                close()
            }
            val wing2Color = c.onPri.copy(alpha = 0.6f)
            drawPath(wing2, color = wing2Color, style = Fill)
            drawPath(
                wing2,
                color = wing2Color,
                style = Stroke(width = 14f, join = StrokeJoin.Round)
            )
        }
    }
}

enum class TsButtonKind {
    Primary,
    Tonal,
    Outline
}

@Composable
fun TsButton(
    text: String,
    kind: TsButtonKind,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    @DrawableRes leadingIcon: Int? = null,
    compact: Boolean = false,
    testTag: String? = null
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val reduced = LocalReducedMotion.current
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduced) 0.95f else 1f,
        animationSpec = tween(durationMillis = if (reduced) 0 else 200, easing = TsEasing.Pop),
        label = "btn_scale"
    )
    val c = LocalTsColors.current
    val (bg, fg, border) = when (kind) {
        TsButtonKind.Primary -> Triple(c.pri, c.onPri, null)
        TsButtonKind.Tonal -> Triple(c.glow, c.pri, c.tonalBorder)
        TsButtonKind.Outline -> Triple(c.s1, c.on, c.line)
    }
    val shape = RoundedCornerShape(14.dp)
    val vPad = if (compact) 10.dp else if (border != null) 15.dp else 14.dp
    val hPad = if (compact) 18.dp else if (border != null) 15.dp else 14.dp

    Row(
        modifier = modifier
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .heightIn(min = if (compact) 42.5.dp else 50.5.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.4f
            }
            .clip(shape)
            .background(bg)
            .then(if (border != null) Modifier.border(1.dp, border, shape) else Modifier)
            .clickable(
                interactionSource = src,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = hPad, vertical = vPad),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            TsIcon(resId = leadingIcon, contentDescription = null, size = 18.dp, tint = fg)
        }
        Text(
            text = text,
            style = LocalTsType.current.button,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun TsIconButton(
    @DrawableRes iconRes: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    val c = LocalTsColors.current
    val shape = RoundedCornerShape(12.dp)
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val reduced = LocalReducedMotion.current
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reduced) 0.94f else 1f,
        animationSpec = tween(if (reduced) 0 else 200, easing = TsEasing.Pop),
        label = "ibtn_scale"
    )
    // Visual 38x38dp with invisible 48dp touch area (Decision D10)
    Box(
        modifier = modifier
            .size(48.dp)
            .offset(x = (-5).dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(
                interactionSource = src,
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .clip(shape)
                .background(c.s1)
                .border(1.dp, c.line, shape),
            contentAlignment = Alignment.Center
        ) {
            TsIcon(resId = iconRes, contentDescription = contentDescription, size = 20.dp, tint = c.on)
        }
    }
}

@Composable
fun TsHeader(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null
) {
    val c = LocalTsColors.current
    val t = LocalTsType.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = 18.dp,
                end = 18.dp,
                top = if (onBack != null) 5.dp else 10.dp,
                bottom = if (onBack != null) 5.dp else 10.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            TsIconButton(
                iconRes = R.drawable.ic_ts_back,
                contentDescription = stringResource(R.string.cd_back),
                onClick = onBack,
                testTag = "header_back_button"
            )
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = title,
            style = t.appBar,
            color = c.on,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun TsSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    hint: String? = null
) {
    val c = LocalTsColors.current
    val t = LocalTsType.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 2.dp, end = 2.dp, top = 4.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = t.section,
            color = c.on2
        )
        if (!hint.isNullOrEmpty()) {
            Text(
                text = hint,
                style = t.sectionHint,
                color = c.on2
            )
        }
    }
}

enum class TsPillKind {
    Neutral,
    Green,
    Orange,
    Failed
}

@Composable
fun TsPill(
    text: String,
    kind: TsPillKind,
    modifier: Modifier = Modifier
) {
    val c = LocalTsColors.current
    val t = LocalTsType.current
    val (fg, border) = when (kind) {
        TsPillKind.Neutral -> c.on to c.line
        TsPillKind.Green -> c.sec to c.greenPillBorder
        TsPillKind.Orange -> c.pri to c.orangePillBorder
        TsPillKind.Failed -> TsFailedRed to c.line
    }
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = modifier
            .heightIn(min = 26.dp)
            .clip(shape)
            .background(c.s2)
            .border(1.dp, border, shape)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = t.pill,
            color = fg,
            maxLines = 1
        )
    }
}

@Composable
fun TsSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    val c = LocalTsColors.current
    val reduced = LocalReducedMotion.current
    val trackColor by animateColorAsState(
        targetValue = if (checked) c.pri else c.s2,
        animationSpec = tween(if (reduced) 0 else 300, easing = TsEasing.CssEase),
        label = "sw_track"
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) c.pri else c.line,
        animationSpec = tween(if (reduced) 0 else 300, easing = TsEasing.CssEase),
        label = "sw_border"
    )
    val knobColor by animateColorAsState(
        targetValue = if (checked) c.onPri else c.on2,
        animationSpec = tween(if (reduced) 0 else 300, easing = TsEasing.CssEase),
        label = "sw_knob_color"
    )
    val knobOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 4.dp,
        animationSpec = tween(if (reduced) 0 else 400, easing = TsEasing.Pop),
        label = "sw_knob_x"
    )
    val shape = RoundedCornerShape(13.dp)

    // 48dp invisible touch target around 44x26 visual switch (Decision D10)
    Box(
        modifier = modifier
            .size(width = 48.dp, height = 48.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .semantics {
                this.contentDescription = contentDescription
                this.role = Role.Switch
                this.stateDescription = if (checked) "On" else "Off"
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Switch,
                onClick = { onCheckedChange(!checked) }
            ),
        contentAlignment = Alignment.CenterEnd
    ) {
        Box(
            modifier = Modifier
                .size(width = 44.dp, height = 26.dp)
                .clip(shape)
                .background(trackColor)
                .border(1.dp, borderColor, shape)
        ) {
            Box(
                modifier = Modifier
                    .offset(x = knobOffset, y = 4.dp)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(knobColor)
            )
        }
    }
}

@Composable
fun TsChips(
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    tagPrefix: String = "chip"
) {
    val c = LocalTsColors.current
    val t = LocalTsType.current
    val reduced = LocalReducedMotion.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(top = 2.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEachIndexed { index, label ->
            val isSelected = index == selectedIndex
            val bg by animateColorAsState(
                targetValue = if (isSelected) c.glow else c.s1,
                animationSpec = tween(if (reduced) 0 else 200, easing = TsEasing.CssEase),
                label = "chip_bg"
            )
            val border by animateColorAsState(
                targetValue = if (isSelected) c.pri else c.line,
                animationSpec = tween(if (reduced) 0 else 200, easing = TsEasing.CssEase),
                label = "chip_border"
            )
            val fg by animateColorAsState(
                targetValue = if (isSelected) c.pri else c.on2,
                animationSpec = tween(if (reduced) 0 else 200, easing = TsEasing.CssEase),
                label = "chip_fg"
            )
            val shape = RoundedCornerShape(10.dp)
            Box(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("${tagPrefix}_$index")
                    .semantics { selected = isSelected }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Tab,
                        onClick = { onSelect(index) }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .clip(shape)
                        .background(bg)
                        .border(1.dp, border, shape)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = if (isSelected) t.captionSelected else t.caption,
                        color = fg,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun TsSegmented(
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    tagPrefix: String = "seg"
) {
    val c = LocalTsColors.current
    val t = LocalTsType.current
    val reduced = LocalReducedMotion.current
    val trackShape = RoundedCornerShape(12.dp)
    val itemShape = RoundedCornerShape(9.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(trackShape)
            .background(c.s2)
            .border(1.dp, c.line, trackShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEachIndexed { index, label ->
            val isSelected = index == selectedIndex
            val bg by animateColorAsState(
                targetValue = if (isSelected) c.pri else Color.Transparent,
                animationSpec = tween(if (reduced) 0 else 200, easing = TsEasing.CssEase),
                label = "seg_bg"
            )
            val fg by animateColorAsState(
                targetValue = if (isSelected) c.onPri else c.on2,
                animationSpec = tween(if (reduced) 0 else 200, easing = TsEasing.CssEase),
                label = "seg_fg"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 34.dp)
                    .testTag("${tagPrefix}_$index")
                    .clip(itemShape)
                    .background(bg)
                    .semantics { selected = isSelected }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.RadioButton,
                        onClick = { onSelect(index) }
                    )
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = if (isSelected) t.captionSelected else t.caption,
                    color = fg,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun TsTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    small: Boolean = false,
    maxLength: Int = 24,
    imeAction: ImeAction = ImeAction.Done,
    onImeAction: () -> Unit = {},
    testTag: String? = null
) {
    val c = LocalTsColors.current
    val t = LocalTsType.current
    val reduced = LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val borderColor by animateColorAsState(
        targetValue = if (focused) c.pri else c.line,
        animationSpec = tween(if (reduced) 0 else 200, easing = TsEasing.CssEase),
        label = "inp_border"
    )
    val shape = RoundedCornerShape(14.dp)
    val textStyle = (if (small) t.inputSmall else t.input).copy(
        color = c.on,
        textAlign = if (small) TextAlign.Start else TextAlign.Center
    )
    val placeholderStyle = (if (small) t.inputSmall else t.input).copy(
        color = TsPlaceholder,
        textAlign = if (small) TextAlign.Start else TextAlign.Center
    )

    var textFieldValue by remember {
        mutableStateOf(TextFieldValue(text = value, selection = TextRange(value.length)))
    }
    if (value != textFieldValue.text) {
        textFieldValue = textFieldValue.copy(
            text = value,
            selection = TextRange(value.length)
        )
    }

    BasicTextField(
        value = textFieldValue,
        onValueChange = { incoming ->
            val sanitized = incoming.text.replace("\n", "").take(maxLength)
            val clampedSelection = TextRange(
                incoming.selection.start.coerceIn(0, sanitized.length),
                incoming.selection.end.coerceIn(0, sanitized.length)
            )
            textFieldValue = incoming.copy(text = sanitized, selection = clampedSelection)
            onValueChange(sanitized)
        },
        singleLine = true,
        textStyle = textStyle,
        cursorBrush = SolidColor(c.pri),
        interactionSource = interactionSource,
        keyboardOptions = KeyboardOptions(imeAction = imeAction),
        keyboardActions = KeyboardActions(onDone = { onImeAction() }),
        modifier = modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .semantics { this.contentDescription = contentDescription }
            .clip(shape)
            .background(c.s1)
            .border(1.5.dp, borderColor, shape)
            .padding(
                horizontal = if (small) 14.5.dp else 17.5.dp,
                vertical = if (small) 12.5.dp else 16.5.dp
            ),
        decorationBox = { innerTextField ->
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = if (small) Alignment.CenterStart else Alignment.Center
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = placeholderStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                innerTextField()
            }
        }
    )
}

@Composable
fun TsDots(
    activeIndex: Int,
    modifier: Modifier = Modifier,
    total: Int = 3
) {
    val c = LocalTsColors.current
    val reduced = LocalReducedMotion.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(total) { index ->
            val active = index == activeIndex
            val width by animateDpAsState(
                targetValue = if (active) 24.dp else 8.dp,
                animationSpec = tween(if (reduced) 0 else 300, easing = TsEasing.CssEase),
                label = "dot_w"
            )
            val color by animateColorAsState(
                targetValue = if (active) c.pri else c.line,
                animationSpec = tween(if (reduced) 0 else 300, easing = TsEasing.CssEase),
                label = "dot_c"
            )
            Box(
                modifier = Modifier
                    .size(width = width, height = 8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(color)
            )
        }
    }
}

enum class TsBottomTab(
    @DrawableRes val iconRes: Int,
    val labelRes: Int,
    val tag: String
) {
    Home(R.drawable.ic_ts_home, R.string.nav_home, "nav_home"),
    Settings(R.drawable.ic_ts_set, R.string.nav_settings, "nav_settings")
}

@Composable
fun TsBottomBar(
    selectedTab: TsBottomTab,
    onSelect: (TsBottomTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = LocalTsColors.current
    val t = LocalTsType.current
    val reduced = LocalReducedMotion.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(c.s1)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(c.line)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 14.dp)
        ) {
            TsBottomTab.entries.forEach { tab ->
                val isSelected = tab == selectedTab
                val iconOffsetY by animateDpAsState(
                    targetValue = if (isSelected && !reduced) (-2).dp else 0.dp,
                    animationSpec = tween(if (reduced) 0 else 300, easing = TsEasing.Pop),
                    label = "nav_y"
                )
                val fg = if (isSelected) c.pri else c.on2
                val label = stringResource(tab.labelRes)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.5.dp)
                        .testTag(tab.tag)
                        .clip(RoundedCornerShape(12.dp))
                        .semantics { selected = isSelected }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Tab,
                            onClick = { onSelect(tab) }
                        )
                        .padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
                ) {
                    TsIcon(
                        resId = tab.iconRes,
                        contentDescription = null,
                        size = 22.dp,
                        tint = fg,
                        modifier = Modifier.offset(y = iconOffsetY)
                    )
                    Text(
                        text = label,
                        style = if (isSelected) t.navSelected else t.nav,
                        color = fg,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun SystemRequirementCard(
    title: String,
    description: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes iconRes: Int = R.drawable.ic_ts_wifi
) {
    val c = LocalTsColors.current
    val t = LocalTsType.current
    val shape = RoundedCornerShape(16.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.s1)
            .border(1.dp, c.line, shape)
            .padding(16.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TsIconTile(iconRes = iconRes)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = t.cardTitleStrong,
                        color = c.on
                    )
                    Text(
                        text = description,
                        style = t.caption,
                        color = c.on2
                    )
                }
            }
            TsButton(
                text = actionLabel,
                kind = TsButtonKind.Primary,
                onClick = onAction,
                compact = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
