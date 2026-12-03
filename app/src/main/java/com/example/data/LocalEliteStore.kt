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

class LocalEliteStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _customPassword = MutableStateFlow(loadCustomPassword())
    val customPassword: StateFlow<String> = _customPassword.asStateFlow()

    private val _autoVirtualNameEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_AUTO_VIRTUAL_NAME, true)
    )
    val autoVirtualNameEnabled: StateFlow<Boolean> = _autoVirtualNameEnabled.asStateFlow()

    private val _freshNumberCheckEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_FRESH_NUMBER_CHECK, false)
    )
    val freshNumberCheckEnabled: StateFlow<Boolean> = _freshNumberCheckEnabled.asStateFlow()

    private val _numberHistory = MutableStateFlow(loadNumberHistory())
    val numberHistory: StateFlow<List<NumberHistoryEntry>> = _numberHistory.asStateFlow()

    private val knownUsedLock = Any()
    private val knownUsedSet: MutableSet<String> = loadKnownUsedNumbers()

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

    fun recordNumberHistory(entry: NumberHistoryEntry) {
        val normalizedNum = entry.number.trim()
        if (normalizedNum.isBlank()) return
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

    fun clearNumberHistory() {
        _numberHistory.value = emptyList()
        prefs.edit().remove(KEY_NUMBER_HISTORY).apply()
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
        private const val KEY_KNOWN_USED_NUMBERS = "known_used_facebook_numbers_v1"
        private const val KEY_NUMBER_HISTORY = "number_otp_history_no_pass_v1"
        private const val KEY_PENDING_AUTO_COPY_OTP = "pending_auto_copy_otp_v1"
        private const val KEY_PENDING_AUTO_COPY_NUMBER = "pending_auto_copy_number_v1"
        private const val KEY_PENDING_AUTO_COPY_DONE = "pending_auto_copy_done_v1"
    }
}
