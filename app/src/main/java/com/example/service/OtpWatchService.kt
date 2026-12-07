package com.example.service

import android.app.ActivityManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.ArzenSmsApi
import com.example.data.Cloud2009Api
import com.example.data.CountryFlagHelper
import com.example.data.LiveConsoleSnapshot
import com.example.data.LocalEliteStore
import com.example.data.NumberHistoryEntry
import com.example.data.OtpWatchTargetRecord
import com.example.data.SmsLyticApi
import com.example.data.TelegramGroupForwarder
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

data class OtpWatchEvent(
    val noPlusNumber: String,
    val fullNumber: String,
    val otp: String,
    val message: String,
    val status: String
)

class OtpWatchService : Service() {

    private val serviceExceptionHandler = CoroutineExceptionHandler { _, _ -> }
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + serviceExceptionHandler)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val activeNumbers = ConcurrentHashMap<String, String>() // noPlus -> fullNumber

    private val arzenApi by lazy { ArzenSmsApi() }
    private val smsLyticApi by lazy { SmsLyticApi() }
    private val cloud2009Api by lazy { Cloud2009Api() }
    private val localStore by lazy { LocalEliteStore.getInstance(applicationContext) }
    private var wakeLock: PowerManager.WakeLock? = null
    @Volatile
    private var keepAliveLabel: String = ""
    @Volatile
    private var telegramBridgeActive: Boolean = false
    private var telegramBridgeJob: Job? = null
    @Volatile
    private var isForegroundActive: Boolean = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureNotificationChannels()
        // Always satisfy startForeground contract immediately if started via startForegroundService
        if (!isForegroundActive) {
            refreshForegroundNotification()
        }

        val action = intent?.action.orEmpty()
        when (action) {
            ACTION_START_TELEGRAM_BRIDGE -> {
                if (localStore.telegramForwardEnabled.value && TelegramGroupForwarder.shared.isBotTokenConfigured()) {
                    telegramBridgeActive = true
                    acquireWakeLock()
                    ensureTelegramBridgeLoop()
                    refreshForegroundNotification()
                    _isRunning.value = true
                    return START_STICKY
                }
                if (activeJobs.isEmpty() && keepAliveLabel.isBlank() && !telegramBridgeActive) {
                    _isRunning.value = false
                    launchRequested = false
                    releaseWakeLock()
                    stopForegroundCompat()
                    stopSelf()
                    return START_NOT_STICKY
                }
                return START_STICKY
            }
            ACTION_STOP_TELEGRAM_BRIDGE -> {
                telegramBridgeActive = false
                _isTelegramBridgeRunning.value = false
                telegramBridgeJob?.cancel()
                telegramBridgeJob = null
                if (activeJobs.isEmpty() && keepAliveLabel.isBlank()) {
                    _isRunning.value = false
                    launchRequested = false
                    releaseWakeLock()
                    stopForegroundCompat()
                    stopSelf()
                    return START_NOT_STICKY
                }
                refreshForegroundNotification()
                return START_STICKY
            }
            ACTION_STOP -> {
                keepAliveLabel = ""
                activeJobs.values.forEach { it.cancel() }
                activeJobs.clear()
                activeNumbers.clear()
                _watchedNumbers.value = emptySet()
                runCatching { localStore.clearWatchTargets() }
                if (telegramBridgeActive && localStore.telegramForwardEnabled.value && TelegramGroupForwarder.shared.isBotTokenConfigured()) {
                    ensureTelegramBridgeLoop()
                    refreshForegroundNotification()
                    _isRunning.value = true
                    return START_STICKY
                }
                _isRunning.value = false
                launchRequested = false
                releaseWakeLock()
                stopForegroundCompat()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_FINISH_CREATION_KEEP_WATCHERS -> {
                keepAliveLabel = ""
                if (activeNumbers.isEmpty() && !telegramBridgeActive) {
                    _watchedNumbers.value = emptySet()
                    _isRunning.value = false
                    launchRequested = false
                    releaseWakeLock()
                    stopForegroundCompat()
                    stopSelf()
                    return START_NOT_STICKY
                } else {
                    refreshForegroundNotification()
                    _isRunning.value = true
                    return START_STICKY
                }
            }
            ACTION_KEEP_ALIVE -> {
                keepAliveLabel = intent?.getStringExtra(EXTRA_RANGE).orEmpty().ifBlank { "Account Creation Active" }
                acquireWakeLock()
                refreshForegroundNotification()
                _isRunning.value = true
                return START_STICKY
            }
            ACTION_STOP_NUMBER -> {
                val targetNoPlus = intent?.getStringExtra(EXTRA_NO_PLUS_NUMBER)
                    .orEmpty()
                    .filter { it.isDigit() }
                if (targetNoPlus.isNotBlank()) {
                    activeJobs.remove(targetNoPlus)?.cancel()
                    activeNumbers.remove(targetNoPlus)
                    _watchedNumbers.value = activeNumbers.keys.toSet()
                    runCatching { localStore.removeWatchTarget(targetNoPlus) }
                }
                if (activeJobs.isEmpty() && keepAliveLabel.isBlank() && !telegramBridgeActive) {
                    _isRunning.value = false
                    launchRequested = false
                    releaseWakeLock()
                    stopForegroundCompat()
                    stopSelf()
                    return START_NOT_STICKY
                } else {
                    refreshForegroundNotification()
                    return START_STICKY
                }
            }
            "" -> {
                // Service restarted by OS via START_STICKY: resume watch targets & Telegram live bridge
                val saved = runCatching { localStore.loadWatchTargets() }.getOrDefault(emptyList())
                val shouldRunBridge = localStore.telegramForwardEnabled.value &&
                    TelegramGroupForwarder.shared.isBotTokenConfigured()
                if (saved.isEmpty() && !shouldRunBridge) {
                    _isRunning.value = false
                    releaseWakeLock()
                    stopForegroundCompat()
                    stopSelf()
                    return START_NOT_STICKY
                }
                acquireWakeLock()
                saved.forEach { rec ->
                    startTargetWatch(rec, persist = false)
                }
                if (shouldRunBridge) {
                    telegramBridgeActive = true
                    ensureTelegramBridgeLoop()
                }
                refreshForegroundNotification()
                _isRunning.value = true
                return START_STICKY
            }
        }

        val numberId = intent?.getLongExtra(EXTRA_NUMBER_ID, 0L) ?: 0L
        val rentalId = intent?.getStringExtra(EXTRA_RENTAL_ID).orEmpty()
        val fullNumber = intent?.getStringExtra(EXTRA_FULL_NUMBER).orEmpty()
        val noPlusNumber = intent?.getStringExtra(EXTRA_NO_PLUS_NUMBER).orEmpty()
            .ifBlank { fullNumber.filter { it.isDigit() } }
        val sourcePanel = intent?.getIntExtra(EXTRA_SOURCE_PANEL, 0) ?: 0
        val range = intent?.getStringExtra(EXTRA_RANGE).orEmpty()
        val country = intent?.getStringExtra(EXTRA_COUNTRY).orEmpty()
        val dial = intent?.getStringExtra(EXTRA_DIAL).orEmpty()
        val keepExisting = intent?.getBooleanExtra(EXTRA_KEEP_EXISTING, false) ?: false
        val nowMs = System.currentTimeMillis()
        val rawExpMs = intent?.getLongExtra(EXTRA_EXPIRES_AT_MS, 0L) ?: 0L
        val expiresAtMs = if (rawExpMs > nowMs) rawExpMs else nowMs + 1_200_000L

        if (fullNumber.isBlank() && noPlusNumber.isBlank()) {
            if (activeJobs.isEmpty() && keepAliveLabel.isBlank()) {
                _isRunning.value = false
                releaseWakeLock()
                stopForegroundCompat()
                stopSelf()
                return START_NOT_STICKY
            }
            return START_STICKY
        }

        if (!keepExisting && action == ACTION_START) {
            activeJobs.values.forEach { it.cancel() }
            activeJobs.clear()
            activeNumbers.clear()
            _watchedNumbers.value = emptySet()
            runCatching { localStore.clearWatchTargets() }
        }

        val record = OtpWatchTargetRecord(
            numberId = numberId,
            rentalId = rentalId,
            fullNumber = fullNumber.ifBlank { "+$noPlusNumber" },
            noPlusNumber = noPlusNumber,
            sourcePanel = sourcePanel,
            range = range,
            country = country,
            dial = dial,
            createdAtMs = nowMs,
            expiresAtMs = expiresAtMs
        )
        startTargetWatch(record, persist = true)
        acquireWakeLock()
        refreshForegroundNotification()
        _isRunning.value = true
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (activeNumbers.isNotEmpty() || keepAliveLabel.isNotBlank()) {
            refreshForegroundNotification()
        }
        super.onTaskRemoved(rootIntent)
    }

    private fun acquireWakeLock() {
        runCatching {
            val wl = wakeLock ?: run {
                val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
                pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Elite::OtpWatchWakeLock").apply {
                    setReferenceCounted(false)
                }.also { wakeLock = it }
            }
            if (!wl.isHeld) {
                wl.acquire(1_260_000L)
            }
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        }
    }

    private fun startTargetWatch(record: OtpWatchTargetRecord, persist: Boolean) {
        val cleanNoPlus = record.noPlusNumber.filter { it.isDigit() }
        if (cleanNoPlus.isBlank()) return
        if (persist) {
            localStore.saveWatchTarget(record)
        }
        activeJobs.remove(cleanNoPlus)?.cancel()
        activeNumbers[cleanNoPlus] = record.fullNumber
        _watchedNumbers.value = activeNumbers.keys.toSet()
        val job = serviceScope.launch {
            runOtpPollLoop(
                numberId = record.numberId,
                rentalId = record.rentalId,
                fullNumber = record.fullNumber,
                noPlusNumber = cleanNoPlus,
                sourcePanel = record.sourcePanel,
                range = record.range,
                country = record.country,
                dial = record.dial,
                createdAtMs = record.createdAtMs,
                expiresAtMs = record.expiresAtMs
            )
        }
        activeJobs[cleanNoPlus] = job
    }

    private fun ensureTelegramBridgeLoop() {
        if (telegramBridgeJob?.isActive == true) return
        _isTelegramBridgeRunning.value = true
        telegramBridgeJob = serviceScope.launch {
            try {
                while (isActive && telegramBridgeActive && localStore.telegramForwardEnabled.value) {
                    acquireWakeLock()
                    try {
                        if (!TelegramGroupForwarder.shared.isBotTokenConfigured()) {
                            _telegramBridgeError.value = "Add TELEGRAM_BOT_TOKEN in Secrets panel"
                            delay(4000L)
                            continue
                        }
                        coroutineScope {
                            val p1Deferred = if (arzenApi.isApiKeyConfigured()) {
                                async { arzenApi.fetchConsoleAndMonitor() }
                            } else null
                            val p2Deferred = async { smsLyticApi.fetchLiveConsole() }
                            val p3Deferred = async { cloud2009Api.fetchLiveConsole() }

                            val p1Pair = p1Deferred?.await()?.getOrNull()
                            val p2Snap = p2Deferred.await().getOrNull()
                            val p3Snap = p3Deferred.await().getOrNull()
                            if (p1Pair != null) {
                                _panel1ConsoleFlow.value = p1Pair.first
                            }
                            if (p2Snap != null) {
                                _panel2ConsoleFlow.value = p2Snap
                            }
                            if (p3Snap != null) {
                                _panel3ConsoleFlow.value = p3Snap
                            }
                            val p1TelegramHits = p1Pair?.second.orEmpty()
                            val combined = (p1TelegramHits + p2Snap?.hits.orEmpty() + p3Snap?.hits.orEmpty())
                                .sortedBy { it.ts }
                            if (combined.isNotEmpty()) {
                                val res = TelegramGroupForwarder.shared.forwardNewConsoleHits(combined, localStore)
                                res.onSuccess {
                                    _telegramBridgeError.value = null
                                }.onFailure { err ->
                                    _telegramBridgeError.value = err.message ?: "Telegram forward failed"
                                }
                            }
                        }
                    } catch (t: Throwable) {
                        _telegramBridgeError.value = t.message
                    }
                    delay(2500L)
                }
            } finally {
                _isTelegramBridgeRunning.value = false
            }
        }
    }

    private fun refreshForegroundNotification() {
        val count = activeNumbers.size
        val preview = activeNumbers.values.firstOrNull().orEmpty()
        val title = when {
            count == 1 -> "E lite Running • $preview"
            count > 1 -> "E lite Running • Watching $count numbers"
            keepAliveLabel.isNotBlank() -> "E lite Running • $keepAliveLabel"
            telegramBridgeActive -> "E lite Live • Panel 1, 2 & 3 → TG Active"
            else -> "E lite Running • Background OTP Active"
        }
        val notification = buildWatchingNotification(title)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID_WATCH,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                )
            } else {
                startForeground(NOTIFICATION_ID_WATCH, notification)
            }
            isForegroundActive = true
        }
    }

    private suspend fun runOtpPollLoop(
        numberId: Long,
        rentalId: String,
        fullNumber: String,
        noPlusNumber: String,
        sourcePanel: Int,
        range: String,
        country: String,
        dial: String,
        createdAtMs: Long,
        expiresAtMs: Long
    ) {
        val minOtpTsSec = ((createdAtMs / 1000L) - 5L).coerceAtLeast(0L)
        val effectiveDeadlineMs = if (expiresAtMs > System.currentTimeMillis()) expiresAtMs else System.currentTimeMillis() + 1_200_000L
        while (serviceScope.isActive && System.currentTimeMillis() < effectiveDeadlineMs) {
            try {
                if (sourcePanel == 0 && (rentalId.isNotBlank() || numberId > 0L || noPlusNumber.isNotBlank())) {
                    val updated = arzenApi.pollNumberOtp(
                        rentalId = rentalId,
                        numberId = numberId,
                        noPlusNumber = noPlusNumber,
                        waitSeconds = 12
                    ).getOrNull()
                    if (updated != null) {
                        val cleanOtp = updated.otp.trim()
                            .takeUnless { it.equals("null", true) || it.equals("undefined", true) }
                            .orEmpty()
                        val cleanMsg = updated.message.trim()
                            .takeUnless { it.equals("null", true) || it.equals("undefined", true) }
                            .orEmpty()
                        val extractedOtp = cleanOtp.ifBlank {
                            Regex("""\b(\d{4,8})\b""").find(cleanMsg)?.groupValues?.getOrNull(1).orEmpty()
                        }
                        if (extractedOtp.isNotBlank()) {
                            if (System.currentTimeMillis() >= effectiveDeadlineMs) {
                                localStore.markCreatedAccountExpired(noPlusNumber)
                                break
                            }
                            onOtpFound(
                                noPlusNumber = noPlusNumber,
                                fullNumber = fullNumber,
                                sourcePanel = 0,
                                range = range.ifBlank { updated.range },
                                country = country.ifBlank { updated.country },
                                dial = dial.ifBlank { updated.dial },
                                otp = extractedOtp,
                                message = cleanMsg,
                                status = updated.status
                            )
                            return
                        }
                        if (updated.status != "pending" && updated.status != "waiting" && updated.status != "success") {
                            localStore.markCreatedAccountExpired(noPlusNumber, updated.status.replaceFirstChar { it.uppercase() })
                            _liveOtpEvents.tryEmit(
                                OtpWatchEvent(
                                    noPlusNumber = noPlusNumber,
                                    fullNumber = fullNumber,
                                    otp = "",
                                    message = updated.message,
                                    status = updated.status
                                )
                            )
                            break
                        }
                    }
                    delay(1200L)
                } else {
                    val updatedSl = if (sourcePanel == 1) {
                        smsLyticApi.pollNumberOtp(
                            numberWithoutPlus = noPlusNumber,
                            waitSeconds = 15,
                            ignoreKeys = emptySet(),
                            minTimestampSec = minOtpTsSec
                        ).getOrNull()
                    } else {
                        cloud2009Api.pollNumberOtp(
                            numberWithoutPlus = noPlusNumber,
                            waitSeconds = 15,
                            ignoreKeys = emptySet(),
                            minTimestampSec = minOtpTsSec
                        ).getOrNull()
                    }
                    val cleanSlOtp = updatedSl?.otp?.trim()
                        ?.takeUnless { it.equals("null", true) || it.equals("undefined", true) }
                        .orEmpty()
                    val cleanSlMsg = updatedSl?.message?.trim()
                        ?.takeUnless { it.equals("null", true) || it.equals("undefined", true) }
                        .orEmpty()
                    if (updatedSl != null && cleanSlOtp.isNotBlank()) {
                        if (System.currentTimeMillis() >= effectiveDeadlineMs) {
                            localStore.markCreatedAccountExpired(noPlusNumber)
                            break
                        }
                        onOtpFound(
                            noPlusNumber = noPlusNumber,
                            fullNumber = fullNumber,
                            sourcePanel = sourcePanel,
                            range = range.ifBlank { updatedSl.range },
                            country = country.ifBlank { updatedSl.country },
                            dial = dial.ifBlank { updatedSl.dialCode },
                            otp = cleanSlOtp,
                            message = cleanSlMsg,
                            status = updatedSl.status
                        )
                        return
                    }
                    delay(150L)
                }
            } catch (_: Throwable) {
                delay(500L)
            }
        }
        if (System.currentTimeMillis() >= effectiveDeadlineMs) {
            localStore.markCreatedAccountExpired(noPlusNumber)
        }
        finishSingleWatch(noPlusNumber)
    }

    private fun onOtpFound(
        noPlusNumber: String,
        fullNumber: String,
        sourcePanel: Int,
        range: String,
        country: String,
        dial: String,
        otp: String,
        message: String,
        status: String
    ) {
        val cleanOtp = otp.trim()
            .takeUnless { it.equals("null", true) || it.equals("undefined", true) }
            .orEmpty()
        if (cleanOtp.isBlank()) return
        val cleanMessage = message.trim()
            .takeUnless { it.equals("null", true) || it.equals("undefined", true) }
            .orEmpty()

        // 1. Save pending auto-copy OTP so even if Android 10+ limits background clipboard, ON_RESUME copies immediately
        localStore.savePendingAutoCopyOtp(otp = cleanOtp, fullNumber = fullNumber, alreadyCopied = false)
        localStore.updateCreatedAccountOtp(noPlusNumber = noPlusNumber, otp = cleanOtp, status = "OTP Ready")

        // 2. Persist directly into history so OTP stays saved even if MainActivity was exited
        val cleanCountry = CountryFlagHelper.countryNameFor(country, noPlusNumber.ifBlank { range })
        val cleanDial = dial.takeIf { it.isNotBlank() }?.let {
            if (it.startsWith("+")) it else "+$it"
        } ?: CountryFlagHelper.dialCodeFor(cleanCountry, noPlusNumber.ifBlank { range })
        val flag = CountryFlagHelper.flagFor(cleanCountry, cleanDial.ifBlank { noPlusNumber })
        localStore.recordNumberHistory(
            NumberHistoryEntry(
                id = "${sourcePanel}_$noPlusNumber",
                number = fullNumber,
                country = cleanCountry,
                dialCode = cleanDial,
                flagEmoji = flag,
                otp = cleanOtp,
                message = cleanMessage,
                range = range,
                sourceLabel = "Source ${sourcePanel + 1}",
                timestampSec = System.currentTimeMillis() / 1000L
            )
        )

        // 3. Attempt direct clipboard copy immediately (works in foreground & background where OS permits)
        mainHandler.post {
            runCatching {
                val clipboard = applicationContext.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("Facebook OTP", cleanOtp))
            }
        }

        // 4. Emit to ViewModel if active in foreground
        _liveOtpEvents.tryEmit(
            OtpWatchEvent(
                noPlusNumber = noPlusNumber,
                fullNumber = fullNumber,
                otp = cleanOtp,
                message = cleanMessage,
                status = status
            )
        )

        // 5. Show high-priority OTP ready notification with tap-to-copy action
        showOtpReadyNotification(otp = cleanOtp, fullNumber = fullNumber, noPlusNumber = noPlusNumber)

        finishSingleWatch(noPlusNumber)
    }

    private fun finishSingleWatch(noPlusNumber: String) {
        activeJobs.remove(noPlusNumber)
        activeNumbers.remove(noPlusNumber)
        _watchedNumbers.value = activeNumbers.keys.toSet()
        localStore.removeWatchTarget(noPlusNumber)
        if (activeJobs.isEmpty() && keepAliveLabel.isBlank() && !telegramBridgeActive) {
            _isRunning.value = false
            launchRequested = false
            releaseWakeLock()
            stopForegroundCompat()
            stopSelf()
        } else {
            refreshForegroundNotification()
        }
    }

    private fun ensureNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            // Remove any prior channels that might have carried default system sound
            runCatching { nm.deleteNotificationChannel("elite_otp_watch") }
            runCatching { nm.deleteNotificationChannel("elite_otp_ready") }

            val watchChannel = NotificationChannel(
                CHANNEL_WATCH,
                "OTP Auto-Monitor (Silent)",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps checking for your Facebook OTP silently in the background"
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            }
            val readyChannel = NotificationChannel(
                CHANNEL_READY,
                "OTP Received (Silent)",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Silently notifies and auto-copies your OTP as soon as it arrives"
                setSound(null, null)
                enableVibration(false)
                setShowBadge(true)
            }
            nm.createNotificationChannel(watchChannel)
            nm.createNotificationChannel(readyChannel)
        }
    }

    private fun buildWatchingNotification(title: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            this,
            101,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_WATCH)
            .setSmallIcon(R.drawable.ic_stat_elite)
            .setContentTitle(title)
            .setContentText("Background OTP auto-copy active even if you leave E lite")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setSound(null)
            .setVibrate(null)
            .setContentIntent(pi)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun showOtpReadyNotification(otp: String, fullNumber: String, noPlusNumber: String) {
        val reqCode = (noPlusNumber.hashCode() and 0x7FFF) + 200
        val copyIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_COPY_OTP, otp)
            putExtra(EXTRA_FULL_NUMBER, fullNumber)
        }
        val pi = PendingIntent.getActivity(
            this,
            reqCode,
            copyIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_READY)
            .setSmallIcon(R.drawable.ic_stat_elite)
            .setContentTitle("OTP Copied: $otp")
            .setContentText("Received for $fullNumber • Tap to copy or paste")
            .setAutoCancel(true)
            .setSilent(true)
            .setSound(null)
            .setVibrate(null)
            .setContentIntent(pi)
            .addAction(R.drawable.ic_stat_elite, "Copy $otp", pi)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        runCatching {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NOTIFICATION_ID_READY_BASE + (noPlusNumber.hashCode() and 0x0FFF), notification)
        }
    }

    private fun stopForegroundCompat() {
        isForegroundActive = false
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        }
    }

    override fun onDestroy() {
        isForegroundActive = false
        telegramBridgeActive = false
        _isTelegramBridgeRunning.value = false
        telegramBridgeJob?.cancel()
        activeJobs.values.forEach { it.cancel() }
        activeJobs.clear()
        activeNumbers.clear()
        _watchedNumbers.value = emptySet()
        runCatching { serviceScope.cancel() }
        releaseWakeLock()
        _isRunning.value = false
        launchRequested = false
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_WATCH = "elite_otp_watch_v2"
        private const val CHANNEL_READY = "elite_otp_ready_v2"
        private const val NOTIFICATION_ID_WATCH = 4101
        private const val NOTIFICATION_ID_READY_BASE = 4200

        const val ACTION_START = "com.example.action.START_OTP_WATCH"
        const val ACTION_KEEP_ALIVE = "com.example.action.KEEP_ALIVE_OTP_WATCH"
        const val ACTION_ADD_WATCH = "com.example.action.ADD_OTP_WATCH"
        const val ACTION_FINISH_CREATION_KEEP_WATCHERS = "com.example.action.FINISH_CREATION_KEEP_WATCHERS"
        const val ACTION_STOP_NUMBER = "com.example.action.STOP_OTP_WATCH_NUMBER"
        const val ACTION_STOP = "com.example.action.STOP_OTP_WATCH"
        const val ACTION_START_TELEGRAM_BRIDGE = "com.example.action.START_TELEGRAM_BRIDGE"
        const val ACTION_STOP_TELEGRAM_BRIDGE = "com.example.action.STOP_TELEGRAM_BRIDGE"
        const val EXTRA_NUMBER_ID = "extra_number_id"
        const val EXTRA_RENTAL_ID = "extra_rental_id"
        const val EXTRA_FULL_NUMBER = "extra_full_number"
        const val EXTRA_NO_PLUS_NUMBER = "extra_no_plus_number"
        const val EXTRA_SOURCE_PANEL = "extra_source_panel"
        const val EXTRA_RANGE = "extra_range"
        const val EXTRA_COUNTRY = "extra_country"
        const val EXTRA_DIAL = "extra_dial"
        const val EXTRA_COPY_OTP = "extra_copy_otp"
        const val EXTRA_KEEP_EXISTING = "extra_keep_existing"
        const val EXTRA_EXPIRES_AT_MS = "extra_expires_at_ms"

        @Volatile
        private var launchRequested: Boolean = false

        private val _liveOtpEvents = MutableSharedFlow<OtpWatchEvent>(
            replay = 0,
            extraBufferCapacity = 32
        )
        val liveOtpEvents: SharedFlow<OtpWatchEvent> = _liveOtpEvents.asSharedFlow()

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        private val _watchedNumbers = MutableStateFlow<Set<String>>(emptySet())
        val watchedNumbers: StateFlow<Set<String>> = _watchedNumbers.asStateFlow()

        private val _telegramBridgeError = MutableStateFlow<String?>(null)
        val telegramBridgeError: StateFlow<String?> = _telegramBridgeError.asStateFlow()

        private val _isTelegramBridgeRunning = MutableStateFlow(false)
        val isTelegramBridgeRunning: StateFlow<Boolean> = _isTelegramBridgeRunning.asStateFlow()

        private val _panel1ConsoleFlow = MutableStateFlow<LiveConsoleSnapshot?>(null)
        val panel1ConsoleFlow: StateFlow<LiveConsoleSnapshot?> = _panel1ConsoleFlow.asStateFlow()

        private val _panel2ConsoleFlow = MutableStateFlow<LiveConsoleSnapshot?>(null)
        val panel2ConsoleFlow: StateFlow<LiveConsoleSnapshot?> = _panel2ConsoleFlow.asStateFlow()

        private val _panel3ConsoleFlow = MutableStateFlow<LiveConsoleSnapshot?>(null)
        val panel3ConsoleFlow: StateFlow<LiveConsoleSnapshot?> = _panel3ConsoleFlow.asStateFlow()

        private fun isAppInForeground(context: Context): Boolean {
            return runCatching {
                val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                val myPid = android.os.Process.myPid()
                val proc = am?.runningAppProcesses?.firstOrNull { it.pid == myPid }
                val imp = proc?.importance ?: Int.MAX_VALUE
                imp == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND ||
                    imp == ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE
            }.getOrDefault(true)
        }

        fun startWatching(
            context: Context,
            numberId: Long,
            rentalId: String = "",
            fullNumber: String,
            noPlusNumber: String,
            sourcePanel: Int,
            range: String,
            country: String,
            dial: String,
            keepExisting: Boolean = false,
            expiresAtMs: Long = 0L
        ): Boolean {
            if (!_isRunning.value && !launchRequested && !isAppInForeground(context)) {
                return false
            }
            return runCatching {
                val intent = Intent(context.applicationContext, OtpWatchService::class.java).apply {
                    action = if (keepExisting) ACTION_ADD_WATCH else ACTION_START
                    putExtra(EXTRA_NUMBER_ID, numberId)
                    putExtra(EXTRA_RENTAL_ID, rentalId)
                    putExtra(EXTRA_FULL_NUMBER, fullNumber)
                    putExtra(EXTRA_NO_PLUS_NUMBER, noPlusNumber)
                    putExtra(EXTRA_SOURCE_PANEL, sourcePanel)
                    putExtra(EXTRA_RANGE, range)
                    putExtra(EXTRA_COUNTRY, country)
                    putExtra(EXTRA_DIAL, dial)
                    putExtra(EXTRA_KEEP_EXISTING, keepExisting)
                    if (expiresAtMs > 0L) {
                        putExtra(EXTRA_EXPIRES_AT_MS, expiresAtMs)
                    }
                }
                if (_isRunning.value) {
                    context.applicationContext.startService(intent)
                } else {
                    launchRequested = true
                    ContextCompat.startForegroundService(context.applicationContext, intent)
                }
                true
            }.getOrDefault(false)
        }

        fun startKeepAlive(context: Context, label: String): Boolean {
            if (!_isRunning.value && !launchRequested && !isAppInForeground(context)) {
                return false
            }
            return runCatching {
                val intent = Intent(context.applicationContext, OtpWatchService::class.java).apply {
                    action = ACTION_KEEP_ALIVE
                    putExtra(EXTRA_RANGE, label)
                }
                if (_isRunning.value) {
                    context.applicationContext.startService(intent)
                } else {
                    launchRequested = true
                    ContextCompat.startForegroundService(context.applicationContext, intent)
                }
                true
            }.getOrDefault(false)
        }

        fun finishCreationKeepWatchers(context: Context) {
            if (!_isRunning.value && !launchRequested) return
            runCatching {
                val intent = Intent(context.applicationContext, OtpWatchService::class.java).apply {
                    action = ACTION_FINISH_CREATION_KEEP_WATCHERS
                }
                context.applicationContext.startService(intent)
            }
        }

        fun stopWatchingNumber(context: Context, noPlusNumber: String) {
            if (!_isRunning.value) return
            runCatching {
                val intent = Intent(context.applicationContext, OtpWatchService::class.java).apply {
                    action = ACTION_STOP_NUMBER
                    putExtra(EXTRA_NO_PLUS_NUMBER, noPlusNumber)
                }
                context.applicationContext.startService(intent)
            }
        }

        fun startTelegramBridge(context: Context): Boolean {
            if (!_isRunning.value && !launchRequested && !isAppInForeground(context)) {
                return false
            }
            return runCatching {
                val intent = Intent(context.applicationContext, OtpWatchService::class.java).apply {
                    action = ACTION_START_TELEGRAM_BRIDGE
                }
                if (_isRunning.value) {
                    context.applicationContext.startService(intent)
                } else {
                    launchRequested = true
                    ContextCompat.startForegroundService(context.applicationContext, intent)
                }
                true
            }.getOrDefault(false)
        }

        fun stopTelegramBridge(context: Context) {
            if (!_isRunning.value && !launchRequested) return
            runCatching {
                val intent = Intent(context.applicationContext, OtpWatchService::class.java).apply {
                    action = ACTION_STOP_TELEGRAM_BRIDGE
                }
                context.applicationContext.startService(intent)
            }
        }

        fun stopWatching(context: Context) {
            if (!_isRunning.value && !launchRequested) return
            launchRequested = false
            runCatching {
                val intent = Intent(context.applicationContext, OtpWatchService::class.java).apply {
                    action = ACTION_STOP
                }
                context.applicationContext.startService(intent)
            }
        }
    }
}
