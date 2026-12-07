package com.example.core.ui.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.datastore.TransferMode
import com.example.core.ui.theme.LocalTsColors
import com.example.core.ui.theme.LocalTsType

@Composable
fun PreflightScreen(
    mode: TransferMode,
    role: PreflightRole,
    onPreflightSatisfied: () -> Unit,
    onBack: () -> Unit
) {
    val c = LocalTsColors.current
    val t = LocalTsType.current
    val context = LocalContext.current
    val status = rememberLinkPreflightState(mode, role)

    LaunchedEffect(status.isAllSatisfied) {
        if (status.isAllSatisfied) {
            onPreflightSatisfied()
        }
    }

    val nearbyLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    val openAppSettings = {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        )
        runCatching { context.startActivity(intent) }
    }

    TsScreenFrame {
        TsHeader(
            title = "Before you begin",
            onBack = onBack
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 14.dp)
        ) {
            Text(
                text = if (role == PreflightRole.Send) {
                    "Wi-Fi Direct needs a few device settings before you choose files. We will continue automatically when they are ready."
                } else {
                    "Wi-Fi Direct needs a few device settings before the camera can scan the sender QR. We will continue automatically when they are ready."
                },
                style = t.caption,
                color = c.on2,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            val readyCount = listOf(status.isWifiOn, status.isLocationOn, status.hasPermissions).count { it }
            TsSectionHeader(
                title = "Connection requirements",
                hint = "$readyCount/3 ready"
            )

            TsList {
                TsRow(
                    iconRes = R.drawable.ic_ts_wifi,
                    title = "Wi-Fi",
                    subtitle = "Connect directly to the nearby device.",
                    showDivider = true,
                    trailing = {
                        if (status.isWifiOn) {
                            TsPill(text = "Ready", kind = TsPillKind.Green)
                        } else {
                            TsButton(
                                text = "Enable",
                                kind = TsButtonKind.Tonal,
                                compact = true,
                                onClick = { launchWifiSettings(context) }
                            )
                        }
                    }
                )

                TsRow(
                    iconRes = R.drawable.ic_ts_wifi,
                    title = "Location services",
                    subtitle = "Required by this device for Wi-Fi Direct discovery.",
                    showDivider = true,
                    trailing = {
                        if (status.isLocationOn) {
                            TsPill(text = "Ready", kind = TsPillKind.Green)
                        } else {
                            TsButton(
                                text = "Enable",
                                kind = TsButtonKind.Tonal,
                                compact = true,
                                onClick = { launchLocationSettings(context) }
                            )
                        }
                    }
                )

                val hasNearbyPerm = !status.missingPermissions.contains(Manifest.permission.NEARBY_WIFI_DEVICES) &&
                    !status.missingPermissions.contains(Manifest.permission.ACCESS_FINE_LOCATION)
                TsRow(
                    iconRes = R.drawable.ic_ts_wifi,
                    title = "Nearby devices permission",
                    subtitle = "Allow TurboSend to discover and connect to nearby devices.",
                    showDivider = role == PreflightRole.Receive,
                    trailing = {
                        if (hasNearbyPerm) {
                            TsPill(text = "Ready", kind = TsPillKind.Green)
                        } else {
                            TsButton(
                                text = "Allow",
                                kind = TsButtonKind.Primary,
                                compact = true,
                                onClick = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        nearbyLauncher.launch(Manifest.permission.NEARBY_WIFI_DEVICES)
                                    } else {
                                        nearbyLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                                    }
                                }
                            )
                        }
                    }
                )

                if (role == PreflightRole.Receive) {
                    val hasCamPerm = !status.missingPermissions.contains(Manifest.permission.CAMERA)
                    TsRow(
                        iconRes = R.drawable.ic_ts_file,
                        title = "Camera",
                        subtitle = "Needed to scan the sender's QR code.",
                        showDivider = false,
                        trailing = {
                            if (hasCamPerm) {
                                TsPill(text = "Ready", kind = TsPillKind.Green)
                            } else {
                                TsButton(
                                    text = "Allow",
                                    kind = TsButtonKind.Primary,
                                    compact = true,
                                    onClick = { cameraLauncher.launch(Manifest.permission.CAMERA) }
                                )
                            }
                        }
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            TsCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Your files stay on the local network",
                            style = t.cardTitle,
                            color = c.on
                        )
                        Text(
                            text = "TurboSend uses a direct local connection for this flow.",
                            style = t.caption,
                            color = c.on2
                        )
                    }
                }
            }

            Text(
                text = "Enable the missing requirements above. This screen will advance automatically when setup is complete.",
                style = t.caption,
                color = c.on2,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 16.dp)
        ) {
            TsButton(
                text = "Cancel and return home",
                kind = TsButtonKind.Outline,
                onClick = onBack,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
