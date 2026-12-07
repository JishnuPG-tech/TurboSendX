package com.example.feature.send

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.LaunchedEffect
import com.example.core.network.DirectLinkState
import com.example.core.network.WifiDirectPermissions
import com.example.core.ui.theme.TsFailedRed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.PickTab
import com.example.PickUiState
import com.example.R
import com.example.core.data.PeerOfferStatus
import com.example.core.datastore.TransferMode
import com.example.core.domain.Formatters
import com.example.core.domain.Peer
import com.example.core.ui.components.QrCodeView
import com.example.core.ui.components.SystemRequirementCard
import com.example.core.ui.components.TsButton
import com.example.core.ui.components.TsButtonKind
import com.example.core.ui.components.TsCard
import com.example.core.ui.components.TsIconTile
import com.example.core.ui.components.TsBasket
import com.example.core.ui.components.TsCard
import com.example.core.ui.components.TsChips
import com.example.core.ui.components.TsHeader
import com.example.core.ui.components.TsIcon
import com.example.core.ui.components.TsIconTile
import com.example.core.ui.components.TsList
import com.example.core.ui.components.TsPickCell
import com.example.core.ui.components.TsRow
import com.example.core.ui.components.TsScreenFrame
import com.example.core.ui.components.TsSectionHeader
import com.example.core.ui.components.TsSkeletonRow
import com.example.core.ui.theme.LocalTsColors
import com.example.core.ui.theme.LocalTsType
import com.example.feature.home.peerSubtitle

@Composable
fun PickScreen(
    state: PickUiState,
    targetPeer: Peer?,
    onSelectTab: (PickTab) -> Unit,
    onToggleItem: (String) -> Unit,
    onAddSystemFiles: (List<Uri>) -> Unit,
    onAddSystemMedia: (List<Uri>) -> Unit,
    onAddFolder: (Uri) -> Unit,
    onBack: () -> Unit,
    onAction: () -> Unit
) {
    val haptic = LocalHapticFeedback.current

    val filesLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) onAddSystemFiles(uris)
    }

    val mediaLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) onAddSystemMedia(uris)
    }

    val folderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) onAddFolder(uri)
    }

    val title = if (targetPeer != null) {
        stringResource(R.string.pick_title_for_device, targetPeer.name)
    } else {
        stringResource(R.string.pick_title_default)
    }
    val actionLabel = when {
        state.forWebShare -> stringResource(R.string.action_share)
        targetPeer != null -> stringResource(R.string.action_send_to, targetPeer.firstWord)
        else -> stringResource(R.string.action_send)
    }
    val tabLabels = listOf(
        stringResource(R.string.pick_tab_files),
        stringResource(R.string.pick_tab_media),
        stringResource(R.string.pick_tab_apps),
        stringResource(R.string.pick_tab_folders)
    )

    TsScreenFrame {
        TsHeader(title = title, onBack = onBack)

        val c = com.example.core.ui.theme.LocalTsColors.current
        val t = com.example.core.ui.theme.LocalTsType.current
        var showAppsDialog by remember { mutableStateOf(false) }
        val selectionTiles = listOf(
            Triple("File", R.drawable.ic_ts_file) { filesLauncher.launch(arrayOf("*/*")) },
            Triple("Media", R.drawable.ic_ts_img) {
                mediaLauncher.launch(
                    androidx.activity.result.PickVisualMediaRequest(
                        ActivityResultContracts.PickVisualMedia.ImageAndVideo
                    )
                )
            },
            Triple("Folder", R.drawable.ic_ts_folder) { folderLauncher.launch(null) },
            Triple("App", R.drawable.ic_ts_app) {
                onSelectTab(PickTab.Apps)
                showAppsDialog = true
            }
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            selectionTiles.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowItems.forEach { (label, iconRes, action) ->
                        val tileShape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(tileShape)
                                .background(c.s1)
                                .clickable(onClick = action)
                                .padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            TsIcon(resId = iconRes, contentDescription = label, size = 20.dp, tint = c.on)
                            Text(text = label, style = t.caption, color = c.on, maxLines = 1)
                        }
                    }
                }
            }
        }

        val selectedItems = remember(state.selectedUris, state.fileItems, state.mediaItems, state.appItems, state.folderItems) {
            val all = state.fileItems + state.mediaItems + state.appItems + state.folderItems
            val byUri = all.associateBy { it.uri }
            state.selectedUris.map { uri ->
                byUri[uri] ?: com.example.core.domain.SharedItem(
                    uri = uri,
                    name = uri.substringAfterLast('/').substringAfterLast(':').ifBlank { "Selected item" },
                    bytes = 0L,
                    kind = com.example.core.domain.ItemKind.File,
                    mime = "application/octet-stream"
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (selectedItems.isNotEmpty()) {
                Text(
                    text = "Files to send",
                    style = t.section,
                    color = c.on2,
                    modifier = Modifier.padding(bottom = 2.dp)
                )
                selectedItems.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                            .background(c.s1)
                            .clickable { onToggleItem(item.uri) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TsIcon(
                            resId = Formatters.iconResForKind(item.kind),
                            contentDescription = item.name,
                            size = 20.dp,
                            tint = c.pri
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = item.name, style = t.rowTitle, color = c.on, maxLines = 1)
                            if (item.bytes > 0L) {
                                Text(text = Formatters.formatBytes(item.bytes), style = t.rowSub, color = c.on2)
                            }
                        }
                        Text(
                            text = "✕",
                            style = t.caption,
                            color = c.on2,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                    }
                }
            }
        }

        TsBasket(
            selectedCount = state.selectedUris.size,
            actionLabel = actionLabel,
            onAction = onAction,
            modifier = Modifier.navigationBarsPadding()
        )

        if (showAppsDialog) {
            val ctx = LocalContext.current
            var appQuery by remember { mutableStateOf("") }
            val allItems = state.appItems
            val filteredApps = remember(allItems, appQuery) {
                allItems.filter { app ->
                    appQuery.isBlank() || app.name.contains(appQuery, ignoreCase = true)
                }
            }
            androidx.compose.ui.window.Dialog(
                onDismissRequest = { showAppsDialog = false },
                properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
            ) {
                androidx.compose.material3.Surface(
                    color = c.bg,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding()
                    ) {
                        TsHeader(
                            title = "Apps (APK)",
                            onBack = { showAppsDialog = false }
                        )
                        com.example.core.ui.components.TsTextField(
                            value = appQuery,
                            onValueChange = { appQuery = it },
                            placeholder = "Search apps...",
                            contentDescription = "Search apps",
                            small = true,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
                        )
                        Text(
                            text = "${filteredApps.size} Apps",
                            style = t.caption,
                            color = c.on2,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 18.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            filteredApps.forEach { item ->
                                val selected = item.uri in state.selectedUris
                                val iconBitmap = remember(item.uri) {
                                    runCatching {
                                        val pm = ctx.packageManager
                                        val apkPath = item.uri.removePrefix("file://")
                                        val drawable = if (item.uri.startsWith("app://")) {
                                            pm.getApplicationIcon(item.uri.removePrefix("app://"))
                                        } else {
                                            val info = pm.getPackageArchiveInfo(apkPath, 0)?.applicationInfo?.apply {
                                                sourceDir = apkPath
                                                publicSourceDir = apkPath
                                            }
                                            info?.loadIcon(pm) ?: pm.getInstalledApplications(0)
                                                .firstOrNull { it.sourceDir == apkPath || it.loadLabel(pm).toString() == item.name }
                                                ?.loadIcon(pm)
                                        }
                                        if (drawable == null) return@runCatching null
                                        val w = if (drawable.intrinsicWidth > 0) drawable.intrinsicWidth else 96
                                        val h = if (drawable.intrinsicHeight > 0) drawable.intrinsicHeight else 96
                                        val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
                                        val canvas = android.graphics.Canvas(bmp)
                                        drawable.setBounds(0, 0, canvas.width, canvas.height)
                                        drawable.draw(canvas)
                                        bmp.asImageBitmap()
                                    }.getOrNull()
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                                        .background(if (selected) c.glow else c.s1)
                                        .clickable { onToggleItem(item.uri) }
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    if (iconBitmap != null) {
                                        androidx.compose.foundation.Image(
                                            bitmap = iconBitmap,
                                            contentDescription = item.name,
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                                        )
                                    } else {
                                        TsIcon(resId = R.drawable.ic_ts_app, contentDescription = item.name, size = 32.dp, tint = c.on)
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(text = item.name, style = t.rowTitle, color = c.on, maxLines = 1)
                                        Text(text = Formatters.formatBytes(item.bytes), style = t.rowSub, color = c.on2)
                                    }
                                    if (selected) {
                                        TsIcon(resId = R.drawable.ic_ts_check, contentDescription = "Selected", size = 20.dp, tint = c.pri)
                                    }
                                }
                            }
                        }
                        TsBasket(
                            selectedCount = state.selectedUris.size,
                            actionLabel = actionLabel,
                            onAction = {
                                showAppsDialog = false
                                onAction()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ScanScreen(
    selectedCount: Int,
    peers: List<Peer>,
    isWifiAvailable: Boolean,
    timedOutEmpty: Boolean,
    offerStatuses: Map<String, PeerOfferStatus>,
    transferMode: TransferMode = TransferMode.WIFI_DIRECT_5GHZ,
    isWifiOn: Boolean = true,
    isLocationOn: Boolean = true,
    isHotspotOn: Boolean = true,
    qrPayload: String? = null,
    hostState: DirectLinkState = DirectLinkState.Idle,
    onStartHosting: () -> Unit = {},
    onRefreshConnectivity: () -> Unit = {},
    onStartDiscovery: () -> Unit,
    onStopDiscovery: () -> Unit,
    onPeerSelected: (Peer) -> Unit,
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

    DisposableEffect(Unit) {
        onRefreshConnectivity()
        onStartDiscovery()
        onDispose { onStopDiscovery() }
    }

    val permLauncher = rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        if (WifiDirectPermissions.hasAll(context)) onStartHosting()
    }
    LaunchedEffect(Unit) {
        if (WifiDirectPermissions.hasAll(context)) onStartHosting()
        else permLauncher.launch(WifiDirectPermissions.required())
    }

    TsScreenFrame {
        TsHeader(
            title = stringResource(R.string.scan_title),
            onBack = onBack
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 8.dp)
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
            if (!isLocationOn && Build.VERSION.SDK_INT < 33) {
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
                    title = "Hotspot may be on",
                    description = "If the QR doesn't appear, turn Hotspot off and retry",
                    actionLabel = "Open settings",
                    onAction = {
                        runCatching { context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS)) }
                    },
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            }
            if (isWifiOn) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        !qrPayload.isNullOrBlank() -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            TsCard {
                                QrCodeView(
                                    content = qrPayload,
                                    modifier = Modifier.size(240.dp)
                                )
                            }
                            Text(
                                text = "On the other phone: Receive → scan this code → tap Connect when Android asks.",
                                style = t.caption,
                                color = c.on2,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(top = 12.dp)
                            )
                        }

                        hostState is DirectLinkState.Error -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = hostState.message,
                                style = t.caption,
                                color = TsFailedRed,
                                textAlign = TextAlign.Center
                            )
                            TsButton(
                                text = "Retry",
                                kind = TsButtonKind.Outline,
                                onClick = onStartHosting,
                                modifier = Modifier.padding(top = 10.dp)
                            )
                        }

                        else -> Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text(
                                text = (hostState as? DirectLinkState.Starting)?.step ?: "Starting Wi-Fi Direct…",
                                style = t.caption,
                                color = c.on2
                            )
                        }
                    }
                }
            }

            val hint = when {
                !isWifiAvailable -> null
                peers.isNotEmpty() -> stringResource(R.string.hint_tap_one_to_send)
                timedOutEmpty -> stringResource(R.string.hint_no_one_yet)
                else -> stringResource(R.string.hint_looking_quietly)
            }
        }
        TsCard(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 18.dp, end = 18.dp, bottom = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TsIconTile(iconRes = R.drawable.ic_ts_file)
                Column(modifier = Modifier.weight(1f)) {
                    val safeCount = selectedCount.coerceAtLeast(1)
                    Text(
                        text = pluralStringResource(R.plurals.scan_files_ready, safeCount, safeCount),
                        style = t.cardTitleStrong,
                        color = c.on
                    )
                    Text(
                        text = stringResource(R.string.scan_choose_who),
                        style = t.caption,
                        color = c.on2
                    )
                }
            }
        }
    }
}
