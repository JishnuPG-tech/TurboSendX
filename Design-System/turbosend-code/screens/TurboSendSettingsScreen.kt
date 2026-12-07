package com.turbosend.app.ui.screens

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import kotlinx.coroutines.delay

private enum class SettingsSheet {
    USERNAME,
    LANGUAGE,
    THEME,
    SAVE_FOLDER,
    ABOUT,
    PRIVACY,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TurboSendSettingsScreen(
    userName: String,
    onUserNameChange: (String) -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("turbosend_prefs", Context.MODE_PRIVATE) }

    var language by remember { mutableStateOf(prefs.getString("language", "English") ?: "English") }
    var themeMode by remember { mutableStateOf(prefs.getString("theme", "Dark Glass") ?: "Dark Glass") }
    var saveFolder by remember { mutableStateOf(prefs.getString("save_folder", "Download/Rivora") ?: "Download/Rivora") }
    var activeSheet by remember { mutableStateOf<SettingsSheet?>(null) }
    var versionToastVisible by remember { mutableStateOf(false) }

    LaunchedEffect(versionToastVisible) {
        if (versionToastVisible) {
            delay(2200)
            versionToastVisible = false
        }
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
        // Mochy-style ambient top glow
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 24.dp, bottom = 120.dp),
        ) {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.displaySmall,
                color = MochyTokens.TextPrimary,
            )

            Spacer(modifier = Modifier.height(24.dp))

            // PROFILE
            MochySettingsSectionLabel("PROFILE")
            Spacer(modifier = Modifier.height(10.dp))
            MochySettingsGroup(borderBrush = glassBorderBrush) {
                MochySettingsRow(
                    icon = Icons.Outlined.Person,
                    title = "Username",
                    value = userName,
                    showChevron = true,
                    onClick = { activeSheet = SettingsSheet.USERNAME },
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // PREFERENCES
            MochySettingsSectionLabel("PREFERENCES")
            Spacer(modifier = Modifier.height(10.dp))
            MochySettingsGroup(borderBrush = glassBorderBrush) {
                MochySettingsRow(
                    icon = Icons.Rounded.Language,
                    title = "Language",
                    value = language,
                    showChevron = true,
                    onClick = { activeSheet = SettingsSheet.LANGUAGE },
                )
                MochySettingsDivider()
                MochySettingsRow(
                    icon = Icons.Outlined.DarkMode,
                    title = "Theme",
                    value = themeMode,
                    showChevron = true,
                    onClick = { activeSheet = SettingsSheet.THEME },
                )
                MochySettingsDivider()
                MochySettingsRow(
                    icon = Icons.Outlined.Folder,
                    title = "Save Folder",
                    value = saveFolder,
                    showChevron = true,
                    onClick = { activeSheet = SettingsSheet.SAVE_FOLDER },
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // ABOUT
            MochySettingsSectionLabel("ABOUT")
            Spacer(modifier = Modifier.height(10.dp))
            MochySettingsGroup(borderBrush = glassBorderBrush) {
                MochySettingsRow(
                    icon = Icons.Outlined.GridView,
                    title = "About app",
                    value = null,
                    showChevron = true,
                    onClick = { activeSheet = SettingsSheet.ABOUT },
                )
                MochySettingsDivider()
                MochySettingsRow(
                    icon = Icons.Outlined.Lock,
                    title = "Privacy Policy",
                    value = null,
                    showChevron = true,
                    onClick = { activeSheet = SettingsSheet.PRIVACY },
                )
                MochySettingsDivider()
                MochySettingsRow(
                    icon = Icons.Rounded.Check,
                    title = "App Version",
                    value = "v1.0",
                    showChevron = false,
                    onClick = { versionToastVisible = true },
                )
            }
        }

        // Mochy TopToast for App Version tap
        AnimatedVisibility(
            visible = versionToastVisible,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 12.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = Color(0xFF1E1E1E),
                border = BorderStroke(1.dp, glassBorderBrush),
                shadowElevation = 8.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(MochyTokens.AccentCoral),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "TurboSend v1.0 (build 1) • Up to date",
                        style = MaterialTheme.typography.labelMedium,
                        color = MochyTokens.TextPrimary,
                    )
                }
            }
        }
    }

    // Mochy Glass Modal Bottom Sheets for every setting
    val sheet = activeSheet
    if (sheet != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { activeSheet = null },
            sheetState = sheetState,
            containerColor = Color(0xFF141414),
            contentColor = MochyTokens.TextPrimary,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            dragHandle = {
                Box(
                    modifier = Modifier
                        .padding(top = 12.dp, bottom = 8.dp)
                        .width(40.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.22f)),
                )
            },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
            ) {
                when (sheet) {
                    SettingsSheet.USERNAME -> {
                        var draft by remember(userName) { mutableStateOf(userName) }
                        MochySheetHeader("Edit Username") { activeSheet = null }
                        Spacer(modifier = Modifier.height(14.dp))
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            singleLine = true,
                            label = { Text("Display name") },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MochyTokens.AccentCoral,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                                focusedLabelColor = MochyTokens.AccentCoral,
                                unfocusedLabelColor = MochyTokens.TextSecondary,
                                focusedTextColor = MochyTokens.TextPrimary,
                                unfocusedTextColor = MochyTokens.TextPrimary,
                                cursorColor = MochyTokens.AccentCoral,
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Button(
                            onClick = {
                                val cleaned = draft.trim().ifEmpty { "Jishnu" }
                                onUserNameChange(cleaned)
                                activeSheet = null
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MochyTokens.AccentCoral,
                                contentColor = MochyTokens.OnAccentCoral,
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                        ) {
                            Text("Save", fontWeight = FontWeight.SemiBold)
                        }
                    }

                    SettingsSheet.LANGUAGE -> {
                        MochySheetHeader("Language") { activeSheet = null }
                        Spacer(modifier = Modifier.height(12.dp))
                        val options = listOf("English", "Hindi", "Malayalam", "Spanish", "Japanese")
                        MochyOptionList(
                            options = options,
                            selected = language,
                            onSelect = {
                                language = it
                                prefs.edit().putString("language", it).apply()
                                activeSheet = null
                            },
                        )
                    }

                    SettingsSheet.THEME -> {
                        MochySheetHeader("Theme") { activeSheet = null }
                        Spacer(modifier = Modifier.height(12.dp))
                        val options = listOf("Dark Glass", "Pure Black (AMOLED)", "System")
                        MochyOptionList(
                            options = options,
                            selected = themeMode,
                            onSelect = {
                                themeMode = it
                                prefs.edit().putString("theme", it).apply()
                                activeSheet = null
                            },
                        )
                    }

                    SettingsSheet.SAVE_FOLDER -> {
                        MochySheetHeader("Save Folder") { activeSheet = null }
                        Spacer(modifier = Modifier.height(12.dp))
                        val options = listOf(
                            "Download/Rivora",
                            "Download/TurboSend",
                            "Documents/TurboSend",
                            "DCIM/TurboSend",
                        )
                        MochyOptionList(
                            options = options,
                            selected = saveFolder,
                            onSelect = {
                                saveFolder = it
                                prefs.edit().putString("save_folder", it).apply()
                                activeSheet = null
                            },
                        )
                    }

                    SettingsSheet.ABOUT -> {
                        MochySheetHeader("About TurboSend") { activeSheet = null }
                        Spacer(modifier = Modifier.height(14.dp))
                        MochySettingsGroup(borderBrush = glassBorderBrush) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Text(
                                    text = "TurboSend",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MochyTokens.TextPrimary,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Version 1.0.0 • com.turbosend.app",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MochyTokens.AccentCoral,
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Fast, private local file sharing over Wi-Fi, crafted with the Mochy dark-glass design system and spring-physics interactions.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MochyTokens.TextSecondary,
                                )
                            }
                        }
                    }

                    SettingsSheet.PRIVACY -> {
                        MochySheetHeader("Privacy Policy") { activeSheet = null }
                        Spacer(modifier = Modifier.height(14.dp))
                        MochySettingsGroup(borderBrush = glassBorderBrush) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Text(
                                    text = "Local-Only Transfers",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MochyTokens.TextPrimary,
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "• Files are transferred directly between devices on your local network.\n• Zero cloud uploads, zero analytics, and zero tracking.\n• Your username and preferences stay stored locally on your device.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MochyTokens.TextSecondary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MochySheetHeader(
    title: String,
    onClose: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MochyTokens.TextPrimary,
        )
        IconButton(onClick = onClose) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Close",
                tint = MochyTokens.TextSecondary,
            )
        }
    }
}

@Composable
private fun MochyOptionList(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            val isSelected = option == selected
            Surface(
                onClick = { onSelect(option) },
                shape = RoundedCornerShape(16.dp),
                color = if (isSelected) MochyTokens.AccentCoral.copy(alpha = 0.16f) else Color(0xFF1C1C1C),
                border = BorderStroke(
                    1.dp,
                    if (isSelected) MochyTokens.AccentCoral.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.06f),
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = option,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isSelected) MochyTokens.AccentCoral else MochyTokens.TextPrimary,
                    )
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Selected",
                            tint = MochyTokens.AccentCoral,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MochySettingsSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(
            letterSpacing = 1.1.sp,
            fontWeight = FontWeight.SemiBold,
        ),
        color = MochyTokens.TextSecondary.copy(alpha = 0.78f),
        modifier = Modifier.padding(start = 4.dp),
    )
}

@Composable
private fun MochySettingsGroup(
    borderBrush: Brush,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF1C1C1C).copy(alpha = 0.85f),
                        Color(0xFF121212).copy(alpha = 0.90f),
                    ),
                ),
            )
            .border(1.dp, borderBrush, RoundedCornerShape(22.dp)),
    ) {
        content()
    }
}

@Composable
private fun MochySettingsDivider() {
    HorizontalDivider(
        color = Color.White.copy(alpha = 0.06f),
        thickness = 1.dp,
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}

@Composable
private fun MochySettingsRow(
    icon: ImageVector,
    title: String,
    value: String?,
    showChevron: Boolean,
    onClick: (() -> Unit)?,
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .mochyPressScale(pressed && onClick != null)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onClick()
                        },
                    )
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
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

        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MochyTokens.TextPrimary,
            modifier = Modifier.weight(1f),
        )

        if (value != null) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = MochyTokens.TextSecondary,
            )
        }

        if (showChevron) {
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MochyTokens.TextSecondary.copy(alpha = 0.7f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
