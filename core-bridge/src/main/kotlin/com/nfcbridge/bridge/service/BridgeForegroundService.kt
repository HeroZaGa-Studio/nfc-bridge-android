package com.nfcbridge.bridge.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.nfcbridge.bridge.BridgeSessionHolder
import com.nfcbridge.bridge.transport.TransportType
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
        const val EXTRA_TRANSPORT_TYPE = "extra_transport_type"
        const val EXTRA_ENDPOINT = "extra_endpoint"
        const val EXTRA_READ_WHEN_MINIMIZED = "extra_read_when_minimized"
        const val EXTRA_ACCENT_COLOR = "extra_accent_color"

        private const val DEFAULT_ACCENT = 0xFF3B82F6.toInt()
        private const val AMBER_PAUSED = 0xFFF59E0B.toInt()

        @Volatile
        private var isServiceRunning: Boolean = false

        @Volatile
        private var lastPcName: String = "PC"

        @Volatile
        private var lastTransportType: TransportType = TransportType.TCP

        @Volatile
        private var lastEndpoint: String = ""

        @Volatile
        private var lastReadWhenMinimized: Boolean = true

        @Volatile
        private var lastAccentColor: Int = DEFAULT_ACCENT

        fun startService(
            context: Context,
            pcName: String = "PC",
            isPaused: Boolean = false,
            transportType: TransportType = TransportType.TCP,
            endpoint: String = "",
            readWhenMinimized: Boolean = true,
            accentColor: Int = DEFAULT_ACCENT
        ) {
            lastPcName = pcName
            lastTransportType = transportType
            lastEndpoint = endpoint
            lastReadWhenMinimized = readWhenMinimized
            lastAccentColor = accentColor

            val intent = Intent(context, BridgeForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_PC_NAME, pcName)
                putExtra(EXTRA_IS_PAUSED, isPaused)
                putExtra(EXTRA_TRANSPORT_TYPE, transportType.name)
                putExtra(EXTRA_ENDPOINT, endpoint)
                putExtra(EXTRA_READ_WHEN_MINIMIZED, readWhenMinimized)
                putExtra(EXTRA_ACCENT_COLOR, accentColor)
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
                isServiceRunning = true
                com.nfcbridge.ui.settings.NfcBridgeLog.log(
                    "FGS",
                    "startService pc=$pcName transport=${transportType.name} paused=$isPaused bg=$readWhenMinimized"
                )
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

        fun syncPauseStateIfRunning(context: Context, isPaused: Boolean) {
            if (!isServiceRunning) return
            startService(
                context = context,
                pcName = lastPcName,
                isPaused = isPaused,
                transportType = lastTransportType,
                endpoint = lastEndpoint,
                readWhenMinimized = lastReadWhenMinimized,
                accentColor = lastAccentColor
            )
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
            ACTION_TOGGLE_PAUSE -> {
                val engine = BridgeSessionHolder.currentEngineOrNull()
                if (engine != null) {
                    val nextPaused = !engine.isPaused.value
                    engine.setPaused(nextPaused)
                    val notification = buildNotification(
                        pcName = lastPcName,
                        isPaused = nextPaused,
                        transportType = lastTransportType,
                        endpoint = lastEndpoint,
                        readWhenMinimized = lastReadWhenMinimized,
                        accentColor = lastAccentColor
                    )
                    startForegroundCompat(notification)
                }
                return START_NOT_STICKY
            }
            ACTION_START, null -> {
                isServiceRunning = true
                val pcName = intent?.getStringExtra(EXTRA_PC_NAME) ?: lastPcName
                val isPaused = intent?.getBooleanExtra(EXTRA_IS_PAUSED, false) ?: false
                val transportType = intent?.getStringExtra(EXTRA_TRANSPORT_TYPE)?.let { raw ->
                    try { TransportType.valueOf(raw) } catch (_: Exception) { lastTransportType }
                } ?: lastTransportType
                val endpoint = intent?.getStringExtra(EXTRA_ENDPOINT) ?: lastEndpoint
                val readWhenMinimized = intent?.getBooleanExtra(
                    EXTRA_READ_WHEN_MINIMIZED,
                    lastReadWhenMinimized
                ) ?: lastReadWhenMinimized
                val accentColor = intent?.getIntExtra(EXTRA_ACCENT_COLOR, lastAccentColor) ?: lastAccentColor

                lastPcName = pcName
                lastTransportType = transportType
                lastEndpoint = endpoint
                lastReadWhenMinimized = readWhenMinimized
                lastAccentColor = accentColor

                val notification = buildNotification(
                    pcName = pcName,
                    isPaused = isPaused,
                    transportType = transportType,
                    endpoint = endpoint,
                    readWhenMinimized = readWhenMinimized,
                    accentColor = accentColor
                )
                startForegroundCompat(notification)
            }
        }

        return START_NOT_STICKY
    }

    private fun startForegroundCompat(notification: Notification) {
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

    private fun transportLabel(transportType: TransportType): String {
        return when (transportType) {
            TransportType.USB -> getString(R.string.transport_desc_usb)
            TransportType.BLUETOOTH -> getString(R.string.transport_desc_bluetooth)
            TransportType.WIFI_DIRECT -> getString(R.string.transport_desc_wifi_direct)
            TransportType.RELAY -> getString(R.string.pairing_relay)
            TransportType.TCP -> getString(R.string.transport_status_tcp)
        }
    }

    private fun transportVectorRes(transportType: TransportType): Int {
        return when (transportType) {
            TransportType.USB -> R.drawable.ic_transport_usb
            TransportType.BLUETOOTH -> R.drawable.ic_transport_bluetooth
            TransportType.WIFI_DIRECT -> R.drawable.ic_transport_wifi_direct
            TransportType.RELAY -> R.drawable.ic_transport_link
            TransportType.TCP -> R.drawable.ic_transport_wifi
        }
    }

    private fun formatEndpointSummary(transportType: TransportType, endpoint: String): String {
        val clean = endpoint.trim()
        return when (transportType) {
            TransportType.USB -> "USB-AOA"
            TransportType.RELAY -> {
                if (clean.isBlank()) {
                    getString(R.string.pairing_relay)
                } else {
                    try {
                        Uri.parse(clean).host?.takeIf { it.isNotBlank() } ?: clean
                    } catch (_: Exception) {
                        clean
                    }
                }
            }
            TransportType.WIFI_DIRECT -> clean.ifBlank { getString(R.string.transport_desc_wifi_direct) }
            TransportType.BLUETOOTH -> clean.ifBlank { getString(R.string.transport_desc_bluetooth) }
            TransportType.TCP -> clean.ifBlank { getString(R.string.transport_status_tcp) }
        }
    }

    private fun createTransportBadgeBitmap(transportType: TransportType, badgeColor: Int): Bitmap? {
        return try {
            val size = (resources.displayMetrics.density * 48f).toInt().coerceIn(72, 192)
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ColorUtils.blendARGB(0xFF141820.toInt(), badgeColor, 0.24f)
            }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = size * 0.045f
                color = ColorUtils.setAlphaComponent(badgeColor, 200)
            }
            val radius = size * 0.28f
            val inset = borderPaint.strokeWidth / 2f
            val rect = RectF(inset, inset, size - inset, size - inset)
            canvas.drawRoundRect(rect, radius, radius, bgPaint)
            canvas.drawRoundRect(rect, radius, radius, borderPaint)

            val drawable = ContextCompat.getDrawable(this, transportVectorRes(transportType))?.mutate()
            if (drawable != null) {
                val iconTint = ColorUtils.blendARGB(badgeColor, android.graphics.Color.WHITE, 0.35f)
                drawable.setTint(iconTint)
                val pad = (size * 0.23f).toInt()
                drawable.setBounds(pad, pad, size - pad, size - pad)
                drawable.draw(canvas)
            }
            bitmap
        } catch (_: Exception) {
            null
        }
    }

    private fun buildNotification(
        pcName: String,
        isPaused: Boolean,
        transportType: TransportType,
        endpoint: String,
        readWhenMinimized: Boolean,
        accentColor: Int
    ): Notification {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pauseIntent = Intent(this, BridgeForegroundService::class.java).apply {
            action = ACTION_TOGGLE_PAUSE
        }
        val pausePendingIntent = PendingIntent.getService(
            this,
            2,
            pauseIntent,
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

        val transportName = transportLabel(transportType)
        val endpointLabel = formatEndpointSummary(transportType, endpoint)
        val stateLabel = if (isPaused) {
            getString(R.string.notification_state_paused)
        } else {
            getString(R.string.notification_state_active)
        }
        val bgLabel = if (readWhenMinimized) {
            getString(R.string.notification_bg_on)
        } else {
            getString(R.string.notification_bg_off)
        }

        val effectiveColor = if (isPaused) AMBER_PAUSED else accentColor
        val largeIconBitmap = createTransportBadgeBitmap(transportType, effectiveColor)
        val expandedText = "$stateLabel • $endpointLabel\n$bgLabel"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("$pcName • $transportName")
            .setContentText("$stateLabel • $endpointLabel")
            .setSubText(bgLabel)
            .setSmallIcon(transportVectorRes(transportType))
            .setLargeIcon(largeIconBitmap)
            .setColor(effectiveColor)
            .setStyle(NotificationCompat.BigTextStyle().bigText(expandedText))
            .setContentIntent(contentPendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(
                if (isPaused) R.drawable.ic_symbols_play_arrow else R.drawable.ic_symbols_pause,
                if (isPaused) getString(R.string.action_resume) else getString(R.string.action_pause),
                pausePendingIntent
            )
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                getString(R.string.action_disconnect),
                stopPendingIntent
            )
            .build()
    }
}
