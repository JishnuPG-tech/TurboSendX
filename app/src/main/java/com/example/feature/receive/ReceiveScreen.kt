package com.example.feature.receive

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.datastore.TransferMode
import com.example.core.domain.Formatters
import com.example.core.domain.IncomingOffer
import com.example.core.domain.Peer
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.draw.clip
import com.example.core.network.NetworkUtils
import com.example.core.ui.components.SystemRequirementCard
import com.example.core.ui.components.TsBadge
import com.example.core.ui.components.TsBadgeVariant
import com.example.core.ui.components.TsButton
import com.example.core.ui.components.TsButtonKind
import com.example.core.ui.components.TsCard
import com.example.core.ui.components.TsHeader
import com.example.core.ui.components.TsIconTile
import com.example.core.ui.components.TsList
import com.example.core.ui.components.TsRow
import com.example.core.ui.components.TsScreenFrame
import com.example.core.ui.components.TsSectionHeader
import com.example.core.ui.components.TsSkeletonBox
import com.example.core.ui.components.TsSkeletonRow
import com.example.core.ui.theme.LocalTsColors
import com.example.core.ui.theme.LocalTsType
import com.example.core.ui.theme.TsFailedRed

@Composable
fun ReceiveScreen(
    incomingOffer: IncomingOffer?,
    saveFolderLabel: String,
    discoveredPeers: List<Peer> = emptyList(),
    onConnectToSender: (Peer) -> Unit = {},
    transferMode: TransferMode = TransferMode.WIFI_DIRECT_5GHZ,
    isWifiOn: Boolean = true,
    isLocationOn: Boolean = true,
    isHotspotOn: Boolean = true,
    onRefreshConnectivity: () -> Unit = {},
    onQrScanned: (String) -> Unit = {},
    onStartListening: () -> Unit,
    onStopListening: () -> Unit,
    onChangeSaveFolder: (Uri) -> Unit,
    onDecline: () -> Unit,
    onAccept: () -> Unit,
    onBack: () -> Unit
) {
    val c = LocalTsColors.current
    val t = LocalTsType.current
    val context = LocalContext.current

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                onRefreshConnectivity()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Keep screen awake while waiting for incoming files (PRD 5.10)
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onRefreshConnectivity()
        onStartListening()
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            onStopListening()
        }
    }

    BackHandler {
        if (incomingOffer != null) onDecline() else onBack()
    }

    val folderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) onChangeSaveFolder(uri)
    }

    if (incomingOffer == null) {
        // Waiting state
        TsScreenFrame {
            TsHeader(
                title = stringResource(R.string.receive_title),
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
                if (!isWifiOn) {
                    SystemRequirementCard(
                        title = "Wi-Fi Off",
                        description = "Turn on Wi-Fi for Wi-Fi Direct 5G",
                        actionLabel = "Enable Wi-Fi",
                        onAction = {
                            runCatching { context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }
                        },
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                }
                if (!isLocationOn) {
                    SystemRequirementCard(
                        title = "Location Off",
                        description = "Turn on Location for Wi-Fi Direct",
                        actionLabel = "Enable Location",
                        onAction = {
                            runCatching { context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }
                        },
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                }
                if (isHotspotOn) {
                    SystemRequirementCard(
                        title = "Hotspot Active",
                        description = "Disable Hotspot for Wi-Fi Direct 5G",
                        actionLabel = "Disable Hotspot",
                        onAction = {
                            runCatching { context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS)) }
                        },
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                }

                if (isWifiOn && isLocationOn && !isHotspotOn) {
                    var hasCameraPermission by remember {
                        mutableStateOf(
                            androidx.core.content.ContextCompat.checkSelfPermission(
                                context,
                                android.Manifest.permission.CAMERA
                            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                        )
                    }
                    val cameraPermissionLauncher = rememberLauncherForActivityResult(
                        ActivityResultContracts.RequestPermission()
                    ) { granted ->
                        hasCameraPermission = granted
                    }
                    androidx.compose.runtime.LaunchedEffect(Unit) {
                        if (!hasCameraPermission) {
                            cameraPermissionLauncher.launch(android.Manifest.permission.CAMERA)
                        }
                    }

                    if (hasCameraPermission) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = true)
                                .padding(vertical = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            com.example.core.ui.components.QrScannerView(
                                onQrScanned = onQrScanned,
                                modifier = Modifier
                                    .size(300.dp)
                                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(24.dp))
                            )
                        }
                    } else {
                        SystemRequirementCard(
                            title = "Camera Permission",
                            description = "Allow camera to scan sender QR",
                            actionLabel = "Allow Camera",
                            onAction = {
                                cameraPermissionLauncher.launch(android.Manifest.permission.CAMERA)
                            },
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                }

                val activeSenders = discoveredPeers.filter { it.isSending }
                if (activeSenders.isNotEmpty()) {
                    TsSectionHeader(
                        title = "SENDERS NEARBY",
                        hint = "${activeSenders.size} ready"
                    )
                    Spacer(Modifier.height(8.dp))
                    activeSenders.forEach { sender ->
                        TsCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp)
                                .clickable { onConnectToSender(sender) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                                        .background(c.on.copy(alpha = 0.08f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = sender.firstWord.take(1).uppercase(),
                                        style = t.cardTitle,
                                        color = c.on
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = sender.name,
                                        style = t.cardTitle,
                                        color = c.on,
                                        maxLines = 1
                                    )
                                    val filesLabel = if (sender.sendingFileCount == 1) "1 file" else "${sender.sendingFileCount} files"
                                    Text(
                                        text = "Ready to send $filesLabel • Tap to connect",
                                        style = t.caption,
                                        color = c.on2,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }

                Text(
                    text = stringResource(R.string.receive_keep_open),
                    style = t.caption,
                    color = c.on2,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp)
                )
            }
        }
    } else {
        // Incoming offer state
        val sortedBySize = remember(incomingOffer.offerId) {
            incomingOffer.files.sortedByDescending { it.bytes }
        }
        val topTwo = sortedBySize.take(2)
        val remaining = sortedBySize.drop(2)
        val availableBytes = remember(incomingOffer.offerId) { NetworkUtils.getAvailableStorageBytes() }
        val deficitBytes = (incomingOffer.totalBytes - availableBytes).coerceAtLeast(0L)
        val hasEnoughSpace = deficitBytes == 0L

        TsScreenFrame {
            TsHeader(
                title = stringResource(R.string.receive_incoming_title),
                onBack = onDecline
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TsBadge(
                    iconRes = R.drawable.ic_ts_down,
                    iconSize = 34.dp,
                    variant = TsBadgeVariant.Tonal
                )
                Text(
                    text = pluralStringResource(
                        R.plurals.receive_wants_to_send,
                        incomingOffer.files.size,
                        incomingOffer.senderName,
                        incomingOffer.files.size
                    ),
                    style = t.titleIncoming,
                    color = c.on,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(
                        R.string.receive_total_size,
                        Formatters.formatBytes(incomingOffer.totalBytes)
                    ),
                    style = t.caption,
                    color = c.on2,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
                )

                TsList {
                    topTwo.forEachIndexed { idx, file ->
                        TsRow(
                            iconRes = Formatters.iconResForKind(file.kind),
                            title = file.name,
                            subtitle = Formatters.formatBytes(file.bytes),
                            showDivider = idx < topTwo.lastIndex || remaining.isNotEmpty(),
                            riseIndex = idx
                        )
                    }
                    if (remaining.isNotEmpty()) {
                        TsRow(
                            iconRes = R.drawable.ic_ts_file,
                            title = stringResource(R.string.receive_and_more, remaining.size),
                            subtitle = Formatters.formatBytes(remaining.sumOf { it.bytes }),
                            showDivider = false,
                            riseIndex = topTwo.size
                        )
                    }
                }

                TsCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { folderLauncher.launch(null) },
                    testTag = "receive_save_folder_card"
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TsIconTile(iconRes = R.drawable.ic_ts_folder)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.receive_save_to),
                                style = t.cardTitle,
                                color = c.on
                            )
                            Text(
                                text = saveFolderLabel,
                                style = t.caption,
                                color = c.on2
                            )
                        }
                        Text(
                            text = stringResource(R.string.action_change),
                            style = t.caption,
                            color = c.on2
                        )
                    }
                }

                if (!hasEnoughSpace) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = stringResource(
                            R.string.receive_not_enough_space,
                            Formatters.formatBytes(deficitBytes)
                        ),
                        style = t.caption,
                        color = TsFailedRed,
                        textAlign = TextAlign.Center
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
                    text = stringResource(R.string.action_decline),
                    kind = TsButtonKind.Outline,
                    onClick = onDecline,
                    modifier = Modifier.weight(1f),
                    testTag = "receive_decline_button"
                )
                TsButton(
                    text = stringResource(R.string.action_accept),
                    kind = TsButtonKind.Primary,
                    onClick = onAccept,
                    enabled = hasEnoughSpace,
                    modifier = Modifier.weight(1f),
                    testTag = "receive_accept_button"
                )
            }
        }
    }
}
