package com.nfcbridge.bridge.model

import com.nfcbridge.bridge.transport.TransportType
import com.nfcbridge.ui.components.LedState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Gestor en memoria y persistente de las computadoras emparejadas.
 */
class PcProfileRepository {

    private val defaultDemoProfile = PcProfile(
        id = "8F4A-29C1-E07B",
        name = "Master PC Race",
        osType = OsType.WINDOWS,
        lastUsedEndpoint = "127.0.0.1",
        lastPort = 45362,
        transportType = TransportType.USB,
        isUsbPrioritized = true,
        status = LedState.CONNECTED
    )

    private val _savedProfiles = MutableStateFlow<List<PcProfile>>(listOf(defaultDemoProfile))
    val savedProfiles: StateFlow<List<PcProfile>> = _savedProfiles.asStateFlow()

    private val _activeProfile = MutableStateFlow<PcProfile?>(defaultDemoProfile)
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
        _activeProfile.value = _activeProfile.value?.copy(
            isUsbPrioritized = active,
            transportType = if (active) TransportType.USB else TransportType.TCP
        )
    }

    fun selectTransportType(type: TransportType) {
        _activeProfile.value = _activeProfile.value?.copy(
            transportType = type,
            isUsbPrioritized = (type == TransportType.USB)
        )
    }

    fun updateActiveStatus(status: LedState) {
        _activeProfile.value = _activeProfile.value?.copy(status = status)
    }
}
