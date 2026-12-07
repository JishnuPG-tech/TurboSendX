package com.turbosend.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.turbosend.app.ui.theme.MochyTokens
import com.turbosend.app.ui.theme.mochyPressScale

@Composable
fun TurboSendOnboardingScreen(
    onGetStartedClick: () -> Unit,
) {
    val glassBorderBrush = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.20f),
                Color.White.copy(alpha = 0.04f),
            ),
        )
    }

    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MochyTokens.Background),
    ) {
        // Mochy-style ambient top glow
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(420.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MochyTokens.AccentCoral.copy(alpha = 0.26f),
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
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Spacer(modifier = Modifier.height(24.dp))

                // App Icon Badge
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFFE58662),
                                    Color(0xFFC86442),
                                ),
                            ),
                        )
                        .border(
                            1.dp,
                            Brush.verticalGradient(
                                listOf(Color.White.copy(alpha = 0.45f), Color.White.copy(alpha = 0.1f)),
                            ),
                            RoundedCornerShape(22.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "TurboSend",
                        tint = MochyTokens.OnAccentCoral,
                        modifier = Modifier.size(32.dp),
                    )
                }

                Spacer(modifier = Modifier.height(28.dp))

                Text(
                    text = "TurboSend",
                    style = MaterialTheme.typography.displaySmall.copy(fontSize = 40.sp),
                    color = MochyTokens.TextPrimary,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Fast, private local file sharing crafted with Mochy dark glass.",
                    style = MaterialTheme.typography.titleMedium,
                    color = MochyTokens.TextSecondary,
                )

                Spacer(modifier = Modifier.height(36.dp))

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OnboardingFeatureCard(
                        icon = Icons.Rounded.Bolt,
                        title = "Full-Speed Wi-Fi",
                        subtitle = "Direct peer-to-peer transfers with zero cloud limits.",
                        borderBrush = glassBorderBrush,
                    )
                    OnboardingFeatureCard(
                        icon = Icons.Rounded.Lock,
                        title = "Private by Design",
                        subtitle = "Files never leave your local network.",
                        borderBrush = glassBorderBrush,
                    )
                    OnboardingFeatureCard(
                        icon = Icons.Rounded.Wifi,
                        title = "Browser Link",
                        subtitle = "Share with anyone even without the app.",
                        borderBrush = glassBorderBrush,
                    )
                }
            }

            Button(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onGetStartedClick()
                },
                interactionSource = interactionSource,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MochyTokens.AccentCoral,
                    contentColor = MochyTokens.OnAccentCoral,
                ),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .mochyPressScale(pressed),
            ) {
                Text(
                    text = "Get Started",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                )
            }
        }
    }
}

@Composable
private fun OnboardingFeatureCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    borderBrush: Brush,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFF161616).copy(alpha = 0.85f),
        border = BorderStroke(1.dp, borderBrush),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MochyTokens.AccentCoral.copy(alpha = 0.14f))
                    .border(1.dp, MochyTokens.AccentCoral.copy(alpha = 0.25f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MochyTokens.AccentCoral,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MochyTokens.TextPrimary,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MochyTokens.TextSecondary,
                )
            }
        }
    }
}
