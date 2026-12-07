package com.example.feature.onboarding

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.core.ui.components.TsBadge
import com.example.core.ui.components.TsBadgeVariant
import com.example.core.ui.components.TsButton
import com.example.core.ui.components.TsButtonKind
import com.example.core.ui.components.TsDots
import com.example.core.ui.components.TsList
import com.example.core.ui.components.TsLogo
import com.example.core.ui.components.TsRow
import com.example.core.ui.components.TsScreenFrame
import com.example.core.ui.components.TsSwitch
import com.example.core.ui.components.TsTextField
import com.example.core.ui.theme.LocalTsColors
import com.example.core.ui.theme.LocalTsType

@Composable
fun WelcomeScreen(
    onGetStarted: () -> Unit
) {
    val c = LocalTsColors.current
    val t = LocalTsType.current

    TsScreenFrame {
        TsDots(activeIndex = 0, total = 3)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(1f, fill = true))
            TsLogo(
                size = 96.dp,
                modifier = Modifier.padding(top = 8.dp, bottom = 14.dp)
            )
            Text(
                text = stringResource(R.string.welcome_title),
                style = t.displayL,
                color = c.on,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.welcome_subtitle),
                style = t.caption,
                color = c.on2,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .widthIn(max = 228.dp)
                    .padding(top = 6.dp, bottom = 24.dp)
            )
            TsList {
                TsRow(
                    iconRes = R.drawable.ic_ts_wifi,
                    title = stringResource(R.string.welcome_feat_1_title),
                    subtitle = stringResource(R.string.welcome_feat_1_sub),
                    showDivider = true
                )
                TsRow(
                    iconRes = R.drawable.ic_ts_lock,
                    title = stringResource(R.string.welcome_feat_2_title),
                    subtitle = stringResource(R.string.welcome_feat_2_sub),
                    showDivider = true
                )
                TsRow(
                    iconRes = R.drawable.ic_ts_send,
                    title = stringResource(R.string.welcome_feat_3_title),
                    subtitle = stringResource(R.string.welcome_feat_3_sub),
                    showDivider = false
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TsButton(
                text = stringResource(R.string.action_get_started),
                kind = TsButtonKind.Primary,
                onClick = onGetStarted,
                modifier = Modifier.weight(1f),
                testTag = "welcome_get_started_button"
            )
        }
    }
}

@Composable
fun NameScreen(
    customName: String,
    deviceModel: String,
    onNameChange: (String) -> Unit,
    onBack: () -> Unit,
    onContinue: () -> Unit
) {
    val c = LocalTsColors.current
    val t = LocalTsType.current

    TsScreenFrame(modifier = Modifier.imePadding()) {
        TsDots(activeIndex = 1, total = 3)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(1f, fill = true))
            TsBadge(
                iconRes = R.drawable.ic_ts_user,
                iconSize = 38.dp,
                variant = TsBadgeVariant.Primary
            )
            Text(
                text = stringResource(R.string.name_title),
                style = t.headline,
                color = c.on,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.name_subtitle),
                style = t.caption,
                color = c.on2,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .widthIn(max = 244.dp)
                    .padding(top = 6.dp)
            )
            Spacer(Modifier.height(18.dp))
            TsTextField(
                value = customName,
                onValueChange = onNameChange,
                placeholder = deviceModel,
                contentDescription = stringResource(R.string.name_input_cd),
                small = false,
                maxLength = 24,
                imeAction = ImeAction.Done,
                onImeAction = onContinue,
                testTag = "onboard_name_input"
            )
            Text(
                text = stringResource(R.string.name_helper, deviceModel),
                style = t.caption,
                color = c.on2,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 10.dp)
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TsButton(
                text = stringResource(R.string.action_back),
                kind = TsButtonKind.Outline,
                onClick = onBack,
                modifier = Modifier.weight(1f),
                testTag = "name_back_button"
            )
            TsButton(
                text = stringResource(R.string.action_continue),
                kind = TsButtonKind.Primary,
                onClick = onContinue,
                modifier = Modifier.weight(1f),
                testTag = "name_continue_button"
            )
        }
    }
}

@Composable
fun PermissionsScreen(
    hasGrantedFolder: Boolean,
    onFolderGranted: (Uri) -> Unit,
    onBack: () -> Unit,
    onFinish: () -> Unit
) {
    val c = LocalTsColors.current
    val t = LocalTsType.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    fun checkNearbyGranted(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.NEARBY_WIFI_DEVICES
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun checkNotifGranted(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    var nearbyGranted by remember { mutableStateOf(checkNearbyGranted()) }
    var notifGranted by remember { mutableStateOf(checkNotifGranted()) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                nearbyGranted = checkNearbyGranted()
                notifGranted = checkNotifGranted()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val nearbyLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        nearbyGranted = granted || checkNearbyGranted()
    }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifGranted = granted || checkNotifGranted()
    }

    val folderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) onFolderGranted(uri)
    }

    fun openAppSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        )
        runCatching { context.startActivity(intent) }
    }

    TsScreenFrame {
        TsDots(activeIndex = 2, total = 3)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 14.dp)
        ) {
            Text(
                text = stringResource(R.string.perm_title),
                style = t.headline,
                color = c.on,
                modifier = Modifier.padding(top = 10.dp, bottom = 6.dp)
            )
            Text(
                text = stringResource(R.string.perm_subtitle),
                style = t.caption,
                color = c.on2,
                modifier = Modifier.padding(bottom = 18.dp)
            )
            TsList {
                TsRow(
                    iconRes = R.drawable.ic_ts_wifi,
                    title = stringResource(R.string.perm_nearby_title),
                    subtitle = stringResource(R.string.perm_nearby_sub),
                    showDivider = true,
                    trailing = {
                        TsSwitch(
                            checked = nearbyGranted,
                            onCheckedChange = {
                                if (nearbyGranted) {
                                    openAppSettings()
                                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    nearbyLauncher.launch(Manifest.permission.NEARBY_WIFI_DEVICES)
                                } else {
                                    nearbyGranted = true
                                }
                            },
                            contentDescription = stringResource(R.string.perm_nearby_title),
                            testTag = "perm_nearby_switch"
                        )
                    }
                )
                TsRow(
                    iconRes = R.drawable.ic_ts_folder,
                    title = stringResource(R.string.perm_files_title),
                    subtitle = stringResource(R.string.perm_files_sub),
                    showDivider = true,
                    trailing = {
                        TsSwitch(
                            checked = hasGrantedFolder,
                            onCheckedChange = {
                                if (hasGrantedFolder) {
                                    openAppSettings()
                                } else {
                                    folderLauncher.launch(null)
                                }
                            },
                            contentDescription = stringResource(R.string.perm_files_title),
                            testTag = "perm_files_switch"
                        )
                    }
                )
                TsRow(
                    iconRes = R.drawable.ic_ts_bell,
                    title = stringResource(R.string.perm_notif_title),
                    subtitle = stringResource(R.string.perm_notif_sub),
                    showDivider = false,
                    trailing = {
                        TsSwitch(
                            checked = notifGranted,
                            onCheckedChange = {
                                if (notifGranted) {
                                    openAppSettings()
                                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    notifGranted = true
                                }
                            },
                            contentDescription = stringResource(R.string.perm_notif_title),
                            testTag = "perm_notif_switch"
                        )
                    }
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TsButton(
                text = stringResource(R.string.action_back),
                kind = TsButtonKind.Outline,
                onClick = onBack,
                modifier = Modifier.weight(1f),
                testTag = "perm_back_button"
            )
            TsButton(
                text = stringResource(R.string.action_get_started),
                kind = TsButtonKind.Primary,
                onClick = onFinish,
                modifier = Modifier.weight(1f),
                testTag = "perm_finish_button"
            )
        }
    }
}
