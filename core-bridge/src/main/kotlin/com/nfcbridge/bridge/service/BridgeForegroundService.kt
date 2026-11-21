package com.nfcbridge.bridge.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Persistent foreground service keeping the NFC Bridge network link alive in the background,
 * exposing low-intrusion status bar notification with quick Pause/Resume and Disconnect actions.
 */
class BridgeForegroundService : Service() {

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                _notificationActions.tryEmit(NotificationAction.DISCONNECT)
                stopForegroundCompat()
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_TOGGLE_PAUSE -> {
                _notificationActions.tryEmit(NotificationAction.TOGGLE_PAUSE)
                val isPaused = intent.getBooleanExtra(EXTRA_IS_PAUSED, false)
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "NFC Bridge"
                val subtitle = intent.getStringExtra(EXTRA_SUBTITLE)
                    ?: if (isPaused) "Lector en pausa" else "Lector NFC activo"
                promoteForeground(title, subtitle, isPaused)
            }

            else -> {
                val title = intent?.getStringExtra(EXTRA_TITLE) ?: "NFC Bridge activo"
                val subtitle = intent?.getStringExtra(EXTRA_SUBTITLE) ?: "Escuchando etiquetas NFC"
                val isPaused = intent?.getBooleanExtra(EXTRA_IS_PAUSED, false) ?: false
                promoteForeground(title, subtitle, isPaused)
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun promoteForeground(title: String, subtitle: String, isPaused: Boolean) {
        val notification = buildNotification(title, subtitle, isPaused)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun stopForegroundCompat() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    }

    private fun buildNotification(title: String, subtitle: String, isPaused: Boolean): Notification {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
        val contentPending = launchIntent?.let {
            PendingIntent.getActivity(
                this,
                0,
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val togglePauseIntent = Intent(this, BridgeForegroundService::class.java).apply {
            action = ACTION_TOGGLE_PAUSE
            putExtra(EXTRA_IS_PAUSED, !isPaused)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_SUBTITLE, if (!isPaused) "Lector en pausa" else "Lector NFC activo")
        }
        val togglePausePending = PendingIntent.getService(
            this,
            1,
            togglePauseIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, BridgeForegroundService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            2,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .apply { if (contentPending != null) setContentIntent(contentPending) }
            .addAction(
                0,
                if (isPaused) "Reanudar" else "Pausar",
                togglePausePending
            )
            .addAction(0, "Desconectar", stopPending)
            .build()
    }

    private fun ensureNotificationChannel() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val existing = nm.getNotificationChannel(CHANNEL_ID)
        if (existing == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Enlace NFC Bridge",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Mantiene activo el puente de baja latencia NFC hacia tu PC"
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    enum class NotificationAction {
        TOGGLE_PAUSE,
        DISCONNECT
    }

    companion object {
        const val CHANNEL_ID = "nfc_bridge_active_channel"
        const val NOTIFICATION_ID = 45362

        const val ACTION_UPDATE = "com.nfcbridge.action.UPDATE"
        const val ACTION_TOGGLE_PAUSE = "com.nfcbridge.action.TOGGLE_PAUSE"
        const val ACTION_STOP = "com.nfcbridge.action.STOP"

        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_SUBTITLE = "extra_subtitle"
        const val EXTRA_IS_PAUSED = "extra_is_paused"

        private val _notificationActions = MutableSharedFlow<NotificationAction>(extraBufferCapacity = 4)
        val notificationActions: SharedFlow<NotificationAction> = _notificationActions.asSharedFlow()

        fun startOrUpdate(
            context: Context,
            title: String,
            subtitle: String,
            isPaused: Boolean
        ) {
            val intent = Intent(context, BridgeForegroundService::class.java).apply {
                action = ACTION_UPDATE
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_SUBTITLE, subtitle)
                putExtra(EXTRA_IS_PAUSED, isPaused)
            }
            runCatching {
                context.startForegroundService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, BridgeForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching {
                context.stopService(intent)
            }
        }
    }
}
