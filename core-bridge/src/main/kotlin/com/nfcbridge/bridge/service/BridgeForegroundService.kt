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
import com.nfcbridge.bridge.model.PcProfile
import com.nfcbridge.bridge.model.PcProfileRepository
import com.nfcbridge.bridge.transport.ConnectionState
import com.nfcbridge.bridge.transport.TransportType
import com.nfcbridge.ui.R
import com.nfcbridge.ui.settings.NfcBridgeLog

/**
 * Servicio en primer plano (Foreground Service) que mantiene la conexión con la PC y
 * el enlace de transcepción activo de forma continua cuando la app pasa a segundo plano.
 */
class BridgeForegroundService : Service() {

    companion object {
        const val CHANNEL_ID = "nfc_bridge_foreground_v2"
        private const val LEGACY_CHANNEL_ID = "nfc_bridge_foreground_channel"
        private const val LEGACY_EXPANDED_CHANNEL_ID = "nfc_bridge_foreground_expanded_v1"
        const val NOTIFICATION_ID = 45362

        const val ACTION_START = "com.nfcbridge.action.START"
        const val ACTION_STOP = "com.nfcbridge.action.STOP"
        const val ACTION_MARK_DISCONNECTED = "com.nfcbridge.action.MARK_DISCONNECTED"
        const val ACTION_MARK_SYNC_DISABLED = "com.nfcbridge.action.MARK_SYNC_DISABLED"
        const val ACTION_DISCONNECT_NOTIFICATION = "com.nfcbridge.action.DISCONNECT"
        const val ACTION_TOGGLE_PAUSE = "com.nfcbridge.action.TOGGLE_PAUSE"
        const val ACTION_RECONNECT_NOTIFICATION = "com.nfcbridge.action.RECONNECT"
        const val ACTION_ENABLE_SYNC_NOTIFICATION = "com.nfcbridge.action.ENABLE_SYNC"
        const val ACTION_PREV_PROFILE = "com.nfcbridge.action.PREV_PROFILE"
        const val ACTION_NEXT_PROFILE = "com.nfcbridge.action.NEXT_PROFILE"

        const val EXTRA_PC_NAME = "extra_pc_name"
        const val EXTRA_IS_PAUSED = "extra_is_paused"
        const val EXTRA_IS_CONNECTED = "extra_is_connected"
        const val EXTRA_SYNC_DISABLED = "extra_sync_disabled"
        const val EXTRA_PAUSE_REASON = "extra_pause_reason"
        const val EXTRA_TRANSPORT_TYPE = "extra_transport_type"
        const val EXTRA_ENDPOINT = "extra_endpoint"
        const val EXTRA_ACCENT_COLOR = "extra_accent_color"
        const val EXTRA_OPEN_SLEEP_MODE = "extra_open_sleep_mode"
        const val EXTRA_OS_TYPE = "extra_os_type"
        const val EXTRA_PROFILE_ID = "extra_profile_id"

        private const val DEFAULT_ACCENT = 0xFF3B82F6.toInt()
        private const val LED_GREEN = 0xFF10B981.toInt()
        private const val LED_RED = 0xFFEF4444.toInt()
        private const val AMBER_PAUSED = 0xFFF59E0B.toInt()

        @Volatile
        private var isServiceRunning: Boolean = false

        @Volatile
        private var lastIsConnected: Boolean = true

        @Volatile
        private var lastSyncDisabled: Boolean = false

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
            isConnected: Boolean = true
        ) {
            lastPcName = pcName
            lastTransportType = transportType
            lastEndpoint = endpoint
            lastIsConnected = isConnected
            lastSyncDisabled = false
            lastPauseReason = if (isConnected && isPaused) pauseReason else PauseReason.NONE
            lastAccentColor = accentColor
            lastOsType = osType
            lastProfileId = profileId

            val intent = Intent(context, BridgeForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_PC_NAME, pcName)
                putExtra(EXTRA_IS_CONNECTED, isConnected)
                putExtra(EXTRA_SYNC_DISABLED, false)
                putExtra(EXTRA_IS_PAUSED, isPaused)
                putExtra(EXTRA_PAUSE_REASON, lastPauseReason.name)
                putExtra(EXTRA_TRANSPORT_TYPE, transportType.name)
                putExtra(EXTRA_ENDPOINT, endpoint)
                putExtra(EXTRA_ACCENT_COLOR, accentColor)
                putExtra(EXTRA_OS_TYPE, osType.name)
                putExtra(EXTRA_PROFILE_ID, profileId)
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
                    "startService pc=$pcName connected=$isConnected os=${osType.name} transport=${transportType.name} paused=$isPaused"
                )
            } catch (e: Exception) {
                NfcBridgeLog.logError("FGS", "startService failed", e)
            }
        }

        fun showSyncDisabledNotification(
            context: Context,
            pcName: String = lastPcName,
            transportType: TransportType = lastTransportType,
            endpoint: String = lastEndpoint,
            accentColor: Int = lastAccentColor,
            osType: OsType = lastOsType,
            profileId: String = lastProfileId
        ) {
            if (!readKeepSyncDisabledPref(context)) {
                stopService(context)
                return
            }
            lastPcName = pcName
            lastTransportType = transportType
            lastEndpoint = endpoint
            lastIsConnected = false
            lastSyncDisabled = true
            lastPauseReason = PauseReason.NONE
            lastAccentColor = accentColor
            lastOsType = osType
            lastProfileId = profileId

            val intent = Intent(context, BridgeForegroundService::class.java).apply {
                action = ACTION_MARK_SYNC_DISABLED
                putExtra(EXTRA_PC_NAME, pcName)
                putExtra(EXTRA_SYNC_DISABLED, true)
                putExtra(EXTRA_TRANSPORT_TYPE, transportType.name)
                putExtra(EXTRA_ENDPOINT, endpoint)
                putExtra(EXTRA_ACCENT_COLOR, accentColor)
                putExtra(EXTRA_OS_TYPE, osType.name)
                putExtra(EXTRA_PROFILE_ID, profileId)
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
                isServiceRunning = true
            } catch (e: Exception) {
                NfcBridgeLog.logError("FGS", "showSyncDisabledNotification failed", e)
            }
        }

        fun handleDisconnectedEvent(context: Context) {
            if (!isServiceRunning) return
            val engine = BridgeSessionHolder.currentEngineOrNull()
            if (engine?.isBridgeSuspendedForLocalTools == true) {
                if (readKeepSyncDisabledPref(context)) {
                    showSyncDisabledNotification(context)
                } else {
                    stopService(context)
                }
                return
            }
            if (engine?.connectionState?.value is ConnectionState.Connecting) {
                return
            }
            if (!readKeepNotificationPref(context)) {
                stopService(context)
                return
            }
            lastIsConnected = false
            lastSyncDisabled = false
            lastPauseReason = PauseReason.NONE
            val intent = Intent(context, BridgeForegroundService::class.java).apply {
                action = ACTION_MARK_DISCONNECTED
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Exception) {
                NfcBridgeLog.logError("FGS", "handleDisconnectedEvent failed", e)
            }
        }

        fun stopService(context: Context) {
            if (!isServiceRunning) return
            isServiceRunning = false
            lastIsConnected = false
            lastSyncDisabled = false
            try {
                context.stopService(Intent(context, BridgeForegroundService::class.java))
            } catch (_: Exception) {}
        }

        fun syncPauseStateIfRunning(
            context: Context,
            isPaused: Boolean,
            pauseReason: PauseReason = if (isPaused) PauseReason.MANUAL else PauseReason.NONE
        ) {
            if (!isServiceRunning || !lastIsConnected) return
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
                isConnected = true
            )
        }

        fun syncConnectedProfileIfRunning(
            context: Context,
            profile: PcProfile,
            isPaused: Boolean,
            pauseReason: PauseReason = if (isPaused) PauseReason.MANUAL else PauseReason.NONE
        ) {
            if (!isServiceRunning) return
            startService(
                context = context,
                pcName = profile.name,
                isPaused = isPaused,
                pauseReason = pauseReason,
                transportType = profile.transportType,
                endpoint = formatProfileEndpoint(profile),
                accentColor = lastAccentColor,
                osType = profile.osType,
                profileId = profile.id,
                isConnected = true
            )
        }

        private fun formatProfileEndpoint(profile: PcProfile): String = when (profile.transportType) {
            TransportType.USB -> "USB-AOA"
            TransportType.TCP, TransportType.WIFI_DIRECT -> "${profile.lastUsedEndpoint}:${profile.lastPort}"
            TransportType.BLUETOOTH, TransportType.RELAY -> profile.lastUsedEndpoint
        }

        fun readKeepNotificationPref(context: Context): Boolean = try {
            context.getSharedPreferences("nfc_bridge_prefs", Context.MODE_PRIVATE)
                .getBoolean("keep_notification_on_disconnect", false)
        } catch (_: Exception) {
            false
        }

        fun readKeepSyncDisabledPref(context: Context): Boolean = try {
            val prefs = context.getSharedPreferences("nfc_bridge_prefs", Context.MODE_PRIVATE)
            prefs.getBoolean("keep_notification_on_disconnect", false) &&
                prefs.getBoolean("keep_notification_when_sync_disabled", false)
        } catch (_: Exception) {
            false
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        val initialPaused = lastIsConnected && lastPauseReason != PauseReason.NONE
        val initialNotification = buildNotification(
            pcName = lastPcName,
            isConnected = lastIsConnected,
            isPaused = initialPaused,
            pauseReason = lastPauseReason,
            transportType = lastTransportType,
            endpoint = lastEndpoint,
            accentColor = lastAccentColor,
            osType = lastOsType,
            profileId = lastProfileId
        )
        startForegroundCompat(initialNotification)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_DISCONNECT_NOTIFICATION -> {
                val keepOnDisconnect = readKeepNotificationPref(this)
                val wasConnected = lastIsConnected
                NfcBridgeLog.log("FGS", "Action DISCONNECT from notification (wasConnected=$wasConnected, keep=$keepOnDisconnect)")
                BridgeSessionHolder.currentEngineOrNull()?.disconnect()
                if (wasConnected && keepOnDisconnect) {
                    lastIsConnected = false
                    lastPauseReason = PauseReason.NONE
                    isServiceRunning = true
                    startForegroundCompat(
                        buildNotification(
                            pcName = lastPcName,
                            isConnected = false,
                            isPaused = false,
                            pauseReason = PauseReason.NONE,
                            transportType = lastTransportType,
                            endpoint = lastEndpoint,
                            accentColor = lastAccentColor,
                            osType = lastOsType,
                            profileId = lastProfileId
                        )
                    )
                } else {
                    isServiceRunning = false
                    lastIsConnected = false
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
                return START_NOT_STICKY
            }
            ACTION_STOP -> {
                isServiceRunning = false
                lastIsConnected = false
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_MARK_DISCONNECTED -> {
                val engine = BridgeSessionHolder.currentEngineOrNull()
                if (engine?.isBridgeSuspendedForLocalTools == true) {
                    if (readKeepSyncDisabledPref(this)) {
                        isServiceRunning = true
                        lastIsConnected = false
                        lastSyncDisabled = true
                        lastPauseReason = PauseReason.NONE
                        startForegroundCompat(
                            buildNotification(
                                pcName = lastPcName,
                                isConnected = false,
                                isPaused = false,
                                pauseReason = PauseReason.NONE,
                                transportType = lastTransportType,
                                endpoint = lastEndpoint,
                                accentColor = lastAccentColor,
                                osType = lastOsType,
                                profileId = lastProfileId,
                                syncDisabled = true
                            )
                        )
                    } else {
                        isServiceRunning = false
                        lastIsConnected = false
                        lastSyncDisabled = false
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    }
                    return START_NOT_STICKY
                }
                if (!readKeepNotificationPref(this)) {
                    isServiceRunning = false
                    lastIsConnected = false
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    return START_NOT_STICKY
                }
                isServiceRunning = true
                lastIsConnected = false
                lastSyncDisabled = false
                lastPauseReason = PauseReason.NONE
                startForegroundCompat(
                    buildNotification(
                        pcName = lastPcName,
                        isConnected = false,
                        isPaused = false,
                        pauseReason = PauseReason.NONE,
                        transportType = lastTransportType,
                        endpoint = lastEndpoint,
                        accentColor = lastAccentColor,
                        osType = lastOsType,
                        profileId = lastProfileId
                    )
                )
                return START_NOT_STICKY
            }
            ACTION_MARK_SYNC_DISABLED -> {
                if (!readKeepSyncDisabledPref(this)) {
                    isServiceRunning = false
                    lastIsConnected = false
                    lastSyncDisabled = false
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    return START_NOT_STICKY
                }
                val pcName = intent.getStringExtra(EXTRA_PC_NAME) ?: lastPcName
                val transportType = intent.getStringExtra(EXTRA_TRANSPORT_TYPE)?.let { raw ->
                    try { TransportType.valueOf(raw) } catch (_: Exception) { lastTransportType }
                } ?: lastTransportType
                val endpoint = intent.getStringExtra(EXTRA_ENDPOINT) ?: lastEndpoint
                val accentColor = intent.getIntExtra(EXTRA_ACCENT_COLOR, lastAccentColor)
                val osType = intent.getStringExtra(EXTRA_OS_TYPE)?.let { raw ->
                    try { OsType.valueOf(raw) } catch (_: Exception) { lastOsType }
                } ?: lastOsType
                val profileId = intent.getStringExtra(EXTRA_PROFILE_ID) ?: lastProfileId

                lastPcName = pcName
                lastTransportType = transportType
                lastEndpoint = endpoint
                lastAccentColor = accentColor
                lastOsType = osType
                lastProfileId = profileId
                lastIsConnected = false
                lastSyncDisabled = true
                lastPauseReason = PauseReason.NONE
                isServiceRunning = true

                startForegroundCompat(
                    buildNotification(
                        pcName = pcName,
                        isConnected = false,
                        isPaused = false,
                        pauseReason = PauseReason.NONE,
                        transportType = transportType,
                        endpoint = endpoint,
                        accentColor = accentColor,
                        osType = osType,
                        profileId = profileId,
                        syncDisabled = true
                    )
                )
                return START_NOT_STICKY
            }
            ACTION_ENABLE_SYNC_NOTIFICATION -> {
                NfcBridgeLog.log("FGS", "Action ENABLE_SYNC from notification")
                lastSyncDisabled = false
                BridgeSessionHolder.onEnableSyncRequested?.invoke()
                val engine = BridgeSessionHolder.currentEngineOrNull()
                val active = engine?.profileRepository?.activeProfile?.value
                    ?: if (lastProfileId.isNotBlank()) {
                        engine?.profileRepository?.savedProfiles?.value?.firstOrNull { it.id == lastProfileId }
                    } else null
                if (active != null && engine != null) {
                    isServiceRunning = true
                    startForegroundCompat(
                        buildNotification(
                            pcName = active.name,
                            isConnected = engine.connectionState.value is ConnectionState.Connected,
                            isPaused = engine.isPaused.value,
                            pauseReason = engine.pauseReason.value,
                            transportType = active.transportType,
                            endpoint = formatProfileEndpoint(active),
                            accentColor = lastAccentColor,
                            osType = active.osType,
                            profileId = active.id,
                            syncDisabled = false
                        )
                    )
                }
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_PAUSE -> {
                val engine = BridgeSessionHolder.currentEngineOrNull()
                if (engine != null && lastIsConnected) {
                    NfcBridgeLog.log("FGS", "Action TOGGLE_PAUSE from notification")
                    val nextPaused = !engine.isPaused.value
                    engine.setPaused(nextPaused)
                    lastPauseReason = if (engine.isPaused.value) engine.pauseReason.value else PauseReason.NONE
                    startForegroundCompat(
                        buildNotification(
                            pcName = lastPcName,
                            isConnected = true,
                            isPaused = engine.isPaused.value,
                            pauseReason = engine.pauseReason.value,
                            transportType = lastTransportType,
                            endpoint = lastEndpoint,
                            accentColor = lastAccentColor,
                            osType = lastOsType,
                            profileId = lastProfileId
                        )
                    )
                }
                return START_NOT_STICKY
            }
            ACTION_RECONNECT_NOTIFICATION -> {
                NfcBridgeLog.log("FGS", "Action RECONNECT from notification")
                val engine = BridgeSessionHolder.currentEngineOrNull()
                if (engine != null && engine.isBridgeSuspendedForLocalTools) {
                    NfcBridgeLog.log("FGS", "Reconnect ignored because Sync mode is OFF in Tools")
                    isServiceRunning = false
                    lastIsConnected = false
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    return START_NOT_STICKY
                }
                val active = engine?.profileRepository?.activeProfile?.value
                    ?: if (lastProfileId.isNotBlank()) {
                        engine?.profileRepository?.savedProfiles?.value?.firstOrNull { it.id == lastProfileId }
                    } else null
                if (engine != null && active != null) {
                    isServiceRunning = true
                    startForegroundCompat(
                        buildNotification(
                            pcName = active.name,
                            isConnected = false,
                            isPaused = true,
                            pauseReason = PauseReason.NONE,
                            transportType = active.transportType,
                            endpoint = lastEndpoint,
                            accentColor = lastAccentColor,
                            osType = active.osType,
                            profileId = active.id,
                            overrideStateText = getString(R.string.notification_state_reconnecting),
                            reconnecting = true
                        )
                    )
                    engine.connectToProfile(active)
                }
                return START_NOT_STICKY
            }
            ACTION_PREV_PROFILE, ACTION_NEXT_PROFILE -> {
                val engine = BridgeSessionHolder.currentEngineOrNull()
                if (engine != null && engine.isBridgeSuspendedForLocalTools) {
                    NfcBridgeLog.log("FGS", "Profile switch ignored because Sync mode is OFF in Tools")
                    isServiceRunning = false
                    lastIsConnected = false
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    return START_NOT_STICKY
                }
                val nav = resolveProfileNavTargets(lastProfileId)
                val target = if (intent.action == ACTION_PREV_PROFILE) nav.prevMoreRecent else nav.nextOlder
                if (engine != null && target != null) {
                    val endpointSummary = formatProfileEndpoint(target)
                    val shouldConnect = lastIsConnected ||
                        engine.connectionState.value is ConnectionState.Connected ||
                        engine.connectionState.value is ConnectionState.Connecting
                    lastPcName = target.name
                    lastTransportType = target.transportType
                    lastEndpoint = endpointSummary
                    lastOsType = target.osType
                    lastProfileId = target.id
                    lastPauseReason = PauseReason.NONE
                    isServiceRunning = true
                    if (shouldConnect) {
                        lastIsConnected = false
                        NfcBridgeLog.log("FGS", "Profile switch (${intent.action}) -> connecting to ${target.name} (${target.id})")
                        startForegroundCompat(
                            buildNotification(
                                pcName = target.name,
                                isConnected = false,
                                isPaused = true,
                                pauseReason = PauseReason.NONE,
                                transportType = target.transportType,
                                endpoint = endpointSummary,
                                accentColor = lastAccentColor,
                                osType = target.osType,
                                profileId = target.id,
                                overrideStateText = getString(R.string.notification_state_reconnecting),
                                reconnecting = true
                            )
                        )
                        engine.connectToProfile(target, moveToTop = false)
                    } else {
                        NfcBridgeLog.log("FGS", "Profile switch (${intent.action}) -> selected ${target.name} (${target.id}) while disconnected")
                        engine.profileRepository.selectProfile(target.id, moveToTop = false)
                        startForegroundCompat(
                            buildNotification(
                                pcName = target.name,
                                isConnected = false,
                                isPaused = false,
                                pauseReason = PauseReason.NONE,
                                transportType = target.transportType,
                                endpoint = endpointSummary,
                                accentColor = lastAccentColor,
                                osType = target.osType,
                                profileId = target.id
                            )
                        )
                    }
                }
                return START_NOT_STICKY
            }
            ACTION_START, null -> {
                isServiceRunning = true
                val pcName = intent?.getStringExtra(EXTRA_PC_NAME) ?: lastPcName
                val isConnected = intent?.getBooleanExtra(EXTRA_IS_CONNECTED, lastIsConnected) ?: lastIsConnected
                val isPaused = isConnected && (intent?.getBooleanExtra(EXTRA_IS_PAUSED, false) ?: false)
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

                lastPcName = pcName
                lastIsConnected = isConnected
                lastTransportType = transportType
                lastEndpoint = endpoint
                lastPauseReason = if (isPaused) pauseReason else PauseReason.NONE
                lastAccentColor = accentColor
                lastOsType = osType
                lastProfileId = profileId

                startForegroundCompat(
                    buildNotification(
                        pcName = pcName,
                        isConnected = isConnected,
                        isPaused = isPaused,
                        pauseReason = lastPauseReason,
                        transportType = transportType,
                        endpoint = endpoint,
                        accentColor = accentColor,
                        osType = osType,
                        profileId = profileId
                    )
                )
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
        lastIsConnected = false
        BridgeSessionHolder.currentEngineOrNull()?.stop()
        BridgeSessionHolder.requestTileUpdate(this)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        isServiceRunning = false
        lastIsConnected = false
        BridgeSessionHolder.requestTileUpdate(this)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            runCatching { manager.deleteNotificationChannel(LEGACY_CHANNEL_ID) }
            runCatching { manager.deleteNotificationChannel(LEGACY_EXPANDED_CHANNEL_ID) }
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setSound(null, null)
                enableVibration(false)
                enableLights(false)
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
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

    private val notifBitmapCache = android.util.LruCache<String, Bitmap>(32)

    private fun renderTintedVectorBitmap(drawableRes: Int, sizeDp: Float, tintColor: Int): Bitmap? {
        val cacheKey = "vec:$drawableRes:$sizeDp:$tintColor"
        notifBitmapCache.get(cacheKey)?.let { return it }
        return try {
            val sizePx = (resources.displayMetrics.density * sizeDp).toInt().coerceIn(24, 192)
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val drawable = ContextCompat.getDrawable(this, drawableRes)?.mutate() ?: return null
            drawable.setTint(tintColor)
            drawable.setBounds(0, 0, sizePx, sizePx)
            drawable.draw(canvas)
            notifBitmapCache.put(cacheKey, bitmap)
            bitmap
        } catch (_: Exception) {
            null
        }
    }

    private fun renderLedDotBitmap(sizeDp: Float, ledColor: Int): Bitmap? {
        val cacheKey = "led:$sizeDp:$ledColor"
        notifBitmapCache.get(cacheKey)?.let { return it }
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
            notifBitmapCache.put(cacheKey, bitmap)
            bitmap
        } catch (_: Exception) {
            null
        }
    }

    private data class ProfileNavTargets(
        val prevMoreRecent: PcProfile?,
        val nextOlder: PcProfile?
    )

    private fun resolveProfileNavTargets(currentProfileId: String): ProfileNavTargets {
        val engine = BridgeSessionHolder.currentEngineOrNull() ?: return ProfileNavTargets(null, null)
        val saved = engine.profileRepository.savedProfiles.value
            .filter { it.transportType != TransportType.USB }
        if (saved.isEmpty()) return ProfileNavTargets(null, null)
        val active = engine.profileRepository.activeProfile.value
        val effectiveId = (active?.id ?: currentProfileId).trim()
        if (effectiveId == PcProfileRepository.EPHEMERAL_USB_PROFILE_ID || active?.transportType == TransportType.USB) {
            return ProfileNavTargets(prevMoreRecent = null, nextOlder = saved.firstOrNull())
        }
        val idx = saved.indexOfFirst { it.id == effectiveId }
        if (idx == -1) {
            return ProfileNavTargets(prevMoreRecent = null, nextOlder = saved.firstOrNull())
        }
        return ProfileNavTargets(
            prevMoreRecent = saved.getOrNull(idx - 1),
            nextOlder = saved.getOrNull(idx + 1)
        )
    }

    private fun buildNotification(
        pcName: String,
        isConnected: Boolean,
        isPaused: Boolean,
        pauseReason: PauseReason,
        transportType: TransportType,
        endpoint: String,
        accentColor: Int,
        osType: OsType = OsType.WINDOWS,
        profileId: String = "",
        overrideStateText: String? = null,
        reconnecting: Boolean = false,
        syncDisabled: Boolean = false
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

        val enableSyncIntent = Intent(this, BridgeForegroundService::class.java).apply {
            action = ACTION_ENABLE_SYNC_NOTIFICATION
        }
        val enableSyncPendingIntent = PendingIntent.getService(
            this,
            8,
            enableSyncIntent,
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

        val dismissIntent = Intent(this, BridgeForegroundService::class.java).apply {
            action = ACTION_STOP
        }
        val dismissPendingIntent = PendingIntent.getService(
            this,
            5,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prevProfileIntent = Intent(this, BridgeForegroundService::class.java).apply {
            action = ACTION_PREV_PROFILE
        }
        val prevProfilePendingIntent = PendingIntent.getService(
            this,
            6,
            prevProfileIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val nextProfileIntent = Intent(this, BridgeForegroundService::class.java).apply {
            action = ACTION_NEXT_PROFILE
        }
        val nextProfilePendingIntent = PendingIntent.getService(
            this,
            7,
            nextProfileIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val transportName = transportLabel(transportType)
        val endpointLabel = formatEndpointSummary(transportType, endpoint)
        val stateLabel = overrideStateText ?: when {
            syncDisabled -> getString(R.string.notification_state_sync_disabled)
            !isConnected -> getString(R.string.notification_state_disconnected)
            !isPaused -> getString(R.string.notification_state_active)
            else -> when (pauseReason) {
                PauseReason.MINIMIZED -> getString(R.string.notification_state_paused_minimized)
                PauseReason.SCREEN_LOCKED -> getString(R.string.notification_state_paused_locked)
                PauseReason.NFC_DISABLED -> getString(R.string.notification_state_paused_nfc)
                PauseReason.MANUAL, PauseReason.NONE -> getString(R.string.notification_state_paused)
            }
        }

        val effectiveColor = when {
            reconnecting || isPaused -> AMBER_PAUSED
            syncDisabled -> 0xFF6B7280.toInt()
            !isConnected -> LED_RED
            else -> accentColor
        }

        val isDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val primaryColor = if (isDark) 0xFFFFFFFF.toInt() else 0xFF141418.toInt()
        val secondaryColor = if (isDark) 0xFFA8A8B3.toInt() else 0xFF5A5A64.toInt()
        val mutedColor = if (isDark) 0xFF90909A.toInt() else 0xFF6B6B76.toInt()
        val disabledTint = ColorUtils.setAlphaComponent(mutedColor, 95)

        val ledColor = when {
            reconnecting || isPaused -> AMBER_PAUSED
            syncDisabled -> mutedColor
            !isConnected -> LED_RED
            else -> LED_GREEN
        }
        val statusColor = when {
            reconnecting || isPaused -> AMBER_PAUSED
            syncDisabled -> mutedColor
            !isConnected -> LED_RED
            else -> mutedColor
        }
        val subtitleText = formatRichSubtitle(endpointLabel, profileId)

        val osIconBitmap = renderTintedVectorBitmap(osVectorRes(osType), 36f, primaryColor)
        val ledDotBitmap = renderLedDotBitmap(9f, ledColor)
        val transportBitmap = renderTintedVectorBitmap(transportVectorRes(transportType), 22f, secondaryColor)
        val sleepBitmap = renderTintedVectorBitmap(
            R.drawable.ic_symbols_bedtime,
            22f,
            if (isConnected) primaryColor else disabledTint
        )
        val pauseBitmap = renderTintedVectorBitmap(
            if (isPaused) R.drawable.ic_symbols_play_arrow else R.drawable.ic_symbols_pause,
            28f,
            when {
                !isConnected -> disabledTint
                isPaused -> AMBER_PAUSED
                else -> primaryColor
            }
        )
        val reconnectBitmap = renderTintedVectorBitmap(R.drawable.ic_symbols_refresh, 24f, primaryColor)
        val syncBitmap = renderTintedVectorBitmap(R.drawable.ic_symbols_sync, 24f, primaryColor)
        val disconnectBitmap = renderTintedVectorBitmap(R.drawable.ic_symbols_power_settings_new, 22f, primaryColor)

        val navTargets = resolveProfileNavTargets(profileId)
        val canGoMoreRecent = navTargets.prevMoreRecent != null
        val canGoOlder = navTargets.nextOlder != null
        val prevProfileBitmap = renderTintedVectorBitmap(
            R.drawable.ic_symbols_skip_previous,
            24f,
            if (canGoMoreRecent) primaryColor else disabledTint
        )
        val nextProfileBitmap = renderTintedVectorBitmap(
            R.drawable.ic_symbols_skip_next,
            24f,
            if (canGoOlder) primaryColor else disabledTint
        )

        val expandedActionBitmap = when {
            isConnected -> disconnectBitmap
            syncDisabled -> syncBitmap
            else -> reconnectBitmap
        }
        val expandedActionIntent = when {
            isConnected -> stopPendingIntent
            syncDisabled -> enableSyncPendingIntent
            else -> reconnectPendingIntent
        }

        val expandedView = RemoteViews(packageName, BridgeR.layout.notification_bridge_expanded).apply {
            setTextViewText(BridgeR.id.notif_pc_name, pcName)
            setTextColor(BridgeR.id.notif_pc_name, primaryColor)
            setTextViewText(BridgeR.id.notif_subtitle, subtitleText)
            setTextColor(BridgeR.id.notif_subtitle, secondaryColor)
            setTextViewText(BridgeR.id.notif_status_text, stateLabel)
            setTextColor(BridgeR.id.notif_status_text, statusColor)
            setTextViewText(BridgeR.id.notif_transport_text, transportName)
            setTextColor(BridgeR.id.notif_transport_text, mutedColor)

            if (osIconBitmap != null) setImageViewBitmap(BridgeR.id.notif_os_icon, osIconBitmap)
            if (ledDotBitmap != null) setImageViewBitmap(BridgeR.id.notif_led_dot, ledDotBitmap)
            if (transportBitmap != null) setImageViewBitmap(BridgeR.id.notif_transport_icon, transportBitmap)
            if (sleepBitmap != null) setImageViewBitmap(BridgeR.id.notif_btn_sleep, sleepBitmap)
            if (prevProfileBitmap != null) setImageViewBitmap(BridgeR.id.notif_btn_prev_profile, prevProfileBitmap)
            if (pauseBitmap != null) setImageViewBitmap(BridgeR.id.notif_btn_pause, pauseBitmap)
            if (nextProfileBitmap != null) setImageViewBitmap(BridgeR.id.notif_btn_next_profile, nextProfileBitmap)
            if (expandedActionBitmap != null) setImageViewBitmap(BridgeR.id.notif_btn_action, expandedActionBitmap)

            setOnClickPendingIntent(
                BridgeR.id.notif_btn_sleep,
                if (isConnected) (sleepPendingIntent ?: contentPendingIntent) else contentPendingIntent
            )
            if (canGoMoreRecent) {
                setOnClickPendingIntent(BridgeR.id.notif_btn_prev_profile, prevProfilePendingIntent)
            }
            setOnClickPendingIntent(
                BridgeR.id.notif_btn_pause,
                if (isConnected) pausePendingIntent else contentPendingIntent
            )
            if (canGoOlder) {
                setOnClickPendingIntent(BridgeR.id.notif_btn_next_profile, nextProfilePendingIntent)
            }
            setOnClickPendingIntent(BridgeR.id.notif_btn_action, expandedActionIntent)
        }

        // Vista compacta (sin mantener presionado): SIN botón de desconectar.
        // En pausa automática o desconexión reemplaza ID • IP por el motivo/estado;
        // en pausa manual mantiene ID • IP junto al LED ámbar y botón Reanudar.
        val collapsedPrimaryBitmap = when {
            isConnected -> pauseBitmap
            syncDisabled -> syncBitmap
            else -> reconnectBitmap
        }
        val collapsedPrimaryIntent = when {
            isConnected -> pausePendingIntent
            syncDisabled -> enableSyncPendingIntent
            else -> reconnectPendingIntent
        }
        val isAutoPause = isConnected && isPaused && pauseReason != PauseReason.MANUAL && pauseReason != PauseReason.NONE
        val collapsedSubtitle = when {
            reconnecting -> getString(R.string.notification_state_reconnecting)
            syncDisabled -> getString(R.string.notification_state_sync_disabled)
            !isConnected -> getString(R.string.notification_state_disconnected)
            isAutoPause -> stateLabel
            else -> subtitleText
        }
        val collapsedSubtitleColor = when {
            reconnecting || isAutoPause -> AMBER_PAUSED
            syncDisabled -> mutedColor
            !isConnected -> LED_RED
            else -> secondaryColor
        }

        val collapsedView = RemoteViews(packageName, BridgeR.layout.notification_bridge_collapsed).apply {
            setTextViewText(BridgeR.id.notif_pc_name, pcName)
            setTextColor(BridgeR.id.notif_pc_name, primaryColor)
            setTextViewText(BridgeR.id.notif_subtitle, collapsedSubtitle)
            setTextColor(BridgeR.id.notif_subtitle, collapsedSubtitleColor)

            if (osIconBitmap != null) setImageViewBitmap(BridgeR.id.notif_os_icon, osIconBitmap)
            if (ledDotBitmap != null) setImageViewBitmap(BridgeR.id.notif_led_dot, ledDotBitmap)
            if (collapsedPrimaryBitmap != null) setImageViewBitmap(BridgeR.id.notif_btn_primary, collapsedPrimaryBitmap)
            if (transportBitmap != null) setImageViewBitmap(BridgeR.id.notif_transport_icon, transportBitmap)

            setOnClickPendingIntent(BridgeR.id.notif_btn_primary, collapsedPrimaryIntent)
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("$pcName • $transportName")
            .setContentText("$stateLabel • $subtitleText")
            .setSmallIcon(if (syncDisabled) R.drawable.ic_symbols_sync_disabled else transportVectorRes(transportType))
            .setColor(effectiveColor)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setSortKey("00")
            .setSilent(true)
            .setCustomContentView(collapsedView)
            .setCustomBigContentView(expandedView)
            .setContentIntent(contentPendingIntent)
            .setOngoing(isConnected)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)

        if (!isConnected && !reconnecting) {
            builder.setDeleteIntent(dismissPendingIntent)
        }

        return builder.build()
    }
}
