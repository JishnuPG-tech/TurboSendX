package com.example.feature.transfer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.domain.ActiveTransferState
import com.example.core.domain.FileTransferStatus
import com.example.core.domain.Formatters
import com.example.core.domain.TransferDirection
import com.example.core.domain.TransferStatus
import com.example.core.ui.components.TsBadge
import com.example.core.ui.components.TsBadgeVariant
import com.example.core.ui.components.TsButton
import com.example.core.ui.components.TsButtonKind
import com.example.core.ui.components.TsCard
import com.example.core.ui.components.TsFileRow
import com.example.core.ui.components.TsHeader
import com.example.core.ui.components.TsList
import com.example.core.ui.components.TsRow
import com.example.core.ui.components.TsScreenFrame
import com.example.core.ui.components.TsSectionHeader
import com.example.core.ui.components.TsSummaryCard
import com.example.core.ui.theme.LocalTsColors
import com.example.core.ui.theme.LocalTsType
import kotlin.math.max
import kotlin.math.roundToLong

@Composable
fun TransferScreen(
    state: ActiveTransferState,
    onTogglePause: () -> Unit,
    onCancel: () -> Unit,
    onCompleted: (String) -> Unit
) {
    val c = LocalTsColors.current
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    var userScrolled by remember { mutableStateOf(false) }
    val speedSamples = remember { mutableStateListOf<Float>() }

    LaunchedEffect(state.sentBytes, state.bytesPerSec) {
        if (state.bytesPerSec > 0L) {
            val mbps = (state.bytesPerSec / (1024f * 1024f)).coerceAtLeast(0f)
            speedSamples.add(mbps)
            if (speedSamples.size > 36) speedSamples.removeAt(0)
        }
    }

    // Decision D12: system back cancels and leaves immediately
    BackHandler { onCancel() }

    LaunchedEffect(state.status) {
        if (state.status == TransferStatus.Completed) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onCompleted(state.sessionId)
        }
    }

    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }.collect { scrolling ->
            if (scrolling) userScrolled = true
        }
    }

    val activeFileIndex = state.files.indexOfFirst {
        it.status == FileTransferStatus.Active || it.status == FileTransferStatus.Paused
    }
    LaunchedEffect(activeFileIndex) {
        if (!userScrolled && activeFileIndex >= 0) {
            // Item 0 is summary card, item 1 is section header, file rows start at index 2
            listState.animateScrollToItem(activeFileIndex + 2)
        }
    }

    val headerTitle = if (state.direction == TransferDirection.Send) {
        stringResource(R.string.transfer_sending_to, state.peerName)
    } else {
        stringResource(R.string.transfer_receiving_from, state.peerName)
    }

    val isPaused = state.status == TransferStatus.Paused
    val isReconnecting = state.status == TransferStatus.Reconnecting
    val speedLabel = when {
        isPaused || isReconnecting -> stringResource(R.string.status_paused)
        else -> Formatters.formatSpeed(state.bytesPerSec)
    }
    val etaLabel = when {
        isReconnecting -> stringResource(R.string.eta_reconnecting)
        isPaused -> stringResource(R.string.status_paused)
        state.sentBytes == 0L -> stringResource(R.string.eta_starting)
        state.sentBytes >= state.totalBytes -> stringResource(R.string.eta_finishing)
        state.etaSeconds == null -> stringResource(R.string.eta_starting)
        state.etaSeconds > 90L -> stringResource(
            R.string.eta_minutes_left,
            max(1L, (state.etaSeconds / 60.0).roundToLong())
        )
        else -> stringResource(R.string.eta_seconds_left, max(1L, state.etaSeconds))
    }

    val filesCountLabel = pluralStringResource(
        R.plurals.transfer_file_count,
        state.files.size,
        state.completedFileCount,
        state.files.size
    )

    // 25% step accessibility announcement (PRD Section 8)
    val announcedQuartile = (state.percent / 25) * 25
    val listShape = RoundedCornerShape(16.dp)

    TsScreenFrame {
        TsHeader(title = headerTitle)

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 14.dp)
        ) {
            item(key = "summary_card") {
                TsSummaryCard(
                    percentText = "${state.percent}%",
                    speedLabel = speedLabel,
                    sentLabel = Formatters.formatBytes(state.sentBytes),
                    totalLabel = Formatters.formatBytes(state.totalBytes),
                    progress = state.progress,
                    filesLabel = filesCountLabel,
                    etaLabel = etaLabel,
                    completed = state.status == TransferStatus.Completed,
                    modifier = Modifier.semantics {
                        if (announcedQuartile > 0) {
                            liveRegion = LiveRegionMode.Polite
                        }
                    }
                )
                if (speedSamples.size >= 2) {
                    Spacer(Modifier.height(10.dp))
                    SpeedSparkline(samples = speedSamples)
                }
            }

            item(key = "files_header") {
                TsSectionHeader(title = stringResource(R.string.section_files))
            }

            itemsIndexed(
                items = state.files,
                key = { _, f -> "file_${f.index}" }
            ) { idx, file ->
                val isFirst = idx == 0
                val isLast = idx == state.files.lastIndex
                val itemShape = when {
                    isFirst && isLast -> listShape
                    isFirst -> RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
                    isLast -> RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp)
                    else -> RoundedCornerShape(0.dp)
                }

                val statusText = when (file.status) {
                    FileTransferStatus.Queued -> stringResource(R.string.status_waiting)
                    FileTransferStatus.Active -> if (state.direction == TransferDirection.Send) {
                        stringResource(R.string.status_sending)
                    } else {
                        stringResource(R.string.status_receiving)
                    }
                    FileTransferStatus.Paused -> stringResource(R.string.status_paused)
                    FileTransferStatus.Completed -> if (state.direction == TransferDirection.Send) {
                        stringResource(R.string.status_sent)
                    } else {
                        stringResource(R.string.status_saved)
                    }
                    FileTransferStatus.Failed -> stringResource(R.string.status_failed)
                }
                val pctText = when (file.status) {
                    FileTransferStatus.Active, FileTransferStatus.Paused -> "${file.percent}%"
                    else -> null
                }

                TsFileRow(
                    name = file.name,
                    sizeLabel = Formatters.formatBytes(file.totalBytes),
                    iconRes = Formatters.iconResForKind(file.kind),
                    progress = file.progress,
                    statusLabel = statusText,
                    percentLabel = pctText,
                    isActive = file.status == FileTransferStatus.Active,
                    isCompleted = file.status == FileTransferStatus.Completed,
                    isFailed = file.status == FileTransferStatus.Failed,
                    showDivider = !isLast,
                    modifier = Modifier
                        .clip(itemShape)
                        .background(c.s1)
                        .border(1.dp, c.line, itemShape)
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
                text = if (isPaused) {
                    stringResource(R.string.action_resume)
                } else {
                    stringResource(R.string.action_pause)
                },
                kind = TsButtonKind.Tonal,
                leadingIcon = if (isPaused) R.drawable.ic_ts_play else R.drawable.ic_ts_pause,
                onClick = onTogglePause,
                modifier = Modifier.weight(1f),
                testTag = "transfer_pause_button"
            )
            TsButton(
                text = stringResource(R.string.action_cancel),
                kind = TsButtonKind.Outline,
                onClick = onCancel,
                modifier = Modifier.weight(1f),
                testTag = "transfer_cancel_button"
            )
        }
    }
}

@Composable
fun DoneScreen(
    summary: ActiveTransferState,
    onHistory: () -> Unit,
    onDone: () -> Unit
) {
    val c = LocalTsColors.current
    val t = LocalTsType.current

    BackHandler { onDone() }

    val successCount = summary.completedFileCount.coerceAtLeast(1)
    val headline = if (summary.direction == TransferDirection.Send) {
        pluralStringResource(R.plurals.done_sent_title, successCount, successCount)
    } else {
        pluralStringResource(R.plurals.done_received_title, successCount, successCount)
    }
    val peerLine = if (summary.direction == TransferDirection.Send) {
        stringResource(R.string.done_to_device, summary.peerName)
    } else {
        stringResource(R.string.done_from_device, summary.peerName)
    }

    val elapsedMs = ((summary.endedAtMillis ?: System.currentTimeMillis()) - summary.startedAtMillis)
        .coerceAtLeast(1_000L)
    val elapsedSec = max(1L, elapsedMs / 1_000L)
    val avgBytesPerSec = (summary.totalBytes * 1_000L) / elapsedMs

    TsScreenFrame {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            TsBadge(
                iconRes = R.drawable.ic_ts_check,
                iconSize = 44.dp,
                variant = TsBadgeVariant.Success
            )
            Text(
                text = headline,
                style = t.headline,
                color = c.on,
                textAlign = TextAlign.Center
            )
            Text(
                text = peerLine,
                style = t.caption,
                color = c.on2,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp, bottom = 22.dp)
            )
            TsList {
                TsRow(
                    iconRes = R.drawable.ic_ts_file,
                    title = stringResource(R.string.done_total_size),
                    subtitle = stringResource(R.string.done_all_files),
                    showDivider = true,
                    trailing = {
                        Text(
                            text = Formatters.formatBytes(summary.totalBytes),
                            style = t.stat,
                            color = c.on
                        )
                    }
                )
                TsRow(
                    iconRes = R.drawable.ic_ts_clock,
                    title = stringResource(R.string.done_time_taken),
                    subtitle = stringResource(R.string.done_start_to_finish),
                    showDivider = true,
                    trailing = {
                        Text(
                            text = Formatters.formatDurationSeconds(elapsedSec),
                            style = t.stat,
                            color = c.on
                        )
                    }
                )
                TsRow(
                    iconRes = R.drawable.ic_ts_send,
                    title = stringResource(R.string.done_avg_speed),
                    subtitle = stringResource(R.string.done_whole_transfer),
                    showDivider = false,
                    trailing = {
                        Text(
                            text = Formatters.formatSpeed(avgBytesPerSec),
                            style = t.stat,
                            color = c.on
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
                text = stringResource(R.string.action_history),
                kind = TsButtonKind.Outline,
                onClick = onHistory,
                modifier = Modifier.weight(1f),
                testTag = "done_history_button"
            )
            TsButton(
                text = stringResource(R.string.action_done),
                kind = TsButtonKind.Primary,
                onClick = onDone,
                modifier = Modifier.weight(1f),
                testTag = "done_finish_button"
            )
        }
    }
}

@Composable
private fun SpeedSparkline(samples: List<Float>) {
    val c = LocalTsColors.current
    val t = LocalTsType.current
    val peak = (samples.maxOrNull() ?: 1f).coerceAtLeast(0.5f)
    val current = samples.lastOrNull() ?: 0f

    TsCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "THROUGHPUT",
                style = t.caption,
                color = c.on2
            )
            Text(
                text = String.format(java.util.Locale.US, "%.1f MB/s • Peak %.1f", current, peak),
                style = t.caption,
                color = c.on
            )
        }
        Spacer(Modifier.height(10.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            if (samples.size < 2) return@Canvas
            val w = size.width
            val h = size.height
            val stepX = w / (samples.size - 1).coerceAtLeast(1)
            val linePath = Path()
            val fillPath = Path()

            val points = samples.mapIndexed { idx, value ->
                val x = idx * stepX
                val y = h - (value / peak).coerceIn(0f, 1f) * (h * 0.82f) - h * 0.06f
                x to y
            }

            linePath.moveTo(points[0].first, points[0].second)
            fillPath.moveTo(points[0].first, h)
            fillPath.lineTo(points[0].first, points[0].second)

            for (i in 1 until points.size) {
                val (x0, y0) = points[i - 1]
                val (x1, y1) = points[i]
                val cx = (x0 + x1) / 2f
                linePath.cubicTo(cx, y0, cx, y1, x1, y1)
                fillPath.cubicTo(cx, y0, cx, y1, x1, y1)
            }
            fillPath.lineTo(points.last().first, h)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(c.on.copy(alpha = 0.28f), c.on.copy(alpha = 0.0f))
                )
            )
            drawPath(
                path = linePath,
                color = c.on,
                style = Stroke(
                    width = 2.5.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
    }
}
