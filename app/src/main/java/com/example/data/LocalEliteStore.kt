package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

const val DEV_TELEGRAM_HANDLE = "shakib_Ahmed_007"
const val DEFAULT_CUSTOM_PASSWORD = "Elite@2026"
val ALLOWED_ACCOUNT_COUNTS = listOf(1, 2, 4, 6)

fun sanitizeAccountCount(raw: Int): Int = when {
    raw <= 1 -> 1
    raw == 2 -> 2
    raw <= 4 -> 4
    else -> 6
}

/**
 * Stores Number & OTP history strictly WITHOUT any password fields
 * so account passwords are never persisted in history or exposed in UI.
 */
data class NumberHistoryEntry(
    val id: String,
    val number: String,
    val country: String,
    val dialCode: String,
    val flagEmoji: String,
    val otp: String,
    val message: String,
    val range: String,
    val sourceLabel: String,
    val timestampSec: Long
)

data class CreatedAccountRecord(
    val id: String,
    val slotNumber: Int,
    val name: String,
    val dob: String,
    val gender: String,
    val number: String,
    val noPlusNumber: String,
    val country: String,
    val dialCode: String,
    val flagEmoji: String,
    val password: String,
    val otp: String,
    val status: String,
    val timestampSec: Long,
    val expiresAtSec: Long = 0L,
    val numberId: Long = 0L,
    val sourcePanel: Int = 0,
    val isExpired: Boolean = false
)

data class OtpWatchTargetRecord(
    val numberId: Long,
    val fullNumber: String,
    val noPlusNumber: String,
    val sourcePanel: Int,
    val range: String,
    val country: String,
    val dial: String,
    val createdAtMs: Long,
    val expiresAtMs: Long = createdAtMs + 1_200_000L
)

class LocalEliteStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _customPassword = MutableStateFlow(loadCustomPassword())
    val customPassword: StateFlow<String> = _customPassword.asStateFlow()

    private val _autoVirtualNameEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_AUTO_VIRTUAL_NAME, true)
    )
    val autoVirtualNameEnabled: StateFlow<Boolean> = _autoVirtualNameEnabled.asStateFlow()

    private val _freshNumberCheckEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_FRESH_NUMBER_CHECK, true)
    )
    val freshNumberCheckEnabled: StateFlow<Boolean> = _freshNumberCheckEnabled.asStateFlow()

    private val _batchAccountCount = MutableStateFlow(
        sanitizeAccountCount(prefs.getInt(KEY_BATCH_ACCOUNT_COUNT, 1))
    )
    val batchAccountCount: StateFlow<Int> = _batchAccountCount.asStateFlow()

    private val _deviceApiKey = MutableStateFlow(getOrCreateDeviceKey())
    val deviceApiKey: StateFlow<String> = _deviceApiKey.asStateFlow()

    private val _isAppActivated = MutableStateFlow(prefs.getBoolean(KEY_APP_ACTIVATED, false))
    val isAppActivated: StateFlow<Boolean> = _isAppActivated.asStateFlow()

    private val _approvedKeys = MutableStateFlow(loadApprovedKeys())
    val approvedKeys: StateFlow<List<ApprovedKeyEntry>> = _approvedKeys.asStateFlow()

    private val _numberHistory = MutableStateFlow(loadNumberHistory())
    val numberHistory: StateFlow<List<NumberHistoryEntry>> = _numberHistory.asStateFlow()

    private val _createdAccounts = MutableStateFlow(loadCreatedAccounts())
    val createdAccounts: StateFlow<List<CreatedAccountRecord>> = _createdAccounts.asStateFlow()

    private val knownUsedLock = Any()
    private val knownUsedSet: MutableSet<String> = loadKnownUsedNumbers()

    private fun loadCustomPassword(): String {
        val saved = prefs.getString(KEY_CUSTOM_PASSWORD, null).orEmpty().trim()
        return saved.ifBlank { DEFAULT_CUSTOM_PASSWORD }
    }

    fun saveCustomPassword(password: String) {
        val cleaned = password.trim().ifBlank { DEFAULT_CUSTOM_PASSWORD }
        runCatching {
            prefs.edit().putString(KEY_CUSTOM_PASSWORD, cleaned).apply()
        }
        _customPassword.value = cleaned
    }

    fun setAutoVirtualNameEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_VIRTUAL_NAME, enabled).apply()
        _autoVirtualNameEnabled.value = enabled
    }

    fun setFreshNumberCheckEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_FRESH_NUMBER_CHECK, enabled).apply()
        _freshNumberCheckEnabled.value = enabled
    }

    fun setBatchAccountCount(count: Int) {
        val sanitized = sanitizeAccountCount(count)
        prefs.edit().putInt(KEY_BATCH_ACCOUNT_COUNT, sanitized).apply()
        _batchAccountCount.value = sanitized
    }

    private fun getOrCreateDeviceKey(): String {
        val existing = prefs.getString(KEY_DEVICE_API_KEY, null).orEmpty().filter { it.isDigit() }
        if (existing.length == 6) return existing
        val generated = KeyApprovalManager.generateRandomSixDigitKey()
        prefs.edit().putString(KEY_DEVICE_API_KEY, generated).commit()
        return generated
    }

    fun tryUnlockWithPassword(password: String): Boolean {
        if (!KeyApprovalManager.isMasterPassword(password)) return false
        prefs.edit().putBoolean(KEY_APP_ACTIVATED, true).commit()
        _isAppActivated.value = true
        return true
    }

    fun tryUnlockWithApprovalCode(code: String): Boolean {
        val myKey = _deviceApiKey.value
        val valid = KeyApprovalManager.isApprovalCodeValid(myKey, code)
        if (!valid) return false
        prefs.edit().putBoolean(KEY_APP_ACTIVATED, true).commit()
        _isAppActivated.value = true
        return true
    }

    fun approveUserKey(rawKey: String, note: String = ""): ApprovedKeyEntry? {
        val cleanKey = KeyApprovalManager.normalizeSixDigits(rawKey)
        if (cleanKey.length != 6) return null
        val approvalCode = KeyApprovalManager.computeApprovalCode(cleanKey)
        val entry = ApprovedKeyEntry(
            deviceKey = cleanKey,
            approvalCode = approvalCode,
            approvedAtMs = System.currentTimeMillis(),
            note = note.trim()
        )
        synchronized(this) {
            val updated = (_approvedKeys.value.filterNot { it.deviceKey == cleanKey } + entry)
                .distinctBy { it.deviceKey }
                .sortedByDescending { it.approvedAtMs }
            _approvedKeys.value = updated
            runCatching { saveApprovedKeys(updated) }
        }
        if (cleanKey == _deviceApiKey.value && !_isAppActivated.value) {
            runCatching {
                prefs.edit().putBoolean(KEY_APP_ACTIVATED, true).apply()
            }
            _isAppActivated.value = true
        }
        return entry
    }

    fun recordLastUsageMs(nowMs: Long = System.currentTimeMillis()) {
        prefs.edit()
            .putLong(KEY_LAST_USAGE_MS, nowMs)
            .putInt(KEY_INACTIVITY_STAGE_SENT, 0)
            .apply()
    }

    fun getLastUsageMs(): Long {
        return prefs.getLong(KEY_LAST_USAGE_MS, 0L)
    }

    fun getInactivityStageSent(): Int {
        return prefs.getInt(KEY_INACTIVITY_STAGE_SENT, 0)
    }

    fun setInactivityStageSent(stage: Int) {
        prefs.edit().putInt(KEY_INACTIVITY_STAGE_SENT, stage).apply()
    }

    fun wasNotificationTagSent(tag: String): Boolean {
        val set = prefs.getStringSet(KEY_SENT_NOTIF_TAGS, emptySet()) ?: emptySet()
        return set.contains(tag)
    }

    fun markNotificationTagSent(tag: String) {
        synchronized(knownUsedLock) {
            val existing = prefs.getStringSet(KEY_SENT_NOTIF_TAGS, emptySet()).orEmpty().toMutableSet()
            if (existing.add(tag)) {
                val trimmed = if (existing.size > 60) existing.toList().sorted().takeLast(45).toSet() else existing.toSet()
                prefs.edit().putStringSet(KEY_SENT_NOTIF_TAGS, trimmed).apply()
            }
        }
    }

    fun saveActiveSelectedRange(sourcePanel: Int, rangeItem: FacebookRangeItem) {
        val cleanPanel = sourcePanel.coerceIn(0, 2)
        val obj = JSONObject().apply {
            put("sourcePanel", cleanPanel)
            put("range", rangeItem.range)
            put("prefix", rangeItem.prefix)
            put("country", rangeItem.country)
            put("dial", rangeItem.dial)
            put("count", rangeItem.count)
            put("lastAt", rangeItem.lastAt)
            put("bulk", rangeItem.bulk)
            put("isHot", rangeItem.isHot)
            put("flagEmoji", rangeItem.flagEmoji)
        }
        prefs.edit().putString(KEY_ACTIVE_SELECTED_RANGE, obj.toString()).apply()
    }

    fun loadActiveSelectedRange(): Pair<Int, FacebookRangeItem>? {
        val raw = prefs.getString(KEY_ACTIVE_SELECTED_RANGE, null).orEmpty()
        if (raw.isBlank()) return null
        return try {
            val obj = JSONObject(raw)
            val rangeStr = obj.optString("range", "").trim()
            if (rangeStr.isBlank()) return null
            val panel = obj.optInt("sourcePanel", 0).coerceIn(0, 2)
            val item = FacebookRangeItem(
                range = rangeStr,
                prefix = obj.optString("prefix", rangeStr.replace("X", "", ignoreCase = true)),
                country = obj.optString("country", ""),
                dial = obj.optString("dial", ""),
                count = obj.optInt("count", 0),
                lastAt = obj.optLong("lastAt", 0L),
                bulk = obj.optBoolean("bulk", false),
                isHot = obj.optBoolean("isHot", false),
                flagEmoji = obj.optString("flagEmoji", "")
            )
            panel to item
        } catch (_: Throwable) {
            null
        }
    }

    fun setOverlayBubbleEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_OVERLAY_BUBBLE_ENABLED, enabled).apply()
    }

    fun isOverlayBubbleEnabled(): Boolean {
        return prefs.getBoolean(KEY_OVERLAY_BUBBLE_ENABLED, false)
    }

    private fun loadApprovedKeys(): List<ApprovedKeyEntry> {
        val raw = prefs.getString(KEY_APPROVED_KEYS, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<ApprovedKeyEntry>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val key = obj.optString("deviceKey", "").filter { it.isDigit() }
                val code = obj.optString("approvalCode", "").filter { it.isDigit() }
                if (key.length == 6 && code.length == 6) {
                    list.add(
                        ApprovedKeyEntry(
                            deviceKey = key,
                            approvalCode = code,
                            approvedAtMs = obj.optLong("approvedAtMs", 0L),
                            note = obj.optString("note", "")
                        )
                    )
                }
            }
            list
                .distinctBy { it.deviceKey }
                .sortedByDescending { it.approvedAtMs }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun saveApprovedKeys(entries: List<ApprovedKeyEntry>) {
        runCatching {
            val arr = JSONArray()
            entries.distinctBy { it.deviceKey }.forEach { e ->
                arr.put(
                    JSONObject().apply {
                        put("deviceKey", e.deviceKey)
                        put("approvalCode", e.approvalCode)
                        put("approvedAtMs", e.approvedAtMs)
                        put("note", e.note)
                    }
                )
            }
            prefs.edit().putString(KEY_APPROVED_KEYS, arr.toString()).apply()
        }
    }

    fun markNumberKnownUsed(numberDigits: String) {
        val clean = numberDigits.filter { it.isDigit() }
        if (clean.length < 7) return
        synchronized(knownUsedLock) {
            if (knownUsedSet.add(clean)) {
                if (knownUsedSet.size > 400) {
                    val trimmed = knownUsedSet.toList().takeLast(350)
                    knownUsedSet.clear()
                    knownUsedSet.addAll(trimmed)
                }
                prefs.edit().putStringSet(KEY_KNOWN_USED_NUMBERS, knownUsedSet.toSet()).apply()
            }
        }
    }

    fun isNumberKnownUsed(numberDigits: String): Boolean {
        val clean = numberDigits.filter { it.isDigit() }
        if (clean.length < 7) return false
        synchronized(knownUsedLock) {
            if (knownUsedSet.contains(clean)) return true
            val histUsed = _numberHistory.value.any {
                val hDigits = it.number.filter { ch -> ch.isDigit() }
                hDigits == clean && (it.otp.isNotBlank() || it.message.isNotBlank())
            }
            return histUsed
        }
    }

    private fun loadKnownUsedNumbers(): MutableSet<String> {
        return try {
            prefs.getStringSet(KEY_KNOWN_USED_NUMBERS, emptySet())?.toMutableSet() ?: mutableSetOf()
        } catch (_: Throwable) {
            mutableSetOf()
        }
    }

    fun savePendingAutoCopyOtp(otp: String, fullNumber: String, alreadyCopied: Boolean) {
        val cleanOtp = otp.trim()
        if (cleanOtp.isBlank()) return
        prefs.edit()
            .putString(KEY_PENDING_AUTO_COPY_OTP, cleanOtp)
            .putString(KEY_PENDING_AUTO_COPY_NUMBER, fullNumber.trim())
            .putBoolean(KEY_PENDING_AUTO_COPY_DONE, alreadyCopied)
            .apply()
    }

    fun peekPendingAutoCopyOtp(): Pair<String, String>? {
        val pendingOtp = prefs.getString(KEY_PENDING_AUTO_COPY_OTP, null).orEmpty().trim()
        val done = prefs.getBoolean(KEY_PENDING_AUTO_COPY_DONE, true)
        if (pendingOtp.isBlank() || done) return null
        val num = prefs.getString(KEY_PENDING_AUTO_COPY_NUMBER, "").orEmpty()
        return pendingOtp to num
    }

    fun markPendingAutoCopyOtpDone(otp: String? = null) {
        val cur = prefs.getString(KEY_PENDING_AUTO_COPY_OTP, null).orEmpty().trim()
        if (otp == null || otp.trim() == cur) {
            prefs.edit().putBoolean(KEY_PENDING_AUTO_COPY_DONE, true).apply()
        }
    }

    fun recordCreatedAccount(record: CreatedAccountRecord) {
        val cleanDigits = record.noPlusNumber.ifBlank { record.number }.filter { it.isDigit() }
        if (cleanDigits.isBlank()) return
        synchronized(this) {
            val current = _createdAccounts.value.toMutableList()
            val existingIdx = current.indexOfFirst {
                it.noPlusNumber.filter { ch -> ch.isDigit() } == cleanDigits
            }
            val merged = if (existingIdx >= 0) {
                val prev = current.removeAt(existingIdx)
                record.copy(
                    otp = record.otp.ifBlank { prev.otp },
                    status = record.status.ifBlank { prev.status },
                    name = record.name.ifBlank { prev.name },
                    dob = record.dob.ifBlank { prev.dob },
                    password = record.password.ifBlank { prev.password },
                    timestampSec = maxOf(record.timestampSec, prev.timestampSec),
                    expiresAtSec = maxOf(record.expiresAtSec, prev.expiresAtSec),
                    numberId = if (record.numberId > 0L) record.numberId else prev.numberId,
                    sourcePanel = record.sourcePanel,
                    isExpired = record.isExpired
                )
            } else {
                record
            }
            current.add(0, merged)
            val trimmed = current.take(120)
            _createdAccounts.value = trimmed
            saveCreatedAccounts(trimmed)
        }
    }

    fun updateCreatedAccountOtp(noPlusNumber: String, otp: String, status: String = "OTP Ready"): Boolean {
        val cleanDigits = noPlusNumber.filter { it.isDigit() }
        if (cleanDigits.isBlank() || otp.isBlank()) return false
        val nowSec = System.currentTimeMillis() / 1000L
        synchronized(this) {
            val current = _createdAccounts.value.toMutableList()
            val idx = current.indexOfFirst {
                it.noPlusNumber.filter { ch -> ch.isDigit() } == cleanDigits
            }
            if (idx < 0) return false
            val prev = current[idx]
            val expired = prev.isExpired || (prev.expiresAtSec > 0L && nowSec > prev.expiresAtSec)
            if (expired) {
                if (!prev.isExpired) {
                    current[idx] = prev.copy(isExpired = true, status = "Expired")
                    _createdAccounts.value = current
                    saveCreatedAccounts(current)
                }
                return false
            }
            current[idx] = prev.copy(
                otp = otp.trim(),
                status = status,
                timestampSec = nowSec
            )
            _createdAccounts.value = current
            saveCreatedAccounts(current)
            return true
        }
    }

    fun markCreatedAccountExpired(noPlusNumber: String, reason: String = "Expired") {
        val cleanDigits = noPlusNumber.filter { it.isDigit() }
        if (cleanDigits.isBlank()) return
        synchronized(this) {
            val current = _createdAccounts.value.toMutableList()
            val idx = current.indexOfFirst {
                it.noPlusNumber.filter { ch -> ch.isDigit() } == cleanDigits
            }
            if (idx >= 0) {
                val prev = current[idx]
                if (!prev.isExpired) {
                    current[idx] = prev.copy(isExpired = true, status = if (prev.otp.isBlank()) reason else prev.status)
                    _createdAccounts.value = current
                    saveCreatedAccounts(current)
                }
            }
        }
    }

    fun updateCreatedAccountStatus(noPlusNumber: String, status: String) {
        val cleanDigits = noPlusNumber.filter { it.isDigit() }
        if (cleanDigits.isBlank()) return
        synchronized(this) {
            val current = _createdAccounts.value.toMutableList()
            val idx = current.indexOfFirst {
                it.noPlusNumber.filter { ch -> ch.isDigit() } == cleanDigits
            }
            if (idx >= 0) {
                val prev = current[idx]
                if (prev.otp.isBlank() && !prev.isExpired) {
                    current[idx] = prev.copy(status = status)
                    _createdAccounts.value = current
                    saveCreatedAccounts(current)
                }
            }
        }
    }

    fun removeCreatedAccountByNumber(noPlusNumber: String) {
        val cleanDigits = noPlusNumber.filter { it.isDigit() }
        if (cleanDigits.isBlank()) return
        synchronized(this) {
            val current = _createdAccounts.value
            val filtered = current.filterNot {
                it.noPlusNumber.filter { ch -> ch.isDigit() } == cleanDigits
            }
            if (filtered.size != current.size) {
                _createdAccounts.value = filtered
                saveCreatedAccounts(filtered)
            }
        }
    }

    fun clearCreatedAccounts() {
        synchronized(this) {
            _createdAccounts.value = emptyList()
            prefs.edit().remove(KEY_CREATED_ACCOUNTS).apply()
        }
    }

    fun reloadCreatedAccountsFromDisk() {
        synchronized(this) {
            _createdAccounts.value = loadCreatedAccounts()
        }
    }

    private fun loadCreatedAccounts(): List<CreatedAccountRecord> {
        val raw = prefs.getString(KEY_CREATED_ACCOUNTS, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<CreatedAccountRecord>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val num = obj.optString("number", "").trim()
                if (num.isEmpty()) continue
                val tsSec = obj.optLong("timestampSec", 0L)
                val expSec = obj.optLong("expiresAtSec", if (tsSec > 0L) tsSec + 1200L else 0L)
                val nowSec = System.currentTimeMillis() / 1000L
                val expiredFlag = obj.optBoolean("isExpired", false) || (expSec > 0L && nowSec > expSec)
                list.add(
                    CreatedAccountRecord(
                        id = obj.optString("id", num),
                        slotNumber = obj.optInt("slotNumber", 1),
                        name = obj.optString("name", "Facebook User"),
                        dob = obj.optString("dob", ""),
                        gender = obj.optString("gender", ""),
                        number = num,
                        noPlusNumber = obj.optString("noPlusNumber", num.filter { it.isDigit() }),
                        country = obj.optString("country", ""),
                        dialCode = obj.optString("dialCode", ""),
                        flagEmoji = obj.optString("flagEmoji", "🌍"),
                        password = obj.optString("password", ""),
                        otp = obj.optString("otp", ""),
                        status = obj.optString("status", "Created"),
                        timestampSec = tsSec,
                        expiresAtSec = expSec,
                        numberId = obj.optLong("numberId", 0L),
                        sourcePanel = obj.optInt("sourcePanel", 0),
                        isExpired = expiredFlag
                    )
                )
            }
            list.sortedByDescending { it.timestampSec }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun saveCreatedAccounts(records: List<CreatedAccountRecord>) {
        val arr = JSONArray()
        records.forEach { r ->
            arr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("slotNumber", r.slotNumber)
                    put("name", r.name)
                    put("dob", r.dob)
                    put("gender", r.gender)
                    put("number", r.number)
                    put("noPlusNumber", r.noPlusNumber)
                    put("country", r.country)
                    put("dialCode", r.dialCode)
                    put("flagEmoji", r.flagEmoji)
                    put("password", r.password)
                    put("otp", r.otp)
                    put("status", r.status)
                    put("timestampSec", r.timestampSec)
                    put("expiresAtSec", r.expiresAtSec)
                    put("numberId", r.numberId)
                    put("sourcePanel", r.sourcePanel)
                    put("isExpired", r.isExpired)
                }
            )
        }
        prefs.edit().putString(KEY_CREATED_ACCOUNTS, arr.toString()).apply()
    }

    fun saveWatchTarget(target: OtpWatchTargetRecord) {
        synchronized(this) {
            val current = loadWatchTargets().toMutableList()
            current.removeAll { it.noPlusNumber == target.noPlusNumber }
            current.add(target)
            saveWatchTargetsList(current.takeLast(12))
        }
    }

    fun removeWatchTarget(noPlusNumber: String) {
        val clean = noPlusNumber.filter { it.isDigit() }
        synchronized(this) {
            val current = loadWatchTargets().filterNot { it.noPlusNumber == clean }
            saveWatchTargetsList(current)
        }
    }

    fun clearWatchTargets() {
        synchronized(this) {
            prefs.edit().remove(KEY_ACTIVE_WATCH_TARGETS).apply()
        }
    }

    fun loadWatchTargets(): List<OtpWatchTargetRecord> {
        val raw = prefs.getString(KEY_ACTIVE_WATCH_TARGETS, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        val now = System.currentTimeMillis()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<OtpWatchTargetRecord>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val noPlus = obj.optString("noPlusNumber", "").filter { it.isDigit() }
                val createdAtMs = obj.optLong("createdAtMs", now)
                val expiresAtMs = obj.optLong("expiresAtMs", createdAtMs + 1_200_000L)
                if (noPlus.isBlank() || now >= expiresAtMs) continue
                list.add(
                    OtpWatchTargetRecord(
                        numberId = obj.optLong("numberId", 0L),
                        fullNumber = obj.optString("fullNumber", "+$noPlus"),
                        noPlusNumber = noPlus,
                        sourcePanel = obj.optInt("sourcePanel", 0),
                        range = obj.optString("range", ""),
                        country = obj.optString("country", ""),
                        dial = obj.optString("dial", ""),
                        createdAtMs = createdAtMs,
                        expiresAtMs = expiresAtMs
                    )
                )
            }
            list
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun saveWatchTargetsList(targets: List<OtpWatchTargetRecord>) {
        val arr = JSONArray()
        targets.forEach { t ->
            arr.put(
                JSONObject().apply {
                    put("numberId", t.numberId)
                    put("fullNumber", t.fullNumber)
                    put("noPlusNumber", t.noPlusNumber)
                    put("sourcePanel", t.sourcePanel)
                    put("range", t.range)
                    put("country", t.country)
                    put("dial", t.dial)
                    put("createdAtMs", t.createdAtMs)
                    put("expiresAtMs", t.expiresAtMs)
                }
            )
        }
        prefs.edit().putString(KEY_ACTIVE_WATCH_TARGETS, arr.toString()).apply()
    }

    fun recordNumberHistory(entry: NumberHistoryEntry) {
        val normalizedNum = entry.number.trim()
        if (normalizedNum.isBlank()) return
        synchronized(this) {
            val current = _numberHistory.value.toMutableList()
            val existingIdx = current.indexOfFirst {
                it.number.removePrefix("+") == normalizedNum.removePrefix("+")
            }
            val merged = if (existingIdx >= 0) {
                val prev = current.removeAt(existingIdx)
                entry.copy(
                    otp = entry.otp.ifBlank { prev.otp },
                    message = entry.message.ifBlank { prev.message },
                    country = CountryFlagHelper.countryNameFor(
                        entry.country.ifBlank { prev.country },
                        entry.dialCode.ifBlank { entry.number.ifBlank { entry.range } }
                    ),
                    dialCode = entry.dialCode.ifBlank { prev.dialCode }.ifBlank {
                        CountryFlagHelper.dialCodeFor(entry.country, entry.number.ifBlank { entry.range })
                    },
                    flagEmoji = CountryFlagHelper.flagFor(
                        entry.country.ifBlank { prev.country },
                        entry.dialCode.ifBlank { entry.number.ifBlank { entry.range } }
                    ),
                    range = entry.range.ifBlank { prev.range },
                    timestampSec = maxOf(entry.timestampSec, prev.timestampSec)
                )
            } else {
                entry
            }
            current.add(0, merged)
            val trimmed = current.take(120)
            _numberHistory.value = trimmed
            saveNumberHistory(trimmed)
        }
    }

    fun clearNumberHistory() {
        synchronized(this) {
            _numberHistory.value = emptyList()
            prefs.edit().remove(KEY_NUMBER_HISTORY).apply()
        }
    }

    private fun loadNumberHistory(): List<NumberHistoryEntry> {
        val raw = prefs.getString(KEY_NUMBER_HISTORY, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<NumberHistoryEntry>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val num = obj.optString("number", "").trim()
                if (num.isEmpty()) continue
                val rawCountry = obj.optString("country", "")
                val rawDial = obj.optString("dialCode", "")
                val rawRange = obj.optString("range", "")
                val hint = rawDial.ifBlank { num.ifBlank { rawRange } }
                val resolvedCountry = CountryFlagHelper.countryNameFor(rawCountry, hint)
                val resolvedDial = rawDial.ifBlank { CountryFlagHelper.dialCodeFor(resolvedCountry, hint) }
                val resolvedFlag = CountryFlagHelper.flagFor(resolvedCountry, hint)
                list.add(
                    NumberHistoryEntry(
                        id = obj.optString("id", num),
                        number = num,
                        country = resolvedCountry,
                        dialCode = resolvedDial,
                        flagEmoji = resolvedFlag,
                        otp = obj.optString("otp", ""),
                        message = obj.optString("message", ""),
                        range = rawRange,
                        sourceLabel = obj.optString("sourceLabel", "Source 1"),
                        timestampSec = obj.optLong("timestampSec", 0L)
                    )
                )
            }
            list.sortedByDescending { it.timestampSec }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun saveNumberHistory(entries: List<NumberHistoryEntry>) {
        val arr = JSONArray()
        entries.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("number", e.number)
                    put("country", e.country)
                    put("dialCode", e.dialCode)
                    put("flagEmoji", e.flagEmoji)
                    put("otp", e.otp)
                    put("message", e.message)
                    put("range", e.range)
                    put("sourceLabel", e.sourceLabel)
                    put("timestampSec", e.timestampSec)
                }
            )
        }
        prefs.edit().putString(KEY_NUMBER_HISTORY, arr.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "elite_local_store_v1"
        private const val KEY_CUSTOM_PASSWORD = "custom_password"
        private const val KEY_AUTO_VIRTUAL_NAME = "auto_virtual_name_enabled"
        private const val KEY_FRESH_NUMBER_CHECK = "fresh_number_check_enabled"
        private const val KEY_BATCH_ACCOUNT_COUNT = "batch_account_count_v1"
        private const val KEY_KNOWN_USED_NUMBERS = "known_used_facebook_numbers_v1"
        private const val KEY_NUMBER_HISTORY = "number_otp_history_no_pass_v1"
        private const val KEY_CREATED_ACCOUNTS = "created_accounts_console_v1"
        private const val KEY_ACTIVE_WATCH_TARGETS = "active_otp_watch_targets_v1"
        private const val KEY_PENDING_AUTO_COPY_OTP = "pending_auto_copy_otp_v1"
        private const val KEY_PENDING_AUTO_COPY_NUMBER = "pending_auto_copy_number_v1"
        private const val KEY_PENDING_AUTO_COPY_DONE = "pending_auto_copy_done_v1"
        private const val KEY_DEVICE_API_KEY = "device_api_key_6_v1"
        private const val KEY_APP_ACTIVATED = "app_activated_lock_v1"
        private const val KEY_APPROVED_KEYS = "approved_user_keys_v1"
        private const val KEY_LAST_USAGE_MS = "last_app_usage_ms_v1"
        private const val KEY_INACTIVITY_STAGE_SENT = "inactivity_stage_sent_v1"
        private const val KEY_SENT_NOTIF_TAGS = "sent_daily_holiday_notif_tags_v1"
        private const val KEY_ACTIVE_SELECTED_RANGE = "active_selected_range_v1"
        private const val KEY_OVERLAY_BUBBLE_ENABLED = "overlay_bubble_enabled_v1"

        @Volatile
        private var INSTANCE: LocalEliteStore? = null

        fun getInstance(context: Context): LocalEliteStore {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: LocalEliteStore(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
