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
        val current = _activeProfile.value ?: _savedProfiles.value.firstOrNull()
        if (current != null) {
            _activeProfile.value = current.copy(
                isUsbPrioritized = active,
                transportType = if (active) TransportType.USB else TransportType.TCP
            )
        } else if (active) {
            val usbProfile = PcProfile(
                id = "USB-DEVICE",
                name = "PC (USB)",
                osType = OsType.WINDOWS,
                lastUsedEndpoint = "127.0.0.1",
                lastPort = 45362,
                transportType = TransportType.USB,
                isUsbPrioritized = true,
                status = LedState.CONNECTED
            )
            addOrUpdateProfile(usbProfile)
        }
    }

    fun selectTransportType(type: TransportType) {
        val current = _activeProfile.value ?: _savedProfiles.value.firstOrNull() ?: return
        _activeProfile.value = current.copy(
            transportType = type,
            isUsbPrioritized = (type == TransportType.USB)
        )
    }

    fun updateActiveStatus(status: LedState) {
        _activeProfile.value = _activeProfile.value?.copy(status = status)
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
