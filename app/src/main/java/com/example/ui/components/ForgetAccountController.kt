package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.webkit.ProfileStore
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import org.json.JSONObject

class EliteForgetBridge(
    private val onPhaseCaptured: (String) -> Unit,
    private val onCaptchaDetectedCaptured: (String) -> Unit,
    private val onCaptchaClearedCaptured: () -> Unit,
    private val onSmsRequestedCaptured: () -> Unit,
    private val onCodeScreenReachedCaptured: () -> Unit,
    private val onSmsUnavailableCaptured: (String) -> Unit,
    private val onAccountNotFoundCaptured: (String) -> Unit,
    private val onRateLimitCaptured: (String) -> Unit
) {
    @JavascriptInterface
    fun onPhase(phase: String) {
        onPhaseCaptured(phase)
    }

    @JavascriptInterface
    fun onCaptchaDetected(hint: String) {
        onCaptchaDetectedCaptured(hint)
    }

    @JavascriptInterface
    fun onCaptchaCleared() {
        onCaptchaClearedCaptured()
    }

    @JavascriptInterface
    fun onSmsRequested() {
        onSmsRequestedCaptured()
    }

    @JavascriptInterface
    fun onCodeScreenReached() {
        onCodeScreenReachedCaptured()
    }

    @JavascriptInterface
    fun onSmsUnavailable(reason: String) {
        onSmsUnavailableCaptured(reason)
    }

    @JavascriptInterface
    fun onAccountNotFound(reason: String) {
        onAccountNotFoundCaptured(reason)
    }

    @JavascriptInterface
    fun onRateLimit(reason: String) {
        onRateLimitCaptured(reason)
    }
}

class ForgetAccountController(
    private val context: Context
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var forgetWebView: SyncWebView? = null
    private var uaIndex = 0
    private var sessionGeneration = 0L

    var loadingProgress by mutableIntStateOf(100)
    var pageError by mutableStateOf<String?>(null)
    var canGoBack by mutableStateOf(false)
        private set

    private var activeFullNumber: String = ""
    private var activeNoPlusNumber: String = ""
    private var activeDarkMode: Boolean = true
    private var isAutomationRunning: Boolean = false

    var onPhaseChanged: ((String) -> Unit)? = null
    var onCaptchaStateChanged: ((paused: Boolean, hint: String) -> Unit)? = null
    var onSmsOtpRequested: (() -> Unit)? = null
    var onCodeScreenReached: (() -> Unit)? = null
    var onSmsUnavailable: ((String) -> Unit)? = null
    var onAccountNotFound: ((String) -> Unit)? = null
    var onRateLimit: ((String) -> Unit)? = null

    private fun evalJsSafely(view: WebView?, js: String) {
        if (view == null) return
        runCatching { view.evaluateJavascript(js, null) }
    }

    private fun nextMobileUa(): String {
        val ua = FORGET_UA_POOL[uaIndex % FORGET_UA_POOL.size]
        uaIndex = (uaIndex + 1) % FORGET_UA_POOL.size
        return ua
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun configureWebView(webView: SyncWebView, isDarkMode: Boolean) {
        forgetWebView = webView
        activeDarkMode = isDarkMode
        runCatching {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
                val profileCache = java.io.File(context.cacheDir, "WebView/$FORGET_PROFILE_NAME/HTTP Cache/Code Cache")
                java.io.File(profileCache, "js").mkdirs()
                java.io.File(profileCache, "wasm").mkdirs()
                WebViewCompat.setProfile(webView, FORGET_PROFILE_NAME)
                val profile = ProfileStore.getInstance().getProfile(FORGET_PROFILE_NAME)
                val cm = profile?.cookieManager ?: CookieManager.getInstance()
                cm.setAcceptCookie(true)
                cm.setAcceptThirdPartyCookies(webView, true)
            } else {
                val cm = CookieManager.getInstance()
                cm.setAcceptCookie(true)
                cm.setAcceptThirdPartyCookies(webView, true)
            }
        }

        webView.settings.apply {
            javaScriptEnabled = true
            javaScriptCanOpenWindowsAutomatically = true
            domStorageEnabled = true
            databaseEnabled = true
            allowFileAccess = true
            allowContentAccess = true
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = false
            displayZoomControls = false
            setSupportZoom(false)
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            cacheMode = WebSettings.LOAD_DEFAULT
            userAgentString = nextMobileUa()
            textZoom = 100
        }

        try {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST)) {
                @Suppress("DEPRECATION")
                WebSettingsCompat.setRequestedWithHeaderOriginAllowList(webView.settings, emptySet())
            }
        } catch (_: Throwable) {
        }

        webView.allowFocusInteraction = true
        webView.isFocusable = true
        webView.isFocusableInTouchMode = true
        webView.descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            webView.importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_AUTO
        }
        webView.isVerticalScrollBarEnabled = false
        webView.isHorizontalScrollBarEnabled = false
        runCatching {
            webView.onResume()
            webView.resumeTimers()
        }

        runCatching { webView.removeJavascriptInterface("EliteForgetBridge") }
        webView.addJavascriptInterface(
            EliteForgetBridge(
                onPhaseCaptured = { phase ->
                    mainHandler.post { onPhaseChanged?.invoke(phase) }
                },
                onCaptchaDetectedCaptured = { hint ->
                    mainHandler.post { onCaptchaStateChanged?.invoke(true, hint) }
                },
                onCaptchaClearedCaptured = {
                    mainHandler.post { onCaptchaStateChanged?.invoke(false, "") }
                },
                onSmsRequestedCaptured = {
                    mainHandler.post { onSmsOtpRequested?.invoke() }
                },
                onCodeScreenReachedCaptured = {
                    mainHandler.post { onCodeScreenReached?.invoke() }
                },
                onSmsUnavailableCaptured = { reason ->
                    mainHandler.post { onSmsUnavailable?.invoke(reason) }
                },
                onAccountNotFoundCaptured = { reason ->
                    mainHandler.post { onAccountNotFound?.invoke(reason) }
                },
                onRateLimitCaptured = { reason ->
                    mainHandler.post { onRateLimit?.invoke(reason) }
                }
            ),
            "EliteForgetBridge"
        )

        if (isAutomationRunning && activeFullNumber.isNotBlank()) {
            startForgetForNumber(activeFullNumber, activeNoPlusNumber, activeDarkMode)
        }
    }

    fun unregisterWebView() {
        isAutomationRunning = false
        sessionGeneration++
        runCatching {
            forgetWebView?.stopLoading()
            forgetWebView?.webChromeClient = null
            forgetWebView?.removeJavascriptInterface("EliteForgetBridge")
            forgetWebView?.destroy()
        }
        forgetWebView = null
        loadingProgress = 100
        pageError = null
        canGoBack = false
    }

    fun refreshBackState() {
        canGoBack = runCatching { forgetWebView?.canGoBack() == true }.getOrDefault(false)
    }

    fun goBack(): Boolean {
        val view = forgetWebView ?: return false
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

    fun reloadCurrent() {
        pageError = null
        val view = forgetWebView ?: return
        runCatching {
            if (view.url.isNullOrBlank() || view.url == "about:blank") {
                view.loadUrl(FORGET_RECOVER_URL)
            } else {
                view.reload()
            }
        }
    }

    fun resumeAfterManualCaptcha() {
        val view = forgetWebView ?: return
        evalJsSafely(
            view,
            """
            (function() {
                window.__eliteForgetPausedForCaptcha = false;
                window.__eliteForgetCooldown = {};
                if (window.__eliteRunForgetStep) window.__eliteRunForgetStep();
            })();
            """.trimIndent()
        )
    }

    fun injectScripts(view: WebView?) {
        if (view == null) return
        applyDarkModeCss(view, activeDarkMode)
        evalJsSafely(view, FORGET_AUTOMATION_JS)
        pushTargetsToView(view)
    }

    fun startForgetForNumber(fullNumber: String, noPlusNumber: String, isDarkMode: Boolean) {
        activeFullNumber = fullNumber.trim()
        activeNoPlusNumber = noPlusNumber.filter { it.isDigit() }
        activeDarkMode = isDarkMode
        isAutomationRunning = true
        sessionGeneration++
        val launchGen = sessionGeneration

        val view = forgetWebView ?: return
        pageError = null
        loadingProgress = 10

        runCatching {
            view.settings.userAgentString = nextMobileUa()
            view.stopLoading()
            view.loadUrl("about:blank")
            view.clearCache(true)
            view.clearHistory()
            view.clearFormData()
        }

        clearSessionStorageAndCookies {
            if (sessionGeneration != launchGen || !isAutomationRunning) return@clearSessionStorageAndCookies
            evalJsSafely(
                view,
                """
                window.__eliteForgetActive = true;
                window.__eliteForgetSearched = false;
                window.__eliteForgetLastSearchAt = 0;
                window.__eliteForgetRetriedNoPlus = false;
                window.__eliteForgetSmsClicked = false;
                window.__eliteForgetCodeReached = false;
                window.__eliteForgetCodeAt = 0;
                window.__eliteForgetResentOnce = false;
                window.__eliteForgetTerminalReported = false;
                window.__eliteForgetPausedForCaptcha = false;
                window.__eliteForgetCooldown = {};
                """.trimIndent()
            )
            pushTargetsToView(view)
            runCatching { view.loadUrl(FORGET_RECOVER_URL) }
        }
    }

    fun stopAutomation() {
        isAutomationRunning = false
        sessionGeneration++
        evalJsSafely(forgetWebView, "window.__eliteForgetActive = false;")
    }

    private fun pushTargetsToView(view: WebView) {
        val qFull = JSONObject.quote(activeFullNumber)
        val qNoPlus = JSONObject.quote(activeNoPlusNumber)
        val activeFlag = if (isAutomationRunning) "true" else "false"
        evalJsSafely(
            view,
            """
            (function() {
                window.__eliteForgetActive = $activeFlag;
                window.__eliteForgetFullNumber = $qFull;
                window.__eliteForgetNoPlus = $qNoPlus;
                if (window.__eliteForgetActive && window.__eliteRunForgetStep) {
                    window.__eliteRunForgetStep();
                }
            })();
            """.trimIndent()
        )
    }

    private fun clearSessionStorageAndCookies(onDone: () -> Unit) {
        val invoked = java.util.concurrent.atomic.AtomicBoolean(false)
        val finishOnce = {
            if (invoked.compareAndSet(false, true)) {
                mainHandler.post { onDone() }
            }
        }
        mainHandler.postDelayed(finishOnce, 450L)

        if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
            val handled = runCatching {
                val profile = ProfileStore.getInstance().getProfile(FORGET_PROFILE_NAME)
                if (profile != null) {
                    runCatching { profile.webStorage.deleteAllData() }
                    profile.cookieManager.removeAllCookies {
                        runCatching { profile.cookieManager.flush() }
                        finishOnce()
                    }
                    true
                } else false
            }.getOrDefault(false)
            if (handled) return
        }

        runCatching { WebStorage.getInstance().deleteAllData() }
        runCatching {
            val cm = CookieManager.getInstance()
            cm.removeAllCookies {
                runCatching { cm.flush() }
                finishOnce()
            }
        }.onFailure { finishOnce() }
    }

    private fun applyDarkModeCss(webView: WebView, enabled: Boolean) {
        val js = if (enabled) {
            """
            (function() {
                var style = document.getElementById('elite-dark-mode');
                if (!style) {
                    style = document.createElement('style');
                    style.id = 'elite-dark-mode';
                    style.textContent = 'html { filter: invert(90%) hue-rotate(180deg) !important; background: #0d1117 !important; } img, video, iframe, [style*="background-image"] { filter: invert(100%) hue-rotate(180deg) !important; }';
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

    fun resolveFacebookUrl(rawUrl: String?): String? {
        val trimmed = rawUrl?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val base = "https://mbasic.facebook.com"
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
            else -> "$base/${trimmed.trimStart('/')}"
        }
    }

    companion object {
        private const val FORGET_PROFILE_NAME = "elite_forget_dedicated"
        const val FORGET_RECOVER_URL = "https://mbasic.facebook.com/login/identify/?ctx=recover"

        private val FORGET_UA_POOL = listOf(
            "Mozilla/5.0 (Linux; Android 14; Pixel 8 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/135.0.7049.111 Mobile Safari/537.36",
            "Mozilla/5.0 (Linux; Android 14; SM-S928B) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.6998.135 Mobile Safari/537.36",
            "Mozilla/5.0 (Linux; Android 14; CPH2581) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/135.0.7049.84 Mobile Safari/537.36",
            "Mozilla/5.0 (Linux; Android 14; SM-A556E) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.6998.108 Mobile Safari/537.36"
        )

        private val FORGET_AUTOMATION_JS = """
            (function() {
                if (window.__eliteForgetInstalled) return;
                window.__eliteForgetInstalled = true;

                function isVisible(el) {
                    if (!el) return false;
                    var s = window.getComputedStyle ? getComputedStyle(el) : null;
                    if (s && (s.display === 'none' || s.visibility === 'hidden' || s.opacity === '0')) return false;
                    var r = el.getBoundingClientRect();
                    return r.width > 0 && r.height > 0;
                }

                function findVisible(selectors) {
                    for (var i = 0; i < selectors.length; i++) {
                        try {
                            var els = document.querySelectorAll(selectors[i]);
                            for (var j = 0; j < els.length; j++) {
                                if (isVisible(els[j])) return els[j];
                            }
                        } catch (e) {}
                    }
                    return null;
                }

                function setNativeVal(el, val) {
                    if (!el) return;
                    var proto = HTMLInputElement.prototype;
                    var desc = Object.getOwnPropertyDescriptor(proto, 'value');
                    if (desc && desc.set) desc.set.call(el, val); else el.value = val;
                    el.dispatchEvent(new Event('input', { bubbles: true }));
                    el.dispatchEvent(new Event('change', { bubbles: true }));
                }

                function clickSafely(el) {
                    if (!el) return false;
                    try {
                        try { el.scrollIntoView({ behavior: 'auto', block: 'center' }); } catch (e) {}
                        el.dispatchEvent(new MouseEvent('mousedown', { bubbles: true, cancelable: true }));
                        el.dispatchEvent(new MouseEvent('mouseup', { bubbles: true, cancelable: true }));
                        el.click();
                        return true;
                    } catch (e) {
                        return false;
                    }
                }

                function clickButtonLabels(labels, exactOnly) {
                    var els = document.querySelectorAll('button, input[type="submit"], input[type="button"], a[role="button"], a, div[role="button"], span[role="button"]');
                    for (var l = 0; l < labels.length; l++) {
                        var needle = labels[l].toLowerCase();
                        for (var i = 0; i < els.length; i++) {
                            var el = els[i];
                            if (!isVisible(el) || el.disabled || el.getAttribute('aria-disabled') === 'true') continue;
                            var txt = (el.innerText || el.value || el.getAttribute('aria-label') || '').replace(/\s+/g, ' ').trim().toLowerCase();
                            if (!txt) continue;
                            if (exactOnly ? (txt === needle) : (txt === needle || txt.indexOf(needle) !== -1)) {
                                return clickSafely(el);
                            }
                        }
                    }
                    return false;
                }

                function canRun(key, ms) {
                    window.__eliteForgetCooldown = window.__eliteForgetCooldown || {};
                    var now = Date.now();
                    var screenKey = key + '|' + (location.pathname || '');
                    var prev = window.__eliteForgetCooldown[screenKey] || 0;
                    if (now - prev < (ms || 1400)) return false;
                    window.__eliteForgetCooldown[screenKey] = now;
                    return true;
                }

                function reportPhase(msg) {
                    if (window.__eliteForgetLastPhase === msg) return;
                    window.__eliteForgetLastPhase = msg;
                    try { EliteForgetBridge.onPhase(msg); } catch (e) {}
                }

                function detectCaptcha(bodyText) {
                    var captchaEl = findVisible([
                        'input[name="captcha_response"]',
                        'input[id*="captcha" i]',
                        'input[name*="captcha" i]',
                        'input[placeholder*="characters" i]',
                        'input[aria-label*="characters" i]',
                        'img[src*="captcha" i]',
                        'iframe[src*="recaptcha"]',
                        'iframe[src*="arkose"]',
                        'iframe[src*="captcha"]',
                        '.g-recaptcha',
                        '[data-sitekey]'
                    ]);
                    if (captchaEl) return 'Captcha challenge visible — solve to continue';
                    var cues = [
                        'enter the characters you see',
                        'type the characters',
                        'to continue, enter the characters',
                        'confirm you\'re human',
                        'confirm that you\'re human',
                        'complete the security check',
                        'solve this puzzle',
                        'what code is in the image'
                    ];
                    for (var i = 0; i < cues.length; i++) {
                        if (bodyText.indexOf(cues[i]) !== -1) {
                            return 'Captcha / Security Check — complete below to continue';
                        }
                    }
                    return '';
                }

                function getOptionRowText(radio) {
                    var pieces = [];
                    var lbl = radio.closest ? radio.closest('label') : null;
                    if (lbl && lbl.innerText) pieces.push(lbl.innerText);
                    if (radio.id) {
                        var forLbl = document.querySelector('label[for="' + CSS.escape(radio.id) + '"]');
                        if (forLbl && forLbl.innerText) pieces.push(forLbl.innerText);
                    }
                    var node = radio.parentElement;
                    for (var depth = 0; depth < 4 && node && node !== document.body; depth++) {
                        var innerRadios = node.querySelectorAll('input[type="radio"], [role="radio"]');
                        if (innerRadios.length <= 1 && node.innerText) {
                            pieces.push(node.innerText);
                        } else {
                            break;
                        }
                        node = node.parentElement;
                    }
                    pieces.push(radio.getAttribute('aria-label') || '');
                    pieces.push(radio.value || '');
                    return pieces.join(' ').replace(/\s+/g, ' ').trim().toLowerCase();
                }

                function isForbiddenDeliveryOption(txt, val) {
                    if (txt.indexOf('whatsapp') !== -1 || txt.indexOf('whats app') !== -1) return true;
                    if (val.indexOf('whatsapp') !== -1 || val === 'wa' || val.indexOf('wa_') !== -1 || val.indexOf('_wa') !== -1) return true;
                    if (txt.indexOf('phone call') !== -1 || txt.indexOf('voice call') !== -1 || /\bcall\b/.test(txt) || /\bvoice\b/.test(txt)) return true;
                    if (val.indexOf('call') !== -1 || val.indexOf('voice') !== -1) return true;
                    if (txt.indexOf('enter password') !== -1 || txt.indexOf('log in with password') !== -1 || val.indexOf('password') !== -1) return true;
                    if (txt.indexOf('google account') !== -1 || txt.indexOf('use my google') !== -1) return true;
                    if (txt.indexOf('email') !== -1 && txt.indexOf('sms') === -1 && txt.indexOf('text message') === -1) return true;
                    return false;
                }

                function isSmsDeliveryOption(txt, val) {
                    if (isForbiddenDeliveryOption(txt, val)) return false;
                    return (
                        txt.indexOf('sms') !== -1 ||
                        txt.indexOf('text message') !== -1 ||
                        txt.indexOf('send code via text') !== -1 ||
                        val.indexOf('sms') !== -1
                    );
                }

                window.__eliteRunForgetStep = function() {
                    try {
                        if (!window.__eliteForgetActive || window.__eliteForgetTerminalReported) return;
                        var urlLower = (location.href || '').toLowerCase();
                        if (!urlLower || urlLower === 'about:blank' || urlLower.indexOf('facebook.com') === -1) return;

                        var bodyText = (document.body && document.body.innerText ? document.body.innerText : '').toLowerCase();

                        // 1. Cookie banner dismiss
                        var cookieBtn = findVisible([
                            'button[data-cookiebanner="accept_button"]',
                            'button[data-testid="cookie-policy-manage-dialog-accept-button"]',
                            'button[title*="Allow all cookies" i]'
                        ]);
                        if (cookieBtn && canRun('cookies', 1400)) {
                            clickSafely(cookieBtn);
                            return;
                        }
                        if ((bodyText.indexOf('allow essential and optional cookies') !== -1 || bodyText.indexOf('allow all cookies') !== -1) && canRun('cookies', 1400)) {
                            if (clickButtonLabels(['allow all cookies', 'accept all', 'only allow essential cookies'], false)) return;
                        }

                        // 2. CAPTCHA Pause & Auto-Resume Check
                        var captchaHint = detectCaptcha(bodyText);
                        if (captchaHint) {
                            if (!window.__eliteForgetPausedForCaptcha) {
                                window.__eliteForgetPausedForCaptcha = true;
                                reportPhase('CAPTCHA — solve below');
                                try { EliteForgetBridge.onCaptchaDetected(captchaHint); } catch (e) {}
                            }
                            return;
                        } else if (window.__eliteForgetPausedForCaptcha) {
                            window.__eliteForgetPausedForCaptcha = false;
                            reportPhase('CAPTCHA solved — resuming...');
                            try { EliteForgetBridge.onCaptchaCleared(); } catch (e) {}
                        }

                        // 3. Rate limit / Disabled checkpoint check
                        if (
                            bodyText.indexOf('you\'re temporarily blocked') !== -1 ||
                            bodyText.indexOf('you have been temporarily blocked') !== -1 ||
                            bodyText.indexOf('we limit how often') !== -1 ||
                            bodyText.indexOf('you can\'t use this feature right now') !== -1 ||
                            bodyText.indexOf('too many attempts') !== -1
                        ) {
                            window.__eliteForgetTerminalReported = true;
                            reportPhase('FB Limit / Temporarily blocked');
                            try { EliteForgetBridge.onRateLimit('Facebook rate limited — try later or change IP'); } catch (e) {}
                            return;
                        }
                        if (
                            bodyText.indexOf('your account has been disabled') !== -1 ||
                            bodyText.indexOf('we suspended your account') !== -1 ||
                            bodyText.indexOf('upload a photo of your id') !== -1
                        ) {
                            window.__eliteForgetTerminalReported = true;
                            reportPhase('Account disabled / checkpoint — skipped');
                            try { EliteForgetBridge.onAccountNotFound('Account disabled or checkpoint — moving next'); } catch (e) {}
                            return;
                        }

                        // 4. Code entry screen (/recover/code/) — SMS code has been dispatched!
                        var codeInput = findVisible([
                            'input[name="n"]',
                            'input[name="code"]',
                            'input[autocomplete="one-time-code"]',
                            'input[aria-label*="enter code" i]',
                            'input[placeholder*="enter code" i]'
                        ]);
                        if (codeInput && (codeInput.name === 'email' || codeInput.name === 'contactpoint')) {
                            codeInput = null;
                        }
                        var isCodePage = (
                            urlLower.indexOf('/recover/code') !== -1 ||
                            urlLower.indexOf('recover/code') !== -1 ||
                            bodyText.indexOf('enter security code') !== -1 ||
                            bodyText.indexOf('enter the 6-digit code') !== -1 ||
                            bodyText.indexOf('we sent your code') !== -1 ||
                            bodyText.indexOf('we sent a code to your phone') !== -1 ||
                            bodyText.indexOf('didn\'t get a code') !== -1
                        );
                        if ((codeInput || isCodePage) &&
                            bodyText.indexOf('how do you want to get the code') === -1 &&
                            bodyText.indexOf('send code via sms') === -1 &&
                            bodyText.indexOf('send code via whatsapp') === -1
                        ) {
                            if (!window.__eliteForgetCodeReached) {
                                window.__eliteForgetCodeReached = true;
                                window.__eliteForgetCodeAt = Date.now();
                                reportPhase('SMS Code sent — Waiting OTP...');
                                try { EliteForgetBridge.onCodeScreenReached(); } catch (e) {}
                            } else if (window.__eliteForgetCodeAt > 0 &&
                                !window.__eliteForgetResentOnce &&
                                (Date.now() - window.__eliteForgetCodeAt) > 45000 &&
                                canRun('resend_sms_code', 5000)
                            ) {
                                window.__eliteForgetResentOnce = true;
                                if (clickButtonLabels(['send code again', 'resend code', 'didn\'t get a code'], false)) {
                                    reportPhase('Re-requesting SMS OTP...');
                                }
                            }
                            return;
                        }

                        // 5. Delivery Method Selection (STRICT SMS ONLY — NEVER Call or WhatsApp)
                        var radios = Array.from(document.querySelectorAll('input[type="radio"], [role="radio"]'))
                            .filter(function(r) {
                                var lbl = r.closest ? r.closest('label') : null;
                                return isVisible(r) || (lbl && isVisible(lbl));
                            });

                        var hasDeliveryWords = (
                            bodyText.indexOf('how do you want to get the code') !== -1 ||
                            bodyText.indexOf('send code via') !== -1 ||
                            bodyText.indexOf('choose a way to') !== -1 ||
                            bodyText.indexOf('get a code to log in') !== -1 ||
                            radios.length > 0
                        );

                        if (radios.length > 0) {
                            var smsRadio = null;
                            var anyForbidden = false;
                            for (var ri = 0; ri < radios.length; ri++) {
                                var r = radios[ri];
                                var rTxt = getOptionRowText(r);
                                var rVal = (r.value || '').toLowerCase();
                                if (isSmsDeliveryOption(rTxt, rVal)) {
                                    smsRadio = r;
                                    break;
                                }
                                if (isForbiddenDeliveryOption(rTxt, rVal)) {
                                    anyForbidden = true;
                                }
                            }

                            if (smsRadio) {
                                var alreadySelected = !!smsRadio.checked || smsRadio.getAttribute('aria-checked') === 'true';
                                // Ensure no Call/WhatsApp radio remains checked
                                var forbiddenStillChecked = false;
                                for (var ci = 0; ci < radios.length; ci++) {
                                    var cr = radios[ci];
                                    if (cr !== smsRadio && (cr.checked || cr.getAttribute('aria-checked') === 'true')) {
                                        var cTxt = getOptionRowText(cr);
                                        var cVal = (cr.value || '').toLowerCase();
                                        if (isForbiddenDeliveryOption(cTxt, cVal)) {
                                            forbiddenStillChecked = true;
                                        }
                                    }
                                }

                                if (!alreadySelected || forbiddenStillChecked) {
                                    if (canRun('select_sms', 900)) {
                                        reportPhase('Selecting SMS delivery...');
                                        var clickTarget = (smsRadio.closest && smsRadio.closest('label')) || smsRadio;
                                        smsRadio.checked = true;
                                        clickSafely(clickTarget);
                                        if (clickTarget !== smsRadio) clickSafely(smsRadio);
                                        smsRadio.dispatchEvent(new Event('input', { bubbles: true }));
                                        smsRadio.dispatchEvent(new Event('change', { bubbles: true }));
                                        window.__eliteForgetSmsReadyAt = Date.now() + 450;
                                    }
                                    return;
                                }

                                // Double-check SMS is strictly selected before clicking Continue
                                var readyAt = window.__eliteForgetSmsReadyAt || 0;
                                if (Date.now() < readyAt) return;

                                if (canRun('send_sms_continue', 2200)) {
                                    reportPhase('Requesting Forget SMS OTP...');
                                    window.__eliteForgetSmsClicked = true;
                                    try { EliteForgetBridge.onSmsRequested(); } catch (e) {}
                                    var contBtn = findVisible([
                                        'button[name="reset_action"]',
                                        'input[name="reset_action"]',
                                        'form[action*="recover"] button[type="submit"]',
                                        'form[action*="recover"] input[type="submit"]',
                                        'button[type="submit"]',
                                        'input[type="submit"]'
                                    ]);
                                    if (contBtn) {
                                        clickSafely(contBtn);
                                    } else {
                                        clickButtonLabels(['continue', 'send code', 'next'], false);
                                    }
                                }
                                return;
                            } else {
                                // Radios exist, none is SMS!
                                // Check if "Try another way" exists before concluding SMS is unavailable
                                if (canRun('try_another_way', 1800) && clickButtonLabels(['try another way', 'choose another way'], false)) {
                                    reportPhase('Switching to Try another way...');
                                    return;
                                }
                                if (anyForbidden && canRun('no_sms_report', 2500)) {
                                    window.__eliteForgetTerminalReported = true;
                                    reportPhase('Only Call/WhatsApp offered — Skipped');
                                    try { EliteForgetBridge.onSmsUnavailable('Only Call/WhatsApp/Password offered — SMS option missing'); } catch (e) {}
                                }
                                return;
                            }
                        }

                        // 6. Card-style m.facebook.com option buttons without <input type="radio">
                        if (hasDeliveryWords && (bodyText.indexOf('send code via sms') !== -1 || bodyText.indexOf('text message (sms)') !== -1 || bodyText.indexOf('whatsapp') !== -1 || bodyText.indexOf('phone call') !== -1)) {
                            var clickables = document.querySelectorAll('button, [role="button"], a, div[tabindex="0"], label');
                            var smsOptionEl = null;
                            for (var k = 0; k < clickables.length; k++) {
                                var cel = clickables[k];
                                if (!isVisible(cel)) continue;
                                var cTxtLower = (cel.innerText || cel.getAttribute('aria-label') || '').replace(/\s+/g, ' ').trim().toLowerCase();
                                if (!cTxtLower || cTxtLower.length > 140) continue;
                                if (isSmsDeliveryOption(cTxtLower, '')) {
                                    smsOptionEl = cel;
                                    break;
                                }
                            }
                            if (smsOptionEl && canRun('select_sms_card', 1600)) {
                                reportPhase('Selecting SMS delivery...');
                                clickSafely(smsOptionEl);
                                window.__eliteForgetSmsClicked = true;
                                try { EliteForgetBridge.onSmsRequested(); } catch (e) {}
                                setTimeout(function() {
                                    clickButtonLabels(['continue', 'send code', 'next'], false);
                                }, 400);
                                return;
                            }
                        }

                        // 7. "Try another way" prompt (e.g. FB default app/password reset prompt)
                        if (!findVisible(['input[name="email"]', 'input[id="identify_email"]', 'input[name="contactpoint"]', 'input[name="pass"]', 'input[type="password"]'])) {
                            if (canRun('try_another_way_btn', 1800) && clickButtonLabels(['try another way', 'choose another way', 'use another way'], false)) {
                                reportPhase('Opening recovery options...');
                                return;
                            }
                        }

                        // 8. "This is my account" / Multiple accounts matched screen
                        if (bodyText.indexOf('these accounts matched') !== -1 || bodyText.indexOf('this is my account') !== -1 || bodyText.indexOf('select your account') !== -1) {
                            if (canRun('pick_account', 1800)) {
                                var pickClicked = clickButtonLabels(['this is my account', 'yes, continue', 'continue'], false);
                                if (!pickClicked) {
                                    var rowMatch = findVisible([
                                        'a[href*="recover/initiate"]',
                                        'form[action*="recover/initiate"] button',
                                        'form[action*="recover/initiate"] input[type="submit"]'
                                    ]);
                                    if (rowMatch) pickClicked = clickSafely(rowMatch);
                                }
                                if (pickClicked) {
                                    reportPhase('Selecting matched account...');
                                    return;
                                }
                            }
                        }

                        // 9. No search results / account not found
                        var notFoundCues = [
                            'no search results',
                            'your search did not return any results',
                            'couldn\'t find your account',
                            'couldn\'t find an account',
                            'no account matches',
                            'no account found',
                            'did not match any account',
                            'doesn\'t match any account'
                        ];
                        for (var nfi = 0; nfi < notFoundCues.length; nfi++) {
                            if (bodyText.indexOf(notFoundCues[nfi]) !== -1) {
                                if (!window.__eliteForgetRetriedNoPlus && window.__eliteForgetNoPlus && canRun('retry_no_plus', 1500)) {
                                    window.__eliteForgetRetriedNoPlus = true;
                                    var retryInp = findVisible([
                                        'input[name="email"]',
                                        'input[id="identify_email"]',
                                        'input[name="contactpoint"]',
                                        'input[type="tel"]',
                                        'input[type="text"]'
                                    ]);
                                    if (retryInp) {
                                        reportPhase('Retrying without +...');
                                        setNativeVal(retryInp, window.__eliteForgetNoPlus);
                                        var retryBtn = findVisible([
                                            'input[name="did_submit"]',
                                            'button[name="did_submit"]',
                                            'input[type="submit"]',
                                            'button[type="submit"]'
                                        ]);
                                        if (retryBtn) clickSafely(retryBtn); else clickButtonLabels(['search', 'find account', 'continue'], false);
                                        return;
                                    }
                                }
                                window.__eliteForgetTerminalReported = true;
                                reportPhase('Account not found on FB');
                                try { EliteForgetBridge.onAccountNotFound('No Facebook account found for this number'); } catch (e) {}
                                return;
                            }
                        }

                        // 9b. Redirected to Login screen guard (never fill phone into login email+password!)
                        var pwdField = findVisible(['input[name="pass"]', 'input[type="password"]']);
                        if (pwdField && bodyText.indexOf('new password') === -1 && bodyText.indexOf('create a new password') === -1) {
                            if (canRun('redirect_forgotten', 2000)) {
                                reportPhase('Opening Forgotten password...');
                                if (!clickButtonLabels(['forgotten password', 'forgot password'], false)) {
                                    location.href = 'https://mbasic.facebook.com/login/identify/?ctx=recover';
                                }
                            }
                            return;
                        }

                        // 10. Search Input Screen (/login/identify/)
                        var searchInput = findVisible([
                            'input[name="email"]',
                            'input[id="identify_email"]',
                            'input[name="contactpoint"]',
                            'input[aria-label*="mobile" i]',
                            'input[placeholder*="mobile" i]',
                            'input[placeholder*="phone" i]',
                            'input[aria-label*="email" i]',
                            'input[type="tel"]',
                            'input[type="text"]'
                        ]);
                        var targetPhone = window.__eliteForgetRetriedNoPlus
                            ? (window.__eliteForgetNoPlus || window.__eliteForgetFullNumber || '')
                            : (window.__eliteForgetFullNumber || window.__eliteForgetNoPlus || '');
                        if (searchInput && targetPhone) {
                            if (window.__eliteForgetSearched &&
                                window.__eliteForgetLastSearchAt > 0 &&
                                (Date.now() - window.__eliteForgetLastSearchAt) > 4500
                            ) {
                                window.__eliteForgetSearched = false;
                            }
                            if (!window.__eliteForgetSearched && canRun('search_identify', 1800)) {
                                reportPhase('Searching ' + targetPhone + '...');
                                try { searchInput.focus(); } catch (e) {}
                                setNativeVal(searchInput, targetPhone);
                                window.__eliteForgetSearched = true;
                                window.__eliteForgetLastSearchAt = Date.now();
                                setTimeout(function() {
                                    var searchBtn = findVisible([
                                        'input[name="did_submit"]',
                                        'button[name="did_submit"]',
                                        'button[value="Search" i]',
                                        'input[value="Search" i]',
                                        'button[type="submit"]',
                                        'input[type="submit"]'
                                    ]);
                                    if (searchBtn) {
                                        clickSafely(searchBtn);
                                    } else if (!clickButtonLabels(['search', 'find your account', 'find account', 'continue'], false)) {
                                        var formEl = searchInput.closest ? searchInput.closest('form') : searchInput.form;
                                        if (formEl) {
                                            try { formEl.submit(); } catch (e) {}
                                        }
                                    }
                                }, 240);
                            }
                            return;
                        }
                    } catch (e) {}
                };

                try {
                    var moTimer = null;
                    var mo = new MutationObserver(function() {
                        if (!window.__eliteForgetActive) return;
                        if (moTimer) return;
                        moTimer = setTimeout(function() {
                            moTimer = null;
                            if (window.__eliteRunForgetStep) window.__eliteRunForgetStep();
                        }, 140);
                    });
                    mo.observe(document.documentElement || document.body, {
                        childList: true,
                        subtree: true
                    });
                } catch (e) {}

                setInterval(function() {
                    if (window.__eliteForgetActive && window.__eliteRunForgetStep) {
                        window.__eliteRunForgetStep();
                    }
                }, 320);
            })();
        """.trimIndent()
    }
}
