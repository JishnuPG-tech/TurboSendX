package com.turbosend.app.ui.screens

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.turbosend.app.ui.theme.MochyTokens
import com.turbosend.app.ui.theme.mochyPressScale

@Composable
fun TurboSendHomeScreen(
    userName: String = "Jishnu",
    onSendClick: () -> Unit = {},
    onReceiveClick: () -> Unit = {},
    onBrowserShareClick: () -> Unit = {},
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("turbosend_prefs", Context.MODE_PRIVATE) }
    var currentUserName by remember {
        mutableStateOf(prefs.getString("username", userName) ?: userName)
    }
    var showReceiveScreen by remember { mutableStateOf(false) }
    var showSendScreen by remember { mutableStateOf(false) }
    var showWebShareScreen by remember { mutableStateOf(false) }
    var showChooseDeviceScreen by remember { mutableStateOf(false) }
    var activeTransferDevice by remember { mutableStateOf<String?>(null) }
    var showOnboarding by remember {
        mutableStateOf(!prefs.getBoolean("onboarding_done", false))
    }

    val glassBorderBrush = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.20f),
                Color.White.copy(alpha = 0.04f),
            ),
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MochyTokens.Background),
    ) {
        Crossfade(
            targetState = selectedTab,
            label = "turboSendTabCrossfade",
        ) { tab ->
            if (tab == 0) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Mochy-style HomeTopGlow ambient radial backdrop
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        MochyTokens.AccentCoral.copy(alpha = 0.22f),
                                        MochyTokens.AccentCoral.copy(alpha = 0.06f),
                                        Color.Transparent,
                                    ),
                                ),
                            ),
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .padding(horizontal = 20.dp)
                            .padding(top = 24.dp, bottom = 110.dp),
                    ) {
                        // Status Pill (Mochy AudioFormatBadge / BetaBadge style)
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.07f),
                            border = BorderStroke(1.dp, glassBorderBrush),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(MochyTokens.AccentCoral),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "NEARBY • READY",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        letterSpacing = 0.8.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = MochyTokens.TextPrimary.copy(alpha = 0.85f),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Header
                        Text(
                            text = "Hi $currentUserName",
                            style = MaterialTheme.typography.displaySmall,
                            color = MochyTokens.TextPrimary,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Send or receive files nearby",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MochyTokens.TextSecondary,
                        )

                        Spacer(modifier = Modifier.height(28.dp))

                        // Primary 2-Column Glass Action Grid
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            MochyGlassActionCard(
                                title = "Send",
                                subtitle = "Pick files, then\nchoose who",
                                icon = Icons.AutoMirrored.Rounded.Send,
                                backgroundBrush = Brush.linearGradient(
                                    colors = listOf(
                                        Color(0xFFE58662),
                                        Color(0xFFC86442),
                                    ),
                                ),
                                iconBg = Color.Black.copy(alpha = 0.16f),
                                iconTint = MochyTokens.OnAccentCoral,
                                titleColor = MochyTokens.OnAccentCoral,
                                subtitleColor = MochyTokens.OnAccentCoral.copy(alpha = 0.82f),
                                borderBrush = Brush.verticalGradient(
                                    listOf(
                                        Color.White.copy(alpha = 0.45f),
                                        Color.White.copy(alpha = 0.10f),
                                    ),
                                ),
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    showSendScreen = true
                                    onSendClick()
                                },
                            )

                            MochyGlassActionCard(
                                title = "Receive",
                                subtitle = "Wait for files to\narrive",
                                icon = Icons.Rounded.Download,
                                backgroundBrush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xFF1E1E1E).copy(alpha = 0.88f),
                                        Color(0xFF121212).copy(alpha = 0.92f),
                                    ),
                                ),
                                iconBg = Color.White.copy(alpha = 0.08f),
                                iconTint = MochyTokens.TextPrimary,
                                titleColor = MochyTokens.TextPrimary,
                                subtitleColor = MochyTokens.TextSecondary,
                                borderBrush = glassBorderBrush,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    showReceiveScreen = true
                                    onReceiveClick()
                                },
                            )
                        }

                        Spacer(modifier = Modifier.height(32.dp))

                        // Share with a link section
                        Text(
                            text = "Share with a link",
                            style = MaterialTheme.typography.titleMedium,
                            color = MochyTokens.TextSecondary,
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        MochyBrowserShareCard(
                            borderBrush = glassBorderBrush,
                            onClick = {
                                showWebShareScreen = true
                                onBrowserShareClick()
                            },
                        )
                    }
                }
            } else {
                TurboSendSettingsScreen(
                    userName = currentUserName,
                    onUserNameChange = { newName ->
                        currentUserName = newName
                        prefs.edit().putString("username", newName).apply()
                    },
                )
            }
        }

        // Mochy Floating NavPill at bottom
        MochyFloatingNavPill(
            selectedTab = selectedTab,
            onTabSelected = { selectedTab = it },
            borderBrush = glassBorderBrush,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
        )

        AnimatedVisibility(
            visible = showReceiveScreen,
            enter = slideInHorizontally { it } + fadeIn(),
            exit = slideOutHorizontally { it } + fadeOut(),
        ) {
            TurboSendReceiveScreen(
                onBackClick = { showReceiveScreen = false },
            )
        }

        AnimatedVisibility(
            visible = showSendScreen,
            enter = slideInHorizontally { it } + fadeIn(),
            exit = slideOutHorizontally { it } + fadeOut(),
        ) {
            TurboSendSendScreen(
                onBackClick = { showSendScreen = false },
                onSendFilesClick = { showChooseDeviceScreen = true },
            )
        }

        AnimatedVisibility(
            visible = showChooseDeviceScreen,
            enter = slideInHorizontally { it } + fadeIn(),
            exit = slideOutHorizontally { it } + fadeOut(),
        ) {
            TurboSendChooseDeviceScreen(
                onBackClick = { showChooseDeviceScreen = false },
                onDeviceSelected = { device ->
                    activeTransferDevice = device.name
                },
            )
        }

        AnimatedVisibility(
            visible = activeTransferDevice != null,
            enter = slideInHorizontally { it } + fadeIn(),
            exit = slideOutHorizontally { it } + fadeOut(),
        ) {
            TurboSendTransferScreen(
                deviceName = activeTransferDevice ?: "Device",
                onDoneClick = {
                    activeTransferDevice = null
                    showChooseDeviceScreen = false
                    showSendScreen = false
                },
            )
        }

        AnimatedVisibility(
            visible = showWebShareScreen,
            enter = slideInHorizontally { it } + fadeIn(),
            exit = slideOutHorizontally { it } + fadeOut(),
        ) {
            TurboSendWebShareScreen(
                onBackClick = { showWebShareScreen = false },
            )
        }

        AnimatedVisibility(
            visible = showOnboarding,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            TurboSendOnboardingScreen(
                onGetStartedClick = {
                    prefs.edit().putBoolean("onboarding_done", true).apply()
                    showOnboarding = false
                },
            )
        }
    }
}

@Composable
private fun MochyGlassActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    backgroundBrush: Brush,
    iconBg: Color,
    iconTint: Color,
    titleColor: Color,
    subtitleColor: Color,
    borderBrush: Brush,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    Box(
        modifier = modifier
            .height(186.dp)
            .mochyPressScale(pressed)
            .clip(RoundedCornerShape(24.dp))
            .background(backgroundBrush)
            .border(1.dp, borderBrush, RoundedCornerShape(24.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            )
            .padding(18.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp),
                )
            }

            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = titleColor,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = subtitleColor,
                )
            }
        }
    }
}

@Composable
private fun MochyBrowserShareCard(
    borderBrush: Brush,
    onClick: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .mochyPressScale(pressed)
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF1C1C1C).copy(alpha = 0.85f),
                        Color(0xFF121212).copy(alpha = 0.90f),
                    ),
                ),
            )
            .border(1.dp, borderBrush, RoundedCornerShape(22.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            )
            .padding(horizontal = 16.dp, vertical = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MochyTokens.AccentCoral.copy(alpha = 0.14f))
                    .border(1.dp, MochyTokens.AccentCoral.copy(alpha = 0.25f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Language,
                    contentDescription = null,
                    tint = MochyTokens.AccentCoral,
                    modifier = Modifier.size(22.dp),
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Open in any browser",
                    style = MaterialTheme.typography.titleMedium,
                    color = MochyTokens.TextPrimary,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "For anyone without TurboSend",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MochyTokens.TextSecondary,
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MochyTokens.TextSecondary,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun MochyFloatingNavPill(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
    borderBrush: Brush,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp),
        shape = RoundedCornerShape(32.dp),
        color = Color(0xFF161616).copy(alpha = 0.92f),
        border = BorderStroke(1.dp, borderBrush),
        shadowElevation = 12.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NavPillItem(
                label = "Home",
                selected = selectedTab == 0,
                selectedIcon = Icons.Rounded.Home,
                unselectedIcon = Icons.Outlined.Home,
                onClick = { onTabSelected(0) },
                modifier = Modifier.weight(1f),
            )
            NavPillItem(
                label = "Settings",
                selected = selectedTab == 1,
                selectedIcon = Icons.Rounded.Settings,
                unselectedIcon = Icons.Outlined.Settings,
                onClick = { onTabSelected(1) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun NavPillItem(
    label: String,
    selected: Boolean,
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) MochyTokens.AccentCoral.copy(alpha = 0.16f) else Color.Transparent,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "navPillBg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) MochyTokens.AccentCoral else MochyTokens.TextSecondary,
        label = "navPillContent",
    )
    val horizontalPad by animateDpAsState(
        targetValue = if (selected) 16.dp else 12.dp,
        label = "navPillPad",
    )

    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = horizontalPad),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = if (selected) selectedIcon else unselectedIcon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = contentColor,
            )
        }
    }
}
