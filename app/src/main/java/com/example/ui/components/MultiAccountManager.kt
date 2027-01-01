package com.example.ui.components

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Matrix
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.SparseArray
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.ViewStructure
import android.view.autofill.AutofillValue
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.webkit.ProfileStore
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import org.json.JSONObject
import com.example.data.sanitizeAccountCount
import kotlin.math.hypot

const val FACEBOOK_LOGIN_URL = "https://m.facebook.com"
const val FACEBOOK_LITE_URL = "https://mbasic.facebook.com"
const val FACEBOOK_DESKTOP_URL = "https://www.facebook.com"
const val FACEBOOK_LIMITED_REG_URL = "https://limited.facebook.com/reg/"
const val MODERN_MOBILE_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/135.0.7049.111 Mobile Safari/537.36"
const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/135.0.7049.115 Safari/537.36"

class SyncWebView(context: Context) : WebView(context) {
    var onDragTouchEvent: ((MotionEvent) -> Unit)? = null
    var onUserInteractStart: (() -> Unit)? = null
    var isReplayingTouch: Boolean = false
    var allowFocusInteraction: Boolean = false

    @Volatile
    var isDestroyedSafely: Boolean = false

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private var pendingDownEvent: MotionEvent? = null
    private var downX = 0f
    private var downY = 0f
    private var isDraggingGesture = false

    init {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            importantForContentCapture = View.IMPORTANT_FOR_CONTENT_CAPTURE_NO_EXCLUDE_DESCENDANTS
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching { isAutoHandwritingEnabled = false }
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (isDestroyedSafely || (!allowFocusInteraction && !isReplayingTouch)) {
            return false
        }
        if (!isReplayingTouch) {
            runCatching {
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        onUserInteractStart?.invoke()
                        pendingDownEvent?.recycle()
                        pendingDownEvent = MotionEvent.obtain(ev)
                        downX = ev.x
                        downY = ev.y
                        isDraggingGesture = false
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (!isDraggingGesture) {
                            val dist = hypot(ev.x - downX, ev.y - downY)
                            if (dist > touchSlop) {
                                isDraggingGesture = true
                                pendingDownEvent?.let { down ->
                                    onDragTouchEvent?.invoke(down)
                                    down.recycle()
                                }
                                pendingDownEvent = null
                                onDragTouchEvent?.invoke(ev)
                            }
                        } else {
                            onDragTouchEvent?.invoke(ev)
                        }
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        if (isDraggingGesture) {
                            onDragTouchEvent?.invoke(ev)
                        }
                        pendingDownEvent?.recycle()
                        pendingDownEvent = null
                        isDraggingGesture = false
                    }
                }
            }
        }
        return runCatching { super.dispatchTouchEvent(ev) }.getOrDefault(false)
    }

    override fun requestFocus(direction: Int, previouslyFocusedRect: Rect?): Boolean {
        if (isDestroyedSafely || !allowFocusInteraction || isReplayingTouch) {
            return false
        }
        return runCatching { super.requestFocus(direction, previouslyFocusedRect) }.getOrDefault(false)
    }

    override fun onCheckIsTextEditor(): Boolean {
        if (isDestroyedSafely || !allowFocusInteraction) return false
        return runCatching { super.onCheckIsTextEditor() }.getOrDefault(false)
    }

    @SuppressLint("NewApi")
    override fun getAutofillType(): Int = View.AUTOFILL_TYPE_NONE

    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection? {
        if (isDestroyedSafely || !allowFocusInteraction) return null
        outAttrs.imeOptions = outAttrs.imeOptions or
            EditorInfo.IME_FLAG_NO_EXTRACT_UI or
            EditorInfo.IME_FLAG_NO_FULLSCREEN
        return runCatching { super.onCreateInputConnection(outAttrs) }.getOrNull()
    }

    override fun checkInputConnectionProxy(view: View?): Boolean {
        if (isDestroyedSafely || !allowFocusInteraction) return false
        return runCatching { super.checkInputConnectionProxy(view) }.getOrDefault(false)
    }

    override fun dispatchKeyEvent(event: KeyEvent?): Boolean {
        if (isDestroyedSafely || !allowFocusInteraction) return false
        return runCatching { super.dispatchKeyEvent(event) }.getOrDefault(false)
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        if (isDestroyedSafely) return
        runCatching { super.onSizeChanged(w, h, ow, oh) }
    }

    override fun onFocusChanged(focused: Boolean, direction: Int, previouslyFocusedRect: Rect?) {
        if (isDestroyedSafely) return
        runCatching { super.onFocusChanged(focused, direction, previouslyFocusedRect) }
    }

    override fun dispatchWindowFocusChanged(hasFocus: Boolean) {
        if (isDestroyedSafely) return
        runCatching { super.dispatchWindowFocusChanged(hasFocus) }
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        if (isDestroyedSafely) return
        runCatching { super.onWindowFocusChanged(hasWindowFocus) }
    }

    override fun dispatchWindowVisibilityChanged(visibility: Int) {
        if (isDestroyedSafely) return
        runCatching { super.dispatchWindowVisibilityChanged(visibility) }
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        if (isDestroyedSafely) return
        runCatching { super.onWindowVisibilityChanged(visibility) }
    }

    override fun onProvideVirtualStructure(structure: ViewStructure?) {
        // Intentional no-op: never expose WebView virtual DOM to OEM assistant/autofill services
    }

    override fun onProvideAutofillVirtualStructure(structure: ViewStructure?, flags: Int) {
        // Intentional no-op: prevent Android AutofillManager virtual hierarchy crashes on OTP/Resend SMS fields
    }

    override fun autofill(value: AutofillValue?) {
        // Intentional no-op
    }

    override fun autofill(values: SparseArray<AutofillValue>) {
        // Intentional no-op
    }

    override fun onDetachedFromWindow() {
        runCatching {
            pendingDownEvent?.recycle()
            pendingDownEvent = null
        }
        runCatching { super.onDetachedFromWindow() }
    }
}

class EliteSyncBridge(
    private val paneIndex: Int,
    private val onEventCaptured: (sourcePane: Int, payloadJson: String) -> Unit,
    private val onNumberUsedCaptured: (sourcePane: Int, reason: String) -> Unit,
    private val onNumberFreshCaptured: (sourcePane: Int) -> Unit,
    private val onRegistrationSubmittedCaptured: (sourcePane: Int) -> Unit,
    private val onOtpScreenReachedCaptured: (sourcePane: Int) -> Unit,
    private val onRateLimitCaptured: (sourcePane: Int, url: String) -> Unit,
    private val onAutoPhaseCaptured: (sourcePane: Int, phase: String) -> Unit
) {
    @JavascriptInterface
    fun onAction(payloadJson: String) {
        onEventCaptured(paneIndex, payloadJson)
    }

    @JavascriptInterface
    fun onNumberAlreadyUsed(reason: String) {
        onNumberUsedCaptured(paneIndex, reason)
    }

    @JavascriptInterface
    fun onNumberFreshVerified() {
        onNumberFreshCaptured(paneIndex)
    }

    @JavascriptInterface
    fun onRegistrationSubmitted() {
        onRegistrationSubmittedCaptured(paneIndex)
    }

    @JavascriptInterface
    fun onOtpScreenReached() {
        onOtpScreenReachedCaptured(paneIndex)
    }

    @JavascriptInterface
    fun onRateLimitDetected(url: String) {
        onRateLimitCaptured(paneIndex, url)
    }

    @JavascriptInterface
    fun onAutoPhase(phase: String) {
        onAutoPhaseCaptured(paneIndex, phase)
    }
}

data class PaneAutoTarget(
    var accountSlotIndex: Int = 0,
    var fullNumber: String? = null,
    var noPlusNumber: String? = null,
    var firstName: String? = null,
    var lastName: String? = null,
    var password: String? = null,
    var birthDay: Int = 12,
    var birthMonth: Int = 6,
    var birthYear: Int = 1999,
    var gender: String? = null,
    var otp: String? = null,
    var isAutoCreateRunning: Boolean = false,
    var isFreshCheckRunning: Boolean = false,
    var hasSubmittedRegistration: Boolean = false,
    var pendingRunAutomationAfterFreshCheck: Boolean = true,
    var rateLimitRetryCount: Int = 0,
    var idleRateLimitRetryCount: Int = 0,
    var lastDuplicateReportMs: Long = 0L,
    var lastFreshReportMs: Long = 0L,
    var lastOtpScreenReportMs: Long = 0L,
    var lastRateLimitReportMs: Long = 0L,
    var sessionGeneration: Long = 0L
)

class MultiAccountManager(
    private val context: Context,
    val onFileChooserRequested: (ValueCallback<Array<Uri>>?, WebChromeClient.FileChooserParams?) -> Boolean
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val webViews = mutableMapOf<Int, SyncWebView>()
    private var loginWebView: SyncWebView? = null
    private val defaultUserAgents = mutableMapOf<Int, String>()
    private val compactFlags = mutableMapOf<Int, Boolean>()
    private val paneUaIndices = mutableMapOf<Int, Int>()
    private val pendingRateLimitRunnables = mutableMapOf<Int, Runnable>()
    private var lastUserInteractionMs = 0L

    var onFacebookNumberAlreadyUsed: ((paneIndex: Int, reason: String) -> Unit)? = null
    var onNumberFreshVerified: ((paneIndex: Int) -> Unit)? = null
    var onRegistrationSubmitted: ((slotIndex: Int) -> Unit)? = null
    var onOtpScreenReached: ((paneIndex: Int) -> Unit)? = null
    var onRateLimitRecovered: ((message: String) -> Unit)? = null
    var onRateLimitExhausted: ((paneIndex: Int, reason: String) -> Unit)? = null
    var onAutoCreatePhaseChanged: ((paneIndex: Int, phase: String) -> Unit)? = null

    var isBrowserVisible by mutableStateOf(false)
        private set

    fun setBrowserVisibility(visible: Boolean) {
        isBrowserVisible = visible
        webViews.values.forEach { applyFocusInteractionFlags(it, visible) }
    }

    fun resumeAllBackgroundWebViews() {
        webViews.values.forEach { view ->
            if (!view.isDestroyedSafely) {
                runCatching {
                    view.onResume()
                    view.resumeTimers()
                }
            }
        }
    }

    fun pauseBackgroundWebViewsIfIdle() {
        webViews.entries.forEach { (paneIdx, view) ->
            val target = targetFor(paneIdx)
            val isRunning = target.isAutoCreateRunning || target.isFreshCheckRunning
            if (!isRunning && !view.isDestroyedSafely) {
                runCatching { view.onPause() }
            }
        }
    }

    var loginWebViewGeneration by mutableIntStateOf(0)
        private set

    var loginRecoveryUrl by mutableStateOf("https://m.facebook.com/login/")
        private set

    val paneWebViewGenerations = mutableStateMapOf<Int, Int>()

    private fun applyFocusInteractionFlags(webView: SyncWebView, visible: Boolean) {
        if (webView.isDestroyedSafely) return
        runCatching {
            webView.visibility = if (visible) View.VISIBLE else View.INVISIBLE
            webView.allowFocusInteraction = visible
            webView.isFocusable = visible
            webView.isFocusableInTouchMode = visible
            webView.descendantFocusability = if (visible) {
                ViewGroup.FOCUS_AFTER_DESCENDANTS
            } else {
                ViewGroup.FOCUS_BLOCK_DESCENDANTS
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                // Keep Autofill disabled on embedded WebViews to avoid AutofillManager crashes on OTP resend fields
                webView.importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                webView.importantForContentCapture = View.IMPORTANT_FOR_CONTENT_CAPTURE_NO_EXCLUDE_DESCENDANTS
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                runCatching { webView.isAutoHandwritingEnabled = false }
            }
            if (!visible) {
                webView.clearFocus()
            }
            evalJsSafely(webView, "window.__eliteUiVisible = ${if (visible) "true" else "false"};")
        }
    }

    private val paneTargets = mutableMapOf<Int, PaneAutoTarget>()
    private var sharedBatchCookiesCleared = false
    var loginLoadingProgress by mutableIntStateOf(100)
    var loginError by mutableStateOf<String?>(null)
    var canLoginGoBack by mutableStateOf(false)
        private set

    private fun targetFor(paneIndex: Int): PaneAutoTarget {
        return paneTargets.getOrPut(paneIndex) { PaneAutoTarget() }
    }

    private fun hasIsolatedProfile(paneIndex: Int): Boolean {
        if (paneIndex !in 0..5) return false
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) return false
        return runCatching {
            ProfileStore.getInstance().getProfile("nusha_acc_${paneIndex + 1}") != null
        }.getOrDefault(false)
    }

    fun hasPendingOrActiveSession(paneIndex: Int): Boolean {
        val target = targetFor(paneIndex.coerceIn(0, 5))
        return !target.fullNumber.isNullOrBlank() &&
            (target.isFreshCheckRunning || target.isAutoCreateRunning)
    }

    fun prepareForMultiAccountBatch() {
        val allIsolated = (0 until accountCount).all { hasIsolatedProfile(it) }
        if (allIsolated) return
        sharedBatchCookiesCleared = true
        runCatching { WebStorage.getInstance().deleteAllData() }
        runCatching {
            val cm = CookieManager.getInstance()
            cm.removeAllCookies { runCatching { cm.flush() } }
        }
    }

    var accountCount by mutableIntStateOf(1)
        private set

    var isAutoMode by mutableStateOf(false)
        private set

    var isDarkMode by mutableStateOf(true)
        private set

    var isDesktopMode by mutableStateOf(false)
        private set

    var isTwoXSpeed by mutableStateOf(false)
        private set

    private var _facebookMode by mutableStateOf("Facebook Main")
    val facebookMode: String
        get() = _facebookMode

    var forcedAppPackage by mutableStateOf<String?>(null)
        private set

    var forcedAppLabel by mutableStateOf<String?>("Facebook Main")
        private set

    var isForcedLiteMode by mutableStateOf(false)
        private set

    var isRegistrationMode by mutableStateOf(false)
        private set

    var canGoBackAny by mutableStateOf(false)
        private set

    var lastActivePane by mutableIntStateOf(0)

    val paneLoadingProgress = mutableStateMapOf<Int, Int>()
    val paneErrors = mutableStateMapOf<Int, String?>()

    fun getInitialUrl(): String = when {
        isDesktopMode -> FACEBOOK_DESKTOP_URL
        isForcedLiteMode -> FACEBOOK_LITE_URL
        isRegistrationMode -> FACEBOOK_LIMITED_REG_URL
        else -> FACEBOOK_LOGIN_URL
    }

    fun getSignupUrl(): String = FACEBOOK_LIMITED_REG_URL

    fun getActivePaneUrl(): String? = runCatching {
        webViews[lastActivePane]?.url ?: webViews[0]?.url
    }.getOrNull()

    fun ensureActivePaneLoaded(paneIndex: Int = lastActivePane) {
        val idx = paneIndex.coerceIn(0, (accountCount - 1).coerceAtLeast(0))
        val view = webViews[idx] ?: return
        val cur = runCatching { view.url.orEmpty() }.getOrDefault("")
        if (cur.isBlank() || cur == "about:blank") {
            runCatching { view.loadUrl(getInitialUrl()) }
        }
    }

    fun refreshBackState() {
        canGoBackAny = (0 until accountCount).any { idx ->
            runCatching { webViews[idx]?.canGoBack() == true }.getOrDefault(false)
        }
    }

    private fun evalJsSafely(view: WebView?, js: String, callback: ValueCallback<String>? = null) {
        if (view == null || (view as? SyncWebView)?.isDestroyedSafely == true) return
        runCatching { view.evaluateJavascript(js, callback) }
    }

    fun destroyWebViewSafely(view: SyncWebView?) {
        if (view == null || view.isDestroyedSafely) return
        view.isDestroyedSafely = true
        view.allowFocusInteraction = false
        view.onDragTouchEvent = null
        view.onUserInteractStart = null
        runCatching {
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager
            imm?.hideSoftInputFromWindow(view.windowToken, 0)
        }
        runCatching {
            view.clearFocus()
            view.stopLoading()
            view.onPause()
            view.webChromeClient = null
            view.webViewClient = android.webkit.WebViewClient()
            view.removeJavascriptInterface("EliteBridge")
            (view.parent as? ViewGroup)?.removeView(view)
            view.removeAllViews()
            view.destroy()
        }
    }

    fun updateAccountCount(newCount: Int, enableAutoSync: Boolean = false) {
        val clamped = sanitizeAccountCount(newCount)
        accountCount = clamped
        isAutoMode = if (clamped > 1) enableAutoSync else false
        if (lastActivePane >= clamped) {
            lastActivePane = 0
        }
        val keysToRemove = webViews.keys.filter { it >= clamped }
        keysToRemove.forEach { idx ->
            destroyWebViewSafely(webViews.remove(idx))
            paneTargets.remove(idx)
            defaultUserAgents.remove(idx)
            compactFlags.remove(idx)
            paneLoadingProgress.remove(idx)
            paneErrors.remove(idx)
        }
        refreshMultiSyncJsFlags()
        refreshBackState()
    }

    fun updateAutoMode(enabled: Boolean) {
        isAutoMode = if (accountCount > 1) enabled else false
        refreshMultiSyncJsFlags()
    }

    private fun refreshMultiSyncJsFlags() {
        val syncActiveFlag = if (isAutoMode && accountCount > 1) "true" else "false"
        for (idx in 0 until accountCount) {
            evalJsSafely(webViews[idx], "window.__eliteMultiSyncActive = $syncActiveFlag;")
        }
    }

    fun updateDarkMode(enabled: Boolean) {
        isDarkMode = enabled
        for (idx in 0 until accountCount) {
            webViews[idx]?.let { applyDarkModeCss(it, enabled) }
        }
    }

    fun updateTwoXSpeed(enabled: Boolean) {
        isTwoXSpeed = enabled
        for (idx in 0 until accountCount) {
            webViews[idx]?.let { applySpeedModeJs(it, enabled) }
        }
    }

    fun setFacebookMode(mode: String) {
        val isReg = mode.equals("Facebook Registration", ignoreCase = true) ||
            mode.contains("reg", ignoreCase = true) ||
            mode.contains("limited", ignoreCase = true)
        val isBasic = mode.equals("Facebook Basic", ignoreCase = true) ||
            mode.equals("Facebook basic", ignoreCase = true) ||
            mode.equals("Facebook beta", ignoreCase = true) ||
            mode.contains("mbasic", ignoreCase = true)
        val isDesktop = mode.equals("Facebook Desktop", ignoreCase = true) ||
            mode.equals("Facebook desktop", ignoreCase = true)
        _facebookMode = when {
            isDesktop -> "Facebook Desktop"
            isBasic -> "Facebook Basic"
            isReg -> "Facebook Registration"
            else -> "Facebook Main"
        }
        forcedAppPackage = null
        forcedAppLabel = _facebookMode
        isForcedLiteMode = isBasic
        isRegistrationMode = isReg
        isDesktopMode = isDesktop

        val targetUrl = getInitialUrl()
        val targetHost = when {
            isDesktop -> "://www.facebook.com"
            isBasic -> "://mbasic.facebook.com"
            isReg -> "://limited.facebook.com"
            else -> "://m.facebook.com"
        }
        for (idx in 0 until accountCount) {
            targetFor(idx).idleRateLimitRetryCount = 0
            val view = webViews[idx] ?: continue
            val isCompact = compactFlags[idx] ?: false
            applyViewSettings(view, idx, isCompact, isDesktop)
            val currentUrl = runCatching { view.url.orEmpty() }.getOrDefault("")
            runCatching {
                when {
                    isReg -> view.loadUrl(FACEBOOK_LIMITED_REG_URL)
                    currentUrl.isBlank() || currentUrl == "about:blank" -> view.loadUrl(targetUrl)
                    !currentUrl.contains(targetHost) -> {
                        val rewritten = currentUrl
                            .replace("://m.facebook.com", targetHost)
                            .replace("://mbasic.facebook.com", targetHost)
                            .replace("://www.facebook.com", targetHost)
                            .replace("://web.facebook.com", targetHost)
                            .replace("://limited.facebook.com", targetHost)
                        view.loadUrl(rewritten)
                    }
                    else -> view.reload()
                }
            }
        }
        refreshBackState()
    }

    fun selectForcedApp(app: InstalledFacebookApp?) {
        setFacebookMode(if (app?.isLite == true) "Facebook Basic" else "Facebook Main")
    }

    fun runForceInsideElite(app: InstalledFacebookApp?, rawTargetUrl: String?) {
        setFacebookMode(if (app?.isLite == true) "Facebook Basic" else "Facebook Main")
        val explicitTarget = resolveInsideFacebookUrl(rawTargetUrl) ?: return
        for (idx in 0 until accountCount) {
            val view = webViews[idx] ?: continue
            if (isAutoMode || idx == lastActivePane) {
                runCatching { view.loadUrl(explicitTarget) }
            }
        }
    }

    fun resolveInsideFacebookUrl(rawUrl: String?): String? {
        val trimmed = rawUrl?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val base = when {
            isDesktopMode -> "https://www.facebook.com"
            isForcedLiteMode -> "https://mbasic.facebook.com"
            isRegistrationMode -> "https://limited.facebook.com"
            else -> "https://m.facebook.com"
        }
        return when {
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> {
                try {
                    val uri = Uri.parse(trimmed)
                    if (uri.host?.contains("l.facebook.com", ignoreCase = true) == true) {
                        val unwrapped = uri.getQueryParameter("u")
                        if (!unwrapped.isNullOrBlank()) return unwrapped
                    }
                } catch (_: Throwable) {
                }
                trimmed
            }
            trimmed.startsWith("fb://facewebmodal/f") -> {
                try {
                    val uri = Uri.parse(trimmed)
                    uri.getQueryParameter("href") ?: "$base/"
                } catch (_: Throwable) {
                    "$base/"
                }
            }
            trimmed.startsWith("fb://group/") -> {
                val id = trimmed.removePrefix("fb://group/").trim('/')
                "$base/groups/$id"
            }
            trimmed.startsWith("fb://profile/") -> {
                val id = trimmed.removePrefix("fb://profile/").trim('/')
                "$base/profile.php?id=$id"
            }
            trimmed.startsWith("fb://page/") -> {
                val id = trimmed.removePrefix("fb://page/").trim('/')
                "$base/$id"
            }
            trimmed.startsWith("fb://story/") -> {
                val id = trimmed.removePrefix("fb://story/").trim('/')
                "$base/story.php?story_fbid=$id"
            }
            trimmed.startsWith("fb://photo/") -> {
                val id = trimmed.removePrefix("fb://photo/").trim('/')
                "$base/photo.php?fbid=$id"
            }
            trimmed.startsWith("fb://video/") -> {
                val id = trimmed.removePrefix("fb://video/").trim('/')
                "$base/watch/?v=$id"
            }
            trimmed.startsWith("fb://notifications") -> "$base/notifications.php"
            trimmed.startsWith("fb://friends") -> "$base/friends/"
            trimmed.startsWith("fb-messenger://") -> "$base/messages/"
            trimmed.startsWith("fb://") -> "$base/"
            trimmed.contains("facebook.com", ignoreCase = true) ||
                trimmed.contains("fb.me", ignoreCase = true) ||
                trimmed.contains("fb.watch", ignoreCase = true) ||
                trimmed.contains("fb.com", ignoreCase = true) ->
                "https://$trimmed"
            else -> "$base/${trimmed.trimStart('/')}"
        }
    }

    fun updateDesktopMode(enabled: Boolean) {
        if (isDesktopMode == enabled) return
        setFacebookMode(
            when {
                enabled -> "Facebook Desktop"
                isForcedLiteMode -> "Facebook Basic"
                isRegistrationMode -> "Facebook Registration"
                else -> "Facebook Main"
            }
        )
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun configureWebView(webView: SyncWebView, paneIndex: Int, isCompactWidth: Boolean) {
        webViews[paneIndex] = webView
        compactFlags[paneIndex] = isCompactWidth

        runCatching {
            if (paneIndex in 0..5 && WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
                try {
                    val profileName = "nusha_acc_${paneIndex + 1}"
                    val profileCache = java.io.File(context.cacheDir, "WebView/$profileName/HTTP Cache/Code Cache")
                    java.io.File(profileCache, "js").mkdirs()
                    java.io.File(profileCache, "wasm").mkdirs()
                    WebViewCompat.setProfile(webView, profileName)
                    val profile = ProfileStore.getInstance().getProfile(profileName)
                    profile?.cookieManager?.let { cm ->
                        cm.setAcceptCookie(true)
                        cm.setAcceptThirdPartyCookies(webView, true)
                    }
                } catch (_: Throwable) {
                    val cm = CookieManager.getInstance()
                    cm.setAcceptCookie(true)
                    cm.setAcceptThirdPartyCookies(webView, true)
                }
            } else {
                val cm = CookieManager.getInstance()
                cm.setAcceptCookie(true)
                cm.setAcceptThirdPartyCookies(webView, true)
            }
        }

        defaultUserAgents[paneIndex] = runCatching { webView.settings.userAgentString }.getOrDefault(MODERN_MOBILE_USER_AGENT)
        applyViewSettings(webView, paneIndex, isCompactWidth, isDesktopMode)
        applyFocusInteractionFlags(webView, isBrowserVisible)
        runCatching {
            webView.onResume()
            webView.resumeTimers()
        }

        webView.isVerticalScrollBarEnabled = false
        webView.isHorizontalScrollBarEnabled = false
        webView.isHapticFeedbackEnabled = false
        webView.isSoundEffectsEnabled = false
        evalJsSafely(webView, "window.__eliteMuteCreation = true;")

        webView.onUserInteractStart = {
            lastActivePane = paneIndex
            lastUserInteractionMs = System.currentTimeMillis()
        }

        webView.onDragTouchEvent = { ev ->
            mirrorDragTouchEvent(paneIndex, ev)
        }

        runCatching { webView.removeJavascriptInterface("EliteBridge") }
        webView.addJavascriptInterface(
            EliteSyncBridge(
                paneIndex = paneIndex,
                onEventCaptured = { sourcePane, payloadJson ->
                    handleCapturedJsEvent(sourcePane, payloadJson)
                },
                onNumberUsedCaptured = { sourcePane, reason ->
                    mainHandler.post {
                        val target = targetFor(sourcePane)
                        val now = System.currentTimeMillis()
                        val sessionActive = target.isAutoCreateRunning || target.isFreshCheckRunning
                        if (sessionActive && target.fullNumber != null && now - target.lastDuplicateReportMs > 900L) {
                            target.lastDuplicateReportMs = now
                            target.isFreshCheckRunning = false
                            target.isAutoCreateRunning = false
                            onFacebookNumberAlreadyUsed?.invoke(target.accountSlotIndex, reason)
                        }
                    }
                },
                onNumberFreshCaptured = { sourcePane ->
                    mainHandler.post {
                        val target = targetFor(sourcePane)
                        val now = System.currentTimeMillis()
                        if (target.isFreshCheckRunning && target.fullNumber != null && now - target.lastFreshReportMs > 900L) {
                            target.lastFreshReportMs = now
                            onNumberFreshVerified?.invoke(target.accountSlotIndex)
                        }
                    }
                },
                onRegistrationSubmittedCaptured = { sourcePane ->
                    mainHandler.post {
                        val target = targetFor(sourcePane)
                        if (target.isAutoCreateRunning) {
                            target.hasSubmittedRegistration = true
                            onRegistrationSubmitted?.invoke(target.accountSlotIndex)
                        }
                    }
                },
                onOtpScreenReachedCaptured = { sourcePane ->
                    mainHandler.post {
                        val target = targetFor(sourcePane)
                        val now = System.currentTimeMillis()
                        val curUrl = runCatching { webViews[sourcePane]?.url.orEmpty().lowercase() }.getOrDefault("")
                        val validPage = curUrl.contains("facebook.com") && !curUrl.contains("about:blank")
                        if (validPage &&
                            target.isAutoCreateRunning &&
                            target.hasSubmittedRegistration &&
                            now - target.lastOtpScreenReportMs > 1200L
                        ) {
                            target.lastOtpScreenReportMs = now
                            val completedSlotIdx = target.accountSlotIndex
                            stopAutoCreateAutomationForPane(sourcePane)
                            onOtpScreenReached?.invoke(completedSlotIdx)
                        }
                    }
                },
                onRateLimitCaptured = { sourcePane, url ->
                    mainHandler.post {
                        val target = targetFor(sourcePane)
                        val now = System.currentTimeMillis()
                        if (now - target.lastRateLimitReportMs > 2500L) {
                            target.lastRateLimitReportMs = now
                            handleRateLimitDetected(sourcePane, url)
                        }
                    }
                },
                onAutoPhaseCaptured = { sourcePane, phase ->
                    mainHandler.post {
                        if (phase.isNotBlank()) {
                            onAutoCreatePhaseChanged?.invoke(targetFor(sourcePane).accountSlotIndex, phase)
                        }
                    }
                }
            ),
            "EliteBridge"
        )
        refreshBackState()

        // If a batch session was already queued for this pane before AndroidView finished mounting, launch it now
        val queued = targetFor(paneIndex)
        if (!queued.fullNumber.isNullOrBlank() && (queued.isFreshCheckRunning || queued.isAutoCreateRunning)) {
            mainHandler.post {
                val mounted = webViews[paneIndex] ?: return@post
                launchConfiguredSessionOnView(mounted, paneIndex)
            }
        }
    }

    private fun uaForPane(paneIndex: Int): String {
        val idx = paneUaIndices.getOrPut(paneIndex) {
            paneIndex.coerceAtLeast(0) % MOBILE_UA_POOL.size
        }
        return MOBILE_UA_POOL[idx.coerceIn(0, MOBILE_UA_POOL.lastIndex)]
    }

    private fun rotatePaneUserAgent(paneIndex: Int) {
        val current = paneUaIndices[paneIndex] ?: (paneIndex.coerceAtLeast(0) % MOBILE_UA_POOL.size)
        val step = 1 + (paneIndex.coerceAtLeast(0) % 3)
        paneUaIndices[paneIndex] = (current + step) % MOBILE_UA_POOL.size
    }

    private fun buildModernMobileUa(rawDefaultUa: String?, paneIndex: Int = -1): String {
        if (paneIndex in 0..5) {
            return uaForPane(paneIndex)
        }
        val raw = rawDefaultUa.orEmpty()
        if (raw.isBlank()) return MODERN_MOBILE_USER_AGENT
        // Strip Android WebView markers ("; wv" and "Version/4.0") so Facebook serves the latest modern Mobile Chrome web version instead of legacy WebView fallback
        val cleaned = raw
            .replace("; wv)", ")")
            .replace("; wv;", ";")
            .replace(Regex("""\bVersion/\d+(?:\.\d+)*\s*"""), "")
            .replace(Regex("""\s{2,}"""), " ")
            .trim()
        val chromeMatch = Regex("""Chrome/(\d+)""").find(cleaned)
        val chromeMajor = chromeMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
        return if (cleaned.contains("Chrome/") && chromeMajor >= 130) {
            cleaned
        } else {
            MODERN_MOBILE_USER_AGENT
        }
    }

    private fun applyViewSettings(
        webView: SyncWebView,
        paneIndex: Int,
        isCompactWidth: Boolean,
        desktopMode: Boolean
    ) {
        val baseMobileUa = defaultUserAgents[paneIndex] ?: webView.settings.userAgentString
        val effectiveMobileUa = buildModernMobileUa(baseMobileUa, paneIndex)

        webView.settings.apply {
            javaScriptEnabled = true
            javaScriptCanOpenWindowsAutomatically = true
            domStorageEnabled = true
            allowFileAccess = true
            allowContentAccess = true
            mediaPlaybackRequiresUserGesture = (paneIndex != LOGIN_PANE_INDEX)
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = desktopMode
            displayZoomControls = false
            setSupportZoom(desktopMode)
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            cacheMode = WebSettings.LOAD_DEFAULT
            @Suppress("DEPRECATION")
            saveFormData = false
            setGeolocationEnabled(false)

            if (desktopMode) {
                userAgentString = DESKTOP_USER_AGENT
                textZoom = 100
            } else {
                userAgentString = effectiveMobileUa
                textZoom = if (isCompactWidth) 88 else 100
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                if (paneIndex == LOGIN_PANE_INDEX || paneIndex == lastActivePane) {
                    webView.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, true)
                }
            }
        }

        try {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST)) {
                @Suppress("DEPRECATION")
                WebSettingsCompat.setRequestedWithHeaderOriginAllowList(webView.settings, emptySet())
            }
        } catch (_: Throwable) {
        }

        when {
            desktopMode -> webView.setInitialScale(0)
            isCompactWidth -> webView.setInitialScale(78)
            else -> webView.setInitialScale(0)
        }
    }

    fun updatePaneDensity(paneIndex: Int, isCompactWidth: Boolean) {
        compactFlags[paneIndex] = isCompactWidth
        val view = webViews[paneIndex] ?: return
        val target = targetFor(paneIndex)
        val effectiveDesktop = if (target.isAutoCreateRunning || target.isFreshCheckRunning) false else isDesktopMode
        applyViewSettings(view, paneIndex, isCompactWidth, effectiveDesktop)
    }

    fun unregisterWebView(paneIndex: Int) {
        destroyWebViewSafely(webViews.remove(paneIndex))
        defaultUserAgents.remove(paneIndex)
        compactFlags.remove(paneIndex)
        paneLoadingProgress.remove(paneIndex)
        paneErrors.remove(paneIndex)
        refreshBackState()
    }

    fun destroyPaneWebViewIfMatch(paneIndex: Int, view: SyncWebView) {
        if (webViews[paneIndex] === view) {
            webViews.remove(paneIndex)
        }
        destroyWebViewSafely(view)
        refreshBackState()
    }

    fun handleRenderProcessCrash(paneIndex: Int) {
        mainHandler.post {
            destroyWebViewSafely(webViews.remove(paneIndex))
            paneErrors[paneIndex] = null
            paneLoadingProgress[paneIndex] = 100
            paneWebViewGenerations[paneIndex] = (paneWebViewGenerations[paneIndex] ?: 0) + 1
            refreshBackState()
        }
    }

    fun handleLoginRenderProcessCrash(lastUrl: String? = null) {
        mainHandler.post {
            val safeUrl = lastUrl?.trim()?.takeIf {
                (it.startsWith("http://") || it.startsWith("https://")) && !it.startsWith("about:blank")
            } ?: "https://m.facebook.com/login/"
            loginRecoveryUrl = safeUrl
            destroyWebViewSafely(loginWebView)
            loginWebView = null
            loginError = null
            loginLoadingProgress = 100
            canLoginGoBack = false
            loginWebViewGeneration += 1
        }
    }

    fun injectAppAndSyncScripts(webView: WebView) {
        val paneIndex = webViews.entries.firstOrNull { it.value === webView }?.key ?: -1
        val syncActiveFlag = if (isAutoMode && accountCount > 1) "true" else "false"
        evalJsSafely(webView, "window.__eliteMuteCreation = true; window.__eliteMultiSyncActive = $syncActiveFlag;")
        evalJsSafely(webView, APP_SHELL_JS)
        evalJsSafely(webView, SYNC_LISTENER_JS)
        evalJsSafely(webView, AUTO_CREATE_WATCHER_JS)
        applyDarkModeCss(webView, isDarkMode)
        applySpeedModeJs(webView, isTwoXSpeed)
        if (paneIndex >= 0) {
            pushAutoFillTargetsToView(webView, paneIndex, forceFill = false)
        }
    }

    fun reportConnectionErrorPhase(paneIndex: Int, description: String) {
        val target = targetFor(paneIndex)
        if (target.isAutoCreateRunning || target.isFreshCheckRunning) {
            val clean = description.trim().ifBlank { "Network error" }
            onAutoCreatePhaseChanged?.invoke(paneIndex, "Connection error: $clean")
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun configureLoginWebView(webView: SyncWebView) {
        loginWebView = webView
        runCatching {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
                val profileCache = java.io.File(context.cacheDir, "WebView/$LOGIN_PROFILE_NAME/HTTP Cache/Code Cache")
                java.io.File(profileCache, "js").mkdirs()
                java.io.File(profileCache, "wasm").mkdirs()
                WebViewCompat.setProfile(webView, LOGIN_PROFILE_NAME)
                val profile = ProfileStore.getInstance().getProfile(LOGIN_PROFILE_NAME)
                val cm = profile?.cookieManager ?: CookieManager.getInstance()
                cm.setAcceptCookie(true)
                cm.setAcceptThirdPartyCookies(webView, true)
            } else {
                val cm = CookieManager.getInstance()
                cm.setAcceptCookie(true)
                cm.setAcceptThirdPartyCookies(webView, true)
            }
        }

        defaultUserAgents[LOGIN_PANE_INDEX] =
            runCatching { webView.settings.userAgentString }.getOrDefault(MODERN_MOBILE_USER_AGENT)
        applyViewSettings(webView, paneIndex = LOGIN_PANE_INDEX, isCompactWidth = false, desktopMode = false)
        applyFocusInteractionFlags(webView, true)
        runCatching {
            webView.onResume()
            webView.resumeTimers()
        }
        webView.isVerticalScrollBarEnabled = false
        webView.isHorizontalScrollBarEnabled = false
        webView.isHapticFeedbackEnabled = true
        refreshLoginBackState()
    }

    fun unregisterLoginWebView() {
        destroyWebViewSafely(loginWebView)
        loginWebView = null
        defaultUserAgents.remove(LOGIN_PANE_INDEX)
        loginLoadingProgress = 100
        loginError = null
        canLoginGoBack = false
    }

    fun destroyLoginWebViewIfMatch(view: SyncWebView) {
        if (loginWebView === view) {
            loginWebView = null
        }
        destroyWebViewSafely(view)
        canLoginGoBack = false
    }

    fun refreshLoginBackState() {
        canLoginGoBack = runCatching { loginWebView?.canGoBack() == true }.getOrDefault(false)
    }

    fun goBackLoginWebView(): Boolean {
        val view = loginWebView ?: return false
        return runCatching {
            if (view.canGoBack()) {
                view.goBack()
                refreshLoginBackState()
                true
            } else {
                false
            }
        }.getOrDefault(false)
    }

    fun reloadLoginWebView() {
        loginError = null
        val view = loginWebView ?: return
        runCatching {
            if (view.url.isNullOrBlank() || view.url == "about:blank") {
                view.loadUrl("https://m.facebook.com/login/")
            } else {
                view.reload()
            }
        }
    }

    fun injectLoginCredentialsJs(view: WebView?, numberOrEmail: String, password: String) {
        if (view == null || numberOrEmail.isBlank()) return
        if ((view as? SyncWebView)?.isDestroyedSafely == true) return
        val qNum = JSONObject.quote(numberOrEmail.trim())
        val qPass = JSONObject.quote(password)
        val js = """
            (function() {
                var urlLower = (window.location && window.location.href ? window.location.href : '').toLowerCase();
                if (urlLower.indexOf('checkpoint') !== -1 || urlLower.indexOf('confirm') !== -1 ||
                    urlLower.indexOf('two_step') !== -1 || urlLower.indexOf('recover') !== -1 ||
                    urlLower.indexOf('sms') !== -1 || urlLower.indexOf('verify') !== -1 ||
                    urlLower.indexOf('resend') !== -1 || urlLower.indexOf('send_code') !== -1 ||
                    urlLower.indexOf('otp') !== -1 || urlLower.indexOf('change_number') !== -1) {
                    return;
                }
                var targetNum = $qNum;
                var targetPass = $qPass;
                var attempts = 0;
                function setVal(el, v) {
                    if (!el || !v) return;
                    var proto = HTMLInputElement.prototype;
                    var desc = Object.getOwnPropertyDescriptor(proto, 'value');
                    if (desc && desc.set) desc.set.call(el, v); else el.value = v;
                    el.dispatchEvent(new Event('input', { bubbles: true }));
                    el.dispatchEvent(new Event('change', { bubbles: true }));
                }
                function tryFill() {
                    try {
                        attempts++;
                        var emailEl = document.querySelector('input[name="email"], input[id="m_login_email"], input[type="tel"], input[type="text"]');
                        var passEl = document.querySelector('input[name="pass"], input[id="m_login_password"], input[type="password"]');
                        if (emailEl && !emailEl.dataset.elitePrefilled) {
                            setVal(emailEl, targetNum);
                            emailEl.dataset.elitePrefilled = '1';
                        }
                        if (passEl && targetPass && !passEl.dataset.elitePrefilled) {
                            setVal(passEl, targetPass);
                            passEl.dataset.elitePrefilled = '1';
                        }
                        if ((!emailEl || (targetPass && !passEl)) && attempts < 12) {
                            setTimeout(tryFill, 250);
                        }
                    } catch (e) {}
                }
                tryFill();
            })();
        """.trimIndent()
        evalJsSafely(view, js)
    }

    fun resolveLoginFacebookUrl(rawUrl: String?): String? {
        val trimmed = rawUrl?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val base = "https://m.facebook.com"
        return when {
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> {
                try {
                    val uri = Uri.parse(trimmed)
                    if (uri.host?.contains("l.facebook.com", ignoreCase = true) == true) {
                        val unwrapped = uri.getQueryParameter("u")
                        if (!unwrapped.isNullOrBlank()) return unwrapped
                    }
                } catch (_: Throwable) {
                }
                trimmed
            }
            trimmed.startsWith("fb://") -> "$base/"
            trimmed.startsWith("fb-messenger://") -> "$base/messages/"
            else -> "$base/${trimmed.trimStart('/')}"
        }
    }

    fun clearLoginSessionData(onComplete: () -> Unit) {
        loginError = null
        runCatching {
            loginWebView?.apply {
                clearCache(true)
                clearHistory()
                clearFormData()
                clearSslPreferences()
            }
        }
        val invoked = java.util.concurrent.atomic.AtomicBoolean(false)
        val finishOnce = {
            if (invoked.compareAndSet(false, true)) {
                mainHandler.post {
                    runCatching { loginWebView?.loadUrl("https://m.facebook.com/login/") }
                    refreshLoginBackState()
                    onComplete()
                }
            }
        }
        mainHandler.postDelayed(finishOnce, 600L)
        if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
            val handled = runCatching {
                val profile = ProfileStore.getInstance().getProfile(LOGIN_PROFILE_NAME)
                if (profile != null) {
                    runCatching { profile.webStorage.deleteAllData() }
                    profile.cookieManager.removeAllCookies {
                        runCatching { profile.cookieManager.flush() }
                        finishOnce()
                    }
                    true
                } else {
                    false
                }
            }.getOrDefault(false)
            if (handled) return
        }
        runCatching {
            val cm = CookieManager.getInstance()
            cm.removeAllCookies {
                runCatching { cm.flush() }
                finishOnce()
            }
        }.onFailure {
            finishOnce()
        }
    }

    fun copyLoginUid(onResult: (success: Boolean, message: String) -> Unit) {
        val cookies = collectFacebookCookies(LOGIN_PANE_INDEX)
        val cookieUid = Regex("""(?:^|;\s*)c_user=(\d+)""").find(cookies)?.groupValues?.getOrNull(1)
        if (!cookieUid.isNullOrBlank() && cookieUid != "0") {
            copyToClipboard("Facebook UID", cookieUid)
            onResult(true, "UID copied: $cookieUid")
            return
        }
        val view = loginWebView
        if (view == null) {
            onResult(false, "Login to Facebook first to copy UID")
            return
        }
        extractUidFromWebView(view, label = "Facebook UID", onResult = onResult)
    }

    fun copyLoginCookies(onResult: (success: Boolean, message: String) -> Unit) {
        val cookieStr = collectFacebookCookies(LOGIN_PANE_INDEX)
        if (cookieStr.isNotBlank()) {
            copyToClipboard("Facebook Cookies", cookieStr)
            val count = cookieStr.split(";").size
            onResult(true, "Cookies copied ($count items)")
            return
        }
        val view = loginWebView
        if (view == null) {
            onResult(false, "No cookies found yet. Login first!")
            return
        }
        evalJsSafely(view, "(function(){ return document.cookie || ''; })();") { result ->
            val cleaned = decodeJsString(result)
            if (cleaned.isNotBlank()) {
                copyToClipboard("Facebook Cookies", cleaned)
                onResult(true, "Cookies copied!")
            } else {
                onResult(false, "No cookies found yet. Login first!")
            }
        }
    }

    fun isNumberActiveOnPane(paneIndex: Int, noPlusNumber: String): Boolean {
        val clean = noPlusNumber.filter { it.isDigit() }
        if (clean.isBlank()) return false
        val idx = paneIndex.coerceIn(0, 5)
        return targetFor(idx).noPlusNumber?.filter { it.isDigit() } == clean
    }

    fun startFacebookAutoCreateForPane(
        paneIndex: Int,
        fullNumber: String,
        noPlusNumber: String,
        firstName: String,
        lastName: String,
        password: String,
        birthDay: Int,
        birthMonth: Int,
        birthYear: Int,
        gender: String,
        runAutomation: Boolean = true,
        checkFreshFirst: Boolean = false,
        accountSlotIndex: Int = paneIndex
    ) {
        val idx = paneIndex.coerceIn(0, 5)
        val cleanDigits = noPlusNumber.ifBlank { fullNumber }.filter { it.isDigit() }
        val cleanFull = if (cleanDigits.isNotBlank()) "+$cleanDigits" else fullNumber.trim()

        val target = targetFor(idx)
        target.accountSlotIndex = accountSlotIndex
        target.sessionGeneration++
        target.isFreshCheckRunning = checkFreshFirst
        target.hasSubmittedRegistration = false
        target.pendingRunAutomationAfterFreshCheck = runAutomation
        target.isAutoCreateRunning = runAutomation && !checkFreshFirst
        target.rateLimitRetryCount = 0
        target.idleRateLimitRetryCount = 0
        target.lastDuplicateReportMs = 0L
        target.lastFreshReportMs = 0L
        target.lastOtpScreenReportMs = 0L
        target.lastRateLimitReportMs = 0L
        target.fullNumber = cleanFull
        target.noPlusNumber = cleanDigits
        target.firstName = firstName
        target.lastName = lastName
        target.password = password
        target.birthDay = birthDay
        target.birthMonth = birthMonth
        target.birthYear = birthYear
        target.gender = gender
        target.otp = null

        val view = webViews[idx] ?: return
        launchConfiguredSessionOnView(view, idx)
    }

    private fun launchConfiguredSessionOnView(view: SyncWebView, idx: Int) {
        val target = targetFor(idx)
        val launchGeneration = target.sessionGeneration
        val signupUrl = getSignupUrl()
        val identifyUrl = "https://mbasic.facebook.com/login/identify/?ctx=recover"

        // Always use Mobile Chrome UA for registration & number checks
        if (target.isAutoCreateRunning || target.isFreshCheckRunning) {
            rotatePaneUserAgent(idx)
            applyViewSettings(view, idx, compactFlags[idx] ?: false, desktopMode = false)
        }

        // Disable watcher flags & leave previous page immediately so prior OTP screen DOM never triggers for next slot
        evalJsSafely(
            view,
            """
            window.__eliteAutoCreateActive = false;
            window.__eliteFreshCheckActive = false;
            window.__eliteRegSubmitted = false;
            window.__eliteOtpNotified = false;
            window.__eliteDupBlocked = false;
            window.__eliteFreshSubmitted = false;
            window.__eliteFreshNotified = false;
            window.__eliteRateLimitHandled = false;
            window.__eliteLastDupText = '';
            window.__eliteLastPhase = '';
            window.__eliteStepLast = {};
            window.__eliteFieldReadyAt = {};
            window.__elitePhoneRetryCount = 0;
            window.__elitePhoneFormatMode = 0;
            window.__eliteReadyToSubmitAt = 0;
            window.__eliteAgreeReadyAt = 0;
            window.__eliteSaveInfoReadyAt = 0;
            window.__eliteSaveInfoClicks = 0;
            window.__eliteUiVisible = ${if (isBrowserVisible) "true" else "false"};
            """.trimIndent()
        )
        val launchDelayMs = when {
            accountCount >= 4 -> idx * 45L
            accountCount > 1 -> idx * 30L
            else -> 0L
        }
        if (target.isFreshCheckRunning) {
            runCatching {
                view.stopLoading()
            }
            clearPaneWebStorageQuietly(idx)
            clearCookiesQuietly(idx) {
                if (targetFor(idx).sessionGeneration != launchGeneration) return@clearCookiesQuietly
                pushAutoFillTargetsToView(view, idx, forceFill = false)
                if (launchDelayMs == 0L) {
                    runCatching { view.loadUrl(identifyUrl) }
                } else {
                    mainHandler.postDelayed({
                        if (targetFor(idx).sessionGeneration == launchGeneration) {
                            runCatching { view.loadUrl(identifyUrl) }
                        }
                    }, launchDelayMs)
                }
            }
        } else if (target.isAutoCreateRunning) {
            runCatching {
                view.stopLoading()
            }
            clearPaneWebStorageQuietly(idx)
            clearCookiesQuietly(idx) {
                if (targetFor(idx).sessionGeneration != launchGeneration) return@clearCookiesQuietly
                pushAutoFillTargetsToView(view, idx, forceFill = false)
                if (launchDelayMs == 0L) {
                    runCatching { view.loadUrl(signupUrl) }
                } else {
                    mainHandler.postDelayed({
                        if (targetFor(idx).sessionGeneration == launchGeneration) {
                            runCatching { view.loadUrl(signupUrl) }
                        }
                    }, launchDelayMs)
                }
            }
        } else {
            pushAutoFillTargetsToView(view, idx, forceFill = false)
        }
    }

    fun startFacebookAutoCreateWithNumber(
        fullNumber: String,
        noPlusNumber: String,
        firstName: String,
        lastName: String,
        password: String,
        birthDay: Int,
        birthMonth: Int,
        birthYear: Int,
        gender: String,
        runAutomation: Boolean = true,
        checkFreshFirst: Boolean = false
    ) {
        val targetPane = lastActivePane.coerceIn(0, (accountCount - 1).coerceAtLeast(0))
        startFacebookAutoCreateForPane(
            paneIndex = targetPane,
            fullNumber = fullNumber,
            noPlusNumber = noPlusNumber,
            firstName = firstName,
            lastName = lastName,
            password = password,
            birthDay = birthDay,
            birthMonth = birthMonth,
            birthYear = birthYear,
            gender = gender,
            runAutomation = runAutomation,
            checkFreshFirst = checkFreshFirst
        )
    }

    fun triggerFreshNumberCheckOnCurrentTarget(paneIndex: Int = lastActivePane) {
        val idx = paneIndex.coerceIn(0, (accountCount - 1).coerceAtLeast(0))
        val target = targetFor(idx)
        val full = target.fullNumber ?: return
        if (full.isBlank()) return
        target.isFreshCheckRunning = true
        target.pendingRunAutomationAfterFreshCheck = true
        target.isAutoCreateRunning = false
        target.rateLimitRetryCount = 0
        val view = webViews[idx] ?: return
        applyViewSettings(view, idx, compactFlags[idx] ?: false, desktopMode = false)
        evalJsSafely(
            view,
            """
            window.__eliteDupBlocked = false;
            window.__eliteFreshSubmitted = false;
            window.__eliteFreshNotified = false;
            window.__eliteRateLimitHandled = false;
            window.__eliteLastDupText = '';
            window.__eliteStepLast = {};
            """.trimIndent()
        )
        pushAutoFillTargetsToView(view, idx, forceFill = false)
        clearCookiesQuietly(idx) {
            runCatching {
                view.stopLoading()
                view.loadUrl("https://mbasic.facebook.com/login/identify/?ctx=recover")
            }
        }
    }

    fun proceedToSignupAfterFreshCheck(paneIndex: Int = lastActivePane) {
        val idx = paneIndex.coerceIn(0, (accountCount - 1).coerceAtLeast(0))
        val target = targetFor(idx)
        if (target.fullNumber.isNullOrBlank()) return
        target.isFreshCheckRunning = false
        target.isAutoCreateRunning = target.pendingRunAutomationAfterFreshCheck
        val signupUrl = getSignupUrl()
        val view = webViews[idx] ?: return
        applyViewSettings(view, idx, compactFlags[idx] ?: false, desktopMode = false)
        evalJsSafely(
            view,
            """
            window.__eliteFreshCheckActive = false;
            window.__eliteDupBlocked = false;
            window.__eliteRateLimitHandled = false;
            window.__eliteStepLast = {};
            """.trimIndent()
        )
        pushAutoFillTargetsToView(view, idx, forceFill = false)
        if (target.pendingRunAutomationAfterFreshCheck) {
            clearCookiesQuietly(idx) {
                runCatching {
                    view.stopLoading()
                    view.loadUrl(signupUrl)
                }
            }
        } else {
            val cur = runCatching { view.url.orEmpty().lowercase() }.getOrDefault("")
            if (cur.contains("login/identify") || cur.contains("recover")) {
                clearCookiesQuietly(idx) {
                    runCatching {
                        view.stopLoading()
                        view.loadUrl(signupUrl)
                    }
                }
            }
        }
    }

    private fun cancelPendingRateLimitRetry(paneIndex: Int) {
        pendingRateLimitRunnables.remove(paneIndex)?.let { mainHandler.removeCallbacks(it) }
    }

    private fun clearPaneWebStorageQuietly(paneIndex: Int) {
        if (hasIsolatedProfile(paneIndex)) {
            runCatching {
                ProfileStore.getInstance().getProfile("nusha_acc_${paneIndex + 1}")
                    ?.webStorage
                    ?.deleteAllData()
            }
        } else if (accountCount <= 1 || !sharedBatchCookiesCleared) {
            runCatching { WebStorage.getInstance().deleteAllData() }
        }
    }

    private fun clearCookiesQuietly(paneIndex: Int, onDone: () -> Unit) {
        if (!hasIsolatedProfile(paneIndex) && accountCount > 1 && sharedBatchCookiesCleared) {
            mainHandler.post { onDone() }
            return
        }
        val cm = getCookieManagerForPane(paneIndex)
        val invoked = java.util.concurrent.atomic.AtomicBoolean(false)
        val finishOnce = {
            if (invoked.compareAndSet(false, true)) {
                mainHandler.post { onDone() }
            }
        }
        mainHandler.postDelayed(finishOnce, 80L)
        runCatching {
            cm.removeAllCookies {
                runCatching { cm.flush() }
                finishOnce()
            }
        }.onFailure {
            finishOnce()
        }
    }

    private fun handleRateLimitDetected(paneIndex: Int, url: String) {
        val view = webViews[paneIndex] ?: return
        val target = targetFor(paneIndex)

        // If rate-limited during Fresh Check (/login/identify), skip identify and go straight to signup
        if (target.isFreshCheckRunning) {
            target.rateLimitRetryCount = 0
            proceedToSignupAfterFreshCheck(paneIndex)
            onRateLimitRecovered?.invoke("Identify limited — switching straight to signup...")
            return
        }

        // If rate-limited while browsing / idle on Home (not active auto-create), recover cleanly once/twice
        if (!target.isAutoCreateRunning) {
            if (target.idleRateLimitRetryCount >= 2) {
                onRateLimitExhausted?.invoke(
                    target.accountSlotIndex,
                    "Facebook Limit — Airplane Mode 5s দিয়ে IP বদলান বা Clear Data দিন"
                )
                return
            }
            target.idleRateLimitRetryCount++
            val fallbackUrl = if (target.idleRateLimitRetryCount == 1 && !url.lowercase().contains("limited.facebook.com")) {
                FACEBOOK_LIMITED_REG_URL
            } else if (url.lowercase().contains("mbasic.facebook.com")) {
                "https://m.facebook.com/reg/"
            } else {
                FACEBOOK_LIMITED_REG_URL
            }
            onRateLimitRecovered?.invoke("FB Limit detected — session reset & reloading...")
            runCatching { view.loadUrl("about:blank") }
            rotatePaneUserAgent(paneIndex)
            applyViewSettings(view, paneIndex, compactFlags[paneIndex] ?: false, desktopMode = false)
            clearPaneWebStorageQuietly(paneIndex)
            clearCookiesQuietly(paneIndex) {
                mainHandler.postDelayed({
                    evalJsSafely(
                        view,
                        "window.__eliteRateLimitHandled = false; window.__eliteStepLast = {};"
                    )
                    runCatching { view.loadUrl(fallbackUrl) }
                }, 1200L)
            }
            return
        }

        cancelPendingRateLimitRetry(paneIndex)
        target.rateLimitRetryCount++
        val generationAtLimit = target.sessionGeneration

        // Always prioritize limited.facebook.com/reg/ on retry #1 with fresh UA + cleared session
        val nextUrl = when (target.rateLimitRetryCount) {
            1 -> FACEBOOK_LIMITED_REG_URL
            2 -> "https://m.facebook.com/reg/"
            else -> "https://mbasic.facebook.com/reg/"
        }

        if (target.rateLimitRetryCount > 3) {
            val failedSlot = target.accountSlotIndex
            stopAutoCreateAutomationForPane(paneIndex)
            clearPaneWebStorageQuietly(paneIndex)
            clearCookiesQuietly(paneIndex) {
                runCatching { view.loadUrl(FACEBOOK_LIMITED_REG_URL) }
            }
            val errReason = "FB Limit on #${failedSlot + 1} — 5s Airplane Mode / IP পরিবর্তন করে Start দিন"
            onAutoCreatePhaseChanged?.invoke(failedSlot, "Rate-limited by Facebook (change IP)")
            onRateLimitExhausted?.invoke(failedSlot, errReason)
            return
        }

        val baseDelayMs = when (target.rateLimitRetryCount) {
            1 -> 1800L
            2 -> 3800L
            else -> 6500L
        }
        val staggerMs = paneIndex.coerceIn(0, 5) * 450L
        val totalWaitMs = baseDelayMs + staggerMs
        val waitSec = ((totalWaitMs + 500L) / 1000L).toInt()

        onAutoCreatePhaseChanged?.invoke(
            target.accountSlotIndex,
            "Limit cooldown (${waitSec}s) • Fresh session (${target.rateLimitRetryCount}/3)"
        )
        onRateLimitRecovered?.invoke(
            "FB #${paneIndex + 1} limit detected — ${waitSec}s পর নতুন সেশনে রিস্টার্ট হচ্ছে..."
        )

        // Blank current rate-limit page immediately so the old warning DOM doesn't re-trigger
        runCatching { view.loadUrl("about:blank") }
        rotatePaneUserAgent(paneIndex)
        applyViewSettings(view, paneIndex, compactFlags[paneIndex] ?: false, desktopMode = false)

        clearPaneWebStorageQuietly(paneIndex)
        clearCookiesQuietly(paneIndex) {
            val retryRunnable = Runnable {
                val activeTarget = targetFor(paneIndex)
                if (activeTarget.sessionGeneration != generationAtLimit ||
                    (!activeTarget.isAutoCreateRunning && !activeTarget.isFreshCheckRunning)
                ) {
                    return@Runnable
                }
                evalJsSafely(
                    view,
                    "window.__eliteRateLimitHandled = false; window.__eliteFreshSubmitted = false; window.__eliteStepLast = {}; window.__eliteReadyToSubmitAt = 0; window.__eliteAgreeReadyAt = 0;"
                )
                pushAutoFillTargetsToView(view, paneIndex, forceFill = false)
                runCatching { view.loadUrl(nextUrl) }
            }
            pendingRateLimitRunnables[paneIndex] = retryRunnable
            mainHandler.postDelayed(retryRunnable, totalWaitMs)
        }
    }

    fun resumeFacebookAutoCreate() {
        val signupUrl = getSignupUrl()
        for (idx in 0 until accountCount) {
            val target = targetFor(idx)
            if (target.fullNumber.isNullOrBlank()) continue
            target.isFreshCheckRunning = false
            target.isAutoCreateRunning = true
            val view = webViews[idx] ?: continue
            applyViewSettings(view, idx, compactFlags[idx] ?: false, desktopMode = false)
            evalJsSafely(view, "window.__eliteOtpNotified = false; window.__eliteFreshCheckActive = false; window.__eliteDupBlocked = false; window.__eliteRateLimitHandled = false; window.__eliteStepLast = {};")
            val cur = runCatching { view.url.orEmpty().lowercase() }.getOrDefault("")
            val alreadyInReg = cur.contains("limited.facebook.com/reg") || cur.contains("/r.php") || cur.contains("createaccount")
            if (!alreadyInReg) {
                clearPaneWebStorageQuietly(idx)
                clearCookiesQuietly(idx) {
                    runCatching { view.loadUrl(signupUrl) }
                }
            } else {
                pushAutoFillTargetsToView(view, idx, forceFill = true)
            }
        }
    }

    fun injectOtpIntoPane(
        paneIndex: Int,
        otp: String,
        copyToClipboardAlso: Boolean = true,
        fillIntoPage: Boolean = true,
        expectedNoPlusNumber: String? = null
    ) {
        val cleanOtp = otp.trim()
        if (cleanOtp.isBlank()) return
        if (copyToClipboardAlso) {
            copyToClipboard("Facebook OTP", cleanOtp)
        }
        val idx = paneIndex.coerceIn(0, (accountCount - 1).coerceAtLeast(0))
        val target = targetFor(idx)
        val expectedDigits = expectedNoPlusNumber.orEmpty().filter { it.isDigit() }
        val activeDigits = target.noPlusNumber.orEmpty().filter { it.isDigit() }
        if (expectedDigits.isNotBlank() && activeDigits != expectedDigits) {
            // Pane already moved on to creating the next account — don't stop or overwrite it!
            return
        }
        target.otp = cleanOtp
        stopAutoCreateAutomationForPane(idx)
        if (fillIntoPage) {
            webViews[idx]?.let { view ->
                pushAutoFillTargetsToView(view, idx, forceFill = true)
            }
        }
    }

    fun injectOtpIntoFacebook(otp: String, copyToClipboardAlso: Boolean = true, fillIntoPage: Boolean = true) {
        val cleanOtp = otp.trim()
        if (cleanOtp.isBlank()) return
        if (copyToClipboardAlso) {
            copyToClipboard("Facebook OTP", cleanOtp)
        }
        stopAutoCreateAutomationOnly()
        val idx = lastActivePane.coerceIn(0, (accountCount - 1).coerceAtLeast(0))
        val target = targetFor(idx)
        target.otp = cleanOtp
        if (fillIntoPage) {
            webViews[idx]?.let { view ->
                pushAutoFillTargetsToView(view, idx, forceFill = true)
            }
        }
    }

    private fun stopAutoCreateAutomationForPane(paneIndex: Int) {
        cancelPendingRateLimitRetry(paneIndex)
        val target = targetFor(paneIndex)
        target.sessionGeneration++
        target.isAutoCreateRunning = false
        target.isFreshCheckRunning = false
        evalJsSafely(
            webViews[paneIndex],
            "window.__eliteAutoCreateActive = false; window.__eliteFreshCheckActive = false; window.__eliteTargetNumber = ''; window.__eliteRegSubmitted = false;"
        )
    }

    fun stopAutoCreateAutomationOnly() {
        for (idx in 0 until 6) {
            stopAutoCreateAutomationForPane(idx)
        }
    }

    fun clearAutoCreateTargets() {
        for (idx in 0 until 6) {
            cancelPendingRateLimitRetry(idx)
            paneTargets[idx] = PaneAutoTarget(sessionGeneration = System.nanoTime())
            evalJsSafely(
                webViews[idx],
                """
                window.__eliteAutoCreateActive = false;
                window.__eliteFreshCheckActive = false;
                window.__eliteRegSubmitted = false;
                window.__eliteDupBlocked = false;
                window.__eliteFreshSubmitted = false;
                window.__eliteFreshNotified = false;
                window.__eliteOtpNotified = false;
                window.__eliteRateLimitHandled = false;
                window.__elitePhoneRetryCount = 0;
                window.__elitePhoneFormatMode = 0;
                window.__eliteFieldReadyAt = {};
                window.__eliteSaveInfoReadyAt = 0;
                window.__eliteSaveInfoClicks = 0;
                window.__eliteTargetNumber = '';
                window.__eliteTargetNoPlus = '';
                window.__eliteTargetFirstName = '';
                window.__eliteTargetLastName = '';
                window.__eliteTargetPassword = '';
                window.__eliteTargetGender = '';
                window.__eliteTargetOtp = '';
                """.trimIndent()
            )
        }
    }

    fun copyPlainText(label: String, text: String) {
        copyToClipboard(label, text)
    }

    private fun pushAutoFillTargetsToView(webView: WebView, paneIndex: Int, forceFill: Boolean = false) {
        val target = targetFor(paneIndex)
        val activeFlag = if (target.isAutoCreateRunning) "true" else "false"
        val freshFlag = if (target.isFreshCheckRunning) "true" else "false"
        val submittedFlag = if (target.hasSubmittedRegistration) "true" else "false"
        val automationRunning = target.isAutoCreateRunning || target.isFreshCheckRunning
        val cleanDigits = if (automationRunning) target.noPlusNumber.orEmpty().filter { it.isDigit() } else ""
        val dialRaw = if (automationRunning) com.example.data.CountryFlagHelper.dialCodeFor(null, cleanDigits) else ""
        val full = JSONObject.quote(if (automationRunning) target.fullNumber.orEmpty() else "")
        val noPlus = JSONObject.quote(cleanDigits)
        val dial = JSONObject.quote(dialRaw)
        val firstName = JSONObject.quote(if (automationRunning) target.firstName.orEmpty() else "")
        val lastName = JSONObject.quote(if (automationRunning) target.lastName.orEmpty() else "")
        val password = JSONObject.quote(if (automationRunning) target.password.orEmpty() else "")
        val gender = JSONObject.quote(if (automationRunning) target.gender.orEmpty() else "")
        val otp = JSONObject.quote(target.otp.orEmpty())
        val force = if (forceFill) "true" else "false"
        val js = """
            (function() {
                window.__eliteAutoCreateActive = $activeFlag;
                window.__eliteFreshCheckActive = $freshFlag;
                window.__eliteRegSubmitted = $submittedFlag;
                window.__eliteTargetNumber = $full;
                window.__eliteTargetNoPlus = $noPlus;
                window.__eliteTargetDial = $dial;
                window.__eliteTargetFirstName = $firstName;
                window.__eliteTargetLastName = $lastName;
                window.__eliteTargetPassword = $password;
                window.__eliteTargetBirthDay = ${target.birthDay};
                window.__eliteTargetBirthMonth = ${target.birthMonth};
                window.__eliteTargetBirthYear = ${target.birthYear};
                window.__eliteTargetGender = $gender;
                window.__eliteTargetOtp = $otp;
                if (window.__eliteFreshCheckActive && window.__eliteRunFreshCheck) window.__eliteRunFreshCheck();
                if (window.__eliteRunAutoFill) window.__eliteRunAutoFill($force);
            })();
        """.trimIndent()
        evalJsSafely(webView, js)
    }

    private fun applyDarkModeCss(webView: WebView, enabled: Boolean) {
        val js = if (enabled) {
            """
            (function() {
                var style = document.getElementById('elite-dark-mode');
                if (!style) {
                    style = document.createElement('style');
                    style.id = 'elite-dark-mode';
                    style.textContent = 'html { filter: invert(90%) hue-rotate(180deg) !important; background: #0d1117 !important; } img, video, [style*="background-image"] { filter: invert(100%) hue-rotate(180deg) !important; }';
                    (document.head || document.documentElement).appendChild(style);
                }
            })();
            """.trimIndent()
        } else {
            """
            (function() {
                var style = document.getElementById('elite-dark-mode');
                if (style) style.remove();
            })();
            """.trimIndent()
        }
        evalJsSafely(webView, js)
    }

    private fun applySpeedModeJs(webView: WebView, enabled: Boolean) {
        val js = if (enabled) {
            """
            (function() {
                window.__elite2x = true;
                var style = document.getElementById('elite-2x-speed');
                if (!style) {
                    style = document.createElement('style');
                    style.id = 'elite-2x-speed';
                    style.textContent = '*, *::before, *::after { transition-duration: 0.001ms !important; animation-duration: 0.001ms !important; scroll-behavior: auto !important; touch-action: manipulation !important; }';
                    (document.head || document.documentElement).appendChild(style);
                }
            })();
            """.trimIndent()
        } else {
            """
            (function() {
                window.__elite2x = false;
                var style = document.getElementById('elite-2x-speed');
                if (style) style.remove();
            })();
            """.trimIndent()
        }
        evalJsSafely(webView, js)
    }

    private fun getCookieManagerForPane(paneIndex: Int): CookieManager {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
            if (paneIndex == LOGIN_PANE_INDEX) {
                try {
                    val profile = ProfileStore.getInstance().getProfile(LOGIN_PROFILE_NAME)
                    if (profile?.cookieManager != null) {
                        return profile.cookieManager
                    }
                } catch (_: Throwable) {
                }
            } else if (paneIndex in 0..5) {
                try {
                    val profileName = "nusha_acc_${paneIndex + 1}"
                    val profile = ProfileStore.getInstance().getProfile(profileName)
                    if (profile?.cookieManager != null) {
                        return profile.cookieManager
                    }
                } catch (_: Throwable) {
                }
            }
        }
        return CookieManager.getInstance()
    }

    private fun collectFacebookCookies(paneIndex: Int): String {
        return runCatching {
            val cm = getCookieManagerForPane(paneIndex)
            runCatching { cm.flush() }
            val domains = listOf(
                "https://m.facebook.com",
                "https://www.facebook.com",
                "https://mbasic.facebook.com",
                "https://limited.facebook.com"
            )
            val merged = linkedMapOf<String, String>()
            for (domain in domains) {
                val raw = runCatching { cm.getCookie(domain) }.getOrNull() ?: continue
                raw.split(";").forEach { part ->
                    val trimmed = part.trim()
                    val eqIdx = trimmed.indexOf('=')
                    if (eqIdx > 0) {
                        val key = trimmed.substring(0, eqIdx).trim()
                        val value = trimmed.substring(eqIdx + 1).trim()
                        if (key.isNotEmpty()) {
                            merged[key] = value
                        }
                    }
                }
            }
            merged.entries.joinToString("; ") { "${it.key}=${it.value}" }
        }.getOrDefault("")
    }

    fun copyActiveAccountCookies(onResult: (success: Boolean, message: String) -> Unit) {
        val targetPane = lastActivePane.coerceIn(0, (accountCount - 1).coerceAtLeast(0))
        val cookieStr = collectFacebookCookies(targetPane)
        if (cookieStr.isNotBlank()) {
            copyToClipboard("Facebook Cookies (FB #${targetPane + 1})", cookieStr)
            val count = cookieStr.split(";").size
            onResult(true, "FB #${targetPane + 1} Cookies copied ($count items)")
            return
        }

        val view = webViews[targetPane]
        if (view == null) {
            onResult(false, "No cookies found yet. Login first!")
            return
        }
        evalJsSafely(view, "(function(){ return document.cookie || ''; })();") { result ->
            val cleaned = decodeJsString(result)
            if (cleaned.isNotBlank()) {
                copyToClipboard("Facebook Cookies (FB #${targetPane + 1})", cleaned)
                onResult(true, "FB #${targetPane + 1} Cookies copied!")
            } else {
                onResult(false, "No cookies found yet. Login first!")
            }
        }
    }

    fun copyActiveAccountUid(onResult: (success: Boolean, message: String) -> Unit) {
        val targetPane = lastActivePane.coerceIn(0, (accountCount - 1).coerceAtLeast(0))
        val cookies = collectFacebookCookies(targetPane)
        val cookieUid = Regex("""(?:^|;\s*)c_user=(\d+)""").find(cookies)?.groupValues?.getOrNull(1)
        if (!cookieUid.isNullOrBlank() && cookieUid != "0") {
            copyToClipboard("Facebook UID (FB #${targetPane + 1})", cookieUid)
            onResult(true, "UID copied: $cookieUid")
            return
        }

        val view = webViews[targetPane]
        if (view == null) {
            onResult(false, "Login to Facebook first to copy UID")
            return
        }
        extractUidFromWebView(view, label = "Facebook UID (FB #${targetPane + 1})", onResult = onResult)
    }

    private fun extractUidFromWebView(
        view: WebView,
        label: String,
        onResult: (success: Boolean, message: String) -> Unit
    ) {
        val uidExtractJs = """
            (function() {
                try {
                    var m = (document.cookie || '').match(/c_user=(\d+)/);
                    if (m && m[1] && m[1] !== '0') return m[1];
                    var html = document.documentElement ? document.documentElement.innerHTML : '';
                    var patterns = [
                        /"USER_ID"\s*:\s*"(\d+)"/,
                        /"actorID"\s*:\s*"(\d+)"/,
                        /"ACCOUNT_ID"\s*:\s*"(\d+)"/,
                        /profile\.php\?id=(\d+)/
                    ];
                    for (var i = 0; i < patterns.length; i++) {
                        var hit = html.match(patterns[i]);
                        if (hit && hit[1] && hit[1] !== '0') return hit[1];
                    }
                } catch (e) {}
                return '';
            })();
        """.trimIndent()
        evalJsSafely(view, uidExtractJs) { result ->
            val uid = decodeJsString(result)
            if (uid.isNotBlank() && uid != "0") {
                copyToClipboard(label, uid)
                onResult(true, "UID copied: $uid")
            } else {
                onResult(false, "UID not found. Please login to Facebook first.")
            }
        }
    }

    private fun decodeJsString(raw: String?): String {
        if (raw == null || raw == "null") return ""
        return try {
            org.json.JSONTokener(raw).nextValue()?.toString()?.trim() ?: ""
        } catch (_: Throwable) {
            raw.trim().trim('"')
        }
    }

    private fun copyToClipboard(label: String, text: String) {
        runCatching {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
        }
    }

    fun onPaneNavigated(sourcePane: Int, url: String?) {
        if (!isAutoMode || accountCount <= 1) return
        if (sourcePane != lastActivePane) return
        if (System.currentTimeMillis() - lastUserInteractionMs > 4000L) return
        val targetPath = extractSyncableFacebookPath(url) ?: return

        val delay = if (isTwoXSpeed) 150L else 600L
        mainHandler.postDelayed({
            if (!isAutoMode || accountCount <= 1) return@postDelayed
            if (sourcePane != lastActivePane) return@postDelayed
            for (idx in 0 until accountCount) {
                if (idx == sourcePane) continue
                val other = webViews[idx] ?: continue
                val otherUrl = runCatching { other.url }.getOrNull()
                val otherPath = extractSyncableFacebookPath(otherUrl)
                if (otherPath != null && otherPath != targetPath && !isAuthOrCheckpointPath(otherPath)) {
                    val base = when {
                        isDesktopMode -> "https://www.facebook.com"
                        isForcedLiteMode -> "https://mbasic.facebook.com"
                        else -> "https://m.facebook.com"
                    }
                    runCatching { other.loadUrl(base + targetPath) }
                }
            }
        }, delay)
    }

    private fun extractSyncableFacebookPath(rawUrl: String?): String? {
        if (rawUrl.isNullOrBlank()) return null
        return try {
            val uri = Uri.parse(rawUrl)
            val host = uri.host?.lowercase() ?: return null
            if (!host.endsWith("facebook.com")) return null
            val path = uri.path ?: "/"
            if (isAuthOrCheckpointPath(path)) return null
            val safeSectionPrefixes = listOf(
                "/friends", "/notifications", "/watch", "/groups",
                "/marketplace", "/bookmarks", "/menu", "/search", "/home.php", "/feeds"
            )
            if (path == "/" || safeSectionPrefixes.any { path.startsWith(it) }) {
                val query = uri.query
                if (path.startsWith("/search") && !query.isNullOrBlank()) {
                    "$path?$query"
                } else {
                    path
                }
            } else {
                null
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun isAuthOrCheckpointPath(path: String): Boolean {
        val lower = path.lowercase()
        return lower.startsWith("/login") ||
            lower.startsWith("/checkpoint") ||
            lower.startsWith("/two_step") ||
            lower.startsWith("/reg") ||
            lower.startsWith("/recover")
    }

    private fun mirrorDragTouchEvent(sourcePane: Int, ev: MotionEvent) {
        if (!isAutoMode || accountCount <= 1) return
        val sourceView = webViews[sourcePane] ?: return
        val srcW = sourceView.width
        val srcH = sourceView.height
        if (srcW <= 0 || srcH <= 0) return

        for (idx in 0 until accountCount) {
            if (idx == sourcePane) continue
            val target = webViews[idx] ?: continue
            val dstW = target.width
            val dstH = target.height
            if (dstW <= 0 || dstH <= 0) continue

            val cloned = MotionEvent.obtain(ev)
            if (srcW != dstW || srcH != dstH) {
                val matrix = Matrix()
                matrix.setScale(dstW.toFloat() / srcW.toFloat(), dstH.toFloat() / srcH.toFloat())
                cloned.transform(matrix)
            }
            target.isReplayingTouch = true
            try {
                runCatching { target.dispatchTouchEvent(cloned) }
            } finally {
                target.isReplayingTouch = false
                runCatching { cloned.recycle() }
            }
        }
    }

    private fun handleCapturedJsEvent(sourcePane: Int, payloadJson: String) {
        mainHandler.post {
            lastActivePane = sourcePane
            lastUserInteractionMs = System.currentTimeMillis()
            if (!isAutoMode || accountCount <= 1) return@post

            val quoted = JSONObject.quote(payloadJson)
            val replayDelay = if (isTwoXSpeed) 8 else 55
            val script = "window.__eliteReplay && window.__eliteReplay($quoted, $replayDelay);"
            for (idx in 0 until accountCount) {
                if (idx != sourcePane) {
                    evalJsSafely(webViews[idx], script)
                }
            }
        }
    }

    fun reloadAll() {
        val fallback = getInitialUrl()
        for (idx in 0 until accountCount) {
            targetFor(idx).idleRateLimitRetryCount = 0
            paneErrors[idx] = null
            val view = webViews[idx]
            if (view != null) {
                runCatching {
                    evalJsSafely(view, "window.__eliteRateLimitHandled = false;")
                    if (view.url.isNullOrBlank() || view.url == "about:blank") {
                        view.loadUrl(fallback)
                    } else {
                        view.reload()
                    }
                }
            }
        }
    }

    fun reloadPane(paneIndex: Int) {
        targetFor(paneIndex).idleRateLimitRetryCount = 0
        paneErrors[paneIndex] = null
        val view = webViews[paneIndex] ?: return
        val target = targetFor(paneIndex)
        val fallback = if (target.isAutoCreateRunning) getSignupUrl() else getInitialUrl()
        runCatching {
            evalJsSafely(view, "window.__eliteRateLimitHandled = false;")
            if (view.url.isNullOrBlank() || view.url == "about:blank") {
                view.loadUrl(fallback)
            } else {
                view.reload()
            }
        }
    }

    fun goBackPane(paneIndex: Int): Boolean {
        val view = webViews[paneIndex] ?: return false
        return runCatching {
            if (view.canGoBack()) {
                view.goBack()
                refreshBackState()
                true
            } else {
                false
            }
        }.getOrDefault(false)
    }

    fun canAnyGoBack(): Boolean {
        return (0 until accountCount).any {
            runCatching { webViews[it]?.canGoBack() == true }.getOrDefault(false)
        }
    }

    fun handleSystemBack(): Boolean {
        return runCatching {
            if (isAutoMode && accountCount > 1) {
                var wentBack = false
                for (idx in 0 until accountCount) {
                    if (webViews[idx]?.canGoBack() == true) {
                        webViews[idx]?.goBack()
                        wentBack = true
                    }
                }
                refreshBackState()
                wentBack
            } else {
                val active = webViews[lastActivePane]
                if (active?.canGoBack() == true) {
                    active.goBack()
                    refreshBackState()
                    return true
                }
                for (idx in 0 until accountCount) {
                    if (webViews[idx]?.canGoBack() == true) {
                        webViews[idx]?.goBack()
                        refreshBackState()
                        return true
                    }
                }
                refreshBackState()
                false
            }
        }.getOrDefault(false)
    }

    fun clearAllData(onComplete: () -> Unit) {
        for (idx in 0 until accountCount) {
            paneErrors[idx] = null
            runCatching {
                webViews[idx]?.apply {
                    clearCache(true)
                    clearHistory()
                    clearFormData()
                    clearSslPreferences()
                }
            }
        }

        if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
            try {
                val store = ProfileStore.getInstance()
                for (i in 1..6) {
                    store.getProfile("nusha_acc_$i")?.let { profile ->
                        runCatching { profile.webStorage.deleteAllData() }
                        runCatching {
                            profile.cookieManager.removeAllCookies {
                                runCatching { profile.cookieManager.flush() }
                            }
                        }
                    }
                }
            } catch (_: Throwable) {
            }
        }

        runCatching { WebStorage.getInstance().deleteAllData() }
        val invoked = java.util.concurrent.atomic.AtomicBoolean(false)
        val finishClear: () -> Unit = {
            if (invoked.compareAndSet(false, true)) {
                mainHandler.post {
                    val homeUrl = getInitialUrl()
                    for (idx in 0 until accountCount) {
                        runCatching { webViews[idx]?.loadUrl(homeUrl) }
                    }
                    refreshBackState()
                    onComplete()
                }
            }
        }
        mainHandler.postDelayed(finishClear, 600L)
        val cookieRes = runCatching {
            val defaultCookies = CookieManager.getInstance()
            defaultCookies.removeAllCookies {
                runCatching { defaultCookies.flush() }
                finishClear()
            }
        }
        if (cookieRes.isFailure) {
            finishClear()
        }
    }

    companion object {
        private const val LOGIN_PANE_INDEX = 99
        private const val LOGIN_PROFILE_NAME = "elite_login_dedicated"

        private val MOBILE_UA_POOL = listOf(
            "Mozilla/5.0 (Linux; Android 14; Pixel 8 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/135.0.7049.111 Mobile Safari/537.36",
            "Mozilla/5.0 (Linux; Android 14; SM-S928B) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.6998.135 Mobile Safari/537.36",
            "Mozilla/5.0 (Linux; Android 14; CPH2581) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/135.0.7049.84 Mobile Safari/537.36",
            "Mozilla/5.0 (Linux; Android 14; 23117RA68G) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.6943.137 Mobile Safari/537.36",
            "Mozilla/5.0 (Linux; Android 14; SM-A556E) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.6998.108 Mobile Safari/537.36",
            "Mozilla/5.0 (Linux; Android 13; Pixel 7a) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/135.0.7049.100 Mobile Safari/537.36",
            "Mozilla/5.0 (Linux; Android 14; 24030PN60G) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/132.0.6834.163 Mobile Safari/537.36",
            "Mozilla/5.0 (Linux; Android 14; motorola edge 50 pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.6998.95 Mobile Safari/537.36"
        )

        private val APP_SHELL_JS = """
            (function() {
                if (window.__eliteMuteCreation && !window.__eliteAudioSilenced) {
                    window.__eliteAudioSilenced = true;
                    try {
                        var origPlay = HTMLMediaElement.prototype.play;
                        HTMLMediaElement.prototype.play = function() {
                            if (window.__eliteMuteCreation) {
                                try { this.muted = true; this.volume = 0; this.pause(); } catch (e) {}
                                return Promise.resolve();
                            }
                            return origPlay.apply(this, arguments);
                        };
                        var silenceMedia = function() {
                            if (!window.__eliteMuteCreation) return;
                            var els = document.querySelectorAll('audio, video');
                            for (var i = 0; i < els.length; i++) {
                                try {
                                    els[i].muted = true;
                                    els[i].volume = 0;
                                    if (!els[i].paused) els[i].pause();
                                } catch (e) {}
                            }
                        };
                        silenceMedia();
                        setInterval(silenceMedia, 900);
                    } catch (e) {}
                }
                if (window.__eliteAppStyled) return;
                window.__eliteAppStyled = true;

                var style = document.createElement('style');
                style.id = 'elite-app-shell-style';
                style.textContent = [
                    'html, body { overscroll-behavior-y: contain !important; -webkit-tap-highlight-color: transparent !important; }',
                    '::-webkit-scrollbar { display: none !important; width: 0 !important; height: 0 !important; }',
                    '*:not(input):not(textarea):not([contenteditable="true"]) { -webkit-user-select: none !important; user-select: none !important; -webkit-touch-callout: none !important; }',
                    '[data-sigil*="m-app-banner"], #m_install_app_banner, [data-testid="app_banner"], a[href*="fb://"], a[href*="market://"] { display: none !important; }'
                ].join('\n');
                (document.head || document.documentElement).appendChild(style);
            })();
        """.trimIndent()

        private val SYNC_LISTENER_JS = """
            (function() {
                if (window.__eliteHooked) return;
                window.__eliteHooked = true;
                window.__eliteReplaying = false;

                function getCssPath(el) {
                    if (!el || el.nodeType !== 1) return '';
                    var path = [];
                    var curr = el;
                    while (curr && curr.nodeType === 1 && curr !== document.body && path.length < 6) {
                        var selector = curr.tagName.toLowerCase();
                        if (curr.id) {
                            selector += '#' + CSS.escape(curr.id);
                            path.unshift(selector);
                            break;
                        } else {
                            var sib = curr;
                            var nth = 1;
                            while (sib = sib.previousElementSibling) {
                                if (sib.tagName === curr.tagName) nth++;
                            }
                            if (nth > 1) selector += ':nth-of-type(' + nth + ')';
                        }
                        path.unshift(selector);
                        curr = curr.parentElement;
                    }
                    return path.join(' > ');
                }

                function getHrefPath(el) {
                    try {
                        var href = el.getAttribute('href');
                        if (!href || href.startsWith('#') || href.startsWith('javascript:')) return '';
                        var u = new URL(href, location.origin);
                        return u.pathname;
                    } catch (e) {
                        return '';
                    }
                }

                function normalizeLabel(str) {
                    return (str || '').replace(/[0-9]+/g, '#').replace(/\s+/g, ' ').trim().slice(0, 60);
                }

                function buildDescriptor(el) {
                    if (!el || el.nodeType !== 1) return {};
                    var rect = el.getBoundingClientRect();
                    var tag = el.tagName.toLowerCase();
                    var role = el.getAttribute('role') || '';
                    var ariaLabel = el.getAttribute('aria-label') || '';
                    if (!ariaLabel) {
                        var labeledChild = el.querySelector('[aria-label]');
                        if (labeledChild) ariaLabel = labeledChild.getAttribute('aria-label') || '';
                    }
                    var testId = el.getAttribute('data-testid') || el.getAttribute('data-sigil') || '';
                    var name = el.getAttribute('name') || '';
                    var placeholder = el.getAttribute('placeholder') || '';
                    var type = el.getAttribute('type') || '';
                    var hrefPath = getHrefPath(el);
                    var text = (el.innerText || el.value || el.textContent || '').replace(/\s+/g, ' ').trim().slice(0, 60);
                    var inputs = Array.from(document.querySelectorAll(tag));
                    var fieldIndex = inputs.indexOf(el);
                    return {
                        id: el.id || '',
                        tag: tag,
                        role: role,
                        ariaLabel: ariaLabel,
                        normAria: normalizeLabel(ariaLabel),
                        testId: testId,
                        name: name,
                        placeholder: placeholder,
                        inputType: type,
                        hrefPath: hrefPath,
                        text: text,
                        normText: normalizeLabel(text),
                        selector: getCssPath(el),
                        fieldIndex: fieldIndex,
                        xRatio: window.innerWidth > 0 ? (rect.left + rect.width / 2) / window.innerWidth : 0.5,
                        yRatio: window.innerHeight > 0 ? (rect.top + rect.height / 2) / window.innerHeight : 0.5
                    };
                }

                function isVisible(el) {
                    if (!el) return false;
                    var r = el.getBoundingClientRect();
                    return r.width > 0 && r.height > 0;
                }

                function findElement(d) {
                    if (!d) return null;
                    if (d.id) {
                        var byId = document.getElementById(d.id);
                        if (byId && isVisible(byId)) return byId;
                    }
                    if (d.name) {
                        var byName = document.querySelector(d.tag + '[name="' + CSS.escape(d.name) + '"]');
                        if (byName && isVisible(byName)) return byName;
                    }
                    if (d.testId) {
                        var byTestId = document.querySelector('[data-testid="' + CSS.escape(d.testId) + '"]')
                            || document.querySelector('[data-sigil="' + CSS.escape(d.testId) + '"]');
                        if (byTestId && isVisible(byTestId)) return byTestId;
                    }
                    if (d.ariaLabel) {
                        var exactAria = document.querySelector(d.tag + '[aria-label="' + CSS.escape(d.ariaLabel) + '"]')
                            || document.querySelector('[aria-label="' + CSS.escape(d.ariaLabel) + '"]');
                        if (exactAria && isVisible(exactAria)) return exactAria;
                    }
                    if (d.normAria) {
                        var allAria = document.querySelectorAll('[aria-label]');
                        for (var a = 0; a < allAria.length; a++) {
                            if (isVisible(allAria[a]) && normalizeLabel(allAria[a].getAttribute('aria-label')) === d.normAria) {
                                return allAria[a];
                            }
                        }
                    }
                    if (d.placeholder) {
                        var byPh = document.querySelector(d.tag + '[placeholder="' + CSS.escape(d.placeholder) + '"]');
                        if (byPh && isVisible(byPh)) return byPh;
                    }
                    if (d.hrefPath) {
                        var links = document.querySelectorAll('a[href]');
                        for (var i = 0; i < links.length; i++) {
                            if (isVisible(links[i]) && getHrefPath(links[i]) === d.hrefPath) return links[i];
                        }
                    }
                    if (d.text) {
                        var candidates = document.querySelectorAll('button, a, [role="button"], [role="link"], [role="tab"], [role="menuitem"], input[type="submit"], input[type="button"], div[tabindex="0"]');
                        for (var j = 0; j < candidates.length; j++) {
                            if (!isVisible(candidates[j])) continue;
                            var cText = (candidates[j].innerText || candidates[j].value || '').replace(/\s+/g, ' ').trim().slice(0, 60);
                            if (cText === d.text) return candidates[j];
                        }
                        if (d.normText) {
                            for (var k = 0; k < candidates.length; k++) {
                                if (!isVisible(candidates[k])) continue;
                                var nText = normalizeLabel(candidates[k].innerText || candidates[k].value || '');
                                if (nText === d.normText) return candidates[k];
                            }
                        }
                    }
                    if (d.selector) {
                        try {
                            var bySel = document.querySelector(d.selector);
                            if (bySel && isVisible(bySel)) return bySel;
                        } catch (e) {}
                    }
                    if (typeof d.fieldIndex === 'number' && d.fieldIndex >= 0 && (d.tag === 'input' || d.tag === 'textarea' || d.tag === 'select')) {
                        var list = document.querySelectorAll(d.tag);
                        if (list[d.fieldIndex]) return list[d.fieldIndex];
                    }
                    if (typeof d.xRatio === 'number' && typeof d.yRatio === 'number') {
                        return document.elementFromPoint(d.xRatio * window.innerWidth, d.yRatio * window.innerHeight);
                    }
                    return null;
                }

                function setNativeValue(el, value) {
                    var proto = el.tagName === 'TEXTAREA'
                        ? HTMLTextAreaElement.prototype
                        : (el.tagName === 'SELECT' ? HTMLSelectElement.prototype : HTMLInputElement.prototype);
                    var descriptor = Object.getOwnPropertyDescriptor(proto, 'value');
                    if (descriptor && descriptor.set) {
                        descriptor.set.call(el, value);
                    } else {
                        el.value = value;
                    }
                }

                document.addEventListener('click', function(e) {
                    if (!window.__eliteMultiSyncActive || window.__eliteReplaying) return;
                    if (!e.isTrusted) return;
                    var target = e.target && e.target.closest
                        ? (e.target.closest('button, a, input, select, textarea, label, [role="button"], [role="link"], [role="menuitem"], [role="tab"], [role="switch"], [role="checkbox"], [data-sigil], [tabindex]') || e.target)
                        : e.target;
                    if (!target) return;
                    var desc = buildDescriptor(target);
                    desc.type = 'click';
                    if (window.innerWidth > 0 && window.innerHeight > 0 && e.clientX && e.clientY) {
                        desc.xRatio = e.clientX / window.innerWidth;
                        desc.yRatio = e.clientY / window.innerHeight;
                    }
                    EliteBridge.onAction(JSON.stringify(desc));
                }, true);

                function emitInput(e) {
                    if (!window.__eliteMultiSyncActive || window.__eliteReplaying) return;
                    var target = e.target;
                    if (!target) return;
                    var isEditable = target.isContentEditable;
                    var tag = target.tagName ? target.tagName.toLowerCase() : '';
                    if (!isEditable && tag !== 'input' && tag !== 'textarea' && tag !== 'select') return;
                    var desc = buildDescriptor(target);
                    desc.type = 'input';
                    desc.isContentEditable = !!isEditable;
                    desc.value = isEditable ? (target.innerText || '') : (target.value || '');
                    desc.checked = !!target.checked;
                    EliteBridge.onAction(JSON.stringify(desc));
                }
                document.addEventListener('input', emitInput, true);
                document.addEventListener('change', emitInput, true);

                document.addEventListener('keydown', function(e) {
                    if (!window.__eliteMultiSyncActive || window.__eliteReplaying) return;
                    if (e.key === 'Enter' && e.target) {
                        var desc = buildDescriptor(e.target);
                        desc.type = 'enter';
                        EliteBridge.onAction(JSON.stringify(desc));
                    }
                }, true);

                window.__eliteReplay = function(jsonStr, delayMs) {
                    try {
                        var data = JSON.parse(jsonStr);
                        window.__eliteReplaying = true;
                        if (data.type === 'click') {
                            var el = findElement(data);
                            if (el) {
                                if (el.scrollIntoView) {
                                    try { el.scrollIntoView({ block: 'nearest', inline: 'nearest' }); } catch (e) {}
                                }
                                var tag = el.tagName ? el.tagName.toLowerCase() : '';
                                if (tag !== 'input' && tag !== 'textarea' && tag !== 'select' && !el.isContentEditable) {
                                    el.dispatchEvent(new MouseEvent('mousedown', { bubbles: true, cancelable: true }));
                                    el.dispatchEvent(new MouseEvent('mouseup', { bubbles: true, cancelable: true }));
                                    el.click();
                                } else {
                                    if (el.click) el.click();
                                }
                            }
                        } else if (data.type === 'input') {
                            var inp = findElement(data);
                            if (inp) {
                                if (data.isContentEditable) {
                                    inp.innerText = data.value || '';
                                } else if (inp.type === 'checkbox' || inp.type === 'radio') {
                                    inp.checked = !!data.checked;
                                } else {
                                    setNativeValue(inp, data.value || '');
                                }
                                inp.dispatchEvent(new Event('input', { bubbles: true }));
                                inp.dispatchEvent(new Event('change', { bubbles: true }));
                            }
                        } else if (data.type === 'enter') {
                            var targetEl = findElement(data) || document.activeElement;
                            if (targetEl) {
                                if (targetEl.form && typeof targetEl.form.requestSubmit === 'function') {
                                    targetEl.form.requestSubmit();
                                } else if (targetEl.form) {
                                    targetEl.form.submit();
                                } else {
                                    targetEl.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', code: 'Enter', keyCode: 13, bubbles: true }));
                                    targetEl.dispatchEvent(new KeyboardEvent('keyup', { key: 'Enter', code: 'Enter', keyCode: 13, bubbles: true }));
                                }
                            }
                        }
                    } catch (err) {
                    } finally {
                        setTimeout(function() {
                            window.__eliteReplaying = false;
                        }, delayMs || 55);
                    }
                };
            })();
        """.trimIndent()

        private val AUTO_CREATE_WATCHER_JS = """
            (function() {
                function reportPhase(txt) {
                    if (!txt || window.__eliteLastPhase === txt) return;
                    window.__eliteLastPhase = txt;
                    try { EliteBridge.onAutoPhase(txt); } catch (err) {}
                }

                function setNativeInput(el, value) {
                    if (!el) return;
                    try { el.dispatchEvent(new FocusEvent('focus', { bubbles: true })); } catch (fe) {}
                    try {
                        if (window.__eliteUiVisible && typeof el.focus === 'function') {
                            el.focus();
                        }
                    } catch (fe2) {}
                    var prevVal = el.value;
                    var proto = el.tagName === 'SELECT'
                        ? HTMLSelectElement.prototype
                        : (el.tagName === 'TEXTAREA' ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype);
                    var desc = Object.getOwnPropertyDescriptor(proto, 'value');
                    if (desc && desc.set) {
                        desc.set.call(el, value);
                    } else {
                        el.value = value;
                    }
                    try {
                        var tracker = el._valueTracker;
                        if (tracker && typeof tracker.setValue === 'function') {
                            tracker.setValue(prevVal === value ? '' : (prevVal || ''));
                        }
                    } catch (te) {}
                    try {
                        el.dispatchEvent(new InputEvent('input', {
                            bubbles: true,
                            cancelable: true,
                            data: value,
                            inputType: 'insertText'
                        }));
                    } catch (ie) {
                        el.dispatchEvent(new Event('input', { bubbles: true }));
                    }
                    el.dispatchEvent(new Event('change', { bubbles: true }));
                }

                function isVisibleEl(el) {
                    if (!el) return false;
                    try {
                        var style = window.getComputedStyle(el);
                        if (style && (style.display === 'none' || style.visibility === 'hidden' || style.opacity === '0')) {
                            return false;
                        }
                    } catch (e) {}
                    var r = el.getBoundingClientRect();
                    return r.width > 0 && r.height > 0;
                }

                function findVisibleInput(selectors) {
                    for (var i = 0; i < selectors.length; i++) {
                        var cand = document.querySelector(selectors[i]);
                        if (cand && isVisibleEl(cand)) return cand;
                    }
                    return null;
                }

                function clickElementSafely(el) {
                    if (!el) return false;
                    try {
                        if (el.scrollIntoView) {
                            try { el.scrollIntoView({ block: 'center', inline: 'nearest' }); } catch (se) {}
                        }
                        try { el.dispatchEvent(new PointerEvent('pointerdown', { bubbles: true, cancelable: true })); } catch (pe) {}
                        el.dispatchEvent(new MouseEvent('mousedown', { bubbles: true, cancelable: true }));
                        try { el.dispatchEvent(new PointerEvent('pointerup', { bubbles: true, cancelable: true })); } catch (pe2) {}
                        el.dispatchEvent(new MouseEvent('mouseup', { bubbles: true, cancelable: true }));
                        el.click();
                        return true;
                    } catch (e) {
                        return false;
                    }
                }

                function clickButtonByLabels(labels, exactOnly) {
                    try {
                        var candidates = document.querySelectorAll('button, [role="button"], input[type="submit"], input[type="button"], a[role="button"], a, div[tabindex="0"], span[tabindex="0"]');
                        for (var l = 0; l < labels.length; l++) {
                            var needle = labels[l].toLowerCase();
                            for (var i = 0; i < candidates.length; i++) {
                                var el = candidates[i];
                                if (!isVisibleEl(el) || el.disabled || el.getAttribute('aria-disabled') === 'true') continue;
                                var txt = (el.innerText || el.value || el.getAttribute('aria-label') || '').replace(/\s+/g, ' ').trim().toLowerCase();
                                if (!txt) continue;
                                if (exactOnly ? (txt === needle) : (txt === needle || txt.indexOf(needle) !== -1)) {
                                    return clickElementSafely(el);
                                }
                            }
                        }
                    } catch (e) {}
                    return false;
                }

                function hasButtonLabel(labels) {
                    var candidates = document.querySelectorAll('button, [role="button"], input[type="submit"], input[type="button"], a[role="button"], a, div[tabindex="0"], span[tabindex="0"]');
                    for (var l = 0; l < labels.length; l++) {
                        var needle = labels[l].toLowerCase();
                        for (var i = 0; i < candidates.length; i++) {
                            var el = candidates[i];
                            if (!isVisibleEl(el) || el.disabled || el.getAttribute('aria-disabled') === 'true') continue;
                            var txt = (el.innerText || el.value || el.getAttribute('aria-label') || '').replace(/\s+/g, ' ').trim().toLowerCase();
                            if (txt === needle) return true;
                        }
                    }
                    return false;
                }

                function pad2(n) {
                    return n < 10 ? ('0' + n) : ('' + n);
                }

                function setSelectValue(sel, numVal, isMonth) {
                    if (!sel) return;
                    var strVal = '' + numVal;
                    var paddedVal = pad2(numVal);
                    var opts = sel.options || [];
                    var monthNames = ['jan', 'feb', 'mar', 'apr', 'may', 'jun', 'jul', 'aug', 'sep', 'oct', 'nov', 'dec'];
                    var targetMonthShort = (isMonth && numVal >= 1 && numVal <= 12) ? monthNames[numVal - 1] : '';

                    // 1. Exact value match ("6" or "06")
                    for (var i = 0; i < opts.length; i++) {
                        var v = (opts[i].value || '').trim();
                        if (v === strVal || v === paddedVal) {
                            sel.selectedIndex = i;
                            setNativeInput(sel, opts[i].value);
                            return;
                        }
                    }
                    // 2. Option label text match ("6", "06", "Jun", "June")
                    for (var j = 0; j < opts.length; j++) {
                        var t = (opts[j].text || '').trim().toLowerCase();
                        if (t === strVal || t === paddedVal || (targetMonthShort && t.indexOf(targetMonthShort) === 0)) {
                            sel.selectedIndex = j;
                            setNativeInput(sel, opts[j].value);
                            return;
                        }
                    }
                    setNativeInput(sel, strVal);
                }

                function scheduleQuickAutoStep(delayMs) {
                    if (!window.__eliteAutoCreateActive) return;
                    if (window.__eliteQuickStepTimer) clearTimeout(window.__eliteQuickStepTimer);
                    window.__eliteQuickStepTimer = setTimeout(function() {
                        window.__eliteQuickStepTimer = null;
                        if (window.__eliteAutoCreateActive && window.__eliteRunAutoFill) {
                            window.__eliteRunAutoFill(false);
                        }
                    }, delayMs);
                }

                function canRunStep(stepKey) {
                    window.__eliteStepLast = window.__eliteStepLast || {};
                    var now = Date.now();
                    var screenKey = stepKey + '|' + (location.pathname || '') + '|' + (location.search || '');
                    var jitter = Math.floor(Math.random() * 40);
                    var baseCd;
                    if (stepKey === 'step_agree' || stepKey === 'step_password') {
                        baseCd = window.__elite2x ? 1200 : 1400;
                    } else if (stepKey === 'step_save_info' || stepKey === 'invalid_phone_retry') {
                        baseCd = window.__elite2x ? 450 : 550;
                    } else if (stepKey === 'cookie_banner') {
                        baseCd = 650;
                    } else {
                        baseCd = window.__elite2x ? 500 : 600;
                    }
                    var cooldown = baseCd + jitter;
                    var prev = window.__eliteStepLast[screenKey] || 0;
                    if (now - prev < cooldown) return false;
                    window.__eliteStepLast[screenKey] = now;
                    return true;
                }

                function dismissCookieConsentIfVisible() {
                    try {
                        var cookieBtn = findVisibleInput([
                            'button[data-cookiebanner="accept_button"]',
                            'button[data-testid="cookie-policy-manage-dialog-accept-button"]',
                            'button[title*="Allow all cookies" i]',
                            'button[title*="Accept all" i]'
                        ]);
                        if (cookieBtn && canRunStep('cookie_banner')) {
                            reportPhase('Accepting cookies...');
                            clickElementSafely(cookieBtn);
                            return true;
                        }
                        var bodyText = (document.body && document.body.innerText ? document.body.innerText : '').toLowerCase();
                        if ((bodyText.indexOf('allow essential and optional cookies') !== -1 ||
                             bodyText.indexOf('allow all cookies') !== -1 ||
                             bodyText.indexOf('use of cookies') !== -1) && canRunStep('cookie_banner')) {
                            if (clickButtonByLabels(['allow all cookies', 'accept all', 'accept cookies', 'only allow essential cookies', 'decline optional cookies'], false)) {
                                reportPhase('Accepting cookies...');
                                return true;
                            }
                        }
                    } catch (e) {}
                    return false;
                }

                window.__eliteCheckDuplicatePage = function() {
                    if (!window.__eliteTargetNumber) return false;
                    try {
                        var bodyText = (document.body && document.body.innerText ? document.body.innerText : '').toLowerCase();
                        var dupPatterns = [
                            'already an account',
                            'there is already an account',
                            'already associated',
                            'existing account',
                            'account already exists',
                            'we found an existing account',
                            'is this your account',
                            'we found an account',
                            'no, create new account',
                            'log in to existing',
                            'log in instead',
                            'use a different number',
                            'use another mobile number',
                            'enter a different mobile',
                            'enter a different number',
                            'number is already in use',
                            'phone number is already',
                            'mobile number is already',
                            'this number is already',
                            'this phone number is already',
                            'another account is using',
                            'belongs to an existing account',
                            'already registered',
                            'account with that phone',
                            'account with that number'
                        ];
                        for (var i = 0; i < dupPatterns.length; i++) {
                            if (bodyText.indexOf(dupPatterns[i]) !== -1) {
                                window.__eliteDupBlocked = true;
                                window.__eliteAutoCreateActive = false;
                                window.__eliteFreshCheckActive = false;
                                var sig = window.__eliteTargetNumber + ':' + dupPatterns[i];
                                if (window.__eliteLastDupText !== sig) {
                                    window.__eliteLastDupText = sig;
                                    try { EliteBridge.onNumberAlreadyUsed('Existing Facebook ID detected on this number'); } catch (err) {}
                                }
                                return true;
                            }
                        }
                    } catch (e) {}
                    return false;
                };

                window.__eliteRunFreshCheck = function() {
                    try {
                        if (!window.__eliteFreshCheckActive || !window.__eliteTargetNumber) return;
                        var urlLower = (location.href || '').toLowerCase();
                        var bodyText = (document.body && document.body.innerText ? document.body.innerText : '').toLowerCase();

                        if (window.__eliteCheckDuplicatePage()) return;

                        if (urlLower.indexOf('/recover/initiate') !== -1 || urlLower.indexOf('/recover/code') !== -1 || urlLower.indexOf('account_recovery') !== -1) {
                            window.__eliteDupBlocked = true;
                            window.__eliteFreshCheckActive = false;
                            window.__eliteAutoCreateActive = false;
                            try { EliteBridge.onNumberAlreadyUsed('Facebook account already exists on this number'); } catch (err) {}
                            return;
                        }

                        var existingIdentifyPatterns = [
                            'reset your password',
                            'try another way',
                            'this wasn\'t me',
                            'not you?',
                            'send code via sms',
                            'send code via whatsapp',
                            'we\'ll send you a code',
                            'enter your password',
                            'select your account',
                            'accounts matched',
                            'choose a way to log in',
                            'we found your account',
                            'confirm via sms',
                            'get code'
                        ];
                        var hasSearchInput = !!findVisibleInput([
                            'input[name="email"]',
                            'input[name="contactpoint"]',
                            'input[id="identify_email"]'
                        ]);
                        for (var ei = 0; ei < existingIdentifyPatterns.length; ei++) {
                            if (bodyText.indexOf(existingIdentifyPatterns[ei]) !== -1 && (!hasSearchInput || bodyText.indexOf('try another way') !== -1 || bodyText.indexOf('not you?') !== -1)) {
                                window.__eliteDupBlocked = true;
                                window.__eliteFreshCheckActive = false;
                                window.__eliteAutoCreateActive = false;
                                try { EliteBridge.onNumberAlreadyUsed('Facebook account already exists on this number'); } catch (err) {}
                                return;
                            }
                        }

                        var freshPatterns = [
                            'no search results',
                            'your search did not return any results',
                            'couldn\'t find your account',
                            'couldn\'t find an account',
                            'we couldn\'t find',
                            'no account matches',
                            'no account found',
                            'did not match any account',
                            'doesn\'t match any account',
                            'please try again with other information'
                        ];
                        for (var fi = 0; fi < freshPatterns.length; fi++) {
                            if (bodyText.indexOf(freshPatterns[fi]) !== -1) {
                                window.__eliteFreshCheckActive = false;
                                reportPhase('Number verified fresh');
                                if (!window.__eliteFreshNotified) {
                                    window.__eliteFreshNotified = true;
                                    try { EliteBridge.onNumberFreshVerified(); } catch (err) {}
                                }
                                return;
                            }
                        }

                        if ((urlLower.indexOf('identify') !== -1 || urlLower.indexOf('recover') !== -1) && !window.__eliteFreshSubmitted) {
                            var searchInput = findVisibleInput([
                                'input[name="email"]',
                                'input[name="contactpoint"]',
                                'input[id="identify_email"]',
                                'input[type="text"]',
                                'input[type="tel"]'
                            ]);
                            if (searchInput) {
                                reportPhase('Checking FB number...');
                                setNativeInput(searchInput, window.__eliteTargetNumber);
                                window.__eliteFreshSubmitted = true;
                                var searchBtn = findVisibleInput([
                                    'input[type="submit"]',
                                    'button[name="did_submit"]',
                                    'button[type="submit"]'
                                ]);
                                if (searchBtn) {
                                    clickElementSafely(searchBtn);
                                } else {
                                    clickButtonByLabels(['search', 'find your account', 'continue'], false);
                                }
                            }
                        }
                    } catch (e) {}
                };

                window.__eliteCheckRateLimitPage = function() {
                    if (window.__eliteRateLimitHandled) return true;
                    try {
                        var bodyText = (document.body && document.body.innerText ? document.body.innerText : '').toLowerCase();
                        var limitPatterns = [
                            'we limit how often you can post',
                            'we limit how often',
                            'help protect the community from spam',
                            'against our community standards let us know',
                            'you\'re temporarily blocked',
                            'you have been temporarily blocked',
                            'it looks like you were misusing this feature',
                            'you can\'t use this feature right now',
                            'going too fast',
                            'sorry, we can\'t create an account',
                            'we couldn\'t create your account',
                            'there was an error with your registration',
                            'too many requests',
                            'temporarily restricted',
                            'account creation limit',
                            'action blocked'
                        ];
                        for (var li = 0; li < limitPatterns.length; li++) {
                            if (bodyText.indexOf(limitPatterns[li]) !== -1) {
                                window.__eliteRateLimitHandled = true;
                                reportPhase('FB rate limit — resetting...');
                                clickButtonByLabels(['okay', 'ok', 'continue', 'close', 'got it', 'dismiss'], true);
                                try { EliteBridge.onRateLimitDetected(location.href || ''); } catch (err) {}
                                return true;
                            }
                        }
                    } catch (e) {}
                    return false;
                };

                window.__eliteRunAutoFill = function(forceFill) {
                    try {
                        if (window.__eliteDupBlocked) return;
                        if (window.__eliteCheckRateLimitPage()) return;
                        if (window.__eliteFreshCheckActive) {
                            window.__eliteRunFreshCheck();
                            return;
                        }
                        if (window.__eliteCheckDuplicatePage()) return;

                        var active = !!window.__eliteAutoCreateActive;
                        if (!active && !forceFill) return;

                        if (active && dismissCookieConsentIfVisible()) return;

                        var phone = window.__eliteTargetNumber || '';
                        var firstName = window.__eliteTargetFirstName || '';
                        var lastName = window.__eliteTargetLastName || '';
                        var password = window.__eliteTargetPassword || '';
                        var birthDay = window.__eliteTargetBirthDay || 12;
                        var birthMonth = window.__eliteTargetBirthMonth || 6;
                        var birthYear = window.__eliteTargetBirthYear || 1999;
                        var gender = window.__eliteTargetGender || 'Female';
                        var otp = window.__eliteTargetOtp || '';

                        var bodyText = (document.body && document.body.innerText ? document.body.innerText : '').toLowerCase();

                        // Detect Security Check / Captcha / Account disabled early
                        if (active && (
                            bodyText.indexOf('enter the characters you see') !== -1 ||
                            bodyText.indexOf('security check') !== -1 ||
                            bodyText.indexOf('confirm you\'re human') !== -1 ||
                            bodyText.indexOf('complete the check') !== -1
                        )) {
                            reportPhase('Captcha / Security Check on FB');
                            return;
                        }
                        if (active && (
                            bodyText.indexOf('your account has been disabled') !== -1 ||
                            bodyText.indexOf('we suspended your account') !== -1
                        )) {
                            window.__eliteAutoCreateActive = false;
                            reportPhase('FB suspended / disabled ID');
                            try { EliteBridge.onNumberAlreadyUsed('Account suspended during registration'); } catch (err) {}
                            return;
                        }

                        var firstInput = findVisibleInput([
                            'input[name="firstname"]',
                            'input[aria-label*="First name" i]',
                            'input[placeholder*="First name" i]'
                        ]);
                        var lastInput = findVisibleInput([
                            'input[name="lastname"]',
                            'input[aria-label*="Last name" i]',
                            'input[placeholder*="Last name" i]',
                            'input[aria-label*="Surname" i]',
                            'input[placeholder*="Surname" i]'
                        ]);
                        var fullNameInput = (!firstInput && !lastInput) ? findVisibleInput([
                            'input[aria-label*="Full name" i]',
                            'input[placeholder*="Full name" i]',
                            'input[name="name"]'
                        ]) : null;
                        var passInput = findVisibleInput([
                            'input[name="reg_passwd__"]',
                            'input[type="password"]',
                            'input[aria-label*="Password" i]',
                            'input[placeholder*="Password" i]'
                        ]);
                        var phoneInput = findVisibleInput([
                            'input[name="reg_email__"]',
                            'input[name="contactpoint"]',
                            'input[type="tel"]',
                            'input[autocomplete="tel"]',
                            'input[aria-label*="Mobile" i]',
                            'input[placeholder*="Mobile" i]',
                            'input[aria-label*="Phone" i]',
                            'input[placeholder*="Phone" i]'
                        ]);
                        var phoneConfirmInput = findVisibleInput([
                            'input[name="reg_email_confirmation__"]'
                        ]);
                        var currentUrl = (location.href || '').toLowerCase();
                        if (!currentUrl || currentUrl === 'about:blank' || currentUrl.indexOf('facebook.com') === -1) return;

                        var otpInput = findVisibleInput([
                            'input[name="code"]',
                            'input[name="reg_code"]',
                            'input[name="n"]',
                            'input[name="pin"]',
                            'input[autocomplete="one-time-code"]',
                            'input[aria-label*="confirmation code" i]',
                            'input[placeholder*="confirmation code" i]',
                            'input[aria-label*="enter code" i]',
                            'input[placeholder*="enter code" i]'
                        ]);
                        if (otpInput && (
                            otpInput.type === 'tel' ||
                            otpInput.name === 'reg_email__' ||
                            otpInput.name === 'reg_email_confirmation__' ||
                            otpInput.name === 'contactpoint' ||
                            otpInput.name === 'email' ||
                            otpInput.name === 'pass' ||
                            otpInput.name === 'birthday_day' ||
                            otpInput.name === 'birthday_month' ||
                            otpInput.name === 'birthday_year'
                        )) {
                            otpInput = null;
                        }

                        var agreeVisible = hasButtonLabel(['i agree', 'agree']);
                        var hasOneTapOrSavePrompt = (
                            bodyText.indexOf('log in with one tap') !== -1 ||
                            bodyText.indexOf('save your password now') !== -1 ||
                            bodyText.indexOf('save your login info') !== -1 ||
                            bodyText.indexOf('remember your password') !== -1 ||
                            bodyText.indexOf('make logging in even easier') !== -1
                        );
                        var isLoginScreen = (
                            bodyText.indexOf('log in to facebook') !== -1 ||
                            !!findVisibleInput(['input[name="email"]', 'input[name="pass"]', 'button[name="login"]'])
                        ) && !hasOneTapOrSavePrompt;

                        // Distinguish "choose/send SMS" pre-OTP prompts from actual "code sent / enter code" OTP screens
                        var needsSmsTriggerPrompt = !otpInput && (
                            bodyText.indexOf('is this your mobile number') !== -1 ||
                            bodyText.indexOf('choose how you want to confirm') !== -1 ||
                            bodyText.indexOf('send code via sms') !== -1 ||
                            bodyText.indexOf('confirm by sms') !== -1 ||
                            bodyText.indexOf('text message (sms)') !== -1
                        );

                        var isOtpScreenText = !needsSmsTriggerPrompt && !isLoginScreen && !hasOneTapOrSavePrompt && (
                            bodyText.indexOf('enter the confirmation code') !== -1 ||
                            bodyText.indexOf('enter confirmation code') !== -1 ||
                            bodyText.indexOf('enter the 5-digit code') !== -1 ||
                            bodyText.indexOf('enter the 6-digit code') !== -1 ||
                            bodyText.indexOf('we sent a confirmation code') !== -1 ||
                            bodyText.indexOf('we sent a code to') !== -1 ||
                            bodyText.indexOf('we sent an sms to') !== -1 ||
                            bodyText.indexOf('didn\'t receive a code') !== -1 ||
                            bodyText.indexOf('didn\'t get a code') !== -1 ||
                            bodyText.indexOf('resend sms') !== -1 ||
                            currentUrl.indexOf('confirmemail') !== -1 ||
                            currentUrl.indexOf('reg_confirm') !== -1 ||
                            currentUrl.indexOf('confirm_code') !== -1
                        );

                        var hasLoggedInCookie = false;
                        try {
                            var cMatch = (document.cookie || '').match(/c_user=(\d+)/);
                            hasLoggedInCookie = !!(cMatch && cMatch[1] && cMatch[1] !== '0' && cMatch[1].length >= 5);
                        } catch (ce) {}

                        var isCreatedLoggedInScreen = !needsSmsTriggerPrompt && !isLoginScreen && !hasOneTapOrSavePrompt && (
                            currentUrl.indexOf('home.php') !== -1 ||
                            currentUrl.indexOf('/nux') !== -1 ||
                            currentUrl.indexOf('getting_started') !== -1 ||
                            currentUrl.indexOf('profile_pic') !== -1 ||
                            bodyText.indexOf('add a profile picture') !== -1 ||
                            bodyText.indexOf('find your friends') !== -1 ||
                            bodyText.indexOf('welcome to facebook') !== -1 ||
                            bodyText.indexOf('people you may know') !== -1 ||
                            bodyText.indexOf('what\'s on your mind') !== -1 ||
                            (hasLoggedInCookie && currentUrl.indexOf('/reg') === -1)
                        );

                        // Manual OTP Paste when user taps OTP badge
                        if (forceFill && otp && otpInput) {
                            if (window.__eliteUiVisible) {
                                try { otpInput.focus(); } catch (err) {}
                            }
                            setNativeInput(otpInput, otp);
                            otpInput.dataset.eliteOtpFilled = otp;
                            return;
                        }

                        // Dismiss "Log in with one tap" / "Save your password now" / "Save your login info" promptly without stalling
                        if (active && hasOneTapOrSavePrompt && !firstInput && !lastInput && !fullNameInput && !passInput && !phoneInput && !otpInput && !agreeVisible) {
                            window.__eliteRegSubmitted = true;
                            try { EliteBridge.onRegistrationSubmitted(); } catch (err) {}
                            if (!window.__eliteSaveInfoReadyAt) {
                                window.__eliteSaveInfoReadyAt = Date.now() + 100;
                                scheduleQuickAutoStep(120);
                                return;
                            }
                            if (Date.now() < window.__eliteSaveInfoReadyAt) return;

                            var saveClicks = window.__eliteSaveInfoClicks || 0;
                            if (saveClicks < 2) {
                                if (canRunStep('step_save_info')) {
                                    reportPhase('Confirming Account...');
                                    window.__eliteSaveInfoClicks = saveClicks + 1;
                                    clickButtonByLabels(['not now', 'ok', 'okay', 'save'], true);
                                }
                                return;
                            } else {
                                // Prompt already clicked twice yet account is created on screen — complete and move to next ID
                                window.__eliteAutoCreateActive = false;
                                reportPhase('Account created');
                                if (!window.__eliteOtpNotified) {
                                    window.__eliteOtpNotified = true;
                                    try { EliteBridge.onOtpScreenReached(); } catch (err) {}
                                }
                                return;
                            }
                        }

                        // Strictly require registration submission before marking account created & moving to ID vault
                        if (active && window.__eliteRegSubmitted && !isLoginScreen && !firstInput && !lastInput && !fullNameInput && !passInput && !phoneInput && !agreeVisible && (otpInput || isOtpScreenText || isCreatedLoggedInScreen)) {
                            window.__eliteAutoCreateActive = false;
                            reportPhase(otpInput || isOtpScreenText ? 'OTP screen reached' : 'Account created');
                            if (!window.__eliteOtpNotified) {
                                window.__eliteOtpNotified = true;
                                try { EliteBridge.onOtpScreenReached(); } catch (err) {}
                            }
                            return;
                        }

                        if (!active) return;

                        // 0. If post-submit number confirmation or SMS method prompt is visible, select SMS & continue so OTP is dispatched
                        if (!firstInput && !lastInput && !passInput && !phoneInput && needsSmsTriggerPrompt && canRunStep('step_confirm_sms')) {
                            try {
                                reportPhase('Requesting SMS OTP...');
                                var smsRadio = document.querySelector('input[type="radio"][value*="sms" i], input[type="radio"][value*="phone" i], input[type="radio"][id*="sms" i]');
                                if (smsRadio && !smsRadio.checked) {
                                    smsRadio.checked = true;
                                    clickElementSafely(smsRadio);
                                    try { smsRadio.dispatchEvent(new Event('change', { bubbles: true })); } catch (ce) {}
                                } else {
                                    clickButtonByLabels(['text message (sms)', 'send code via sms', 'confirm by sms', 'sms'], false);
                                }
                                clickButtonByLabels(['yes, continue', 'yes', 'send code', 'send sms', 'continue', 'confirm', 'ok'], false);
                            } catch (se) {}
                            return;
                        }

                        window.__eliteFieldReadyAt = window.__eliteFieldReadyAt || {};

                        // 1. Auto Virtual Name Step
                        if (firstName || lastName) {
                            var nameFilledNow = false;
                            if (firstInput && (forceFill || !firstInput.value || firstInput.dataset.eliteFilled !== firstName)) {
                                reportPhase('Entering Name...');
                                setNativeInput(firstInput, firstName);
                                firstInput.dataset.eliteFilled = firstName;
                                nameFilledNow = true;
                            }
                            if (lastInput && (forceFill || !lastInput.value || lastInput.dataset.eliteFilled !== lastName)) {
                                reportPhase('Entering Name...');
                                setNativeInput(lastInput, lastName);
                                lastInput.dataset.eliteFilled = lastName;
                                nameFilledNow = true;
                            }
                            if (fullNameInput) {
                                var fullVal = (firstName + ' ' + lastName).trim();
                                if (forceFill || !fullNameInput.value || fullNameInput.dataset.eliteFilled !== fullVal) {
                                    reportPhase('Entering Name...');
                                    setNativeInput(fullNameInput, fullVal);
                                    fullNameInput.dataset.eliteFilled = fullVal;
                                    nameFilledNow = true;
                                }
                            }
                            if (nameFilledNow) {
                                window.__eliteFieldReadyAt.name = Date.now() + 80;
                                if (!passInput && !phoneInput) {
                                    scheduleQuickAutoStep(90);
                                    return;
                                }
                            }
                            var isMultiStepNameScreen = (firstInput || fullNameInput) && !passInput && !phoneInput;
                            var namePauseOk = !window.__eliteFieldReadyAt.name || Date.now() >= window.__eliteFieldReadyAt.name;
                            if (isMultiStepNameScreen && namePauseOk && firstInput && (!lastInput || !!lastInput.value) && !!firstInput.value && canRunStep('step_name')) {
                                reportPhase('Entering Name...');
                                clickButtonByLabels(['next', 'continue'], true);
                                return;
                            }
                            if (isMultiStepNameScreen && namePauseOk && fullNameInput && !!fullNameInput.value && canRunStep('step_name')) {
                                reportPhase('Entering Name...');
                                clickButtonByLabels(['next', 'continue'], true);
                                return;
                            }
                            if (isMultiStepNameScreen) return;
                        }

                        // 2. Date of Birth / Age Step (supports <select> AND <input> fields on limited.facebook.com/reg/)
                        var daySel = findVisibleInput(['select[name="birthday_day"]', 'select[id="day"]']);
                        var monthSel = findVisibleInput(['select[name="birthday_month"]', 'select[id="month"]']);
                        var yearSel = findVisibleInput(['select[name="birthday_year"]', 'select[id="year"]']);
                        var dayInp = !daySel ? findVisibleInput(['input[name="birthday_day"]']) : null;
                        var monthInp = !monthSel ? findVisibleInput(['input[name="birthday_month"]']) : null;
                        var yearInp = !yearSel ? findVisibleInput(['input[name="birthday_year"]']) : null;
                        var dateInp = findVisibleInput(['input[type="date"]']);
                        var ageInp = findVisibleInput(['input[name="birthday_age"]', 'input[aria-label*="Age" i]', 'input[placeholder*="Age" i]']);

                        if (daySel && monthSel && yearSel) {
                            var desiredSignature = birthDay + '-' + birthMonth + '-' + birthYear;
                            var dobChanged = false;
                            if (daySel.dataset.eliteDob !== desiredSignature || yearSel.value !== ('' + birthYear)) {
                                reportPhase('Setting Birthday...');
                                setSelectValue(daySel, birthDay, false);
                                setSelectValue(monthSel, birthMonth, true);
                                setSelectValue(yearSel, birthYear, false);
                                daySel.dataset.eliteDob = desiredSignature;
                                dobChanged = true;
                                window.__eliteFieldReadyAt.dob = Date.now() + 80;
                            }
                            if (!passInput && !phoneInput && dobChanged) {
                                scheduleQuickAutoStep(90);
                            } else if (!passInput && !phoneInput && (!window.__eliteFieldReadyAt.dob || Date.now() >= window.__eliteFieldReadyAt.dob) && canRunStep('step_dob')) {
                                reportPhase('Setting Birthday...');
                                clickButtonByLabels(['next', 'continue'], true);
                                return;
                            }
                        } else if (dayInp && monthInp && yearInp) {
                            var dobInpChanged = false;
                            if (dayInp.value !== ('' + birthDay) || monthInp.value !== ('' + birthMonth) || yearInp.value !== ('' + birthYear)) {
                                reportPhase('Setting Birthday...');
                                setNativeInput(dayInp, '' + birthDay);
                                setNativeInput(monthInp, '' + birthMonth);
                                setNativeInput(yearInp, '' + birthYear);
                                dobInpChanged = true;
                                window.__eliteFieldReadyAt.dob = Date.now() + 80;
                            }
                            if (!passInput && !phoneInput && dobInpChanged) {
                                scheduleQuickAutoStep(90);
                            } else if (!passInput && !phoneInput && (!window.__eliteFieldReadyAt.dob || Date.now() >= window.__eliteFieldReadyAt.dob) && canRunStep('step_dob')) {
                                reportPhase('Setting Birthday...');
                                clickButtonByLabels(['next', 'continue'], true);
                                return;
                            }
                        } else if (dateInp) {
                            var isoDate = birthYear + '-' + pad2(birthMonth) + '-' + pad2(birthDay);
                            var dateChanged = false;
                            if (dateInp.value !== isoDate) {
                                reportPhase('Setting Birthday...');
                                setNativeInput(dateInp, isoDate);
                                dateChanged = true;
                                window.__eliteFieldReadyAt.dob = Date.now() + 80;
                            }
                            if (!passInput && !phoneInput && dateChanged) {
                                scheduleQuickAutoStep(90);
                            } else if (!passInput && !phoneInput && (!window.__eliteFieldReadyAt.dob || Date.now() >= window.__eliteFieldReadyAt.dob) && canRunStep('step_dob')) {
                                clickButtonByLabels(['next', 'continue'], true);
                                return;
                            }
                        } else if (ageInp) {
                            var targetAge = '' + (new Date().getFullYear() - birthYear);
                            var ageChanged = false;
                            if (ageInp.value !== targetAge) {
                                reportPhase('Setting Birthday...');
                                setNativeInput(ageInp, targetAge);
                                ageChanged = true;
                                window.__eliteFieldReadyAt.dob = Date.now() + 80;
                            }
                            if (!passInput && !phoneInput && ageChanged) {
                                scheduleQuickAutoStep(90);
                            } else if (!passInput && !phoneInput && (!window.__eliteFieldReadyAt.dob || Date.now() >= window.__eliteFieldReadyAt.dob) && canRunStep('step_dob')) {
                                clickButtonByLabels(['next', 'continue', 'use date of birth'], true);
                                return;
                            }
                        }

                        // 3. Gender Step (works even when <input name="sex"> is hidden inside a visible <label> on single-page reg!)
                        var genderSatisfied = true;
                        if (gender) {
                            var targetSexVal = gender.toLowerCase() === 'male' ? '2' : '1';
                            var classicRadio = document.querySelector('input[name="sex"][value="' + targetSexVal + '"]');
                            var radioLabel = null;
                            if (classicRadio) {
                                radioLabel = classicRadio.closest('label') ||
                                    (classicRadio.id ? document.querySelector('label[for="' + classicRadio.id + '"]') : null) ||
                                    classicRadio.parentElement;
                            }
                            var anySexRadioPresent = !!document.querySelector('input[name="sex"]');
                            if (classicRadio && (isVisibleEl(classicRadio) || isVisibleEl(radioLabel))) {
                                if (!classicRadio.checked) {
                                    reportPhase('Selecting Gender...');
                                    classicRadio.checked = true;
                                    if (radioLabel && isVisibleEl(radioLabel)) {
                                        clickElementSafely(radioLabel);
                                    }
                                    clickElementSafely(classicRadio);
                                    classicRadio.dispatchEvent(new Event('input', { bubbles: true }));
                                    classicRadio.dispatchEvent(new Event('change', { bubbles: true }));
                                }
                                genderSatisfied = !!classicRadio.checked;
                                if (!passInput && !phoneInput && !firstInput && canRunStep('step_gender')) {
                                    clickButtonByLabels(['next', 'continue'], true);
                                    return;
                                }
                            } else if (!anySexRadioPresent && (bodyText.indexOf("what's your gender") !== -1 || bodyText.indexOf('select your gender') !== -1 || bodyText.indexOf('gender') !== -1)) {
                                var gNeedle = gender.toLowerCase();
                                var gEls = document.querySelectorAll('label, [role="radio"], [role="button"], div[tabindex], span');
                                var clickedGenderEl = false;
                                for (var g = 0; g < gEls.length; g++) {
                                    var gTxt = (gEls[g].innerText || '').trim().toLowerCase();
                                    if (gTxt === gNeedle && isVisibleEl(gEls[g])) {
                                        if (gEls[g].getAttribute('aria-checked') !== 'true' && gEls[g].dataset.eliteGenderPicked !== gNeedle) {
                                            reportPhase('Selecting Gender...');
                                            clickElementSafely(gEls[g]);
                                            gEls[g].dataset.eliteGenderPicked = gNeedle;
                                            clickedGenderEl = true;
                                        }
                                        break;
                                    }
                                }
                                if (!passInput && !phoneInput && !firstInput && !daySel && !dateInp && !ageInp && canRunStep('step_gender')) {
                                    setTimeout(function() {
                                        clickButtonByLabels(['next', 'continue'], true);
                                    }, 60);
                                    return;
                                }
                            }
                        }

                        // 4. Phone Number Step (with React state commit delay + invalid-phone auto-recovery)
                        if (phone) {
                            var emailOnlyMode = phoneInput &&
                                (phoneInput.type || '').toLowerCase() === 'email' &&
                                ((phoneInput.placeholder || '') + ' ' + (phoneInput.getAttribute('aria-label') || '')).toLowerCase().indexOf('mobile') === -1 &&
                                ((phoneInput.placeholder || '') + ' ' + (phoneInput.getAttribute('aria-label') || '')).toLowerCase().indexOf('phone') === -1;

                            if (!phoneInput || emailOnlyMode) {
                                if (bodyText.indexOf('email') !== -1 || emailOnlyMode || findVisibleInput(['input[type="email"]', 'input[aria-label*="Email" i]'])) {
                                    if (canRunStep('switch_mobile')) {
                                        var switched = clickButtonByLabels([
                                            'sign up with mobile number',
                                            'use mobile number',
                                            'use phone number instead',
                                            'mobile number instead',
                                            'sign up with mobile'
                                        ], false);
                                        if (switched) return;
                                    }
                                }
                            }
                            if (phoneInput) {
                                var invalidPhoneMsgVisible = (
                                    bodyText.indexOf('please enter a valid phone') !== -1 ||
                                    bodyText.indexOf('please enter a valid mobile') !== -1 ||
                                    bodyText.indexOf('enter a valid mobile number') !== -1 ||
                                    bodyText.indexOf('enter a valid phone number') !== -1 ||
                                    bodyText.indexOf('invalid phone number') !== -1 ||
                                    bodyText.indexOf('not a valid phone number') !== -1 ||
                                    bodyText.indexOf('mobile number looks wrong') !== -1
                                );

                                var dialStr = (window.__eliteTargetDial || '').replace(/\D/g, '');
                                var noPlusStr = (window.__eliteTargetNoPlus || phone).replace(/\D/g, '');
                                var valueToType = phone;
                                var countrySel = findVisibleInput([
                                    'select[name*="country" i]',
                                    'select[aria-label*="country" i]',
                                    'select[id*="country" i]'
                                ]);
                                var countryMatched = false;
                                if (countrySel && dialStr) {
                                    var cOpts = countrySel.options || [];
                                    for (var ci = 0; ci < cOpts.length; ci++) {
                                        var optTxt = (cOpts[ci].text || '') + ' ' + (cOpts[ci].value || '');
                                        if (optTxt.indexOf('+' + dialStr) !== -1 || cOpts[ci].value === dialStr) {
                                            countryMatched = true;
                                            if (countrySel.selectedIndex !== ci) {
                                                countrySel.selectedIndex = ci;
                                                setNativeInput(countrySel, cOpts[ci].value);
                                                window.__eliteFieldReadyAt.phone = Date.now() + 90;
                                                scheduleQuickAutoStep(110);
                                            }
                                            if (noPlusStr.indexOf(dialStr) === 0 && noPlusStr.length > dialStr.length + 5) {
                                                valueToType = noPlusStr.slice(dialStr.length);
                                            }
                                            break;
                                        }
                                    }
                                }

                                if (invalidPhoneMsgVisible && canRunStep('invalid_phone_retry')) {
                                    window.__elitePhoneRetryCount = (window.__elitePhoneRetryCount || 0) + 1;
                                    if (window.__elitePhoneRetryCount >= 3) {
                                        window.__eliteDupBlocked = true;
                                        window.__eliteAutoCreateActive = false;
                                        window.__eliteFreshCheckActive = false;
                                        try { EliteBridge.onNumberAlreadyUsed('Invalid phone format — swapping number'); } catch (err) {}
                                        return;
                                    }
                                    // Retry #1: refill cleanly if box was blank/missed; Retry #2: toggle format (+digits vs noPlus/full)
                                    var curPhoneDigits = (phoneInput.value || '').replace(/\D/g, '').length;
                                    if (curPhoneDigits >= 7 && (window.__elitePhoneFormatMode || 0) === 0) {
                                        window.__elitePhoneFormatMode = 1;
                                    }
                                    phoneInput.dataset.eliteFilled = '';
                                    if (phoneConfirmInput) phoneConfirmInput.dataset.eliteFilled = '';
                                    delete window.__eliteStepLast['step_phone|' + (location.pathname || '') + '|' + (location.search || '')];
                                    reportPhase('Retrying Phone...');
                                }

                                if ((window.__elitePhoneFormatMode || 0) === 1) {
                                    valueToType = countryMatched ? phone : noPlusStr;
                                }

                                var phoneJustTyped = false;
                                var curInputTrim = (phoneInput.value || '').trim();
                                if (forceFill || !curInputTrim || curInputTrim !== valueToType || phoneInput.dataset.eliteFilled !== valueToType) {
                                    reportPhase('Entering Phone...');
                                    setNativeInput(phoneInput, valueToType);
                                    phoneInput.dataset.eliteFilled = valueToType;
                                    phoneJustTyped = true;
                                    window.__eliteFieldReadyAt.phone = Date.now() + 85;
                                }
                                if (phoneConfirmInput && (forceFill || (phoneConfirmInput.value || '').trim() !== valueToType || phoneConfirmInput.dataset.eliteFilled !== valueToType)) {
                                    setNativeInput(phoneConfirmInput, valueToType);
                                    phoneConfirmInput.dataset.eliteFilled = valueToType;
                                    phoneJustTyped = true;
                                    window.__eliteFieldReadyAt.phone = Date.now() + 85;
                                }
                                var phoneDigitsLen = (phoneInput.value || '').replace(/\D/g, '').length;
                                var phonePauseOk = !window.__eliteFieldReadyAt.phone || Date.now() >= window.__eliteFieldReadyAt.phone;
                                if (!passInput && !firstInput && phoneJustTyped) {
                                    scheduleQuickAutoStep(100);
                                }
                                if (!passInput && !firstInput && !phoneJustTyped && phonePauseOk && phoneDigitsLen >= 7 && canRunStep('step_phone')) {
                                    reportPhase('Entering Phone...');
                                    clickButtonByLabels(['next', 'continue'], true);
                                    return;
                                }
                                if (!passInput && !firstInput) return;
                            }
                        }

                        // 5. Custom Password Step & Final Registration Submit on limited.facebook.com/reg/
                        var allVisibleFilled = (!firstInput || !!firstInput.value) &&
                            (!lastInput || !!lastInput.value) &&
                            (!fullNameInput || !!fullNameInput.value) &&
                            (!daySel || !!daySel.value) &&
                            (!monthSel || !!monthSel.value) &&
                            (!yearSel || !!yearSel.value) &&
                            genderSatisfied &&
                            (!phoneInput || ((phoneInput.value || '').replace(/\D/g, '').length >= 7)) &&
                            (!phoneConfirmInput || ((phoneConfirmInput.value || '').replace(/\D/g, '').length >= 7));

                        if (password && passInput) {
                            var passJustTyped = false;
                            if (forceFill || !passInput.value || passInput.dataset.elitePassFilled !== password) {
                                reportPhase('Setting Password...');
                                setNativeInput(passInput, password);
                                passInput.dataset.elitePassFilled = password;
                                passJustTyped = true;
                                window.__eliteReadyToSubmitAt = Date.now() + 110;
                                scheduleQuickAutoStep(130);
                            }
                            var submitPausePassed = !window.__eliteReadyToSubmitAt || Date.now() >= window.__eliteReadyToSubmitAt;
                            if (!passJustTyped && submitPausePassed && allVisibleFilled && passInput.value.length >= 6 && canRunStep('step_password')) {
                                reportPhase('Submitting registration...');
                                window.__eliteRegSubmitted = true;
                                try { EliteBridge.onRegistrationSubmitted(); } catch (err) {}
                                var websubmitBtn = findVisibleInput([
                                    'button[name="websubmit"]',
                                    'input[name="websubmit"]',
                                    'form[action*="reg"] button[type="submit"]',
                                    'form[action*="reg"] input[type="submit"]',
                                    'form button[type="submit"]',
                                    'form input[type="submit"]'
                                ]);
                                if (websubmitBtn) {
                                    clickElementSafely(websubmitBtn);
                                } else {
                                    clickButtonByLabels(['sign up', 'create account', 'next', 'continue', 'submit'], true);
                                }
                                return;
                            }
                        }

                        // 6. Landing / "Get started" or Terms "I agree" / "Save your login info"
                        if (!firstInput && !lastInput && !fullNameInput && !passInput && !phoneInput && !otpInput) {
                            if (!window.__eliteAgreeReadyAt) {
                                window.__eliteAgreeReadyAt = Date.now() + 100;
                                scheduleQuickAutoStep(120);
                            }
                            if (Date.now() < window.__eliteAgreeReadyAt) return;

                            if (agreeVisible && canRunStep('step_agree')) {
                                reportPhase('Submitting Agreement...');
                                window.__eliteAgreeReadyAt = Date.now() + 2000;
                                window.__eliteRegSubmitted = true;
                                try { EliteBridge.onRegistrationSubmitted(); } catch (err) {}
                                clickButtonByLabels(['i agree', 'agree'], true);
                                return;
                            }
                            if ((bodyText.indexOf('agree to facebook') !== -1 || bodyText.indexOf('agree to meta') !== -1 || bodyText.indexOf('terms and privacy') !== -1 || bodyText.indexOf('privacy policy') !== -1 || bodyText.indexOf('finish signing up') !== -1) && canRunStep('step_agree')) {
                                reportPhase('Submitting Agreement...');
                                window.__eliteAgreeReadyAt = Date.now() + 2000;
                                window.__eliteRegSubmitted = true;
                                try { EliteBridge.onRegistrationSubmitted(); } catch (err) {}
                                if (!clickButtonByLabels(['i agree', 'agree', 'sign up', 'create account', 'yes, continue', 'continue'], true)) {
                                    clickButtonByLabels(['i agree', 'finish signing up', 'create account'], false);
                                }
                                return;
                            }
                            if ((bodyText.indexOf('get started') !== -1 || bodyText.indexOf('join facebook') !== -1 || bodyText.indexOf('create new account') !== -1) && canRunStep('step_get_started')) {
                                reportPhase('Opening registration...');
                                clickButtonByLabels(['get started', 'create new account', 'create account', 'next'], false);
                                return;
                            }
                        }
                    } catch (e) {}
                };

                if (!window.__eliteAutoWatcherStarted) {
                    window.__eliteAutoWatcherStarted = true;
                    window.__eliteLastDupText = '';

                    var isOtpOrResendUrl = function() {
                        var u = (location.href || '').toLowerCase();
                        return u.indexOf('confirm') !== -1 ||
                            u.indexOf('resend') !== -1 ||
                            u.indexOf('send_code') !== -1 ||
                            u.indexOf('two_step') !== -1 ||
                            u.indexOf('checkpoint') !== -1 ||
                            u.indexOf('verify') !== -1 ||
                            u.indexOf('otp') !== -1;
                    };

                    var checkDupAndAuto = function() {
                        if (!window.__eliteAutoCreateActive && !window.__eliteFreshCheckActive && !window.__eliteTargetNumber) {
                            return;
                        }
                        if (window.__eliteAutoCreateActive || window.__eliteFreshCheckActive) {
                            if (window.__eliteCheckRateLimitPage && window.__eliteCheckRateLimitPage()) {
                                return;
                            }
                        }
                        if (window.__eliteFreshCheckActive) {
                            window.__eliteRunFreshCheck();
                            return;
                        }
                        if (window.__eliteAutoCreateActive) {
                            window.__eliteRunAutoFill(false);
                        } else if (window.__eliteTargetNumber && !isOtpOrResendUrl()) {
                            window.__eliteCheckDuplicatePage();
                        }
                    };

                    try {
                        var moTimer = null;
                        var mo = new MutationObserver(function() {
                            if (!window.__eliteAutoCreateActive && !window.__eliteFreshCheckActive) return;
                            if (moTimer) return;
                            moTimer = setTimeout(function() {
                                moTimer = null;
                                checkDupAndAuto();
                            }, 220);
                        });
                        mo.observe(document.documentElement || document.body, {
                            childList: true,
                            subtree: true
                        });
                    } catch (e) {}

                    setInterval(checkDupAndAuto, 450);
                }
            })();
        """.trimIndent()
    }
}
