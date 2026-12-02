package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccessControlRepository
import com.example.data.AppConfig
import com.example.data.AppRunMode
import com.example.data.BOOTSTRAP_ADMIN_EMAIL
import com.example.data.DeviceKeyLicense
import com.example.data.DeviceKeyStatus
import com.example.data.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class AccessControlViewModel(
    private val repository: AccessControlRepository,
    val currentUserId: String,
    val currentUserEmail: String,
    val isEmailVerified: Boolean,
    val localDeviceKey: String,
    val deviceName: String
) : ViewModel() {

    val isAdmin: Boolean =
        isEmailVerified && currentUserEmail.equals(BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true)

    private val refreshTrigger = MutableStateFlow(0)

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    val appConfigState: StateFlow<UiState<AppConfig>> = refreshTrigger
        .flatMapLatest {
            repository.observeAppConfig()
                .map<AppConfig, UiState<AppConfig>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing app_config", rootError)
                    emit(UiState.Error(rootError.message ?: "Failed to check app status"))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val deviceKeyState: StateFlow<UiState<DeviceKeyLicense?>> = refreshTrigger
        .flatMapLatest {
            repository.observeMyDeviceKey(localDeviceKey)
                .map<DeviceKeyLicense?, UiState<DeviceKeyLicense?>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing device_key", rootError)
                    emit(UiState.Error(rootError.message ?: "Failed to verify device key"))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val allDeviceKeysState: StateFlow<UiState<List<DeviceKeyLicense>>> =
        if (!isAdmin) {
            MutableStateFlow(UiState.Success(emptyList()))
        } else {
            refreshTrigger
                .flatMapLatest {
                    repository.observeAllDeviceKeys()
                        .map<List<DeviceKeyLicense>, UiState<List<DeviceKeyLicense>>> {
                            UiState.Success(it)
                        }
                        .catch { error ->
                            val firestoreError = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            if (firestoreError == null && error is CancellationException) throw error
                            val rootError = firestoreError ?: error
                            Log.w(TAG, "Error observing all device keys", rootError)
                            emit(UiState.Error(rootError.message ?: "Failed to load device keys"))
                        }
                }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                    initialValue = UiState.Loading
                )
        }

    init {
        if (isAdmin) {
            viewModelScope.launch {
                repository.ensureAdminRegistered()
            }
        } else {
            syncMyDeviceKey()
        }
    }

    fun syncMyDeviceKey() {
        if (isAdmin) return
        viewModelScope.launch {
            _syncMessage.value = null
            repository.registerOrSyncMyDeviceKey(
                deviceKey = localDeviceKey,
                deviceName = deviceName
            ).onFailure { err ->
                _syncMessage.value = err.localizedMessage ?: "Failed to register device key"
            }
        }
    }

    fun refreshAll() {
        refreshTrigger.value += 1
        if (!isAdmin) {
            syncMyDeviceKey()
        } else {
            viewModelScope.launch { repository.ensureAdminRegistered() }
        }
    }

    fun updateAppConfig(
        mode: AppRunMode,
        statusMessage: String,
        latestVersion: String,
        onComplete: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            val res = repository.updateAppConfig(mode, statusMessage, latestVersion)
            onComplete(res)
        }
    }

    fun setDeviceKeyStatus(
        deviceKey: String,
        status: DeviceKeyStatus,
        onComplete: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            val res = repository.setDeviceKeyStatus(deviceKey, status)
            onComplete(res)
        }
    }

    fun deleteDeviceKey(
        deviceKey: String,
        onComplete: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            val res = repository.deleteDeviceKey(deviceKey)
            onComplete(res)
        }
    }

    companion object {
        private const val TAG = "AccessControlVM"
        private const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
