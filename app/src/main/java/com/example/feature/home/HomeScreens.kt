package com.example.feature.home

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.core.domain.Formatters
import com.example.core.domain.Peer
import com.example.core.ui.components.TsBadge
import com.example.core.ui.components.TsBadgeVariant
import com.example.core.ui.components.TsBottomBar
import com.example.core.ui.components.TsBottomTab
import com.example.core.ui.components.TsButton
import com.example.core.ui.components.TsButtonKind
import com.example.core.ui.components.TsHeader
import com.example.core.ui.components.TsHomeTile
import com.example.core.ui.components.TsIcon
import com.example.core.ui.components.TsIconTile
import com.example.core.ui.components.TsList
import com.example.core.ui.components.TsPill
import com.example.core.ui.components.TsPillKind
import com.example.core.ui.components.TsRow
import com.example.core.ui.components.TsScreenFrame
import com.example.core.ui.components.TsSectionHeader
import com.example.core.ui.components.TsSkeletonRow
import com.example.core.ui.theme.LocalTsColors
import com.example.core.ui.theme.LocalTsType

@Composable
fun peerSubtitle(peer: Peer): String = when {
    peer.type == com.example.core.domain.DeviceType.Pc -> stringResource(R.string.peer_pc_lan)
    peer.fastLink -> stringResource(R.string.peer_android_fast)
    else -> stringResource(R.string.peer_android_lan)
}

@Composable
fun HomeScreen(
    displayName: String,
    peers: List<Peer>,
    isWifiAvailable: Boolean,
    transferMode: com.example.core.datastore.TransferMode = com.example.core.datastore.TransferMode.HOTSPOT_5GHZ,
    timedOutEmpty: Boolean,
    onStartDiscovery: () -> Unit,
    onStopDiscovery: () -> Unit,
    onRefreshWifi: () -> Unit,
    onSendClick: () -> Unit,
    onReceiveClick: () -> Unit,
    onPeerClick: (Peer) -> Unit,
    onWebShareClick: () -> Unit,
    onSelectTab: (TsBottomTab) -> Unit
) {
    val c = LocalTsColors.current
    val t = LocalTsType.current
    val context = LocalContext.current

    fun checkNearbyPerm(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.NEARBY_WIFI_DEVICES
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }

    var nearbyPermGranted by remember { mutableStateOf(checkNearbyPerm()) }
    val nearbyLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        nearbyPermGranted = granted || checkNearbyPerm()
        if (nearbyPermGranted) onStartDiscovery()
    }

    DisposableEffect(Unit) {
        onRefreshWifi()
        onStartDiscovery()
        onDispose { onStopDiscovery() }
    }

    TsScreenFrame {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 8.dp)
        ) {
            Text(
                text = stringResource(R.string.home_greeting, displayName),
                style = t.greeting,
                color = c.on,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = stringResource(R.string.home_subtitle),
                style = t.caption,
                color = c.on2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 14.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 18.dp)
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TsHomeTile(
                    title = stringResource(R.string.home_send_title),
                    subtitle = stringResource(R.string.home_send_sub),
                    iconRes = R.drawable.ic_ts_send,
                    primary = true,
                    onClick = onSendClick,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    testTag = "home_send_tile"
                )
                TsHomeTile(
                    title = stringResource(R.string.home_receive_title),
                    subtitle = stringResource(R.string.home_receive_sub),
                    iconRes = R.drawable.ic_ts_down,
                    primary = false,
                    onClick = onReceiveClick,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    testTag = "home_receive_tile"
                )
            }

            TsSectionHeader(
                title = stringResource(R.string.section_share_link),
                modifier = Modifier.padding(top = 6.dp)
            )
            val webShape = RoundedCornerShape(16.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_web_share_row")
                    .clip(webShape)
                    .background(c.s1)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                        onClick = onWebShareClick
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TsIconTile(iconRes = R.drawable.ic_ts_globe)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.home_browser_title),
                        style = t.rowTitle,
                        color = c.on,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.home_browser_sub),
                        style = t.rowSub,
                        color = c.on2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TsIcon(
                    resId = R.drawable.ic_ts_chev,
                    contentDescription = null,
                    size = 18.dp,
                    tint = c.on2
                )
            }
        }

        TsBottomBar(
            selectedTab = TsBottomTab.Home,
            onSelect = onSelectTab
        )
    }
}

@Composable
fun ConnectedScreen(
    peer: Peer,
    onBack: () -> Unit,
    onDisconnect: () -> Unit,
    onSelectFiles: () -> Unit
) {
    val c = LocalTsColors.current
    val t = LocalTsType.current

    TsScreenFrame {
        TsHeader(
            title = stringResource(R.string.connected_title),
            onBack = onBack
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
                iconRes = Formatters.iconResForDevice(peer.type),
                iconSize = 38.dp,
                variant = TsBadgeVariant.Connected
            )
            Text(
                text = peer.name,
                style = t.titleDevice,
                color = c.on,
                textAlign = TextAlign.Center
            )
            Text(
                text = peerSubtitle(peer),
                style = t.caption,
                color = c.on2,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
            )
            TsPill(
                text = stringResource(R.string.pill_connected),
                kind = TsPillKind.Green
            )
            Text(
                text = stringResource(R.string.connected_caption),
                style = t.caption,
                color = c.on2,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .widthIn(max = 244.dp)
                    .padding(top = 22.dp)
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
                text = stringResource(R.string.action_disconnect),
                kind = TsButtonKind.Outline,
                onClick = onDisconnect,
                modifier = Modifier.weight(1f),
                testTag = "connected_disconnect_button"
            )
            TsButton(
                text = stringResource(R.string.action_select_files),
                kind = TsButtonKind.Primary,
                onClick = onSelectFiles,
                modifier = Modifier.weight(1f),
                testTag = "connected_select_files_button"
            )
        }
    }
}
