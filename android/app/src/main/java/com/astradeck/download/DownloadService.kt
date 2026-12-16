package com.astradeck.download

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import com.astradeck.MainActivity
import com.astradeck.data.AppGraph
import com.astradeck.model.DownloadState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class DownloadService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var collection: Job? = null

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForeground(NOTIFICATION_ID, buildNotification(0, 0f, "Preparing downloads"))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        collection?.cancel()
        collection = scope.launch {
            AppGraph.get(this@DownloadService).downloads.tasks.collectLatest { tasks ->
                val active = tasks.filter { it.state.isActive }
                if (active.isEmpty()) {
                    stopSelf()
                    return@collectLatest
                }
                val progress = if (active.isEmpty()) {
                    0f
                } else {
                    active.map { it.progress }.average().toFloat()
                }
                val text = if (active.size == 1) {
                    "${active.first().name} · ${active.first().state.name.lowercase()}"
                } else {
                    "${active.size} downloads in progress"
                }
                val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                manager.notify(NOTIFICATION_ID, buildNotification(active.size, progress, text))
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        collection?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    private fun buildNotification(count: Int, progress: Float, text: String): Notification {
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(this, CHANNEL)
            .setContentTitle("Astra downloads")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, (progress * 100f).toInt().coerceIn(0, 100), progress <= 0f)
            .build()
    }

    private fun createChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL,
            "Downloads",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Runtime, driver, and emulator downloads"
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        private const val CHANNEL = "astradeck-downloads"
        private const val NOTIFICATION_ID = 1944
    }
}
