package com.turbosend.app.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.LaptopMac
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.turbosend.app.ui.theme.MochyTokens
import com.turbosend.app.ui.theme.mochyPressScale

data class NearbyDevice(
    val name: String,
    val subtitle: String,
    val icon: ImageVector,
)

@Composable
fun TurboSendChooseDeviceScreen(
    onBackClick: () -> Unit,
    onDeviceSelected: (NearbyDevice) -> Unit,
) {
    val devices = remember {
        listOf(
            NearbyDevice("Pixel 9 Pro", "192.168.1.18 • Ready", Icons.Rounded.PhoneAndroid),
            NearbyDevice("Jishnu's MacBook", "192.168.1.42 • Ready", Icons.Rounded.LaptopMac),
        )
    }

    val glassBorderBrush = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.20f),
                Color.White.copy(alpha = 0.04f),
            ),
        )
    }

    val infiniteTransition = rememberInfiniteTransition(label = "mochyRadar")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.2f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "radarPulse",
    )

    val haptic = LocalHapticFeedback.current
    val backInteraction = remember { MutableInteractionSource() }
    val backPressed by backInteraction.collectIsPressedAsState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MochyTokens.Background),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MochyTokens.AccentCoral.copy(alpha = 0.16f),
                            MochyTokens.AccentCoral.copy(alpha = 0.04f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(top = 16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .mochyPressScale(backPressed)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.07f))
                            .border(1.dp, glassBorderBrush, RoundedCornerShape(14.dp))
                            .clickable(
                                interactionSource = backInteraction,
                                indication = null,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onBackClick()
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "Back",
                            tint = MochyTokens.TextPrimary,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Text(
                        text = "Choose device",
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp),
                        color = MochyTokens.TextPrimary,
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = MochyTokens.AccentCoral.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, MochyTokens.AccentCoral.copy(alpha = 0.30f)),
                ) {
                    Text(
                        text = "SCANNING",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 11.sp,
                            letterSpacing = 0.8.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = MochyTokens.AccentCoral,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Mochy Radar Pulse
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(160.dp)) {
                    val maxRadius = size.minDimension / 2f
                    drawCircle(
                        color = Color.White.copy(alpha = 0.08f),
                        radius = maxRadius * 0.35f,
                        style = Stroke(width = 1.5.dp.toPx()),
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.06f),
                        radius = maxRadius * 0.68f,
                        style = Stroke(width = 1.5.dp.toPx()),
                    )
                    drawCircle(
                        color = MochyTokens.AccentCoral.copy(alpha = (1f - pulse) * 0.65f),
                        radius = maxRadius * pulse,
                        style = Stroke(width = 2.5.dp.toPx()),
                    )
                    drawCircle(
                        color = MochyTokens.AccentCoral,
                        radius = 8.dp.toPx(),
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Nearby devices",
                style = MaterialTheme.typography.titleMedium,
                color = MochyTokens.TextSecondary,
            )

            Spacer(modifier = Modifier.height(12.dp))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                devices.forEach { device ->
                    NearbyDeviceCard(
                        device = device,
                        borderBrush = glassBorderBrush,
                        onClick = { onDeviceSelected(device) },
                    )
                }
            }
        }
    }
}

@Composable
private fun NearbyDeviceCard(
    device: NearbyDevice,
    borderBrush: Brush,
    onClick: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    Row(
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
                imageVector = device.icon,
                contentDescription = device.name,
                tint = MochyTokens.AccentCoral,
                modifier = Modifier.size(22.dp),
            )
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = device.name,
                style = MaterialTheme.typography.titleMedium,
                color = MochyTokens.TextPrimary,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = device.subtitle,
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
