package com.example

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.core.ui.components.TsBottomTab
import com.example.core.ui.theme.LocalReducedMotion
import com.example.core.ui.theme.LocalTsColors
import com.example.core.ui.theme.TsEasing
import com.example.core.ui.theme.TurboSendTheme
import com.example.feature.history.HistoryScreen
import com.example.feature.home.ConnectedScreen
import com.example.feature.home.HomeScreen
import com.example.feature.onboarding.NameScreen
import com.example.feature.onboarding.PermissionsScreen
import com.example.feature.onboarding.WelcomeScreen
import com.example.feature.receive.ReceiveScreen
import com.example.feature.send.PickScreen
import com.example.feature.send.ScanScreen
import com.example.feature.settings.LicensesScreen
import com.example.feature.settings.SettingsScreen
import com.example.feature.transfer.DoneScreen
import com.example.feature.transfer.TransferScreen
import com.example.feature.webshare.WebShareScreen
import kotlinx.serialization.Serializable

@Serializable data object WelcomeRoute
@Serializable data object NameRoute
@Serializable data object PermissionsRoute
@Serializable data object HomeRoute
@Serializable data object PickRoute
@Serializable data object ScanRoute
@Serializable data object ConnectedRoute
@Serializable data class TransferRoute(val sessionId: String)
@Serializable data class DoneRoute(val sessionId: String)
@Serializable data object ReceiveRoute
@Serializable data object HistoryRoute
@Serializable data object SettingsRoute
@Serializable data object LicensesRoute
@Serializable data object WebShareRoute

class MainActivity : ComponentActivity() {
    private val viewModel: TurboSendViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val initialShareUris = extractSharedUris(intent)

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val settingsLoaded by viewModel.settingsLoaded.collectAsStateWithLifecycle()

            TurboSendTheme(themeMode = settings.themeMode) {
                val colors = LocalTsColors.current
                SideEffect {
                    val style = if (colors.isDark) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    }
                    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                }

                if (!settingsLoaded) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(colors.bg)
                    )
                } else {
                    TurboSendNavGraph(
                        viewModel = viewModel,
                        startOnboarded = settings.onboarded,
                        initialShareUris = initialShareUris
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val uris = extractSharedUris(intent)
        if (uris.isNotEmpty()) {
            viewModel.handleIncomingShareIntent(uris) {}
        }
    }

    @Suppress("DEPRECATION")
    private fun extractSharedUris(intent: Intent?): List<Uri> {
        if (intent == null) return emptyList()
        return when (intent.action) {
            Intent.ACTION_SEND -> {
                val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                listOfNotNull(uri)
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                }
                list.orEmpty()
            }
            else -> emptyList()
        }
    }
}

@Composable
private fun TurboSendNavGraph(
    viewModel: TurboSendViewModel,
    startOnboarded: Boolean,
    initialShareUris: List<Uri>
) {
    val navController = rememberNavController()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val peers by viewModel.peers.collectAsStateWithLifecycle()
    val isWifiAvailable by viewModel.isWifiAvailable.collectAsStateWithLifecycle()
    val discoveryTimedOut by viewModel.discoveryTimedOut.collectAsStateWithLifecycle()
    val targetPeer by viewModel.targetPeer.collectAsStateWithLifecycle()
    val pickState by viewModel.pickState.collectAsStateWithLifecycle()
    val peerOfferStatus by viewModel.peerOfferStatus.collectAsStateWithLifecycle()
    val incomingOffer by viewModel.incomingOffer.collectAsStateWithLifecycle()
    val activeTransfer by viewModel.activeTransfer.collectAsStateWithLifecycle()
    val completedSummary by viewModel.completedSummary.collectAsStateWithLifecycle()
    val historyRecords by viewModel.historyRecords.collectAsStateWithLifecycle()
    val historyFilter by viewModel.historyFilter.collectAsStateWithLifecycle()
    val webShareState by viewModel.webShareState.collectAsStateWithLifecycle()
    val isWifiOn by viewModel.isWifiOn.collectAsStateWithLifecycle()
    val isLocationOn by viewModel.isLocationOn.collectAsStateWithLifecycle()
    val isHotspotOn by viewModel.isHotspotOn.collectAsStateWithLifecycle()
    val qrPayload by viewModel.wifiDirectQrPayload.collectAsStateWithLifecycle()
    val hostState by viewModel.directLinkState.collectAsStateWithLifecycle()
    val qrState by viewModel.qrConnectState.collectAsStateWithLifecycle()

    val reduced = LocalReducedMotion.current
    val slideOffsetPx = with(LocalDensity.current) { 24.dp.roundToPx() }

    val pageEnter: EnterTransition = if (reduced) {
        EnterTransition.None
    } else {
        fadeIn(tween(450, easing = TsEasing.Page)) +
            slideInHorizontally(tween(450, easing = TsEasing.Page)) { slideOffsetPx }
    }

    LaunchedEffect(initialShareUris) {
        if (initialShareUris.isNotEmpty() && startOnboarded) {
            viewModel.handleIncomingShareIntent(initialShareUris) {
                navController.navigate(ScanRoute)
            }
        }
    }

    fun navigateBottomTab(tab: TsBottomTab) {
        val route: Any = when (tab) {
            TsBottomTab.Home -> HomeRoute
            TsBottomTab.Settings -> SettingsRoute
        }
        navController.navigate(route) {
            popUpTo(HomeRoute) { saveState = false }
            launchSingleTop = true
        }
    }

    fun goHomeClearingStack() {
        navController.navigate(HomeRoute) {
            popUpTo(0) { inclusive = true }
            launchSingleTop = true
        }
    }

    NavHost(
        navController = navController,
        startDestination = if (startOnboarded) HomeRoute else WelcomeRoute,
        enterTransition = { pageEnter },
        exitTransition = { ExitTransition.None },
        popEnterTransition = { pageEnter },
        popExitTransition = { ExitTransition.None }
    ) {
        composable<WelcomeRoute> {
            WelcomeScreen(
                onGetStarted = { navController.navigate(NameRoute) }
            )
        }

        composable<NameRoute> {
            NameScreen(
                customName = settings.customName,
                deviceModel = settings.deviceModel,
                onNameChange = viewModel::updateDeviceName,
                onBack = { navController.popBackStack() },
                onContinue = { navController.navigate(PermissionsRoute) }
            )
        }

        composable<PermissionsRoute> {
            PermissionsScreen(
                hasGrantedFolder = settings.grantedFolderUris.isNotEmpty(),
                onFolderGranted = viewModel::onSaveFolderSelected,
                onBack = { navController.popBackStack() },
                onFinish = {
                    viewModel.completeOnboarding()
                    goHomeClearingStack()
                }
            )
        }

        composable<HomeRoute> {
            HomeScreen(
                displayName = settings.displayName,
                peers = peers,
                isWifiAvailable = isWifiAvailable,
                transferMode = settings.transferMode,
                timedOutEmpty = discoveryTimedOut,
                onStartDiscovery = viewModel::startDiscovery,
                onStopDiscovery = viewModel::stopDiscovery,
                onRefreshWifi = viewModel::refreshWifi,
                onSendClick = {
                    viewModel.startFreshSendFlow()
                    navController.navigate(PickRoute)
                },
                onReceiveClick = {
                    viewModel.startFreshReceiveFlow()
                    navController.navigate(ReceiveRoute)
                },
                onPeerClick = { peer ->
                    viewModel.selectTargetPeer(peer)
                    navController.navigate(ConnectedRoute)
                },
                onWebShareClick = {
                    if (pickState.selectedUris.isEmpty()) {
                        viewModel.startFreshWebSharePickFlow()
                        navController.navigate(PickRoute)
                    } else {
                        navController.navigate(WebShareRoute)
                    }
                },
                onSelectTab = ::navigateBottomTab
            )
        }

        composable<ConnectedRoute> {
            val peer = targetPeer
            if (peer == null) {
                LaunchedEffect(Unit) { goHomeClearingStack() }
            } else {
                ConnectedScreen(
                    peer = peer,
                    onBack = { navController.popBackStack() },
                    onDisconnect = {
                        viewModel.disconnectTargetPeer()
                        goHomeClearingStack()
                    },
                    onSelectFiles = { navController.navigate(PickRoute) }
                )
            }
        }

        composable<PickRoute> {
            PickScreen(
                state = pickState,
                targetPeer = targetPeer,
                onSelectTab = viewModel::selectPickTab,
                onToggleItem = viewModel::toggleSelectItem,
                onAddSystemFiles = viewModel::onSystemFilesPicked,
                onAddSystemMedia = viewModel::onSystemMediaPicked,
                onAddFolder = viewModel::onGrantedFolderAdded,
                onBack = { navController.popBackStack() },
                onAction = {
                    when {
                        pickState.forWebShare -> {
                            navController.navigate(WebShareRoute)
                        }
                        targetPeer != null -> {
                            viewModel.sendToPeer(targetPeer!!) { sessionId ->
                                navController.navigate(TransferRoute(sessionId)) {
                                    popUpTo(HomeRoute)
                                }
                            }
                        }
                        else -> {
                            navController.navigate(ScanRoute)
                        }
                    }
                }
            )
        }

        composable<ScanRoute> {
            val directPeer by viewModel.directPeer.collectAsStateWithLifecycle()
            LaunchedEffect(directPeer?.id) {
                val peer = directPeer
                if (peer != null) {
                    viewModel.sendToPeer(peer) { sessionId ->
                        navController.navigate(TransferRoute(sessionId)) {
                            popUpTo(HomeRoute)
                        }
                    }
                    viewModel.consumeDirectPeer()
                }
            }
            ScanScreen(
                selectedCount = pickState.selectedUris.size,
                peers = peers.filter { it.isReceiving },
                isWifiAvailable = isWifiAvailable,
                timedOutEmpty = discoveryTimedOut,
                offerStatuses = peerOfferStatus,
                transferMode = settings.transferMode,
                isWifiOn = isWifiOn,
                isLocationOn = isLocationOn,
                isHotspotOn = isHotspotOn,
                qrPayload = qrPayload,
                hostState = hostState,
                onStartHosting = viewModel::startSenderHosting,
                onRefreshConnectivity = viewModel::refreshSystemConnectivityState,
                onStartDiscovery = {
                    viewModel.updateSendingAdvertisement(true)
                    viewModel.startDiscovery()
                },
                onStopDiscovery = {
                    viewModel.updateSendingAdvertisement(false)
                    viewModel.stopDiscovery()
                    viewModel.onScanScreenLeft()
                },
                onPeerSelected = { peer ->
                    viewModel.sendToPeer(peer) { sessionId ->
                        navController.navigate(TransferRoute(sessionId)) {
                            popUpTo(HomeRoute)
                        }
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable<ReceiveRoute> {
            // If auto-accept kicked in while Receive is visible, transition to Transfer automatically
            LaunchedEffect(activeTransfer?.sessionId) {
                val active = activeTransfer
                if (active != null && active.direction == com.example.core.domain.TransferDirection.Receive) {
                    navController.navigate(TransferRoute(active.sessionId)) {
                        popUpTo(HomeRoute)
                    }
                }
            }
            ReceiveScreen(
                incomingOffer = incomingOffer,
                saveFolderLabel = settings.saveFolderLabel,
                discoveredPeers = peers,
                onConnectToSender = { peer -> viewModel.connectToSender(peer) },
                qrState = qrState,
                transferMode = settings.transferMode,
                isWifiOn = isWifiOn,
                isLocationOn = isLocationOn,
                isHotspotOn = isHotspotOn,
                onRefreshConnectivity = viewModel::refreshSystemConnectivityState,
                onQrScanned = { raw ->
                    viewModel.connectViaQrPayload(raw) { _ ->
                        // Connected to sender; sender now sees this receiver and sends the offer
                    }
                },
                onStartListening = {
                    viewModel.resetQrConnect()
                    viewModel.setReceiveVisible(true)
                    viewModel.startDiscovery()
                },
                onStopListening = {
                    viewModel.setReceiveVisible(false)
                    viewModel.stopDiscovery()
                },
                onChangeSaveFolder = viewModel::onSaveFolderSelected,
                onDecline = {
                    viewModel.declineIncomingOffer()
                    goHomeClearingStack()
                },
                onAccept = {
                    val sessionId = viewModel.acceptIncomingOffer()
                    if (sessionId != null) {
                        navController.navigate(TransferRoute(sessionId)) {
                            popUpTo(HomeRoute)
                        }
                    }
                },
                onBack = {
                    viewModel.declineIncomingOffer()
                    goHomeClearingStack()
                }
            )
        }

        composable<TransferRoute> {
            val current = activeTransfer
            if (current == null) {
                LaunchedEffect(Unit) { goHomeClearingStack() }
            } else {
                TransferScreen(
                    state = current,
                    onTogglePause = viewModel::toggleTransferPause,
                    onCancel = {
                        viewModel.cancelTransfer()
                        goHomeClearingStack()
                    },
                    onCompleted = { sessionId ->
                        navController.navigate(DoneRoute(sessionId)) {
                            popUpTo(HomeRoute)
                        }
                    }
                )
            }
        }

        composable<DoneRoute> {
            val summary = completedSummary ?: activeTransfer
            if (summary == null) {
                LaunchedEffect(Unit) { goHomeClearingStack() }
            } else {
                DoneScreen(
                    summary = summary,
                    onHistory = {
                        viewModel.finishDoneScreen()
                        navController.navigate(HistoryRoute) {
                            popUpTo(HomeRoute)
                            launchSingleTop = true
                        }
                    },
                    onDone = {
                        viewModel.finishDoneScreen()
                        goHomeClearingStack()
                    }
                )
            }
        }

        composable<HistoryRoute> {
            HistoryScreen(
                records = historyRecords,
                activeFilter = historyFilter,
                onSelectFilter = viewModel::setHistoryFilter,
                onDeleteRecord = viewModel::deleteHistoryRecord,
                onSelectTab = ::navigateBottomTab,
                onSystemBack = { navigateBottomTab(TsBottomTab.Home) }
            )
        }

        composable<SettingsRoute> {
            SettingsScreen(
                settings = settings,
                onNameChange = viewModel::updateDeviceName,
                onThemeModeChange = viewModel::setThemeMode,
                onTransferModeChange = viewModel::setTransferMode,
                onFastLinkChange = viewModel::setFastLink,
                onAskBeforeAcceptChange = viewModel::setAskBeforeAccept,
                onSaveFolderSelected = viewModel::onSaveFolderSelected,
                onOpenLicenses = { navController.navigate(LicensesRoute) },
                onSelectTab = ::navigateBottomTab,
                onSystemBack = { navigateBottomTab(TsBottomTab.Home) }
            )
        }

        composable<LicensesRoute> {
            LicensesScreen(
                onBack = { navController.popBackStack() }
            )
        }

        composable<WebShareRoute> {
            WebShareScreen(
                state = webShareState,
                onStartSharing = viewModel::startWebShareWithSelected,
                onApproveClient = viewModel::approveBrowserClient,
                onStopSharing = {
                    viewModel.stopWebShare()
                    goHomeClearingStack()
                }
            )
        }
    }
}
