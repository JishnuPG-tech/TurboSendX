package com.example.feature.settings

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.core.ui.components.TsButton
import com.example.core.ui.components.TsButtonKind
import com.example.core.ui.components.TsIcon
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import android.content.Intent
import android.os.Build
import android.provider.Settings
import com.example.core.datastore.TransferMode
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.core.datastore.UserSettings
import com.example.core.ui.components.TsBottomBar
import com.example.core.ui.components.TsBottomTab
import com.example.core.ui.components.TsCard
import com.example.core.ui.components.TsHeader
import com.example.core.ui.components.TsList
import com.example.core.ui.components.TsRow
import com.example.core.ui.components.TsScreenFrame
import com.example.core.ui.components.TsSectionHeader
import com.example.core.ui.components.TsSegmented
import com.example.core.ui.components.TsSwitch
import com.example.core.ui.components.TsTextField
import com.example.core.ui.theme.LocalTsColors
import com.example.core.ui.theme.LocalTsType
import com.example.core.ui.theme.ThemeMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: UserSettings,
    onNameChange: (String) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onTransferModeChange: (TransferMode) -> Unit,
    onFastLinkChange: (Boolean) -> Unit,
    onAskBeforeAcceptChange: (Boolean) -> Unit,
    onSaveFolderSelected: (Uri) -> Unit,
    onOpenLicenses: () -> Unit,
    onSelectTab: (TsBottomTab) -> Unit,
    onSystemBack: () -> Unit
) {
    val c = LocalTsColors.current
    val t = LocalTsType.current
    var showNameDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showVersionDialog by remember { mutableStateOf(false) }
    var showAboutAppSheet by remember { mutableStateOf(false) }

    BackHandler { onSystemBack() }

    val folderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) onSaveFolderSelected(uri)
    }

    val themeLabels = listOf(
        stringResource(R.string.theme_system),
        stringResource(R.string.theme_light),
        stringResource(R.string.theme_dark),
        stringResource(R.string.theme_oled)
    )

    TsScreenFrame {
        TsHeader(title = stringResource(R.string.settings_title))

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 14.dp)
        ) {
            TsSectionHeader(title = "PROFILE")
            TsList(modifier = Modifier.padding(bottom = 14.dp)) {
                TsRow(
                    iconRes = R.drawable.ic_ts_user,
                    title = "Username",
                    showDivider = false,
                    onClick = { showNameDialog = true },
                    trailing = {
                        Row(
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(text = settings.displayName, style = t.caption, color = c.on2)
                            TsIcon(resId = R.drawable.ic_ts_chev, contentDescription = null, size = 16.dp, tint = c.on2)
                        }
                    }
                )
            }

            TsSectionHeader(title = "PREFERENCES")
            TsList(modifier = Modifier.padding(bottom = 14.dp)) {
                TsRow(
                    iconRes = R.drawable.ic_ts_globe,
                    title = "Language",
                    showDivider = true,
                    onClick = { showLanguageDialog = true },
                    trailing = {
                        Row(
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(text = "English", style = t.caption, color = c.on2)
                            TsIcon(resId = R.drawable.ic_ts_chev, contentDescription = null, size = 16.dp, tint = c.on2)
                        }
                    }
                )
                TsRow(
                    iconRes = R.drawable.ic_ts_theme,
                    title = "Theme",
                    showDivider = true,
                    onClick = { showThemeDialog = true },
                    trailing = {
                        Row(
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(text = settings.themeMode.name, style = t.caption, color = c.on2)
                            TsIcon(resId = R.drawable.ic_ts_chev, contentDescription = null, size = 16.dp, tint = c.on2)
                        }
                    }
                )
                TsRow(
                    iconRes = R.drawable.ic_ts_folder,
                    title = "Save Folder",
                    showDivider = false,
                    onClick = { folderLauncher.launch(null) },
                    testTag = "settings_save_folder_row",
                    trailing = {
                        Row(
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(text = settings.saveFolderLabel, style = t.caption, color = c.on2)
                            TsIcon(resId = R.drawable.ic_ts_chev, contentDescription = null, size = 16.dp, tint = c.on2)
                        }
                    }
                )
            }

            TsSectionHeader(title = "ABOUT")
            TsList {
                TsRow(
                    iconRes = R.drawable.ic_ts_app,
                    title = "About app",
                    showDivider = true,
                    onClick = { showAboutAppSheet = true },
                    trailing = {
                        TsIcon(resId = R.drawable.ic_ts_chev, contentDescription = null, size = 16.dp, tint = c.on2)
                    }
                )
                TsRow(
                    iconRes = R.drawable.ic_ts_lock,
                    title = "Privacy Policy",
                    showDivider = true,
                    onClick = { showPrivacyDialog = true },
                    trailing = {
                        TsIcon(resId = R.drawable.ic_ts_chev, contentDescription = null, size = 16.dp, tint = c.on2)
                    }
                )
                TsRow(
                    iconRes = R.drawable.ic_ts_check,
                    title = "App Version",
                    showDivider = false,
                    onClick = { showVersionDialog = true },
                    trailing = {
                        Text(text = "v${BuildConfig.VERSION_NAME}", style = t.caption, color = c.on2)
                    }
                )
            }
        }

        TsBottomBar(
            selectedTab = TsBottomTab.Settings,
            onSelect = onSelectTab
        )

        if (showNameDialog) {
            var draftName by remember(settings.customName) { mutableStateOf(settings.customName) }
            AlertDialog(
                onDismissRequest = { showNameDialog = false },
                containerColor = c.s1,
                title = { Text("Device Name", style = t.appBar, color = c.on) },
                text = {
                    TsTextField(
                        value = draftName,
                        onValueChange = { draftName = it },
                        placeholder = settings.deviceModel,
                        contentDescription = "Device Name",
                        small = true,
                        maxLength = 24
                    )
                },
                confirmButton = {
                    TsButton(
                        text = "Save",
                        kind = TsButtonKind.Primary,
                        onClick = {
                            onNameChange(draftName)
                            showNameDialog = false
                        }
                    )
                },
                dismissButton = {
                    TsButton(
                        text = "Cancel",
                        kind = TsButtonKind.Tonal,
                        onClick = { showNameDialog = false }
                    )
                }
            )
        }

        if (showThemeDialog) {
            AlertDialog(
                onDismissRequest = { showThemeDialog = false },
                containerColor = c.s1,
                title = { Text("Theme", style = t.appBar, color = c.on) },
                text = {
                    TsList {
                        ThemeMode.entries.forEachIndexed { idx, mode ->
                            TsRow(
                                iconRes = R.drawable.ic_ts_theme,
                                title = mode.name,
                                showDivider = idx < ThemeMode.entries.lastIndex,
                                onClick = {
                                    onThemeModeChange(mode)
                                    showThemeDialog = false
                                },
                                trailing = if (settings.themeMode == mode) {
                                    { TsIcon(resId = R.drawable.ic_ts_check, contentDescription = null, size = 18.dp, tint = c.pri) }
                                } else null
                            )
                        }
                    }
                },
                confirmButton = {}
            )
        }

        if (showLanguageDialog) {
            AlertDialog(
                onDismissRequest = { showLanguageDialog = false },
                containerColor = c.s1,
                title = { Text("Language", style = t.appBar, color = c.on) },
                text = {
                    TsList {
                        TsRow(
                            iconRes = R.drawable.ic_ts_globe,
                            title = "English",
                            showDivider = false,
                            onClick = { showLanguageDialog = false },
                            trailing = {
                                TsIcon(resId = R.drawable.ic_ts_check, contentDescription = null, size = 18.dp, tint = c.pri)
                            }
                        )
                    }
                },
                confirmButton = {}
            )
        }

        if (showPrivacyDialog) {
            AlertDialog(
                onDismissRequest = { showPrivacyDialog = false },
                containerColor = c.s1,
                title = { Text("Privacy Policy", style = t.appBar, color = c.on) },
                text = {
                    Text(
                        text = "TurboSend transfers files strictly over your local Wi-Fi network. No accounts, no cloud servers, no analytics, and no trackers.",
                        style = t.body,
                        color = c.on2
                    )
                },
                confirmButton = {
                    TsButton(
                        text = "Close",
                        kind = TsButtonKind.Primary,
                        onClick = { showPrivacyDialog = false }
                    )
                }
            )
        }

        if (showVersionDialog) {
            AlertDialog(
                onDismissRequest = { showVersionDialog = false },
                containerColor = c.s1,
                title = { Text("TurboSend", style = t.appBar, color = c.on) },
                text = {
                    Text(
                        text = "Version ${BuildConfig.VERSION_NAME}\nRust QUIC + BLAKE3 local transfer engine.",
                        style = t.body,
                        color = c.on2
                    )
                },
                confirmButton = {
                    TsButton(
                        text = "OK",
                        kind = TsButtonKind.Primary,
                        onClick = { showVersionDialog = false }
                    )
                }
            )
        }

        if (showAboutAppSheet) {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            ModalBottomSheet(
                onDismissRequest = { showAboutAppSheet = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = c.s1
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    com.example.core.ui.components.TsLogo(size = 64.dp)
                    Text(text = "About app", style = t.headline, color = c.on)
                    Text(text = "TurboSend | ${BuildConfig.VERSION_NAME}", style = t.caption, color = c.on2)
                    TsCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "TurboSend is a fast, private local file transfer app powered by Rust QUIC & BLAKE3.",
                            style = t.body,
                            color = c.on
                        )
                    }
                    TsSectionHeader(title = "Actions")
                    TsList {
                        TsRow(
                            iconRes = R.drawable.ic_ts_link,
                            title = "TurboSend GitHub",
                            subtitle = "github.com/JishnuPG-tech/TurboSend",
                            showDivider = false,
                            onClick = {
                                runCatching {
                                    ctx.startActivity(
                                        android.content.Intent(
                                            android.content.Intent.ACTION_VIEW,
                                            android.net.Uri.parse("https://github.com/JishnuPG-tech/TurboSend")
                                        )
                                    )
                                }
                            },
                            trailing = {
                                TsIcon(resId = R.drawable.ic_ts_chev, contentDescription = null, size = 16.dp, tint = c.on2)
                            }
                        )
                    }
                    TsSectionHeader(title = "Developer")
                    TsList {
                        TsRow(
                            iconRes = R.drawable.ic_ts_user,
                            title = "Jishnu P G",
                            subtitle = "@JishnuPG-tech · jishnupg2005@gmail.com",
                            showDivider = false,
                            onClick = {
                                runCatching {
                                    ctx.startActivity(
                                        android.content.Intent(
                                            android.content.Intent.ACTION_SENDTO,
                                            android.net.Uri.parse("mailto:jishnupg2005@gmail.com")
                                        )
                                    )
                                }
                            },
                            trailing = {
                                TsIcon(resId = R.drawable.ic_ts_chev, contentDescription = null, size = 16.dp, tint = c.on2)
                            }
                        )
                    }
                    TsSectionHeader(title = "License")
                    TsList {
                        TsRow(
                            iconRes = R.drawable.ic_ts_check,
                            title = "Apache-2.0 License",
                            subtitle = "Open-source local file transfer",
                            showDivider = false
                        )
                    }
                    TsButton(
                        text = "Done",
                        kind = TsButtonKind.Tonal,
                        onClick = { showAboutAppSheet = false },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 16.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun LicensesScreen(
    onBack: () -> Unit
) {
    val licenses = listOf(
        "Space Grotesk" to "SIL Open Font License 1.1",
        "Inter" to "SIL Open Font License 1.1",
        "AndroidX & Jetpack Compose" to "Apache License 2.0",
        "AndroidX Room & DataStore" to "Apache License 2.0",
        "Kotlin & Kotlinx Coroutines" to "Apache License 2.0",
        "OkHttp" to "Apache License 2.0",
        "ZXing Core" to "Apache License 2.0"
    )

    TsScreenFrame {
        TsHeader(
            title = stringResource(R.string.settings_licenses),
            onBack = onBack
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 14.dp)
        ) {
            TsList {
                licenses.forEachIndexed { idx, (name, license) ->
                    TsRow(
                        iconRes = R.drawable.ic_ts_link,
                        title = name,
                        subtitle = license,
                        showDivider = idx < licenses.lastIndex
                    )
                }
            }
        }
    }
}
