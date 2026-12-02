package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class AccessControlRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must sign in with Google before accessing Firestore.")
    }

    private fun validateKeyId(rawKey: String): String {
        val clean = rawKey.trim()
        require(clean.length in 6..64 && clean.matches(ID_REGEX)) {
            "Device key must be 6-64 characters using A-Z, 0-9, _ or -"
        }
        return clean
    }

    fun observeAppConfig(): Flow<AppConfig> = flow {
        val uid = requireUserId()
        val path = "$COLLECTION_APP_CONFIG/$GLOBAL_CONFIG_DOC_ID"
        emitAll(
            db.collection(COLLECTION_APP_CONFIG)
                .document(GLOBAL_CONFIG_DOC_ID)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) {
                        AppConfig(
                            id = GLOBAL_CONFIG_DOC_ID,
                            appStatus = AppRunMode.ACTIVE.wireValue,
                            statusMessage = "E lite services running normally",
                            latestVersion = "1.0"
                        )
                    } else {
                        snapshot.toObject(
                            AppConfig::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: AppConfig(id = GLOBAL_CONFIG_DOC_ID)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeMyDeviceKey(deviceKey: String): Flow<DeviceKeyLicense?> = flow {
        val uid = requireUserId()
        val cleanKey = validateKeyId(deviceKey)
        val path = "$COLLECTION_DEVICE_KEYS/$cleanKey"
        emitAll(
            db.collection(COLLECTION_DEVICE_KEYS)
                .document(cleanKey)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) {
                        null
                    } else {
                        snapshot.toObject(
                            DeviceKeyLicense::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllDeviceKeys(): Flow<List<DeviceKeyLicense>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection(COLLECTION_DEVICE_KEYS)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DeviceKeyLicense::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, COLLECTION_DEVICE_KEYS)
                    }
                    throw error
                }
        )
    }

    suspend fun registerOrSyncMyDeviceKey(
        deviceKey: String,
        deviceName: String
    ): Result<Unit> {
        val cleanKey = deviceKey.trim()
        val docPath = "$COLLECTION_DEVICE_KEYS/$cleanKey"
        return try {
            val uid = requireUserId()
            validateKeyId(cleanKey)
            val cleanDeviceName = deviceName.trim().take(100).ifBlank { "Android Device" }
            val cleanEmail = (auth.currentUser?.email ?: "").trim().take(160)
            val docRef = db.collection(COLLECTION_DEVICE_KEYS).document(cleanKey)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "deviceKey" to cleanKey,
                    "ownerUid" to uid,
                    "ownerEmail" to cleanEmail,
                    "deviceName" to cleanDeviceName,
                    "status" to DeviceKeyStatus.PENDING.wireValue,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val existingOwner = snap.getString("ownerUid").orEmpty()
                if (existingOwner != uid) {
                    throw SecurityException("Device key already registered to another account.")
                }
                val existingName = snap.getString("deviceName").orEmpty()
                val existingEmail = snap.getString("ownerEmail").orEmpty()
                if (existingName != cleanDeviceName || existingEmail != cleanEmail) {
                    docRef.update(
                        mapOf(
                            "deviceName" to cleanDeviceName,
                            "ownerEmail" to cleanEmail,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun ensureAdminRegistered(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val docPath = "$COLLECTION_ADMINS/$uid"
        return try {
            val verifiedUid = requireUserId()
            val email = (auth.currentUser?.email ?: "").trim().take(160)
            require(
                auth.currentUser?.isEmailVerified == true &&
                    email.equals(BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true)
            ) {
                "Only verified bootstrap admin can register admin record."
            }
            val docRef = db.collection(COLLECTION_ADMINS).document(verifiedUid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                docRef.set(
                    mapOf(
                        "email" to email,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateAppConfig(
        mode: AppRunMode,
        statusMessage: String,
        latestVersion: String = "1.0"
    ): Result<Unit> {
        val docPath = "$COLLECTION_APP_CONFIG/$GLOBAL_CONFIG_DOC_ID"
        return try {
            val uid = requireUserId()
            val cleanMessage = statusMessage.trim().take(300)
            val cleanVersion = latestVersion.trim().take(32).ifBlank { "1.0" }
            val docRef = db.collection(COLLECTION_APP_CONFIG).document(GLOBAL_CONFIG_DOC_ID)
            val snap = docRef.get().await()
            val payload = mapOf(
                "appStatus" to mode.wireValue,
                "statusMessage" to cleanMessage,
                "latestVersion" to cleanVersion,
                "updatedByUid" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!snap.exists()) {
                docRef.set(payload).await()
            } else {
                docRef.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setDeviceKeyStatus(
        deviceKey: String,
        newStatus: DeviceKeyStatus
    ): Result<Unit> {
        val cleanKey = deviceKey.trim()
        val docPath = "$COLLECTION_DEVICE_KEYS/$cleanKey"
        return try {
            requireUserId()
            validateKeyId(cleanKey)
            val adminEmail = (auth.currentUser?.email ?: BOOTSTRAP_ADMIN_EMAIL)
                .trim()
                .take(160)
                .ifBlank { BOOTSTRAP_ADMIN_EMAIL }
            val docRef = db.collection(COLLECTION_DEVICE_KEYS).document(cleanKey)
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "status" to newStatus.wireValue,
                        "approvedBy" to adminEmail,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "deviceKey" to cleanKey,
                        "ownerUid" to "manual_pending_owner",
                        "ownerEmail" to "",
                        "deviceName" to "Manual Key Entry",
                        "status" to newStatus.wireValue,
                        "approvedBy" to adminEmail,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteDeviceKey(deviceKey: String): Result<Unit> {
        val cleanKey = deviceKey.trim()
        val docPath = "$COLLECTION_DEVICE_KEYS/$cleanKey"
        return try {
            requireUserId()
            validateKeyId(cleanKey)
            db.collection(COLLECTION_DEVICE_KEYS).document(cleanKey).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    companion object {
        private const val COLLECTION_APP_CONFIG = "app_config"
        private const val COLLECTION_DEVICE_KEYS = "device_keys"
        private const val COLLECTION_ADMINS = "admins"
        private val ID_REGEX = Regex("^[a-zA-Z0-9_\\-]+$")
    }
}
