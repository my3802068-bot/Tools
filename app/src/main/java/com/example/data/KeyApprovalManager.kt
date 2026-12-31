package com.example.data

import java.security.MessageDigest
import java.security.SecureRandom

data class ApprovedKeyEntry(
    val deviceKey: String,
    val approvalCode: String,
    val approvedAtMs: Long,
    val note: String = ""
)

object KeyApprovalManager {
    const val MASTER_PASSWORD = "snshakib72327"
    private const val SALT = "ELITE_SNSHAKIB_OFFLINE_AUTH_2026_V1"
    private val random = SecureRandom()

    fun generateRandomSixDigitKey(): String {
        val value = 100_000 + random.nextInt(900_000)
        return value.toString()
    }

    /**
     * Purely offline, zero-Firebase deterministic 6-digit approval code
     * derived from any user's 6-digit device key.
     */
    fun computeApprovalCode(deviceKey: String): String {
        val clean = normalizeSixDigits(deviceKey)
        if (clean.length != 6) return ""
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
                .digest("$clean:$SALT".toByteArray(Charsets.UTF_8))
            val b0 = digest[0].toInt() and 0xFF
            val b1 = digest[1].toInt() and 0xFF
            val b2 = digest[2].toInt() and 0xFF
            val b3 = digest[3].toInt() and 0xFF
            val combined = ((b0 shl 24) or (b1 shl 16) or (b2 shl 8) or b3).toLong() and 0xFFFFFFFFL
            val codeNum = 100_000L + (combined % 900_000L)
            codeNum.toString()
        } catch (_: Throwable) {
            val fallback = (clean.toLongOrNull() ?: 123456L) * 7919L + 104729L
            (100_000L + (fallback % 900_000L)).toString()
        }
    }

    fun isMasterPassword(input: String): Boolean {
        return input.trim() == MASTER_PASSWORD
    }

    fun isApprovalCodeValid(deviceKey: String, enteredCode: String): Boolean {
        val cleanKey = normalizeSixDigits(deviceKey)
        val cleanCode = normalizeSixDigits(enteredCode)
        if (cleanKey.length != 6 || cleanCode.length != 6) return false
        return computeApprovalCode(cleanKey) == cleanCode
    }

    fun normalizeSixDigits(raw: String): String {
        return raw.filter { it.isDigit() }.take(6)
    }
}
