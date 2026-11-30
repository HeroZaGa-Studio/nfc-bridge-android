package com.nfcbridge.bridge.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.nfcbridge.bridge.BridgeSessionHolder
import com.nfcbridge.bridge.PauseReason
import com.nfcbridge.bridge.R as BridgeR
import com.nfcbridge.bridge.model.OsType
import com.nfcbridge.bridge.model.PcProfileRepository
import com.nfcbridge.bridge.transport.TransportType
import com.nfcbridge.ui.R
import com.nfcbridge.ui.settings.NfcBridgeLog

/**
 * Servicio en primer plano (Foreground Service) que mantiene la conexión con la PC y
 * el enlace de transcepción activo de forma continua cuando la app pasa a segundo plano.
 */
class BridgeForegroundService : Service() {

    companion object {
        const val CHANNEL_ID = "nfc_bridge_foreground_channel"
        const val CHANNEL_ID_EXPANDED = "nfc_bridge_foreground_expanded_v1"
        const val NOTIFICATION_ID = 45362

        const val ACTION_START = "com.nfcbridge.action.START"
        const val ACTION_STOP = "com.nfcbridge.action.STOP"
        const val ACTION_DISCONNECT_NOTIFICATION = "com.nfcbridge.action.DISCONNECT"
        const val ACTION_TOGGLE_PAUSE = "com.nfcbridge.action.TOGGLE_PAUSE"
        const val ACTION_RECONNECT_NOTIFICATION = "com.nfcbridge.action.RECONNECT"

        const val EXTRA_PC_NAME = "extra_pc_name"
        const val EXTRA_IS_PAUSED = "extra_is_paused"
        const val EXTRA_PAUSE_REASON = "extra_pause_reason"
        const val EXTRA_TRANSPORT_TYPE = "extra_transport_type"
        const val EXTRA_ENDPOINT = "extra_endpoint"
        const val EXTRA_ACCENT_COLOR = "extra_accent_color"
        const val EXTRA_OPEN_SLEEP_MODE = "extra_open_sleep_mode"
        const val EXTRA_OS_TYPE = "extra_os_type"
        const val EXTRA_PROFILE_ID = "extra_profile_id"
        const val EXTRA_EXPANDED_NOTIFICATION = "extra_expanded_notification"

        private const val DEFAULT_ACCENT = 0xFF3B82F6.toInt()
        private const val LED_GREEN = 0xFF10B981.toInt()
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
        private var lastPauseReason: PauseReason = PauseReason.NONE

        @Volatile
        private var lastAccentColor: Int = DEFAULT_ACCENT

        @Volatile
        private var lastOsType: OsType = OsType.WINDOWS

        @Volatile
        private var lastProfileId: String = ""

        fun startService(
            context: Context,
            pcName: String = "PC",
            isPaused: Boolean = false,
            pauseReason: PauseReason = if (isPaused) PauseReason.MANUAL else PauseReason.NONE,
            transportType: TransportType = TransportType.TCP,
            endpoint: String = "",
            accentColor: Int = DEFAULT_ACCENT,
            osType: OsType = lastOsType,
            profileId: String = lastProfileId,
            expandedNotification: Boolean? = null
        ) {
            lastPcName = pcName
            lastTransportType = transportType
            lastEndpoint = endpoint
            lastPauseReason = if (isPaused) pauseReason else PauseReason.NONE
            lastAccentColor = accentColor
            lastOsType = osType
            lastProfileId = profileId

            val resolvedExpanded = expandedNotification ?: readExpandedPref(context)

            val intent = Intent(context, BridgeForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_PC_NAME, pcName)
                putExtra(EXTRA_IS_PAUSED, isPaused)
                putExtra(EXTRA_PAUSE_REASON, lastPauseReason.name)
                putExtra(EXTRA_TRANSPORT_TYPE, transportType.name)
                putExtra(EXTRA_ENDPOINT, endpoint)
                putExtra(EXTRA_ACCENT_COLOR, accentColor)
                putExtra(EXTRA_OS_TYPE, osType.name)
                putExtra(EXTRA_PROFILE_ID, profileId)
                putExtra(EXTRA_EXPANDED_NOTIFICATION, resolvedExpanded)
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
                isServiceRunning = true
                NfcBridgeLog.log(
                    "FGS",
                    "startService pc=$pcName os=${osType.name} transport=${transportType.name} paused=$isPaused reason=${lastPauseReason.name} expanded=$resolvedExpanded"
                )
            } catch (e: Exception) {
                NfcBridgeLog.logError("FGS", "startService failed", e)
            }
        }

        fun stopService(context: Context) {
            if (!isServiceRunning) return
            isServiceRunning = false
            try {
                context.stopService(Intent(context, BridgeForegroundService::class.java))
            } catch (_: Exception) {}
        }

        fun syncPauseStateIfRunning(
            context: Context,
            isPaused: Boolean,
            pauseReason: PauseReason = if (isPaused) PauseReason.MANUAL else PauseReason.NONE
        ) {
            if (!isServiceRunning) return
            startService(
                context = context,
                pcName = lastPcName,
                isPaused = isPaused,
                pauseReason = pauseReason,
                transportType = lastTransportType,
                endpoint = lastEndpoint,
                accentColor = lastAccentColor,
                osType = lastOsType,
                profileId = lastProfileId,
                expandedNotification = readExpandedPref(context)
            )
        }

        private fun readExpandedPref(context: Context): Boolean = try {
            context.getSharedPreferences("nfc_bridge_prefs", Context.MODE_PRIVATE)
                .getBoolean("expanded_notification", false)
        } catch (_: Exception) {
            false
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        // Garantiza contrato Android 8+ incluso si stopService llega milisegundos tras startForegroundService
        val initialPaused = lastPauseReason != PauseReason.NONE
        val initialNotification = buildNotification(
            pcName = lastPcName,
            isPaused = initialPaused,
            pauseReason = lastPauseReason,
            transportType = lastTransportType,
            endpoint = lastEndpoint,
            accentColor = lastAccentColor,
            osType = lastOsType,
            profileId = lastProfileId,
            expandedNotification = readExpandedPref(this)
        )
        startForegroundCompat(initialNotification)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_DISCONNECT_NOTIFICATION -> {
                NfcBridgeLog.log("FGS", "Action DISCONNECT from notification")
                isServiceRunning = false
                BridgeSessionHolder.currentEngineOrNull()?.disconnect()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_STOP -> {
                isServiceRunning = false
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_PAUSE -> {
                NfcBridgeLog.log("FGS", "Action TOGGLE_PAUSE from notification")
                val engine = BridgeSessionHolder.currentEngineOrNull()
                if (engine != null) {
                    val nextPaused = !engine.isPaused.value
                    engine.setPaused(nextPaused)
                    lastPauseReason = if (engine.isPaused.value) engine.pauseReason.value else PauseReason.NONE
                    val notification = buildNotification(
                        pcName = lastPcName,
                        isPaused = engine.isPaused.value,
                        pauseReason = engine.pauseReason.value,
                        transportType = lastTransportType,
                        endpoint = lastEndpoint,
                        accentColor = lastAccentColor,
                        osType = lastOsType,
                        profileId = lastProfileId,
                        expandedNotification = readExpandedPref(this)
                    )
                    startForegroundCompat(notification)
                }
                return START_NOT_STICKY
            }
            ACTION_RECONNECT_NOTIFICATION -> {
                NfcBridgeLog.log("FGS", "Action RECONNECT from notification")
                val engine = BridgeSessionHolder.currentEngineOrNull()
                val active = engine?.profileRepository?.activeProfile?.value
                if (engine != null && active != null) {
                    val notification = buildNotification(
                        pcName = active.name,
                        isPaused = true,
                        pauseReason = PauseReason.NONE,
                        transportType = active.transportType,
                        endpoint = lastEndpoint,
                        accentColor = lastAccentColor,
                        osType = active.osType,
                        profileId = active.id,
                        expandedNotification = readExpandedPref(this),
                        overrideStateText = getString(R.string.notification_state_reconnecting)
                    )
                    startForegroundCompat(notification)
                    engine.connectToProfile(active)
                }
                return START_NOT_STICKY
            }
            ACTION_START, null -> {
                isServiceRunning = true
                val pcName = intent?.getStringExtra(EXTRA_PC_NAME) ?: lastPcName
                val isPaused = intent?.getBooleanExtra(EXTRA_IS_PAUSED, false) ?: false
                val pauseReason = intent?.getStringExtra(EXTRA_PAUSE_REASON)?.let { raw ->
                    try { PauseReason.valueOf(raw) } catch (_: Exception) { PauseReason.MANUAL }
                } ?: if (isPaused) PauseReason.MANUAL else PauseReason.NONE
                val transportType = intent?.getStringExtra(EXTRA_TRANSPORT_TYPE)?.let { raw ->
                    try { TransportType.valueOf(raw) } catch (_: Exception) { lastTransportType }
                } ?: lastTransportType
                val endpoint = intent?.getStringExtra(EXTRA_ENDPOINT) ?: lastEndpoint
                val accentColor = intent?.getIntExtra(EXTRA_ACCENT_COLOR, lastAccentColor) ?: lastAccentColor
                val osType = intent?.getStringExtra(EXTRA_OS_TYPE)?.let { raw ->
                    try { OsType.valueOf(raw) } catch (_: Exception) { lastOsType }
                } ?: lastOsType
                val profileId = intent?.getStringExtra(EXTRA_PROFILE_ID) ?: lastProfileId
                val expanded = if (intent?.hasExtra(EXTRA_EXPANDED_NOTIFICATION) == true) {
                    intent.getBooleanExtra(EXTRA_EXPANDED_NOTIFICATION, false)
                } else {
                    readExpandedPref(this)
                }

                lastPcName = pcName
                lastTransportType = transportType
                lastEndpoint = endpoint
                lastPauseReason = if (isPaused) pauseReason else PauseReason.NONE
                lastAccentColor = accentColor
                lastOsType = osType
                lastProfileId = profileId

                val notification = buildNotification(
                    pcName = pcName,
                    isPaused = isPaused,
                    pauseReason = lastPauseReason,
                    transportType = transportType,
                    endpoint = endpoint,
                    accentColor = accentColor,
                    osType = osType,
                    profileId = profileId,
                    expandedNotification = expanded
                )
                startForegroundCompat(notification)
            }
        }

        return START_NOT_STICKY
    }

    private fun startForegroundCompat(notification: Notification) {
        try {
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
        } catch (t: Throwable) {
            NfcBridgeLog.logError("FGS", "startForegroundCompat error", t)
            try {
                startForeground(NOTIFICATION_ID, notification)
            } catch (_: Throwable) {}
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        isServiceRunning = false
        BridgeSessionHolder.currentEngineOrNull()?.stop()
        BridgeSessionHolder.requestTileUpdate(this)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        isServiceRunning = false
        BridgeSessionHolder.requestTileUpdate(this)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            val compactChannel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
            }
            val expandedChannel = NotificationChannel(
                CHANNEL_ID_EXPANDED,
                getString(R.string.notification_channel_expanded_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = getString(R.string.notification_channel_expanded_desc)
                setSound(null, null)
                enableVibration(false)
                enableLights(false)
                setShowBadge(false)
            }
            manager.createNotificationChannel(compactChannel)
            manager.createNotificationChannel(expandedChannel)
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

    private fun osVectorRes(osType: OsType): Int {
        return when (osType) {
            OsType.WINDOWS -> R.drawable.ic_brand_windows
            OsType.MACOS -> R.drawable.ic_brand_apple
            OsType.LINUX -> R.drawable.ic_symbols_terminal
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

    private fun formatRichSubtitle(
        transportType: TransportType,
        endpointLabel: String,
        profileId: String
    ): String {
        val cleanId = profileId.trim().takeUnless {
            it.isBlank() || it == PcProfileRepository.EPHEMERAL_USB_PROFILE_ID
        }
        return if (cleanId != null) {
            "$cleanId • $endpointLabel"
        } else {
            endpointLabel
        }
    }

    private fun renderTintedVectorBitmap(drawableRes: Int, sizeDp: Float, tintColor: Int): Bitmap? {
        return try {
            val sizePx = (resources.displayMetrics.density * sizeDp).toInt().coerceIn(24, 192)
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val drawable = ContextCompat.getDrawable(this, drawableRes)?.mutate() ?: return null
            drawable.setTint(tintColor)
            drawable.setBounds(0, 0, sizePx, sizePx)
            drawable.draw(canvas)
            bitmap
        } catch (_: Exception) {
            null
        }
    }

    private fun renderLedDotBitmap(sizeDp: Float, ledColor: Int): Bitmap? {
        return try {
            val sizePx = (resources.displayMetrics.density * sizeDp).toInt().coerceIn(12, 64)
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ColorUtils.setAlphaComponent(ledColor, 72)
            }
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = ledColor
            }
            val center = sizePx / 2f
            canvas.drawCircle(center, center, center, haloPaint)
            canvas.drawCircle(center, center, sizePx * 0.36f, dotPaint)
            bitmap
        } catch (_: Exception) {
            null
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
        pauseReason: PauseReason,
        transportType: TransportType,
        endpoint: String,
        accentColor: Int,
        osType: OsType = OsType.WINDOWS,
        profileId: String = "",
        expandedNotification: Boolean = false,
        overrideStateText: String? = null
    ): Notification {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val sleepLaunchIntent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            putExtra(EXTRA_OPEN_SLEEP_MODE, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val sleepPendingIntent = sleepLaunchIntent?.let {
            PendingIntent.getActivity(
                this,
                3,
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val pauseIntent = Intent(this, BridgeForegroundService::class.java).apply {
            action = ACTION_TOGGLE_PAUSE
        }
        val pausePendingIntent = PendingIntent.getService(
            this,
            2,
            pauseIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val reconnectIntent = Intent(this, BridgeForegroundService::class.java).apply {
            action = ACTION_RECONNECT_NOTIFICATION
        }
        val reconnectPendingIntent = PendingIntent.getService(
            this,
            4,
            reconnectIntent,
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
        val stateLabel = overrideStateText ?: if (!isPaused) {
            getString(R.string.notification_state_active)
        } else {
            when (pauseReason) {
                PauseReason.MINIMIZED -> getString(R.string.notification_state_paused_minimized)
                PauseReason.SCREEN_LOCKED -> getString(R.string.notification_state_paused_locked)
                PauseReason.NFC_DISABLED -> getString(R.string.notification_state_paused_nfc)
                PauseReason.MANUAL, PauseReason.NONE -> getString(R.string.notification_state_paused)
            }
        }
        val foregroundHint = getString(R.string.notification_subtext_foreground)
        val effectiveColor = if (isPaused) AMBER_PAUSED else accentColor

        if (expandedNotification) {
            return buildExpandedRichNotification(
                pcName = pcName,
                osType = osType,
                profileId = profileId,
                transportType = transportType,
                transportName = transportName,
                endpointLabel = endpointLabel,
                stateLabel = stateLabel,
                isPaused = isPaused,
                effectiveColor = effectiveColor,
                contentPendingIntent = contentPendingIntent,
                sleepPendingIntent = sleepPendingIntent,
                pausePendingIntent = pausePendingIntent,
                reconnectPendingIntent = reconnectPendingIntent,
                stopPendingIntent = stopPendingIntent
            )
        }

        val largeIconBitmap = createTransportBadgeBitmap(transportType, effectiveColor)
        val expandedText = "$stateLabel • $endpointLabel\n$foregroundHint"

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("$pcName • $transportName")
            .setContentText("$stateLabel • $endpointLabel")
            .setSubText(foregroundHint)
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

        if (sleepPendingIntent != null) {
            builder.addAction(
                R.drawable.ic_symbols_bedtime,
                getString(R.string.action_sleep_mode),
                sleepPendingIntent
            )
        }

        return builder
            .addAction(
                R.drawable.ic_symbols_power_settings_new,
                getString(R.string.action_disconnect),
                stopPendingIntent
            )
            .build()
    }

    private fun buildExpandedRichNotification(
        pcName: String,
        osType: OsType,
        profileId: String,
        transportType: TransportType,
        transportName: String,
        endpointLabel: String,
        stateLabel: String,
        isPaused: Boolean,
        effectiveColor: Int,
        contentPendingIntent: PendingIntent,
        sleepPendingIntent: PendingIntent?,
        pausePendingIntent: PendingIntent,
        reconnectPendingIntent: PendingIntent,
        stopPendingIntent: PendingIntent
    ): Notification {
        val isDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val primaryColor = if (isDark) 0xFFFFFFFF.toInt() else 0xFF141418.toInt()
        val secondaryColor = if (isDark) 0xFFA8A8B3.toInt() else 0xFF5A5A64.toInt()
        val mutedColor = if (isDark) 0xFF90909A.toInt() else 0xFF6B6B76.toInt()
        val ledColor = if (isPaused) AMBER_PAUSED else LED_GREEN
        val pauseControlColor = if (isPaused) AMBER_PAUSED else primaryColor
        val subtitleText = formatRichSubtitle(transportType, endpointLabel, profileId)

        val osIconBitmap = renderTintedVectorBitmap(osVectorRes(osType), 36f, primaryColor)
        val ledDotBitmap = renderLedDotBitmap(9f, ledColor)
        val transportBitmap = renderTintedVectorBitmap(transportVectorRes(transportType), 22f, secondaryColor)
        val sleepBitmap = renderTintedVectorBitmap(R.drawable.ic_symbols_bedtime, 22f, primaryColor)
        val pauseBitmap = renderTintedVectorBitmap(
            if (isPaused) R.drawable.ic_symbols_play_arrow else R.drawable.ic_symbols_pause,
            28f,
            pauseControlColor
        )
        val reconnectBitmap = renderTintedVectorBitmap(R.drawable.ic_symbols_sync, 22f, primaryColor)
        val disconnectBitmap = renderTintedVectorBitmap(R.drawable.ic_symbols_power_settings_new, 22f, primaryColor)

        val expandedView = RemoteViews(packageName, BridgeR.layout.notification_bridge_expanded).apply {
            setTextViewText(BridgeR.id.notif_pc_name, pcName)
            setTextColor(BridgeR.id.notif_pc_name, primaryColor)
            setTextViewText(BridgeR.id.notif_subtitle, subtitleText)
            setTextColor(BridgeR.id.notif_subtitle, secondaryColor)
            setTextViewText(BridgeR.id.notif_status_text, stateLabel)
            setTextColor(BridgeR.id.notif_status_text, if (isPaused) AMBER_PAUSED else mutedColor)
            setTextViewText(BridgeR.id.notif_transport_text, transportName)
            setTextColor(BridgeR.id.notif_transport_text, mutedColor)

            if (osIconBitmap != null) setImageViewBitmap(BridgeR.id.notif_os_icon, osIconBitmap)
            if (ledDotBitmap != null) setImageViewBitmap(BridgeR.id.notif_led_dot, ledDotBitmap)
            if (transportBitmap != null) setImageViewBitmap(BridgeR.id.notif_transport_icon, transportBitmap)
            if (sleepBitmap != null) setImageViewBitmap(BridgeR.id.notif_btn_sleep, sleepBitmap)
            if (pauseBitmap != null) setImageViewBitmap(BridgeR.id.notif_btn_pause, pauseBitmap)
            if (reconnectBitmap != null) setImageViewBitmap(BridgeR.id.notif_btn_reconnect, reconnectBitmap)
            if (disconnectBitmap != null) setImageViewBitmap(BridgeR.id.notif_btn_disconnect, disconnectBitmap)

            setOnClickPendingIntent(BridgeR.id.notif_btn_sleep, sleepPendingIntent ?: contentPendingIntent)
            setOnClickPendingIntent(BridgeR.id.notif_btn_pause, pausePendingIntent)
            setOnClickPendingIntent(BridgeR.id.notif_btn_reconnect, reconnectPendingIntent)
            setOnClickPendingIntent(BridgeR.id.notif_btn_disconnect, stopPendingIntent)
        }

        val collapsedView = RemoteViews(packageName, BridgeR.layout.notification_bridge_collapsed).apply {
            setTextViewText(BridgeR.id.notif_pc_name, pcName)
            setTextColor(BridgeR.id.notif_pc_name, primaryColor)
            setTextViewText(BridgeR.id.notif_subtitle, subtitleText)
            setTextColor(BridgeR.id.notif_subtitle, secondaryColor)

            if (osIconBitmap != null) setImageViewBitmap(BridgeR.id.notif_os_icon, osIconBitmap)
            if (ledDotBitmap != null) setImageViewBitmap(BridgeR.id.notif_led_dot, ledDotBitmap)
            if (pauseBitmap != null) setImageViewBitmap(BridgeR.id.notif_btn_pause, pauseBitmap)
            if (disconnectBitmap != null) setImageViewBitmap(BridgeR.id.notif_btn_disconnect, disconnectBitmap)
            if (transportBitmap != null) setImageViewBitmap(BridgeR.id.notif_transport_icon, transportBitmap)

            setOnClickPendingIntent(BridgeR.id.notif_btn_pause, pausePendingIntent)
            setOnClickPendingIntent(BridgeR.id.notif_btn_disconnect, stopPendingIntent)
        }

        return NotificationCompat.Builder(this, CHANNEL_ID_EXPANDED)
            .setContentTitle("$pcName • $transportName")
            .setContentText("$stateLabel • $subtitleText")
            .setSmallIcon(transportVectorRes(transportType))
            .setColor(effectiveColor)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setSortKey("00")
            .setSilent(true)
            .setCustomContentView(collapsedView)
            .setCustomBigContentView(expandedView)
            .setContentIntent(contentPendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }
}
