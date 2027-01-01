package com.example.service

import android.annotation.SuppressLint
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
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.ArzenNumberData
import com.example.data.ArzenSmsApi
import com.example.data.Cloud2009Api
import com.example.data.CountryFlagHelper
import com.example.data.CreatedAccountRecord
import com.example.data.LocalEliteStore
import com.example.data.NumberHistoryEntry
import com.example.data.SmsLyticApi
import com.example.data.VirtualNameGenerator
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs

class FloatingCreateService : Service() {

    private val exceptionHandler = CoroutineExceptionHandler { _, _ -> }
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var windowManager: WindowManager? = null
    private var rootContainer: LinearLayout? = null
    private var bubbleView: FrameLayout? = null
    private var statusPillView: TextView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var isForegroundActive = false
    private var isCreatingNow = false
    private var isBubbleOnRight = true

    private val localStore by lazy { LocalEliteStore.getInstance(applicationContext) }
    private val arzenApi by lazy { ArzenSmsApi() }
    private val smsLyticApi by lazy { SmsLyticApi() }
    private val cloud2009Api by lazy { Cloud2009Api() }

    private val hideStatusRunnable = Runnable {
        statusPillView?.visibility = View.GONE
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        startForegroundSafely()
        if (!canDrawOverlaysCompat(this)) {
            localStore.setOverlayBubbleEnabled(false)
            _isRunning.value = false
            stopForegroundCompat()
            stopSelf()
            return
        }
        setupOverlayView()
        observeOtpEvents()
        _isRunning.value = true
        localStore.setOverlayBubbleEnabled(true)
        showStatusInternal("Tap E to create", isHighlight = false, autoHideMs = 2800L)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannel()
        if (!isForegroundActive) {
            startForegroundSafely()
        }
        when (intent?.action) {
            ACTION_STOP -> {
                localStore.setOverlayBubbleEnabled(false)
                removeOverlayView()
                _isRunning.value = false
                stopForegroundCompat()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_UPDATE_STATUS -> {
                val msg = intent.getStringExtra(EXTRA_STATUS_TEXT).orEmpty()
                val highlight = intent.getBooleanExtra(EXTRA_STATUS_HIGHLIGHT, false)
                val clearBusy = intent.getBooleanExtra(EXTRA_CLEAR_BUSY, false)
                if (clearBusy) {
                    isCreatingNow = false
                    updateBubbleBadgeVisual(creating = false)
                }
                if (msg.isNotBlank()) {
                    showStatusInternal(msg, isHighlight = highlight, autoHideMs = if (highlight) 6500L else 3800L)
                }
                return START_STICKY
            }
        }
        if (rootContainer == null && canDrawOverlaysCompat(this)) {
            setupOverlayView()
        }
        _isRunning.value = true
        return START_STICKY
    }

    private fun startForegroundSafely() {
        val notification = buildNotification()
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            isForegroundActive = true
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ch = NotificationChannel(
                CHANNEL_ID,
                "Floating E Logo Overlay",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps the draggable E⚡ quick-create logo ready over other apps"
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            }
            nm.createNotificationChannel(ch)
        }
    }

    private fun buildNotification(): Notification {
        val openPi = PendingIntent.getActivity(
            this,
            501,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopPi = PendingIntent.getService(
            this,
            502,
            Intent(this, FloatingCreateService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_elite)
            .setContentTitle("E⚡ Floating Logo Active")
            .setContentText("Tap bubble outside app to create & auto-copy number + OTP")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setSound(null)
            .setContentIntent(openPi)
            .addAction(R.drawable.ic_stat_elite, "Hide", stopPi)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupOverlayView() {
        val wm = getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
        windowManager = wm
        removeOverlayView()

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val statusTv = TextView(this).apply {
            visibility = View.GONE
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setPadding(dp(11), dp(7), dp(11), dp(7))
            maxLines = 1
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#E6111827"))
                setStroke(dp(1), Color.parseColor("#8800D2FF"))
            }
            elevation = dp(6).toFloat()
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = dp(6)
                marginStart = dp(6)
            }
        }

        val bubble = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(54), dp(54))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#00C6FF"), Color.parseColor("#7C3AED"))
            ).apply {
                shape = GradientDrawable.OVAL
                setStroke(dp(2), Color.parseColor("#E6FFFFFF"))
            }
            elevation = dp(10).toFloat()
            contentDescription = "Floating E quick create button"
        }

        val letterTv = TextView(this).apply {
            text = "E"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 23f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            ).apply {
                marginEnd = dp(5)
            }
        }

        val boltTv = TextView(this).apply {
            text = "⚡"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER_VERTICAL or Gravity.END
            ).apply {
                marginEnd = dp(7)
                topMargin = dp(2)
            }
        }

        bubble.addView(letterTv)
        bubble.addView(boltTv)

        container.addView(statusTv)
        container.addView(bubble)

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val screenWidth = resources.displayMetrics.widthPixels
        val screenHeight = resources.displayMetrics.heightPixels
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (screenWidth - dp(62)).coerceAtLeast(0)
            y = (screenHeight / 3).coerceAtLeast(dp(80))
        }

        val touchSlop = dp(10)
        var initialX = 0
        var initialY = 0
        var downRawX = 0f
        var downRawY = 0f
        var moved = false
        var longPressTriggered = false

        val longPressRunnable = Runnable {
            if (!moved) {
                longPressTriggered = true
                localStore.setOverlayBubbleEnabled(false)
                removeOverlayView()
                _isRunning.value = false
                stopForegroundCompat()
                stopSelf()
            }
        }

        bubble.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    downRawX = event.rawX
                    downRawY = event.rawY
                    moved = false
                    longPressTriggered = false
                    bubble.scaleX = 0.93f
                    bubble.scaleY = 0.93f
                    mainHandler.postDelayed(longPressRunnable, 950L)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downRawX).toInt()
                    val dy = (event.rawY - downRawY).toInt()
                    if (abs(dx) > touchSlop || abs(dy) > touchSlop) {
                        moved = true
                        mainHandler.removeCallbacks(longPressRunnable)
                    }
                    params.x = (initialX + dx).coerceIn(0, (resources.displayMetrics.widthPixels - dp(54)).coerceAtLeast(0))
                    params.y = (initialY + dy).coerceIn(dp(24), (resources.displayMetrics.heightPixels - dp(96)).coerceAtLeast(dp(40)))
                    runCatching { wm.updateViewLayout(container, params) }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    mainHandler.removeCallbacks(longPressRunnable)
                    bubble.scaleX = 1f
                    bubble.scaleY = 1f
                    if (longPressTriggered) {
                        return@setOnTouchListener true
                    }
                    if (!moved && event.actionMasked == MotionEvent.ACTION_UP) {
                        onBubbleTapped()
                    } else {
                        val widthNow = resources.displayMetrics.widthPixels
                        val mid = params.x + dp(27)
                        isBubbleOnRight = mid >= widthNow / 2
                        params.x = if (isBubbleOnRight) {
                            (widthNow - dp(62)).coerceAtLeast(0)
                        } else {
                            dp(8)
                        }
                        reorderContainerForSide()
                        runCatching { wm.updateViewLayout(container, params) }
                    }
                    true
                }
                else -> false
            }
        }

        statusPillView = statusTv
        bubbleView = bubble
        rootContainer = container
        layoutParams = params

        runCatching {
            wm.addView(container, params)
        }.onFailure {
            _isRunning.value = false
            stopSelf()
        }
    }

    private fun reorderContainerForSide() {
        val container = rootContainer ?: return
        val statusTv = statusPillView ?: return
        val bubble = bubbleView ?: return
        container.removeAllViews()
        if (isBubbleOnRight) {
            container.addView(statusTv)
            container.addView(bubble)
        } else {
            container.addView(bubble)
            container.addView(statusTv)
        }
    }

    private fun updateBubbleBadgeVisual(creating: Boolean) {
        val bubble = bubbleView ?: return
        val colors = if (creating) {
            intArrayOf(Color.parseColor("#F59E0B"), Color.parseColor("#EC4899"))
        } else {
            intArrayOf(Color.parseColor("#00C6FF"), Color.parseColor("#7C3AED"))
        }
        bubble.background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            colors
        ).apply {
            shape = GradientDrawable.OVAL
            setStroke(dp(2), Color.parseColor("#E6FFFFFF"))
        }
    }

    private fun showStatusInternal(text: String, isHighlight: Boolean, autoHideMs: Long = 4500L) {
        mainHandler.post {
            val tv = statusPillView ?: return@post
            tv.text = text
            tv.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(18).toFloat()
                if (isHighlight) {
                    setColor(Color.parseColor("#F0064E3B"))
                    setStroke(dp(1), Color.parseColor("#FF34D399"))
                } else {
                    setColor(Color.parseColor("#E6111827"))
                    setStroke(dp(1), Color.parseColor("#9900D2FF"))
                }
            }
            tv.visibility = View.VISIBLE
            mainHandler.removeCallbacks(hideStatusRunnable)
            if (autoHideMs > 0L) {
                mainHandler.postDelayed(hideStatusRunnable, autoHideMs)
            }
        }
    }

    private fun onBubbleTapped() {
        val saved = localStore.loadActiveSelectedRange()
        if (saved == null) {
            showStatusInternal("Select range in E lite first", isHighlight = false, autoHideMs = 4000L)
            return
        }
        if (isCreatingNow) {
            showStatusInternal("Creating already...", isHighlight = false, autoHideMs = 2500L)
            return
        }

        val liveHandler = onBubbleTapHandler
        if (liveHandler != null) {
            isCreatingNow = true
            updateBubbleBadgeVisual(creating = true)
            showStatusInternal("Creating ${saved.second.flagEmoji} ${saved.second.range}...", isHighlight = false, autoHideMs = 0L)
            liveHandler.invoke()
            return
        }

        // Fallback when MainActivity was swiped away: still allocate real number, copy it, and watch OTP live!
        isCreatingNow = true
        updateBubbleBadgeVisual(creating = true)
        showStatusInternal("Fetching number...", isHighlight = false, autoHideMs = 0L)
        val (panel, rangeItem) = saved
        val password = localStore.customPassword.value

        serviceScope.launch {
            val allocated: ArzenNumberData? = try {
                when (panel) {
                    1 -> smsLyticApi.requestNumber(rangeItem.range).getOrNull()?.let { slNum ->
                        val clean = slNum.noPlusNumber.filter { it.isDigit() }
                        ArzenNumberData(
                            id = slNum.id,
                            number = slNum.number,
                            fullNumber = slNum.fullNumber,
                            nationalNumber = clean,
                            noPlusNumber = clean,
                            dial = slNum.dialCode,
                            country = slNum.country,
                            operator = slNum.operator,
                            service = "Facebook",
                            status = slNum.status,
                            otp = slNum.otp,
                            message = slNum.message,
                            range = slNum.range,
                            createdAt = System.currentTimeMillis() / 1000L,
                            expiresAt = (System.currentTimeMillis() / 1000L) + 1200L
                        )
                    }
                    2 -> cloud2009Api.requestNumber(rangeItem.range).getOrNull()?.let { slNum ->
                        val clean = slNum.noPlusNumber.filter { it.isDigit() }
                        ArzenNumberData(
                            id = slNum.id,
                            number = slNum.number,
                            fullNumber = slNum.fullNumber,
                            nationalNumber = clean,
                            noPlusNumber = clean,
                            dial = slNum.dialCode,
                            country = slNum.country,
                            operator = slNum.operator,
                            service = "Facebook",
                            status = slNum.status,
                            otp = slNum.otp,
                            message = slNum.message,
                            range = slNum.range,
                            createdAt = System.currentTimeMillis() / 1000L,
                            expiresAt = (System.currentTimeMillis() / 1000L) + 1200L
                        )
                    }
                    else -> {
                        if (!arzenApi.isApiKeyConfigured()) null
                        else arzenApi.requestFacebookNumber(rangeItem.range).getOrNull()
                    }
                }
            } catch (_: Throwable) {
                null
            }

            if (allocated == null || allocated.noPlusNumber.isBlank()) {
                mainHandler.post {
                    isCreatingNow = false
                    updateBubbleBadgeVisual(creating = false)
                    showStatusInternal("No number • Try again", isHighlight = false, autoHideMs = 4000L)
                }
                return@launch
            }

            val identity = VirtualNameGenerator.generate(allocated.country.ifBlank { rangeItem.country })
            val resolvedCountry = CountryFlagHelper.countryNameFor(allocated.country.ifBlank { rangeItem.country }, allocated.noPlusNumber)
            val resolvedDial = allocated.dial.ifBlank { CountryFlagHelper.dialCodeFor(resolvedCountry, allocated.noPlusNumber) }
            val resolvedFlag = CountryFlagHelper.flagFor(resolvedCountry, resolvedDial.ifBlank { allocated.noPlusNumber })
            val nowSec = System.currentTimeMillis() / 1000L

            localStore.recordNumberHistory(
                NumberHistoryEntry(
                    id = "${panel}_${allocated.noPlusNumber}",
                    number = allocated.fullNumber,
                    country = resolvedCountry,
                    dialCode = resolvedDial,
                    flagEmoji = resolvedFlag,
                    otp = allocated.otp,
                    message = allocated.message,
                    range = allocated.range.ifBlank { rangeItem.range },
                    sourceLabel = "Source ${panel + 1}",
                    timestampSec = nowSec
                )
            )
            val dobStr = "%02d/%02d/%04d".format(identity.birthDay, identity.birthMonth, identity.birthYear)
            localStore.recordCreatedAccount(
                CreatedAccountRecord(
                    id = "${panel}_${allocated.noPlusNumber}",
                    slotNumber = 1,
                    name = identity.fullName,
                    dob = dobStr,
                    gender = identity.gender,
                    number = allocated.fullNumber,
                    noPlusNumber = allocated.noPlusNumber,
                    country = resolvedCountry,
                    dialCode = resolvedDial,
                    flagEmoji = resolvedFlag,
                    password = password,
                    otp = allocated.otp,
                    status = "Waiting OTP",
                    timestampSec = nowSec,
                    expiresAtSec = nowSec + 1200L,
                    numberId = allocated.id,
                    sourcePanel = panel
                )
            )

            OtpWatchService.startWatching(
                context = applicationContext,
                numberId = allocated.id,
                fullNumber = allocated.fullNumber,
                noPlusNumber = allocated.noPlusNumber,
                sourcePanel = panel,
                range = allocated.range.ifBlank { rangeItem.range },
                country = resolvedCountry,
                dial = resolvedDial,
                keepExisting = true,
                expiresAtMs = (nowSec + 1200L) * 1000L,
                fromForegroundService = true
            )

            mainHandler.post {
                copyToClipboard("Created Account Number", allocated.fullNumber)
                isCreatingNow = false
                updateBubbleBadgeVisual(creating = false)
                showStatusInternal("Copied ${allocated.fullNumber} ✓", isHighlight = true, autoHideMs = 6500L)
            }
        }
    }

    private fun observeOtpEvents() {
        serviceScope.launch {
            OtpWatchService.liveOtpEvents.collect { event ->
                if (event.otp.isNotBlank()) {
                    mainHandler.post {
                        copyToClipboard("Facebook OTP", event.otp)
                        showStatusInternal("OTP ${event.otp} copied ✓", isHighlight = true, autoHideMs = 8000L)
                    }
                }
            }
        }
    }

    private fun copyToClipboard(label: String, text: String) {
        runCatching {
            val cb = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cb.setPrimaryClip(ClipData.newPlainText(label, text))
        }
    }

    private fun removeOverlayView() {
        mainHandler.removeCallbacks(hideStatusRunnable)
        val view = rootContainer
        if (view != null) {
            runCatching { windowManager?.removeView(view) }
        }
        rootContainer = null
        bubbleView = null
        statusPillView = null
        layoutParams = null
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
        removeOverlayView()
        runCatching { serviceScope.cancel() }
        _isRunning.value = false
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "elite_floating_logo_v1"
        private const val NOTIFICATION_ID = 4301

        const val ACTION_START = "com.example.action.START_FLOATING_LOGO"
        const val ACTION_STOP = "com.example.action.STOP_FLOATING_LOGO"
        const val ACTION_UPDATE_STATUS = "com.example.action.UPDATE_FLOATING_LOGO_STATUS"
        const val EXTRA_STATUS_TEXT = "extra_floating_status_text"
        const val EXTRA_STATUS_HIGHLIGHT = "extra_floating_status_highlight"
        const val EXTRA_CLEAR_BUSY = "extra_floating_clear_busy"

        @Volatile
        var onBubbleTapHandler: (() -> Unit)? = null

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun canDrawOverlaysCompat(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                Settings.canDrawOverlays(context)
            } else {
                true
            }
        }

        fun start(context: Context): Boolean {
            if (!canDrawOverlaysCompat(context)) return false
            return runCatching {
                val intent = Intent(context.applicationContext, FloatingCreateService::class.java).apply {
                    action = ACTION_START
                }
                if (_isRunning.value) {
                    context.applicationContext.startService(intent)
                } else {
                    ContextCompat.startForegroundService(context.applicationContext, intent)
                }
                true
            }.getOrDefault(false)
        }

        fun stop(context: Context) {
            runCatching {
                val intent = Intent(context.applicationContext, FloatingCreateService::class.java).apply {
                    action = ACTION_STOP
                }
                context.applicationContext.startService(intent)
            }
        }

        fun updateStatus(
            context: Context,
            text: String,
            isHighlight: Boolean = false,
            clearBusy: Boolean = false
        ) {
            if (!_isRunning.value) return
            runCatching {
                val intent = Intent(context.applicationContext, FloatingCreateService::class.java).apply {
                    action = ACTION_UPDATE_STATUS
                    putExtra(EXTRA_STATUS_TEXT, text)
                    putExtra(EXTRA_STATUS_HIGHLIGHT, isHighlight)
                    putExtra(EXTRA_CLEAR_BUSY, clearBusy)
                }
                context.applicationContext.startService(intent)
            }
        }
    }
}
