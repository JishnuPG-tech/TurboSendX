package com.example.feature.webshare

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.network.WebShareState
import com.example.core.ui.components.TsButton
import com.example.core.ui.components.TsButtonKind
import com.example.core.ui.components.TsCard
import com.example.core.ui.components.TsHeader
import com.example.core.ui.components.TsIconTile
import com.example.core.ui.components.TsPill
import com.example.core.ui.components.TsPillKind
import com.example.core.ui.components.TsQr
import com.example.core.ui.components.TsScreenFrame
import com.example.core.ui.theme.LocalTsColors
import com.example.core.ui.theme.LocalTsType

@Composable
fun WebShareScreen(
    state: WebShareState,
    onStartSharing: () -> Unit,
    onApproveClient: (String) -> Unit,
    onStopSharing: () -> Unit
) {
    val c = LocalTsColors.current
    val t = LocalTsType.current

    DisposableEffect(Unit) {
        onStartSharing()
        onDispose { onStopSharing() }
    }

    BackHandler { onStopSharing() }

    TsScreenFrame {
        TsHeader(
            title = stringResource(R.string.web_title),
            onBack = onStopSharing
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val caption = if (state.wifiAvailable && state.url != null) {
                stringResource(R.string.web_caption)
            } else {
                stringResource(R.string.web_no_wifi)
            }
            Text(
                text = caption,
                style = t.caption,
                color = c.on2,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 6.dp)
            )

            if (state.wifiAvailable && !state.url.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                TsQr(content = state.url)
                Spacer(Modifier.height(12.dp))
                TsCard {
                    Text(
                        text = state.url,
                        style = t.url,
                        color = c.on,
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(Modifier.height(12.dp))
                TsPill(
                    text = pluralStringResource(
                        R.plurals.web_browsers_connected,
                        state.connectedCount,
                        state.connectedCount
                    ),
                    kind = TsPillKind.Green
                )

                // On-phone approval for each new browser client (PRD 7.6)
                state.pendingClients.forEach { pending ->
                    Spacer(Modifier.height(14.dp))
                    TsCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            TsIconTile(iconRes = R.drawable.ic_ts_globe)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.web_allow_browser_title),
                                    style = t.rowTitle,
                                    color = c.on
                                )
                                Text(
                                    text = "${pending.userAgent} · ${pending.remoteAddress}",
                                    style = t.rowSub,
                                    color = c.on2
                                )
                            }
                            TsButton(
                                text = stringResource(R.string.web_allow_browser_action),
                                kind = TsButtonKind.Primary,
                                compact = true,
                                onClick = { onApproveClient(pending.id) },
                                testTag = "web_allow_client_${pending.id}"
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 16.dp)
        ) {
            TsButton(
                text = stringResource(R.string.action_stop_sharing),
                kind = TsButtonKind.Outline,
                onClick = onStopSharing,
                modifier = Modifier.weight(1f),
                testTag = "web_stop_sharing_button"
            )
        }
    }
}
