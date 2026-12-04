package com.example

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import java.util.Locale
import android.view.View
import android.view.ViewGroup
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ArzenNumberData
import com.example.data.ArzenSmsApi
import com.example.data.Cloud2009Api
import com.example.data.DEV_TELEGRAM_HANDLE
import com.example.data.LocalEliteStore
import com.example.data.SmsLyticApi
import com.example.data.VirtualIdentity
import com.example.service.MusicPlayerService
import com.example.service.OtpWatchService
import com.example.ui.EliteViewModel
import com.example.ui.components.AutoCreateSetupSheet
import com.example.ui.components.DeveloperSplashOverlay
import com.example.ui.components.EliteBottomControls
import com.example.ui.components.EliteTopBar
import com.example.ui.components.FacebookAppHelper
import com.example.ui.components.FacebookPaneView
import com.example.ui.components.FacebookRangesSheet
import com.example.ui.components.HomeConsolesPanel
import com.example.ui.components.LiveConsoleSheet
import com.example.ui.components.LoginModeTopBar
import com.example.ui.components.MultiAccountManager
import com.example.ui.components.MusicPlayerSheet
import com.example.ui.components.NumberOtpHistorySheet
import com.example.ui.components.SyncWebView
import com.example.ui.theme.BodyFontFamily
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.ElectricBlueSoft
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SoftGray
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var notificationOtpState = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        extractNotificationOtp(intent)
        ensureWebViewCacheDirs()
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme(darkTheme = true) {
                EliteRootApp(
                    notificationOtp = notificationOtpState.value,
                    onNotificationOtpHandled = { notificationOtpState.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractNotificationOtp(intent)
    }

    private fun extractNotificationOtp(intent: Intent?) {
        val otp = intent?.getStringExtra(OtpWatchService.EXTRA_COPY_OTP)?.trim().orEmpty()
        if (otp.isNotBlank()) {
            notificationOtpState.value = otp
            intent?.removeExtra(OtpWatchService.EXTRA_COPY_OTP)
        }
    }

    private fun ensureWebViewCacheDirs() {
        try {
            val baseCache = java.io.File(cacheDir, "WebView/Default/HTTP Cache/Code Cache")
            java.io.File(baseCache, "js").mkdirs()
            java.io.File(baseCache, "wasm").mkdirs()
        } catch (_: Throwable) {
        }
    }
}

@Composable
fun EliteRootApp(
    notificationOtp: String? = null,
    onNotificationOtpHandled: () -> Unit = {}
) {
    val context = LocalContext.current
    var showIntroSplash by rememberSaveable { mutableStateOf(true) }
    var showWelcomeMsg by rememberSaveable { mutableStateOf(false) }

    // Parent failsafe: guarantee splash always dismisses even if animation recomposes
    LaunchedEffect(showIntroSplash) {
        if (showIntroSplash) {
            delay(5400L)
            showIntroSplash = false
        } else {
            showWelcomeMsg = true
            delay(1400L)
            showWelcomeMsg = false
        }
    }

    val eliteViewModel: EliteViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                EliteViewModel(
                    localStore = LocalEliteStore(app),
                    arzenApi = ArzenSmsApi(),
                    smsLyticApi = SmsLyticApi(),
                    cloud2009Api = Cloud2009Api(),
                    appContext = app
                )
            }
        }
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBg)
    ) {
        EliteWorkspace(
            eliteViewModel = eliteViewModel,
            notificationOtp = notificationOtp,
            onNotificationOtpHandled = onNotificationOtpHandled
        )

        // Dynamic Welcome message banner
        AnimatedVisibility(
            visible = showWelcomeMsg && !showIntroSplash,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.65f)),
                shadowElevation = 8.dp
            ) {
                Text(
                    text = "Welcome to E lite",
                    color = EmeraldBright,
                    fontFamily = DisplayFontFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }

        // 5-Second Welcome Overlay: @shakib_Ahmed_007 & clickable "Developed by Shakib"
        if (showIntroSplash) {
            DeveloperSplashOverlay(
                onOpenTelegramProfile = {
                    FacebookAppHelper.openTelegramProfile(context, DEV_TELEGRAM_HANDLE)
                },
                onFinished = {
                    showIntroSplash = false
                }
            )
        }
    }
}

@Composable
fun EliteWorkspace(
    eliteViewModel: EliteViewModel,
    notificationOtp: String? = null,
    onNotificationOtpHandled: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showRangesSheet by remember { mutableStateOf(false) }
    var showConsoleSheet by remember { mutableStateOf(false) }
    var showAutoSetupSheet by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showMusicSheet by remember { mutableStateOf(false) }
    var isLoginMode by rememberSaveable { mutableStateOf(false) }
    var showFbBrowser by rememberSaveable { mutableStateOf(false) }
    var lastBackPressMs by remember { mutableLongStateOf(0L) }

    val rangesState by eliteViewModel.rangesState.collectAsStateWithLifecycle()
    val smsLyticRangesState by eliteViewModel.smsLyticRangesState.collectAsStateWithLifecycle()
    val cloud2009RangesState by eliteViewModel.cloud2009RangesState.collectAsStateWithLifecycle()
    val consoleState by eliteViewModel.consoleState.collectAsStateWithLifecycle()
    val smsLyticConsoleState by eliteViewModel.smsLyticConsoleState.collectAsStateWithLifecycle()
    val cloud2009ConsoleState by eliteViewModel.cloud2009ConsoleState.collectAsStateWithLifecycle()
    val historyState by eliteViewModel.historyState.collectAsStateWithLifecycle()
    val selectedPanel by eliteViewModel.selectedPanel.collectAsStateWithLifecycle()
    val autoCreateOnRangeSelect by eliteViewModel.autoCreateOnRangeSelect.collectAsStateWithLifecycle()
    val freshCheckEnabled by eliteViewModel.freshNumberCheckEnabled.collectAsStateWithLifecycle()
    val batchAccountCount by eliteViewModel.batchAccountCount.collectAsStateWithLifecycle()
    val accountSlots by eliteViewModel.accountSlots.collectAsStateWithLifecycle()
    val createdAccounts by eliteViewModel.createdAccounts.collectAsStateWithLifecycle()
    val consoleLogs by eliteViewModel.consoleLogs.collectAsStateWithLifecycle()
    val autoCreateSession by eliteViewModel.autoCreateState.collectAsStateWithLifecycle()
    val customPassword by eliteViewModel.customPassword.collectAsStateWithLifecycle()
    val autoVirtualNameEnabled by eliteViewModel.autoVirtualNameEnabled.collectAsStateWithLifecycle()
    val virtualIdentity by eliteViewModel.virtualIdentity.collectAsStateWithLifecycle()
    val musicState by MusicPlayerService.state.collectAsStateWithLifecycle()
    val watchedNumbers by OtpWatchService.watchedNumbers.collectAsStateWithLifecycle()

    // File chooser for photo/file uploads inside Facebook WebViews
    var fileUploadCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    val fileChooserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val intentData = result.data
            val uris: Array<Uri>? = when {
                intentData?.data != null -> arrayOf(intentData.data!!)
                intentData?.clipData != null -> {
                    val count = intentData.clipData!!.itemCount
                    Array(count) { i -> intentData.clipData!!.getItemAt(i).uri }
                }
                else -> null
            }
            fileUploadCallback?.onReceiveValue(uris)
        } else {
            fileUploadCallback?.onReceiveValue(null)
        }
        fileUploadCallback = null
    }

    val manager = remember {
        MultiAccountManager(context) { callback, params ->
            fileUploadCallback?.onReceiveValue(null)
            fileUploadCallback = callback
            try {
                val intent = params?.createIntent() ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                    type = "*/*"
                    addCategory(Intent.CATEGORY_OPENABLE)
                }
                fileChooserLauncher.launch(intent)
                true
            } catch (_: Exception) {
                fileUploadCallback = null
                false
            }
        }
    }

    // Welcome voice greeting on first app entry
    LaunchedEffect(Unit) {
        runCatching {
            var tts: TextToSpeech? = null
            tts = TextToSpeech(context) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts?.language = Locale.US
                    tts?.speak("Welcome to E lite. Ready for high speed account creation.", TextToSpeech.QUEUE_FLUSH, null, "elite_welcome")
                }
            }
        }
    }

    // Keep MultiAccountManager pane count synchronized with selected batch count (1..5)
    LaunchedEffect(batchAccountCount) {
        if (manager.accountCount != batchAccountCount) {
            manager.updateAccountCount(batchAccountCount, enableAutoSync = false)
        }
    }

    LaunchedEffect(showFbBrowser, isLoginMode) {
        manager.setBrowserVisibility(showFbBrowser && !isLoginMode)
    }

    val onSlotSessionReadyCallback: (Int, ArzenNumberData, VirtualIdentity, String, Boolean, Boolean) -> Unit =
        remember(manager) {
            { slotIdx, number, identity, password, runAutomation, checkFreshFirst ->
                if (slotIdx >= manager.accountCount) {
                    manager.updateAccountCount(slotIdx + 1, enableAutoSync = false)
                }
                manager.startFacebookAutoCreateForPane(
                    paneIndex = slotIdx,
                    fullNumber = number.fullNumber,
                    noPlusNumber = number.noPlusNumber,
                    firstName = identity.firstName,
                    lastName = identity.lastName,
                    password = password,
                    birthDay = identity.birthDay,
                    birthMonth = identity.birthMonth,
                    birthYear = identity.birthYear,
                    gender = identity.gender,
                    runAutomation = runAutomation,
                    checkFreshFirst = checkFreshFirst
                )
                if (slotIdx == 0) {
                    coroutineScope.launch {
                        val msg = when {
                            checkFreshFirst -> "Checking fresh status for ${number.fullNumber}..."
                            runAutomation -> "Auto Create ON: ${identity.fullName} • ${number.fullNumber}"
                            else -> "Auto Create OFF (Manual): ${number.fullNumber} ready"
                        }
                        snackbarHostState.showSnackbar(msg)
                    }
                }
            }
        }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    var askedNotificationOnce by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(autoCreateSession.isPollingOtp, accountSlots.size, musicState.isActive) {
        val pollingAny = autoCreateSession.isPollingOtp || accountSlots.any { it.isPollingOtp } || musicState.isActive
        if (pollingAny &&
            !askedNotificationOnce &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        ) {
            askedNotificationOnce = true
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val onSlotOtpReceivedCallback: (Int, String, String, ArzenNumberData) -> Unit =
        remember(manager, eliteViewModel) {
            { slotIdx, otp, _, number ->
                manager.injectOtpIntoPane(slotIdx, otp, copyToClipboardAlso = true, fillIntoPage = false)
                eliteViewModel.markAutoCopyOtpDone(otp)
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Slot #${slotIdx + 1} (${number.fullNumber}) OTP $otp auto-copied!")
                }
            }
        }

    // Keep global ViewModel OTP callback registered even for background events
    LaunchedEffect(eliteViewModel, onSlotOtpReceivedCallback) {
        eliteViewModel.setSlotOtpCallback(onSlotOtpReceivedCallback)
    }

    // Auto-copy OTP received while app was backgrounded/exited and keep background WebViews alive during creation
    val isCreationActiveNow by rememberUpdatedState(autoCreateSession.isActive || accountSlots.isNotEmpty())
    DisposableEffect(lifecycleOwner, manager, eliteViewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    manager.resumeAllBackgroundWebViews()
                    eliteViewModel.syncPersistedStateFromDisk()
                    val pending = eliteViewModel.consumePendingAutoCopyOtp()
                    if (pending != null) {
                        val (pendingOtp, pendingNum) = pending
                        manager.copyPlainText("Facebook OTP", pendingOtp)
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("OTP $pendingOtp auto-copied for $pendingNum")
                        }
                    }
                }
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    if (isCreationActiveNow) {
                        manager.resumeAllBackgroundWebViews()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(notificationOtp) {
        val otpFromNotif = notificationOtp?.trim().orEmpty()
        if (otpFromNotif.isNotBlank()) {
            manager.copyPlainText("Facebook OTP", otpFromNotif)
            eliteViewModel.markAutoCopyOtpDone(otpFromNotif)
            onNotificationOtpHandled()
            snackbarHostState.showSnackbar("OTP $otpFromNotif copied!")
        }
    }

    // Timeout failsafe for Fresh Number Check across active slots so login/identify captcha never stalls
    LaunchedEffect(accountSlots.map { "${it.slotIndex}:${it.isCheckingFresh}:${it.number?.noPlusNumber}" }) {
        val checkingSlots = accountSlots.filter { it.isCheckingFresh && it.number != null }
        if (checkingSlots.isNotEmpty()) {
            delay(11000L)
            checkingSlots.forEach { slot ->
                eliteViewModel.onFreshCheckTimedOut(slot.slotIndex)
                manager.proceedToSignupAfterFreshCheck(slot.slotIndex)
            }
        }
    }

    // Auto-swap number when Facebook reports existing account; handle fresh verify, OTP screen, and live phase updates
    DisposableEffect(manager, eliteViewModel) {
        manager.onFacebookNumberAlreadyUsed = { paneIdx, reason ->
            eliteViewModel.swapToFreshNumber(
                reason = reason,
                isAutoDetectedDuplicate = true,
                slotIndex = paneIdx,
                onSlotSessionReady = onSlotSessionReadyCallback,
                onSlotOtpReceived = onSlotOtpReceivedCallback
            )
        }
        manager.onNumberFreshVerified = { paneIdx ->
            eliteViewModel.onNumberFreshVerified(paneIdx)
            manager.proceedToSignupAfterFreshCheck(paneIdx)
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Slot #${paneIdx + 1} fresh! Auto-creating in background...")
            }
        }
        manager.onOtpScreenReached = { paneIdx ->
            eliteViewModel.onOtpScreenReached(paneIdx)
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Slot #${paneIdx + 1} OTP screen reached • Waiting SMS")
            }
        }
        manager.onRateLimitRecovered = { msg ->
            eliteViewModel.reportSlotError(manager.lastActivePane, "Facebook Limit / Issue", msg)
            coroutineScope.launch {
                snackbarHostState.showSnackbar(msg)
            }
        }
        manager.onAutoCreatePhaseChanged = { paneIdx, phase ->
            eliteViewModel.updateSlotPhase(paneIdx, phase)
        }
        eliteViewModel.onAutoStoppedAfterCreation = { createdCount, reason ->
            manager.stopAutoCreateAutomationOnly()
            coroutineScope.launch {
                snackbarHostState.showSnackbar(reason)
            }
        }
        onDispose {
            manager.onFacebookNumberAlreadyUsed = null
            manager.onNumberFreshVerified = null
            manager.onOtpScreenReached = null
            manager.onRateLimitRecovered = null
            manager.onAutoCreatePhaseChanged = null
            eliteViewModel.onAutoStoppedAfterCreation = null
        }
    }

    // Preserve active WebViews across 1..5 layout changes
    val paneContents = remember(manager) {
        List(5) { index ->
            movableContentOf<Int, Boolean> { totalPanes, compactWidth ->
                FacebookPaneView(
                    paneIndex = index,
                    totalPanes = totalPanes,
                    isCompactWidth = compactWidth,
                    isMultiSyncEnabled = manager.isAutoMode,
                    isLastActive = manager.lastActivePane == index,
                    manager = manager,
                    onPaneTouched = { touchedIdx ->
                        manager.lastActivePane = touchedIdx
                    }
                )
            }
        }
    }

    BackHandler(enabled = true) {
        when {
            showMusicSheet -> showMusicSheet = false
            showRangesSheet -> showRangesSheet = false
            showConsoleSheet -> showConsoleSheet = false
            showAutoSetupSheet -> showAutoSetupSheet = false
            showHistorySheet -> showHistorySheet = false
            isLoginMode -> {
                if (!manager.goBackLoginWebView()) {
                    isLoginMode = false
                }
            }
            showFbBrowser -> {
                if (!manager.handleSystemBack()) {
                    showFbBrowser = false
                }
            }
            else -> {
                val now = System.currentTimeMillis()
                if (now - lastBackPressMs < 2000L) {
                    (context as? Activity)?.moveTaskToBack(true)
                } else {
                    lastBackPressMs = now
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("Press back again to minimize E lite")
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBg)
    ) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .background(MidnightBg)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
            contentWindowInsets = WindowInsets(0.dp),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = MidnightBg
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                // ==========================================================
                // HOME WORKSPACE (Always kept mounted so 1-5 accounts run live)
                // ==========================================================
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(if (isLoginMode) 0f else 1f)
                ) {
                    EliteTopBar(
                        accountCount = manager.accountCount,
                        isAutoMode = manager.isAutoMode,
                        isTwoXSpeed = manager.isTwoXSpeed,
                        facebookMode = manager.facebookMode,
                        activeRangeLabel = eliteViewModel.activeSelectedRange()?.let { "${it.flagEmoji} ${it.range}" },
                        isMusicActive = musicState.isActive,
                        isMusicPlaying = musicState.isPlaying,
                        onClearAllData = {
                            manager.clearAllData {
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("All Facebook data & cookies cleared!")
                                }
                            }
                        },
                        onOpenMusicSheet = {
                            showMusicSheet = true
                        },
                        onOpenLogin = {
                            isLoginMode = true
                        },
                        onSelectFacebookMode = { mode ->
                            manager.setFacebookMode(mode)
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("Facebook mode set to $mode")
                            }
                        },
                        onOpenAutoSetup = {
                            showAutoSetupSheet = true
                        },
                        onOpenRangesSheet = {
                            when (selectedPanel) {
                                1 -> eliteViewModel.loadSmsLyticRanges()
                                2 -> eliteViewModel.loadCloud2009Ranges()
                                else -> eliteViewModel.loadFacebookRanges()
                            }
                            showRangesSheet = true
                        },
                        onOpenLiveConsole = {
                            showConsoleSheet = true
                        },
                        onOpenHistory = {
                            eliteViewModel.refreshNumberOtpHistory()
                            showHistorySheet = true
                        },
                        onSelectAccountCount = { count ->
                            eliteViewModel.setBatchAccountCount(count)
                            manager.updateAccountCount(count, enableAutoSync = false)
                            coroutineScope.launch {
                                val msg = if (count == 1) {
                                    "1 Account mode active"
                                } else {
                                    "$count Multi-Account slots active"
                                }
                                snackbarHostState.showSnackbar(msg)
                            }
                        },
                        onSetAutoMode = { enabled ->
                            manager.updateAutoMode(enabled)
                            coroutineScope.launch {
                                val msg = if (enabled) {
                                    "Sync ON: Actions mirror across panes"
                                } else {
                                    "Sync OFF: Independent panes"
                                }
                                snackbarHostState.showSnackbar(msg)
                            }
                        },
                        onReloadAll = {
                            manager.reloadAll()
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("Reloading Facebook...")
                            }
                        }
                    )

                    // Home Control Deck: Dark, 2x Speed, Tir ("Options": Pass Set, Count 1-5, Range Select), Start & Stop
                    EliteBottomControls(
                        isDarkMode = manager.isDarkMode,
                        isDesktopMode = manager.isDesktopMode,
                        isTwoXSpeed = manager.isTwoXSpeed,
                        isRunningSession = autoCreateSession.isActive,
                        customPasswordPreview = customPassword,
                        autoVirtualNameEnabled = autoVirtualNameEnabled,
                        selectedRange = eliteViewModel.activeSelectedRange(),
                        activePaneNumber = manager.lastActivePane + 1,
                        totalPanes = manager.accountCount,
                        batchAccountCount = batchAccountCount,
                        onSelectBatchCount = { count ->
                            eliteViewModel.setBatchAccountCount(count)
                            manager.updateAccountCount(count, enableAutoSync = false)
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("Account Create Count set to ${count}x")
                            }
                        },
                        onToggleDarkMode = { enabled ->
                            manager.updateDarkMode(enabled)
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(
                                    if (enabled) "Dark Mode ON" else "Dark Mode OFF"
                                )
                            }
                        },
                        onToggleDesktopMode = { enabled ->
                            manager.updateDesktopMode(enabled)
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(
                                    if (enabled) "Desktop Site ON" else "Desktop Site OFF"
                                )
                            }
                        },
                        onCopyUid = {
                            manager.copyActiveAccountUid { _, msg ->
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(msg)
                                }
                            }
                        },
                        onCopyCookies = {
                            manager.copyActiveAccountCookies { _, msg ->
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(msg)
                                }
                            }
                        },
                        onToggleTwoXSpeed = { enabled ->
                            manager.updateTwoXSpeed(enabled)
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(
                                    if (enabled) "2× Speed Mode ON" else "2× Speed Mode OFF"
                                )
                            }
                        },
                        onOpenAutoSetup = {
                            showAutoSetupSheet = true
                        },
                        onOpenRangesSheet = {
                            when (selectedPanel) {
                                1 -> eliteViewModel.loadSmsLyticRanges()
                                2 -> eliteViewModel.loadCloud2009Ranges()
                                else -> eliteViewModel.loadFacebookRanges()
                            }
                            showRangesSheet = true
                        },
                        onStartAutoCreate = {
                            eliteViewModel.startAutoCreate(
                                onResumeExisting = {
                                    manager.resumeFacebookAutoCreate()
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar("Started • Creating account...")
                                    }
                                },
                                onSlotSessionReady = onSlotSessionReadyCallback,
                                onSlotOtpReceived = onSlotOtpReceivedCallback,
                                onFallbackError = { errMsg ->
                                    eliteViewModel.reportSlotError(0, "Cannot Start", errMsg)
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(errMsg)
                                    }
                                    showRangesSheet = true
                                }
                            )
                        },
                        onStopAutoCreate = {
                            eliteViewModel.cancelActiveNumber()
                            manager.clearAutoCreateTargets()
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("Stopped creation • Created accounts still receive OTPs")
                            }
                        }
                    )

                    // Home Main Viewport: Dedicated strictly to Console 1 (Accounts) + Console 2 (Auto Create).
                    // Multi-Account WebViews (1..5) stay mounted underneath so automation runs live and can be opened via "FB View".
                    val count = manager.accountCount.coerceIn(1, 5)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(MidnightBg)
                    ) {
                        // Layer 0 (Invisible by default during background account creation; opened via FB View only)
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MidnightBg)
                                .alpha(if (showFbBrowser) 1f else 0f)
                                .zIndex(if (showFbBrowser) 5f else 0f)
                        ) {
                            if (showFbBrowser) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(ObsidianSurface)
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        onClick = { showFbBrowser = false },
                                        shape = RoundedCornerShape(9.dp),
                                        color = SlateElevated,
                                        border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.6f)),
                                        modifier = Modifier
                                            .height(34.dp)
                                            .testTag("fb_browser_back_button")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                contentDescription = "Back to Consoles",
                                                tint = ElectricBlueSoft,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Consoles",
                                                color = PureWhite,
                                                fontFamily = BodyFontFamily,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        (0 until count).forEach { idx ->
                                            val selected = manager.lastActivePane == idx
                                            val slotOtp = accountSlots.firstOrNull { it.slotIndex == idx }?.otpCode.orEmpty()
                                            Surface(
                                                onClick = {
                                                    manager.lastActivePane = idx
                                                    manager.ensureActivePaneLoaded(idx)
                                                },
                                                shape = RoundedCornerShape(9.dp),
                                                color = if (selected) ElectricBlue.copy(alpha = 0.25f) else SlateCard,
                                                border = BorderStroke(
                                                    1.dp,
                                                    when {
                                                        slotOtp.isNotBlank() -> EmeraldSuccess
                                                        selected -> ElectricBlueBright
                                                        else -> HairlineBorder
                                                    }
                                                ),
                                                modifier = Modifier.height(32.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 9.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = if (slotOtp.isNotBlank()) "FB #${idx + 1} • $slotOtp" else "FB #${idx + 1}",
                                                        color = if (slotOtp.isNotBlank()) EmeraldBright else if (selected) PureWhite else SoftGray,
                                                        fontFamily = MonoFontFamily,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    IconButton(
                                        onClick = { manager.reloadAll() },
                                        modifier = Modifier
                                            .size(34.dp)
                                            .testTag("fb_browser_reload_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = "Reload Facebook",
                                            tint = ElectricBlueSoft,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            val splitTwo = showFbBrowser && count == 2
                            val activeIdx = manager.lastActivePane.coerceIn(0, count - 1)
                            BoxWithConstraints(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .then(if (splitTwo) Modifier.padding(4.dp) else Modifier)
                            ) {
                                val splitPaneHeight = ((maxHeight - 4.dp) / 2f).coerceAtLeast(120.dp)
                                (0 until count).forEach { idx ->
                                    val paneBoxModifier = if (splitTwo) {
                                        Modifier
                                            .fillMaxWidth()
                                            .height(splitPaneHeight)
                                            .align(if (idx == 0) Alignment.TopCenter else Alignment.BottomCenter)
                                    } else {
                                        Modifier
                                            .fillMaxSize()
                                            .zIndex(if (idx == activeIdx) 1f else 0f)
                                    }
                                    Box(modifier = paneBoxModifier) {
                                        paneContents[idx](if (splitTwo) 2 else 1, false)
                                    }
                                }
                            }
                        }

                        // Layer 1 (Default Home Screen): Console 1 (Numbers Creating / Failed / Errors) + Console 2 (Created Accounts: Name, Num Copy, Pass, OTP)
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .zIndex(1f)
                                .background(MidnightBg)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = {}
                                )
                        ) {
                            HomeConsolesPanel(
                                accountSlots = accountSlots,
                                createdAccounts = createdAccounts,
                                consoleLogs = consoleLogs,
                                autoCreateSession = autoCreateSession,
                                selectedRange = eliteViewModel.activeSelectedRange(),
                                watchedNumbers = watchedNumbers,
                                batchAccountCount = batchAccountCount,
                                activePaneIndex = manager.lastActivePane,
                                onSelectPane = { idx ->
                                    manager.lastActivePane = idx
                                },
                                onOpenFbPane = { idx ->
                                    manager.lastActivePane = idx
                                    manager.ensureActivePaneLoaded(idx)
                                    showFbBrowser = true
                                },
                                onCopyText = { label, value ->
                                    manager.copyPlainText(label, value)
                                    coroutineScope.launch {
                                        val msg = if (label == "Number" || label == "Password") {
                                            "$label copied to clipboard!"
                                        } else {
                                            "$label copied: $value"
                                        }
                                        snackbarHostState.showSnackbar(msg)
                                    }
                                },
                                onCopyAndPasteOtp = { slotIdx, otp ->
                                    manager.lastActivePane = slotIdx
                                    manager.injectOtpIntoPane(slotIdx, otp, copyToClipboardAlso = true, fillIntoPage = true)
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar("Slot #${slotIdx + 1} OTP $otp copied & pasted!")
                                    }
                                },
                                onSwapSlotNumber = { slotIdx ->
                                    eliteViewModel.swapToFreshNumber(
                                        reason = "Manual swap",
                                        isAutoDetectedDuplicate = false,
                                        slotIndex = slotIdx,
                                        onSlotSessionReady = onSlotSessionReadyCallback,
                                        onSlotOtpReceived = onSlotOtpReceivedCallback
                                    )
                                },
                                onCheckFreshSlot = { slotIdx ->
                                    eliteViewModel.beginManualFreshCheck(slotIdx)
                                    manager.triggerFreshNumberCheckOnCurrentTarget(slotIdx)
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar("Checking Slot #${slotIdx + 1} • Swaps if used, creates if fresh...")
                                    }
                                },
                                onClearConsoleLogs = {
                                    eliteViewModel.clearConsoleLogs()
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar("Console 1 logs cleared")
                                    }
                                },
                                onClearCreateConsole2 = {
                                    eliteViewModel.clearCreatedAccountsConsole()
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar("Created Accounts Console 2 cleared")
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }

                // ==========================================================
                // LOGIN MODE OVERLAY (Opened from "Login" beside Clear Data)
                // Top bar has UID Copy & Cookies Copy + Facebook Login WebView
                // ==========================================================
                if (isLoginMode) {
                    LoginModeOverlay(
                        manager = manager,
                        onBackToHome = { isLoginMode = false },
                        onShowMessage = { msg ->
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(msg)
                            }
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(10f)
                    )
                }
            }
        }

        // Auto Create Setup Sheet (Custom Password + Auto Virtual Name + Fresh Number Check + Range Picker)
        if (showAutoSetupSheet) {
            AutoCreateSetupSheet(
                customPassword = customPassword,
                autoVirtualNameEnabled = autoVirtualNameEnabled,
                freshCheckEnabled = freshCheckEnabled,
                virtualIdentity = virtualIdentity,
                selectedRange = eliteViewModel.activeSelectedRange(),
                onSavePassword = { pwd ->
                    eliteViewModel.updateCustomPassword(pwd)
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("Custom password saved!")
                    }
                },
                onToggleAutoVirtualName = { enabled ->
                    eliteViewModel.setAutoVirtualNameEnabled(enabled)
                },
                onToggleFreshCheck = { enabled ->
                    eliteViewModel.setFreshNumberCheckEnabled(enabled)
                },
                onRegenerateVirtualName = {
                    eliteViewModel.regenerateVirtualIdentity()
                },
                onUpdateManualName = { first, last ->
                    eliteViewModel.setManualVirtualName(first, last)
                },
                onOpenRangePicker = {
                    showAutoSetupSheet = false
                    when (selectedPanel) {
                        1 -> eliteViewModel.loadSmsLyticRanges()
                        2 -> eliteViewModel.loadCloud2009Ranges()
                        else -> eliteViewModel.loadFacebookRanges()
                    }
                    showRangesSheet = true
                },
                onStartAutoCreate = {
                    showAutoSetupSheet = false
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("Setup saved! Tap Start to create accounts")
                    }
                },
                onDismiss = { showAutoSetupSheet = false }
            )
        }

        // 3-Dot -> Facebook Ranges Sheet (Select range only; waits for explicit Start button tap)
        if (showRangesSheet) {
            FacebookRangesSheet(
                state = rangesState,
                smsLyticState = smsLyticRangesState,
                cloud2009State = cloud2009RangesState,
                activePanel = selectedPanel,
                autoCreateEnabled = autoCreateOnRangeSelect,
                freshCheckEnabled = freshCheckEnabled,
                onToggleAutoCreateEnabled = { enabled ->
                    eliteViewModel.setAutoCreateOnRangeSelect(enabled)
                },
                onToggleFreshCheck = { enabled ->
                    eliteViewModel.setFreshNumberCheckEnabled(enabled)
                },
                onSelectPanel = { panelIdx ->
                    eliteViewModel.selectPanel(panelIdx)
                },
                onRefreshArzen = { eliteViewModel.loadFacebookRanges() },
                onRefreshSmsLytic = { eliteViewModel.loadSmsLyticRanges() },
                onRefreshCloud2009 = { eliteViewModel.loadCloud2009Ranges() },
                onSelectArzenRange = { rangeItem ->
                    showRangesSheet = false
                    eliteViewModel.selectFacebookRange(0, rangeItem)
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("Range selected: ${rangeItem.flagEmoji} ${rangeItem.range} • Tap Start to create")
                    }
                },
                onSelectSmsLyticRange = { rangeItem ->
                    showRangesSheet = false
                    eliteViewModel.selectFacebookRange(1, rangeItem)
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("Range selected: ${rangeItem.flagEmoji} ${rangeItem.range} • Tap Start to create")
                    }
                },
                onSelectCloud2009Range = { rangeItem ->
                    showRangesSheet = false
                    eliteViewModel.selectFacebookRange(2, rangeItem)
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("Range selected: ${rangeItem.flagEmoji} ${rangeItem.range} • Tap Start to create")
                    }
                },
                onDismiss = { showRangesSheet = false }
            )
        }

        // 3-Dot -> Live Console (Facebook SMS Feed)
        if (showConsoleSheet) {
            LiveConsoleSheet(
                state = consoleState,
                smsLyticState = smsLyticConsoleState,
                cloud2009State = cloud2009ConsoleState,
                activePanel = selectedPanel,
                onSelectPanel = { panelIdx ->
                    eliteViewModel.selectPanel(panelIdx)
                },
                onStartArzenPolling = { eliteViewModel.startConsolePolling() },
                onStopArzenPolling = { eliteViewModel.stopConsolePolling() },
                onRefreshArzenNow = { eliteViewModel.refreshConsoleOnce() },
                onStartSmsLyticPolling = { eliteViewModel.startSmsLyticConsolePolling() },
                onStopSmsLyticPolling = { eliteViewModel.stopSmsLyticConsolePolling() },
                onRefreshSmsLyticNow = { eliteViewModel.refreshSmsLyticConsoleOnce() },
                onStartCloud2009Polling = { eliteViewModel.startCloud2009ConsolePolling() },
                onStopCloud2009Polling = { eliteViewModel.stopCloud2009ConsolePolling() },
                onRefreshCloud2009Now = { eliteViewModel.refreshCloud2009ConsoleOnce() },
                onUseRangeFromHit = { hit ->
                    showConsoleSheet = false
                    val rangeObj = com.example.data.FacebookRangeItem(
                        range = hit.range,
                        prefix = hit.range.replace("X", "", ignoreCase = true),
                        country = hit.country,
                        dial = hit.dialCode,
                        count = maxOf(hit.hitCount, 1),
                        lastAt = hit.ts,
                        bulk = false,
                        isHot = true,
                        flagEmoji = hit.flagEmoji
                    )
                    eliteViewModel.selectFacebookRange(hit.sourcePanel, rangeObj)
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("Range selected: ${rangeObj.flagEmoji} ${rangeObj.range} • Tap Start to create")
                    }
                },
                onDismiss = { showConsoleSheet = false }
            )
        }

        // Music Player Sheet (Beside Clear Data — keeps playing in background until turned OFF)
        if (showMusicSheet) {
            MusicPlayerSheet(
                musicState = musicState,
                onPlayTrack = { trackIdx ->
                    MusicPlayerService.playTrack(context, trackIdx)
                },
                onTogglePlayPause = {
                    MusicPlayerService.togglePlayPause(context)
                },
                onNextTrack = {
                    MusicPlayerService.nextTrack(context)
                },
                onToggleLoopSingle = {
                    MusicPlayerService.toggleLoopSingle(context)
                },
                onStopMusic = {
                    MusicPlayerService.stopMusic(context)
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("Music turned OFF")
                    }
                },
                onDismiss = { showMusicSheet = false }
            )
        }

        // 3-Dot -> Number & OTP History (Passwords hidden)
        if (showHistorySheet) {
            NumberOtpHistorySheet(
                history = historyState.entries,
                isLoading = historyState.isLoading,
                onRefreshHistory = { eliteViewModel.refreshNumberOtpHistory() },
                onClearHistory = { eliteViewModel.clearLocalNumberHistory() },
                onCopyNumber = { num ->
                    manager.copyPlainText("Phone Number", num)
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("Copied number: $num")
                    }
                },
                onCopyOtp = { otp ->
                    manager.injectOtpIntoFacebook(otp, copyToClipboardAlso = true, fillIntoPage = true)
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("OTP $otp copied & pasted!")
                    }
                },
                onDismiss = { showHistorySheet = false }
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun LoginModeOverlay(
    manager: MultiAccountManager,
    onBackToHome: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    DisposableEffect(Unit) {
        onDispose {
            manager.unregisterLoginWebView()
        }
    }

    val progress = manager.loginLoadingProgress
    val errorText = manager.loginError
    val isLoading = progress in 1..99

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MidnightBg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        LoginModeTopBar(
            onBackToHome = onBackToHome,
            onCopyUid = {
                manager.copyLoginUid { _, msg -> onShowMessage(msg) }
            },
            onCopyCookies = {
                manager.copyLoginCookies { _, msg -> onShowMessage(msg) }
            },
            onClearLogin = {
                manager.clearLoginSessionData {
                    onShowMessage("Login session & cookies cleared!")
                }
            },
            onReloadLogin = {
                manager.reloadLoginWebView()
            }
        )

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(
                factory = { ctx ->
                    SyncWebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
                        manager.configureLoginWebView(this)

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                super.onProgressChanged(view, newProgress)
                                manager.loginLoadingProgress = newProgress
                            }

                            override fun onJsAlert(
                                view: WebView?,
                                url: String?,
                                message: String?,
                                result: JsResult?
                            ): Boolean {
                                result?.confirm()
                                return true
                            }

                            override fun onJsConfirm(
                                view: WebView?,
                                url: String?,
                                message: String?,
                                result: JsResult?
                            ): Boolean {
                                result?.confirm()
                                return true
                            }

                            override fun onJsPrompt(
                                view: WebView?,
                                url: String?,
                                message: String?,
                                defaultValue: String?,
                                result: JsPromptResult?
                            ): Boolean {
                                result?.cancel()
                                return true
                            }

                            override fun onCreateWindow(
                                view: WebView?,
                                isDialog: Boolean,
                                isUserGesture: Boolean,
                                resultMsg: android.os.Message?
                            ): Boolean = false

                            override fun onShowFileChooser(
                                webView: WebView?,
                                filePathCallback: ValueCallback<Array<Uri>>?,
                                fileChooserParams: FileChooserParams?
                            ): Boolean {
                                return manager.onFileChooserRequested(filePathCallback, fileChooserParams)
                            }
                        }

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val urlStr = request?.url?.toString() ?: return false
                                if (urlStr.startsWith("http://") || urlStr.startsWith("https://")) {
                                    return false
                                }
                                if (urlStr.startsWith("fb://") || urlStr.startsWith("fb-messenger://")) {
                                    val resolved = manager.resolveLoginFacebookUrl(urlStr)
                                    if (!resolved.isNullOrBlank()) {
                                        view?.loadUrl(resolved)
                                    }
                                    return true
                                }
                                return true
                            }

                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                super.onPageStarted(view, url, favicon)
                                manager.loginError = null
                                manager.loginLoadingProgress = 10
                                manager.refreshLoginBackState()
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                manager.loginLoadingProgress = 100
                                manager.refreshLoginBackState()
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                super.onReceivedError(view, request, error)
                                val code = error?.errorCode ?: 0
                                val desc = error?.description?.toString().orEmpty()
                                if (code == ERROR_UNKNOWN || desc.contains("ERR_ABORTED", ignoreCase = true)) {
                                    return
                                }
                                if (request?.isForMainFrame == true) {
                                    manager.loginError = desc.ifBlank { "Unable to connect to Facebook Login" }
                                }
                            }

                            override fun onRenderProcessGone(
                                view: WebView?,
                                detail: RenderProcessGoneDetail?
                            ): Boolean {
                                manager.loginError = null
                                runCatching {
                                    view?.loadUrl("https://m.facebook.com/login/")
                                }
                                return true
                            }
                        }

                        loadUrl("https://m.facebook.com/login/")
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("facebook_login_webview")
            )

            androidx.compose.animation.AnimatedVisibility(
                visible = isLoading,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp),
                    color = ElectricBlueBright,
                    trackColor = ElectricBlue.copy(alpha = 0.2f)
                )
            }

            if (errorText != null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ObsidianSurface)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.WifiOff,
                        contentDescription = "Connection Error",
                        tint = SoftGray,
                        modifier = Modifier.size(36.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Connection failed",
                        color = PureWhite,
                        fontFamily = DisplayFontFamily,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = errorText,
                        color = SoftGray,
                        fontFamily = BodyFontFamily,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = { manager.reloadLoginWebView() },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            "Retry",
                            color = PureWhite,
                            fontFamily = BodyFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}
