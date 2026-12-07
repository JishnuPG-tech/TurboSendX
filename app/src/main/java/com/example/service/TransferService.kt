package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.R
import com.example.TurboSendApplication
import com.example.core.domain.ActiveTransferState
import com.example.core.domain.Formatters
import com.example.core.domain.TransferDirection
import com.example.core.domain.TransferStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Foreground service (dataSync) keeping transfers alive in background with progress, Pause/Resume, and Cancel actions.
 * Holds WifiLock and partial WakeLock strictly while a transfer session is active (PRD 7.7).
 */
class TransferService : Service() {
    companion object {
        const val CHANNEL_PROGRESS = "transfer_progress"
        const val CHANNEL_RESULT = "transfer_result"
        const val NOTIF_ID_PROGRESS = 1001
        const val NOTIF_ID_RESULT = 1002

        const val ACTION_START = "com.example.turbosend.ACTION_START"
        const val ACTION_TOGGLE_PAUSE = "com.example.turbosend.ACTION_TOGGLE_PAUSE"
        const val ACTION_CANCEL = "com.example.turbosend.ACTION_CANCEL"

        fun start(context: Context) {
            val intent = Intent(context, TransferService::class.java).setAction(ACTION_START)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                runCatching { context.startForegroundService(intent) }
            } else {
                runCatching { context.startService(intent) }
            }
        }

        fun ensureChannels(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val progressChannel = NotificationChannel(
                CHANNEL_PROGRESS,
                context.getString(R.string.notif_channel_progress),
                NotificationManager.IMPORTANCE_LOW
            )
            val resultChannel = NotificationChannel(
                CHANNEL_RESULT,
                context.getString(R.string.notif_channel_result),
                NotificationManager.IMPORTANCE_DEFAULT
            )
            nm.createNotificationChannel(progressChannel)
            nm.createNotificationChannel(resultChannel)
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observeJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as TurboSendApplication
        when (intent?.action) {
            ACTION_TOGGLE_PAUSE -> {
                app.coordinator.togglePause()
                return START_NOT_STICKY
            }
            ACTION_CANCEL -> {
                app.coordinator.cancelActiveTransfer()
                stopSelfClean()
                return START_NOT_STICKY
            }
        }

        val current = app.coordinator.activeTransfer.value
        startInForeground(buildProgressNotification(current))
        acquireLocks()

        if (observeJob == null) {
            observeJob = scope.launch {
                var lastNotifMs = 0L
                app.coordinator.activeTransfer.collectLatest { state ->
                    if (state == null) {
                        stopSelfClean()
                    } else if (state.status == TransferStatus.Completed ||
                        state.status == TransferStatus.Failed ||
                        state.status == TransferStatus.Cancelled
                    ) {
                        if (state.status == TransferStatus.Completed) {
                            postResultNotification(state)
                        }
                        stopSelfClean()
                    } else {
                        val now = System.currentTimeMillis()
                        if (now - lastNotifMs >= 500L) {
                            lastNotifMs = now
                            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                            nm?.notify(NOTIF_ID_PROGRESS, buildProgressNotification(state))
                        }
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun startInForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                NOTIF_ID_PROGRESS,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIF_ID_PROGRESS, notification)
        }
    }

    private fun buildProgressNotification(state: ActiveTransferState?): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val pauseIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, TransferService::class.java).setAction(ACTION_TOGGLE_PAUSE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val cancelIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, TransferService::class.java).setAction(ACTION_CANCEL),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = when (state?.direction) {
            TransferDirection.Receive -> getString(R.string.transfer_receiving_from, state.peerName)
            TransferDirection.Send -> getString(R.string.transfer_sending_to, state.peerName)
            null -> getString(R.string.app_name)
        }
        val text = if (state != null) {
            "${state.percent}% · ${Formatters.formatSpeed(state.bytesPerSec)}"
        } else {
            getString(R.string.eta_starting)
        }
        val pauseLabel = if (state?.status == TransferStatus.Paused) {
            getString(R.string.action_resume)
        } else {
            getString(R.string.action_pause)
        }

        return NotificationCompat.Builder(this, CHANNEL_PROGRESS)
            .setSmallIcon(R.drawable.ic_ts_send)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, state?.percent ?: 0, state == null)
            .setContentIntent(openIntent)
            .addAction(0, pauseLabel, pauseIntent)
            .addAction(0, getString(R.string.action_cancel), cancelIntent)
            .build()
    }

    private fun postResultNotification(state: ActiveTransferState) {
        val openIntent = PendingIntent.getActivity(
            this,
            3,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val count = state.completedFileCount.coerceAtLeast(1)
        val title = if (state.direction == TransferDirection.Send) {
            resources.getQuantityString(R.plurals.done_sent_title, count, count)
        } else {
            resources.getQuantityString(R.plurals.done_received_title, count, count)
        }
        val subtitle = if (state.direction == TransferDirection.Send) {
            getString(R.string.done_to_device, state.peerName)
        } else {
            getString(R.string.done_from_device, state.peerName)
        }
        val notification = NotificationCompat.Builder(this, CHANNEL_RESULT)
            .setSmallIcon(R.drawable.ic_ts_check)
            .setContentTitle(title)
            .setContentText("$subtitle · ${Formatters.formatBytes(state.totalBytes)}")
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .build()
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        runCatching { nm?.notify(NOTIF_ID_RESULT, notification) }
    }

    private fun acquireLocks() {
        runCatching {
            if (wakeLock == null) {
                val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
                wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "TurboSend::TransferWakeLock")
                wakeLock?.setReferenceCounted(false)
            }
            if (wakeLock?.isHeld == false) {
                wakeLock?.acquire(60L * 60L * 1000L) // 1 hour safety cap
            }
        }
        runCatching {
            if (wifiLock == null) {
                val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                } else {
                    @Suppress("DEPRECATION")
                    WifiManager.WIFI_MODE_FULL_HIGH_PERF
                }
                wifiLock = wm?.createWifiLock(mode, "TurboSend::TransferWifiLock")
                wifiLock?.setReferenceCounted(false)
            }
            if (wifiLock?.isHeld == false) {
                wifiLock?.acquire()
            }
        }
    }

    private fun releaseLocks() {
        runCatching { wakeLock?.let { if (it.isHeld) it.release() } }
        runCatching { wifiLock?.let { if (it.isHeld) it.release() } }
    }

    private fun stopSelfClean() {
        releaseLocks()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        releaseLocks()
        scope.cancel()
        super.onDestroy()
    }
}
