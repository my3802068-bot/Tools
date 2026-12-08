package com.example.data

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

data class SmsLyticRangeItem(
    val range: String,
    val service: String,
    val tag: String,
    val hits: Int,
    val country: String,
    val dialCode: String = "",
    val lastAt: Long = 0L,
    val flagEmoji: String
)

data class SmsLyticNumberData(
    val id: Long,
    val number: String,
    val fullNumber: String,
    val noPlusNumber: String,
    val country: String,
    val dialCode: String = "",
    val operator: String,
    val status: String,
    val otp: String,
    val message: String,
    val range: String,
    val timestampSec: Long = 0L,
    val smsKey: String = ""
)

class SmsLyticApi {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .writeTimeout(12, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val apiKey = "M0WRYOXWZM0"

    private suspend fun executeGet(pathWithQuery: String): Result<JSONObject> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("$BASE_URL$pathWithQuery")
                .header("mauthapi", apiKey)
                .header("Accept", "application/json")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful || raw.isBlank()) {
                    val serverMsg = runCatching { JSONObject(raw).optString("message") }.getOrNull().orEmpty()
                    return@withContext Result.failure(
                        Exception(serverMsg.ifBlank { "Source 2 HTTP error (${response.code})" })
                    )
                }
                val json = JSONObject(raw)
                return@withContext Result.success(json)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun executePost(path: String, jsonBody: JSONObject): Result<JSONObject> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("$BASE_URL$path")
                .header("mauthapi", apiKey)
                .header("Accept", "application/json")
                .post(jsonBody.toString().toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful || raw.isBlank()) {
                    val serverMsg = runCatching { JSONObject(raw).optString("message") }.getOrNull().orEmpty()
                    return@withContext Result.failure(
                        Exception(serverMsg.ifBlank { "Source 2 HTTP error (${response.code})" })
                    )
                }
                val json = JSONObject(raw)
                return@withContext Result.success(json)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchActiveRanges(): Result<List<SmsLyticRangeItem>> = coroutineScope {
        val liveAccessDeferred = async { executeGet("/liveaccess") }
        val consoleDeferred = async { executeGet("/console") }

        val liveRes = liveAccessDeferred.await()
        val consoleRes = consoleDeferred.await()

        if (liveRes.isFailure && consoleRes.isFailure) {
            return@coroutineScope Result.failure(
                liveRes.exceptionOrNull() ?: consoleRes.exceptionOrNull() ?: Exception("Source 2 unavailable")
            )
        }

        val consoleRangeCounts = mutableMapOf<String, Int>()
        val consoleRangeLastAt = mutableMapOf<String, Long>()
        val consoleHits = consoleRes.getOrNull()?.optJSONObject("data")?.optJSONArray("hits")
        if (consoleHits != null) {
            for (i in 0 until consoleHits.length()) {
                val h = consoleHits.optJSONObject(i) ?: continue
                val sid = h.optString("sid", "")
                val msg = h.optString("message", "")
                if (!isFacebookService(sid) && !isFacebookMessage(msg)) continue
                val range = h.optString("range", "").trim()
                if (range.isEmpty()) continue
                consoleRangeCounts[range] = (consoleRangeCounts[range] ?: 0) + 1
                val ts = normalizeUnixSeconds(h.optLong("time", 0L))
                consoleRangeLastAt[range] = maxOf(consoleRangeLastAt[range] ?: 0L, ts)
            }
        }

        val merged = linkedMapOf<String, SmsLyticRangeItem>()
        val servicesArr = liveRes.getOrNull()?.optJSONObject("data")?.optJSONArray("services") ?: JSONArray()
        for (i in 0 until servicesArr.length()) {
            val serviceObj = servicesArr.optJSONObject(i) ?: continue
            val sid = serviceObj.optString("sid", "")
            if (!isFacebookService(sid)) continue
            val serviceLastAt = normalizeUnixSeconds(serviceObj.optLong("last_at", 0L))
            val rangesArr = serviceObj.optJSONArray("ranges") ?: continue
            for (j in 0 until rangesArr.length()) {
                val range = rangesArr.optString(j).trim()
                if (range.isEmpty()) continue
                val prefix = range.replace("X", "", ignoreCase = true)
                val country = CountryFlagHelper.countryNameFor("", prefix)
                val dialCode = CountryFlagHelper.dialCodeFor(country, prefix)
                val hitCount = consoleRangeCounts[range] ?: 1
                val lastAt = maxOf(consoleRangeLastAt[range] ?: 0L, serviceLastAt)
                merged[range] = SmsLyticRangeItem(
                    range = range,
                    service = "Facebook",
                    tag = if (hitCount >= 2) "Hot Traffic" else "Live Access",
                    hits = hitCount,
                    country = country,
                    dialCode = dialCode,
                    lastAt = lastAt,
                    flagEmoji = CountryFlagHelper.flagFor(country, prefix)
                )
            }
        }

        consoleRangeCounts.forEach { (range, count) ->
            if (!merged.containsKey(range)) {
                val prefix = range.replace("X", "", ignoreCase = true)
                val country = CountryFlagHelper.countryNameFor("", prefix)
                val dialCode = CountryFlagHelper.dialCodeFor(country, prefix)
                merged[range] = SmsLyticRangeItem(
                    range = range,
                    service = "Facebook",
                    tag = if (count >= 2) "Hot Traffic" else "Console Live",
                    hits = count,
                    country = country,
                    dialCode = dialCode,
                    lastAt = consoleRangeLastAt[range] ?: (System.currentTimeMillis() / 1000L),
                    flagEmoji = CountryFlagHelper.flagFor(country, prefix)
                )
            }
        }

        val sorted = merged.values.sortedWith(
            compareByDescending<SmsLyticRangeItem> { it.hits }
                .thenByDescending { it.lastAt }
        )
        Result.success(sorted)
    }

    suspend fun fetchLiveConsole(): Result<LiveConsoleSnapshot> = withContext(Dispatchers.IO) {
        val res = executeGet("/console")
        res.onFailure { return@withContext Result.failure(it) }
        val root = res.getOrNull() ?: return@withContext Result.failure(Exception("Invalid console response"))
        val dataObj = root.optJSONObject("data") ?: JSONObject()
        val hitsArr = dataObj.optJSONArray("hits") ?: JSONArray()

        val fbHits = mutableListOf<LiveConsoleHit>()
        val rangeHitCounts = mutableMapOf<String, Int>()
        val rawItems = mutableListOf<List<String>>()
        val rawTimes = mutableListOf<Long>()
        val nowSec = System.currentTimeMillis() / 1000L
        val perMinBuckets = IntArray(30)

        for (i in 0 until hitsArr.length()) {
            val h = hitsArr.optJSONObject(i) ?: continue
            val sid = h.optString("sid", "").trim()
            val message = h.optString("message", "").trim()
            if (!isFacebookService(sid) && !isFacebookMessage(message)) continue
            val range = h.optString("range", "").trim()
            val number = h.optString("number", "")
                .ifBlank { h.optString("cli", "") }
                .ifBlank { h.optString("phone", "") }
                .trim()
            val tsSec = parseConsoleTimestampSec(h)
            if (range.isNotEmpty()) {
                rangeHitCounts[range] = (rangeHitCounts[range] ?: 0) + 1
            }
            if (tsSec > 0L) {
                val ageMin = ((nowSec - tsSec).coerceAtLeast(0L) / 60L).toInt()
                if (ageMin in 0..29) {
                    perMinBuckets[29 - ageMin]++
                }
            }
            rawItems.add(listOf(range, message, number))
            rawTimes.add(tsSec)
        }

        rawItems.forEachIndexed { idx, fields ->
            val range = fields[0]
            val message = fields[1]
            val number = fields[2]
            val tsSec = rawTimes[idx]
            val prefix = range.replace("X", "", ignoreCase = true)
            val country = CountryFlagHelper.countryNameFor("", prefix.ifBlank { number })
            val dialCode = CountryFlagHelper.dialCodeFor(country, prefix.ifBlank { number })
            val countForRange = rangeHitCounts[range] ?: 1
            fbHits.add(
                LiveConsoleHit(
                    id = idx.toLong() + 1L,
                    ts = tsSec,
                    range = range,
                    service = "Facebook",
                    message = message,
                    country = country,
                    dialCode = dialCode,
                    lang = "en",
                    server = "Source 2",
                    sourcePanel = 1,
                    hitCount = countForRange,
                    bulk = false,
                    flagEmoji = CountryFlagHelper.flagFor(country, prefix.ifBlank { number }),
                    number = number
                )
            )
        }

        val sortedHits = fbHits.sortedByDescending { it.ts }
        val topRanges = rangeHitCounts.entries.sortedByDescending { it.value }.take(5).map { it.key to it.value }
        val topCountries = fbHits.groupBy { it.country }.map { (k, v) -> k to v.size }.sortedByDescending { it.second }.take(5)

        Result.success(
            LiveConsoleSnapshot(
                hits = sortedHits,
                total = sortedHits.size,
                perMin = perMinBuckets.toList(),
                topRanges = topRanges,
                topCountries = topCountries,
                maxHitId = sortedHits.size.toLong()
            )
        )
    }

    suspend fun fetchSuccessOtpHistory(): Result<List<SmsLyticNumberData>> = withContext(Dispatchers.IO) {
        val res = executeGet("/success-otp")
        res.onFailure { return@withContext Result.failure(it) }
        val root = res.getOrNull() ?: return@withContext Result.failure(Exception("Invalid response"))
        val otps = root.optJSONObject("data")?.optJSONArray("otps") ?: JSONArray()
        val list = mutableListOf<SmsLyticNumberData>()
        for (i in otps.length() - 1 downTo 0) {
            val obj = otps.optJSONObject(i) ?: continue
            val sid = obj.optString("sid", "").trim()
            val msg = obj.optString("message", "")
            if (sid.isNotBlank() && !isFacebookService(sid) && !isFacebookMessage(msg)) continue
            if (sid.isBlank() && msg.isNotBlank() && !isFacebookMessage(msg)) continue
            val noPlus = obj.optString("number", "").filter { it.isDigit() }
            if (noPlus.length < 7) continue
            val country = CountryFlagHelper.countryNameFor("", noPlus)
            val dial = CountryFlagHelper.dialCodeFor(country, noPlus)
            val tsSec = normalizeUnixSeconds(obj.optLong("time", 0L))
            list.add(
                SmsLyticNumberData(
                    id = obj.optString("otp_id", noPlus).hashCode().toLong(),
                    number = "+$noPlus",
                    fullNumber = "+$noPlus",
                    noPlusNumber = noPlus,
                    country = country,
                    dialCode = dial,
                    operator = "Facebook",
                    status = "success",
                    otp = extractOtpCode(msg),
                    message = msg,
                    range = if (noPlus.length >= 6) "${noPlus.take(6)}XXX" else noPlus,
                    timestampSec = tsSec
                )
            )
        }
        Result.success(list)
    }

    suspend fun requestNumber(range: String): Result<SmsLyticNumberData> = withContext(Dispatchers.IO) {
        val rid = range.replace("X", "", ignoreCase = true).filter { it.isDigit() }
        val body = JSONObject().apply {
            put("rid", rid)
        }
        val res = executePost("/getnum", body)
        res.onFailure { return@withContext Result.failure(it) }
        val root = res.getOrNull() ?: return@withContext Result.failure(Exception("Invalid response"))
        val data = root.optJSONObject("data") ?: run {
            val errMsg = root.optString("message", "No free number available right now on Source 2")
            return@withContext Result.failure(Exception(errMsg))
        }

        val noPlusDigits = data.optString("no_plus_number", "")
            .ifBlank { data.optString("full_number", "") }
            .ifBlank { data.optString("number", "") }
            .filter { it.isDigit() }
        if (noPlusDigits.length < 7) {
            val errMsg = root.optString("message", "No free number available for $range")
            return@withContext Result.failure(Exception(errMsg))
        }
        val fullWithPlus = "+$noPlusDigits"
        val country = CountryFlagHelper.countryNameFor(data.optString("country", ""), noPlusDigits.ifBlank { rid })
        val dialCode = CountryFlagHelper.dialCodeFor(country, noPlusDigits.ifBlank { rid })
        val operator = data.optString("operator", "Facebook")

        Result.success(
            SmsLyticNumberData(
                id = System.currentTimeMillis(),
                number = fullWithPlus,
                fullNumber = fullWithPlus,
                noPlusNumber = noPlusDigits,
                country = country,
                dialCode = dialCode,
                operator = operator,
                status = "pending",
                otp = "",
                message = "",
                range = range,
                timestampSec = System.currentTimeMillis() / 1000L
            )
        )
    }

    suspend fun snapshotExistingSmsKeys(numberWithoutPlus: String): Set<String> = withContext(Dispatchers.IO) {
        val cleanTarget = numberWithoutPlus.filter { it.isDigit() }
        if (cleanTarget.isBlank()) return@withContext emptySet()
        val keys = mutableSetOf<String>()
        executeGet("/success-otp").onSuccess { root ->
            val otps = root.optJSONObject("data")?.optJSONArray("otps") ?: return@onSuccess
            for (i in 0 until otps.length()) {
                val item = otps.optJSONObject(i) ?: continue
                val num = item.optString("number", "").filter { it.isDigit() }
                val matched = num.isNotBlank() && (
                    num == cleanTarget ||
                        (num.length >= 7 && cleanTarget.length >= 7 &&
                            (cleanTarget.endsWith(num) || num.endsWith(cleanTarget)))
                    )
                if (!matched) continue
                val msg = item.optString("message", "").trim()
                val code = extractOtpCode(msg)
                if (code.isBlank()) continue
                val tsSec = normalizeUnixSeconds(item.optLong("time", 0L))
                val otpId = item.optString("otp_id", "").trim()
                keys.add("${otpId}_${tsSec}_${code}_${msg.take(24)}")
                keys.add("${code}_${msg.take(24)}")
            }
        }
        keys
    }

    suspend fun pollNumberOtp(
        numberWithoutPlus: String,
        waitSeconds: Int = 25,
        ignoreKeys: Set<String> = emptySet(),
        minTimestampSec: Long = 0L
    ): Result<SmsLyticNumberData> = withContext(Dispatchers.IO) {
        val cleanTarget = numberWithoutPlus.filter { it.isDigit() }
        if (cleanTarget.isBlank()) {
            return@withContext Result.failure(Exception("Invalid target number"))
        }
        val startMs = System.currentTimeMillis()
        val timeoutMs = (waitSeconds * 1000L).coerceAtLeast(3000L)

        while (true) {
            val res = executeGet("/success-otp")
            res.onSuccess { root ->
                val data = root.optJSONObject("data") ?: JSONObject()
                val otps = data.optJSONArray("otps")
                if (otps != null) {
                    val candidates = mutableListOf<Triple<Long, String, SmsLyticNumberData>>()
                    val country = CountryFlagHelper.countryNameFor("", cleanTarget)
                    val dial = CountryFlagHelper.dialCodeFor(country, cleanTarget)
                    for (i in 0 until otps.length()) {
                        val latest = otps.optJSONObject(i) ?: continue
                        val num = latest.optString("number", "").filter { it.isDigit() }
                        val matched = num.isNotBlank() && (
                            num == cleanTarget ||
                                (num.length >= 7 && cleanTarget.length >= 7 &&
                                    (cleanTarget.endsWith(num) || num.endsWith(cleanTarget)))
                            )
                        if (!matched) continue
                        val msg = latest.optString("message", "").trim()
                        val code = extractOtpCode(msg)
                        if (code.isBlank()) continue
                        val tsSec = normalizeUnixSeconds(latest.optLong("time", 0L))
                        val otpId = latest.optString("otp_id", "").trim()
                        val key = "${otpId}_${tsSec}_${code}_${msg.take(24)}"
                        if (key in ignoreKeys || "${code}_${msg.take(24)}" in ignoreKeys) continue
                        if (minTimestampSec > 0L && tsSec in 1 until (minTimestampSec - 8L) && code in ignoreKeys) continue
                        candidates.add(
                            Triple(
                                tsSec,
                                key,
                                SmsLyticNumberData(
                                    id = System.currentTimeMillis(),
                                    number = "+$cleanTarget",
                                    fullNumber = "+$cleanTarget",
                                    noPlusNumber = cleanTarget,
                                    country = country,
                                    dialCode = dial,
                                    operator = "Facebook",
                                    status = "success",
                                    otp = code,
                                    message = msg,
                                    range = "",
                                    timestampSec = tsSec,
                                    smsKey = key
                                )
                            )
                        )
                    }
                    val best = candidates.maxByOrNull { it.first }?.third
                    if (best != null) {
                        return@withContext Result.success(best)
                    }
                }
            }

            if (System.currentTimeMillis() - startMs >= timeoutMs) {
                break
            }
            delay(350L)
        }

        val fallbackCountry = CountryFlagHelper.countryNameFor("", cleanTarget)
        Result.success(
            SmsLyticNumberData(
                id = System.currentTimeMillis(),
                number = "+$cleanTarget",
                fullNumber = "+$cleanTarget",
                noPlusNumber = cleanTarget,
                country = fallbackCountry,
                dialCode = CountryFlagHelper.dialCodeFor(fallbackCountry, cleanTarget),
                operator = "Facebook",
                status = "pending",
                otp = "",
                message = "",
                range = ""
            )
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

    private fun isFacebookService(name: String): Boolean {
        val lower = name.trim().lowercase()
        return lower == "facebook" || lower == "fb" || lower == "face" || lower.contains("facebook") || lower.contains("meta")
    }

    private fun isFacebookMessage(text: String): Boolean {
        val lower = text.lowercase()
        return lower.contains("facebook") || lower.contains("fb-") || lower.contains("fb code") || lower.contains("meta")
    }

    private fun parseConsoleTimestampSec(obj: JSONObject): Long {
        val keys = listOf("time", "ts", "timestamp", "created_at", "date", "datetime")
        for (k in keys) {
            if (!obj.has(k) || obj.isNull(k)) continue
            val asLong = obj.optLong(k, 0L)
            if (asLong > 0L) {
                return if (asLong > 10_000_000_000L) asLong / 1000L else asLong
            }
            val rawStr = obj.optString(k, "").trim()
            if (rawStr.isEmpty()) continue
            val parsedNum = rawStr.toLongOrNull()
            if (parsedNum != null && parsedNum > 0L) {
                return if (parsedNum > 10_000_000_000L) parsedNum / 1000L else parsedNum
            }
            val parsedDateSec = parseDateStringToEpochSec(rawStr)
            if (parsedDateSec > 0L) return parsedDateSec
        }
        return 0L
    }

    private fun parseDateStringToEpochSec(raw: String): Long {
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd HH:mm:ss",
            "dd-MM-yyyy HH:mm:ss",
            "yyyy/MM/dd HH:mm:ss"
        )
        for (pattern in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US)
                sdf.timeZone = TimeZone.getTimeZone("UTC")
                val dt = sdf.parse(raw)
                if (dt != null) return dt.time / 1000L
            } catch (_: Throwable) {
            }
        }
        return 0L
    }

    private fun normalizeUnixSeconds(raw: Long): Long {
        if (raw <= 0L) return System.currentTimeMillis() / 1000L
        return if (raw > 10_000_000_000L) raw / 1000L else raw
    }

    companion object {
        private const val BASE_URL = "https://api.2oo9.cloud/MXS47FLFX0U/tness/@public/api"
    }
}
