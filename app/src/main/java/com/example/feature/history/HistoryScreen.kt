package com.example.feature.history

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.HistoryFilter
import com.example.R
import com.example.core.domain.FileTransferStatus
import com.example.core.domain.Formatters
import com.example.core.domain.HistoryRecord
import com.example.core.domain.ItemKind
import com.example.core.domain.TransferDirection
import com.example.core.domain.TransferStatus
import com.example.core.ui.components.TsBottomBar
import com.example.core.ui.components.TsBottomTab
import com.example.core.ui.components.TsChips
import com.example.core.ui.components.TsHeader
import com.example.core.ui.components.TsList
import com.example.core.ui.components.TsPill
import com.example.core.ui.components.TsPillKind
import com.example.core.ui.components.TsRow
import com.example.core.ui.components.TsScreenFrame
import com.example.core.ui.components.TsSectionHeader
import java.util.Calendar

@Composable
fun HistoryScreen(
    records: List<HistoryRecord>,
    activeFilter: HistoryFilter,
    onSelectFilter: (HistoryFilter) -> Unit,
    onDeleteRecord: (String) -> Unit,
    onSelectTab: (TsBottomTab) -> Unit,
    onSystemBack: () -> Unit
) {
    val context = LocalContext.current

    BackHandler { onSystemBack() }

    val filtered = remember(records, activeFilter) {
        when (activeFilter) {
            HistoryFilter.All -> records
            HistoryFilter.Sent -> records.filter { it.direction == TransferDirection.Send }
            HistoryFilter.Received -> records.filter { it.direction == TransferDirection.Receive }
        }
    }

    val startOfToday = remember {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    val todayItems = remember(filtered, startOfToday) { filtered.filter { it.startedAt >= startOfToday } }
    val earlierItems = remember(filtered, startOfToday) { filtered.filter { it.startedAt < startOfToday } }

    val filterLabels = listOf(
        stringResource(R.string.history_filter_all),
        stringResource(R.string.history_filter_sent),
        stringResource(R.string.history_filter_received)
    )

    fun openRecord(record: HistoryRecord) {
        if (record.status != TransferStatus.Completed) return
        val firstCompleted = record.files.firstOrNull {
            it.status == FileTransferStatus.Completed && it.uri.isNotBlank()
        } ?: return
        val uri = runCatching { Uri.parse(firstCompleted.uri) }.getOrNull() ?: return
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "*/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { context.startActivity(intent) }
    }

    TsScreenFrame {
        TsHeader(title = stringResource(R.string.history_title))

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 14.dp)
        ) {
            TsChips(
                items = filterLabels,
                selectedIndex = activeFilter.ordinal,
                onSelect = { idx -> onSelectFilter(HistoryFilter.entries[idx]) },
                tagPrefix = "history_filter"
            )

            if (filtered.isEmpty()) {
                TsList {
                    TsRow(
                        iconRes = R.drawable.ic_ts_clock,
                        title = stringResource(R.string.history_empty_title),
                        subtitle = stringResource(R.string.history_empty_sub),
                        showDivider = false,
                        testTag = "history_empty_row"
                    )
                }
            } else {
                if (todayItems.isNotEmpty()) {
                    TsSectionHeader(title = stringResource(R.string.history_today))
                    TsList {
                        todayItems.forEachIndexed { idx, rec ->
                            HistoryRowItem(
                                record = rec,
                                showDivider = idx < todayItems.lastIndex,
                                onClick = { openRecord(rec) },
                                onLongClick = { onDeleteRecord(rec.id) },
                                testTag = "history_today_$idx"
                            )
                        }
                    }
                }
                if (earlierItems.isNotEmpty()) {
                    TsSectionHeader(title = stringResource(R.string.history_earlier))
                    TsList {
                        earlierItems.forEachIndexed { idx, rec ->
                            HistoryRowItem(
                                record = rec,
                                showDivider = idx < earlierItems.lastIndex,
                                onClick = { openRecord(rec) },
                                onLongClick = { onDeleteRecord(rec.id) },
                                testTag = "history_earlier_$idx"
                            )
                        }
                    }
                }
            }
        }

        TsBottomBar(
            selectedTab = TsBottomTab.Home,
            onSelect = onSelectTab
        )
    }
}

@Composable
private fun HistoryRowItem(
    record: HistoryRecord,
    showDivider: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    testTag: String
) {
    val fileCount = record.files.size.coerceAtLeast(1)
    val allApps = record.files.isNotEmpty() && record.files.all {
        Formatters.inferItemKind(it.name, null) == ItemKind.App
    }

    val title = when {
        record.files.size == 1 -> record.files.first().name
        allApps -> pluralStringResource(R.plurals.history_n_apps, fileCount, fileCount)
        else -> pluralStringResource(R.plurals.history_n_files, fileCount, fileCount)
    }

    val iconRes = when {
        record.direction == TransferDirection.Receive && record.files.size > 1 -> R.drawable.ic_ts_down
        allApps -> R.drawable.ic_ts_app
        record.files.size == 1 -> Formatters.iconResForKind(
            Formatters.inferItemKind(record.files.first().name, null)
        )
        else -> R.drawable.ic_ts_file
    }

    val (pillText, pillKind) = when {
        record.status == TransferStatus.Failed || record.status == TransferStatus.Cancelled ->
            stringResource(R.string.pill_failed) to TsPillKind.Failed
        record.direction == TransferDirection.Receive ->
            stringResource(R.string.pill_received) to TsPillKind.Orange
        else ->
            stringResource(R.string.pill_sent) to TsPillKind.Green
    }

    TsRow(
        iconRes = iconRes,
        title = title,
        subtitle = "${record.peerName}, ${Formatters.formatBytes(record.totalBytes)}",
        showDivider = showDivider,
        onClick = onClick,
        onLongClick = onLongClick,
        testTag = testTag,
        trailing = {
            TsPill(text = pillText, kind = pillKind)
        }
    )
}
