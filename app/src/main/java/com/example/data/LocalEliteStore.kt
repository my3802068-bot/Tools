package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

const val DEV_TELEGRAM_HANDLE = "shakib_Ahmed_007"
const val DEFAULT_CUSTOM_PASSWORD = "Elite@2026"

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
    val rentalId: String = "",
    val sourcePanel: Int = 0,
    val isExpired: Boolean = false
)

data class OtpWatchTargetRecord(
    val numberId: Long,
    val rentalId: String = "",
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

    private val _autoForgetEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_AUTO_FORGET_ENABLED, true)
    )
    val autoForgetEnabled: StateFlow<Boolean> = _autoForgetEnabled.asStateFlow()

    private val _batchAccountCount = MutableStateFlow(
        prefs.getInt(KEY_BATCH_ACCOUNT_COUNT, 1).coerceIn(1, 5)
    )
    val batchAccountCount: StateFlow<Int> = _batchAccountCount.asStateFlow()

    private val _numberHistory = MutableStateFlow(loadNumberHistory())
    val numberHistory: StateFlow<List<NumberHistoryEntry>> = _numberHistory.asStateFlow()

    private val _createdAccounts = MutableStateFlow(loadCreatedAccounts())
    val createdAccounts: StateFlow<List<CreatedAccountRecord>> = _createdAccounts.asStateFlow()

    private val _telegramForwardEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_TELEGRAM_FORWARD_ENABLED, true)
    )
    val telegramForwardEnabled: StateFlow<Boolean> = _telegramForwardEnabled.asStateFlow()

    private val telegramSentLock = Any()
    private val telegramSentKeys: MutableList<String> = loadTelegramSentKeys()

    private val knownUsedLock = Any()
    private val knownUsedSet: MutableSet<String> = loadKnownUsedNumbers()

    private fun sanitizeNullableText(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.isBlank() ||
            trimmed.equals("null", ignoreCase = true) ||
            trimmed.equals("undefined", ignoreCase = true)
        ) {
            ""
        } else {
            trimmed
        }
    }

    private fun JSONObject.safeStr(key: String, fallback: String = ""): String {
        if (!has(key) || isNull(key)) return fallback
        val cleaned = sanitizeNullableText(optString(key, ""))
        return cleaned.ifBlank { fallback }
    }

    private fun loadCustomPassword(): String {
        val saved = prefs.getString(KEY_CUSTOM_PASSWORD, null).orEmpty().trim()
        return saved.ifBlank { DEFAULT_CUSTOM_PASSWORD }
    }

    fun saveCustomPassword(password: String) {
        val cleaned = password.trim().ifBlank { DEFAULT_CUSTOM_PASSWORD }
        prefs.edit().putString(KEY_CUSTOM_PASSWORD, cleaned).apply()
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

    fun setAutoForgetEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_FORGET_ENABLED, enabled).apply()
        _autoForgetEnabled.value = enabled
    }

    fun setBatchAccountCount(count: Int) {
        val clamped = count.coerceIn(1, 5)
        prefs.edit().putInt(KEY_BATCH_ACCOUNT_COUNT, clamped).apply()
        _batchAccountCount.value = clamped
    }

    fun setTelegramForwardEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_TELEGRAM_FORWARD_ENABLED, enabled).apply()
        _telegramForwardEnabled.value = enabled
    }

    fun isTelegramForwardSeeded(): Boolean {
        return prefs.getBoolean(KEY_TELEGRAM_FORWARD_SEEDED, false)
    }

    fun markTelegramForwardSeeded() {
        prefs.edit().putBoolean(KEY_TELEGRAM_FORWARD_SEEDED, true).apply()
    }

    fun isTelegramPanelSeeded(panel: Int): Boolean {
        if (panel == 2 && prefs.getBoolean(KEY_TELEGRAM_FORWARD_SEEDED, false)) {
            return true
        }
        return prefs.getBoolean("${KEY_TELEGRAM_FORWARD_SEEDED}_p$panel", false)
    }

    fun markTelegramPanelSeeded(panel: Int) {
        prefs.edit()
            .putBoolean("${KEY_TELEGRAM_FORWARD_SEEDED}_p$panel", true)
            .apply()
    }

    fun isTelegramHitAlreadySent(key: String): Boolean {
        if (key.isBlank()) return true
        synchronized(telegramSentLock) {
            return telegramSentKeys.contains(key)
        }
    }

    fun markTelegramHitSent(key: String) {
        if (key.isBlank()) return
        synchronized(telegramSentLock) {
            if (!telegramSentKeys.contains(key)) {
                telegramSentKeys.add(key)
                while (telegramSentKeys.size > 2000) {
                    telegramSentKeys.removeAt(0)
                }
                val arr = JSONArray()
                telegramSentKeys.forEach { arr.put(it) }
                prefs.edit().putString(KEY_TELEGRAM_SENT_KEYS, arr.toString()).apply()
            }
        }
    }

    private fun loadTelegramSentKeys(): MutableList<String> {
        val raw = prefs.getString(KEY_TELEGRAM_SENT_KEYS, null).orEmpty()
        if (raw.isBlank()) return mutableListOf()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<String>()
            for (i in 0 until arr.length()) {
                val item = arr.optString(i).orEmpty()
                if (item.isNotBlank()) list.add(item)
            }
            list
        } catch (_: Throwable) {
            mutableListOf()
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
        val cleanRecord = record.copy(
            otp = sanitizeNullableText(record.otp),
            status = sanitizeNullableText(record.status).ifBlank { "Created" },
            rentalId = sanitizeNullableText(record.rentalId),
            country = sanitizeNullableText(record.country),
            dialCode = sanitizeNullableText(record.dialCode)
        )
        synchronized(this) {
            val current = _createdAccounts.value.toMutableList()
            val existingIdx = current.indexOfFirst {
                it.noPlusNumber.filter { ch -> ch.isDigit() } == cleanDigits
            }
            val merged = if (existingIdx >= 0) {
                val prev = current.removeAt(existingIdx)
                cleanRecord.copy(
                    otp = cleanRecord.otp.ifBlank { sanitizeNullableText(prev.otp) },
                    status = cleanRecord.status.ifBlank { prev.status },
                    name = cleanRecord.name.ifBlank { prev.name },
                    dob = cleanRecord.dob.ifBlank { prev.dob },
                    password = cleanRecord.password.ifBlank { prev.password },
                    timestampSec = maxOf(cleanRecord.timestampSec, prev.timestampSec),
                    expiresAtSec = maxOf(cleanRecord.expiresAtSec, prev.expiresAtSec),
                    numberId = if (cleanRecord.numberId > 0L) cleanRecord.numberId else prev.numberId,
                    rentalId = cleanRecord.rentalId.ifBlank { sanitizeNullableText(prev.rentalId) },
                    sourcePanel = cleanRecord.sourcePanel,
                    isExpired = cleanRecord.isExpired
                )
            } else {
                cleanRecord
            }
            current.add(0, merged)
            val trimmed = current.take(120)
            _createdAccounts.value = trimmed
            saveCreatedAccounts(trimmed)
        }
    }

    fun updateCreatedAccountOtp(noPlusNumber: String, otp: String, status: String = "OTP Ready"): Boolean {
        val cleanDigits = noPlusNumber.filter { it.isDigit() }
        val cleanOtp = sanitizeNullableText(otp)
        if (cleanDigits.isBlank() || cleanOtp.isBlank()) return false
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
                val num = obj.safeStr("number")
                if (num.isEmpty()) continue
                val tsSec = obj.optLong("timestampSec", 0L)
                val expSec = obj.optLong("expiresAtSec", if (tsSec > 0L) tsSec + 1200L else 0L)
                val nowSec = System.currentTimeMillis() / 1000L
                val expiredFlag = obj.optBoolean("isExpired", false) || (expSec > 0L && nowSec > expSec)
                list.add(
                    CreatedAccountRecord(
                        id = obj.safeStr("id", num),
                        slotNumber = obj.optInt("slotNumber", 1),
                        name = obj.safeStr("name", "Facebook User"),
                        dob = obj.safeStr("dob"),
                        gender = obj.safeStr("gender"),
                        number = num,
                        noPlusNumber = obj.safeStr("noPlusNumber", num.filter { it.isDigit() }),
                        country = obj.safeStr("country"),
                        dialCode = obj.safeStr("dialCode"),
                        flagEmoji = obj.safeStr("flagEmoji", "🌍"),
                        password = obj.safeStr("password"),
                        otp = obj.safeStr("otp"),
                        status = obj.safeStr("status", "Created"),
                        timestampSec = tsSec,
                        expiresAtSec = expSec,
                        numberId = obj.optLong("numberId", 0L),
                        rentalId = obj.safeStr("rentalId"),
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
                    put("rentalId", r.rentalId)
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
                        rentalId = obj.optString("rentalId", ""),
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
                    put("rentalId", t.rentalId)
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
        val normalizedNum = sanitizeNullableText(entry.number)
        if (normalizedNum.isBlank()) return
        val cleanEntry = entry.copy(
            number = normalizedNum,
            otp = sanitizeNullableText(entry.otp),
            message = sanitizeNullableText(entry.message),
            country = sanitizeNullableText(entry.country),
            dialCode = sanitizeNullableText(entry.dialCode),
            range = sanitizeNullableText(entry.range)
        )
        synchronized(this) {
            val current = _numberHistory.value.toMutableList()
            val existingIdx = current.indexOfFirst {
                it.number.removePrefix("+") == normalizedNum.removePrefix("+")
            }
            val merged = if (existingIdx >= 0) {
                val prev = current.removeAt(existingIdx)
                val prevOtp = sanitizeNullableText(prev.otp)
                val prevMsg = sanitizeNullableText(prev.message)
                cleanEntry.copy(
                    otp = cleanEntry.otp.ifBlank { prevOtp },
                    message = cleanEntry.message.ifBlank { prevMsg },
                    country = CountryFlagHelper.countryNameFor(
                        cleanEntry.country.ifBlank { prev.country },
                        cleanEntry.dialCode.ifBlank { cleanEntry.number.ifBlank { cleanEntry.range } }
                    ),
                    dialCode = cleanEntry.dialCode.ifBlank { prev.dialCode }.ifBlank {
                        CountryFlagHelper.dialCodeFor(cleanEntry.country, cleanEntry.number.ifBlank { cleanEntry.range })
                    },
                    flagEmoji = CountryFlagHelper.flagFor(
                        cleanEntry.country.ifBlank { prev.country },
                        cleanEntry.dialCode.ifBlank { cleanEntry.number.ifBlank { cleanEntry.range } }
                    ),
                    range = cleanEntry.range.ifBlank { prev.range },
                    timestampSec = maxOf(cleanEntry.timestampSec, prev.timestampSec)
                )
            } else {
                cleanEntry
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
            var hadDirtyNull = false
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val num = obj.safeStr("number")
                if (num.isEmpty()) continue
                val rawCountry = obj.safeStr("country")
                val rawDial = obj.safeStr("dialCode")
                val rawRange = obj.safeStr("range")
                val rawOtp = obj.optString("otp", "").trim()
                val rawMsg = obj.optString("message", "").trim()
                val cleanOtp = sanitizeNullableText(rawOtp)
                val cleanMsg = sanitizeNullableText(rawMsg)
                if (rawOtp != cleanOtp || rawMsg != cleanMsg) {
                    hadDirtyNull = true
                }
                val hint = rawDial.ifBlank { num.ifBlank { rawRange } }
                val resolvedCountry = CountryFlagHelper.countryNameFor(rawCountry, hint)
                val resolvedDial = rawDial.ifBlank { CountryFlagHelper.dialCodeFor(resolvedCountry, hint) }
                val resolvedFlag = CountryFlagHelper.flagFor(resolvedCountry, hint)
                list.add(
                    NumberHistoryEntry(
                        id = obj.safeStr("id", num),
                        number = num,
                        country = resolvedCountry,
                        dialCode = resolvedDial,
                        flagEmoji = resolvedFlag,
                        otp = cleanOtp,
                        message = cleanMsg,
                        range = rawRange,
                        sourceLabel = obj.safeStr("sourceLabel", "Source 1"),
                        timestampSec = obj.optLong("timestampSec", 0L)
                    )
                )
            }
            val sorted = list.sortedByDescending { it.timestampSec }
            if (hadDirtyNull) {
                saveNumberHistory(sorted)
            }
            sorted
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
        private const val KEY_AUTO_FORGET_ENABLED = "auto_forget_after_create_v1"
        private const val KEY_BATCH_ACCOUNT_COUNT = "batch_account_count_v1"
        private const val KEY_KNOWN_USED_NUMBERS = "known_used_facebook_numbers_v1"
        private const val KEY_NUMBER_HISTORY = "number_otp_history_no_pass_v1"
        private const val KEY_CREATED_ACCOUNTS = "created_accounts_console_v1"
        private const val KEY_ACTIVE_WATCH_TARGETS = "active_otp_watch_targets_v1"
        private const val KEY_PENDING_AUTO_COPY_OTP = "pending_auto_copy_otp_v1"
        private const val KEY_PENDING_AUTO_COPY_NUMBER = "pending_auto_copy_number_v1"
        private const val KEY_PENDING_AUTO_COPY_DONE = "pending_auto_copy_done_v1"
        private const val KEY_TELEGRAM_FORWARD_ENABLED = "telegram_forward_panel3_enabled_v1"
        private const val KEY_TELEGRAM_FORWARD_SEEDED = "telegram_forward_panel3_seeded_v1"
        private const val KEY_TELEGRAM_SENT_KEYS = "telegram_forward_panel3_sent_keys_v1"

        @Volatile
        private var INSTANCE: LocalEliteStore? = null

        fun getInstance(context: Context): LocalEliteStore {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: LocalEliteStore(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
