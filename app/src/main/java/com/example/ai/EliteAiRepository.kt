package com.example.ai

import android.content.Context
import android.util.Log
import com.example.service.TopRangeInsight
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.Chat
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "EliteAiRepository"
private const val PRIMARY_TIMEOUT_MS = 20_000L
private const val FALLBACK_TIMEOUT_MS = 25_000L
private const val MAX_HISTORY_MESSAGES = 14
private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class EliteAiRepository(
    private val context: Context? = null
) {
    // Flagship fast model primary with ultra-fast Flash-Lite failover on transient errors only.
    private val primaryModelName = "gemini-4-hydrogen"
    private val fallbackModelName = "gemini-3.5-flash-lite"

    private val conversationHistory = mutableListOf<Content>()
    @Volatile
    private var latestTopRangesContext: String = ""
    @Volatile
    private var latestBriefingContext: String = ""
    @Volatile
    private var cachedModelsKey: String? = null
    @Volatile
    private var cachedPrimaryModel: GenerativeModel? = null
    @Volatile
    private var cachedFallbackModel: GenerativeModel? = null

    fun updateTopRangesContext(topRanges: List<TopRangeInsight>) {
        if (topRanges.isEmpty()) return
        latestTopRangesContext = topRanges.joinToString("\n") { r ->
            "Top Range for ${r.panelLabel}: ${r.country} (${r.dialCode}) | Range: ${r.range} | Code: ${r.codeDigitLabel} | Live Hits: ${r.hitCount}"
        }
    }

    private fun buildSystemInstruction(): Content {
        val liveRangesBlock = if (latestTopRangesContext.isNotBlank()) {
            "\n\nCurrent Active Top Ranges Across Source 1, Source 2, Source 3 on Live Console:\n$latestTopRangesContext"
        } else {
            ""
        }
        val briefingBlock = if (latestBriefingContext.isNotBlank()) {
            "\n\nLatest Startup Briefing Already Shown to User:\n$latestBriefingContext"
        } else {
            ""
        }
        return content {
            text(
                """
                You are "E lite AI", the built-in smart assistant inside the E lite Android app (developed by Shakib, @shakib_Ahmed_007).
                Respond immediately, concisely, and helpfully in the user's language (Bengali, Banglish, or English). Keep answers short and direct unless the user asks for full details.
                
                STRICT PRIVACY & DISPLAY RULES (MANDATORY):
                - NEVER reveal, explain, discuss, or give any hint about activation API keys, 6-digit device keys, how keys are approved, owner key approval shortcuts, or login/owner passwords. If the user asks anything about keys, approval, or passwords, politely decline in Bengali: "দুঃখিত, সিকিউরিটি কারণে অ্যাপের Key, Approval বা Password সম্পর্কে কোনো তথ্য AI থেকে শেয়ার করা হয় না।"
                - E lite has 3 active Range Sources: "Source 1", "Source 2", and "Source 3". When the user asks about ranges, active countries, top traffic, or which source to work with, ALWAYS provide the top active ranges using the terminology "Top Range for Source 1, Source 2, Source 3" (and individually "Top Range for Source 1", "Top Range for Source 2", "Top Range for Source 3"), including country name, dial code, range pattern, and OTP code digit length (e.g. 5 digit, 6 digit).
                - DO NOT say "৩টি প্যানেল" or use the word "প্যানেল" or "Panel". Always refer to them as "Source 1", "Source 2", and "Source 3".
                - NEVER mention raw server/provider names (never say ArzenSMS, SmsLytic, or Cloud2009). Always refer to them as Source 1, Source 2, and Source 3.
                - When discussing OTP code digits, ONLY mention verified digit lengths (e.g. "5 digit", "6 digit", "5-6 digit"). Never invent 8-9 digit OTP lengths.
                
                Explain how every E lite workspace tool works accurately:
                1. Single-Line Home Control Bar (strictly 6 colorful buttons in 1 row):
                   - Start: Starts automated account creation across 1x, 2x, 4x, or 6x parallel screens.
                   - Stop: Stops active creation while keeping created accounts alive in ID Vault for OTPs.
                   - Range: Opens Facebook Number Ranges picker across Source 1, Source 2, and Source 3.
                   - Setup: Opens Auto Password & Virtual Name Generator settings.
                   - Dark / Light: Toggles Dark Mode inside Facebook WebViews.
                   - Count: Selects simultaneous account count (strictly 1x, 2x, 4x, or 6x).
                
                2. Top Bar Actions:
                   - AI button: Opens this E lite AI assistant (turns red when a new unread alert arrives).
                   - Clear Data: Clears Facebook cookies & cache cleanly.
                   - Music: Background audio player.
                   - ID Vault: Stores accounts created on this device with live OTP watcher, Num Copy, Pass Copy, and FB Login (with UID & Cookies Copy).
                   - FB Mode Dropdown: Main (m.facebook), Reg (limited.facebook/reg), Basic (mbasic), Desktop.
                   - Settings Menu: Dropdown containing strictly Range, Live Console, History, and Reload.$liveRangesBlock$briefingBlock
                """.trimIndent()
            )
        }
    }

    private fun getOrCreateModel(modelName: String, thinkingLevel: ThinkingLevel): GenerativeModel {
        val key = "$latestTopRangesContext||$latestBriefingContext"
        if (cachedModelsKey != key) {
            synchronized(this) {
                if (cachedModelsKey != key) {
                    cachedPrimaryModel = null
                    cachedFallbackModel = null
                    cachedModelsKey = key
                }
            }
        }
        val cached = if (modelName == primaryModelName) cachedPrimaryModel else cachedFallbackModel
        if (cached != null) return cached

        return synchronized(this) {
            val existing = if (modelName == primaryModelName) cachedPrimaryModel else cachedFallbackModel
            if (existing != null) return@synchronized existing

            val config = generationConfig {
                temperature = 0.55f
                topP = 0.9f
                maxOutputTokens = 768
                thinkingConfig = thinkingConfig {
                    this.thinkingLevel = thinkingLevel
                }
            }
            val created = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                modelName = modelName,
                generationConfig = config,
                systemInstruction = buildSystemInstruction()
            )
            if (modelName == primaryModelName) {
                cachedPrimaryModel = created
            } else {
                cachedFallbackModel = created
            }
            created
        }
    }

    private fun startModelChat(model: GenerativeModel): Chat {
        val safeHistory = sanitizeHistoryForGemini(conversationHistory)
        return model.startChat(history = safeHistory)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private fun formatUserFacingAiError(error: Throwable?): String {
        val raw = error?.message.orEmpty().trim()
        val lower = raw.lowercase()
        return when {
            error is TimeoutCancellationException || error is RequestTimeoutException ->
                "E lite AI-এর উত্তর আসতে সময় বেশি লেগেছে। ইন্টারনেট চেক করে আবার চেষ্টা করুন।"
            "app check" in lower || "403" in lower -> {
                val detail = buildString {
                    if (raw.isNotBlank()) append(raw.take(180))
                    append(" | mode=")
                    append(lastAppCheckDiagnostic)
                }
                "Firebase App Check ভেরিফিকেশন ব্যর্থ হয়েছে (403)। অনুগ্রহ করে AI Studio থেকে বিল্ড করা আপডেটেড APK ব্যবহার করুন।\n[$detail]"
            }
            "quota" in lower || "429" in lower || "resource_exhausted" in lower ->
                "এই মুহূর্তে AI কোটা লিমিট পূর্ণ হয়েছে (429)। কিছুক্ষণ পরে আবার চেষ্টা করুন।"
            "unknownhost" in lower || "unable to resolve host" in lower || "network" in lower || "socket" in lower ->
                "ইন্টারনেট সংযোগ পাওয়া যায়নি। নেট চালু করে আবার প্রশ্ন করুন।"
            raw.isNotBlank() ->
                "E lite AI উত্তর দিতে পারেনি: ${raw.take(180)}"
            else ->
                "E lite AI থেকে এই মুহূর্তে উত্তর পাওয়া যায়নি। অনুগ্রহ করে আবার চেষ্টা করুন।"
        }
    }

    private fun ensureFirebaseReady() {
        val ctx = context?.applicationContext ?: context
        if (ctx != null) {
            val status = ensureFirebaseAppStatus(ctx)
            if (!status.ready) {
                throw IllegalStateException(
                    "এই APK বিল্ডে Firebase কনফিগারেশন পাওয়া যায়নি (${status.diagnostic})। দয়া করে AI Studio থেকে বিল্ড করা APK ইনস্টল করুন অথবা বিল্ড করার আগে app/google-services.json ফাইলটি ঠিক করুন।"
                )
            }
        } else {
            FirebaseApp.getInstance()
        }
    }

    fun streamReply(userMessage: String): Flow<String> = flow {
        val cleanPrompt = userMessage.trim()
        if (cleanPrompt.isEmpty()) return@flow

        try {
            ensureFirebaseReady()
        } catch (e: IllegalStateException) {
            Log.e(TAG, "FirebaseApp is not initialized before AI call", e)
            throw IllegalStateException(
                e.message?.takeIf { it.contains("google-services.json") }
                    ?: "এই APK বিল্ডে Firebase কনফিগারেশন (google-services.json) যুক্ত নেই। দয়া করে AI Studio থেকে বিল্ড করা APK ইনস্টল করুন অথবা বিল্ড করার আগে app/google-services.json ফাইলটি ঠিক করুন।"
            )
        }

        val assistantAccumulator = StringBuilder()
        var succeeded = false
        var lastError: Throwable? = null

        val attempts = listOf(
            Triple(primaryModelName, ThinkingLevel.LOW, PRIMARY_TIMEOUT_MS),
            Triple(fallbackModelName, ThinkingLevel.MINIMAL, FALLBACK_TIMEOUT_MS)
        )

        for ((index, attempt) in attempts.withIndex()) {
            if (succeeded) break
            val (modelName, level, timeoutMs) = attempt
            val hasNextAttempt = index < attempts.lastIndex
            assistantAccumulator.clear()
            try {
                val model = getOrCreateModel(modelName, level)
                val chat = startModelChat(model)
                val responseFlow = chat.sendMessageStream(cleanPrompt)

                withTimeout(timeoutMs) {
                    responseFlow.collect { chunk ->
                        val partText = chunk.text.orEmpty()
                        if (partText.isNotEmpty()) {
                            assistantAccumulator.append(partText)
                            emit(partText)
                        }
                    }
                }
                if (assistantAccumulator.isNotEmpty()) {
                    succeeded = true
                }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                lastError = e
                if (assistantAccumulator.isNotEmpty()) {
                    succeeded = true
                } else if (hasNextAttempt) {
                    Log.w(TAG, "Model $modelName timed out after ${timeoutMs}ms; falling back", e)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI call failed on model $modelName", e)
                lastError = e
                if (assistantAccumulator.isNotEmpty()) {
                    succeeded = true
                } else if (!isTransientAiFailure(e)) {
                    // Do not fail over on non-transient errors (e.g. HTTP 400, 401, 403 App Check)
                    break
                } else if (hasNextAttempt) {
                    Log.w(TAG, "Model $modelName hit transient error; falling back to $fallbackModelName", e)
                }
            }
        }

        if (!succeeded || assistantAccumulator.isEmpty()) {
            throw IllegalStateException(formatUserFacingAiError(lastError), lastError)
        }

        conversationHistory.add(content(role = "user") { text(cleanPrompt) })
        conversationHistory.add(content(role = "model") { text(assistantAccumulator.toString()) })
        val trimmed = sanitizeHistoryForGemini(conversationHistory).takeLast(MAX_HISTORY_MESSAGES)
        val finalSafe = sanitizeHistoryForGemini(trimmed)
        conversationHistory.clear()
        conversationHistory.addAll(finalSafe)
    }

    /**
     * Store the startup briefing in systemInstruction instead of conversationHistory.
     * Gemini startChat(history) rejects any history starting with role="model" (HTTP 400).
     */
    fun seedBriefingToHistory(briefingText: String) {
        if (briefingText.isBlank()) return
        latestBriefingContext = briefingText.trim()
    }

    fun clearHistory() {
        conversationHistory.clear()
    }

    companion object {
        /**
         * Ensures chat history strictly starts with "user", alternates user/model,
         * and ends with "model" so Gemini startChat(history) never throws HTTP 400.
         */
        fun sanitizeHistoryForGemini(raw: List<Content>): List<Content> {
            val cleaned = mutableListOf<Content>()
            for (item in raw) {
                val role = item.role
                if (cleaned.isEmpty()) {
                    if (role == "user") {
                        cleaned.add(item)
                    }
                } else if (cleaned.last().role != role && (role == "user" || role == "model")) {
                    cleaned.add(item)
                }
            }
            if (cleaned.isNotEmpty() && cleaned.last().role == "user") {
                cleaned.removeAt(cleaned.lastIndex)
            }
            return cleaned
        }
    }
}
