package com.example.service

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
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.ArzenSmsApi
import com.example.data.Cloud2009Api
import com.example.data.CountryFlagHelper
import com.example.data.LocalEliteStore
import com.example.data.NumberHistoryEntry
import com.example.data.SmsLyticApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class OtpWatchEvent(
    val noPlusNumber: String,
    val fullNumber: String,
    val otp: String,
    val message: String,
    val status: String
)

class OtpWatchService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var pollJob: Job? = null

    private val arzenApi by lazy { ArzenSmsApi() }
    private val smsLyticApi by lazy { SmsLyticApi() }
    private val cloud2009Api by lazy { Cloud2009Api() }
    private val localStore by lazy { LocalEliteStore(applicationContext) }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action.orEmpty()
        if (action == ACTION_STOP) {
            pollJob?.cancel()
            pollJob = null
            _isRunning.value = false
            stopForegroundCompat()
            stopSelf()
            return START_NOT_STICKY
        }

        val numberId = intent?.getLongExtra(EXTRA_NUMBER_ID, 0L) ?: 0L
        val fullNumber = intent?.getStringExtra(EXTRA_FULL_NUMBER).orEmpty()
        val noPlusNumber = intent?.getStringExtra(EXTRA_NO_PLUS_NUMBER).orEmpty()
        val sourcePanel = intent?.getIntExtra(EXTRA_SOURCE_PANEL, 0) ?: 0
        val range = intent?.getStringExtra(EXTRA_RANGE).orEmpty()
        val country = intent?.getStringExtra(EXTRA_COUNTRY).orEmpty()
        val dial = intent?.getStringExtra(EXTRA_DIAL).orEmpty()

        if (fullNumber.isBlank() && noPlusNumber.isBlank()) {
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildWatchingNotification(fullNumber.ifBlank { "+$noPlusNumber" })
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
        }
        _isRunning.value = true

        pollJob?.cancel()
        pollJob = serviceScope.launch {
            runOtpPollLoop(
                numberId = numberId,
                fullNumber = fullNumber.ifBlank { "+$noPlusNumber" },
                noPlusNumber = noPlusNumber.ifBlank { fullNumber.filter { it.isDigit() } },
                sourcePanel = sourcePanel,
                range = range,
                country = country,
                dial = dial
            )
        }
        return START_NOT_STICKY
    }

    private suspend fun runOtpPollLoop(
        numberId: Long,
        fullNumber: String,
        noPlusNumber: String,
        sourcePanel: Int,
        range: String,
        country: String,
        dial: String
    ) {
        val startMs = System.currentTimeMillis()
        val maxWaitMs = 1_200_000L // 20 minutes
        while (serviceScope.isActive && (System.currentTimeMillis() - startMs) < maxWaitMs) {
            try {
                if (sourcePanel == 0 && numberId > 0L) {
                    val updated = arzenApi.pollNumberOtp(numberId = numberId, waitSeconds = 12).getOrNull()
                    if (updated != null) {
                        val extractedOtp = updated.otp.ifBlank {
                            Regex("""\b(\d{4,8})\b""").find(updated.message)?.groupValues?.getOrNull(1).orEmpty()
                        }
                        if (extractedOtp.isNotBlank()) {
                            onOtpFound(
                                noPlusNumber = noPlusNumber,
                                fullNumber = fullNumber,
                                sourcePanel = 0,
                                range = range.ifBlank { updated.range },
                                country = country.ifBlank { updated.country },
                                dial = dial.ifBlank { updated.dial },
                                otp = extractedOtp,
                                message = updated.message,
                                status = updated.status
                            )
                            return
                        }
                        if (updated.status != "pending" && updated.status != "success") {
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
                    delay(450L)
                } else {
                    val updatedSl = if (sourcePanel == 1) {
                        smsLyticApi.pollNumberOtp(
                            numberWithoutPlus = noPlusNumber,
                            waitSeconds = 15,
                            ignoreKeys = emptySet(),
                            minTimestampSec = 0L
                        ).getOrNull()
                    } else {
                        cloud2009Api.pollNumberOtp(
                            numberWithoutPlus = noPlusNumber,
                            waitSeconds = 15,
                            ignoreKeys = emptySet(),
                            minTimestampSec = 0L
                        ).getOrNull()
                    }
                    if (updatedSl != null && updatedSl.otp.isNotBlank()) {
                        onOtpFound(
                            noPlusNumber = noPlusNumber,
                            fullNumber = fullNumber,
                            sourcePanel = sourcePanel,
                            range = range.ifBlank { updatedSl.range },
                            country = country.ifBlank { updatedSl.country },
                            dial = dial.ifBlank { updatedSl.dialCode },
                            otp = updatedSl.otp,
                            message = updatedSl.message,
                            status = updatedSl.status
                        )
                        return
                    }
                    delay(350L)
                }
            } catch (_: Throwable) {
                delay(1000L)
            }
        }
        _isRunning.value = false
        stopForegroundCompat()
        stopSelf()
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
        // 1. Save pending auto-copy OTP so even if Android 10+ limits background clipboard, ON_RESUME copies immediately
        localStore.savePendingAutoCopyOtp(otp = otp, fullNumber = fullNumber, alreadyCopied = false)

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
                otp = otp,
                message = message,
                range = range,
                sourceLabel = "Source ${sourcePanel + 1}",
                timestampSec = System.currentTimeMillis() / 1000L
            )
        )

        // 3. Attempt direct clipboard copy immediately (works in foreground & background where OS permits)
        mainHandler.post {
            runCatching {
                val clipboard = applicationContext.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("Facebook OTP", otp))
            }
        }

        // 4. Emit to ViewModel if active in foreground
        _liveOtpEvents.tryEmit(
            OtpWatchEvent(
                noPlusNumber = noPlusNumber,
                fullNumber = fullNumber,
                otp = otp,
                message = message,
                status = status
            )
        )

        // 5. Show high-priority OTP ready notification with tap-to-copy action
        showOtpReadyNotification(otp = otp, fullNumber = fullNumber)

        _isRunning.value = false
        stopForegroundCompat()
        stopSelf()
    }

    private fun ensureNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val watchChannel = NotificationChannel(
                CHANNEL_WATCH,
                "OTP Auto-Monitor",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps checking for your Facebook OTP even when app is minimized or exited"
            }
            val readyChannel = NotificationChannel(
                CHANNEL_READY,
                "OTP Received Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifies and auto-copies your OTP as soon as it arrives"
            }
            nm.createNotificationChannel(watchChannel)
            nm.createNotificationChannel(readyChannel)
        }
    }

    private fun buildWatchingNotification(fullNumber: String): Notification {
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
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Waiting for OTP • $fullNumber")
            .setContentText("Auto-copy enabled even if you leave E lite")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pi)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun showOtpReadyNotification(otp: String, fullNumber: String) {
        val copyIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_COPY_OTP, otp)
            putExtra(EXTRA_FULL_NUMBER, fullNumber)
        }
        val pi = PendingIntent.getActivity(
            this,
            102,
            copyIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_READY)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("OTP Copied: $otp")
            .setContentText("Received for $fullNumber • Tap to copy or paste")
            .setAutoCancel(true)
            .setContentIntent(pi)
            .addAction(0, "Copy $otp", pi)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        runCatching {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NOTIFICATION_ID_READY, notification)
        }
    }

    private fun stopForegroundCompat() {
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
        pollJob?.cancel()
        serviceScope.cancel()
        _isRunning.value = false
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_WATCH = "elite_otp_watch"
        private const val CHANNEL_READY = "elite_otp_ready"
        private const val NOTIFICATION_ID_WATCH = 4101
        private const val NOTIFICATION_ID_READY = 4102

        const val ACTION_START = "com.example.action.START_OTP_WATCH"
        const val ACTION_STOP = "com.example.action.STOP_OTP_WATCH"
        const val EXTRA_NUMBER_ID = "extra_number_id"
        const val EXTRA_FULL_NUMBER = "extra_full_number"
        const val EXTRA_NO_PLUS_NUMBER = "extra_no_plus_number"
        const val EXTRA_SOURCE_PANEL = "extra_source_panel"
        const val EXTRA_RANGE = "extra_range"
        const val EXTRA_COUNTRY = "extra_country"
        const val EXTRA_DIAL = "extra_dial"
        const val EXTRA_COPY_OTP = "extra_copy_otp"

        private val _liveOtpEvents = MutableSharedFlow<OtpWatchEvent>(
            replay = 0,
            extraBufferCapacity = 16
        )
        val liveOtpEvents: SharedFlow<OtpWatchEvent> = _liveOtpEvents.asSharedFlow()

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun startWatching(
            context: Context,
            numberId: Long,
            fullNumber: String,
            noPlusNumber: String,
            sourcePanel: Int,
            range: String,
            country: String,
            dial: String
        ): Boolean {
            return runCatching {
                val intent = Intent(context.applicationContext, OtpWatchService::class.java).apply {
                    action = ACTION_START
                    putExtra(EXTRA_NUMBER_ID, numberId)
                    putExtra(EXTRA_FULL_NUMBER, fullNumber)
                    putExtra(EXTRA_NO_PLUS_NUMBER, noPlusNumber)
                    putExtra(EXTRA_SOURCE_PANEL, sourcePanel)
                    putExtra(EXTRA_RANGE, range)
                    putExtra(EXTRA_COUNTRY, country)
                    putExtra(EXTRA_DIAL, dial)
                }
                ContextCompat.startForegroundService(context.applicationContext, intent)
                true
            }.getOrDefault(false)
        }

        fun stopWatching(context: Context) {
            runCatching {
                val intent = Intent(context.applicationContext, OtpWatchService::class.java).apply {
                    action = ACTION_STOP
                }
                context.applicationContext.startService(intent)
            }
        }
    }
}
