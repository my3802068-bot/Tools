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
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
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
    val flagEmoji: String,
    val countryCode: String = "",
    val tag: String = "",
    val rateUsd: String = ""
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
    val flagEmoji: String,
    val number: String = "",
    val otpCode: String = "",
    val countryCode: String = "",
    val tag: String = ""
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
    val latestSmsKey: String = "",
    val rentalId: String = "",
    val tag: String = "",
    val countryCode: String = ""
)

class ArzenApiException(
    val code: String,
    override val message: String,
    val retryAfterSec: Int = 0
) : Exception(message)

/**
 * Panel 1 Client: SL Virtual Number Developer API (USD)
 * Base URL: http://slvirtualnumber.com
 * Auth Header: X-API-KEY
 */
class ArzenSmsApi {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun JSONObject.safeStr(key: String): String {
        if (!has(key) || isNull(key)) return ""
        val v = optString(key, "").trim()
        return if (v.equals("null", ignoreCase = true) || v.equals("undefined", ignoreCase = true)) {
            ""
        } else {
            v
        }
    }

    private fun getApiKeyOrNull(): String? {
        val raw = try {
            BuildConfig.SL_VIRTUAL_NUMBER_API_KEY
        } catch (_: Throwable) {
            ""
        }.trim()
        if (raw.isBlank() || raw == "YOUR_SL_VIRTUAL_NUMBER_API_KEY" || raw == "null") {
            return null
        }
        return raw
    }

    fun isApiKeyConfigured(): Boolean = getApiKeyOrNull() != null

    private suspend fun executeCall(
        method: String,
        pathWithQuery: String,
        jsonBody: JSONObject? = null,
        maxRetries: Int = 2
    ): Result<JSONObject> = withContext(Dispatchers.IO) {
        val apiKey = getApiKeyOrNull()
            ?: return@withContext Result.failure(
                ArzenApiException(
                    code = "missing_api_key",
                    message = "SL_VIRTUAL_NUMBER_API_KEY is not configured. Add it in AI Studio Secrets panel."
                )
            )

        var lastError: Exception? = null
        for (attempt in 0..maxRetries) {
            try {
                val requestBuilder = Request.Builder()
                    .url("$BASE_URL$pathWithQuery")
                    .header("X-API-KEY", apiKey)
                    .header("Accept", "application/json")
                    .header("User-Agent", "EliteAndroid/1.0")

                if (method == "POST") {
                    val bodyStr = jsonBody?.toString() ?: "{}"
                    requestBuilder.post(bodyStr.toRequestBody(jsonMediaType))
                } else {
                    requestBuilder.get()
                }

                client.newCall(requestBuilder.build()).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    if (raw.isBlank()) {
                        if (response.code in listOf(429, 502, 503, 504) && attempt < maxRetries) {
                            delay((1L shl attempt) * 900L)
                            return@use
                        }
                        if (response.isSuccessful) {
                            return@withContext Result.success(JSONObject().put("status", "success"))
                        }
                        return@withContext Result.failure(
                            ArzenApiException("http_${response.code}", "Empty server response (${response.code})")
                        )
                    }

                    val json = try {
                        JSONObject(raw)
                    } catch (_: Throwable) {
                        if (response.code in listOf(429, 502, 503, 504) && attempt < maxRetries) {
                            delay((1L shl attempt) * 900L)
                            return@use
                        }
                        return@withContext Result.failure(
                            ArzenApiException(
                                code = "http_${response.code}",
                                message = "Unexpected server response (${response.code})"
                            )
                        )
                    }

                    val statusVal = json.safeStr("status").lowercase()
                    val isOk = response.isSuccessful && (
                        statusVal == "success" ||
                            statusVal == "ok" ||
                            json.optBoolean("ok", false) ||
                            json.optBoolean("success", false) ||
                            (statusVal.isBlank() && !json.has("error"))
                        )
                    if (isOk) {
                        return@withContext Result.success(json)
                    }

                    val errObj = json.optJSONObject("error")
                    val code = errObj?.safeStr("code")
                        .orEmpty()
                        .ifBlank { json.safeStr("code") }
                        .ifBlank { "http_${response.code}" }
                    val msg = errObj?.safeStr("message")
                        .orEmpty()
                        .ifBlank { json.safeStr("message") }
                        .ifBlank { json.safeStr("error").takeIf { !it.startsWith("{") }.orEmpty() }
                        .ifBlank { "Source 1 request failed (${response.code})" }
                    val retryAfter = errObj?.optInt("retry_after", 0) ?: json.optInt("retry_after", 0)

                    if (response.code in listOf(429, 502, 503) && attempt < maxRetries) {
                        val waitSec = if (retryAfter > 0) retryAfter else (1 shl attempt)
                        delay(waitSec.coerceAtMost(8) * 1000L)
                        return@use
                    }

                    return@withContext Result.failure(ArzenApiException(code, msg, retryAfter))
                }
            } catch (e: Exception) {
                lastError = e
                if (attempt < maxRetries) {
                    delay((1L shl attempt) * 800L)
                }
            }
        }
        Result.failure(
            lastError ?: ArzenApiException("network_error", "Network request to Source 1 failed")
        )
    }

    private fun normalizePrefix(rawRange: String): String {
        val trimmed = rawRange.trim()
        val cutX = trimmed.indexOfFirst { it == 'X' || it == 'x' || it == '*' }
        val head = if (cutX >= 0) trimmed.substring(0, cutX) else trimmed
        return head.filter { it.isDigit() }
    }

    suspend fun fetchFacebookRanges(): Result<List<FacebookRangeItem>> = coroutineScope {
        val countriesDeferred = async {
            executeCall("GET", "/api/v1/developer/available-countries?service=any")
        }
        val servicesDeferred = async {
            executeCall("GET", "/api/v1/developer/available-services?service=facebook")
        }
        val liveConsoleDeferred = async {
            executeCall("GET", "/api/v1/developer/live-console?limit=50")
        }
        val otpMonitorDeferred = async {
            executeCall("GET", "/api/v1/developer/otp-monitor?limit=50&service=ANY")
        }

        val countriesRes = countriesDeferred.await()
        val servicesRes = servicesDeferred.await()
        val consoleRes = liveConsoleDeferred.await()
        val monitorRes = otpMonitorDeferred.await()

        if (countriesRes.isFailure && servicesRes.isFailure && consoleRes.isFailure && monitorRes.isFailure) {
            return@coroutineScope Result.failure(
                countriesRes.exceptionOrNull()
                    ?: servicesRes.exceptionOrNull()
                    ?: Exception("Failed to load Source 1 ranges")
            )
        }

        // Count live traffic by prefix & tag from live-console and otp-monitor
        val prefixCounts = mutableMapOf<String, Int>()
        val tagCounts = mutableMapOf<String, Int>()
        val prefixLastAt = mutableMapOf<String, Long>()
        val tagLastAt = mutableMapOf<String, Long>()
        val prefixCountryHint = mutableMapOf<String, Pair<String, String>>() // prefix -> (country, iso)
        val prefixTagHint = mutableMapOf<String, String>()

        consoleRes.getOrNull()?.optJSONArray("data")?.let { arr ->
            for (i in 0 until arr.length()) {
                val h = arr.optJSONObject(i) ?: continue
                val svc = h.safeStr("service")
                val snippet = h.safeStr("rawSnippet")
                if (!isFacebookEntry(svc, "", snippet)) continue
                val rangePrefix = normalizePrefix(h.safeStr("rangePrefix").ifBlank { h.safeStr("maskedNumber") })
                val tag = h.safeStr("tag")
                val countryRaw = h.safeStr("country")
                val isoRaw = h.safeStr("countryCode").uppercase()
                val ts = parseIsoOrEpochSec(h.safeStr("receivedAt"))
                if (rangePrefix.isNotEmpty()) {
                    prefixCounts[rangePrefix] = (prefixCounts[rangePrefix] ?: 0) + 1
                    prefixLastAt[rangePrefix] = maxOf(prefixLastAt[rangePrefix] ?: 0L, ts)
                    if (countryRaw.isNotEmpty() || isoRaw.isNotEmpty()) {
                        prefixCountryHint.putIfAbsent(rangePrefix, countryRaw to isoRaw)
                    }
                    if (tag.isNotEmpty()) {
                        prefixTagHint.putIfAbsent(rangePrefix, tag)
                    }
                }
                if (tag.isNotEmpty()) {
                    tagCounts[tag] = (tagCounts[tag] ?: 0) + 1
                    tagLastAt[tag] = maxOf(tagLastAt[tag] ?: 0L, ts)
                }
            }
        }

        monitorRes.getOrNull()?.optJSONArray("data")?.let { arr ->
            for (i in 0 until arr.length()) {
                val m = arr.optJSONObject(i) ?: continue
                val svc = m.safeStr("service")
                val cli = m.safeStr("senderCli")
                val fullSms = m.safeStr("fullSms")
                if (!isFacebookEntry(svc, cli, fullSms)) continue
                val digits = m.safeStr("phoneNumber").filter { it.isDigit() }
                val tag = m.safeStr("tag")
                val ts = parseIsoOrEpochSec(m.safeStr("receivedAt"))
                val dialDigits = CountryFlagHelper.dialCodeFor("", digits).filter { it.isDigit() }
                if (dialDigits.isNotEmpty()) {
                    prefixCounts[dialDigits] = (prefixCounts[dialDigits] ?: 0) + 1
                    prefixLastAt[dialDigits] = maxOf(prefixLastAt[dialDigits] ?: 0L, ts)
                }
                if (tag.isNotEmpty()) {
                    tagCounts[tag] = (tagCounts[tag] ?: 0) + 1
                    tagLastAt[tag] = maxOf(tagLastAt[tag] ?: 0L, ts)
                }
            }
        }

        val merged = linkedMapOf<String, FacebookRangeItem>()

        fun addCatalogCountryEntry(obj: JSONObject) {
            val rawCountry = obj.safeStr("country")
            val rawIso = obj.safeStr("countryCode").uppercase()
            val rawPrefix = obj.safeStr("prefix").filter { it.isDigit() }
            val rateUsd = obj.safeStr("rateUsd")
            val rawFlag = obj.safeStr("flag")

            val tagList = mutableListOf<String>()
            val tagsArr = obj.optJSONArray("tags")
            if (tagsArr != null) {
                for (t in 0 until tagsArr.length()) {
                    val v = tagsArr.optString(t, "").trim()
                    if (v.isNotEmpty() && !v.equals("null", true) && v !in tagList) {
                        tagList.add(v)
                    }
                }
            }
            val singleTag = obj.safeStr("tag")
            if (singleTag.isNotEmpty() && singleTag !in tagList) {
                tagList.add(0, singleTag)
            }
            if (tagList.isEmpty()) {
                tagList.add("")
            }

            val hint = rawPrefix.ifBlank { rawIso }.ifBlank { rawCountry }
            val resolvedCountry = CountryFlagHelper.countryNameFor(rawCountry.ifBlank { rawIso }, hint)
            val resolvedDial = if (rawPrefix.isNotBlank()) "+$rawPrefix" else CountryFlagHelper.dialCodeFor(resolvedCountry, rawIso)
            val cleanPrefix = rawPrefix.ifBlank { resolvedDial.filter { it.isDigit() } }
            val resolvedIso = rawIso.ifBlank { CountryFlagHelper.isoCodeFor(resolvedCountry, resolvedDial) }
            val resolvedFlag = rawFlag.ifBlank { CountryFlagHelper.flagFor(resolvedCountry, resolvedDial.ifBlank { resolvedIso }) }

            tagList.forEach { tag ->
                val displayRange = if (cleanPrefix.isNotBlank()) "${cleanPrefix}XXX" else tag.ifBlank { resolvedIso }
                val key = "${cleanPrefix}|${tag}|${resolvedIso}"
                val liveHits = maxOf(
                    tagCounts[tag] ?: 0,
                    if (cleanPrefix.isNotBlank()) {
                        prefixCounts.entries.filter { it.key.startsWith(cleanPrefix) }.sumOf { it.value }
                    } else 0
                )
                val lastAt = maxOf(tagLastAt[tag] ?: 0L, prefixLastAt[cleanPrefix] ?: 0L)
                val item = FacebookRangeItem(
                    range = displayRange,
                    prefix = cleanPrefix,
                    country = resolvedCountry,
                    dial = resolvedDial,
                    count = liveHits,
                    lastAt = lastAt,
                    bulk = false,
                    isHot = liveHits >= 2,
                    flagEmoji = resolvedFlag,
                    countryCode = resolvedIso,
                    tag = tag,
                    rateUsd = rateUsd
                )
                val prev = merged[key]
                if (prev == null || item.count > prev.count) {
                    merged[key] = item
                }
            }
        }

        // 1. Facebook-specific service catalog entries (preferred if present)
        val servicesArr = servicesRes.getOrNull()?.optJSONArray("data")
        if (servicesArr != null) {
            for (i in 0 until servicesArr.length()) {
                val svcObj = servicesArr.optJSONObject(i) ?: continue
                val countries = svcObj.optJSONArray("countries") ?: continue
                for (j in 0 until countries.length()) {
                    val cObj = countries.optJSONObject(j) ?: continue
                    addCatalogCountryEntry(cObj)
                }
            }
        }

        // 2. General available countries/batches (?service=any)
        val countriesArr = countriesRes.getOrNull()?.optJSONArray("data")
        if (countriesArr != null) {
            for (i in 0 until countriesArr.length()) {
                val cObj = countriesArr.optJSONObject(i) ?: continue
                addCatalogCountryEntry(cObj)
            }
        }

        // 3. Also add any live-console Facebook sub-prefixes matching active stock
        prefixCounts.forEach { (prefix, count) ->
            if (merged.values.none { it.prefix == prefix }) {
                val (cHint, isoHint) = prefixCountryHint[prefix] ?: ("" to "")
                val resolvedCountry = CountryFlagHelper.countryNameFor(cHint.ifBlank { isoHint }, prefix)
                val resolvedDial = CountryFlagHelper.dialCodeFor(resolvedCountry, prefix)
                val resolvedIso = isoHint.ifBlank { CountryFlagHelper.isoCodeFor(resolvedCountry, prefix) }
                val matchingTag = prefixTagHint[prefix].orEmpty().ifBlank {
                    merged.values.firstOrNull {
                        it.countryCode == resolvedIso || (it.prefix.isNotBlank() && prefix.startsWith(it.prefix))
                    }?.tag.orEmpty()
                }
                val key = "${prefix}|${matchingTag}|${resolvedIso}"
                merged.putIfAbsent(
                    key,
                    FacebookRangeItem(
                        range = "${prefix}XXX",
                        prefix = prefix,
                        country = resolvedCountry,
                        dial = resolvedDial,
                        count = count,
                        lastAt = prefixLastAt[prefix] ?: 0L,
                        bulk = false,
                        isHot = true,
                        flagEmoji = CountryFlagHelper.flagFor(resolvedCountry, prefix),
                        countryCode = resolvedIso,
                        tag = matchingTag,
                        rateUsd = ""
                    )
                )
            }
        }

        val sorted = merged.values.sortedWith(
            compareByDescending<FacebookRangeItem> { it.count }
                .thenByDescending { it.isHot }
                .thenByDescending { it.lastAt }
                .thenBy { it.country }
        )
        Result.success(sorted)
    }

    suspend fun fetchTelegramOtpMonitorHits(limit: Int = 100): Result<List<LiveConsoleHit>> {
        val res = executeCall("GET", "/api/v1/developer/otp-monitor?limit=${limit.coerceIn(10, 100)}&service=ANY")
        res.onFailure { return Result.failure(it) }
        val root = res.getOrNull() ?: return Result.success(emptyList())
        return Result.success(parseOtpMonitorHits(root))
    }

    suspend fun fetchConsoleAndMonitor(): Result<Pair<LiveConsoleSnapshot, List<LiveConsoleHit>>> = coroutineScope {
        val consoleDeferred = async { executeCall("GET", "/api/v1/developer/live-console?limit=50") }
        val monitorDeferred = async { executeCall("GET", "/api/v1/developer/otp-monitor?limit=100&service=ANY") }

        val consoleRes = consoleDeferred.await()
        val monitorRes = monitorDeferred.await()

        if (consoleRes.isFailure && monitorRes.isFailure) {
            return@coroutineScope Result.failure(
                consoleRes.exceptionOrNull()
                    ?: monitorRes.exceptionOrNull()
                    ?: Exception("Source 1 console unavailable")
            )
        }

        val unmaskedMonitorHits = monitorRes.getOrNull()?.let { parseOtpMonitorHits(it) }.orEmpty()
        val maskedConsoleHits = consoleRes.getOrNull()?.let { parseMaskedLiveConsoleHits(it) }.orEmpty()

        val allUiHits = (unmaskedMonitorHits + maskedConsoleHits)
            .sortedByDescending { it.ts }

        val nowSec = System.currentTimeMillis() / 1000L
        val perMinBuckets = IntArray(30)
        val rangeCounts = mutableMapOf<String, Int>()
        val countryCounts = mutableMapOf<String, Int>()

        allUiHits.forEach { hit ->
            if (hit.range.isNotBlank()) {
                rangeCounts[hit.range] = (rangeCounts[hit.range] ?: 0) + 1
            }
            if (hit.country.isNotBlank()) {
                countryCounts[hit.country] = (countryCounts[hit.country] ?: 0) + 1
            }
            if (hit.ts > 0L) {
                val ageMin = ((nowSec - hit.ts).coerceAtLeast(0L) / 60L).toInt()
                if (ageMin in 0..29) {
                    perMinBuckets[29 - ageMin]++
                }
            }
        }

        val enrichedUiHits = allUiHits.map { hit ->
            hit.copy(hitCount = maxOf(hit.hitCount, rangeCounts[hit.range] ?: 1))
        }

        val snapshot = LiveConsoleSnapshot(
            hits = enrichedUiHits,
            total = enrichedUiHits.size,
            perMin = perMinBuckets.toList(),
            topRanges = rangeCounts.entries.sortedByDescending { it.value }.take(5).map { it.key to it.value },
            topCountries = countryCounts.entries.sortedByDescending { it.value }.take(5).map { it.key to it.value },
            maxHitId = enrichedUiHits.maxOfOrNull { it.id } ?: 0L
        )
        Result.success(snapshot to unmaskedMonitorHits)
    }

    suspend fun fetchFacebookConsole(afterId: Long = 0L): Result<LiveConsoleSnapshot> {
        return fetchConsoleAndMonitor().map { it.first }
    }

    private fun doesRentalMatchRequestedRange(
        parsed: ArzenNumberData,
        expectedPrefix: String,
        expectedDialDigits: String,
        expectedIso: String
    ): Boolean {
        val numDigits = parsed.noPlusNumber.filter { it.isDigit() }
        if (numDigits.length < 7) return false
        if (expectedPrefix.isNotBlank()) {
            return numDigits.startsWith(expectedPrefix)
        }
        if (expectedDialDigits.isNotBlank()) {
            return numDigits.startsWith(expectedDialDigits)
        }
        if (expectedIso.isNotBlank()) {
            if (parsed.countryCode.isNotBlank()) {
                return parsed.countryCode.equals(expectedIso, ignoreCase = true)
            }
            val actualIso = CountryFlagHelper.isoCodeFor(parsed.country, numDigits)
            return actualIso.equals(expectedIso, ignoreCase = true)
        }
        return true
    }

    suspend fun requestFacebookNumber(rangeItem: FacebookRangeItem): Result<ArzenNumberData> {
        val cleanPrefix = normalizePrefix(rangeItem.prefix.ifBlank { rangeItem.range })
        val expectedDialDigits = rangeItem.dial.filter { it.isDigit() }
            .ifBlank { CountryFlagHelper.dialCodeFor(rangeItem.country, cleanPrefix.ifBlank { rangeItem.countryCode }).filter { it.isDigit() } }
        val resolvedIso = rangeItem.countryCode
            .ifBlank {
                if (cleanPrefix.isNotBlank() || expectedDialDigits.isNotBlank() || rangeItem.country.isNotBlank()) {
                    CountryFlagHelper.isoCodeFor(rangeItem.country, expectedDialDigits.ifBlank { cleanPrefix })
                } else ""
            }
            .uppercase()

        val candidateTags = mutableListOf<String>()
        val primaryTag = rangeItem.tag.trim()
        if (primaryTag.isNotBlank()) {
            candidateTags.add(primaryTag)
        }
        if (resolvedIso.isNotBlank()) {
            val tagsRes = executeCall(
                "GET",
                "/api/v1/developer/available-tags?countryCode=$resolvedIso&service=any",
                maxRetries = 0
            )
            val tagsArr = tagsRes.getOrNull()?.optJSONArray("data")
            if (tagsArr != null) {
                for (i in 0 until tagsArr.length()) {
                    val t = tagsArr.optJSONObject(i)?.safeStr("tag").orEmpty()
                    if (t.isNotBlank() && t !in candidateTags) {
                        candidateTags.add(t)
                    }
                }
            }
        }

        val isSpecificSubPrefix = cleanPrefix.isNotBlank() &&
            expectedDialDigits.isNotBlank() &&
            cleanPrefix.length > expectedDialDigits.length

        val firstTag = candidateTags.firstOrNull().orEmpty()
        val attempts = buildList {
            // 1. Primary Postman spec: service="ANY (All Services)", countryCode, tag, rangePrefix
            add(
                JSONObject().apply {
                    put("service", "ANY (All Services)")
                    if (resolvedIso.isNotBlank()) put("countryCode", resolvedIso)
                    if (firstTag.isNotBlank()) put("tag", firstTag)
                    if (cleanPrefix.isNotBlank()) put("rangePrefix", cleanPrefix)
                }
            )
            // 2. Try without tag (countryCode + rangePrefix) in case tag pool overrides or has mixed countries
            if (cleanPrefix.isNotBlank() && firstTag.isNotBlank()) {
                add(
                    JSONObject().apply {
                        put("service", "ANY (All Services)")
                        if (resolvedIso.isNotBlank()) put("countryCode", resolvedIso)
                        put("rangePrefix", cleanPrefix)
                    }
                )
            }
            // 3. Try prefix-only with service (without countryCode or tag)
            if (cleanPrefix.isNotBlank()) {
                add(
                    JSONObject().apply {
                        put("service", "ANY (All Services)")
                        put("rangePrefix", cleanPrefix)
                    }
                )
                // 4. Bare rangePrefix without service/tag/countryCode
                add(
                    JSONObject().apply {
                        put("rangePrefix", cleanPrefix)
                    }
                )
            }
            // 5. For country-level selection (dial == rangePrefix), try countryCode + tag without rangePrefix
            if (!isSpecificSubPrefix && resolvedIso.isNotBlank()) {
                add(
                    JSONObject().apply {
                        put("service", "ANY (All Services)")
                        put("countryCode", resolvedIso)
                        if (firstTag.isNotBlank()) put("tag", firstTag)
                    }
                )
            }
            // 6. Try Facebook service explicitly without tag override
            add(
                JSONObject().apply {
                    put("service", "Facebook")
                    if (resolvedIso.isNotBlank()) put("countryCode", resolvedIso)
                    if (cleanPrefix.isNotBlank()) put("rangePrefix", cleanPrefix)
                }
            )
        }

        var lastError: Throwable? = null
        var wrongRangeCount = 0
        for ((idx, body) in attempts.withIndex()) {
            val res = executeCall(
                "POST",
                "/api/v1/developer/rent",
                body,
                maxRetries = if (idx == 0) 1 else 0
            )
            if (res.isFailure) {
                lastError = res.exceptionOrNull()
                val errCode = (lastError as? ArzenApiException)?.code.orEmpty()
                if (errCode in listOf("missing_api_key", "http_401", "http_403", "unauthorized", "insufficient_balance")) {
                    break
                }
                continue
            }
            val root = res.getOrNull() ?: continue
            val dataObj = root.optJSONObject("data") ?: root.optJSONObject("rental") ?: root
            val parsed = parseRentalData(dataObj, fallbackRange = rangeItem.range)
            if (parsed.noPlusNumber.isBlank()) {
                lastError = ArzenApiException("no_number", "No free number returned for ${rangeItem.range}")
                continue
            }

            // Strictly reject and cancel numbers from a DIFFERENT country / range prefix!
            if (!doesRentalMatchRequestedRange(parsed, cleanPrefix, expectedDialDigits, resolvedIso)) {
                if (parsed.rentalId.isNotBlank()) {
                    cancelNumber(parsed.rentalId, parsed.id)
                }
                val gotDial = CountryFlagHelper.dialCodeFor(parsed.country, parsed.noPlusNumber)
                    .ifBlank { "+${parsed.noPlusNumber.take(3)}" }
                val gotCountry = CountryFlagHelper.countryNameFor(parsed.country, parsed.noPlusNumber)
                lastError = ArzenApiException(
                    code = "wrong_range",
                    message = "No ${rangeItem.range} in Source 1 API (server only returned $gotCountry $gotDial). Try $gotDial or Source 2/3."
                )
                wrongRangeCount += 1
                if (wrongRangeCount >= attempts.size) {
                    break
                }
                continue
            }

            return Result.success(parsed)
        }

        return Result.failure(
            lastError ?: ArzenApiException("no_stock", "No number in stock for range ${rangeItem.range}")
        )
    }

    suspend fun requestFacebookNumber(range: String): Result<ArzenNumberData> {
        val prefix = normalizePrefix(range)
        val country = CountryFlagHelper.countryNameFor("", prefix)
        val item = FacebookRangeItem(
            range = range,
            prefix = prefix,
            country = country,
            dial = CountryFlagHelper.dialCodeFor(country, prefix),
            count = 1,
            lastAt = 0L,
            bulk = false,
            isHot = false,
            flagEmoji = CountryFlagHelper.flagFor(country, prefix),
            countryCode = CountryFlagHelper.isoCodeFor(country, prefix)
        )
        return requestFacebookNumber(item)
    }

    suspend fun snapshotExistingSmsKeys(
        rentalId: String = "",
        noPlusNumber: String = ""
    ): Set<String> {
        val keys = mutableSetOf<String>()
        val cleanRental = rentalId.trim()
        val cleanTarget = noPlusNumber.filter { it.isDigit() }
        if (cleanRental.isNotBlank()) {
            val res = executeCall("GET", "/api/v1/developer/check-otp/$cleanRental", maxRetries = 0)
            val dataObj = res.getOrNull()?.let { it.optJSONObject("data") ?: it }
            if (dataObj != null) {
                val arr = dataObj.optJSONArray("messages")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val m = arr.optJSONObject(i) ?: continue
                        val cText = m.safeStr("fullSms").ifBlank { m.safeStr("message") }
                        val cOtp = m.safeStr("otpCode").ifBlank { m.safeStr("otp") }
                            .ifBlank { extractOtpCode(cText) }
                        if (cOtp.isBlank() && cText.isBlank()) continue
                        val ts = parseIsoOrEpochSec(m.safeStr("receivedAt"))
                        val msgId = m.safeStr("id").ifBlank { i.toString() }
                        keys.add("${cOtp}_${msgId}_${ts}_${i}_${cText.take(24)}")
                        keys.add("${cOtp}_${ts}_${cText.take(24)}")
                        keys.add("${cOtp}_${cText.take(24)}")
                    }
                }
                val parsed = parseRentalData(dataObj)
                if (parsed.latestSmsKey.isNotBlank()) keys.add(parsed.latestSmsKey)
                if (parsed.otp.isNotBlank()) {
                    keys.add("${parsed.otp}_${parsed.message.take(24)}")
                }
            }
        }
        if (cleanRental.isNotBlank() || cleanTarget.isNotBlank()) {
            val monRes = executeCall("GET", "/api/v1/developer/otp-monitor?limit=50&service=ANY", maxRetries = 0)
            val arr = monRes.getOrNull()?.optJSONArray("data")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val m = arr.optJSONObject(i) ?: continue
                    val mRental = m.safeStr("rentalId")
                    val mDigits = m.safeStr("phoneNumber").filter { it.isDigit() }
                    val matchesRental = cleanRental.isNotBlank() && mRental == cleanRental
                    val matchesNum = cleanTarget.length >= 7 && (
                        mDigits == cleanTarget ||
                            (mDigits.length >= 7 && (cleanTarget.endsWith(mDigits) || mDigits.endsWith(cleanTarget)))
                        )
                    if (matchesRental || matchesNum) {
                        val parsed = parseMonitorRecordAsNumber(m)
                        if (parsed.otp.isNotBlank()) {
                            keys.add(parsed.latestSmsKey)
                            keys.add("${parsed.otp}_${parsed.message.take(24)}")
                        }
                    }
                }
            }
        }
        return keys
    }

    suspend fun pollNumberOtp(
        rentalId: String = "",
        numberId: Long = 0L,
        noPlusNumber: String = "",
        waitSeconds: Int = 25,
        ignoreKeys: Set<String> = emptySet()
    ): Result<ArzenNumberData> {
        val cleanRental = rentalId.trim()
        if (cleanRental.isNotBlank()) {
            val res = executeCall("GET", "/api/v1/developer/check-otp/$cleanRental", maxRetries = 1)
            val root = res.getOrNull()
            if (root != null) {
                val dataObj = root.optJSONObject("data") ?: root
                val parsed = parseRentalData(dataObj, ignoreKeys = ignoreKeys)
                if (parsed.otp.isNotBlank() || parsed.status !in listOf("pending", "waiting", "active")) {
                    return Result.success(parsed)
                }
            } else if (noPlusNumber.isBlank()) {
                return Result.failure(res.exceptionOrNull() ?: Exception("Failed to check Source 1 OTP"))
            }
        }

        // Secondary lookup via bulk otp-monitor (matches by rentalId or phoneNumber)
        val cleanTarget = noPlusNumber.filter { it.isDigit() }
        if (cleanRental.isNotBlank() || cleanTarget.isNotBlank()) {
            val monRes = executeCall("GET", "/api/v1/developer/otp-monitor?limit=50&service=ANY", maxRetries = 0)
            val arr = monRes.getOrNull()?.optJSONArray("data")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val m = arr.optJSONObject(i) ?: continue
                    val mRental = m.safeStr("rentalId")
                    val mDigits = m.safeStr("phoneNumber").filter { it.isDigit() }
                    val matchesRental = cleanRental.isNotBlank() && mRental == cleanRental
                    val matchesNum = cleanTarget.length >= 7 && (
                        mDigits == cleanTarget ||
                            (mDigits.length >= 7 && (cleanTarget.endsWith(mDigits) || mDigits.endsWith(cleanTarget)))
                        )
                    if (matchesRental || matchesNum) {
                        val parsed = parseMonitorRecordAsNumber(m)
                        val shortKey = "${parsed.otp}_${parsed.message.take(24)}"
                        val isIgnored = parsed.latestSmsKey in ignoreKeys ||
                            shortKey in ignoreKeys ||
                            (parsed.otp.isNotBlank() && "otp:${parsed.otp}" in ignoreKeys)
                        if (parsed.otp.isNotBlank() && !isIgnored) {
                            return Result.success(parsed)
                        }
                    }
                }
            }
        }

        if (cleanTarget.isBlank() && numberId <= 0L) {
            return Result.failure(Exception("Missing rentalId for Source 1 OTP check"))
        }

        val nowSec = System.currentTimeMillis() / 1000L
        val country = CountryFlagHelper.countryNameFor("", cleanTarget)
        val dial = CountryFlagHelper.dialCodeFor(country, cleanTarget)
        return Result.success(
            ArzenNumberData(
                id = numberId,
                number = if (cleanTarget.isNotBlank()) "+$cleanTarget" else "",
                fullNumber = if (cleanTarget.isNotBlank()) "+$cleanTarget" else "",
                nationalNumber = cleanTarget,
                noPlusNumber = cleanTarget,
                dial = dial,
                country = country,
                operator = "Facebook",
                service = "Facebook",
                status = "pending",
                otp = "",
                message = "",
                range = if (cleanTarget.length >= 4) "${cleanTarget.take(4)}XXX" else "",
                createdAt = nowSec,
                expiresAt = nowSec + 1200L,
                rentalId = cleanRental
            )
        )
    }

    suspend fun cancelNumber(rentalId: String = "", numberId: Long = 0L): Result<ArzenNumberData> {
        val cleanRental = rentalId.trim()
        if (cleanRental.isBlank()) {
            return Result.failure(Exception("Missing rentalId to cancel Source 1 number"))
        }
        val res = executeCall("POST", "/api/v1/developer/cancel/$cleanRental", JSONObject(), maxRetries = 1)
        res.onFailure { return Result.failure(it) }
        val nowSec = System.currentTimeMillis() / 1000L
        return Result.success(
            ArzenNumberData(
                id = numberId,
                number = "",
                fullNumber = "",
                nationalNumber = "",
                noPlusNumber = "",
                dial = "",
                country = "",
                operator = "",
                service = "Facebook",
                status = "cancelled",
                otp = "",
                message = res.getOrNull()?.safeStr("message").orEmpty(),
                range = "",
                createdAt = nowSec,
                expiresAt = nowSec,
                rentalId = cleanRental
            )
        )
    }

    suspend fun fetchNumberHistory(perPage: Int = 50): Result<List<ArzenNumberData>> {
        val res = executeCall(
            "GET",
            "/api/v1/developer/otp-monitor?limit=${perPage.coerceIn(10, 100)}&service=ANY"
        )
        val root = res.getOrNull()
            ?: return Result.failure(res.exceptionOrNull() ?: Exception("Failed to fetch Source 1 history"))
        val items = root.optJSONArray("data") ?: return Result.success(emptyList())
        val list = mutableListOf<ArzenNumberData>()
        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            val svc = item.safeStr("service")
            val cli = item.safeStr("senderCli")
            val sms = item.safeStr("fullSms")
            if (!isFacebookEntry(svc, cli, sms)) continue
            val parsed = parseMonitorRecordAsNumber(item)
            if (parsed.noPlusNumber.length >= 7) {
                list.add(parsed)
            }
        }
        return Result.success(list.sortedByDescending { it.createdAt })
    }

    private fun parseOtpMonitorHits(root: JSONObject): List<LiveConsoleHit> {
        val arr = root.optJSONArray("data") ?: return emptyList()
        val list = mutableListOf<LiveConsoleHit>()
        val rangeCounts = mutableMapOf<String, Int>()
        val parsedRaw = mutableListOf<Triple<JSONObject, String, String>>()

        for (i in 0 until arr.length()) {
            val m = arr.optJSONObject(i) ?: continue
            val svc = m.safeStr("service")
            val cli = m.safeStr("senderCli")
            val fullSms = m.safeStr("fullSms")
            val otp = m.safeStr("otpCode").ifBlank { extractOtpCode(fullSms) }
            val digits = m.safeStr("phoneNumber").filter { it.isDigit() }
            if (digits.length < 7 || (otp.isBlank() && fullSms.isBlank())) continue
            if (!isFacebookEntry(svc, cli, fullSms)) continue

            val range = if (digits.length >= 4) "${digits.take(4)}XXX" else digits
            rangeCounts[range] = (rangeCounts[range] ?: 0) + 1
            parsedRaw.add(Triple(m, digits, range))
        }

        parsedRaw.forEachIndexed { idx, (m, digits, range) ->
            val rentalId = m.safeStr("rentalId")
            val fullSms = m.safeStr("fullSms")
            val otp = m.safeStr("otpCode").ifBlank { extractOtpCode(fullSms) }
            val tag = m.safeStr("tag")
            val tsSec = parseIsoOrEpochSec(m.safeStr("receivedAt"))
            val country = CountryFlagHelper.countryNameFor("", digits)
            val dialCode = CountryFlagHelper.dialCodeFor(country, digits)
            val iso = CountryFlagHelper.isoCodeFor(country, dialCode.ifBlank { digits })
            val fullPhone = "+$digits"
            val stableId = (rentalId.ifBlank { "${digits}_${otp}_${tsSec}_$idx" }.hashCode().toLong() and 0x7FFFFFFFL)
                .coerceAtLeast(1L)

            list.add(
                LiveConsoleHit(
                    id = stableId,
                    ts = tsSec,
                    range = range,
                    service = "Facebook",
                    message = fullSms.ifBlank { "Verification code: $otp" },
                    country = country,
                    dialCode = dialCode,
                    lang = "en",
                    server = "Source 1",
                    sourcePanel = 0,
                    hitCount = rangeCounts[range] ?: 1,
                    bulk = false,
                    flagEmoji = CountryFlagHelper.flagFor(country, dialCode.ifBlank { digits }),
                    number = fullPhone,
                    otpCode = otp,
                    countryCode = iso,
                    tag = tag
                )
            )
        }
        return list.sortedBy { it.ts }
    }

    private fun parseMaskedLiveConsoleHits(root: JSONObject): List<LiveConsoleHit> {
        val arr = root.optJSONArray("data") ?: return emptyList()
        val list = mutableListOf<LiveConsoleHit>()
        val rangeCounts = mutableMapOf<String, Int>()
        val items = mutableListOf<Pair<JSONObject, String>>()

        for (i in 0 until arr.length()) {
            val h = arr.optJSONObject(i) ?: continue
            val svc = h.safeStr("service")
            val snippet = h.safeStr("rawSnippet")
            if (!isFacebookEntry(svc, "", snippet)) continue
            val prefix = normalizePrefix(h.safeStr("rangePrefix").ifBlank { h.safeStr("maskedNumber") })
            val displayRange = if (prefix.isNotBlank()) "${prefix}XXX" else h.safeStr("tag").ifBlank { "FB" }
            rangeCounts[displayRange] = (rangeCounts[displayRange] ?: 0) + 1
            items.add(h to displayRange)
        }

        items.forEachIndexed { idx, (h, displayRange) ->
            val rawId = h.safeStr("id")
            val maskedNum = h.safeStr("maskedNumber")
            val snippet = h.safeStr("rawSnippet")
            val rawCountry = h.safeStr("country")
            val rawIso = h.safeStr("countryCode").uppercase()
            val rawFlag = h.safeStr("flag")
            val tag = h.safeStr("tag")
            val rangePrefix = normalizePrefix(h.safeStr("rangePrefix").ifBlank { maskedNum })
            val country = CountryFlagHelper.countryNameFor(rawCountry.ifBlank { rawIso }, rangePrefix)
            val dialCode = CountryFlagHelper.dialCodeFor(country, rangePrefix)
            val resolvedIso = rawIso.ifBlank { CountryFlagHelper.isoCodeFor(country, dialCode.ifBlank { rangePrefix }) }
            val tsSec = parseIsoOrEpochSec(h.safeStr("receivedAt"))
            val stableId = (rawId.ifBlank { "${displayRange}_${tsSec}_$idx" }.hashCode().toLong() and 0x7FFFFFFFL)
                .coerceAtLeast(1L)
            val displayMsg = if (maskedNum.isNotBlank() && snippet.isNotBlank()) {
                "$maskedNum • $snippet"
            } else {
                snippet.ifBlank { maskedNum }
            }

            list.add(
                LiveConsoleHit(
                    id = stableId,
                    ts = tsSec,
                    range = displayRange,
                    service = "Facebook",
                    message = displayMsg,
                    country = country,
                    dialCode = dialCode,
                    lang = "en",
                    server = "Source 1",
                    sourcePanel = 0,
                    hitCount = rangeCounts[displayRange] ?: 1,
                    bulk = false,
                    flagEmoji = rawFlag.ifBlank { CountryFlagHelper.flagFor(country, dialCode.ifBlank { rangePrefix }) },
                    number = "",
                    otpCode = "",
                    countryCode = resolvedIso,
                    tag = tag
                )
            )
        }
        return list
    }

    private fun parseRentalData(
        obj: JSONObject,
        fallbackRange: String = "",
        ignoreKeys: Set<String> = emptySet()
    ): ArzenNumberData {
        val rentalId = obj.safeStr("rentalId")
        val rawPhone = obj.safeStr("phoneNumber")
            .ifBlank { obj.safeStr("full_number") }
            .ifBlank { obj.safeStr("number") }
        val cleanDigits = rawPhone.filter { it.isDigit() }
        val fullNumber = if (cleanDigits.isNotBlank()) "+$cleanDigits" else ""
        val tag = obj.safeStr("tag")
        val rawIso = obj.safeStr("countryCode")
        val rawCountry = obj.safeStr("country")
        val hint = cleanDigits.ifBlank { fallbackRange }.ifBlank { rawIso }
        val resolvedCountry = CountryFlagHelper.countryNameFor(rawCountry.ifBlank { rawIso }, hint)
        val resolvedDial = CountryFlagHelper.dialCodeFor(resolvedCountry, hint)
        val rangeStr = fallbackRange.ifBlank {
            if (cleanDigits.length >= 4) "${cleanDigits.take(4)}XXX" else ""
        }

        val messagesArr = obj.optJSONArray("messages")
        var bestMsgOtp = ""
        var bestMsgText = ""
        var bestMsgKey = ""
        if (messagesArr != null && messagesArr.length() > 0) {
            var bestScore = Long.MIN_VALUE
            for (i in 0 until messagesArr.length()) {
                val m = messagesArr.optJSONObject(i) ?: continue
                val cText = m.safeStr("fullSms").ifBlank { m.safeStr("message") }
                val cOtp = m.safeStr("otpCode").ifBlank { m.safeStr("otp") }
                    .ifBlank { extractOtpCode(cText) }
                if (cOtp.isBlank() && cText.isBlank()) continue
                val ts = parseIsoOrEpochSec(m.safeStr("receivedAt"))
                val msgId = m.safeStr("id").ifBlank { i.toString() }
                val candKey = "${cOtp}_${msgId}_${ts}_${i}_${cText.take(24)}"
                val tsShortKey = "${cOtp}_${ts}_${cText.take(24)}"
                val shortKey = "${cOtp}_${cText.take(24)}"
                val compositeKey = "${cOtp}_${msgId}_${ts}_${i}_${cText.take(24)}"
                if (candKey in ignoreKeys || tsShortKey in ignoreKeys || shortKey in ignoreKeys || compositeKey in ignoreKeys) {
                    continue
                }
                val score = if (ts > 0L) ts * 1000L + i else i.toLong()
                if (score >= bestScore) {
                    bestScore = score
                    bestMsgOtp = cOtp
                    bestMsgText = cText
                    bestMsgKey = "${msgId}_${ts}_${i}"
                }
            }
        }

        val topMsg = obj.safeStr("fullSms").ifBlank { obj.safeStr("message") }
        val topOtp = obj.safeStr("otpCode").ifBlank { obj.safeStr("otp") }.ifBlank { extractOtpCode(topMsg) }
        val topShortKey = "${topOtp}_${topMsg.take(24)}"
        val topBlockedByIgnore = ignoreKeys.isNotEmpty() && (
            (messagesArr != null && messagesArr.length() > 0 && bestMsgOtp.isBlank()) ||
                topShortKey in ignoreKeys ||
                (topOtp.isNotBlank() && "otp:$topOtp" in ignoreKeys)
            )

        val parsedMessage = if (bestMsgText.isNotBlank()) bestMsgText else if (!topBlockedByIgnore) topMsg else ""
        val parsedOtp = if (bestMsgOtp.isNotBlank()) bestMsgOtp else if (!topBlockedByIgnore) topOtp else ""

        val rawStatus = obj.safeStr("status").lowercase()
        val normalizedStatus = when {
            parsedOtp.isNotBlank() -> "success"
            rawStatus in listOf("cancelled", "canceled") -> "cancelled"
            rawStatus in listOf("expired", "failed", "refunded") -> rawStatus
            rawStatus in listOf("received", "success", "completed") && ignoreKeys.isEmpty() -> "success"
            else -> "pending"
        }

        val nowSec = System.currentTimeMillis() / 1000L
        val receivedSec = parseIsoOrEpochSec(obj.safeStr("receivedAt"))
        val createdSec = if (receivedSec > 0L) receivedSec else nowSec
        val expiresSec = parseIsoOrEpochSec(obj.safeStr("expiresAt"))
            .takeIf { it > 0L } ?: (nowSec + 1200L)

        val numericId = if (rentalId.isNotBlank()) {
            (rentalId.hashCode().toLong() and 0x7FFFFFFFL).coerceAtLeast(1L)
        } else {
            obj.optLong("id", nowSec).coerceAtLeast(1L)
        }

        val smsKey = if (parsedOtp.isNotBlank() || parsedMessage.isNotBlank()) {
            "${parsedOtp}_${bestMsgKey}_${parsedMessage.take(24)}"
        } else ""

        return ArzenNumberData(
            id = numericId,
            number = fullNumber,
            fullNumber = fullNumber,
            nationalNumber = cleanDigits,
            noPlusNumber = cleanDigits,
            dial = resolvedDial,
            country = resolvedCountry,
            operator = tag.ifBlank { "SLVN" },
            service = obj.safeStr("service").ifBlank { "Facebook" },
            status = normalizedStatus,
            otp = parsedOtp,
            message = parsedMessage,
            range = rangeStr,
            createdAt = createdSec,
            expiresAt = expiresSec,
            latestSmsKey = smsKey,
            rentalId = rentalId,
            tag = tag,
            countryCode = rawIso.uppercase()
        )
    }

    private fun parseMonitorRecordAsNumber(obj: JSONObject): ArzenNumberData {
        val rentalId = obj.safeStr("rentalId")
        val digits = obj.safeStr("phoneNumber").filter { it.isDigit() }
        val full = if (digits.isNotBlank()) "+$digits" else ""
        val sms = obj.safeStr("fullSms")
        val otp = obj.safeStr("otpCode").ifBlank { extractOtpCode(sms) }
        val tag = obj.safeStr("tag")
        val country = CountryFlagHelper.countryNameFor("", digits)
        val dial = CountryFlagHelper.dialCodeFor(country, digits)
        val tsSec = parseIsoOrEpochSec(obj.safeStr("receivedAt"))
            .takeIf { it > 0L } ?: (System.currentTimeMillis() / 1000L)
        val numericId = (rentalId.ifBlank { "${digits}_${otp}_$tsSec" }.hashCode().toLong() and 0x7FFFFFFFL)
            .coerceAtLeast(1L)

        return ArzenNumberData(
            id = numericId,
            number = full,
            fullNumber = full,
            nationalNumber = digits,
            noPlusNumber = digits,
            dial = dial,
            country = country,
            operator = tag.ifBlank { obj.safeStr("senderCli").ifBlank { "Facebook" } },
            service = obj.safeStr("service").ifBlank { "Facebook" },
            status = if (otp.isNotBlank()) "success" else "pending",
            otp = otp,
            message = sms,
            range = if (digits.length >= 4) "${digits.take(4)}XXX" else "",
            createdAt = tsSec,
            expiresAt = tsSec + 1200L,
            latestSmsKey = "${otp}_${tsSec}_${sms.take(24)}",
            rentalId = rentalId,
            tag = tag
        )
    }

    private fun extractOtpCode(text: String): String {
        if (text.isBlank()) return ""
        val fbMatch = Regex("""FB[-\s:]*(\d{4,8})\b""", RegexOption.IGNORE_CASE).find(text)
        if (fbMatch != null) return fbMatch.groupValues[1]
        val kwMatch = Regex("""(?:code|otp|pin|is)[:\s-]*(\d{4,8})\b""", RegexOption.IGNORE_CASE).find(text)
        if (kwMatch != null) return kwMatch.groupValues[1]
        val match = Regex("""\b(\d{4,8})\b""").find(text)
        return match?.groupValues?.getOrNull(1).orEmpty()
    }

    private fun isFacebookEntry(service: String, senderCli: String, text: String): Boolean {
        if (isFacebookService(service) || isFacebookService(senderCli) || isFacebookMessage(text)) {
            return true
        }
        val explicitlyOther = isNonFacebookServiceText(service) ||
            isNonFacebookServiceText(senderCli) ||
            isNonFacebookServiceText(text)
        if (explicitlyOther) return false

        val sLower = service.trim().lowercase()
        return sLower.isBlank() || sLower.contains("any")
    }

    private fun isFacebookService(name: String): Boolean {
        val lower = name.trim().lowercase()
        return lower == "facebook" || lower == "fb" || lower == "face" || lower.contains("facebook") || lower.contains("meta")
    }

    private fun isFacebookMessage(text: String): Boolean {
        val lower = text.lowercase()
        return lower.contains("facebook") || lower.contains("fb-") || lower.contains("fb code") || lower.contains("meta")
    }

    private fun isNonFacebookServiceText(raw: String): Boolean {
        val lower = raw.trim().lowercase()
        if (lower.isBlank()) return false
        val others = listOf(
            "whatsapp", "telegram", "google", "gmail", "tiktok", "instagram",
            "twitter", "x.com", "uber", "amazon", "paypal", "tinder", "openai",
            "chatgpt", "discord", "snapchat", "viber", "line", "signal", "apple",
            "microsoft", "yahoo", "netflix", "binance", "coinbase"
        )
        return others.any { lower.contains(it) }
    }

    private fun parseIsoOrEpochSec(raw: String): Long {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.equals("null", ignoreCase = true)) return 0L
        val num = trimmed.toLongOrNull()
        if (num != null && num > 0L) {
            return if (num > 10_000_000_000L) num / 1000L else num
        }
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd HH:mm:ss"
        )
        for (pattern in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US)
                sdf.timeZone = TimeZone.getTimeZone("UTC")
                val dt = sdf.parse(trimmed)
                if (dt != null) return dt.time / 1000L
            } catch (_: Throwable) {
            }
        }
        return 0L
    }

    companion object {
        private const val BASE_URL = "http://slvirtualnumber.com"
    }
}
