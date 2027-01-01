package com.example.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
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
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

class FloatingCreateService : Service() {

    private var windowManager: WindowManager? = null
    private var bubbleRoot: FrameLayout? = null
    private var bubbleLabel: TextView? = null
    private var statusDot: android.view.View? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var lastTapMs: Long = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        createNotificationChannel()
        startForegroundSafe()
        if (canDrawOverlay(this)) {
            attachBubbleView()
        } else {
            _isRunning.value = false
            stopSelf()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            runCatching {
                com.example.data.LocalEliteStore.getInstance(applicationContext).setOverlayBubbleEnabled(false)
            }
            detachBubbleView()
            _isRunning.value = false
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        if (!canDrawOverlay(this)) {
            _isRunning.value = false
            stopSelf()
            return START_NOT_STICKY
        }
        if (bubbleRoot == null) {
            attachBubbleView()
        }
        _isRunning.value = true
        return START_STICKY
    }

    override fun onDestroy() {
        detachBubbleView()
        _isRunning.value = false
        if (instance === this) {
            instance = null
        }
        super.onDestroy()
    }

    private fun startForegroundSafe() {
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
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    "Floating E Logo",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Keeps the floating E logo quick-start button active"
                    setShowBadge(false)
                }
                nm.createNotificationChannel(ch)
            }
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = Intent(this, FloatingCreateService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("E lite Floating Logo")
            .setContentText("Tap floating E⚡ button anytime to start")
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openPending)
            .addAction(0, "Hide", stopPending)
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
    private fun attachBubbleView() {
        if (bubbleRoot != null) return
        val wm = getSystemService(WINDOW_SERVICE) as? WindowManager ?: return
        windowManager = wm

        val sizePx = dp(52)
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(14)
            y = dp(180)
        }
        layoutParams = params

        val bgDrawable = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(
                Color.parseColor("#0EA5E9"),
                Color.parseColor("#4F46E5"),
                Color.parseColor("#9333EA")
            )
        ).apply {
            shape = GradientDrawable.OVAL
            setStroke(dp(2), Color.parseColor("#FDE047"))
        }

        val root = FrameLayout(this).apply {
            background = bgDrawable
            elevation = dp(8).toFloat()
            contentDescription = "Floating E Logo"
        }

        val label = TextView(this).apply {
            text = "E⚡"
            setTextColor(Color.parseColor("#FFFFFF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }
        root.addView(
            label,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        val dotDrawable = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#38BDF8"))
            setStroke(dp(1), Color.parseColor("#0C1220"))
        }
        val dot = android.view.View(this).apply {
            background = dotDrawable
        }
        val dotSize = dp(11)
        root.addView(
            dot,
            FrameLayout.LayoutParams(dotSize, dotSize, Gravity.TOP or Gravity.END).apply {
                setMargins(0, dp(3), dp(3), 0)
            }
        )

        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        var startX = 0
        var startY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var isDragging = false

        root.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    isDragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (abs(dx) > touchSlop || abs(dy) > touchSlop) {
                        isDragging = true
                    }
                    params.x = startX + dx
                    params.y = startY + dy
                    runCatching { windowManager?.updateViewLayout(root, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!isDragging) {
                        val now = System.currentTimeMillis()
                        if (now - lastTapMs > 450L) {
                            lastTapMs = now
                            onBubbleTapped()
                        }
                    }
                    true
                }
                else -> false
            }
        }

        val added = runCatching {
            wm.addView(root, params)
            true
        }.getOrDefault(false)

        if (added) {
            bubbleRoot = root
            bubbleLabel = label
            statusDot = dot
            _isRunning.value = true
        } else {
            _isRunning.value = false
            stopSelf()
        }
    }

    private fun onBubbleTapped() {
        val handler = onBubbleTapHandler
        if (handler != null) {
            mainHandler.post { runCatching { handler.invoke() } }
        } else {
            runCatching {
                val launch = Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                startActivity(launch)
            }
        }
    }

    private fun updateVisualState(dotColorHex: String) {
        mainHandler.post {
            runCatching {
                val dotBg = statusDot?.background as? GradientDrawable ?: return@runCatching
                dotBg.setColor(Color.parseColor(dotColorHex))
            }
        }
    }

    private fun detachBubbleView() {
        val root = bubbleRoot ?: return
        bubbleRoot = null
        bubbleLabel = null
        statusDot = null
        runCatching {
            windowManager?.removeViewImmediate(root)
        }.onFailure {
            runCatching { windowManager?.removeView(root) }
        }
    }

    companion object {
        private const val CHANNEL_ID = "elite_floating_bubble_v1"
        private const val NOTIFICATION_ID = 7077
        private const val ACTION_STOP = "com.example.action.STOP_FLOATING_E_LOGO"

        @Volatile
        private var instance: FloatingCreateService? = null

        @Volatile
        var onBubbleTapHandler: (() -> Unit)? = null

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun canDrawOverlay(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)
            } else {
                true
            }
        }

        fun startBubble(context: Context): Boolean {
            if (!canDrawOverlay(context)) return false
            val appCtx = context.applicationContext
            val intent = Intent(appCtx, FloatingCreateService::class.java)
            return runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    ContextCompat.startForegroundService(appCtx, intent)
                } else {
                    appCtx.startService(intent)
                }
                true
            }.getOrDefault(false)
        }

        fun stopBubble(context: Context) {
            val appCtx = context.applicationContext
            runCatching {
                appCtx.stopService(Intent(appCtx, FloatingCreateService::class.java))
            }
            _isRunning.value = false
        }

        fun markCreationStarted() {
            instance?.updateVisualState("#FBBF24")
        }

        fun markCreationSuccess() {
            instance?.updateVisualState("#34D399")
        }

        fun markCreationError() {
            instance?.updateVisualState("#FB7185")
        }

        fun markCreationStopped() {
            instance?.updateVisualState("#38BDF8")
        }
    }
}
