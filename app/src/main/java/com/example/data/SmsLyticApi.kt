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
    val timestampSec: Long = 0L
)

class SmsLyticApi {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val apiKey = "SmSLytic_6303d3510067ab47b5fabb103b99ff1d0f7db0dd"

    private suspend fun executeGet(pathWithQuery: String): Result<JSONObject> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("$BASE_URL$pathWithQuery")
                .header("mapikey", apiKey)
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
                .header("mapikey", apiKey)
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

    suspend fun fetchActiveRanges(): Result<List<SmsLyticRangeItem>> = withContext(Dispatchers.IO) {
        val res = executeGet("/active-ranges")
        res.onFailure { return@withContext Result.failure(it) }
        val root = res.getOrNull() ?: return@withContext Result.failure(Exception("Invalid response"))
        val dataObj = root.optJSONObject("data") ?: JSONObject()
        val arr = dataObj.optJSONArray("active_ranges") ?: JSONArray()

        val list = mutableListOf<SmsLyticRangeItem>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val range = item.optString("range", "").trim()
            if (range.isEmpty()) continue
            val service = item.optString("service", "").trim()
            if (!isFacebookService(service)) continue
            val tag = item.optString("tag", "Standard")
            val hits = item.optInt("hits", 0)
            val prefix = range.replace("X", "", ignoreCase = true)
            val country = CountryFlagHelper.countryNameFor(item.optString("country", ""), prefix)
            val dialCode = CountryFlagHelper.dialCodeFor(country, prefix)
            list.add(
                SmsLyticRangeItem(
                    range = range,
                    service = service.ifBlank { "Facebook" },
                    tag = tag,
                    hits = hits,
                    country = country,
                    dialCode = dialCode,
                    lastAt = System.currentTimeMillis() / 1000L,
                    flagEmoji = CountryFlagHelper.flagFor(country, prefix)
                )
            )
        }
        Result.success(list.sortedByDescending { it.hits })
    }

    suspend fun fetchLiveConsole(): Result<LiveConsoleSnapshot> = coroutineScope {
        val rangesDeferred = async { executeGet("/active-ranges") }
        val otpsDeferred = async { executeGet("/numsuccess/info") }

        val rangesRes = rangesDeferred.await()
        val otpsRes = otpsDeferred.await()

        if (rangesRes.isFailure && otpsRes.isFailure) {
            return@coroutineScope Result.failure(
                rangesRes.exceptionOrNull() ?: otpsRes.exceptionOrNull() ?: Exception("Source 2 console unavailable")
            )
        }

        val hits = mutableListOf<LiveConsoleHit>()
        var idxCounter = 1L

        // 1. Real incoming Facebook OTP hits from /numsuccess/info
        val otpsRoot = otpsRes.getOrNull()
        val otpsArr = otpsRoot?.optJSONObject("data")?.optJSONArray("otps")
        if (otpsArr != null) {
            for (i in otpsArr.length() - 1 downTo 0) {
                val obj = otpsArr.optJSONObject(i) ?: continue
                val operator = obj.optString("operator", "")
                val msg = obj.optString("otp", obj.optString("message", ""))
                if (!isFacebookService(operator) && !isFacebookMessage(msg)) continue

                val num = obj.optString("number", "").removePrefix("+")
                val range = if (num.length >= 6) "${num.take(6)}XXX" else num
                val country = CountryFlagHelper.countryNameFor(obj.optString("country", ""), num)
                val dialCode = CountryFlagHelper.dialCodeFor(country, num)
                val ts = parseCreatedAtUnixSec(obj.optString("created_at", ""))
                hits.add(
                    LiveConsoleHit(
                        id = idxCounter++,
                        ts = ts,
                        range = range,
                        service = "Facebook",
                        message = if (num.isNotBlank()) "+$num • $msg" else msg,
                        country = country,
                        dialCode = dialCode,
                        lang = "en",
                        server = "Source 2",
                        sourcePanel = 1,
                        hitCount = 1,
                        bulk = false,
                        flagEmoji = CountryFlagHelper.flagFor(country, num)
                    )
                )
            }
        }

        // 2. Active Facebook ranges with traffic hits from /active-ranges
        val rangesRoot = rangesRes.getOrNull()
        val rangesArr = rangesRoot?.optJSONObject("data")?.optJSONArray("active_ranges")
        val fbRanges = mutableListOf<SmsLyticRangeItem>()
        if (rangesArr != null) {
            for (i in 0 until rangesArr.length()) {
                val item = rangesArr.optJSONObject(i) ?: continue
                val service = item.optString("service", "").trim()
                if (!isFacebookService(service)) continue
                val range = item.optString("range", "").trim()
                if (range.isEmpty()) continue
                val tag = item.optString("tag", "Active")
                val hitCount = item.optInt("hits", 0)
                val prefix = range.replace("X", "", ignoreCase = true)
                val country = CountryFlagHelper.countryNameFor(item.optString("country", ""), prefix)
                val dialCode = CountryFlagHelper.dialCodeFor(country, prefix)
                fbRanges.add(
                    SmsLyticRangeItem(
                        range = range,
                        service = "Facebook",
                        tag = tag,
                        hits = hitCount,
                        country = country,
                        dialCode = dialCode,
                        lastAt = System.currentTimeMillis() / 1000L,
                        flagEmoji = CountryFlagHelper.flagFor(country, prefix)
                    )
                )
            }
        }

        fbRanges.sortedByDescending { it.hits }.forEach { r ->
            hits.add(
                LiveConsoleHit(
                    id = idxCounter++,
                    ts = r.lastAt,
                    range = r.range,
                    service = "Facebook",
                    message = "Facebook Traffic: ${r.hits} hits (${r.tag})",
                    country = r.country,
                    dialCode = r.dialCode,
                    lang = "en",
                    server = "Source 2",
                    sourcePanel = 1,
                    hitCount = r.hits,
                    bulk = false,
                    flagEmoji = r.flagEmoji
                )
            )
        }

        val totalTraffic = fbRanges.sumOf { it.hits }.coerceAtLeast(hits.size)
        Result.success(
            LiveConsoleSnapshot(
                hits = hits,
                total = totalTraffic,
                perMin = emptyList(),
                topRanges = fbRanges.take(5).map { it.range to it.hits },
                topCountries = fbRanges.groupBy { it.country }.map { (k, v) -> k to v.sumOf { it.hits } }.sortedByDescending { it.second }.take(5),
                maxHitId = idxCounter
            )
        )
    }

    suspend fun fetchSuccessOtpHistory(): Result<List<SmsLyticNumberData>> = withContext(Dispatchers.IO) {
        val res = executeGet("/numsuccess/info")
        res.onFailure { return@withContext Result.failure(it) }
        val root = res.getOrNull() ?: return@withContext Result.failure(Exception("Invalid response"))
        val otps = root.optJSONObject("data")?.optJSONArray("otps") ?: JSONArray()
        val list = mutableListOf<SmsLyticNumberData>()
        for (i in otps.length() - 1 downTo 0) {
            val obj = otps.optJSONObject(i) ?: continue
            val operator = obj.optString("operator", "")
            val msg = obj.optString("otp", obj.optString("message", ""))
            if (operator.isNotBlank() && !isFacebookService(operator) && !isFacebookMessage(msg)) continue
            val noPlus = obj.optString("number", "").removePrefix("+")
            if (noPlus.isBlank()) continue
            val country = CountryFlagHelper.countryNameFor(obj.optString("country", ""), noPlus)
            val dial = CountryFlagHelper.dialCodeFor(country, noPlus)
            val code = extractOtpCode(msg)
            list.add(
                SmsLyticNumberData(
                    id = obj.optString("nid", "").hashCode().toLong(),
                    number = "+$noPlus",
                    fullNumber = "+$noPlus",
                    noPlusNumber = noPlus,
                    country = country,
                    dialCode = dial,
                    operator = "Facebook",
                    status = "success",
                    otp = code,
                    message = msg,
                    range = if (noPlus.length >= 6) "${noPlus.take(6)}XXX" else noPlus,
                    timestampSec = parseCreatedAtUnixSec(obj.optString("created_at", ""))
                )
            )
        }
        Result.success(list)
    }

    suspend fun requestNumber(range: String): Result<SmsLyticNumberData> = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("range", range)
            put("is_national", false)
            put("remove_plus", false)
        }
        val res = executePost("/getnum", body)
        res.onFailure { return@withContext Result.failure(it) }
        val root = res.getOrNull() ?: return@withContext Result.failure(Exception("Invalid response"))
        val data = root.optJSONObject("data") ?: run {
            val msg = root.optString("message", "No free number available on Source 2")
            return@withContext Result.failure(Exception(msg))
        }

        val rawCandidate = data.optString("full_number", "")
            .ifBlank { data.optString("copy", "") }
            .ifBlank { data.optString("number", "") }
        val noPlusDigits = rawCandidate.filter { it.isDigit() }
        if (noPlusDigits.length < 7) {
            val msg = root.optString("message", "No free number available for $range")
            return@withContext Result.failure(Exception(msg))
        }
        val fullWithPlus = "+$noPlusDigits"
        val rawIso = data.optString("iso", "").trim()
        val rawCountry = data.optString("country", "").ifBlank { rawIso }
        val country = CountryFlagHelper.countryNameFor(rawCountry, noPlusDigits.ifBlank { range })
        val dialCode = CountryFlagHelper.dialCodeFor(country, noPlusDigits.ifBlank { range })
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
                status = data.optString("status", "pending"),
                otp = "",
                message = "",
                range = range,
                timestampSec = System.currentTimeMillis() / 1000L
            )
        )
    }

    suspend fun pollNumberOtp(numberWithoutPlus: String, waitSeconds: Int = 25): Result<SmsLyticNumberData> = withContext(Dispatchers.IO) {
        val cleanTarget = numberWithoutPlus.filter { it.isDigit() }
        if (cleanTarget.isBlank()) {
            return@withContext Result.failure(Exception("Invalid target number"))
        }
        val startMs = System.currentTimeMillis()
        val timeoutMs = (waitSeconds * 1000L).coerceAtLeast(5000L)

        while (true) {
            val res = executeGet("/numsuccess/info?number=$cleanTarget")
            res.onSuccess { root ->
                val data = root.optJSONObject("data") ?: JSONObject()
                val otps = data.optJSONArray("otps")
                if (otps != null && otps.length() > 0) {
                    for (i in otps.length() - 1 downTo 0) {
                        val item = otps.optJSONObject(i) ?: continue
                        val itemDigits = item.optString("number", "").filter { it.isDigit() }
                        val matchesNumber = itemDigits.isBlank() ||
                            itemDigits == cleanTarget ||
                            (itemDigits.length >= 7 && cleanTarget.length >= 7 &&
                                (itemDigits.endsWith(cleanTarget) || cleanTarget.endsWith(itemDigits)))
                        if (!matchesNumber) continue
                        val msg = item.optString("otp", item.optString("message", "")).trim()
                        val code = extractOtpCode(msg)
                        if (msg.isBlank() && code.isBlank()) continue
                        val country = CountryFlagHelper.countryNameFor(item.optString("country", ""), cleanTarget)
                        return@withContext Result.success(
                            SmsLyticNumberData(
                                id = System.currentTimeMillis(),
                                number = "+$cleanTarget",
                                fullNumber = "+$cleanTarget",
                                noPlusNumber = cleanTarget,
                                country = country,
                                dialCode = CountryFlagHelper.dialCodeFor(country, cleanTarget),
                                operator = item.optString("operator", "Facebook"),
                                status = "success",
                                otp = code,
                                message = msg,
                                range = "",
                                timestampSec = System.currentTimeMillis() / 1000L
                            )
                        )
                    }
                }
            }

            if (System.currentTimeMillis() - startMs >= timeoutMs) {
                break
            }
            delay(3500L)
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
        val match = Regex("""\b(\d{4,8})\b""").find(text)
        return match?.groupValues?.getOrNull(1).orEmpty().ifBlank { text.take(10) }
    }

    private fun isFacebookService(name: String): Boolean {
        val lower = name.trim().lowercase()
        return lower == "facebook" || lower == "fb" || lower.contains("facebook") || lower.contains("meta")
    }

    private fun isFacebookMessage(text: String): Boolean {
        val lower = text.lowercase()
        return lower.contains("facebook") || lower.contains("fb-") || lower.contains("fb code") || lower.contains("meta")
    }

    private fun parseCreatedAtUnixSec(createdAt: String): Long {
        if (createdAt.isBlank()) return System.currentTimeMillis() / 1000L
        return try {
            val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            (fmt.parse(createdAt.trim())?.time ?: System.currentTimeMillis()) / 1000L
        } catch (_: Throwable) {
            System.currentTimeMillis() / 1000L
        }
    }

    companion object {
        private const val BASE_URL = "https://smslytic.xyz/v1"
    }
}
