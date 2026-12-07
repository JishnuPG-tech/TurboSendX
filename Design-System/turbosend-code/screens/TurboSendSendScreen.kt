package com.turbosend.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.turbosend.app.ui.theme.MochyTokens
import com.turbosend.app.ui.theme.mochyPressScale

private data class SendQueueItem(
    val id: String,
    val name: String,
    val size: String,
    val icon: ImageVector,
)

@Composable
fun TurboSendSendScreen(
    onBackClick: () -> Unit,
    onSendFilesClick: () -> Unit = {},
) {
    val selectedItems = remember { mutableStateListOf<SendQueueItem>() }

    val glassBorderBrush = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.20f),
                Color.White.copy(alpha = 0.04f),
            ),
        )
    }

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
                .padding(horizontal = 20.dp)
                .padding(top = 16.dp, bottom = 110.dp),
        ) {
            // Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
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
                    text = "Choose what to send",
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp),
                    color = MochyTokens.TextPrimary,
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            // 2x2 Mochy Glass Picker Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SendCategoryTile(
                    label = "File",
                    icon = Icons.Outlined.Description,
                    borderBrush = glassBorderBrush,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        selectedItems.add(
                            SendQueueItem(
                                id = "file_${selectedItems.size}_${System.nanoTime()}",
                                name = "Project_Brief.pdf",
                                size = "4.2 MB",
                                icon = Icons.Outlined.Description,
                            ),
                        )
                    },
                )
                SendCategoryTile(
                    label = "Media",
                    icon = Icons.Outlined.Image,
                    borderBrush = glassBorderBrush,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        selectedItems.add(
                            SendQueueItem(
                                id = "media_${selectedItems.size}_${System.nanoTime()}",
                                name = "Avengers Endgame Encore",
                                size = "2.6 GB",
                                icon = Icons.Outlined.Videocam,
                            ),
                        )
                    },
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SendCategoryTile(
                    label = "Folder",
                    icon = Icons.Outlined.Folder,
                    borderBrush = glassBorderBrush,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        selectedItems.add(
                            SendQueueItem(
                                id = "folder_${selectedItems.size}_${System.nanoTime()}",
                                name = "Rivora_Assets",
                                size = "184 MB",
                                icon = Icons.Outlined.Folder,
                            ),
                        )
                    },
                )
                SendCategoryTile(
                    label = "App",
                    icon = Icons.Outlined.GridView,
                    borderBrush = glassBorderBrush,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        selectedItems.add(
                            SendQueueItem(
                                id = "app_${selectedItems.size}_${System.nanoTime()}",
                                name = "TurboSend_v1.0.apk",
                                size = "12.4 MB",
                                icon = Icons.Outlined.GridView,
                            ),
                        )
                    },
                )
            }

            Spacer(modifier = Modifier.height(26.dp))

            // Files to send list
            AnimatedVisibility(
                visible = selectedItems.isNotEmpty(),
                enter = fadeIn() + slideInVertically { it / 6 },
                exit = fadeOut() + slideOutVertically { it / 6 },
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Files to send",
                        style = MaterialTheme.typography.titleMedium,
                        color = MochyTokens.TextSecondary,
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(selectedItems, key = { it.id }) { item ->
                            SendQueueCard(
                                item = item,
                                borderBrush = glassBorderBrush,
                                onRemove = { selectedItems.remove(item) },
                            )
                        }
                    }
                }
            }
        }

        // Bottom Floating Mochy Glass Action Bar
        val hasItems = selectedItems.isNotEmpty()
        val sendBtnColor by animateColorAsState(
            targetValue = if (hasItems) MochyTokens.AccentCoral else MochyTokens.AccentCoral.copy(alpha = 0.35f),
            label = "sendBtnColor",
        )
        val sendTextColor by animateColorAsState(
            targetValue = if (hasItems) MochyTokens.OnAccentCoral else Color.Black.copy(alpha = 0.55f),
            label = "sendTextColor",
        )

        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF161616).copy(alpha = 0.94f),
            border = BorderStroke(1.dp, glassBorderBrush),
            shadowElevation = 12.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = if (hasItems) "${selectedItems.size} selected" else "Nothing selected",
                        style = MaterialTheme.typography.titleMedium,
                        color = MochyTokens.TextPrimary,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (hasItems) "Ready to send" else "Tap items to add them",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MochyTokens.TextSecondary,
                    )
                }

                Button(
                    onClick = {
                        if (hasItems) onSendFilesClick()
                    },
                    enabled = hasItems,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = sendBtnColor,
                        contentColor = sendTextColor,
                        disabledContainerColor = sendBtnColor,
                        disabledContentColor = sendTextColor,
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.height(44.dp),
                ) {
                    Text(
                        text = "Send",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
            }
        }
    }
}

@Composable
private fun SendCategoryTile(
    label: String,
    icon: ImageVector,
    borderBrush: Brush,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    Box(
        modifier = modifier
            .height(92.dp)
            .mochyPressScale(pressed)
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF1E1E1E).copy(alpha = 0.88f),
                        Color(0xFF131313).copy(alpha = 0.92f),
                    ),
                ),
            )
            .border(1.dp, borderBrush, RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MochyTokens.TextPrimary,
                modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = MochyTokens.TextPrimary,
            )
        }
    }
}

@Composable
private fun SendQueueCard(
    item: SendQueueItem,
    borderBrush: Brush,
    onRemove: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF1C1C1C).copy(alpha = 0.85f),
                        Color(0xFF121212).copy(alpha = 0.90f),
                    ),
                ),
            )
            .border(1.dp, borderBrush, RoundedCornerShape(20.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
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
                imageVector = item.icon,
                contentDescription = null,
                tint = MochyTokens.AccentCoral,
                modifier = Modifier.size(20.dp),
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleMedium,
                color = MochyTokens.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = item.size,
                style = MaterialTheme.typography.bodyMedium,
                color = MochyTokens.TextSecondary,
            )
        }

        IconButton(onClick = onRemove) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Remove",
                tint = MochyTokens.TextSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
