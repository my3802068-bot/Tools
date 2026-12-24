package com.example

import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.view.ViewGroup
import android.webkit.ValueCallback
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AutoRunPhase
import com.example.data.AutoRunState
import com.example.data.NumberOutcomeStatus
import com.example.data.SettingsTab
import com.example.service.MusicPlayerService
import com.example.ui.AutoToolsViewModel
import com.example.ui.ToastBanner
import com.example.ui.components.AccountTabsBar
import com.example.ui.components.AutoCreateScripts
import com.example.ui.components.AutoRunControlBar
import com.example.ui.components.AutoToolsTopBar
import com.example.ui.components.BrowserTabCallbacks
import com.example.ui.components.DeveloperSplashOverlay
import com.example.ui.components.FacebookAppHelper
import com.example.ui.components.HomeQuickActionsStrip
import com.example.ui.components.LiveNumbersOtpStrip
import com.example.ui.components.MultiAccountBrowserManager
import com.example.ui.components.MusicPlayerSheet
import com.example.ui.components.SettingsOverlay
import com.example.ui.theme.BodyFontFamily
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoseAlert
import com.example.ui.theme.RoseSoft
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SoftGray
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme(darkTheme = true, dynamicColor = false) {
                EliteAutoToolsApp()
            }
        }
    }
}

@Composable
private fun EliteAutoToolsApp(vm: AutoToolsViewModel = viewModel()) {
    val context = LocalContext.current

    val proxyConfig by vm.proxyConfig.collectAsStateWithLifecycle()
    val trackedNumbers by vm.trackedNumbers.collectAsStateWithLifecycle()
    val historySummary by vm.historySummary.collectAsStateWithLifecycle()
    val adminHandle by vm.adminHandle.collectAsStateWithLifecycle()
    val darkMode by vm.darkMode.collectAsStateWithLifecycle()
    val desktopMode by vm.desktopMode.collectAsStateWithLifecycle()
    val facebookMode by vm.facebookMode.collectAsStateWithLifecycle()
    val accountTabs by vm.accountTabs.collectAsStateWithLifecycle()
    val activeTabId by vm.activeTabId.collectAsStateWithLifecycle()
    val isApiKeyConfigured by vm.isApiKeyConfigured.collectAsStateWithLifecycle()
    val apiNotice by vm.apiNotice.collectAsStateWithLifecycle()
    val isVerifyingNumbers by vm.isVerifyingNumbers.collectAsStateWithLifecycle()
    val isSyncingNumbers by vm.isSyncingNumbers.collectAsStateWithLifecycle()
    val isPollingNow by vm.isPollingNow.collectAsStateWithLifecycle()
    val panelPreviewNumbers by vm.panelPreviewNumbers.collectAsStateWithLifecycle()
    val panelPreviewTotal by vm.panelPreviewTotal.collectAsStateWithLifecycle()
    val targetAccountCount by vm.targetAccountCount.collectAsStateWithLifecycle()
    val defaultPassword by vm.defaultPassword.collectAsStateWithLifecycle()
    val autoRunState by vm.autoRunState.collectAsStateWithLifecycle()
    val musicState by MusicPlayerService.state.collectAsStateWithLifecycle()

    val coroutineScope = rememberCoroutineScope()
    var autoRunJob by remember { mutableStateOf<Job?>(null) }
    var skipCurrentFlag by remember { mutableStateOf(false) }

    var showSplash by remember { mutableStateOf(true) }
    var showSettings by remember { mutableStateOf(false) }
    var settingsTab by remember { mutableStateOf(SettingsTab.PROXY) }
    var showMusicSheet by remember { mutableStateOf(false) }
    var activeToast by remember { mutableStateOf<ToastBanner?>(null) }

    var pendingFileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val cb = pendingFileCallback
        pendingFileCallback = null
        if (uri != null) {
            cb?.onReceiveValue(arrayOf(uri))
        } else {
            cb?.onReceiveValue(null)
        }
    }

    val browserManager = remember(context) {
        MultiAccountBrowserManager(
            context = context,
            callbacks = BrowserTabCallbacks(
                onUrlChanged = { tabId, url, canGoBack ->
                    vm.onTabUrlChanged(tabId, url, canGoBack)
                },
                onProgressChanged = { tabId, progress ->
                    vm.onTabProgressChanged(tabId, progress)
                },
                onErrorChanged = { tabId, err ->
                    vm.onTabErrorChanged(tabId, err)
                },
                onFileChooser = { callback ->
                    pendingFileCallback?.onReceiveValue(null)
                    pendingFileCallback = callback
                    runCatching {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }.onFailure {
                        pendingFileCallback = null
                        callback.onReceiveValue(null)
                    }.isSuccess
                },
                getProxyConfig = { vm.proxyConfig.value },
                getDarkMode = { vm.darkMode.value },
                getDesktopMode = { vm.desktopMode.value }
            )
        )
    }

    DisposableEffect(browserManager) {
        onDispose {
            pendingFileCallback?.onReceiveValue(null)
            pendingFileCallback = null
            browserManager.releaseAll()
        }
    }

    // Play welcome audio during splash safely
    DisposableEffect(showSplash) {
        val player = if (showSplash) {
            runCatching {
                MediaPlayer.create(context, R.raw.welcome_voice)?.apply {
                    isLooping = false
                    start()
                }
            }.getOrNull()
        } else null
        onDispose {
            runCatching {
                player?.stop()
                player?.release()
            }
        }
    }

    LaunchedEffect(vm) {
        vm.toastEvent.collect { banner ->
            activeToast = banner
            delay(2800L)
            if (activeToast?.id == banner.id) {
                activeToast = null
            }
        }
    }

    val activeTab = remember(accountTabs, activeTabId) {
        accountTabs.firstOrNull { it.tabId == activeTabId } ?: accountTabs.firstOrNull()
    }

    // Keep WebView in sync with dark & desktop toggles
    LaunchedEffect(darkMode) {
        browserManager.updateDarkMode(darkMode)
    }
    LaunchedEffect(desktopMode) {
        browserManager.updateDesktopMode(desktopMode)
    }

    // Navigate back inside the active WebView when on Home
    BackHandler(enabled = !showSplash && !showSettings && !showMusicSheet) {
        if (activeTab != null) {
            browserManager.goBackTab(activeTab.tabId)
        }
    }

    fun copyAndNotify(text: String, label: String) {
        if (browserManager.copyPlainText(text, label)) {
            vm.emitToast("$label copied")
        } else {
            vm.emitToast("Nothing to copy for $label", isError = true)
        }
    }

    fun openSettingsOn(tab: SettingsTab) {
        settingsTab = tab
        showSettings = true
    }

    suspend fun evalJsSuspend(tabId: String, script: String): String =
        suspendCancellableCoroutine { cont ->
            browserManager.evaluateJs(tabId, script) { result ->
                if (cont.isActive) cont.resume(result)
            }
        }

    fun stopAutoCreateFlow(reason: String = "Stopped by user") {
        autoRunJob?.cancel()
        autoRunJob = null
        skipCurrentFlag = false
        vm.stopAutoRun(reason)
    }

    fun startAutoCreateFlow() {
        val pass = vm.defaultPassword.value.trim()
        if (pass.length < 6) {
            vm.emitToast("Set a password (min 6 chars) first", isError = true)
            return
        }
        val target = vm.targetAccountCount.value.coerceIn(1, 500)
        val queue = vm.getVerifiedQueueForRun(target)
        if (queue.isEmpty()) {
            vm.emitToast("Add & verify numbers in Settings → Numbers first", isError = true)
            return
        }
        if (queue.size < target) {
            vm.emitToast("Running ${queue.size}/$target available verified numbers")
        }

        autoRunJob?.cancel()
        skipCurrentFlag = false
        val regUrl = if (vm.facebookMode.value == "Facebook Reg") {
            "https://limited.facebook.com/reg/"
        } else {
            "https://m.facebook.com/reg/"
        }

        autoRunJob = coroutineScope.launch {
            var completed = 0
            var otpHits = 0

            for ((idx, numDigits) in queue.withIndex()) {
                if (!isActive) break
                skipCurrentFlag = false

                val tabId = if (idx == 0) {
                    val cur = vm.activeTabId.value
                    browserManager.getOrCreateWebView(cur, regUrl)
                    cur
                } else {
                    val nextTab = vm.addAccountTab(numDigits)
                    browserManager.getOrCreateWebView(nextTab.tabId, regUrl)
                    nextTab.tabId
                }

                vm.updateAutoRunState {
                    AutoRunState(
                        isRunning = true,
                        phase = AutoRunPhase.OPENING_FORM,
                        currentIndex = idx + 1,
                        targetCount = queue.size,
                        activeNumberDigits = numDigits,
                        activeTabId = tabId,
                        resendAttempt = 0,
                        maxResends = 5,
                        completedAccounts = completed,
                        otpHits = otpHits,
                        statusText = "Opening signup form..."
                    )
                }

                browserManager.loadUrlOnTab(tabId, regUrl)
                delay(3200L)

                val profile = AutoCreateScripts.generateProfile(numDigits, pass)
                var reachedOtpScreen = false
                var otpAlreadyArrived = false

                // Step 1: Fill registration form & advance to confirmation screen
                for (step in 1..20) {
                    if (!isActive || skipCurrentFlag) break

                    val matchedItem = vm.trackedNumbers.value.firstOrNull {
                        it.numberDigits == numDigits && it.canShowOtp
                    }
                    if (matchedItem != null) {
                        evalJsSuspend(tabId, AutoCreateScripts.buildFillOtpScript(matchedItem.otpCode))
                        vm.markNumberOutcome(numDigits, NumberOutcomeStatus.OK)
                        otpHits++
                        otpAlreadyArrived = true
                        vm.updateAutoRunState {
                            it.copy(
                                phase = AutoRunPhase.OTP_RECEIVED,
                                otpHits = otpHits,
                                statusText = "OTP ${matchedItem.otpCode} received!"
                            )
                        }
                        break
                    }

                    vm.updateAutoRunState {
                        it.copy(
                            phase = AutoRunPhase.FILLING_FORM,
                            statusText = "Filling account form (step $step)..."
                        )
                    }
                    val res = evalJsSuspend(tabId, AutoCreateScripts.buildStepFillAndAdvanceScript(profile))
                    when {
                        res.startsWith("OTP_SCREEN") -> {
                            reachedOtpScreen = true
                            break
                        }
                        res.startsWith("CHECKPOINT") -> {
                            vm.updateAutoRunState {
                                it.copy(
                                    phase = AutoRunPhase.WAITING_OTP_SCREEN,
                                    statusText = "CAPTCHA / check screen • Complete or Skip"
                                )
                            }
                            delay(4000L)
                        }
                        else -> delay(2600L)
                    }
                }

                // Step 2: Auto-resend SMS code 5 times on confirmation screen
                if (reachedOtpScreen && !otpAlreadyArrived && isActive && !skipCurrentFlag) {
                    var resendCount = 0
                    var subTries = 0
                    while (resendCount < 5 && subTries < 20 && isActive && !skipCurrentFlag) {
                        subTries++
                        val matchedItem = vm.trackedNumbers.value.firstOrNull {
                            it.numberDigits == numDigits && it.canShowOtp
                        }
                        if (matchedItem != null) {
                            evalJsSuspend(tabId, AutoCreateScripts.buildFillOtpScript(matchedItem.otpCode))
                            vm.markNumberOutcome(numDigits, NumberOutcomeStatus.OK)
                            otpHits++
                            vm.updateAutoRunState {
                                it.copy(
                                    phase = AutoRunPhase.OTP_RECEIVED,
                                    otpHits = otpHits,
                                    statusText = "OTP ${matchedItem.otpCode} received!"
                                )
                            }
                            break
                        }

                        vm.updateAutoRunState {
                            it.copy(
                                phase = AutoRunPhase.RESENDING_CODE,
                                resendAttempt = resendCount,
                                statusText = "Resending SMS code (${resendCount + 1}/5)..."
                            )
                        }

                        val rRes = evalJsSuspend(tabId, AutoCreateScripts.buildSmsResendScript())
                        if (rRes.startsWith("RESENT")) {
                            resendCount++
                            vm.updateAutoRunState {
                                it.copy(
                                    resendAttempt = resendCount,
                                    statusText = "Resend $resendCount/5 sent • Waiting..."
                                )
                            }
                            // Wait cooldown while polling for OTP arrival
                            for (tick in 0 until 16) {
                                if (!isActive || skipCurrentFlag) break
                                val otpNow = vm.trackedNumbers.value.firstOrNull {
                                    it.numberDigits == numDigits && it.canShowOtp
                                }
                                if (otpNow != null) break
                                if (tick == 4 || tick == 10) {
                                    vm.pollMessagesNow(manual = false)
                                }
                                delay(1000L)
                            }
                        } else if (rRes.startsWith("MENU_OPENED")) {
                            delay(1500L)
                        } else {
                            delay(2500L)
                        }
                    }
                }

                completed++
                vm.updateAutoRunState {
                    it.copy(
                        completedAccounts = completed,
                        otpHits = otpHits
                    )
                }
                if (idx < queue.lastIndex && isActive) {
                    delay(1200L)
                }
            }

            if (isActive) {
                vm.updateAutoRunState {
                    it.copy(
                        isRunning = false,
                        phase = AutoRunPhase.COMPLETED,
                        completedAccounts = completed,
                        otpHits = otpHits,
                        statusText = "Done • $completed/${queue.size} accounts • $otpHits OTP"
                    )
                }
                vm.emitToast("Finished $completed/${queue.size} accounts • $otpHits OTP")
            }
            autoRunJob = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBg)
    ) {
        // Main Home Workspace
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            AutoToolsTopBar(
                tabCount = accountTabs.size,
                musicPlaying = musicState.isPlaying,
                facebookMode = facebookMode,
                onClearData = {
                    activeTab?.let { tab ->
                        browserManager.clearTabData(
                            tab.tabId,
                            browserManager.urlForFacebookMode(facebookMode)
                        )
                        vm.emitToast("Cleared ${tab.label} data")
                    }
                },
                onOpenMusic = { showMusicSheet = true },
                onOpenSettings = { openSettingsOn(SettingsTab.PROXY) },
                onSelectFacebookMode = { mode ->
                    vm.setFacebookMode(mode)
                    activeTab?.let { browserManager.loadModeOnTab(it.tabId, mode) }
                    vm.emitToast("Mode: $mode")
                }
            )

            AccountTabsBar(
                tabs = accountTabs,
                activeTabId = activeTabId,
                onSelectTab = { id -> vm.selectAccountTab(id) },
                onAddTab = {
                    val created = vm.addAccountTab()
                    browserManager.getOrCreateWebView(
                        created.tabId,
                        browserManager.urlForFacebookMode(facebookMode)
                    )
                },
                onCloseTab = { tabId ->
                    if (vm.closeAccountTab(tabId)) {
                        browserManager.destroyTab(tabId)
                        vm.emitToast("Closed account tab")
                    }
                }
            )

            AutoRunControlBar(
                targetCount = targetAccountCount,
                defaultPassword = defaultPassword,
                runState = autoRunState,
                onSetTargetCount = { vm.setTargetAccountCount(it) },
                onSetPassword = { vm.setDefaultPassword(it) },
                onStart = { startAutoCreateFlow() },
                onStop = { stopAutoCreateFlow() },
                onSkipCurrent = { skipCurrentFlag = true }
            )

            HomeQuickActionsStrip(
                darkMode = darkMode,
                desktopMode = desktopMode,
                onToggleDark = { vm.setDarkMode(!darkMode) },
                onToggleDesktop = { vm.setDesktopMode(!desktopMode) },
                onCopyUid = {
                    val uid = activeTab?.let { browserManager.getUidForTab(it.tabId) }.orEmpty()
                    if (uid.isNotBlank()) copyAndNotify(uid, "UID $uid")
                    else vm.emitToast("No logged-in UID (c_user) found on this tab", isError = true)
                },
                onCopyCookies = {
                    val cookies = activeTab?.let { browserManager.getCookiesForTab(it.tabId) }.orEmpty()
                    if (cookies.isNotBlank()) copyAndNotify(cookies, "Cookies")
                    else vm.emitToast("No cookies found on this tab", isError = true)
                },
                onReload = {
                    activeTab?.let { browserManager.reloadTab(it.tabId) }
                }
            )

            LiveNumbersOtpStrip(
                trackedNumbers = trackedNumbers,
                isPolling = isPollingNow,
                onRefreshOtp = { vm.pollMessagesNow(manual = true) },
                onCopyText = { text, label -> copyAndNotify(text, label) }
            )

            // Active Isolated Browser Viewport
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(MidnightBg)
            ) {
                if (activeTab != null) {
                    val currentUrl = browserManager.urlForFacebookMode(facebookMode)
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            FrameLayout(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            }
                        },
                        update = { container ->
                            val targetView = browserManager.getOrCreateWebView(
                                activeTab.tabId,
                                activeTab.currentUrl.ifBlank { currentUrl }
                            )
                            if (container.childCount != 1 || container.getChildAt(0) !== targetView) {
                                container.removeAllViews()
                                (targetView.parent as? ViewGroup)?.removeView(targetView)
                                container.addView(
                                    targetView,
                                    FrameLayout.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                )
                            }
                        }
                    )

                    if (activeTab.loadingProgress in 1..99) {
                        LinearProgressIndicator(
                            progress = { activeTab.loadingProgress / 100f },
                            color = ElectricBlueBright,
                            trackColor = ObsidianSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.5.dp)
                                .align(Alignment.TopCenter)
                        )
                    }

                    val errMsg = activeTab.pageError
                    if (!errMsg.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MidnightBg.copy(alpha = 0.94f))
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = SlateCard,
                                border = BorderStroke(1.dp, RoseAlert.copy(alpha = 0.6f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(22.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.WifiOff,
                                        contentDescription = "Page Error",
                                        tint = RoseSoft,
                                        modifier = Modifier.size(34.dp)
                                    )
                                    Text(
                                        text = "Could not load page",
                                        color = PureWhite,
                                        fontFamily = DisplayFontFamily,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = errMsg,
                                        color = SoftGray,
                                        fontFamily = BodyFontFamily,
                                        fontSize = 12.sp,
                                        textAlign = TextAlign.Center
                                    )
                                    Button(
                                        onClick = { browserManager.reloadTab(activeTab.tabId) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = ElectricBlue,
                                            contentColor = PureWhite
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("webview_retry_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Retry",
                                            fontFamily = DisplayFontFamily,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Settings Full-Screen Overlay (Proxy / Numbers / History / Admin)
        AnimatedVisibility(
            visible = showSettings,
            enter = slideInVertically { it / 6 } + fadeIn(),
            exit = slideOutVertically { it / 6 } + fadeOut()
        ) {
            SettingsOverlay(
                selectedTab = settingsTab,
                onSelectTab = { settingsTab = it },
                onDismiss = { showSettings = false },
                proxyConfig = proxyConfig,
                onSaveAndApplyProxy = { vm.saveAndApplyProxy(it) },
                onToggleProxyEnabled = { vm.toggleProxyEnabled(it) },
                onClearProxy = { vm.clearProxy() },
                trackedNumbers = trackedNumbers,
                historySummary = historySummary,
                isApiKeyConfigured = isApiKeyConfigured,
                apiNotice = apiNotice,
                isVerifyingNumbers = isVerifyingNumbers,
                isSyncingNumbers = isSyncingNumbers,
                isPollingNow = isPollingNow,
                panelPreviewNumbers = panelPreviewNumbers,
                panelPreviewTotal = panelPreviewTotal,
                onAddAndVerifyNumbers = { raw, src -> vm.addAndVerifyNumbers(raw, src) },
                onReverifyNumber = { digits -> vm.reverifyNumber(digits) },
                onSyncPanelNumbers = { s, c -> vm.syncNumbersFromPanel(s, c) },
                onAddVerifiedPanelNumber = { pn -> vm.addVerifiedPanelNumber(pn) },
                onPollMessagesNow = { vm.pollMessagesNow(manual = true) },
                onMarkOutcome = { d, outcome -> vm.markNumberOutcome(d, outcome) },
                onRemoveNumber = { d -> vm.removeNumber(d) },
                onClearAllNumbers = { vm.clearAllNumbers() },
                onCopyText = { text, label -> copyAndNotify(text, label) },
                adminHandle = adminHandle,
                onUpdateAdminHandle = { vm.setAdminHandle(it) },
                onOpenAdminTelegram = { handle ->
                    val prefill = "Assalamu Alaikum Admin, please send me virtual number(s) for SN Tools."
                    FacebookAppHelper.openTelegramProfile(context, handle, prefill)
                }
            )
        }

        // Background Music Sheet
        if (showMusicSheet) {
            MusicPlayerSheet(
                musicState = musicState,
                onPlayTrack = { idx -> MusicPlayerService.playTrack(context, idx) },
                onTogglePlayPause = { MusicPlayerService.togglePlayPause(context) },
                onNextTrack = { MusicPlayerService.nextTrack(context) },
                onToggleLoopSingle = { MusicPlayerService.toggleLoopSingle(context) },
                onStopMusic = { MusicPlayerService.stopMusic(context) },
                onDismiss = { showMusicSheet = false }
            )
        }

        // Animated Capsule Toast
        AnimatedVisibility(
            visible = activeToast != null && !showSplash,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut() + slideOutVertically { -it / 2 },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 58.dp, start = 20.dp, end = 20.dp)
        ) {
            val toast = activeToast
            if (toast != null) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = SlateCard,
                    border = BorderStroke(
                        1.dp,
                        if (toast.isError) RoseAlert else EmeraldSuccess
                    ),
                    shadowElevation = 10.dp
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (toast.isError) Icons.Default.ErrorOutline else Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = if (toast.isError) RoseSoft else EmeraldBright,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = toast.message,
                            color = PureWhite,
                            fontFamily = BodyFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2
                        )
                    }
                }
            }
        }

        // Developer Splash Overlay
        if (showSplash) {
            DeveloperSplashOverlay(
                onOpenTelegramProfile = {
                    FacebookAppHelper.openTelegramProfile(context, adminHandle)
                },
                onFinished = { showSplash = false }
            )
        }
    }
}
