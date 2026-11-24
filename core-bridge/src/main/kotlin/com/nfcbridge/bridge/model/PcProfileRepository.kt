package com.nfcbridge.bridge.model

import com.nfcbridge.bridge.transport.TransportType
import com.nfcbridge.ui.components.LedState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Gestor en memoria y persistente de las computadoras emparejadas.
 * En un inicio limpio sin PC emparejada, la lista está vacía y el perfil activo es null.
 */
class PcProfileRepository {

    private val _savedProfiles = MutableStateFlow<List<PcProfile>>(emptyList())
    val savedProfiles: StateFlow<List<PcProfile>> = _savedProfiles.asStateFlow()

    private val _activeProfile = MutableStateFlow<PcProfile?>(null)
    val activeProfile: StateFlow<PcProfile?> = _activeProfile.asStateFlow()

    private var previousProfileBeforeUsb: PcProfile? = null

    fun selectProfile(id: String) {
        val found = _savedProfiles.value.find { it.id == id }
        if (found != null) {
            _activeProfile.value = found
        }
    }

    fun addOrUpdateProfile(profile: PcProfile) {
        val current = _savedProfiles.value.toMutableList()
        val index = current.indexOfFirst { it.id == profile.id }
        if (index != -1) {
            current[index] = profile
        } else {
            current.add(profile)
        }
        _savedProfiles.value = current
        if (_activeProfile.value?.id == profile.id || _activeProfile.value == null) {
            _activeProfile.value = profile
        }
    }

    fun removeProfile(id: String) {
        val current = _savedProfiles.value.filterNot { it.id == id }
        _savedProfiles.value = current
        if (_activeProfile.value?.id == id) {
            _activeProfile.value = current.firstOrNull()
        }
    }

    fun setUsbPriority(active: Boolean) {
        if (active) {
            if (_activeProfile.value?.isUsbPrioritized != true) {
                previousProfileBeforeUsb = _activeProfile.value
            }
            val existing = _activeProfile.value
            val usbSession = PcProfile(
                id = existing?.id ?: "USB-SESSION",
                name = existing?.name ?: "PC (USB)",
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
        }
    }

    fun updateActiveStatus(status: LedState) {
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

    fun updateActiveName(name: String) {
        if (name.isBlank()) return
        val current = _activeProfile.value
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
        val list = _savedProfiles.value.toMutableList()
        val index = list.indexOfFirst { it.id == updated.id }
        if (index != -1) {
            list[index] = updated
            _savedProfiles.value = list
        }
    }

    companion object {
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
