package com.turbosend.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.turbosend.app.ui.theme.MochyTokens
import kotlinx.coroutines.delay

@Composable
fun TurboSendTransferScreen(
    deviceName: String,
    onDoneClick: () -> Unit,
) {
    var rawProgress by remember { mutableFloatStateOf(0f) }
    val progress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = 350),
        label = "transferProgress",
    )

    LaunchedEffect(Unit) {
        while (rawProgress < 1f) {
            delay(250)
            rawProgress = (rawProgress + 0.14f).coerceAtMost(1f)
        }
    }

    val isComplete = rawProgress >= 1f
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
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MochyTokens.AccentCoral.copy(alpha = 0.20f),
                            MochyTokens.AccentCoral.copy(alpha = 0.05f),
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
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.Start,
            ) {
                Text(
                    text = if (isComplete) "Transfer Complete" else "Sending to $deviceName",
                    style = MaterialTheme.typography.displaySmall.copy(fontSize = 28.sp),
                    color = MochyTokens.TextPrimary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (isComplete) "All files delivered safely" else "118.4 MB/s • Direct Wi-Fi",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MochyTokens.TextSecondary,
                )
            }

            // Mochy Progress Ring
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = Color(0xFF161616).copy(alpha = 0.85f),
                border = BorderStroke(1.dp, glassBorderBrush),
                modifier = Modifier.size(230.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.size(164.dp)) {
                        drawArc(
                            color = Color.White.copy(alpha = 0.08f),
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round),
                        )
                        drawArc(
                            color = MochyTokens.AccentCoral,
                            startAngle = -90f,
                            sweepAngle = 360f * progress,
                            useCenter = false,
                            style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }

                    if (isComplete) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Complete",
                            tint = MochyTokens.AccentCoral,
                            modifier = Modifier.size(48.dp),
                        )
                    } else {
                        Text(
                            text = "${(progress * 100).toInt()}%",
                            style = MaterialTheme.typography.displaySmall.copy(fontSize = 32.sp),
                            color = MochyTokens.TextPrimary,
                        )
                    }
                }
            }

            Button(
                onClick = onDoneClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isComplete) MochyTokens.AccentCoral else Color(0xFF222222),
                    contentColor = if (isComplete) MochyTokens.OnAccentCoral else MochyTokens.TextPrimary,
                ),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
            ) {
                Text(
                    text = if (isComplete) "Done" else "Cancel",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                )
            }
        }
    }
}
