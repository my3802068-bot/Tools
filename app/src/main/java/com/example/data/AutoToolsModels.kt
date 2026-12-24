package com.example.data

enum class ProxyProtocol(val label: String, val scheme: String) {
    HTTP("HTTP", "http"),
    HTTPS("HTTPS", "https"),
    SOCKS5("SOCKS5", "socks5");

    companion object {
        fun fromStored(value: String?): ProxyProtocol {
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: HTTP
        }
    }
}

data class ProxyConfigState(
    val enabled: Boolean = false,
    val protocol: ProxyProtocol = ProxyProtocol.HTTP,
    val host: String = "",
    val port: String = "",
    val username: String = "",
    val password: String = "",
    val statusMessage: String = "Proxy OFF"
) {
    val isConfigured: Boolean
        get() = host.trim().isNotBlank() && (port.trim().toIntOrNull() in 1..65535)

    val formattedEndpoint: String
        get() = if (isConfigured) "${protocol.scheme}://${host.trim()}:${port.trim()}" else ""
}

enum class NumberValidationStatus {
    PENDING,
    VERIFIED,
    INVALID
}

enum class NumberOutcomeStatus(val label: String) {
    USED("Used"),
    OK("OK"),
    ISSUE("Issue");

    companion object {
        fun fromStored(value: String?): NumberOutcomeStatus {
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: USED
        }
    }
}

data class TrackedNumberItem(
    val numberDigits: String,
    val displayNumber: String,
    val range: String = "",
    val country: String = "",
    val flagEmoji: String = "🌍",
    val isoCode: String = "",
    val validationStatus: NumberValidationStatus = NumberValidationStatus.PENDING,
    val validationNote: String = "Checking panel...",
    val outcomeStatus: NumberOutcomeStatus = NumberOutcomeStatus.USED,
    val otpCode: String = "",
    val lastMessage: String = "",
    val lastSender: String = "",
    val lastMessageUtc: String = "",
    val lastMessageKey: String = "",
    val addedAtMs: Long = System.currentTimeMillis(),
    val lastOtpAtMs: Long = 0L
) {
    val canShowOtp: Boolean
        get() = validationStatus == NumberValidationStatus.VERIFIED && otpCode.isNotBlank()

    val hasOtpReceived: Boolean
        get() = validationStatus == NumberValidationStatus.VERIFIED &&
            (otpCode.isNotBlank() || lastMessage.isNotBlank())
}

data class NexorPanelNumber(
    val numberDigits: String,
    val range: String
)

data class NexorSmsMessage(
    val dedupeKey: String,
    val numberDigits: String,
    val code: String,
    val fullMessage: String,
    val sender: String,
    val country: String,
    val flagEmoji: String,
    val isoCode: String,
    val timestampUtc: String
)

data class AccountTabInfo(
    val tabId: String,
    val indexNumber: Int,
    val label: String,
    val linkedNumberDigits: String = "",
    val currentUrl: String = "https://m.facebook.com",
    val loadingProgress: Int = 100,
    val canGoBack: Boolean = false,
    val pageError: String? = null
)

data class HistorySummary(
    val totalUsed: Int = 0,
    val codeReceived: Int = 0,
    val issueCount: Int = 0,
    val okCount: Int = 0,
    val invalidCount: Int = 0
)

enum class HistoryFilter(val label: String) {
    ALL("All"),
    CODE("Code"),
    OK("OK"),
    ISSUE("Issue"),
    INVALID("Invalid")
}

enum class SettingsTab(val label: String) {
    PROXY("Proxy"),
    NUMBERS("Numbers"),
    HISTORY("History"),
    ADMIN("Admin")
}

enum class AutoRunPhase {
    IDLE,
    PREPARING,
    OPENING_FORM,
    FILLING_FORM,
    WAITING_OTP_SCREEN,
    RESENDING_CODE,
    OTP_RECEIVED,
    COMPLETED,
    STOPPED,
    ERROR
}

data class AutoRunState(
    val isRunning: Boolean = false,
    val phase: AutoRunPhase = AutoRunPhase.IDLE,
    val currentIndex: Int = 0,
    val targetCount: Int = 0,
    val activeNumberDigits: String = "",
    val activeTabId: String = "",
    val resendAttempt: Int = 0,
    val maxResends: Int = 5,
    val completedAccounts: Int = 0,
    val otpHits: Int = 0,
    val statusText: String = "Ready"
)

object NumberNormalizer {
    fun digitsOnly(raw: String): String = raw.filter { it.isDigit() }

    fun displayFormat(raw: String): String {
        val d = digitsOnly(raw)
        return if (d.isNotBlank()) "+$d" else raw.trim()
    }

    fun isPlausiblePhone(raw: String): Boolean {
        val d = digitsOnly(raw)
        return d.length in 7..15
    }

    /**
     * Parses one or multiple phone numbers separated by newlines, spaces, commas, or semicolons.
     * Deduplicates while keeping input order.
     */
    fun parseBatchNumbers(rawInput: String): List<String> {
        val tokens = rawInput.split(Regex("[\\r\\n,;\\t]+"))
        val out = linkedSetOf<String>()
        for (token in tokens) {
            val trimmed = token.trim()
            if (trimmed.isBlank()) continue
            // Allow spaces inside a single phone number like "+509 3700 0001"
            val digits = digitsOnly(trimmed)
            if (digits.isNotBlank()) {
                out.add(digits)
            }
        }
        return out.toList()
    }

    fun maskMiddle(rawDigits: String): String {
        val d = digitsOnly(rawDigits)
        if (d.length <= 6) return "+$d"
        return "+${d.take(4)}****${d.takeLast(3)}"
    }
}
