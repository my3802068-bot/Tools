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
    val otpCode: String = ""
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
    val tag: String = ""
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

                    val statusVal = json.optString("status", "").lowercase()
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
                    val code = errObj?.optString("code")
                        .orEmpty()
                        .ifBlank { json.optString("code", "").trim() }
                        .ifBlank { "http_${response.code}" }
                    val msg = errObj?.optString("message")
                        .orEmpty()
                        .ifBlank { json.optString("message", "").trim() }
                        .ifBlank { json.optString("error", "").takeIf { !it.startsWith("{") }.orEmpty() }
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
        return rawRange.trim().replace("X", "", ignoreCase = true).filter { it.isDigit() }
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

        consoleRes.getOrNull()?.optJSONArray("data")?.let { arr ->
            for (i in 0 until arr.length()) {
                val h = arr.optJSONObject(i) ?: continue
                val svc = h.optString("service", "")
                val snippet = h.optString("rawSnippet", "")
                if (!isFacebookEntry(svc, "", snippet)) continue
                val rangePrefix = normalizePrefix(h.optString("rangePrefix", h.optString("maskedNumber", "")))
                val tag = h.optString("tag", "").trim()
                val countryRaw = h.optString("country", "").trim()
                val isoRaw = h.optString("countryCode", "").trim()
                val ts = parseIsoOrEpochSec(h.optString("receivedAt", ""))
                if (rangePrefix.isNotEmpty()) {
                    prefixCounts[rangePrefix] = (prefixCounts[rangePrefix] ?: 0) + 1
                    prefixLastAt[rangePrefix] = maxOf(prefixLastAt[rangePrefix] ?: 0L, ts)
                    if (countryRaw.isNotEmpty() || isoRaw.isNotEmpty()) {
                        prefixCountryHint.putIfAbsent(rangePrefix, countryRaw to isoRaw)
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
                val svc = m.optString("service", "")
                val cli = m.optString("senderCli", "")
                val fullSms = m.optString("fullSms", "")
                if (!isFacebookEntry(svc, cli, fullSms)) continue
                val digits = m.optString("phoneNumber", "").filter { it.isDigit() }
                val tag = m.optString("tag", "").trim()
                val ts = parseIsoOrEpochSec(m.optString("receivedAt", ""))
                val shortPrefix = digits.take(4)
                if (shortPrefix.isNotEmpty()) {
                    prefixCounts[shortPrefix] = (prefixCounts[shortPrefix] ?: 0) + 1
                    prefixLastAt[shortPrefix] = maxOf(prefixLastAt[shortPrefix] ?: 0L, ts)
                }
                if (tag.isNotEmpty()) {
                    tagCounts[tag] = (tagCounts[tag] ?: 0) + 1
                    tagLastAt[tag] = maxOf(tagLastAt[tag] ?: 0L, ts)
                }
            }
        }

        val merged = linkedMapOf<String, FacebookRangeItem>()

        fun addCatalogCountryEntry(obj: JSONObject) {
            val rawCountry = obj.optString("country", "").trim()
            val rawIso = obj.optString("countryCode", "").trim().uppercase()
            val rawPrefix = obj.optString("prefix", "").filter { it.isDigit() }
            val rateUsd = obj.optString("rateUsd", "").trim()
            val rawFlag = obj.optString("flag", "").trim()

            val tagList = mutableListOf<String>()
            val tagsArr = obj.optJSONArray("tags")
            if (tagsArr != null) {
                for (t in 0 until tagsArr.length()) {
                    val v = tagsArr.optString(t).trim()
                    if (v.isNotEmpty() && v !in tagList) tagList.add(v)
                }
            }
            val singleTag = obj.optString("tag", "").trim()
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
                    prefixCounts.entries.filter { it.key.startsWith(cleanPrefix) }.sumOf { it.value }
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

        // 3. Also add any live-console Facebook prefixes not yet represented as a direct prefix
        prefixCounts.forEach { (prefix, count) ->
            if (merged.values.none { it.prefix == prefix }) {
                val (cHint, isoHint) = prefixCountryHint[prefix] ?: ("" to "")
                val resolvedCountry = CountryFlagHelper.countryNameFor(cHint.ifBlank { isoHint }, prefix)
                val resolvedDial = CountryFlagHelper.dialCodeFor(resolvedCountry, prefix)
                val resolvedIso = isoHint.ifBlank { CountryFlagHelper.isoCodeFor(resolvedCountry, prefix) }
                val matchingTag = merged.values.firstOrNull {
                    it.countryCode == resolvedIso || prefix.startsWith(it.prefix.takeIf { p -> p.isNotBlank() } ?: "___")
                }?.tag.orEmpty()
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

    /**
     * Fetches ONLY unmasked Facebook OTP hits from /api/v1/developer/otp-monitor
     * for Telegram group forwarding (never masked live-console items).
     */
    suspend fun fetchTelegramOtpMonitorHits(limit: Int = 100): Result<List<LiveConsoleHit>> {
        val res = executeCall("GET", "/api/v1/developer/otp-monitor?limit=${limit.coerceIn(10, 100)}&service=ANY")
        res.onFailure { return Result.failure(it) }
        val root = res.getOrNull() ?: return Result.success(emptyList())
        return Result.success(parseOtpMonitorHits(root))
    }

    /**
     * Fetches BOTH UI Live Console snapshot (merging unmasked otp-monitor + global live-console)
     * AND clean unmasked otp-monitor hits for Telegram forwarding in a single concurrent pass.
     */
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

    suspend fun requestFacebookNumber(rangeItem: FacebookRangeItem): Result<ArzenNumberData> {
        val cleanPrefix = rangeItem.prefix
            .ifBlank { rangeItem.range }
            .replace("X", "", ignoreCase = true)
            .filter { it.isDigit() }
        val resolvedIso = rangeItem.countryCode
            .ifBlank { CountryFlagHelper.isoCodeFor(rangeItem.country, rangeItem.dial.ifBlank { cleanPrefix }) }
            .uppercase()
        val tag = rangeItem.tag.trim()

        val primaryBody = JSONObject().apply {
            put("service", "ANY (All Services)")
            if (resolvedIso.isNotBlank()) put("countryCode", resolvedIso)
            if (tag.isNotBlank()) put("tag", tag)
            if (cleanPrefix.isNotBlank()) put("rangePrefix", cleanPrefix)
        }

        var res = executeCall("POST", "/api/v1/developer/rent", primaryBody, maxRetries = 1)
        if (res.isFailure && cleanPrefix.length > 3) {
            // Fallback to country + tag if specific carrier sub-prefix is temporarily out of stock
            val fallbackBody = JSONObject().apply {
                put("service", "ANY (All Services)")
                if (resolvedIso.isNotBlank()) put("countryCode", resolvedIso)
                if (tag.isNotBlank()) put("tag", tag)
            }
            val retryRes = executeCall("POST", "/api/v1/developer/rent", fallbackBody, maxRetries = 0)
            if (retryRes.isSuccess) res = retryRes
        }

        val root = res.getOrNull()
            ?: return Result.failure(res.exceptionOrNull() ?: Exception("Unable to allocate Source 1 number"))
        val dataObj = root.optJSONObject("data") ?: root
        val parsed = parseRentalData(dataObj, fallbackRange = rangeItem.range)
        if (parsed.noPlusNumber.isBlank()) {
            return Result.failure(Exception("No free number returned for ${rangeItem.range}"))
        }
        return Result.success(parsed)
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

    suspend fun pollNumberOtp(
        rentalId: String = "",
        numberId: Long = 0L,
        noPlusNumber: String = "",
        waitSeconds: Int = 25
    ): Result<ArzenNumberData> {
        val cleanRental = rentalId.trim()
        if (cleanRental.isNotBlank()) {
            val res = executeCall("GET", "/api/v1/developer/check-otp/$cleanRental", maxRetries = 1)
            val root = res.getOrNull()
            if (root != null) {
                val dataObj = root.optJSONObject("data") ?: root
                val parsed = parseRentalData(dataObj)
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
                    val mRental = m.optString("rentalId", "").trim()
                    val mDigits = m.optString("phoneNumber", "").filter { it.isDigit() }
                    val matchesRental = cleanRental.isNotBlank() && mRental == cleanRental
                    val matchesNum = cleanTarget.length >= 7 && (
                        mDigits == cleanTarget ||
                            (mDigits.length >= 7 && (cleanTarget.endsWith(mDigits) || mDigits.endsWith(cleanTarget)))
                        )
                    if (matchesRental || matchesNum) {
                        val parsed = parseMonitorRecordAsNumber(m)
                        if (parsed.otp.isNotBlank()) {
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
                message = res.getOrNull()?.optString("message", "Cancelled").orEmpty(),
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
            val svc = item.optString("service", "")
            val cli = item.optString("senderCli", "")
            val sms = item.optString("fullSms", "")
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
            val svc = m.optString("service", "").trim()
            val cli = m.optString("senderCli", "").trim()
            val fullSms = m.optString("fullSms", "").trim()
            val otp = m.optString("otpCode", "").trim().ifBlank { extractOtpCode(fullSms) }
            val phone = m.optString("phoneNumber", "").trim()
            val digits = phone.filter { it.isDigit() }
            if (digits.length < 7 || (otp.isBlank() && fullSms.isBlank())) continue
            if (!isFacebookEntry(svc, cli, fullSms)) continue

            val range = if (digits.length >= 4) "${digits.take(4)}XXX" else digits
            rangeCounts[range] = (rangeCounts[range] ?: 0) + 1
            parsedRaw.add(Triple(m, digits, range))
        }

        parsedRaw.forEachIndexed { idx, (m, digits, range) ->
            val rentalId = m.optString("rentalId", "").trim()
            val fullSms = m.optString("fullSms", "").trim()
            val otp = m.optString("otpCode", "").trim().ifBlank { extractOtpCode(fullSms) }
            val tsSec = parseIsoOrEpochSec(m.optString("receivedAt", ""))
            val country = CountryFlagHelper.countryNameFor("", digits)
            val dialCode = CountryFlagHelper.dialCodeFor(country, digits)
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
                    otpCode = otp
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
            val svc = h.optString("service", "").trim()
            val snippet = h.optString("rawSnippet", "").trim()
            if (!isFacebookEntry(svc, "", snippet)) continue
            val prefix = normalizePrefix(h.optString("rangePrefix", h.optString("maskedNumber", "")))
            val displayRange = if (prefix.isNotBlank()) "${prefix}XXX" else h.optString("tag", "FB").trim()
            rangeCounts[displayRange] = (rangeCounts[displayRange] ?: 0) + 1
            items.add(h to displayRange)
        }

        items.forEachIndexed { idx, (h, displayRange) ->
            val rawId = h.optString("id", "").trim()
            val maskedNum = h.optString("maskedNumber", "").trim()
            val snippet = h.optString("rawSnippet", "").trim()
            val rawCountry = h.optString("country", "").trim()
            val rawFlag = h.optString("flag", "").trim()
            val rangePrefix = normalizePrefix(h.optString("rangePrefix", maskedNum))
            val country = CountryFlagHelper.countryNameFor(rawCountry, rangePrefix)
            val dialCode = CountryFlagHelper.dialCodeFor(country, rangePrefix)
            val tsSec = parseIsoOrEpochSec(h.optString("receivedAt", ""))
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
                    number = "", // Masked live-console entries are UI-only, never forwarded to Telegram
                    otpCode = ""
                )
            )
        }
        return list
    }

    private fun parseRentalData(obj: JSONObject, fallbackRange: String = ""): ArzenNumberData {
        val rentalId = obj.optString("rentalId", "").trim()
        val rawPhone = obj.optString("phoneNumber", "")
            .ifBlank { obj.optString("full_number", "") }
            .ifBlank { obj.optString("number", "") }
            .trim()
        val cleanDigits = rawPhone.filter { it.isDigit() }
        val fullNumber = if (cleanDigits.isNotBlank()) "+$cleanDigits" else ""
        val tag = obj.optString("tag", "").trim()
        val rawIso = obj.optString("countryCode", "").trim()
        val rawCountry = obj.optString("country", "").trim()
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
                val cText = m.optString("fullSms", m.optString("message", "")).trim()
                val cOtp = m.optString("otpCode", m.optString("otp", "")).trim()
                    .ifBlank { extractOtpCode(cText) }
                if (cOtp.isBlank() && cText.isBlank()) continue
                val ts = parseIsoOrEpochSec(m.optString("receivedAt", ""))
                val msgId = m.optString("id", i.toString())
                val score = if (ts > 0L) ts * 1000L + i else i.toLong()
                if (score >= bestScore) {
                    bestScore = score
                    bestMsgOtp = cOtp
                    bestMsgText = cText
                    bestMsgKey = "${msgId}_${ts}_${i}"
                }
            }
        }

        val parsedMessage = obj.optString("fullSms", obj.optString("message", "")).trim()
            .ifBlank { bestMsgText }
        val parsedOtp = obj.optString("otpCode", obj.optString("otp", "")).trim()
            .ifBlank { bestMsgOtp }
            .ifBlank { extractOtpCode(parsedMessage) }

        val rawStatus = obj.optString("status", "").trim().lowercase()
        val normalizedStatus = when {
            parsedOtp.isNotBlank() -> "success"
            rawStatus in listOf("received", "success", "completed") -> "success"
            rawStatus in listOf("cancelled", "canceled") -> "cancelled"
            rawStatus in listOf("expired", "failed", "refunded") -> rawStatus
            else -> "pending"
        }

        val nowSec = System.currentTimeMillis() / 1000L
        val receivedSec = parseIsoOrEpochSec(obj.optString("receivedAt", ""))
        val createdSec = if (receivedSec > 0L) receivedSec else nowSec
        val expiresSec = parseIsoOrEpochSec(obj.optString("expiresAt", ""))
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
            service = obj.optString("service", "Facebook"),
            status = normalizedStatus,
            otp = parsedOtp,
            message = parsedMessage,
            range = rangeStr,
            createdAt = createdSec,
            expiresAt = expiresSec,
            latestSmsKey = smsKey,
            rentalId = rentalId,
            tag = tag
        )
    }

    private fun parseMonitorRecordAsNumber(obj: JSONObject): ArzenNumberData {
        val rentalId = obj.optString("rentalId", "").trim()
        val digits = obj.optString("phoneNumber", "").filter { it.isDigit() }
        val full = if (digits.isNotBlank()) "+$digits" else ""
        val sms = obj.optString("fullSms", "").trim()
        val otp = obj.optString("otpCode", "").trim().ifBlank { extractOtpCode(sms) }
        val tag = obj.optString("tag", "").trim()
        val country = CountryFlagHelper.countryNameFor("", digits)
        val dial = CountryFlagHelper.dialCodeFor(country, digits)
        val tsSec = parseIsoOrEpochSec(obj.optString("receivedAt", ""))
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
            operator = tag.ifBlank { obj.optString("senderCli", "Facebook") },
            service = obj.optString("service", "Facebook"),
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
        if (trimmed.isEmpty() || trimmed == "null") return 0L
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
