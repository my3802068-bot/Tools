package com.example.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

class AutoToolsStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _proxyConfig = MutableStateFlow(loadProxyConfig())
    val proxyConfig: StateFlow<ProxyConfigState> = _proxyConfig.asStateFlow()

    private val _trackedNumbers = MutableStateFlow(loadTrackedNumbers())
    val trackedNumbers: StateFlow<List<TrackedNumberItem>> = _trackedNumbers.asStateFlow()

    private val _adminHandle = MutableStateFlow(
        prefs.getString(KEY_ADMIN_HANDLE, DEFAULT_ADMIN_HANDLE).orEmpty().ifBlank { DEFAULT_ADMIN_HANDLE }
    )
    val adminHandle: StateFlow<String> = _adminHandle.asStateFlow()

    private val _darkMode = MutableStateFlow(prefs.getBoolean(KEY_DARK_MODE, true))
    val darkMode: StateFlow<Boolean> = _darkMode.asStateFlow()

    private val _desktopMode = MutableStateFlow(prefs.getBoolean(KEY_DESKTOP_MODE, false))
    val desktopMode: StateFlow<Boolean> = _desktopMode.asStateFlow()

    private val _facebookMode = MutableStateFlow(
        prefs.getString(KEY_FACEBOOK_MODE, "Facebook Main").orEmpty().ifBlank { "Facebook Main" }
    )
    val facebookMode: StateFlow<String> = _facebookMode.asStateFlow()

    private val _accountTabIds = MutableStateFlow(loadAccountTabIds())
    val accountTabIds: StateFlow<List<String>> = _accountTabIds.asStateFlow()

    private val _targetAccountCount = MutableStateFlow(
        prefs.getInt(KEY_TARGET_ACCOUNT_COUNT, 10).coerceIn(1, 500)
    )
    val targetAccountCount: StateFlow<Int> = _targetAccountCount.asStateFlow()

    private val _defaultPassword = MutableStateFlow(
        prefs.getString(KEY_DEFAULT_PASSWORD, "").orEmpty()
    )
    val defaultPassword: StateFlow<String> = _defaultPassword.asStateFlow()

    private val seenKeysLock = Any()
    private val seenMessageKeys: MutableList<String> = loadSeenMessageKeys()

    fun saveProxyConfig(config: ProxyConfigState) {
        prefs.edit()
            .putBoolean(KEY_PROXY_ENABLED, config.enabled)
            .putString(KEY_PROXY_PROTOCOL, config.protocol.name)
            .putString(KEY_PROXY_HOST, config.host.trim())
            .putString(KEY_PROXY_PORT, config.port.trim())
            .putString(KEY_PROXY_USER, config.username.trim())
            .putString(KEY_PROXY_PASS, config.password)
            .apply()
        _proxyConfig.value = config
    }

    private fun loadProxyConfig(): ProxyConfigState {
        val enabled = prefs.getBoolean(KEY_PROXY_ENABLED, false)
        val proto = ProxyProtocol.fromStored(prefs.getString(KEY_PROXY_PROTOCOL, "HTTP"))
        val host = prefs.getString(KEY_PROXY_HOST, "").orEmpty()
        val port = prefs.getString(KEY_PROXY_PORT, "").orEmpty()
        val user = prefs.getString(KEY_PROXY_USER, "").orEmpty()
        val pass = prefs.getString(KEY_PROXY_PASS, "").orEmpty()
        val msg = if (enabled && host.isNotBlank() && port.isNotBlank()) {
            "Proxy ON • ${proto.label} $host:$port"
        } else {
            "Proxy OFF"
        }
        return ProxyConfigState(
            enabled = enabled,
            protocol = proto,
            host = host,
            port = port,
            username = user,
            password = pass,
            statusMessage = msg
        )
    }

    fun setAdminHandle(handle: String) {
        val cleaned = handle.trim().removePrefix("@").ifBlank { DEFAULT_ADMIN_HANDLE }
        prefs.edit().putString(KEY_ADMIN_HANDLE, cleaned).apply()
        _adminHandle.value = cleaned
    }

    fun setDarkMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DARK_MODE, enabled).apply()
        _darkMode.value = enabled
    }

    fun setDesktopMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DESKTOP_MODE, enabled).apply()
        _desktopMode.value = enabled
    }

    fun setFacebookMode(mode: String) {
        prefs.edit().putString(KEY_FACEBOOK_MODE, mode).apply()
        _facebookMode.value = mode
    }

    fun setTargetAccountCount(count: Int) {
        val clamped = count.coerceIn(1, 500)
        prefs.edit().putInt(KEY_TARGET_ACCOUNT_COUNT, clamped).apply()
        _targetAccountCount.value = clamped
    }

    fun setDefaultPassword(password: String) {
        val clean = password.trim()
        prefs.edit().putString(KEY_DEFAULT_PASSWORD, clean).apply()
        _defaultPassword.value = clean
    }

    fun saveAccountTabIds(ids: List<String>) {
        val safeIds = if (ids.isEmpty()) listOf("acc_1") else ids
        val arr = JSONArray()
        safeIds.forEach { arr.put(it) }
        prefs.edit().putString(KEY_ACCOUNT_TABS, arr.toString()).apply()
        _accountTabIds.value = safeIds
    }

    private fun loadAccountTabIds(): List<String> {
        val raw = prefs.getString(KEY_ACCOUNT_TABS, null).orEmpty()
        if (raw.isBlank()) return listOf("acc_1")
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<String>()
            for (i in 0 until arr.length()) {
                val id = arr.optString(i).trim()
                if (id.isNotBlank()) list.add(id)
            }
            if (list.isEmpty()) listOf("acc_1") else list
        } catch (_: Throwable) {
            listOf("acc_1")
        }
    }

    fun upsertNumbers(items: List<TrackedNumberItem>) {
        if (items.isEmpty()) return
        synchronized(this) {
            val current = _trackedNumbers.value.toMutableList()
            for (item in items) {
                val idx = current.indexOfFirst { it.numberDigits == item.numberDigits }
                if (idx >= 0) {
                    current[idx] = item
                } else {
                    current.add(0, item)
                }
            }
            val trimmed = current.take(500)
            _trackedNumbers.value = trimmed
            persistTrackedNumbers(trimmed)
        }
    }

    fun updateNumber(digits: String, transform: (TrackedNumberItem) -> TrackedNumberItem) {
        val clean = NumberNormalizer.digitsOnly(digits)
        synchronized(this) {
            val current = _trackedNumbers.value.toMutableList()
            val idx = current.indexOfFirst { it.numberDigits == clean }
            if (idx >= 0) {
                current[idx] = transform(current[idx])
                _trackedNumbers.value = current
                persistTrackedNumbers(current)
            }
        }
    }

    fun removeNumber(digits: String) {
        val clean = NumberNormalizer.digitsOnly(digits)
        synchronized(this) {
            val next = _trackedNumbers.value.filterNot { it.numberDigits == clean }
            _trackedNumbers.value = next
            persistTrackedNumbers(next)
        }
    }

    fun clearAllNumbers() {
        synchronized(this) {
            _trackedNumbers.value = emptyList()
            prefs.edit().remove(KEY_TRACKED_NUMBERS).apply()
        }
    }

    fun markMessageSeen(dedupeKey: String): Boolean {
        if (dedupeKey.isBlank()) return false
        synchronized(seenKeysLock) {
            if (seenMessageKeys.contains(dedupeKey)) return false
            seenMessageKeys.add(dedupeKey)
            while (seenMessageKeys.size > 1500) {
                seenMessageKeys.removeAt(0)
            }
            val arr = JSONArray()
            seenMessageKeys.forEach { arr.put(it) }
            prefs.edit().putString(KEY_SEEN_MSG_KEYS, arr.toString()).apply()
            return true
        }
    }

    private fun loadSeenMessageKeys(): MutableList<String> {
        val raw = prefs.getString(KEY_SEEN_MSG_KEYS, null).orEmpty()
        if (raw.isBlank()) return mutableListOf()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<String>()
            for (i in 0 until arr.length()) {
                val s = arr.optString(i)
                if (s.isNotBlank()) list.add(s)
            }
            list
        } catch (_: Throwable) {
            mutableListOf()
        }
    }

    private fun persistTrackedNumbers(list: List<TrackedNumberItem>) {
        val arr = JSONArray()
        list.forEach { n ->
            arr.put(
                JSONObject().apply {
                    put("numberDigits", n.numberDigits)
                    put("displayNumber", n.displayNumber)
                    put("range", n.range)
                    put("country", n.country)
                    put("flagEmoji", n.flagEmoji)
                    put("isoCode", n.isoCode)
                    put("validationStatus", n.validationStatus.name)
                    put("validationNote", n.validationNote)
                    put("outcomeStatus", n.outcomeStatus.name)
                    put("otpCode", n.otpCode)
                    put("lastMessage", n.lastMessage)
                    put("lastSender", n.lastSender)
                    put("lastMessageUtc", n.lastMessageUtc)
                    put("lastMessageKey", n.lastMessageKey)
                    put("addedAtMs", n.addedAtMs)
                    put("lastOtpAtMs", n.lastOtpAtMs)
                }
            )
        }
        prefs.edit().putString(KEY_TRACKED_NUMBERS, arr.toString()).apply()
    }

    private fun loadTrackedNumbers(): List<TrackedNumberItem> {
        val raw = prefs.getString(KEY_TRACKED_NUMBERS, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val out = mutableListOf<TrackedNumberItem>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val digits = NumberNormalizer.digitsOnly(obj.optString("numberDigits", ""))
                if (digits.isBlank()) continue
                val statusName = obj.optString("validationStatus", NumberValidationStatus.PENDING.name)
                val status = runCatching { NumberValidationStatus.valueOf(statusName) }
                    .getOrDefault(NumberValidationStatus.PENDING)
                val isVerified = status == NumberValidationStatus.VERIFIED
                val country = obj.optString("country", "").ifBlank {
                    CountryFlagHelper.countryNameFor("", digits)
                }
                val iso = obj.optString("isoCode", "").ifBlank {
                    CountryFlagHelper.isoCodeFor(country, digits)
                }
                val flag = obj.optString("flagEmoji", "").ifBlank {
                    CountryFlagHelper.flagFor(country, digits)
                }
                out.add(
                    TrackedNumberItem(
                        numberDigits = digits,
                        displayNumber = obj.optString("displayNumber", NumberNormalizer.displayFormat(digits)),
                        range = obj.optString("range", ""),
                        country = country,
                        flagEmoji = flag,
                        isoCode = iso,
                        validationStatus = status,
                        validationNote = obj.optString("validationNote", ""),
                        outcomeStatus = NumberOutcomeStatus.fromStored(obj.optString("outcomeStatus", "USED")),
                        // Never restore or show OTP codes on non-verified numbers
                        otpCode = if (isVerified) obj.optString("otpCode", "") else "",
                        lastMessage = if (isVerified) obj.optString("lastMessage", "") else "",
                        lastSender = if (isVerified) obj.optString("lastSender", "") else "",
                        lastMessageUtc = if (isVerified) obj.optString("lastMessageUtc", "") else "",
                        lastMessageKey = if (isVerified) obj.optString("lastMessageKey", "") else "",
                        addedAtMs = obj.optLong("addedAtMs", System.currentTimeMillis()),
                        lastOtpAtMs = if (isVerified) obj.optLong("lastOtpAtMs", 0L) else 0L
                    )
                )
            }
            out.sortedByDescending { it.addedAtMs }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    companion object {
        const val DEFAULT_ADMIN_HANDLE = "shakib_Ahmed_007"
        private const val PREFS_NAME = "elite_auto_tools_v2"
        private const val KEY_PROXY_ENABLED = "proxy_enabled"
        private const val KEY_PROXY_PROTOCOL = "proxy_protocol"
        private const val KEY_PROXY_HOST = "proxy_host"
        private const val KEY_PROXY_PORT = "proxy_port"
        private const val KEY_PROXY_USER = "proxy_user"
        private const val KEY_PROXY_PASS = "proxy_pass"
        private const val KEY_ADMIN_HANDLE = "admin_handle"
        private const val KEY_DARK_MODE = "dark_mode"
        private const val KEY_DESKTOP_MODE = "desktop_mode"
        private const val KEY_FACEBOOK_MODE = "facebook_mode"
        private const val KEY_ACCOUNT_TABS = "account_tabs_v2"
        private const val KEY_TARGET_ACCOUNT_COUNT = "target_account_count_v1"
        private const val KEY_DEFAULT_PASSWORD = "default_password_v1"
        private const val KEY_TRACKED_NUMBERS = "tracked_numbers_v2"
        private const val KEY_SEEN_MSG_KEYS = "seen_msg_keys_v2"

        @Volatile
        private var INSTANCE: AutoToolsStore? = null

        fun getInstance(context: Context): AutoToolsStore {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: AutoToolsStore(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
