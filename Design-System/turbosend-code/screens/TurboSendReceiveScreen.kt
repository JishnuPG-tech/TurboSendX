package com.turbosend.app.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.turbosend.app.ui.theme.MochyTokens
import com.turbosend.app.ui.theme.mochyPressScale

@Composable
fun TurboSendReceiveScreen(
    onBackClick: () -> Unit,
) {
    val glassBorderBrush = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.20f),
                Color.White.copy(alpha = 0.04f),
            ),
        )
    }

    val infiniteTransition = rememberInfiniteTransition(label = "mochyShimmer")
    val shimmerOffset by infiniteTransition.animateFloat(
        initialValue = -400f,
        targetValue = 1200f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmerOffset",
    )

    val shimmerBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.05f),
            Color.White.copy(alpha = 0.14f),
            Color.White.copy(alpha = 0.05f),
        ),
        start = Offset(shimmerOffset, 0f),
        end = Offset(shimmerOffset + 320f, 180f),
    )

    val haptic = LocalHapticFeedback.current
    val backInteraction = remember { MutableInteractionSource() }
    val backPressed by backInteraction.collectIsPressedAsState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MochyTokens.Background),
    ) {
        // Mochy-style ambient top glow
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MochyTokens.AccentCoral.copy(alpha = 0.15f),
                            MochyTokens.AccentCoral.copy(alpha = 0.03f),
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
            // Top Bar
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
                        text = "Receive",
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp),
                        color = MochyTokens.TextPrimary,
                    )
                }

                // Listening indicator pill
                Surface(
                    shape = CircleShape,
                    color = MochyTokens.AccentCoral.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, MochyTokens.AccentCoral.copy(alpha = 0.30f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(MochyTokens.AccentCoral),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "LISTENING",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 11.sp,
                                letterSpacing = 0.8.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = MochyTokens.AccentCoral,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Mochy Glass Skeleton Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF1C1C1C).copy(alpha = 0.85f),
                                Color(0xFF121212).copy(alpha = 0.90f),
                            ),
                        ),
                    )
                    .border(1.dp, glassBorderBrush, RoundedCornerShape(24.dp)),
            ) {
                SkeletonTransferRow(
                    iconSize = 48.dp,
                    titleWidthFraction = 0.62f,
                    subtitleWidthFraction = 0.40f,
                    shimmerBrush = shimmerBrush,
                )
                SkeletonDivider()
                SkeletonTransferRow(
                    iconSize = 40.dp,
                    titleWidthFraction = 0.56f,
                    subtitleWidthFraction = 0.36f,
                    shimmerBrush = shimmerBrush,
                )
                SkeletonDivider()
                SkeletonTransferRow(
                    iconSize = 40.dp,
                    titleWidthFraction = 0.56f,
                    subtitleWidthFraction = 0.36f,
                    shimmerBrush = shimmerBrush,
                )
                SkeletonDivider()
                SkeletonTransferRow(
                    iconSize = 40.dp,
                    titleWidthFraction = 0.56f,
                    subtitleWidthFraction = 0.36f,
                    shimmerBrush = shimmerBrush,
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Keep this screen open. Files appear here as soon as someone sends.",
                style = MaterialTheme.typography.bodyMedium,
                color = MochyTokens.TextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            )
        }
    }
}

@Composable
private fun SkeletonTransferRow(
    iconSize: Dp,
    titleWidthFraction: Float,
    subtitleWidthFraction: Float,
    shimmerBrush: Brush,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(iconSize)
                .clip(RoundedCornerShape(14.dp))
                .background(shimmerBrush),
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(titleWidthFraction)
                    .height(12.dp)
                    .clip(CircleShape)
                    .background(shimmerBrush),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(subtitleWidthFraction)
                    .height(10.dp)
                    .clip(CircleShape)
                    .background(shimmerBrush),
            )
        }
    }
}

@Composable
private fun SkeletonDivider() {
    HorizontalDivider(
        color = Color.White.copy(alpha = 0.06f),
        thickness = 1.dp,
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}
