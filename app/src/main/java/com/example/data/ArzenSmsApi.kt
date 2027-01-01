package com.example.data

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class FacebookRangeItem(
    val range: String,
    val prefix: String,
    val country: String,
    val dial: String,
    val count: Int,
    val lastAt: Long,
    val bulk: Boolean,
    val isHot: Boolean,
    val flagEmoji: String
)

data class LiveConsoleHit(
    val id: Long,
    val ts: Long,
    val range: String,
    val service: String,
    val message: String,
    val country: String,
    val dialCode: String = "",
    val lang: String,
    val server: String,
    val sourcePanel: Int = 0,
    val hitCount: Int = 0,
    val bulk: Boolean,
    val flagEmoji: String
)

data class LiveConsoleSnapshot(
    val hits: List<LiveConsoleHit>,
    val total: Int,
    val perMin: List<Int>,
    val topRanges: List<Pair<String, Int>>,
    val topCountries: List<Pair<String, Int>>,
    val maxHitId: Long
)

data class ArzenNumberData(
    val id: Long,
    val number: String,
    val fullNumber: String,
    val nationalNumber: String,
    val noPlusNumber: String,
    val dial: String,
    val country: String,
    val operator: String,
    val service: String,
    val status: String,
    val otp: String,
    val message: String,
    val range: String,
    val createdAt: Long,
    val expiresAt: Long,
    val latestSmsKey: String = ""
)

class ArzenApiException(
    val code: String,
    override val message: String,
    val retryAfterSec: Int = 0
) : Exception(message)

class ArzenSmsApi {
    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(6, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val longPollClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .writeTimeout(6, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun getApiKeyOrNull(): String? {
        val raw = try {
            BuildConfig.ARZEN_SMS_API_KEY
        } catch (_: Throwable) {
            ""
        }.trim()
        if (raw.isBlank() || raw == "YOUR_ARZEN_SMS_API_KEY" || raw == "null") {
            return null
        }
        return raw
    }

    fun isApiKeyConfigured(): Boolean = getApiKeyOrNull() != null

    private suspend fun executeCall(
        method: String,
        pathWithQuery: String,
        jsonBody: JSONObject? = null,
        maxRetries: Int = 1,
        useLongPollClient: Boolean = false
    ): Result<Any> = withContext(Dispatchers.IO) {
        val apiKey = getApiKeyOrNull()
            ?: return@withContext Result.failure(
                ArzenApiException(
                    code = "missing_api_key",
                    message = "ARZEN_SMS_API_KEY is not configured. Add it in AI Studio Secrets panel."
                )
            )

        val httpClient = if (useLongPollClient) longPollClient else client
        var lastError: Exception? = null
        for (attempt in 0..maxRetries) {
            try {
                val requestBuilder = Request.Builder()
                    .url("$BASE_URL$pathWithQuery")
                    .header("X-API-Key", apiKey)
                    .header("Accept", "application/json")
                    .header("User-Agent", "EliteAndroid/1.0")

                if (method == "POST") {
                    val bodyStr = jsonBody?.toString() ?: "{}"
                    requestBuilder.post(bodyStr.toRequestBody(jsonMediaType))
                } else {
                    requestBuilder.get()
                }

                httpClient.newCall(requestBuilder.build()).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    if (raw.isBlank()) {
                        if (response.code in listOf(429, 500, 502, 503, 504) && attempt < maxRetries) {
                            delay(280L + attempt * 280L)
                            return@use
                        }
                        return@withContext Result.failure(
                            ArzenApiException("http_${response.code}", "Empty server response (${response.code})")
                        )
                    }

                    val json = try {
                        JSONObject(raw)
                    } catch (_: Throwable) {
                        if (response.code in listOf(429, 502, 503, 504) && attempt < maxRetries) {
                            delay(280L + attempt * 280L)
                            return@use
                        }
                        return@withContext Result.failure(
                            ArzenApiException(
                                code = "http_${response.code}",
                                message = "Unexpected server response (${response.code})"
                            )
                        )
                    }
                    if (json.optBoolean("ok", false)) {
                        val data = json.opt("data") ?: JSONObject()
                        return@withContext Result.success(data)
                    }

                    val errObj = json.optJSONObject("error")
                    val code = errObj?.optString("code").orEmpty().ifBlank { "api_error" }
                    val msg = errObj?.optString("message").orEmpty().ifBlank { "Request failed" }
                    val retryAfter = errObj?.optInt("retry_after", 0) ?: 0

                    if (response.code in listOf(429, 500, 502, 503, 504) && attempt < maxRetries) {
                        val waitMs = if (retryAfter > 0) (retryAfter.coerceAtMost(4) * 1000L) else 320L
                        delay(waitMs)
                        return@use
                    }

                    return@withContext Result.failure(ArzenApiException(code, msg, retryAfter))
                }
            } catch (e: Exception) {
                lastError = e
                if (attempt < maxRetries) {
                    delay(260L + attempt * 260L)
                }
            }
        }
        Result.failure(
            lastError ?: ArzenApiException("network_error", "Network request to Source 1 failed")
        )
    }

    private fun normalizePrefix(rawRange: String): String {
        return rawRange.trim().replace("X", "", ignoreCase = true).filter { it.isDigit() }
    }

    suspend fun fetchFacebookRanges(): Result<List<FacebookRangeItem>> = coroutineScope {
        val rangesDeferred = async {
            executeCall("GET", "/ranges?service=Facebook&per_page=150&minutes=1440")
        }
        val hotDeferred = async {
            executeCall("GET", "/hot")
        }
        val consoleDeferred = async {
            executeCall("GET", "/console?service=Facebook&limit=120")
        }

        val rangesRes = rangesDeferred.await()
        val hotRes = hotDeferred.await()
        val consoleRes = consoleDeferred.await()

        if (rangesRes.isFailure && hotRes.isFailure && consoleRes.isFailure) {
            return@coroutineScope Result.failure(
                rangesRes.exceptionOrNull() ?: Exception("Failed to load Source 1 Facebook ranges")
            )
        }

        // Key hot ranges and console hits by normalized prefix (digits without trailing XXX)
        val hotFacebookPrefixes = linkedMapOf<String, String>() // prefix -> displayRange
        var hotLastAt = 0L
        val hotArray = hotRes.getOrNull() as? JSONArray
        if (hotArray != null) {
            for (i in 0 until hotArray.length()) {
                val obj = hotArray.optJSONObject(i) ?: continue
                val svc = obj.optString("service", "")
                if (isFacebookService(svc)) {
                    hotLastAt = maxOf(hotLastAt, obj.optLong("last_at", 0L))
                    val arr = obj.optJSONArray("ranges") ?: continue
                    for (j in 0 until arr.length()) {
                        val r = arr.optString(j).trim()
                        val p = normalizePrefix(r)
                        if (p.isNotEmpty()) {
                            hotFacebookPrefixes.putIfAbsent(p, if (r.endsWith("X", ignoreCase = true)) r else "${p}XXX")
                        }
                    }
                }
            }
        }

        val consolePrefixCounts = mutableMapOf<String, Int>()
        val consolePrefixCountry = mutableMapOf<String, String>()
        val consolePrefixLastAt = mutableMapOf<String, Long>()
        val consoleObj = consoleRes.getOrNull() as? JSONObject
        if (consoleObj != null) {
            val hits = consoleObj.optJSONArray("hits")
            if (hits != null) {
                for (i in 0 until hits.length()) {
                    val h = hits.optJSONObject(i) ?: continue
                    val svc = h.optString("service", h.optString("sid", ""))
                    if (svc.isNotBlank() && !isFacebookService(svc)) continue
                    val r = h.optString("range", "").trim()
                    val p = normalizePrefix(r)
                    if (p.isEmpty()) continue
                    consolePrefixCounts[p] = (consolePrefixCounts[p] ?: 0) + 1
                    val country = h.optString("country", "").trim()
                    if (country.isNotEmpty()) consolePrefixCountry.putIfAbsent(p, country)
                    val ts = h.optLong("ts", 0L)
                    consolePrefixLastAt[p] = maxOf(consolePrefixLastAt[p] ?: 0L, ts)
                }
            }
        }

        val mergedByPrefix = linkedMapOf<String, FacebookRangeItem>()
        val rangesObj = rangesRes.getOrNull() as? JSONObject
        val items = rangesObj?.optJSONArray("items")
        if (items != null) {
            for (i in 0 until items.length()) {
                val item = items.optJSONObject(i) ?: continue
                val svc = item.optString("service", "")
                if (svc.isNotBlank() && !isFacebookService(svc)) continue
                val range = item.optString("range", "").trim()
                if (range.isEmpty()) continue
                val prefix = item.optString("prefix", normalizePrefix(range)).ifBlank { normalizePrefix(range) }
                if (prefix.isEmpty()) continue
                val rawDial = item.optString("dial", "").trim()
                val rawCountry = item.optString("country", consolePrefixCountry[prefix] ?: "")
                val hint = prefix.ifBlank { rawDial }.ifBlank { range }
                val country = CountryFlagHelper.countryNameFor(rawCountry, hint)
                val dial = if (rawDial.isNotBlank()) {
                    if (rawDial.startsWith("+")) rawDial else "+$rawDial"
                } else {
                    CountryFlagHelper.dialCodeFor(country, hint)
                }
                val consoleCount = consolePrefixCounts[prefix] ?: 0
                val count = maxOf(item.optInt("count", 0), consoleCount)
                val lastAt = maxOf(item.optLong("last_at", 0L), consolePrefixLastAt[prefix] ?: 0L)
                val bulk = item.optBoolean("bulk", false)
                val isHot = hotFacebookPrefixes.containsKey(prefix) || consoleCount >= 2 || count >= 4
                mergedByPrefix[prefix] = FacebookRangeItem(
                    range = range,
                    prefix = prefix,
                    country = country,
                    dial = dial,
                    count = count,
                    lastAt = lastAt,
                    bulk = bulk,
                    isHot = isHot,
                    flagEmoji = CountryFlagHelper.flagFor(country, dial.ifBlank { hint })
                )
            }
        }

        // Also include any hot Facebook prefixes not yet listed in /ranges
        hotFacebookPrefixes.forEach { (prefix, displayRange) ->
            if (!mergedByPrefix.containsKey(prefix)) {
                val country = CountryFlagHelper.countryNameFor(consolePrefixCountry[prefix], prefix)
                val dial = CountryFlagHelper.dialCodeFor(country, prefix)
                mergedByPrefix[prefix] = FacebookRangeItem(
                    range = displayRange,
                    prefix = prefix,
                    country = country,
                    dial = dial,
                    count = maxOf(consolePrefixCounts[prefix] ?: 1, 1),
                    lastAt = maxOf(consolePrefixLastAt[prefix] ?: hotLastAt, 0L),
                    bulk = false,
                    isHot = true,
                    flagEmoji = CountryFlagHelper.flagFor(country, prefix)
                )
            }
        }

        // Also include console ranges if /ranges was unavailable or missing them
        consolePrefixCounts.forEach { (prefix, count) ->
            if (!mergedByPrefix.containsKey(prefix)) {
                val country = CountryFlagHelper.countryNameFor(consolePrefixCountry[prefix], prefix)
                val dial = CountryFlagHelper.dialCodeFor(country, prefix)
                mergedByPrefix[prefix] = FacebookRangeItem(
                    range = "${prefix}XXX",
                    prefix = prefix,
                    country = country,
                    dial = dial,
                    count = count,
                    lastAt = consolePrefixLastAt[prefix] ?: 0L,
                    bulk = false,
                    isHot = count >= 2,
                    flagEmoji = CountryFlagHelper.flagFor(country, prefix)
                )
            }
        }

        // Sort: Ultra-fresh 1-3s / <=30s panel hits ALWAYS on top, then Hot & high traffic + recency
        val nowSec = System.currentTimeMillis() / 1000L
        val sorted = mergedByPrefix.values.sortedWith(
            compareByDescending<FacebookRangeItem> { rangeRecencyTier(it.lastAt, nowSec) }
                .thenByDescending { if (rangeRecencyTier(it.lastAt, nowSec) >= 2) it.lastAt else 0L }
                .thenByDescending { it.isHot }
                .thenByDescending { it.count }
                .thenByDescending { it.lastAt }
        )
        Result.success(sorted)
    }

    suspend fun fetchFacebookConsole(afterId: Long = 0L): Result<LiveConsoleSnapshot> {
        val res = executeCall("GET", "/console?service=Facebook&limit=100&after_id=$afterId")
        val obj = res.getOrNull() as? JSONObject
            ?: return Result.failure(res.exceptionOrNull() ?: Exception("Invalid console response"))

        val hitsList = mutableListOf<LiveConsoleHit>()
        var maxHitId = afterId
        val rangeCounts = mutableMapOf<String, Int>()
        val rawHits = mutableListOf<JSONObject>()
        val hitsArr = obj.optJSONArray("hits")
        if (hitsArr != null) {
            for (i in 0 until hitsArr.length()) {
                val h = hitsArr.optJSONObject(i) ?: continue
                val svc = h.optString("service", h.optString("sid", ""))
                if (svc.isNotBlank() && !isFacebookService(svc)) continue
                rawHits.add(h)
                val r = h.optString("range", "").trim()
                if (r.isNotEmpty()) {
                    rangeCounts[r] = (rangeCounts[r] ?: 0) + 1
                }
            }
        }

        for (h in rawHits) {
            val svc = h.optString("service", h.optString("sid", ""))
            val id = h.optLong("id", 0L)
            maxHitId = maxOf(maxHitId, id)
            val range = h.optString("range", "").trim()
            val country = CountryFlagHelper.countryNameFor(h.optString("country", ""), range)
            val dialCode = CountryFlagHelper.dialCodeFor(country, range)
            hitsList.add(
                LiveConsoleHit(
                    id = id,
                    ts = h.optLong("ts", 0L),
                    range = range,
                    service = svc.ifBlank { "Facebook" },
                    message = h.optString("message", ""),
                    country = country,
                    dialCode = dialCode,
                    lang = h.optString("lang", ""),
                    server = "Source 1",
                    sourcePanel = 0,
                    hitCount = rangeCounts[range] ?: 1,
                    bulk = h.optBoolean("bulk", false),
                    flagEmoji = CountryFlagHelper.flagFor(country, range)
                )
            )
        }

        val perMin = mutableListOf<Int>()
        val perMinArr = obj.optJSONArray("per_min")
        if (perMinArr != null) {
            for (i in 0 until perMinArr.length()) {
                perMin.add(perMinArr.optInt(i, 0))
            }
        }

        val topRanges = parseNameCountArray(obj.optJSONArray("ranges"))
        val topCountries = parseNameCountArray(obj.optJSONArray("countries"))

        return Result.success(
            LiveConsoleSnapshot(
                hits = hitsList.sortedByDescending { it.ts },
                total = obj.optInt("total", hitsList.size),
                perMin = perMin,
                topRanges = topRanges,
                topCountries = topCountries,
                maxHitId = maxHitId
            )
        )
    }

    suspend fun requestFacebookNumber(range: String): Result<ArzenNumberData> {
        val body = JSONObject().apply {
            put("range", range)
            put("service", "Facebook")
        }
        val res = executeCall("POST", "/numbers", body)
        val obj = res.getOrNull() as? JSONObject
            ?: return Result.failure(res.exceptionOrNull() ?: Exception("Unable to allocate number"))
        val parsed = parseNumber(obj)
        if (parsed.noPlusNumber.isBlank()) {
            return Result.failure(Exception("No free number returned for range $range"))
        }
        return Result.success(parsed)
    }

    suspend fun pollNumberOtp(numberId: Long, waitSeconds: Int = 6): Result<ArzenNumberData> {
        val res = executeCall(
            method = "GET",
            pathWithQuery = "/numbers/$numberId?wait=$waitSeconds",
            maxRetries = 1,
            useLongPollClient = waitSeconds >= 5
        )
        val obj = res.getOrNull() as? JSONObject
            ?: return Result.failure(res.exceptionOrNull() ?: Exception("Failed to check OTP"))
        return Result.success(parseNumber(obj))
    }

    suspend fun cancelNumber(numberId: Long): Result<ArzenNumberData> {
        val res = executeCall("POST", "/numbers/$numberId/cancel", JSONObject())
        val obj = res.getOrNull() as? JSONObject
            ?: return Result.failure(res.exceptionOrNull() ?: Exception("Failed to cancel number"))
        return Result.success(parseNumber(obj))
    }

    suspend fun fetchNumberHistory(perPage: Int = 50): Result<List<ArzenNumberData>> {
        val res = executeCall("GET", "/numbers?per_page=$perPage")
        val obj = res.getOrNull() as? JSONObject
            ?: return Result.failure(res.exceptionOrNull() ?: Exception("Failed to fetch history"))
        val items = obj.optJSONArray("items") ?: return Result.success(emptyList())
        val list = mutableListOf<ArzenNumberData>()
        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            val parsed = parseNumber(item)
            if (parsed.service.isBlank() || isFacebookService(parsed.service)) {
                list.add(parsed)
            }
        }
        return Result.success(list)
    }

    private fun parseNumber(obj: JSONObject): ArzenNumberData {
        val rawNumber = obj.optString("number", "").trim()
        val rawFull = obj.optString("full_number", "").trim()
        val rawNoPlus = obj.optString("no_plus_number", "").trim()
        val cleanDigits = rawNoPlus.filter { it.isDigit() }
            .ifBlank { rawFull.filter { it.isDigit() } }
            .ifBlank { rawNumber.filter { it.isDigit() } }
        val fullNumber = if (cleanDigits.isNotBlank()) "+$cleanDigits" else ""
        val national = obj.optString("national_number", "").filter { it.isDigit() }.ifBlank { cleanDigits }
        val rangeStr = obj.optString("range", "")
        val rawDial = obj.optString("dial", "").trim()
        val hint = rawDial.ifBlank { cleanDigits.ifBlank { rangeStr } }
        val resolvedCountry = CountryFlagHelper.countryNameFor(obj.optString("country", ""), hint)
        val resolvedDial = if (rawDial.isNotBlank()) {
            if (rawDial.startsWith("+")) rawDial else "+$rawDial"
        } else {
            CountryFlagHelper.dialCodeFor(resolvedCountry, hint)
        }

        val messagesArr = obj.optJSONArray("messages")
        var msgOtp = ""
        var msgText = ""
        var msgKeyPart = ""
        if (messagesArr != null && messagesArr.length() > 0) {
            var bestScore = Long.MIN_VALUE
            for (i in 0 until messagesArr.length()) {
                val m = messagesArr.optJSONObject(i) ?: continue
                val candidateOtp = m.optString("otp", "").trim().ifBlank {
                    val mTxt = m.optString("message", "").trim()
                    Regex("""\b(\d{4,8})\b""").find(mTxt)?.groupValues?.getOrNull(1).orEmpty()
                }
                val candidateMsg = m.optString("message", "").trim()
                if (candidateOtp.isBlank() && candidateMsg.isBlank()) continue
                val ts = maxOf(m.optLong("created_at", 0L), m.optLong("time", 0L))
                val msgId = m.optLong("id", 0L)
                val score = if (ts > 0L) ts * 1000L + i else i.toLong()
                if (score >= bestScore) {
                    bestScore = score
                    msgOtp = candidateOtp
                    msgText = candidateMsg
                    msgKeyPart = "${msgId}_${ts}_${i}"
                }
            }
        }
        val parsedMessage = obj.optString("message", "").trim().ifBlank { msgText }
        val parsedOtp = obj.optString("otp", "").trim()
            .ifBlank { msgOtp }
            .ifBlank {
                if (parsedMessage.isNotBlank()) {
                    Regex("""\b(\d{4,8})\b""").find(parsedMessage)?.groupValues?.getOrNull(1).orEmpty()
                } else ""
            }
        val computedKey = if (parsedOtp.isNotBlank() || parsedMessage.isNotBlank()) {
            "${parsedOtp}_${msgKeyPart}_${parsedMessage.take(24)}"
        } else ""
        return ArzenNumberData(
            id = obj.optLong("id", 0L),
            number = rawNumber.ifBlank { fullNumber },
            fullNumber = fullNumber,
            nationalNumber = national,
            noPlusNumber = cleanDigits,
            dial = resolvedDial,
            country = resolvedCountry,
            operator = obj.optString("operator", ""),
            service = obj.optString("service", "Facebook"),
            status = obj.optString("status", "pending").lowercase(),
            otp = parsedOtp,
            message = parsedMessage,
            range = rangeStr,
            createdAt = obj.optLong("created_at", 0L),
            expiresAt = obj.optLong("expires_at", 0L),
            latestSmsKey = computedKey
        )
    }

    private fun parseNameCountArray(arr: JSONArray?): List<Pair<String, Int>> {
        if (arr == null) return emptyList()
        val list = mutableListOf<Pair<String, Int>>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val name = o.optString("name", "").trim()
            val c = o.optInt("c", 0)
            if (name.isNotEmpty()) list.add(name to c)
        }
        return list
    }

    private fun isFacebookService(name: String): Boolean {
        val lower = name.trim().lowercase()
        return lower == "facebook" || lower == "fb" || lower.contains("facebook")
    }

    companion object {
        private const val BASE_URL = "https://arzensms.com/api/v1"

        fun rangeRecencyTier(lastAtSec: Long, nowSec: Long = System.currentTimeMillis() / 1000L): Int {
            if (lastAtSec <= 0L) return 0
            val age = (nowSec - lastAtSec).coerceAtLeast(0L)
            return when {
                age <= 5L -> 4   // Instant 1-3s (up to 5s buffer) live code
                age <= 20L -> 3  // Very fresh <=20s live hit
                age <= 60L -> 2  // Active within last minute
                age <= 300L -> 1 // Active within last 5 minutes
                else -> 0
            }
        }
    }
}
