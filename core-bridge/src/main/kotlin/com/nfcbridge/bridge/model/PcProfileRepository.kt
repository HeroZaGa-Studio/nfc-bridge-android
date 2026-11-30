package com.nfcbridge.bridge.model

import android.content.Context
import android.content.SharedPreferences
import com.nfcbridge.bridge.transport.TransportType
import com.nfcbridge.ui.components.LedState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Gestor persistente en SharedPreferences de las computadoras emparejadas.
 * Carga las sesiones guardadas al iniciar y las almacena automáticamente.
 */
class PcProfileRepository(context: Context? = null) {

    private val prefs: SharedPreferences? = context?.getSharedPreferences("nfc_bridge_profiles_prefs", Context.MODE_PRIVATE)
    private val repoLock = Any()

    private val _savedProfiles = MutableStateFlow<List<PcProfile>>(emptyList())
    val savedProfiles: StateFlow<List<PcProfile>> = _savedProfiles.asStateFlow()

    private val _activeProfile = MutableStateFlow<PcProfile?>(null)
    val activeProfile: StateFlow<PcProfile?> = _activeProfile.asStateFlow()

    private val _lastUsbPcName = MutableStateFlow<String?>(null)
    val lastUsbPcName: StateFlow<String?> = _lastUsbPcName.asStateFlow()

    private var previousProfileBeforeUsb: PcProfile? = null

    private val pendingRevocations = linkedSetOf<String>()

    init {
        loadFromPrefs()
    }

    private fun loadFromPrefs() {
        prefs?.getStringSet("pending_revoked_entries", emptySet())
            ?.let { pendingRevocations.addAll(it) }
        val raw = prefs?.getString("saved_profiles_json", null) ?: return
        try {
            val list = mutableListOf<PcProfile>()
            val matches = Regex("""\{[^{}]+\}""").findAll(raw)
            for (m in matches) {
                val p = deserializeProfile(m.value)
                if (p != null && p.transportType != TransportType.USB) {
                    list.add(p)
                }
            }
            _savedProfiles.value = list
            val activeId = prefs.getString("active_profile_id", null)
            _activeProfile.value = list.find { it.id == activeId } ?: list.firstOrNull()
        } catch (_: Exception) {}
    }

    private fun persistProfiles() {
        val p = prefs ?: return
        val nonUsbProfiles = _savedProfiles.value.filter { it.transportType != TransportType.USB }
        val jsonArray = nonUsbProfiles.joinToString(prefix = "[", postfix = "]") { serializeProfile(it) }
        p.edit()
            .putString("saved_profiles_json", jsonArray)
            .putString("active_profile_id", _activeProfile.value?.id)
            .apply()
    }

    fun queuePendingRevocation(pcName: String, deviceId: String) {
        val key = "${pcName.trim().lowercase()}|${deviceId.trim()}"
        if (pcName.isBlank() || deviceId.isBlank()) return
        synchronized(repoLock) {
            if (pendingRevocations.add(key)) {
                prefs?.edit()?.putStringSet("pending_revoked_entries", pendingRevocations.toSet())?.apply()
            }
        }
    }

    fun getPendingRevocations(pcName: String): List<String> {
        val prefix = "${pcName.trim().lowercase()}|"
        return synchronized(repoLock) {
            pendingRevocations
                .filter { it.startsWith(prefix) }
                .map { it.removePrefix(prefix) }
                .filter { it.isNotBlank() }
        }
    }

    fun clearPendingRevocations(pcName: String, sentIds: Collection<String>) {
        val prefix = "${pcName.trim().lowercase()}|"
        synchronized(repoLock) {
            var changed = false
            for (id in sentIds) {
                if (pendingRevocations.remove("$prefix$id")) {
                    changed = true
                }
            }
            if (changed) {
                prefs?.edit()?.putStringSet("pending_revoked_entries", pendingRevocations.toSet())?.apply()
            }
        }
    }

    private fun serializeProfile(p: PcProfile): String {
        val safeName = p.name.replace("\\", "\\\\").replace("\"", "\\\"")
        val safeEndpoint = p.lastUsedEndpoint.replace("\\", "\\\\").replace("\"", "\\\"")
        val safeToken = p.tokenPin.replace("\\", "\\\\").replace("\"", "\\\"")
        return """{"id":"${p.id}","name":"$safeName","osType":"${p.osType.name}","endpoint":"$safeEndpoint","port":${p.lastPort},"transport":"${p.transportType.name}","token":"$safeToken","customName":${p.isCustomName}}"""
    }

    private fun deserializeProfile(json: String): PcProfile? {
        val id = ID_REGEX.find(json)?.groupValues?.getOrNull(1) ?: return null
        val name = NAME_REGEX.find(json)?.groupValues?.getOrNull(1)?.replace("\\\"", "\"")?.replace("\\\\", "\\") ?: "PC"
        val osTypeStr = OS_REGEX.find(json)?.groupValues?.getOrNull(1) ?: "WINDOWS"
        val endpoint = ENDPOINT_REGEX.find(json)?.groupValues?.getOrNull(1)?.replace("\\\"", "\"")?.replace("\\\\", "\\") ?: "127.0.0.1"
        val port = PORT_REGEX.find(json)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 45362
        val transportStr = TRANSPORT_REGEX.find(json)?.groupValues?.getOrNull(1) ?: "TCP"
        val tokenPin = TOKEN_REGEX.find(json)?.groupValues?.getOrNull(1)?.replace("\\\"", "\"")?.replace("\\\\", "\\") ?: ""
        val isCustomName = CUSTOM_NAME_REGEX.find(json)?.groupValues?.getOrNull(1)?.toBoolean() ?: false

        val osType = try { OsType.valueOf(osTypeStr) } catch (_: Exception) { OsType.WINDOWS }
        val transport = try { TransportType.valueOf(transportStr) } catch (_: Exception) { TransportType.TCP }

        return PcProfile(
            id = id,
            name = name,
            osType = osType,
            lastUsedEndpoint = endpoint,
            lastPort = port,
            transportType = transport,
            tokenPin = tokenPin,
            isUsbPrioritized = false,
            status = LedState.DISCONNECTED,
            isCustomName = isCustomName
        )
    }

    fun selectProfile(id: String, moveToTop: Boolean = true) {
        synchronized(repoLock) {
            val current = _savedProfiles.value.toMutableList()
            val idx = current.indexOfFirst { it.id == id }
            if (idx != -1) {
                val found = current[idx]
                if (moveToTop && idx != 0) {
                    current.removeAt(idx)
                    current.add(0, found)
                    _savedProfiles.value = current
                }
                _activeProfile.value = found
                persistProfiles()
            }
        }
    }

    fun addOrUpdateProfile(profile: PcProfile, moveToTop: Boolean = true) {
        synchronized(repoLock) {
            if (profile.transportType == TransportType.USB) {
                _activeProfile.value = profile
                return
            }
            val current = _savedProfiles.value.toMutableList()
            val existingIdx = current.indexOfFirst { it.id == profile.id }
            if (!moveToTop && existingIdx != -1) {
                current[existingIdx] = profile
            } else {
                current.removeAll { it.id == profile.id }
                current.add(0, profile)
            }
            _savedProfiles.value = current
            if (_activeProfile.value?.id == profile.id || _activeProfile.value == null) {
                _activeProfile.value = profile
            }
            persistProfiles()
        }
    }

    fun removeProfile(id: String) {
        synchronized(repoLock) {
            val current = _savedProfiles.value.filterNot { it.id == id }
            _savedProfiles.value = current
            if (_activeProfile.value?.id == id) {
                _activeProfile.value = current.firstOrNull()
            }
            persistProfiles()
        }
    }

    fun renameProfile(id: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return

        val list = _savedProfiles.value.toMutableList()
        val index = list.indexOfFirst { it.id == id }
        if (index != -1) {
            val updated = list[index].copy(name = trimmed, isCustomName = true)
            list[index] = updated
            _savedProfiles.value = list
            if (_activeProfile.value?.id == id) {
                _activeProfile.value = updated
            }
            persistProfiles()
        } else if (_activeProfile.value?.id == id) {
            _activeProfile.value = _activeProfile.value?.copy(name = trimmed, isCustomName = true)
        }
    }

    fun clearLastUsbPcName() {
        _lastUsbPcName.value = null
    }

    fun setUsbPriority(active: Boolean) {
        if (active) {
            if (_activeProfile.value?.isUsbPrioritized != true) {
                previousProfileBeforeUsb = _activeProfile.value
            }
            val existing = _activeProfile.value
            val resolvedName = _lastUsbPcName.value
                ?: existing?.name
                ?: _savedProfiles.value.firstOrNull()?.name
                ?: "PC (USB)"
            val usbSession = PcProfile(
                id = EPHEMERAL_USB_PROFILE_ID,
                name = resolvedName,
                osType = existing?.osType ?: OsType.WINDOWS,
                lastUsedEndpoint = "127.0.0.1",
                lastPort = 45362,
                transportType = TransportType.USB,
                isUsbPrioritized = true,
                status = LedState.CONNECTED
            )
            _activeProfile.value = usbSession
        } else {
            val restored = previousProfileBeforeUsb ?: _savedProfiles.value.firstOrNull() ?: _activeProfile.value?.copy(isUsbPrioritized = false)
            previousProfileBeforeUsb = null
            _activeProfile.value = restored?.copy(isUsbPrioritized = false)
        }
    }

    fun selectTransportType(type: TransportType) {
        synchronized(repoLock) {
            val current = _activeProfile.value ?: _savedProfiles.value.firstOrNull() ?: return
            val updated = current.copy(
                transportType = type,
                isUsbPrioritized = (type == TransportType.USB)
            )
            _activeProfile.value = updated
            val list = _savedProfiles.value.toMutableList()
            val index = list.indexOfFirst { it.id == updated.id }
            if (index != -1) {
                list[index] = updated
                _savedProfiles.value = list
                persistProfiles()
            }
        }
    }

    fun updateActiveStatus(status: LedState) {
        synchronized(repoLock) {
            val current = _activeProfile.value ?: return
            val updated = current.copy(status = status)
            _activeProfile.value = updated
            val list = _savedProfiles.value.toMutableList()
            val index = list.indexOfFirst { it.id == updated.id }
            if (index != -1) {
                list[index] = updated
                _savedProfiles.value = list
            }
        }
    }

    fun updateActiveToken(tokenPin: String) {
        synchronized(repoLock) {
            val current = _activeProfile.value ?: return
            val updated = current.copy(tokenPin = tokenPin)
            _activeProfile.value = updated
            if (updated.transportType != TransportType.USB) {
                val list = _savedProfiles.value.toMutableList()
                val index = list.indexOfFirst { it.id == updated.id }
                if (index != -1) {
                    list[index] = updated
                    _savedProfiles.value = list
                    persistProfiles()
                }
            }
        }
    }

    fun updateActiveName(name: String) {
        if (name.isBlank()) return
        synchronized(repoLock) {
            val current = _activeProfile.value
            if (current != null && current.isCustomName) return
            val updated = if (current != null) {
                current.copy(name = name)
            } else {
                PcProfile(
                    id = java.util.UUID.randomUUID().toString().take(8).uppercase(),
                    name = name,
                    osType = OsType.WINDOWS,
                    transportType = TransportType.TCP,
                    status = LedState.CONNECTED
                )
            }
            _activeProfile.value = updated
            if (updated.transportType == TransportType.USB) {
                _lastUsbPcName.value = name
            } else {
                val list = _savedProfiles.value.toMutableList()
                val index = list.indexOfFirst { it.id == updated.id }
                if (index != -1) {
                    list[index] = updated
                } else {
                    list.add(updated)
                }
                _savedProfiles.value = list
                persistProfiles()
            }
        }
    }

    companion object {
        const val EPHEMERAL_USB_PROFILE_ID = "__usb_live__"
        private val ID_REGEX = Regex(""""id"\s*:\s*"([^"]+)"""")
        private val NAME_REGEX = Regex(""""name"\s*:\s*"([^"]+)"""")
        private val OS_REGEX = Regex(""""osType"\s*:\s*"([^"]+)"""")
        private val ENDPOINT_REGEX = Regex(""""endpoint"\s*:\s*"([^"]+)"""")
        private val PORT_REGEX = Regex(""""port"\s*:\s*(\d+)"""")
        private val TRANSPORT_REGEX = Regex(""""transport"\s*:\s*"([^"]+)"""")
        private val TOKEN_REGEX = Regex(""""token"\s*:\s*"([^"]*)"""")
        private val CUSTOM_NAME_REGEX = Regex(""""customName"\s*:\s*(true|false)"""")

        val DemoProfile = PcProfile(
            id = "8F4A-29C1-E07B",
            name = "Master PC Race",
            osType = OsType.WINDOWS,
            lastUsedEndpoint = "127.0.0.1",
            lastPort = 45362,
            transportType = TransportType.USB,
            isUsbPrioritized = true,
            status = LedState.CONNECTED
        )
    }
}
