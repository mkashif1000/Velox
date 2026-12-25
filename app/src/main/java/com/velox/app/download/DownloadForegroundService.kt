package com.velox.app.download

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.velox.app.R
import com.velox.app.VeloxApp
import com.velox.app.ui.MainActivity
import com.velox.app.util.FormatUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class DownloadForegroundService : Service() {

    companion object {
        const val NOTIFICATION_ID = 4041
        const val ACTION_PAUSE_ALL = "com.velox.app.ACTION_PAUSE_ALL"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observerJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as VeloxApp
        if (intent?.action == ACTION_PAUSE_ALL) {
            app.downloadEngine.pauseAll()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val initialNotification = buildNotification(app.downloadEngine.summary.value)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                initialNotification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, initialNotification)
        }

        if (observerJob == null) {
            observerJob = scope.launch {
                val nm = getSystemService(NotificationManager::class.java)
                app.downloadEngine.summary.collectLatest { summary ->
                    if (summary.activeCount == 0) {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    } else {
                        nm.notify(NOTIFICATION_ID, buildNotification(summary))
                    }
                }
            }
        }
        return START_STICKY
    }

    private fun buildNotification(summary: ActiveTransferSummary): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pauseIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, DownloadForegroundService::class.java).apply { action = ACTION_PAUSE_ALL },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (summary.activeCount <= 1) {
            summary.primaryTitle.ifBlank { "Downloading video" }
        } else {
            "${summary.activeCount} active downloads"
        }

        val subtitle = "${summary.primaryProgress}%  •  ${FormatUtils.formatSpeed(summary.totalSpeedBytesPerSec)}  •  Tap to watch"

        return NotificationCompat.Builder(this, VeloxApp.CHANNEL_DOWNLOADS)
            .setSmallIcon(R.drawable.ic_velox_notification)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setProgress(100, summary.primaryProgress, summary.primaryProgress == 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .addAction(android.R.drawable.ic_media_pause, "Pause All", pauseIntent)
            .build()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
