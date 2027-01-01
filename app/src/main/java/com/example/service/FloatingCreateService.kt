package com.example.service

import android.annotation.SuppressLint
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference
import kotlin.math.abs

enum class BubbleVisualState {
    IDLE,
    CREATING,
    DONE
}

class FloatingCreateService : Service() {

    private val exceptionHandler = CoroutineExceptionHandler { _, _ -> }
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var windowManager: WindowManager? = null
    private var rootContainer: LinearLayout? = null
    private var bubbleView: FrameLayout? = null
    private var letterView: TextView? = null
    private var boltView: TextView? = null
    private var statusPillView: TextView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var isForegroundActive = false
    @Volatile
    private var currentState: BubbleVisualState = BubbleVisualState.IDLE
    private var isBubbleOnRight = true
    private var explicitStopRequested = false

    private val localStore by lazy { LocalEliteStore.getInstance(applicationContext) }
    private val arzenApi by lazy { ArzenSmsApi() }
    private val smsLyticApi by lazy { SmsLyticApi() }
    private val cloud2009Api by lazy { Cloud2009Api() }

    private val hideStatusRunnable = Runnable {
        statusPillView?.visibility = View.GONE
    }

    private val resetStuckCreatingRunnable = Runnable {
        if (currentState == BubbleVisualState.CREATING) {
            applyBubbleStateInternal(BubbleVisualState.IDLE)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        activeInstance = WeakReference(this)
        explicitStopRequested = false
        ensureChannel()
        if (!canDrawOverlaysCompat(this)) {
            localStore.setOverlayBubbleEnabled(false)
            _isRunning.value = false
            startForegroundSafely()
            stopForegroundCompat()
            stopSelf()
            return
        }
        startForegroundSafely()
        setupOverlayView()
        observeOtpEvents()
        _isRunning.value = true
        localStore.setOverlayBubbleEnabled(true)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        activeInstance = WeakReference(this)
        ensureChannel()
        val action = intent?.action.orEmpty()
        if (action == ACTION_STOP) {
            explicitStopRequested = true
            localStore.setOverlayBubbleEnabled(false)
            _isRunning.value = false
            removeOverlayView()
            stopForegroundCompat()
            stopSelf()
            return START_NOT_STICKY
        }

        val startedAsForeground = intent?.getBooleanExtra(EXTRA_STARTED_AS_FOREGROUND, false) == true
        if (!isForegroundActive && startedAsForeground) {
            startForegroundSafely()
        } else if (!isForegroundActive) {
            startForegroundSafely()
        }

        if (!canDrawOverlaysCompat(this)) {
            localStore.setOverlayBubbleEnabled(false)
            _isRunning.value = false
            stopForegroundCompat()
            stopSelf()
            return START_NOT_STICKY
        }

        if (rootContainer == null) {
            setupOverlayView()
        }

        when (action) {
            ACTION_SET_STATE -> {
                val stateName = intent?.getStringExtra(EXTRA_VISUAL_STATE).orEmpty()
                val nextState = runCatching { BubbleVisualState.valueOf(stateName) }.getOrNull()
                    ?: BubbleVisualState.IDLE
                applyBubbleStateInternal(nextState)
                val pillMsg = intent?.getStringExtra(EXTRA_STATUS_TEXT).orEmpty()
                if (pillMsg.isNotBlank()) {
                    showStatusInternal(pillMsg, isHighlight = nextState == BubbleVisualState.DONE, autoHideMs = 4500L)
                }
            }
            ACTION_UPDATE_STATUS -> {
                val msg = intent?.getStringExtra(EXTRA_STATUS_TEXT).orEmpty()
                val highlight = intent?.getBooleanExtra(EXTRA_STATUS_HIGHLIGHT, false) == true
                val clearBusy = intent?.getBooleanExtra(EXTRA_CLEAR_BUSY, false) == true
                if (clearBusy) {
                    applyBubbleStateInternal(if (highlight) BubbleVisualState.DONE else BubbleVisualState.IDLE)
                }
                if (msg.isNotBlank()) {
                    showStatusInternal(msg, isHighlight = highlight, autoHideMs = if (highlight) 5500L else 3500L)
                }
            }
        }

        _isRunning.value = true
        localStore.setOverlayBubbleEnabled(true)
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Keep floating E logo alive even if user leaves app or swipes from recents
        if (!explicitStopRequested && canDrawOverlaysCompat(this)) {
            localStore.setOverlayBubbleEnabled(true)
            _isRunning.value = true
        }
        super.onTaskRemoved(rootIntent)
    }

    private fun startForegroundSafely() {
        val notification = buildNotification()
        try {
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
        } catch (_: Throwable) {
            try {
                startForeground(NOTIFICATION_ID, notification)
                isForegroundActive = true
            } catch (_: Throwable) {
                isForegroundActive = false
            }
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    "Floating E Logo Overlay",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Keeps the draggable E⚡ quick-create logo active over other apps"
                    setSound(null, null)
                    enableVibration(false)
                    setShowBadge(false)
                }
                nm.createNotificationChannel(ch)
            }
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
            .setContentText("Tap logo to create • Toggle off anytime from Settings")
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
        val wm = applicationContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
        windowManager = wm
        removeOverlayView()

        val container = LinearLayout(applicationContext).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            clipToPadding = false
        }

        val statusTv = TextView(applicationContext).apply {
            visibility = View.GONE
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setPadding(dp(11), dp(7), dp(11), dp(7))
            maxLines = 1
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#F0064E3B"))
                setStroke(dp(1), Color.parseColor("#FF34D399"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = dp(6)
                marginStart = dp(6)
            }
        }

        val bubbleSizePx = dp(56)
        val bubble = FrameLayout(applicationContext).apply {
            layoutParams = LinearLayout.LayoutParams(bubbleSizePx, bubbleSizePx)
            contentDescription = "Floating E quick create button"
        }

        val letterTv = TextView(applicationContext).apply {
            text = "E"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 23f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            gravity = Gravity.CENTER
            maxLines = 1
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            ).apply {
                marginEnd = dp(5)
            }
        }

        val boltTv = TextView(applicationContext).apply {
            text = "⚡"
            setTextColor(Color.parseColor("#FDE68A"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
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
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (screenWidth - bubbleSizePx - dp(10)).coerceAtLeast(dp(8))
            y = (screenHeight / 3).coerceIn(dp(72), (screenHeight - dp(160)).coerceAtLeast(dp(72)))
        }

        val touchSlop = dp(10)
        var initialX = 0
        var initialY = 0
        var downRawX = 0f
        var downRawY = 0f
        var moved = false

        bubble.setOnTouchListener { _, event ->
            try {
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = params.x
                        initialY = params.y
                        downRawX = event.rawX
                        downRawY = event.rawY
                        moved = false
                        bubble.scaleX = 0.92f
                        bubble.scaleY = 0.92f
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (event.rawX - downRawX).toInt()
                        val dy = (event.rawY - downRawY).toInt()
                        if (abs(dx) > touchSlop || abs(dy) > touchSlop) {
                            moved = true
                        }
                        val widthNow = resources.displayMetrics.widthPixels
                        val heightNow = resources.displayMetrics.heightPixels
                        params.x = (initialX + dx).coerceIn(dp(4), (widthNow - bubbleSizePx - dp(4)).coerceAtLeast(dp(4)))
                        params.y = (initialY + dy).coerceIn(dp(36), (heightNow - bubbleSizePx - dp(64)).coerceAtLeast(dp(36)))
                        runCatching { wm.updateViewLayout(container, params) }
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        bubble.scaleX = 1f
                        bubble.scaleY = 1f
                        if (!moved) {
                            mainHandler.post { onBubbleTapped() }
                        } else {
                            val widthNow = resources.displayMetrics.widthPixels
                            val newOnRight = (params.x + bubbleSizePx / 2) >= widthNow / 2
                            val sideChanged = newOnRight != isBubbleOnRight
                            isBubbleOnRight = newOnRight
                            params.x = if (isBubbleOnRight) {
                                (widthNow - bubbleSizePx - dp(10)).coerceAtLeast(dp(8))
                            } else {
                                dp(10)
                            }
                            runCatching { wm.updateViewLayout(container, params) }
                            if (sideChanged) {
                                mainHandler.post { reorderContainerForSide() }
                            }
                        }
                        true
                    }
                    MotionEvent.ACTION_CANCEL -> {
                        bubble.scaleX = 1f
                        bubble.scaleY = 1f
                        true
                    }
                    else -> false
                }
            } catch (_: Throwable) {
                bubble.scaleX = 1f
                bubble.scaleY = 1f
                false
            }
        }

        statusPillView = statusTv
        bubbleView = bubble
        letterView = letterTv
        boltView = boltTv
        rootContainer = container
        layoutParams = params

        applyBubbleStateInternal(currentState)

        try {
            wm.addView(container, params)
        } catch (_: Throwable) {
            rootContainer = null
            bubbleView = null
            letterView = null
            boltView = null
            statusPillView = null
            layoutParams = null
            _isRunning.value = false
            localStore.setOverlayBubbleEnabled(false)
            stopSelf()
        }
    }

    private fun reorderContainerForSide() {
        val container = rootContainer ?: return
        val statusTv = statusPillView ?: return
        val bubble = bubbleView ?: return
        val wm = windowManager ?: return
        val params = layoutParams ?: return
        runCatching {
            container.removeView(statusTv)
            container.removeView(bubble)
            if (isBubbleOnRight) {
                container.addView(statusTv)
                container.addView(bubble)
            } else {
                container.addView(bubble)
                container.addView(statusTv)
            }
            wm.updateViewLayout(container, params)
        }
    }

    private fun applyBubbleStateInternal(state: BubbleVisualState) {
        currentState = state
        mainHandler.post {
            mainHandler.removeCallbacks(resetStuckCreatingRunnable)
            val bubble = bubbleView ?: return@post
            val letterTv = letterView ?: return@post
            val boltTv = boltView ?: return@post

            when (state) {
                BubbleVisualState.IDLE -> {
                    bubble.background = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        intArrayOf(Color.parseColor("#00C6FF"), Color.parseColor("#7C3AED"))
                    ).apply {
                        shape = GradientDrawable.OVAL
                        setStroke(dp(2), Color.parseColor("#EBFFFFFF"))
                    }
                    letterTv.text = "E"
                    letterTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 23f)
                    (letterTv.layoutParams as? FrameLayout.LayoutParams)?.apply {
                        marginEnd = dp(5)
                        letterTv.layoutParams = this
                    }
                    boltTv.text = "⚡"
                    boltTv.setTextColor(Color.parseColor("#FDE68A"))
                    boltTv.visibility = View.VISIBLE
                }
                BubbleVisualState.CREATING -> {
                    // Hide any pill so only "Create" and its warm color show right on the logo bubble
                    statusPillView?.visibility = View.GONE
                    mainHandler.removeCallbacks(hideStatusRunnable)

                    bubble.background = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        intArrayOf(Color.parseColor("#F59E0B"), Color.parseColor("#EA580C"))
                    ).apply {
                        shape = GradientDrawable.OVAL
                        setStroke(dp(2), Color.parseColor("#FFFFF3C4"))
                    }
                    letterTv.text = "Create"
                    letterTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                    (letterTv.layoutParams as? FrameLayout.LayoutParams)?.apply {
                        marginEnd = 0
                        letterTv.layoutParams = this
                    }
                    boltTv.visibility = View.GONE

                    // Safety timeout so bubble never stays stuck in Create state on network drop
                    mainHandler.postDelayed(resetStuckCreatingRunnable, 45_000L)
                }
                BubbleVisualState.DONE -> {
                    // Distinct Emerald Green color when account creation finishes
                    bubble.background = GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        intArrayOf(Color.parseColor("#10B981"), Color.parseColor("#047857"))
                    ).apply {
                        shape = GradientDrawable.OVAL
                        setStroke(dp(2), Color.parseColor("#D9FFFFFF"))
                    }
                    letterTv.text = "E"
                    letterTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 23f)
                    (letterTv.layoutParams as? FrameLayout.LayoutParams)?.apply {
                        marginEnd = dp(5)
                        letterTv.layoutParams = this
                    }
                    boltTv.text = "✓"
                    boltTv.setTextColor(Color.parseColor("#D1FAE5"))
                    boltTv.visibility = View.VISIBLE
                }
            }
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
            showStatusInternal("Select range first", isHighlight = false, autoHideMs = 3000L)
            return
        }
        if (currentState == BubbleVisualState.CREATING) {
            return
        }

        // Switch logo immediately to "Create" + Amber/Orange color (NO "Creating..." pill text!)
        applyBubbleStateInternal(BubbleVisualState.CREATING)

        val liveHandler = onBubbleTapHandler
        if (liveHandler != null) {
            val invokedOk = runCatching {
                liveHandler.invoke()
                true
            }.getOrDefault(false)
            if (invokedOk) {
                return
            }
        }

        // Background fallback: allocate real number directly, copy to clipboard, turn bubble Green, watch OTP
        runDirectBackgroundCreate(saved.first, saved.second)
    }

    private fun runDirectBackgroundCreate(panel: Int, rangeItem: com.example.data.FacebookRangeItem) {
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
                applyBubbleStateInternal(BubbleVisualState.IDLE)
                showStatusInternal("No number • Retry", isHighlight = false, autoHideMs = 3000L)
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

            mainHandler.post {
                copyToClipboard("Created Account Number", allocated.fullNumber)
            }
            applyBubbleStateInternal(BubbleVisualState.DONE)

            val startedWatcher = OtpWatchService.startWatching(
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
            if (!startedWatcher) {
                pollOtpInlineFallback(
                    numberId = allocated.id,
                    fullNumber = allocated.fullNumber,
                    noPlusNumber = allocated.noPlusNumber,
                    sourcePanel = panel,
                    createdAtSec = nowSec
                )
            }
        }
    }

    private fun pollOtpInlineFallback(
        numberId: Long,
        fullNumber: String,
        noPlusNumber: String,
        sourcePanel: Int,
        createdAtSec: Long
    ) {
        serviceScope.launch {
            val deadlineMs = System.currentTimeMillis() + 1_200_000L
            val minTs = (createdAtSec - 5L).coerceAtLeast(0L)
            while (isActive && System.currentTimeMillis() < deadlineMs) {
                val otpFound: String = try {
                    when {
                        sourcePanel == 0 && numberId > 0L -> {
                            val updated = arzenApi.pollNumberOtp(numberId = numberId, waitSeconds = 6).getOrNull()
                            updated?.otp?.ifBlank {
                                Regex("""\b(\d{4,8})\b""").find(updated.message)?.groupValues?.getOrNull(1).orEmpty()
                            }.orEmpty()
                        }
                        sourcePanel == 1 -> smsLyticApi.pollNumberOtp(noPlusNumber, waitSeconds = 8, emptySet(), minTs).getOrNull()?.otp.orEmpty()
                        else -> cloud2009Api.pollNumberOtp(noPlusNumber, waitSeconds = 8, emptySet(), minTs).getOrNull()?.otp.orEmpty()
                    }
                } catch (_: Throwable) {
                    ""
                }
                if (otpFound.isNotBlank()) {
                    localStore.savePendingAutoCopyOtp(otpFound, fullNumber, alreadyCopied = false)
                    localStore.updateCreatedAccountOtp(noPlusNumber, otpFound, "OTP Ready")
                    mainHandler.post {
                        copyToClipboard("Facebook OTP", otpFound)
                    }
                    showStatusInternal("OTP $otpFound ✓", isHighlight = true, autoHideMs = 6500L)
                    return@launch
                }
                delay(120L)
            }
        }
    }

    private fun observeOtpEvents() {
        serviceScope.launch {
            OtpWatchService.liveOtpEvents.collect { event ->
                if (event.otp.isNotBlank()) {
                    mainHandler.post {
                        copyToClipboard("Facebook OTP", event.otp)
                    }
                    showStatusInternal("OTP ${event.otp} ✓", isHighlight = true, autoHideMs = 6500L)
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
        mainHandler.removeCallbacks(resetStuckCreatingRunnable)
        val view = rootContainer
        if (view != null) {
            runCatching { windowManager?.removeView(view) }
        }
        rootContainer = null
        bubbleView = null
        letterView = null
        boltView = null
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
        if (activeInstance?.get() === this) {
            activeInstance = null
        }
        _isRunning.value = false
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "elite_floating_logo_v1"
        private const val NOTIFICATION_ID = 4301

        const val ACTION_START = "com.example.action.START_FLOATING_LOGO"
        const val ACTION_STOP = "com.example.action.STOP_FLOATING_LOGO"
        const val ACTION_SET_STATE = "com.example.action.SET_FLOATING_LOGO_STATE"
        const val ACTION_UPDATE_STATUS = "com.example.action.UPDATE_FLOATING_LOGO_STATUS"
        const val EXTRA_STATUS_TEXT = "extra_floating_status_text"
        const val EXTRA_STATUS_HIGHLIGHT = "extra_floating_status_highlight"
        const val EXTRA_CLEAR_BUSY = "extra_floating_clear_busy"
        const val EXTRA_VISUAL_STATE = "extra_floating_visual_state"
        const val EXTRA_STARTED_AS_FOREGROUND = "extra_started_as_fg"

        @Volatile
        var onBubbleTapHandler: (() -> Unit)? = null

        @Volatile
        private var activeInstance: WeakReference<FloatingCreateService>? = null

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun canDrawOverlaysCompat(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                Settings.canDrawOverlays(context)
            } else {
                true
            }
        }

        private fun isAppForeground(context: Context): Boolean {
            return runCatching {
                val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                val myPid = android.os.Process.myPid()
                val proc = am?.runningAppProcesses?.firstOrNull { it.pid == myPid }
                proc?.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
            }.getOrDefault(false)
        }

        fun start(context: Context): Boolean {
            if (!canDrawOverlaysCompat(context)) return false
            val appCtx = context.applicationContext
            LocalEliteStore.getInstance(appCtx).setOverlayBubbleEnabled(true)
            val existing = activeInstance?.get()
            if (existing != null && existing.rootContainer != null) {
                _isRunning.value = true
                return true
            }
            return runCatching {
                val intent = Intent(appCtx, FloatingCreateService::class.java).apply {
                    action = ACTION_START
                    putExtra(EXTRA_STARTED_AS_FOREGROUND, true)
                }
                if (isAppForeground(appCtx)) {
                    // Use startService when Activity is foreground to avoid ForegroundServiceDidNotStartInTimeException
                    appCtx.startService(intent)
                } else {
                    ContextCompat.startForegroundService(appCtx, intent)
                }
                _isRunning.value = true
                true
            }.getOrDefault(false)
        }

        fun stop(context: Context) {
            val appCtx = context.applicationContext
            LocalEliteStore.getInstance(appCtx).setOverlayBubbleEnabled(false)
            _isRunning.value = false
            val existing = activeInstance?.get()
            if (existing != null) {
                existing.explicitStopRequested = true
                existing.mainHandler.post {
                    existing.removeOverlayView()
                    existing.stopForegroundCompat()
                    existing.stopSelf()
                }
                return
            }
            runCatching {
                val intent = Intent(appCtx, FloatingCreateService::class.java).apply {
                    action = ACTION_STOP
                }
                appCtx.startService(intent)
            }
        }

        fun setBubbleState(
            state: BubbleVisualState,
            statusPill: String? = null,
            isHighlight: Boolean = (state == BubbleVisualState.DONE)
        ) {
            val inst = activeInstance?.get() ?: return
            inst.applyBubbleStateInternal(state)
            if (!statusPill.isNullOrBlank()) {
                inst.showStatusInternal(
                    text = statusPill,
                    isHighlight = isHighlight,
                    autoHideMs = if (isHighlight) 5500L else 3500L
                )
            }
        }

        fun markCreationDone() {
            setBubbleState(BubbleVisualState.DONE)
        }

        fun markCreationIdle(errorPill: String? = null) {
            setBubbleState(BubbleVisualState.IDLE, statusPill = errorPill, isHighlight = false)
        }

        fun updateStatus(
            context: Context,
            text: String,
            isHighlight: Boolean = false,
            clearBusy: Boolean = false
        ) {
            val inst = activeInstance?.get()
            if (inst != null) {
                if (clearBusy) {
                    inst.applyBubbleStateInternal(if (isHighlight) BubbleVisualState.DONE else BubbleVisualState.IDLE)
                }
                if (text.isNotBlank()) {
                    inst.showStatusInternal(text, isHighlight = isHighlight, autoHideMs = if (isHighlight) 5500L else 3500L)
                }
                return
            }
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
