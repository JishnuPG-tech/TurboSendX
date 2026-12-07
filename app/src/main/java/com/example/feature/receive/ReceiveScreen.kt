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
import androidx.compose.foundation.layout.width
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
import com.example.core.network.QrConnectState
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
    qrState: QrConnectState = QrConnectState.Idle,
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
                if (isWifiOn) {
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
                when (val s = qrState) {
                    is QrConnectState.JoiningWifi -> Text(
                        text = "Joining ${s.ssid}… tap Connect if Android asks.",
                        style = t.caption, color = c.on2, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                    QrConnectState.SayingHello -> Text(
                        text = "Connected. Contacting sender…",
                        style = t.caption, color = c.on2, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                    is QrConnectState.WaitingForOffer -> Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(androidx.compose.ui.graphics.Color(0xFF34C759)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "✓",
                                style = t.caption,
                                color = androidx.compose.ui.graphics.Color.White
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Connected to ${s.senderName}",
                            style = t.cardTitle,
                            color = androidx.compose.ui.graphics.Color(0xFF34C759)
                        )
                    }
                    is QrConnectState.Failed -> Text(
                        text = s.reason,
                        style = t.caption, color = com.example.core.ui.theme.TsFailedRed, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                    QrConnectState.Idle -> Unit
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
