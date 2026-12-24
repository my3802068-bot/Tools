package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccountTabInfo
import com.example.data.AutoRunPhase
import com.example.data.AutoRunState
import com.example.data.AutoToolsStore
import com.example.data.CountryFlagHelper
import com.example.data.HistorySummary
import com.example.data.NexorApiException
import com.example.data.NexorIprnApi
import com.example.data.NexorPanelNumber
import com.example.data.NumberNormalizer
import com.example.data.NumberOutcomeStatus
import com.example.data.NumberValidationStatus
import com.example.data.NumberVerificationResult
import com.example.data.ProxyConfigState
import com.example.data.ProxyRuntimeManager
import com.example.data.TrackedNumberItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class ToastBanner(
    val id: Long = System.nanoTime(),
    val message: String,
    val isError: Boolean = false
)

class AutoToolsViewModel(application: Application) : AndroidViewModel(application) {
    private val store = AutoToolsStore.getInstance(application)
    private val nexorApi = NexorIprnApi()

    val proxyConfig: StateFlow<ProxyConfigState> = store.proxyConfig
    val trackedNumbers: StateFlow<List<TrackedNumberItem>> = store.trackedNumbers
    val adminHandle: StateFlow<String> = store.adminHandle
    val darkMode: StateFlow<Boolean> = store.darkMode
    val desktopMode: StateFlow<Boolean> = store.desktopMode
    val facebookMode: StateFlow<String> = store.facebookMode
    val targetAccountCount: StateFlow<Int> = store.targetAccountCount
    val defaultPassword: StateFlow<String> = store.defaultPassword

    private val _autoRunState = MutableStateFlow(AutoRunState())
    val autoRunState: StateFlow<AutoRunState> = _autoRunState.asStateFlow()

    val historySummary: StateFlow<HistorySummary> = trackedNumbers
        .map { list ->
            HistorySummary(
                totalUsed = list.size,
                codeReceived = list.count { it.hasOtpReceived },
                issueCount = list.count {
                    it.outcomeStatus == NumberOutcomeStatus.ISSUE ||
                        it.validationStatus == NumberValidationStatus.INVALID
                },
                okCount = list.count {
                    it.outcomeStatus == NumberOutcomeStatus.OK &&
                        it.validationStatus != NumberValidationStatus.INVALID
                },
                invalidCount = list.count { it.validationStatus == NumberValidationStatus.INVALID }
            )
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, HistorySummary())

    private val _isApiKeyConfigured = MutableStateFlow(nexorApi.isApiKeyConfigured())
    val isApiKeyConfigured: StateFlow<Boolean> = _isApiKeyConfigured.asStateFlow()

    private val _apiNotice = MutableStateFlow<String?>(
        if (!nexorApi.isApiKeyConfigured()) {
            "Add NEXOR_API_KEY in the Secrets panel in AI Studio"
        } else null
    )
    val apiNotice: StateFlow<String?> = _apiNotice.asStateFlow()

    private val _isVerifyingNumbers = MutableStateFlow(false)
    val isVerifyingNumbers: StateFlow<Boolean> = _isVerifyingNumbers.asStateFlow()

    private val _isSyncingNumbers = MutableStateFlow(false)
    val isSyncingNumbers: StateFlow<Boolean> = _isSyncingNumbers.asStateFlow()

    private val _isPollingNow = MutableStateFlow(false)
    val isPollingNow: StateFlow<Boolean> = _isPollingNow.asStateFlow()

    private val _panelPreviewNumbers = MutableStateFlow<List<NexorPanelNumber>>(emptyList())
    val panelPreviewNumbers: StateFlow<List<NexorPanelNumber>> = _panelPreviewNumbers.asStateFlow()

    private val _panelPreviewTotal = MutableStateFlow(0)
    val panelPreviewTotal: StateFlow<Int> = _panelPreviewTotal.asStateFlow()

    private val _lastPollTimeMs = MutableStateFlow(0L)
    val lastPollTimeMs: StateFlow<Long> = _lastPollTimeMs.asStateFlow()

    private val _accountTabs = MutableStateFlow(buildInitialTabs())
    val accountTabs: StateFlow<List<AccountTabInfo>> = _accountTabs.asStateFlow()

    private val _activeTabId = MutableStateFlow(_accountTabs.value.firstOrNull()?.tabId ?: "acc_1")
    val activeTabId: StateFlow<String> = _activeTabId.asStateFlow()

    private val _toastEvent = MutableSharedFlow<ToastBanner>(extraBufferCapacity = 16)
    val toastEvent: SharedFlow<ToastBanner> = _toastEvent.asSharedFlow()

    @Volatile
    private var stopPollingForAuth = false

    @Volatile
    private var nextTabCounter = computeNextTabCounter(_accountTabs.value)

    init {
        // Restore WebView proxy override on startup if enabled
        val savedProxy = store.proxyConfig.value
        if (savedProxy.enabled && savedProxy.isConfigured) {
            ProxyRuntimeManager.applyToWebView(savedProxy) { applied, statusMsg ->
                val updated = savedProxy.copy(
                    enabled = if (applied) true else savedProxy.enabled,
                    statusMessage = statusMsg
                )
                store.saveProxyConfig(updated)
            }
        }
        startLiveOtpPolling()
    }

    private fun buildInitialTabs(): List<AccountTabInfo> {
        val defaultUrl = urlForMode(store.facebookMode.value)
        val ids = store.accountTabIds.value.ifEmpty { listOf("acc_1") }
        return ids.mapIndexed { idx, id ->
            AccountTabInfo(
                tabId = id,
                indexNumber = idx + 1,
                label = "Account #${idx + 1}",
                currentUrl = defaultUrl
            )
        }
    }

    private fun computeNextTabCounter(tabs: List<AccountTabInfo>): Int {
        val maxIdNum = tabs.mapNotNull { tab ->
            tab.tabId.substringAfter("acc_", "").toIntOrNull()
        }.maxOrNull() ?: tabs.size
        return maxIdNum + 1
    }

    private fun urlForMode(mode: String): String = when (mode) {
        "Facebook Reg" -> "https://limited.facebook.com/reg/"
        "Facebook Basic" -> "https://mbasic.facebook.com/"
        "Facebook Desktop" -> "https://www.facebook.com/"
        else -> "https://m.facebook.com/"
    }

    fun emitToast(message: String, isError: Boolean = false) {
        _toastEvent.tryEmit(ToastBanner(message = message, isError = isError))
    }

    // ---- Proxy Controls ----
    fun saveAndApplyProxy(config: ProxyConfigState) {
        val trimmedHost = config.host.trim()
        val trimmedPort = config.port.trim()
        val next = config.copy(
            host = trimmedHost,
            port = trimmedPort,
            username = config.username.trim()
        )
        if (next.enabled && !next.isConfigured) {
            emitToast("Enter valid host and port (1–65535)", isError = true)
            store.saveProxyConfig(next.copy(enabled = false, statusMessage = "Invalid host or port"))
            return
        }
        ProxyRuntimeManager.applyToWebView(next) { applied, statusMsg ->
            val saved = next.copy(
                enabled = if (next.enabled && applied) true else if (!next.enabled) false else false,
                statusMessage = statusMsg
            )
            store.saveProxyConfig(saved)
            emitToast(statusMsg, isError = !applied && next.enabled)
        }
    }

    fun toggleProxyEnabled(enabled: Boolean) {
        val current = proxyConfig.value
        if (enabled && !current.isConfigured) {
            emitToast("Set proxy host & port first", isError = true)
            return
        }
        saveAndApplyProxy(current.copy(enabled = enabled))
    }

    fun clearProxy() {
        val cleared = ProxyConfigState(
            enabled = false,
            statusMessage = "Proxy OFF • Direct connection"
        )
        ProxyRuntimeManager.applyToWebView(cleared) { _, statusMsg ->
            store.saveProxyConfig(cleared.copy(statusMessage = statusMsg))
            emitToast("Proxy cleared")
        }
    }

    // ---- Account Tabs (Unlimited) ----
    fun addAccountTab(linkNumberDigits: String = ""): AccountTabInfo {
        val tabId = "acc_${nextTabCounter++}"
        val nextIndex = _accountTabs.value.size + 1
        val newTab = AccountTabInfo(
            tabId = tabId,
            indexNumber = nextIndex,
            label = "Account #$nextIndex",
            linkedNumberDigits = NumberNormalizer.digitsOnly(linkNumberDigits),
            currentUrl = urlForMode(facebookMode.value)
        )
        val updated = _accountTabs.value + newTab
        _accountTabs.value = updated
        _activeTabId.value = tabId
        store.saveAccountTabIds(updated.map { it.tabId })
        emitToast("Opened Account #$nextIndex")
        return newTab
    }

    fun selectAccountTab(tabId: String) {
        if (_accountTabs.value.any { it.tabId == tabId }) {
            _activeTabId.value = tabId
        }
    }

    fun closeAccountTab(tabId: String): Boolean {
        val current = _accountTabs.value
        if (current.size <= 1) {
            emitToast("Keep at least 1 account tab open")
            return false
        }
        val filtered = current.filterNot { it.tabId == tabId }.mapIndexed { idx, tab ->
            tab.copy(indexNumber = idx + 1, label = "Account #${idx + 1}")
        }
        _accountTabs.value = filtered
        if (_activeTabId.value == tabId) {
            _activeTabId.value = filtered.last().tabId
        }
        store.saveAccountTabIds(filtered.map { it.tabId })
        return true
    }

    fun onTabUrlChanged(tabId: String, url: String, canGoBack: Boolean) {
        _accountTabs.update { list ->
            list.map { if (it.tabId == tabId) it.copy(currentUrl = url, canGoBack = canGoBack) else it }
        }
    }

    fun onTabProgressChanged(tabId: String, progress: Int) {
        _accountTabs.update { list ->
            list.map { if (it.tabId == tabId) it.copy(loadingProgress = progress) else it }
        }
    }

    fun onTabErrorChanged(tabId: String, error: String?) {
        _accountTabs.update { list ->
            list.map { if (it.tabId == tabId) it.copy(pageError = error) else it }
        }
    }

    // ---- Browser Appearance & Mode ----
    fun setDarkMode(enabled: Boolean) {
        store.setDarkMode(enabled)
    }

    fun setDesktopMode(enabled: Boolean) {
        store.setDesktopMode(enabled)
    }

    fun setFacebookMode(mode: String) {
        store.setFacebookMode(mode)
    }

    fun setAdminHandle(handle: String) {
        store.setAdminHandle(handle)
        emitToast("Admin handle updated")
    }

    fun setTargetAccountCount(count: Int) {
        store.setTargetAccountCount(count)
        emitToast("Account target set: ${count.coerceIn(1, 500)}")
    }

    fun setDefaultPassword(password: String) {
        val clean = password.trim()
        if (clean.length < 6) {
            emitToast("Password must be at least 6 characters", isError = true)
            return
        }
        store.setDefaultPassword(clean)
        emitToast("Password saved")
    }

    fun updateAutoRunState(transform: (AutoRunState) -> AutoRunState) {
        _autoRunState.update(transform)
    }

    fun stopAutoRun(reason: String = "Stopped by user") {
        _autoRunState.update {
            it.copy(
                isRunning = false,
                phase = AutoRunPhase.STOPPED,
                statusText = reason
            )
        }
    }

    /**
     * Returns up to [requestedCount] numbers strictly from the user's added VERIFIED numbers
     * (excluding invalid/random numbers).
     */
    fun getVerifiedQueueForRun(requestedCount: Int): List<String> {
        return trackedNumbers.value
            .filter { it.validationStatus == NumberValidationStatus.VERIFIED }
            .sortedByDescending { it.addedAtMs }
            .map { it.numberDigits }
            .distinct()
            .take(requestedCount.coerceAtLeast(1))
    }

    // ---- Number Add & Strict Exact Verification ----
    fun addAndVerifyNumbers(rawInput: String, sourceLabel: String = "Added") {
        val parsed = NumberNormalizer.parseBatchNumbers(rawInput)
        if (parsed.isEmpty()) {
            emitToast("Enter at least one valid phone number", isError = true)
            return
        }

        val now = System.currentTimeMillis()
        val existingMap = trackedNumbers.value.associateBy { it.numberDigits }
        val newPlaceholders = parsed.map { digits ->
            val existing = existingMap[digits]
            if (existing != null && existing.validationStatus == NumberValidationStatus.VERIFIED) {
                existing
            } else {
                val country = CountryFlagHelper.countryNameFor("", digits)
                TrackedNumberItem(
                    numberDigits = digits,
                    displayNumber = NumberNormalizer.displayFormat(digits),
                    country = country,
                    flagEmoji = CountryFlagHelper.flagFor(country, digits),
                    isoCode = CountryFlagHelper.isoCodeFor(country, digits),
                    validationStatus = NumberValidationStatus.PENDING,
                    validationNote = "Verifying with nexor-iprn...",
                    outcomeStatus = NumberOutcomeStatus.USED,
                    // Always clear OTP until verified
                    otpCode = "",
                    lastMessage = "",
                    addedAtMs = now
                )
            }
        }
        store.upsertNumbers(newPlaceholders)
        emitToast("$sourceLabel ${parsed.size} number(s) • Verifying...")

        viewModelScope.launch {
            verifyDigitsList(parsed)
        }
    }

    fun reverifyNumber(digits: String) {
        val clean = NumberNormalizer.digitsOnly(digits)
        if (clean.isBlank()) return
        store.updateNumber(clean) {
            it.copy(
                validationStatus = NumberValidationStatus.PENDING,
                validationNote = "Re-checking panel...",
                otpCode = "",
                lastMessage = ""
            )
        }
        viewModelScope.launch {
            verifyDigitsList(listOf(clean))
        }
    }

    private suspend fun verifyDigitsList(digitsList: List<String>) {
        if (digitsList.isEmpty()) return
        _isVerifyingNumbers.value = true
        var verifiedCount = 0
        var invalidCount = 0
        try {
            _isApiKeyConfigured.value = nexorApi.isApiKeyConfigured()
            for (digits in digitsList) {
                when (val result = nexorApi.verifyExactNumber(digits)) {
                    is NumberVerificationResult.Verified -> {
                        verifiedCount++
                        stopPollingForAuth = false
                        _apiNotice.value = null
                        store.updateNumber(digits) { item ->
                            val cName = CountryFlagHelper.countryNameFor(item.country, digits)
                            item.copy(
                                range = result.range,
                                country = cName,
                                flagEmoji = CountryFlagHelper.flagFor(cName, digits),
                                isoCode = CountryFlagHelper.isoCodeFor(cName, digits),
                                validationStatus = NumberValidationStatus.VERIFIED,
                                validationNote = if (result.range.isNotBlank()) "Verified • ${result.range}" else "Verified on nexor-iprn",
                                outcomeStatus = if (item.outcomeStatus == NumberOutcomeStatus.ISSUE && item.validationStatus == NumberValidationStatus.INVALID) {
                                    NumberOutcomeStatus.USED
                                } else item.outcomeStatus
                            )
                        }
                    }

                    is NumberVerificationResult.NotInPanel -> {
                        invalidCount++
                        store.updateNumber(digits) { item ->
                            item.copy(
                                validationStatus = NumberValidationStatus.INVALID,
                                validationNote = "Invalid number • Not in panel (no code shown)",
                                outcomeStatus = NumberOutcomeStatus.ISSUE,
                                // Strict security: NEVER keep or show OTP for invalid/random numbers
                                otpCode = "",
                                lastMessage = "",
                                lastSender = "",
                                lastMessageUtc = "",
                                lastMessageKey = "",
                                lastOtpAtMs = 0L
                            )
                        }
                    }

                    is NumberVerificationResult.ApiKeyMissing -> {
                        _apiNotice.value = result.reason
                        store.updateNumber(digits) { item ->
                            item.copy(
                                validationStatus = NumberValidationStatus.PENDING,
                                validationNote = "Add NEXOR_API_KEY in Secrets panel",
                                otpCode = "",
                                lastMessage = ""
                            )
                        }
                    }

                    is NumberVerificationResult.Error -> {
                        _apiNotice.value = result.reason
                        if (result.httpStatus == 401) {
                            stopPollingForAuth = true
                        }
                        store.updateNumber(digits) { item ->
                            item.copy(
                                validationStatus = NumberValidationStatus.PENDING,
                                validationNote = result.reason,
                                otpCode = "",
                                lastMessage = ""
                            )
                        }
                    }
                }
            }
            if (verifiedCount > 0 || invalidCount > 0) {
                emitToast(
                    "Verified: $verifiedCount • Invalid: $invalidCount",
                    isError = invalidCount > 0 && verifiedCount == 0
                )
            }
            if (verifiedCount > 0) {
                pollMessagesNow(manual = false)
            }
        } finally {
            _isVerifyingNumbers.value = false
        }
    }

    fun syncNumbersFromPanel(search: String = "", cli: String = "") {
        if (_isSyncingNumbers.value) return
        _isSyncingNumbers.value = true
        viewModelScope.launch {
            try {
                _isApiKeyConfigured.value = nexorApi.isApiKeyConfigured()
                val res = nexorApi.fetchNumbers(search = search, cli = cli)
                res.fold(
                    onSuccess = { (total, list) ->
                        stopPollingForAuth = false
                        _apiNotice.value = null
                        _panelPreviewTotal.value = total
                        _panelPreviewNumbers.value = list.take(50)
                        emitToast("Loaded ${list.size} of $total panel numbers")
                    },
                    onFailure = { err ->
                        val apiErr = err as? NexorApiException
                        if (apiErr?.httpStatus == 401) stopPollingForAuth = true
                        val msg = err.message ?: "Failed to load panel numbers"
                        _apiNotice.value = msg
                        emitToast(msg, isError = true)
                    }
                )
            } finally {
                _isSyncingNumbers.value = false
            }
        }
    }

    fun addVerifiedPanelNumber(panelNum: NexorPanelNumber) {
        val digits = NumberNormalizer.digitsOnly(panelNum.numberDigits)
        if (digits.isBlank()) return
        val country = CountryFlagHelper.countryNameFor("", digits)
        val item = TrackedNumberItem(
            numberDigits = digits,
            displayNumber = NumberNormalizer.displayFormat(digits),
            range = panelNum.range,
            country = country,
            flagEmoji = CountryFlagHelper.flagFor(country, digits),
            isoCode = CountryFlagHelper.isoCodeFor(country, digits),
            validationStatus = NumberValidationStatus.VERIFIED,
            validationNote = if (panelNum.range.isNotBlank()) "Verified • ${panelNum.range}" else "Verified on nexor-iprn",
            outcomeStatus = NumberOutcomeStatus.USED,
            addedAtMs = System.currentTimeMillis()
        )
        store.upsertNumbers(listOf(item))
        emitToast("Added ${item.displayNumber}")
        pollMessagesNow(manual = false)
    }

    fun markNumberOutcome(digits: String, outcome: NumberOutcomeStatus) {
        store.updateNumber(digits) { item ->
            item.copy(outcomeStatus = outcome)
        }
        emitToast("Marked as ${outcome.label}")
    }

    fun removeNumber(digits: String) {
        store.removeNumber(digits)
        emitToast("Number removed")
    }

    fun clearAllNumbers() {
        store.clearAllNumbers()
        emitToast("History & numbers cleared")
    }

    // ---- Live SMS Polling (Strictly Verified Exact Numbers Only) ----
    private fun startLiveOtpPolling() {
        viewModelScope.launch {
            while (isActive) {
                val hasVerified = trackedNumbers.value.any {
                    it.validationStatus == NumberValidationStatus.VERIFIED
                }
                if (hasVerified && nexorApi.isApiKeyConfigured() && !stopPollingForAuth) {
                    pollMessagesNow(manual = false)
                }
                delay(4_500L)
            }
        }
    }

    fun pollMessagesNow(manual: Boolean = true) {
        if (_isPollingNow.value) return
        if (!nexorApi.isApiKeyConfigured()) {
            _isApiKeyConfigured.value = false
            _apiNotice.value = "Add NEXOR_API_KEY in the Secrets panel in AI Studio"
            if (manual) emitToast("Add NEXOR_API_KEY in Secrets panel", isError = true)
            return
        }
        if (manual) stopPollingForAuth = false

        viewModelScope.launch {
            _isPollingNow.value = true
            try {
                val res = nexorApi.fetchMessages(limit = 100)
                res.fold(
                    onSuccess = { messages ->
                        _apiNotice.value = null
                        _lastPollTimeMs.value = System.currentTimeMillis()

                        // Only match exact full normalized digits of VERIFIED numbers
                        val verifiedDigits = trackedNumbers.value
                            .filter { it.validationStatus == NumberValidationStatus.VERIFIED }
                            .map { it.numberDigits }
                            .toSet()

                        var newOtpCount = 0
                        for (msg in messages.asReversed()) {
                            if (msg.numberDigits !in verifiedDigits) continue
                            val isNew = store.markMessageSeen(msg.dedupeKey)
                            store.updateNumber(msg.numberDigits) { item ->
                                // Double-check invariant before displaying any OTP
                                if (item.validationStatus != NumberValidationStatus.VERIFIED) {
                                    return@updateNumber item.copy(otpCode = "", lastMessage = "")
                                }
                                val shouldUpdate = isNew || item.otpCode.isBlank()
                                if (!shouldUpdate) return@updateNumber item
                                val cName = msg.country.ifBlank { item.country }
                                val flag = msg.flagEmoji.ifBlank { item.flagEmoji }
                                val iso = msg.isoCode.ifBlank { item.isoCode }
                                if (isNew && msg.code.isNotBlank()) newOtpCount++
                                item.copy(
                                    otpCode = msg.code.ifBlank { item.otpCode },
                                    lastMessage = msg.fullMessage.ifBlank { item.lastMessage },
                                    lastSender = msg.sender.ifBlank { item.lastSender },
                                    lastMessageUtc = msg.timestampUtc.ifBlank { item.lastMessageUtc },
                                    lastMessageKey = msg.dedupeKey,
                                    country = cName,
                                    flagEmoji = flag,
                                    isoCode = iso,
                                    lastOtpAtMs = System.currentTimeMillis()
                                )
                            }
                        }

                        if (newOtpCount > 0) {
                            emitToast("Received $newOtpCount new OTP code(s)!")
                        } else if (manual) {
                            emitToast("Inbox checked • No new OTP yet")
                        }
                    },
                    onFailure = { err ->
                        val apiErr = err as? NexorApiException
                        if (apiErr?.httpStatus == 401) {
                            stopPollingForAuth = true
                        }
                        val msg = err.message ?: "Failed to check SMS inbox"
                        _apiNotice.value = msg
                        if (manual) emitToast(msg, isError = true)
                    }
                )
            } finally {
                _isPollingNow.value = false
            }
        }
    }
}
