package com.example.data

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class NexorApiException(
    val code: String,
    val httpStatus: Int = 0,
    message: String
) : IOException(message)

sealed class NumberVerificationResult {
    data class Verified(val range: String) : NumberVerificationResult()
    data class NotInPanel(val reason: String) : NumberVerificationResult()
    data class ApiKeyMissing(val reason: String) : NumberVerificationResult()
    data class Error(val reason: String, val httpStatus: Int = 0) : NumberVerificationResult()
}

class NexorIprnApi {
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var cachedMessagesEndpoint: String? = null

    @Volatile
    private var rateLimitedUntilMs: Long = 0L

    fun isApiKeyConfigured(): Boolean {
        val key = safeApiKey()
        return key.isNotBlank() &&
            !key.startsWith("YOUR_", ignoreCase = true) &&
            !key.contains("PLACEHOLDER", ignoreCase = true)
    }

    private fun safeApiKey(): String {
        return runCatching { BuildConfig.NEXOR_API_KEY.trim() }.getOrDefault("")
    }

    private fun buildRequest(url: String, apiKey: String): Request {
        return Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $apiKey")
            .header("Accept", "application/json")
            .header("User-Agent", "EliteAutoTools/2.0")
            .get()
            .build()
    }

    private fun checkRateLimitWindow(): Long {
        val now = System.currentTimeMillis()
        val waitMs = rateLimitedUntilMs - now
        return if (waitMs > 0L) waitMs else 0L
    }

    private fun recordRetryAfter(retryAfterHeader: String?) {
        val seconds = retryAfterHeader?.trim()?.toLongOrNull()?.coerceIn(2L, 120L) ?: 10L
        rateLimitedUntilMs = System.currentTimeMillis() + (seconds * 1000L)
    }

    suspend fun fetchNumbers(
        search: String = "",
        range: String = "",
        cli: String = ""
    ): Result<Pair<Int, List<NexorPanelNumber>>> = withContext(Dispatchers.IO) {
        runCatching {
            val apiKey = safeApiKey()
            if (!isApiKeyConfigured()) {
                throw NexorApiException(
                    code = "missing_api_key",
                    message = "Add NEXOR_API_KEY in the Secrets panel in AI Studio"
                )
            }
            val waitMs = checkRateLimitWindow()
            if (waitMs > 0L) {
                throw NexorApiException(
                    code = "rate_limited",
                    httpStatus = 429,
                    message = "Rate limited by nexor-iprn.com. Retry in ${(waitMs / 1000L).coerceAtLeast(1L)}s"
                )
            }

            val base = "$BASE_URL/api/sms/numbers".toHttpUrlOrNull()
                ?: throw NexorApiException("bad_url", message = "Invalid numbers API URL")
            val url = base.newBuilder().apply {
                addQueryParameter("client_key", apiKey)
                val s = search.trim()
                val r = range.trim()
                val c = cli.trim()
                if (s.isNotBlank()) addQueryParameter("search", s)
                if (r.isNotBlank()) addQueryParameter("range", r)
                if (c.isNotBlank()) addQueryParameter("cli", c)
            }.build().toString()

            client.newCall(buildRequest(url, apiKey)).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                when (resp.code) {
                    401 -> throw NexorApiException(
                        code = "unauthorized",
                        httpStatus = 401,
                        message = "Invalid or inactive NEXOR_API_KEY (401)"
                    )
                    429 -> {
                        recordRetryAfter(resp.header("Retry-After"))
                        throw NexorApiException(
                            code = "rate_limited",
                            httpStatus = 429,
                            message = "Too many requests (429). Waiting before retry"
                        )
                    }
                }
                if (!resp.isSuccessful) {
                    throw NexorApiException(
                        code = "http_${resp.code}",
                        httpStatus = resp.code,
                        message = "Panel numbers error (${resp.code})"
                    )
                }

                val parsedList = mutableListOf<NexorPanelNumber>()
                var totalCount = 0
                val trimmed = body.trim()
                if (trimmed.startsWith("{")) {
                    val root = JSONObject(trimmed)
                    totalCount = root.optInt("total", 0)
                    val arr = root.optJSONArray("data")
                        ?: root.optJSONArray("numbers")
                        ?: JSONArray()
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val num = NumberNormalizer.digitsOnly(
                            obj.optString("number").ifBlank { obj.optString("phone") }
                        )
                        if (num.isNotBlank()) {
                            parsedList.add(
                                NexorPanelNumber(
                                    numberDigits = num,
                                    range = obj.optString("range", "").trim()
                                )
                            )
                        }
                    }
                } else if (trimmed.startsWith("[")) {
                    val arr = JSONArray(trimmed)
                    for (i in 0 until arr.length()) {
                        val item = arr.opt(i)
                        if (item is JSONObject) {
                            val num = NumberNormalizer.digitsOnly(
                                item.optString("number").ifBlank { item.optString("phone") }
                            )
                            if (num.isNotBlank()) {
                                parsedList.add(
                                    NexorPanelNumber(
                                        numberDigits = num,
                                        range = item.optString("range", "").trim()
                                    )
                                )
                            }
                        } else if (item is String) {
                            val num = NumberNormalizer.digitsOnly(item)
                            if (num.isNotBlank()) {
                                parsedList.add(NexorPanelNumber(num, ""))
                            }
                        }
                    }
                    totalCount = parsedList.size
                }
                if (totalCount < parsedList.size) totalCount = parsedList.size
                totalCount to parsedList
            }
        }
    }

    /**
     * Strictly verifies that the exact normalized digits belong to the user's allocated
     * nexor-iprn.com numbers. Partial/substring/random numbers return NotInPanel.
     */
    suspend fun verifyExactNumber(rawDigits: String): NumberVerificationResult {
        val clean = NumberNormalizer.digitsOnly(rawDigits)
        if (!NumberNormalizer.isPlausiblePhone(clean)) {
            return NumberVerificationResult.NotInPanel("Invalid phone format")
        }
        if (!isApiKeyConfigured()) {
            return NumberVerificationResult.ApiKeyMissing("Add NEXOR_API_KEY in Secrets panel")
        }
        val res = fetchNumbers(search = clean)
        return res.fold(
            onSuccess = { (_, list) ->
                val exact = list.firstOrNull { it.numberDigits == clean }
                if (exact != null) {
                    NumberVerificationResult.Verified(exact.range)
                } else {
                    NumberVerificationResult.NotInPanel("Not in your nexor-iprn panel")
                }
            },
            onFailure = { err ->
                val apiErr = err as? NexorApiException
                if (apiErr?.code == "missing_api_key") {
                    NumberVerificationResult.ApiKeyMissing(apiErr.message ?: "Missing API key")
                } else {
                    NumberVerificationResult.Error(
                        reason = err.message ?: "Verification failed",
                        httpStatus = apiErr?.httpStatus ?: 0
                    )
                }
            }
        )
    }

    /**
     * Fetches incoming SMS messages from nexor-iprn.com.
     * Caches the first responding JSON endpoint among standard nexor-iprn paths.
     * Never retries immediately on 401 or 429.
     */
    suspend fun fetchMessages(
        cli: String = "",
        limit: Int = 100
    ): Result<List<NexorSmsMessage>> = withContext(Dispatchers.IO) {
        runCatching {
            val apiKey = safeApiKey()
            if (!isApiKeyConfigured()) {
                throw NexorApiException(
                    code = "missing_api_key",
                    message = "Add NEXOR_API_KEY in the Secrets panel in AI Studio"
                )
            }
            val waitMs = checkRateLimitWindow()
            if (waitMs > 0L) {
                throw NexorApiException(
                    code = "rate_limited",
                    httpStatus = 429,
                    message = "Rate limited (429). Next check in ${(waitMs / 1000L).coerceAtLeast(1L)}s"
                )
            }

            val candidates = cachedMessagesEndpoint?.let { listOf(it) } ?: MESSAGE_ENDPOINT_CANDIDATES
            var lastError: Throwable? = null

            for (path in candidates) {
                val base = "$BASE_URL$path".toHttpUrlOrNull() ?: continue
                val url = base.newBuilder().apply {
                    addQueryParameter("client_key", apiKey)
                    if (cli.isNotBlank()) addQueryParameter("cli", cli.trim())
                    addQueryParameter("limit", limit.toString())
                }.build().toString()

                try {
                    client.newCall(buildRequest(url, apiKey)).execute().use { resp ->
                        val body = resp.body?.string().orEmpty()
                        when (resp.code) {
                            401 -> throw NexorApiException(
                                code = "unauthorized",
                                httpStatus = 401,
                                message = "Invalid or inactive NEXOR_API_KEY (401)"
                            )
                            429 -> {
                                recordRetryAfter(resp.header("Retry-After"))
                                throw NexorApiException(
                                    code = "rate_limited",
                                    httpStatus = 429,
                                    message = "Over 120 req/min (429). Slowing down polling"
                                )
                            }
                            404, 405 -> {
                                lastError = NexorApiException(
                                    code = "not_found",
                                    httpStatus = resp.code,
                                    message = "Endpoint $path not found (${resp.code})"
                                )
                                return@use
                            }
                        }
                        if (!resp.isSuccessful) {
                            throw NexorApiException(
                                code = "http_${resp.code}",
                                httpStatus = resp.code,
                                message = "Messages API error (${resp.code})"
                            )
                        }

                        val trimmed = body.trim()
                        if (trimmed.startsWith("[") || trimmed.startsWith("{")) {
                            cachedMessagesEndpoint = path
                            return@runCatching parseMessagesPayload(trimmed)
                        }
                    }
                } catch (e: NexorApiException) {
                    if (e.code == "unauthorized" || e.code == "rate_limited") throw e
                    lastError = e
                }
            }

            throw lastError ?: NexorApiException(
                code = "messages_endpoint_unavailable",
                message = "Could not reach nexor-iprn messages endpoint"
            )
        }
    }

    private fun parseMessagesPayload(rawJson: String): List<NexorSmsMessage> {
        val arr: JSONArray = when {
            rawJson.startsWith("[") -> JSONArray(rawJson)
            rawJson.startsWith("{") -> {
                val root = JSONObject(rawJson)
                root.optJSONArray("data")
                    ?: root.optJSONArray("messages")
                    ?: root.optJSONArray("sms")
                    ?: root.optJSONArray("items")
                    ?: root.optJSONArray("results")
                    ?: JSONArray()
            }
            else -> return emptyList()
        }

        val out = mutableListOf<NexorSmsMessage>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val rawNum = obj.safeString(
                "number", "destination", "to", "phone", "recipient", "msisdn"
            )
            val numDigits = NumberNormalizer.digitsOnly(rawNum)
            if (numDigits.isBlank()) continue

            val fullMsg = obj.safeString(
                "message", "text", "sms", "body", "content", "msg"
            )
            val providedCode = obj.safeString("code", "otp", "pin")
            val extractedCode = providedCode.ifBlank { extractOtpCode(fullMsg) }
            val sender = obj.safeString("cli", "sender", "service", "from", "source")
            val country = obj.safeString("country", "country_name")
            val flag = obj.safeString("flag", "flag_emoji")
            val iso = obj.safeString("iso", "iso_code", "country_code")
            val rawUtc = obj.safeString(
                "timestamp", "time", "created_at", "date", "received_at", "datetime"
            )
            val msgId = obj.safeString("id", "uuid", "message_id")
            val dedupeKey = if (msgId.isNotBlank()) {
                "id:$msgId|$rawUtc|$numDigits"
            } else {
                "$numDigits|$rawUtc|$sender|$fullMsg"
            }

            out.add(
                NexorSmsMessage(
                    dedupeKey = dedupeKey,
                    numberDigits = numDigits,
                    code = extractedCode,
                    fullMessage = fullMsg,
                    sender = sender,
                    country = country,
                    flagEmoji = flag,
                    isoCode = iso,
                    timestampUtc = rawUtc
                )
            )
        }
        return out
    }

    private fun JSONObject.safeString(vararg keys: String): String {
        for (k in keys) {
            if (!has(k) || isNull(k)) continue
            val value = optString(k, "").trim()
            if (value.isNotBlank() &&
                !value.equals("null", ignoreCase = true) &&
                !value.equals("undefined", ignoreCase = true)
            ) {
                return value
            }
        }
        return ""
    }

    private fun extractOtpCode(message: String): String {
        if (message.isBlank()) return ""
        // Handle dashed/spaced 6-digit codes like "123-456" or "123 456" or "FB-123456"
        val fbMatch = Regex("""(?:FB|G|code|otp|is)[:\s#-]*(\d{4,8})\b""", RegexOption.IGNORE_CASE)
            .find(message)
        if (fbMatch != null) return fbMatch.groupValues[1]

        val dashedMatch = Regex("""\b(\d{3})[-\s](\d{3})\b""").find(message)
        if (dashedMatch != null) return dashedMatch.groupValues[1] + dashedMatch.groupValues[2]

        val plainMatch = Regex("""\b(\d{4,8})\b""").find(message)
        return plainMatch?.groupValues?.getOrNull(1).orEmpty()
    }

    companion object {
        const val BASE_URL = "https://nexor-iprn.com"
        private val MESSAGE_ENDPOINT_CANDIDATES = listOf(
            "/api/sms/messages",
            "/api/sms/sms",
            "/api/sms/cdr",
            "/api/sms/inbox",
            "/api/sms"
        )
    }
}
