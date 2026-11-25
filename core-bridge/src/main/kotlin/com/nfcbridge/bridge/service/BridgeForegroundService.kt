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
import com.nfcbridge.bridge.BridgeSessionHolder
import com.nfcbridge.ui.R

/**
 * Servicio en primer plano (Foreground Service) que mantiene la conexión con la PC y
 * el enlace de transcepción activo de forma continua cuando la app pasa a segundo plano.
 */
class BridgeForegroundService : Service() {

    companion object {
        const val CHANNEL_ID = "nfc_bridge_foreground_channel"
        const val NOTIFICATION_ID = 45362

        const val ACTION_START = "com.nfcbridge.action.START"
        const val ACTION_STOP = "com.nfcbridge.action.STOP"
        const val ACTION_DISCONNECT_NOTIFICATION = "com.nfcbridge.action.DISCONNECT"
        const val ACTION_TOGGLE_PAUSE = "com.nfcbridge.action.TOGGLE_PAUSE"

        const val EXTRA_PC_NAME = "extra_pc_name"
        const val EXTRA_IS_PAUSED = "extra_is_paused"

        @Volatile
        private var isServiceRunning: Boolean = false

        fun startService(context: Context, pcName: String = "PC", isPaused: Boolean = false) {
            val intent = Intent(context, BridgeForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_PC_NAME, pcName)
                putExtra(EXTRA_IS_PAUSED, isPaused)
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
                isServiceRunning = true
                com.nfcbridge.ui.settings.NfcBridgeLog.log("FGS", "startService pc=$pcName paused=$isPaused")
            } catch (e: Exception) {
                com.nfcbridge.ui.settings.NfcBridgeLog.log("FGS", "startService err=${e.message}")
            }
        }

        fun stopService(context: Context) {
            if (!isServiceRunning) return
            isServiceRunning = false
            try {
                context.stopService(Intent(context, BridgeForegroundService::class.java))
            } catch (_: Exception) {}
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_DISCONNECT_NOTIFICATION -> {
                isServiceRunning = false
                BridgeSessionHolder.setBackgroundDispatchEnabled(this, false)
                BridgeSessionHolder.currentEngineOrNull()?.disconnect()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_STOP -> {
                isServiceRunning = false
                BridgeSessionHolder.setBackgroundDispatchEnabled(this, false)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START, ACTION_TOGGLE_PAUSE, null -> {
                isServiceRunning = true
                val pcName = intent?.getStringExtra(EXTRA_PC_NAME) ?: "PC"
                val isPaused = intent?.getBooleanExtra(EXTRA_IS_PAUSED, false) ?: false

                val notification = buildNotification(pcName, isPaused)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
                    } else {
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                    }
                    startForeground(NOTIFICATION_ID, notification, serviceType)
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
            }
        }

        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        isServiceRunning = false
        BridgeSessionHolder.setBackgroundDispatchEnabled(this, false)
        BridgeSessionHolder.currentEngineOrNull()?.stop()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        isServiceRunning = false
        BridgeSessionHolder.setBackgroundDispatchEnabled(this, false)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(pcName: String, isPaused: Boolean): Notification {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, BridgeForegroundService::class.java).apply {
            action = ACTION_DISCONNECT_NOTIFICATION
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val statusText = if (isPaused) {
            "${getString(R.string.nfc_reader_paused)} • $pcName"
        } else {
            "${getString(R.string.nfc_reader_active)} • $pcName"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(statusText)
            .setSmallIcon(R.drawable.ic_symbols_nfc)
            .setContentIntent(contentPendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                getString(R.string.action_disconnect),
                stopPendingIntent
            )
            .build()
    }
}
