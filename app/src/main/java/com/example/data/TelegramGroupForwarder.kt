package com.example.data

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class TelegramGroupForwarder {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val forwardMutex = Mutex()
    private val recentSendTimestamps = ArrayDeque<Long>()

    @Volatile
    private var cooldownUntilMs: Long = 0L

    private val _forwardedEvents = MutableSharedFlow<Int>(extraBufferCapacity = 32)
    val forwardedEvents: SharedFlow<Int> = _forwardedEvents.asSharedFlow()

    private fun getBotTokenOrNull(): String? {
        val raw = try {
            BuildConfig.TELEGRAM_BOT_TOKEN
        } catch (_: Throwable) {
            ""
        }.trim()
        if (raw.isBlank() || raw == "YOUR_TELEGRAM_BOT_TOKEN" || raw == "null") {
            return null
        }
        return raw
    }

    fun isBotTokenConfigured(): Boolean = getBotTokenOrNull() != null

    suspend fun forwardNewConsoleHits(
        hits: List<LiveConsoleHit>,
        localStore: LocalEliteStore
    ): Result<Int> = withContext(Dispatchers.IO) {
        val botToken = getBotTokenOrNull()
            ?: return@withContext Result.failure(
                IllegalStateException("TELEGRAM_BOT_TOKEN not set in Secrets panel")
            )

        if (hits.isEmpty()) return@withContext Result.success(0)

        forwardMutex.withLock {
            val nowMs = System.currentTimeMillis()
            val nowSec = nowMs / 1000L
            val groupedByPanel = hits.groupBy { it.sourcePanel }

            groupedByPanel.forEach { (panel, panelHits) ->
                if (!localStore.isTelegramPanelSeeded(panel)) {
                    // On initial panel startup, mark old backlog hits as seen baseline
                    // and keep only up to the newest 3 hits so we never trigger a Telegram 429 flood ban.
                    val sortedPanel = panelHits.sortedBy { it.ts }
                    val cutoffIdx = (sortedPanel.size - 3).coerceAtLeast(0)
                    sortedPanel.forEachIndexed { idx, hit ->
                        val isStale = hit.ts > 0L && (nowSec - hit.ts) > 120L
                        if (isStale || idx < cutoffIdx) {
                            localStore.markTelegramHitSent(buildHitKey(hit))
                        }
                    }
                    localStore.markTelegramPanelSeeded(panel)
                }
            }

            val ordered = hits.sortedBy { it.ts }
            var pendingHits = ordered.filter { hit ->
                !localStore.isTelegramHitAlreadySent(buildHitKey(hit))
            }

            if (pendingHits.isEmpty()) {
                return@withContext Result.success(0)
            }

            // If a massive backlog suddenly appears (e.g., timestamp format upgrade), trim to newest 8
            // so the bot never floods the group or hits Telegram's 20 msg/min limit.
            if (pendingHits.size > 12) {
                val keepFrom = pendingHits.size - 8
                for (i in 0 until keepFrom) {
                    localStore.markTelegramHitSent(buildHitKey(pendingHits[i]))
                }
                pendingHits = pendingHits.drop(keepFrom)
            }

            // Respect active 429 cooldown without hammering Telegram API
            if (nowMs < cooldownUntilMs) {
                return@withContext Result.success(0)
            }

            var sentCount = 0
            var lastError: Throwable? = null
            for ((index, hit) in pendingHits.withIndex()) {
                val loopNow = System.currentTimeMillis()
                if (loopNow < cooldownUntilMs) {
                    break
                }

                // Prune timestamps older than 62 seconds from rolling window
                while (recentSendTimestamps.isNotEmpty() && loopNow - recentSendTimestamps.first() > 62_000L) {
                    recentSendTimestamps.removeFirst()
                }
                // Telegram group cap is ~20 msgs/min; pause cleanly at 18/min and resume automatically next tick
                if (recentSendTimestamps.size >= 18) {
                    break
                }

                val key = buildHitKey(hit)
                if (localStore.isTelegramHitAlreadySent(key)) continue

                val sendRes = sendHitWithFallback(botToken, hit)
                if (sendRes.isSuccess) {
                    localStore.markTelegramHitSent(key)
                    recentSendTimestamps.addLast(System.currentTimeMillis())
                    sentCount++
                    _forwardedEvents.tryEmit(1)
                    if (pendingHits.size > 1 && index < pendingHits.lastIndex) {
                        val paceDelay = if (recentSendTimestamps.size >= 12) 2600L else 1200L
                        delay(paceDelay)
                    }
                } else {
                    val err = sendRes.exceptionOrNull()
                    val msgLower = err?.message.orEmpty().lowercase()
                    if (msgLower.contains("too many requests") || msgLower.contains("retry")) {
                        // Cooldown timestamp is already set in sendTelegramMessage; pause batch cleanly
                        break
                    }
                    if (msgLower.contains("bad request") || msgLower.contains("parse") || msgLower.contains("message is too long")) {
                        // Isolate single malformed message so it never jams newer live codes
                        localStore.markTelegramHitSent(key)
                        continue
                    }
                    lastError = err
                    break
                }
            }

            if (sentCount == 0 && lastError != null) {
                Result.failure(lastError)
            } else {
                Result.success(sentCount)
            }
        }
    }

    private suspend fun sendHitWithFallback(
        botToken: String,
        hit: LiveConsoleHit
    ): Result<Unit> {
        // Attempt 1: Full Premium <tg-emoji> tags + button icon_custom_emoji_id + button style
        val premiumText = formatHitForTelegram(hit, usePremiumEmoji = true)
        val firstRes = sendTelegramMessage(
            botToken = botToken,
            chatId = TARGET_TELEGRAM_GROUP_ID,
            htmlText = premiumText,
            useButtonCustomEmoji = true,
            useButtonStyle = true
        )
        if (firstRes.isSuccess) return firstRes

        val err1 = firstRes.exceptionOrNull()?.message.orEmpty().lowercase()
        val isRichRejection = err1.contains("emoji") ||
            err1.contains("document_invalid") ||
            err1.contains("custom_emoji") ||
            err1.contains("entity") ||
            err1.contains("parse") ||
            err1.contains("style") ||
            err1.contains("icon") ||
            err1.contains("button")
        if (!isRichRejection) return firstRes

        // Attempt 2: Standard Unicode emojis while preserving button colors
        val fallbackText = formatHitForTelegram(hit, usePremiumEmoji = false)
        val secondRes = sendTelegramMessage(
            botToken = botToken,
            chatId = TARGET_TELEGRAM_GROUP_ID,
            htmlText = fallbackText,
            useButtonCustomEmoji = false,
            useButtonStyle = true
        )
        if (secondRes.isSuccess) return secondRes

        val err2 = secondRes.exceptionOrNull()?.message.orEmpty().lowercase()
        if (err2.contains("style") || err2.contains("button") || err2.contains("reply_markup")) {
            return sendTelegramMessage(
                botToken = botToken,
                chatId = TARGET_TELEGRAM_GROUP_ID,
                htmlText = fallbackText,
                useButtonCustomEmoji = false,
                useButtonStyle = false
            )
        }
        return secondRes
    }

    private suspend fun sendTelegramMessage(
        botToken: String,
        chatId: String,
        htmlText: String,
        useButtonCustomEmoji: Boolean,
        useButtonStyle: Boolean
    ): Result<Unit> {
        val botButton = JSONObject().apply {
            put("text", if (useButtonCustomEmoji) "Bot" else "👁 Bot")
            put("url", BOT_LINK_URL)
            if (useButtonCustomEmoji) {
                put("icon_custom_emoji_id", BOT_BUTTON_EMOJI_ID)
            }
            if (useButtonStyle) {
                // Telegram Bot API supports "primary" (blue), "success" (green), "danger" (red)
                put("style", "primary")
            }
        }
        val channelButton = JSONObject().apply {
            put("text", if (useButtonCustomEmoji) "Channel" else "☄️ Channel")
            put("url", CHANNEL_LINK_URL)
            if (useButtonCustomEmoji) {
                put("icon_custom_emoji_id", CHANNEL_BUTTON_EMOJI_ID)
            }
            if (useButtonStyle) {
                put("style", "success")
            }
        }

        val replyMarkup = JSONObject().apply {
            put(
                "inline_keyboard",
                JSONArray().apply {
                    put(
                        JSONArray().apply {
                            put(botButton)
                            put(channelButton)
                        }
                    )
                }
            )
        }

        val payload = JSONObject().apply {
            put("chat_id", chatId)
            put("text", htmlText)
            put("parse_mode", "HTML")
            put("disable_web_page_preview", true)
            put("reply_markup", replyMarkup)
        }

        for (attempt in 0..1) {
            try {
                val req = Request.Builder()
                    .url("https://api.telegram.org/bot$botToken/sendMessage")
                    .post(payload.toString().toRequestBody(jsonMediaType))
                    .build()

                client.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    val json = runCatching { JSONObject(raw) }.getOrNull()
                    val ok = json?.optBoolean("ok", false) == true
                    if (resp.isSuccessful && ok) {
                        cooldownUntilMs = 0L
                        return Result.success(Unit)
                    }
                    val errCode = json?.optInt("error_code", resp.code) ?: resp.code
                    val desc = json?.optString("description").orEmpty().ifBlank { "Telegram HTTP ${resp.code}" }
                    if (errCode == 429) {
                        val retryAfterSec = json?.optJSONObject("parameters")?.optInt("retry_after", 10) ?: 10
                        cooldownUntilMs = System.currentTimeMillis() + (retryAfterSec.coerceIn(2, 180) + 2) * 1000L
                        return Result.failure(Exception(desc))
                    }
                    if (resp.code in 500..599 && attempt == 0) {
                        delay(700L)
                        return@use
                    }
                    return Result.failure(Exception(desc))
                }
            } catch (e: Exception) {
                if (attempt == 1) {
                    return Result.failure(e)
                }
                delay(500L)
            }
        }
        return Result.failure(Exception("Telegram send failed"))
    }

    private fun buildHitKey(hit: LiveConsoleHit): String {
        return "p${hit.sourcePanel}|${hit.ts}|${hit.number.trim()}|${hit.range.trim()}|${hit.message.trim()}"
    }

    private fun formatHitForTelegram(
        hit: LiveConsoleHit,
        usePremiumEmoji: Boolean
    ): String {
        val seed = hit.dialCode.ifBlank { hit.number.ifBlank { hit.range } }
        val country = CountryFlagHelper.countryNameFor(hit.country, seed)
        val dial = CountryFlagHelper.dialCodeFor(country, seed)
        val iso = CountryFlagHelper.isoCodeFor(country, dial.ifBlank { seed })
        val stdFlag = CountryFlagHelper.flagFor(country, dial.ifBlank { seed })

        val cornerLeftToken = renderCustomEmoji(HEADER_CORNER_EMOJI_ID, "🎙", usePremiumEmoji)
        val centerTitleToken = renderSnMethodBanner(usePremiumEmoji)
        val panelRightToken = when (hit.sourcePanel) {
            0 -> "1️⃣"
            1 -> renderCustomEmoji(PANEL_2_EMOJI_ID, "2️⃣", usePremiumEmoji)
            else -> renderCustomEmoji(PANEL_3_EMOJI_ID, "3️⃣", usePremiumEmoji)
        }
        val flagToken = renderFlagEmoji(iso, stdFlag, usePremiumEmoji)
        val fbToken = renderCustomEmoji(FB_EMOJI_ID, "📱", usePremiumEmoji)
        val codeToken = renderCustomEmoji(CODE_EMOJI_ID, "💬", usePremiumEmoji)
        val toolsToken = renderCustomEmoji(TOOLS_EMOJI_ID, "🌧️", usePremiumEmoji)

        val displayNumber = hit.number.trim().ifBlank { hit.range.trim() }.let { raw ->
            when {
                raw.isBlank() -> "—"
                raw.startsWith("+") -> raw
                raw.first().isDigit() -> "+$raw"
                else -> raw
            }
        }

        val otpCode = hit.otpCode.trim().ifBlank { extractOtpCode(hit.message) }
        val displayCode = otpCode.ifBlank { hit.message.trim() }.ifBlank { "—" }

        return buildString {
            // Top header line: Left corner mic emoji + spacing + Right corner Panel 1 / 2 / 3 badge
            append(cornerLeftToken)
            append("\u2003".repeat(11))
            append(panelRightToken)
            append("\n")

            // Box 1: SN METHOD letter emojis banner
            append("<blockquote>")
            append(centerTitleToken)
            append("</blockquote>\n\n")

            // Box 2: Country Flag + Country Name + (ISO)
            append("<blockquote>")
            append(flagToken)
            append(" <b>").append(escapeHtml(country)).append("</b>")
            append(" (<code>").append(escapeHtml(iso)).append("</code>)")
            append("</blockquote>\n\n")

            // Box 3: Facebook Number + OTP Code
            append("<blockquote>")
            append(fbToken)
            append(" <b>Fb</b> : <code>").append(escapeHtml(displayNumber)).append("</code>\n")
            append(codeToken)
            append(" <b>Code</b> : <code>").append(escapeHtml(displayCode)).append("</code>")
            append("</blockquote>\n\n")

            // Box 4: E lite Tools footer badge
            append("<blockquote>")
            append(toolsToken)
            append(" <b>E lite Tools</b>")
            append("</blockquote>")
        }
    }

    private fun renderFlagEmoji(
        iso: String,
        fallbackFlag: String,
        usePremiumEmoji: Boolean
    ): String {
        val emojiId = COUNTRY_PREMIUM_EMOJI_IDS[iso.uppercase()]
        return if (usePremiumEmoji && !emojiId.isNullOrBlank()) {
            """<tg-emoji emoji-id="$emojiId">${escapeHtml(fallbackFlag)}</tg-emoji>"""
        } else {
            escapeHtml(fallbackFlag)
        }
    }

    private fun renderCustomEmoji(
        emojiId: String,
        fallbackEmoji: String,
        usePremiumEmoji: Boolean
    ): String {
        return if (usePremiumEmoji) {
            """<tg-emoji emoji-id="$emojiId">$fallbackEmoji</tg-emoji>"""
        } else {
            fallbackEmoji
        }
    }

    private fun renderSnMethodBanner(usePremiumEmoji: Boolean): String {
        if (!usePremiumEmoji) return "<b>SN METHOD</b>"
        val snPart = SN_LETTER_EMOJI_IDS.joinToString("") { id ->
            """<tg-emoji emoji-id="$id">🔤</tg-emoji>"""
        }
        val methodPart = METHOD_LETTER_EMOJI_IDS.joinToString("") { id ->
            """<tg-emoji emoji-id="$id">🔤</tg-emoji>"""
        }
        return "$snPart $methodPart"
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

    private fun escapeHtml(raw: String): String {
        return raw
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
    }

    companion object {
        val shared: TelegramGroupForwarder by lazy { TelegramGroupForwarder() }

        const val TARGET_TELEGRAM_GROUP_ID = "-1004412525898"
        const val BOT_LINK_URL = "https://t.me/Thrrepole_X_bot"
        const val CHANNEL_LINK_URL = "https://t.me/Income_method_bd"

        private const val HEADER_CORNER_EMOJI_ID = "5355102594886833928"
        private const val PANEL_2_EMOJI_ID = "5355186458418257716"
        private const val PANEL_3_EMOJI_ID = "5352867219028091093"
        private const val FB_EMOJI_ID = "5246919949317872877"
        private const val CODE_EMOJI_ID = "5337302974806922068"
        private const val TOOLS_EMOJI_ID = "5267456597436699660"
        private const val BOT_BUTTON_EMOJI_ID = "5267041999948653482"
        private const val CHANNEL_BUTTON_EMOJI_ID = "5224607267797606837"

        private val SN_LETTER_EMOJI_IDS = listOf(
            "5434018732005412781", // S
            "5429377452906398156"  // N
        )

        private val METHOD_LETTER_EMOJI_IDS = listOf(
            "5429523155376950535", // M
            "5386800802151025866", // E
            "5433670878309139413", // T
            "5422604083322176565", // H
            "5431554494519329784", // O
            "5386426160743729289"  // D
        )

        private val COUNTRY_PREMIUM_EMOJI_IDS = mapOf(
            "BO" to "5433609855413794108",
            "BJ" to "5433838931789492934",
            "BD" to "5433854239052935880",
            "LS" to "5431620340662940910",
            "IL" to "5433810168393511493",
            "GH" to "5434041611296192616",
            "GN" to "5434115081006756195",
            "MM" to "5433666360003540231",
            "CM" to "5433774971136521802",
            "CD" to "5431703839122141424",
            "ET" to "5433804408842368654",
            "SG" to "5431588626624427422",
            "KG" to "5433652375590025431",
            "MA" to "5434012796360604182",
            "VE" to "5434009132753499322",
            "LK" to "5431755073787016798",
            "SN" to "5434001565021123877",
            "SL" to "5433691077540330355",
            "ZW" to "5433735143904786332",
            "TG" to "5433772127868172193",
            "SY" to "5433910876786670092"
        )
    }
}
