package com.example.data

import android.os.Build
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val BOOTSTRAP_ADMIN_EMAIL = "sh791969@gmail.com"
const val GLOBAL_CONFIG_DOC_ID = "global"

enum class AppRunMode(val wireValue: String) {
    ACTIVE("active"),
    OFF("off"),
    UPDATING("updating");

    companion object {
        fun fromWire(raw: String?): AppRunMode {
            val clean = raw?.trim()?.lowercase()
            return entries.firstOrNull { it.wireValue == clean } ?: ACTIVE
        }
    }
}

enum class DeviceKeyStatus(val wireValue: String) {
    PENDING("pending"),
    APPROVED("approved"),
    REVOKED("revoked");

    companion object {
        fun fromWire(raw: String?): DeviceKeyStatus {
            val clean = raw?.trim()?.lowercase()
            return entries.firstOrNull { it.wireValue == clean } ?: PENDING
        }
    }
}

@Keep
@IgnoreExtraProperties
data class AppConfig(
    @DocumentId val id: String = "",
    val appStatus: String = AppRunMode.ACTIVE.wireValue,
    val statusMessage: String = "E lite services running normally",
    val latestVersion: String = "1.0",
    val updatedByUid: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun runMode(): AppRunMode = AppRunMode.fromWire(appStatus)
}

@Keep
@IgnoreExtraProperties
data class DeviceKeyLicense(
    @DocumentId val id: String = "",
    val deviceKey: String = "",
    val ownerUid: String = "",
    val ownerEmail: String = "",
    val deviceName: String = "",
    val status: String = DeviceKeyStatus.PENDING.wireValue,
    val approvedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun keyStatus(): DeviceKeyStatus = DeviceKeyStatus.fromWire(status)
}

@Keep
@IgnoreExtraProperties
data class AdminRecord(
    @DocumentId val id: String = "",
    val email: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

fun buildDeviceDisplayName(): String {
    val manufacturer = Build.MANUFACTURER.orEmpty().trim()
    val model = Build.MODEL.orEmpty().trim()
    val combined = when {
        manufacturer.isNotBlank() && model.startsWith(manufacturer, ignoreCase = true) -> model
        manufacturer.isNotBlank() && model.isNotBlank() -> "$manufacturer $model"
        model.isNotBlank() -> model
        else -> "Android Device"
    }
    return combined.take(100).ifBlank { "Android Device" }
}
