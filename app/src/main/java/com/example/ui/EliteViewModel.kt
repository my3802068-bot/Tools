package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ArzenNumberData
import com.example.data.ArzenSmsApi
import com.example.data.Cloud2009Api
import com.example.data.CountryFlagHelper
import com.example.data.FacebookRangeItem
import com.example.data.LiveConsoleHit
import com.example.data.LocalEliteStore
import com.example.data.NumberHistoryEntry
import com.example.data.SmsLyticApi
import com.example.data.VirtualIdentity
import com.example.data.VirtualNameGenerator
import com.example.service.OtpWatchService
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class RangesUiState(
    val isLoading: Boolean = false,
    val ranges: List<FacebookRangeItem> = emptyList(),
    val selectedRange: FacebookRangeItem? = null,
    val error: String? = null,
    val isApiKeyMissing: Boolean = false
)

data class ConsoleUiState(
    val isLoading: Boolean = false,
    val hits: List<LiveConsoleHit> = emptyList(),
    val perMin: List<Int> = emptyList(),
    val totalHits: Int = 0,
    val isLivePolling: Boolean = false,
    val error: String? = null
)

data class HistoryUiState(
    val isLoading: Boolean = false,
    val entries: List<NumberHistoryEntry> = emptyList(),
    val error: String? = null
)

data class AutoCreateSessionState(
    val isActive: Boolean = false,
    val isAutoLoopActive: Boolean = false,
    val sourcePanel: Int = 0,
    val selectedRange: FacebookRangeItem? = null,
    val currentNumber: ArzenNumberData? = null,
    val virtualIdentity: VirtualIdentity? = null,
    val passwordUsed: String = "",
    val otpCode: String = "",
    val fullSmsMessage: String = "",
    val statusText: String = "",
    val isAllocating: Boolean = false,
    val isPollingOtp: Boolean = false,
    val isSwapping: Boolean = false,
    val isCheckingFresh: Boolean = false,
    val isFreshVerified: Boolean = false,
    val attemptNumber: Int = 0,
    val error: String? = null
)

class EliteViewModel(
    private val localStore: LocalEliteStore,
    private val arzenApi: ArzenSmsApi,
    private val smsLyticApi: SmsLyticApi,
    private val cloud2009Api: Cloud2009Api,
    private val appContext: Context? = null
) : ViewModel() {

    val customPassword: StateFlow<String> = localStore.customPassword
    val autoVirtualNameEnabled: StateFlow<Boolean> = localStore.autoVirtualNameEnabled
    val freshNumberCheckEnabled: StateFlow<Boolean> = localStore.freshNumberCheckEnabled

    private val _selectedPanel = MutableStateFlow(0) // 0 = Source 1, 1 = Source 2, 2 = Source 3
    val selectedPanel: StateFlow<Int> = _selectedPanel.asStateFlow()

    fun selectPanel(panel: Int) {
        _selectedPanel.value = panel.coerceIn(0, 2)
    }

    private val _autoCreateOnRangeSelect = MutableStateFlow(true)
    val autoCreateOnRangeSelect: StateFlow<Boolean> = _autoCreateOnRangeSelect.asStateFlow()

    fun setAutoCreateOnRangeSelect(enabled: Boolean) {
        _autoCreateOnRangeSelect.value = enabled
    }

    private val _virtualIdentity = MutableStateFlow(VirtualNameGenerator.generate())
    val virtualIdentity: StateFlow<VirtualIdentity> = _virtualIdentity.asStateFlow()

    private val _rangesState = MutableStateFlow(
        RangesUiState(isApiKeyMissing = !arzenApi.isApiKeyConfigured())
    )
    val rangesState: StateFlow<RangesUiState> = _rangesState.asStateFlow()

    private val _smsLyticRangesState = MutableStateFlow(RangesUiState())
    val smsLyticRangesState: StateFlow<RangesUiState> = _smsLyticRangesState.asStateFlow()

    private val _cloud2009RangesState = MutableStateFlow(RangesUiState())
    val cloud2009RangesState: StateFlow<RangesUiState> = _cloud2009RangesState.asStateFlow()

    private val _consoleState = MutableStateFlow(ConsoleUiState())
    val consoleState: StateFlow<ConsoleUiState> = _consoleState.asStateFlow()

    private val _smsLyticConsoleState = MutableStateFlow(ConsoleUiState())
    val smsLyticConsoleState: StateFlow<ConsoleUiState> = _smsLyticConsoleState.asStateFlow()

    private val _cloud2009ConsoleState = MutableStateFlow(ConsoleUiState())
    val cloud2009ConsoleState: StateFlow<ConsoleUiState> = _cloud2009ConsoleState.asStateFlow()

    private val _historyState = MutableStateFlow(
        HistoryUiState(entries = localStore.numberHistory.value)
    )
    val historyState: StateFlow<HistoryUiState> = _historyState.asStateFlow()

    private val _autoCreateState = MutableStateFlow(AutoCreateSessionState())
    val autoCreateState: StateFlow<AutoCreateSessionState> = _autoCreateState.asStateFlow()

    private var otpPollingJob: Job? = null
    private var consolePollingJob: Job? = null
    private var smsLyticConsolePollingJob: Job? = null
    private var cloud2009ConsolePollingJob: Job? = null
    private var lastAutoSwapMs: Long = 0L
    private var lastSwappedNoPlusNumber: String = ""
    private var checkLoopActive: Boolean = false
    private val seenOtpKeys = mutableSetOf<String>()
    private var resendRequestedAtSec: Long = 0L

    fun consumePendingAutoCopyOtp(): Pair<String, String>? {
        val pending = localStore.peekPendingAutoCopyOtp() ?: return null
        localStore.markPendingAutoCopyOtpDone(pending.first)
        return pending
    }

    fun markAutoCopyOtpDone(otp: String) {
        localStore.markPendingAutoCopyOtpDone(otp)
    }

    fun updateCustomPassword(password: String) {
        localStore.saveCustomPassword(password)
    }

    fun setAutoVirtualNameEnabled(enabled: Boolean) {
        localStore.setAutoVirtualNameEnabled(enabled)
        if (enabled) {
            regenerateVirtualIdentity()
        }
    }

    fun setFreshNumberCheckEnabled(enabled: Boolean) {
        localStore.setFreshNumberCheckEnabled(enabled)
    }

    fun setManualVirtualName(firstName: String, lastName: String) {
        val cleanFirst = firstName.trim().ifBlank { _virtualIdentity.value.firstName }
        val cleanLast = lastName.trim().ifBlank { _virtualIdentity.value.lastName }
        _virtualIdentity.value = _virtualIdentity.value.copy(
            firstName = cleanFirst,
            lastName = cleanLast
        )
    }

    fun regenerateVirtualIdentity(countryHint: String? = activeSelectedRange()?.country): VirtualIdentity {
        val next = VirtualNameGenerator.generate(countryHint)
        _virtualIdentity.value = next
        return next
    }

    fun activeSelectedRange(): FacebookRangeItem? {
        return when (_selectedPanel.value) {
            1 -> _smsLyticRangesState.value.selectedRange ?: _smsLyticRangesState.value.ranges.firstOrNull()
            2 -> _cloud2009RangesState.value.selectedRange ?: _cloud2009RangesState.value.ranges.firstOrNull()
            else -> _rangesState.value.selectedRange ?: _rangesState.value.ranges.firstOrNull()
        }
    }

    private fun prepareIdentityForSession(countryHint: String?): VirtualIdentity {
        return if (localStore.autoVirtualNameEnabled.value) {
            regenerateVirtualIdentity(countryHint)
        } else {
            _virtualIdentity.value
        }
    }

    private fun recordToHistory(
        number: ArzenNumberData,
        sourcePanel: Int,
        otp: String = number.otp,
        message: String = number.message
    ) {
        val cleanCountry = CountryFlagHelper.countryNameFor(number.country, number.noPlusNumber.ifBlank { number.range })
        val dial = number.dial.takeIf { it.isNotBlank() }?.let {
            if (it.startsWith("+")) it else "+$it"
        } ?: CountryFlagHelper.dialCodeFor(cleanCountry, number.noPlusNumber.ifBlank { number.range })
        val flag = CountryFlagHelper.flagFor(cleanCountry, dial.ifBlank { number.noPlusNumber })
        localStore.recordNumberHistory(
            NumberHistoryEntry(
                id = "${sourcePanel}_${number.noPlusNumber}",
                number = number.fullNumber.ifBlank { "+${number.noPlusNumber}" },
                country = cleanCountry,
                dialCode = dial,
                flagEmoji = flag,
                otp = otp.trim(),
                message = message.trim(),
                range = number.range,
                sourceLabel = "Source ${sourcePanel + 1}",
                timestampSec = (System.currentTimeMillis() / 1000L).coerceAtLeast(number.createdAt)
            )
        )
        _historyState.update { it.copy(entries = mergeHistoryEntries(it.entries, localStore.numberHistory.value)) }
    }

    fun refreshNumberOtpHistory() {
        viewModelScope.launch {
            _historyState.update {
                it.copy(isLoading = true, entries = mergeHistoryEntries(localStore.numberHistory.value, it.entries), error = null)
            }
            val arzenDeferred = async {
                if (arzenApi.isApiKeyConfigured()) arzenApi.fetchNumberHistory(50) else Result.success(emptyList())
            }
            val smsLyticDeferred = async { smsLyticApi.fetchSuccessOtpHistory() }
            val cloud2009Deferred = async { cloud2009Api.fetchSuccessOtpHistory() }

            val remoteEntries = mutableListOf<NumberHistoryEntry>()

            arzenDeferred.await().getOrNull()?.forEach { n ->
                val c = CountryFlagHelper.countryNameFor(n.country, n.noPlusNumber.ifBlank { n.range })
                val dial = CountryFlagHelper.dialCodeFor(c, n.noPlusNumber.ifBlank { n.range })
                remoteEntries.add(
                    NumberHistoryEntry(
                        id = "s1_${n.id}_${n.noPlusNumber}",
                        number = n.fullNumber,
                        country = c,
                        dialCode = dial,
                        flagEmoji = CountryFlagHelper.flagFor(c, dial.ifBlank { n.noPlusNumber }),
                        otp = n.otp,
                        message = n.message,
                        range = n.range,
                        sourceLabel = "Source 1",
                        timestampSec = n.createdAt
                    )
                )
            }

            smsLyticDeferred.await().getOrNull()?.forEach { n ->
                val c = CountryFlagHelper.countryNameFor(n.country, n.noPlusNumber)
                val dial = n.dialCode.ifBlank { CountryFlagHelper.dialCodeFor(c, n.noPlusNumber) }
                remoteEntries.add(
                    NumberHistoryEntry(
                        id = "s2_${n.noPlusNumber}",
                        number = n.fullNumber,
                        country = c,
                        dialCode = dial,
                        flagEmoji = CountryFlagHelper.flagFor(c, dial.ifBlank { n.noPlusNumber }),
                        otp = n.otp,
                        message = n.message,
                        range = n.range,
                        sourceLabel = "Source 2",
                        timestampSec = n.timestampSec
                    )
                )
            }

            cloud2009Deferred.await().getOrNull()?.forEach { n ->
                val c = CountryFlagHelper.countryNameFor(n.country, n.noPlusNumber)
                val dial = n.dialCode.ifBlank { CountryFlagHelper.dialCodeFor(c, n.noPlusNumber) }
                remoteEntries.add(
                    NumberHistoryEntry(
                        id = "s3_${n.noPlusNumber}",
                        number = n.fullNumber,
                        country = c,
                        dialCode = dial,
                        flagEmoji = CountryFlagHelper.flagFor(c, dial.ifBlank { n.noPlusNumber }),
                        otp = n.otp,
                        message = n.message,
                        range = n.range,
                        sourceLabel = "Source 3",
                        timestampSec = n.timestampSec
                    )
                )
            }

            val merged = mergeHistoryEntries(localStore.numberHistory.value, remoteEntries)
            _historyState.update { it.copy(isLoading = false, entries = merged) }
        }
    }

    fun clearLocalNumberHistory() {
        localStore.clearNumberHistory()
        _historyState.update { it.copy(entries = emptyList()) }
        refreshNumberOtpHistory()
    }

    private fun mergeHistoryEntries(
        primary: List<NumberHistoryEntry>,
        secondary: List<NumberHistoryEntry>
    ): List<NumberHistoryEntry> {
        val byNumber = linkedMapOf<String, NumberHistoryEntry>()
        (primary + secondary).forEach { entry ->
            val key = entry.number.removePrefix("+").trim()
            if (key.isEmpty()) return@forEach
            val existing = byNumber[key]
            val mergedEntry = if (existing == null) {
                entry
            } else {
                existing.copy(
                    otp = existing.otp.ifBlank { entry.otp },
                    message = existing.message.ifBlank { entry.message },
                    country = existing.country.ifBlank { entry.country },
                    dialCode = existing.dialCode.ifBlank { entry.dialCode },
                    flagEmoji = if (existing.flagEmoji == "🌍" && entry.flagEmoji != "🌍") entry.flagEmoji else existing.flagEmoji,
                    range = existing.range.ifBlank { entry.range },
                    timestampSec = maxOf(existing.timestampSec, entry.timestampSec)
                )
            }
            val hint = mergedEntry.dialCode.ifBlank { mergedEntry.number.ifBlank { mergedEntry.range } }
            val cleanCountry = CountryFlagHelper.countryNameFor(mergedEntry.country, hint)
            val cleanDial = mergedEntry.dialCode.ifBlank { CountryFlagHelper.dialCodeFor(cleanCountry, hint) }
            val cleanFlag = CountryFlagHelper.flagFor(cleanCountry, hint)
            byNumber[key] = mergedEntry.copy(
                country = cleanCountry,
                dialCode = cleanDial,
                flagEmoji = cleanFlag
            )
        }
        return byNumber.values.sortedByDescending { it.timestampSec }
    }

    fun loadFacebookRanges() {
        viewModelScope.launch {
            if (!arzenApi.isApiKeyConfigured()) {
                _rangesState.update {
                    it.copy(
                        isLoading = false,
                        isApiKeyMissing = true,
                        error = "ARZEN_SMS_API_KEY not set in Secrets panel"
                    )
                }
                return@launch
            }
            _rangesState.update { it.copy(isLoading = true, error = null, isApiKeyMissing = false) }
            val result = arzenApi.fetchFacebookRanges()
            result.onSuccess { list ->
                _rangesState.update {
                    it.copy(isLoading = false, ranges = list, error = null)
                }
            }.onFailure { err ->
                _rangesState.update {
                    it.copy(isLoading = false, error = err.message ?: "Failed to load ranges")
                }
            }
        }
    }

    fun loadSmsLyticRanges() {
        viewModelScope.launch {
            _smsLyticRangesState.update { it.copy(isLoading = true, error = null) }
            val result = smsLyticApi.fetchActiveRanges()
            result.onSuccess { smsList ->
                val mapped = smsList.map { sl ->
                    FacebookRangeItem(
                        range = sl.range,
                        prefix = sl.range.replace("X", "", ignoreCase = true),
                        country = sl.country,
                        dial = sl.dialCode,
                        count = sl.hits,
                        lastAt = sl.lastAt,
                        bulk = false,
                        isHot = sl.hits >= 2 || sl.tag.contains("Hot", ignoreCase = true),
                        flagEmoji = sl.flagEmoji
                    )
                }.sortedWith(compareByDescending<FacebookRangeItem> { it.count }.thenByDescending { it.lastAt })
                _smsLyticRangesState.update {
                    it.copy(isLoading = false, ranges = mapped, error = null)
                }
            }.onFailure { err ->
                _smsLyticRangesState.update {
                    it.copy(isLoading = false, error = err.message ?: "Failed to load Source 2 ranges")
                }
            }
        }
    }

    fun loadCloud2009Ranges() {
        viewModelScope.launch {
            _cloud2009RangesState.update { it.copy(isLoading = true, error = null) }
            cloud2009Api.fetchActiveRanges().onSuccess { list ->
                val mapped = list.map { sl ->
                    FacebookRangeItem(
                        range = sl.range,
                        prefix = sl.range.replace("X", "", ignoreCase = true),
                        country = sl.country,
                        dial = sl.dialCode,
                        count = sl.hits,
                        lastAt = sl.lastAt,
                        bulk = false,
                        isHot = sl.hits >= 2 || sl.tag.contains("Hot", ignoreCase = true),
                        flagEmoji = sl.flagEmoji
                    )
                }.sortedWith(compareByDescending<FacebookRangeItem> { it.count }.thenByDescending { it.lastAt })
                _cloud2009RangesState.update { it.copy(isLoading = false, ranges = mapped, error = null) }
            }.onFailure { err ->
                _cloud2009RangesState.update { it.copy(isLoading = false, error = err.message ?: "Failed to load Source 3 ranges") }
            }
        }
    }

    fun startConsolePolling() {
        if (consolePollingJob?.isActive == true) return
        consolePollingJob = viewModelScope.launch {
            _consoleState.update { it.copy(isLivePolling = true, error = null) }
            while (isActive) {
                if (!arzenApi.isApiKeyConfigured()) {
                    _consoleState.update {
                        it.copy(
                            isLoading = false,
                            isLivePolling = false,
                            error = "ARZEN_SMS_API_KEY not set in Secrets panel"
                        )
                    }
                    break
                }
                _consoleState.update { it.copy(isLoading = it.hits.isEmpty()) }
                val res = arzenApi.fetchFacebookConsole(afterId = 0L)
                res.onSuccess { snapshot ->
                    _consoleState.update {
                        it.copy(
                            isLoading = false,
                            hits = snapshot.hits,
                            perMin = snapshot.perMin,
                            totalHits = snapshot.total,
                            error = null
                        )
                    }
                }.onFailure { err ->
                    _consoleState.update {
                        it.copy(isLoading = false, error = err.message ?: "Console fetch failed")
                    }
                }
                delay(4500L)
            }
        }
    }

    fun stopConsolePolling() {
        consolePollingJob?.cancel()
        consolePollingJob = null
        _consoleState.update { it.copy(isLivePolling = false) }
    }

    fun refreshConsoleOnce() {
        viewModelScope.launch {
            _consoleState.update { it.copy(isLoading = true, error = null) }
            arzenApi.fetchFacebookConsole(afterId = 0L).onSuccess { snapshot ->
                _consoleState.update {
                    it.copy(
                        isLoading = false,
                        hits = snapshot.hits,
                        perMin = snapshot.perMin,
                        totalHits = snapshot.total,
                        error = null
                    )
                }
            }.onFailure { err ->
                _consoleState.update {
                    it.copy(isLoading = false, error = err.message ?: "Console refresh failed")
                }
            }
        }
    }

    fun startSmsLyticConsolePolling() {
        if (smsLyticConsolePollingJob?.isActive == true) return
        smsLyticConsolePollingJob = viewModelScope.launch {
            _smsLyticConsoleState.update { it.copy(isLivePolling = true, error = null) }
            while (isActive) {
                _smsLyticConsoleState.update { it.copy(isLoading = it.hits.isEmpty()) }
                smsLyticApi.fetchLiveConsole().onSuccess { snapshot ->
                    _smsLyticConsoleState.update {
                        it.copy(
                            isLoading = false,
                            hits = snapshot.hits,
                            perMin = snapshot.perMin,
                            totalHits = snapshot.total,
                            error = null
                        )
                    }
                }.onFailure { err ->
                    _smsLyticConsoleState.update {
                        it.copy(isLoading = false, error = err.message ?: "Source 2 console failed")
                    }
                }
                delay(4000L)
            }
        }
    }

    fun stopSmsLyticConsolePolling() {
        smsLyticConsolePollingJob?.cancel()
        smsLyticConsolePollingJob = null
        _smsLyticConsoleState.update { it.copy(isLivePolling = false) }
    }

    fun refreshSmsLyticConsoleOnce() {
        viewModelScope.launch {
            _smsLyticConsoleState.update { it.copy(isLoading = true, error = null) }
            smsLyticApi.fetchLiveConsole().onSuccess { snapshot ->
                _smsLyticConsoleState.update {
                    it.copy(
                        isLoading = false,
                        hits = snapshot.hits,
                        perMin = snapshot.perMin,
                        totalHits = snapshot.total,
                        error = null
                    )
                }
            }.onFailure { err ->
                _smsLyticConsoleState.update {
                    it.copy(isLoading = false, error = err.message ?: "Source 2 refresh failed")
                }
            }
        }
    }

    fun startCloud2009ConsolePolling() {
        if (cloud2009ConsolePollingJob?.isActive == true) return
        cloud2009ConsolePollingJob = viewModelScope.launch {
            _cloud2009ConsoleState.update { it.copy(isLivePolling = true, error = null) }
            while (isActive) {
                _cloud2009ConsoleState.update { it.copy(isLoading = it.hits.isEmpty()) }
                cloud2009Api.fetchLiveConsole().onSuccess { snapshot ->
                    _cloud2009ConsoleState.update {
                        it.copy(
                            isLoading = false,
                            hits = snapshot.hits,
                            perMin = snapshot.perMin,
                            totalHits = snapshot.total,
                            error = null
                        )
                    }
                }.onFailure { err ->
                    _cloud2009ConsoleState.update {
                        it.copy(isLoading = false, error = err.message ?: "Source 3 console failed")
                    }
                }
                delay(4000L)
            }
        }
    }

    fun stopCloud2009ConsolePolling() {
        cloud2009ConsolePollingJob?.cancel()
        cloud2009ConsolePollingJob = null
        _cloud2009ConsoleState.update { it.copy(isLivePolling = false) }
    }

    fun refreshCloud2009ConsoleOnce() {
        viewModelScope.launch {
            _cloud2009ConsoleState.update { it.copy(isLoading = true, error = null) }
            cloud2009Api.fetchLiveConsole().onSuccess { snapshot ->
                _cloud2009ConsoleState.update {
                    it.copy(
                        isLoading = false,
                        hits = snapshot.hits,
                        perMin = snapshot.perMin,
                        totalHits = snapshot.total,
                        error = null
                    )
                }
            }.onFailure { err ->
                _cloud2009ConsoleState.update {
                    it.copy(isLoading = false, error = err.message ?: "Source 3 refresh failed")
                }
            }
        }
    }

    fun turnOffAutoCreateManualMode() {
        _autoCreateState.update { current ->
            if (!current.isActive) {
                current.copy(isAutoLoopActive = false, statusText = "Auto Create OFF")
            } else {
                val numText = current.currentNumber?.fullNumber.orEmpty()
                current.copy(
                    isAutoLoopActive = false,
                    statusText = if (numText.isNotBlank()) {
                        "Auto Create OFF • Work manually with $numText"
                    } else {
                        "Auto Create OFF • Manual mode"
                    }
                )
            }
        }
    }

    fun toggleAutoCreate(
        onTurnedOffManual: () -> Unit,
        onResumeExisting: () -> Unit,
        onSessionReady: (ArzenNumberData, VirtualIdentity, String, Boolean, Boolean) -> Unit,
        onOtpReceived: (otp: String, fullMsg: String, number: ArzenNumberData) -> Unit,
        onFallbackError: (String) -> Unit
    ) {
        val current = _autoCreateState.value
        if (current.isAutoLoopActive) {
            turnOffAutoCreateManualMode()
            onTurnedOffManual()
            return
        }

        val pendingNum = current.currentNumber
        if (current.isActive && pendingNum != null && pendingNum.status == "pending" && current.otpCode.isBlank()) {
            _autoCreateState.update {
                it.copy(
                    isAutoLoopActive = true,
                    isCheckingFresh = false,
                    statusText = "Auto Create ON • Filling Name, DOB, Number, Pass..."
                )
            }
            onResumeExisting()
            return
        }

        startOneTapAutoCreate(
            runAutomation = true,
            onSessionReady = onSessionReady,
            onOtpReceived = onOtpReceived,
            onFallbackError = onFallbackError
        )
    }

    fun onNumberFreshVerified() {
        val shouldRunAuto = checkLoopActive || _autoCreateState.value.isAutoLoopActive
        _autoCreateState.update { current ->
            if (!current.isActive) current
            else current.copy(
                isCheckingFresh = false,
                isFreshVerified = true,
                isAutoLoopActive = shouldRunAuto,
                statusText = if (shouldRunAuto) {
                    "✅ Fresh number! Auto-creating via limited.facebook.com..."
                } else {
                    "✅ Fresh number verified! Ready for signup"
                }
            )
        }
    }

    fun onFreshCheckTimedOut() {
        _autoCreateState.update { current ->
            if (!current.isActive || !current.isCheckingFresh) current
            else current.copy(
                isCheckingFresh = false,
                statusText = if (current.isAutoLoopActive || checkLoopActive) {
                    "Opening limited.facebook.com/reg/ (duplicate guard active)..."
                } else {
                    "Manual mode • ${current.currentNumber?.fullNumber.orEmpty()}"
                }
            )
        }
    }

    fun beginManualFreshCheck() {
        checkLoopActive = true
        _autoCreateState.update { current ->
            if (!current.isActive || current.currentNumber == null) current
            else current.copy(
                isCheckingFresh = true,
                isFreshVerified = false,
                isAutoLoopActive = true,
                statusText = "Checking if ${current.currentNumber.fullNumber} already has FB..."
            )
        }
    }

    fun onOtpScreenReached() {
        _autoCreateState.update { current ->
            if (!current.isActive) current
            else current.copy(
                isAutoLoopActive = false,
                isCheckingFresh = false,
                statusText = if (current.otpCode.isNotBlank()) {
                    "OTP Ready: ${current.otpCode} • Auto Create OFF"
                } else {
                    "OTP option reached • Auto Create OFF (Manual mode)"
                }
            )
        }
    }

    fun startOneTapAutoCreate(
        runAutomation: Boolean = true,
        onSessionReady: (ArzenNumberData, VirtualIdentity, String, Boolean, Boolean) -> Unit,
        onOtpReceived: (otp: String, fullMsg: String, number: ArzenNumberData) -> Unit,
        onFallbackError: (String) -> Unit
    ) {
        val activePanel = _selectedPanel.value
        when (activePanel) {
            1 -> {
                val chosen = _smsLyticRangesState.value.selectedRange ?: _smsLyticRangesState.value.ranges.firstOrNull()
                if (chosen != null) {
                    startSmsLyticAutoCreateWithRange(chosen, runAutomation, onSessionReady, onOtpReceived)
                    return
                }
                otpPollingJob?.cancel()
                val identity = prepareIdentityForSession(null)
                val password = localStore.customPassword.value
                _autoCreateState.value = AutoCreateSessionState(
                    isActive = true,
                    isAutoLoopActive = runAutomation,
                    sourcePanel = 1,
                    virtualIdentity = identity,
                    passwordUsed = password,
                    statusText = "Finding top 🔥 Facebook range on Source 2...",
                    isAllocating = true,
                    attemptNumber = 1
                )
                otpPollingJob = viewModelScope.launch {
                    smsLyticApi.fetchActiveRanges().onSuccess { list ->
                        val mapped = list.map { sl ->
                            FacebookRangeItem(
                                range = sl.range,
                                prefix = sl.range.replace("X", "", ignoreCase = true),
                                country = sl.country,
                                dial = sl.dialCode,
                                count = sl.hits,
                                lastAt = sl.lastAt,
                                bulk = false,
                                isHot = sl.hits >= 2 || sl.tag.contains("Hot", ignoreCase = true),
                                flagEmoji = sl.flagEmoji
                            )
                        }
                        _smsLyticRangesState.update { it.copy(isLoading = false, ranges = mapped, error = null) }
                        val best = mapped.firstOrNull()
                        if (best == null) {
                            _autoCreateState.update { it.copy(isAllocating = false, isAutoLoopActive = false, statusText = "No active FB ranges", error = "No active Facebook ranges on Source 2") }
                            onFallbackError("No active Facebook ranges on Source 2")
                        } else {
                            startSmsLyticAutoCreateWithRange(best, runAutomation, onSessionReady, onOtpReceived)
                        }
                    }.onFailure { err ->
                        val msg = err.message ?: "Failed to load Source 2 ranges"
                        _autoCreateState.update { it.copy(isAllocating = false, isAutoLoopActive = false, statusText = "Range load failed", error = msg) }
                        onFallbackError(msg)
                    }
                }
                return
            }
            2 -> {
                val chosen = _cloud2009RangesState.value.selectedRange ?: _cloud2009RangesState.value.ranges.firstOrNull()
                if (chosen != null) {
                    startCloud2009AutoCreateWithRange(chosen, runAutomation, onSessionReady, onOtpReceived)
                    return
                }
                otpPollingJob?.cancel()
                val identity = prepareIdentityForSession(null)
                val password = localStore.customPassword.value
                _autoCreateState.value = AutoCreateSessionState(
                    isActive = true,
                    isAutoLoopActive = runAutomation,
                    sourcePanel = 2,
                    virtualIdentity = identity,
                    passwordUsed = password,
                    statusText = "Finding top 🔥 Facebook range on Source 3...",
                    isAllocating = true,
                    attemptNumber = 1
                )
                otpPollingJob = viewModelScope.launch {
                    cloud2009Api.fetchActiveRanges().onSuccess { list ->
                        val mapped = list.map { sl ->
                            FacebookRangeItem(
                                range = sl.range,
                                prefix = sl.range.replace("X", "", ignoreCase = true),
                                country = sl.country,
                                dial = sl.dialCode,
                                count = sl.hits,
                                lastAt = sl.lastAt,
                                bulk = false,
                                isHot = sl.hits >= 2 || sl.tag.contains("Hot", ignoreCase = true),
                                flagEmoji = sl.flagEmoji
                            )
                        }
                        _cloud2009RangesState.update { it.copy(isLoading = false, ranges = mapped, error = null) }
                        val best = mapped.firstOrNull()
                        if (best == null) {
                            _autoCreateState.update { it.copy(isAllocating = false, isAutoLoopActive = false, statusText = "No active FB ranges", error = "No active Facebook ranges on Source 3") }
                            onFallbackError("No active Facebook ranges on Source 3")
                        } else {
                            startCloud2009AutoCreateWithRange(best, runAutomation, onSessionReady, onOtpReceived)
                        }
                    }.onFailure { err ->
                        val msg = err.message ?: "Failed to load Source 3 ranges"
                        _autoCreateState.update { it.copy(isAllocating = false, isAutoLoopActive = false, statusText = "Range load failed", error = msg) }
                        onFallbackError(msg)
                    }
                }
                return
            }
        }

        // Source 1
        val currentSelected = _rangesState.value.selectedRange
        if (currentSelected != null) {
            startAutoCreateWithRange(currentSelected, runAutomation, onSessionReady, onOtpReceived)
            return
        }

        val cachedTop = _rangesState.value.ranges.firstOrNull()
        if (cachedTop != null) {
            startAutoCreateWithRange(cachedTop, runAutomation, onSessionReady, onOtpReceived)
            return
        }

        if (!arzenApi.isApiKeyConfigured()) {
            onFallbackError("ARZEN_SMS_API_KEY missing in Secrets panel")
            return
        }

        otpPollingJob?.cancel()
        val identity = prepareIdentityForSession(null)
        val password = localStore.customPassword.value
        _autoCreateState.value = AutoCreateSessionState(
            isActive = true,
            isAutoLoopActive = runAutomation,
            sourcePanel = 0,
            virtualIdentity = identity,
            passwordUsed = password,
            statusText = "Finding top Hot FB range...",
            isAllocating = true,
            attemptNumber = 1
        )

        otpPollingJob = viewModelScope.launch {
            val res = arzenApi.fetchFacebookRanges()
            res.onSuccess { list ->
                _rangesState.update { it.copy(isLoading = false, ranges = list, error = null) }
                val bestRange = list.firstOrNull()
                if (bestRange == null) {
                    _autoCreateState.update {
                        it.copy(
                            isAllocating = false,
                            isAutoLoopActive = false,
                            statusText = "No active FB ranges found",
                            error = "No active Facebook ranges available right now"
                        )
                    }
                    onFallbackError("No active Facebook ranges available right now")
                } else {
                    startAutoCreateWithRange(bestRange, runAutomation, onSessionReady, onOtpReceived)
                }
            }.onFailure { err ->
                val msg = err.message ?: "Failed to load Facebook ranges"
                _autoCreateState.update {
                    it.copy(isAllocating = false, isAutoLoopActive = false, statusText = "Range load failed", error = msg)
                }
                onFallbackError(msg)
            }
        }
    }

    fun startAutoCreateWithRange(
        rangeItem: FacebookRangeItem,
        runAutomation: Boolean = true,
        onSessionReady: (ArzenNumberData, VirtualIdentity, String, Boolean, Boolean) -> Unit,
        onOtpReceived: (otp: String, fullMsg: String, number: ArzenNumberData) -> Unit
    ) {
        otpPollingJob?.cancel()
        appContext?.let { OtpWatchService.stopWatching(it) }
        seenOtpKeys.clear()
        resendRequestedAtSec = 0L
        lastAutoSwapMs = 0L
        lastSwappedNoPlusNumber = ""
        checkLoopActive = false
        _selectedPanel.value = 0
        val identity = prepareIdentityForSession(rangeItem.country)
        val password = localStore.customPassword.value

        _rangesState.update { it.copy(selectedRange = rangeItem) }
        _autoCreateState.value = AutoCreateSessionState(
            isActive = true,
            isAutoLoopActive = runAutomation,
            sourcePanel = 0,
            selectedRange = rangeItem,
            virtualIdentity = identity,
            passwordUsed = password,
            statusText = if (runAutomation) {
                "Auto creating ${identity.fullName} • ${rangeItem.flagEmoji} ${rangeItem.range}..."
            } else {
                "Manual mode: Getting number • ${rangeItem.flagEmoji} ${rangeItem.range}..."
            },
            isAllocating = true,
            attemptNumber = 1
        )
        allocateAndPollArzen(rangeItem, identity, password, attempt = 1, runAutomation = runAutomation, onSessionReady, onOtpReceived)
    }

    fun startSmsLyticAutoCreateWithRange(
        rangeItem: FacebookRangeItem,
        runAutomation: Boolean = true,
        onSessionReady: (ArzenNumberData, VirtualIdentity, String, Boolean, Boolean) -> Unit,
        onOtpReceived: (otp: String, fullMsg: String, number: ArzenNumberData) -> Unit
    ) {
        otpPollingJob?.cancel()
        appContext?.let { OtpWatchService.stopWatching(it) }
        seenOtpKeys.clear()
        resendRequestedAtSec = 0L
        lastAutoSwapMs = 0L
        lastSwappedNoPlusNumber = ""
        checkLoopActive = false
        _selectedPanel.value = 1
        val identity = prepareIdentityForSession(rangeItem.country)
        val password = localStore.customPassword.value

        _smsLyticRangesState.update { it.copy(selectedRange = rangeItem) }
        _autoCreateState.value = AutoCreateSessionState(
            isActive = true,
            isAutoLoopActive = runAutomation,
            sourcePanel = 1,
            selectedRange = rangeItem,
            virtualIdentity = identity,
            passwordUsed = password,
            statusText = if (runAutomation) {
                "Source 2: Auto creating ${identity.fullName} • ${rangeItem.flagEmoji} ${rangeItem.range}..."
            } else {
                "Source 2 Manual: Getting number • ${rangeItem.flagEmoji} ${rangeItem.range}..."
            },
            isAllocating = true,
            attemptNumber = 1
        )
        allocateAndPollSmsLytic(rangeItem, identity, password, attempt = 1, runAutomation = runAutomation, onSessionReady, onOtpReceived)
    }

    fun startCloud2009AutoCreateWithRange(
        rangeItem: FacebookRangeItem,
        runAutomation: Boolean = true,
        onSessionReady: (ArzenNumberData, VirtualIdentity, String, Boolean, Boolean) -> Unit,
        onOtpReceived: (otp: String, fullMsg: String, number: ArzenNumberData) -> Unit
    ) {
        otpPollingJob?.cancel()
        appContext?.let { OtpWatchService.stopWatching(it) }
        seenOtpKeys.clear()
        resendRequestedAtSec = 0L
        lastAutoSwapMs = 0L
        lastSwappedNoPlusNumber = ""
        checkLoopActive = false
        _selectedPanel.value = 2
        val identity = prepareIdentityForSession(rangeItem.country)
        val password = localStore.customPassword.value

        _cloud2009RangesState.update { it.copy(selectedRange = rangeItem) }
        _autoCreateState.value = AutoCreateSessionState(
            isActive = true,
            isAutoLoopActive = runAutomation,
            sourcePanel = 2,
            selectedRange = rangeItem,
            virtualIdentity = identity,
            passwordUsed = password,
            statusText = if (runAutomation) {
                "Source 3: Auto creating ${identity.fullName} • ${rangeItem.flagEmoji} ${rangeItem.range}..."
            } else {
                "Source 3 Manual: Getting number • ${rangeItem.flagEmoji} ${rangeItem.range}..."
            },
            isAllocating = true,
            attemptNumber = 1
        )
        allocateAndPollCloud2009(rangeItem, identity, password, attempt = 1, runAutomation = runAutomation, onSessionReady, onOtpReceived)
    }

    fun startAutoCreateFromRangeString(
        rangeCode: String,
        country: String,
        runAutomation: Boolean = true,
        onSessionReady: (ArzenNumberData, VirtualIdentity, String, Boolean, Boolean) -> Unit,
        onOtpReceived: (otp: String, fullMsg: String, number: ArzenNumberData) -> Unit
    ) {
        val cleanRange = rangeCode.trim()
        val resolvedCountry = CountryFlagHelper.countryNameFor(country, cleanRange)
        val item = _rangesState.value.ranges.firstOrNull { it.range == cleanRange }
            ?: FacebookRangeItem(
                range = cleanRange,
                prefix = cleanRange.replace("X", "", ignoreCase = true),
                country = resolvedCountry,
                dial = CountryFlagHelper.dialCodeFor(resolvedCountry, cleanRange),
                count = 1,
                lastAt = System.currentTimeMillis() / 1000L,
                bulk = false,
                isHot = true,
                flagEmoji = CountryFlagHelper.flagFor(resolvedCountry, cleanRange)
            )
        startAutoCreateWithRange(item, runAutomation, onSessionReady, onOtpReceived)
    }

    fun swapToFreshNumber(
        reason: String,
        isAutoDetectedDuplicate: Boolean,
        onSessionReady: (ArzenNumberData, VirtualIdentity, String, Boolean, Boolean) -> Unit,
        onOtpReceived: (otp: String, fullMsg: String, number: ArzenNumberData) -> Unit
    ) {
        val currentState = _autoCreateState.value
        val rangeItem = currentState.selectedRange ?: return
        if (!currentState.isActive || currentState.isAllocating || currentState.isSwapping) return

        val previousNumber = currentState.currentNumber
        if (isAutoDetectedDuplicate && previousNumber != null) {
            localStore.markNumberKnownUsed(previousNumber.noPlusNumber)
        }

        val now = System.currentTimeMillis()
        if (isAutoDetectedDuplicate) {
            if (previousNumber != null &&
                previousNumber.noPlusNumber.isNotBlank() &&
                previousNumber.noPlusNumber == lastSwappedNoPlusNumber &&
                now - lastAutoSwapMs < 5000L
            ) {
                return
            }
            if (currentState.attemptNumber >= 15) {
                checkLoopActive = false
                _autoCreateState.update {
                    it.copy(
                        isCheckingFresh = false,
                        isAutoLoopActive = false,
                        statusText = "Tried 15 numbers — tap Swap manually or change range",
                        error = "All checked numbers already had Facebook accounts"
                    )
                }
                return
            }
            lastAutoSwapMs = now
            lastSwappedNoPlusNumber = previousNumber?.noPlusNumber.orEmpty()
            checkLoopActive = true
        }

        otpPollingJob?.cancel()
        appContext?.let { OtpWatchService.stopWatching(it) }
        seenOtpKeys.clear()
        resendRequestedAtSec = 0L
        val nextAttempt = currentState.attemptNumber + 1
        val identity = currentState.virtualIdentity ?: prepareIdentityForSession(rangeItem.country)
        val password = currentState.passwordUsed.ifBlank { localStore.customPassword.value }
        val panel = currentState.sourcePanel
        val keepAutomation = if (isAutoDetectedDuplicate) true else currentState.isAutoLoopActive

        _autoCreateState.update {
            it.copy(
                isAutoLoopActive = keepAutomation,
                isSwapping = true,
                isPollingOtp = false,
                isCheckingFresh = false,
                isFreshVerified = false,
                otpCode = "",
                fullSmsMessage = "",
                statusText = "$reason → Fetching fresh number (#$nextAttempt)...",
                error = null
            )
        }

        viewModelScope.launch {
            if (panel == 0 && previousNumber != null && previousNumber.status == "pending") {
                arzenApi.cancelNumber(previousNumber.id)
            }
            when (panel) {
                1 -> allocateAndPollSmsLytic(rangeItem, identity, password, nextAttempt, keepAutomation, onSessionReady, onOtpReceived)
                2 -> allocateAndPollCloud2009(rangeItem, identity, password, nextAttempt, keepAutomation, onSessionReady, onOtpReceived)
                else -> allocateAndPollArzen(rangeItem, identity, password, nextAttempt, keepAutomation, onSessionReady, onOtpReceived)
            }
        }
    }

    private fun allocateAndPollArzen(
        rangeItem: FacebookRangeItem,
        identity: VirtualIdentity,
        password: String,
        attempt: Int,
        runAutomation: Boolean,
        onSessionReady: (ArzenNumberData, VirtualIdentity, String, Boolean, Boolean) -> Unit,
        onOtpReceived: (otp: String, fullMsg: String, number: ArzenNumberData) -> Unit
    ) {
        otpPollingJob = viewModelScope.launch {
            var allocated: ArzenNumberData? = null
            var currentAttempt = attempt
            val freshCheckEnabled = localStore.freshNumberCheckEnabled.value

            for (retryIdx in 0 until 5) {
                val res = arzenApi.requestFacebookNumber(rangeItem.range)
                if (res.isFailure) {
                    val err = res.exceptionOrNull()
                    _autoCreateState.update {
                        it.copy(
                            isAllocating = false,
                            isSwapping = false,
                            isPollingOtp = false,
                            isCheckingFresh = false,
                            isAutoLoopActive = false,
                            statusText = "Failed to get number",
                            error = err?.message ?: "Number allocation failed"
                        )
                    }
                    return@launch
                }
                val cand = res.getOrNull() ?: continue
                if (freshCheckEnabled && localStore.isNumberKnownUsed(cand.noPlusNumber) && retryIdx < 4) {
                    currentAttempt++
                    _autoCreateState.update {
                        it.copy(statusText = "Skipping used ${cand.fullNumber} → Fetching fresh (#$currentAttempt)...")
                    }
                    arzenApi.cancelNumber(cand.id)
                    delay(250L)
                    continue
                }
                allocated = cand
                break
            }

            val finalAllocated = allocated ?: return@launch
            recordToHistory(finalAllocated, sourcePanel = 0)
            val effectiveAuto = runAutomation && _autoCreateState.value.isAutoLoopActive
            val shouldCheckFresh = localStore.freshNumberCheckEnabled.value || checkLoopActive

            _autoCreateState.update {
                it.copy(
                    isAllocating = false,
                    isSwapping = false,
                    isAutoLoopActive = effectiveAuto,
                    isCheckingFresh = shouldCheckFresh,
                    isFreshVerified = false,
                    currentNumber = finalAllocated,
                    virtualIdentity = identity,
                    passwordUsed = password,
                    otpCode = finalAllocated.otp,
                    fullSmsMessage = finalAllocated.message,
                    attemptNumber = currentAttempt,
                    statusText = when {
                        shouldCheckFresh -> "Checking if ${finalAllocated.fullNumber} is fresh (no FB ID)..."
                        effectiveAuto -> "Auto-filling ${identity.fullName} & waiting OTP..."
                        else -> "Manual mode • Work with ${finalAllocated.fullNumber} & wait OTP"
                    },
                    isPollingOtp = true,
                    error = null
                )
            }

            onSessionReady(finalAllocated, identity, password, effectiveAuto, shouldCheckFresh)
            observeOrPollOtp(finalAllocated, sourcePanel = 0, onOtpReceived = onOtpReceived)
        }
    }

    private fun allocateAndPollSmsLytic(
        rangeItem: FacebookRangeItem,
        identity: VirtualIdentity,
        password: String,
        attempt: Int,
        runAutomation: Boolean,
        onSessionReady: (ArzenNumberData, VirtualIdentity, String, Boolean, Boolean) -> Unit,
        onOtpReceived: (otp: String, fullMsg: String, number: ArzenNumberData) -> Unit
    ) {
        otpPollingJob = viewModelScope.launch {
            var allocated: ArzenNumberData? = null
            var currentAttempt = attempt
            val freshCheckEnabled = localStore.freshNumberCheckEnabled.value

            for (retryIdx in 0 until 5) {
                val res = smsLyticApi.requestNumber(rangeItem.range)
                if (res.isFailure) {
                    val err = res.exceptionOrNull()
                    _autoCreateState.update {
                        it.copy(
                            isAllocating = false,
                            isSwapping = false,
                            isPollingOtp = false,
                            isCheckingFresh = false,
                            isAutoLoopActive = false,
                            statusText = "Source 2 number failed",
                            error = err?.message ?: "Source 2 number allocation failed"
                        )
                    }
                    return@launch
                }
                val slNum = res.getOrNull() ?: continue
                if (freshCheckEnabled && localStore.isNumberKnownUsed(slNum.noPlusNumber) && retryIdx < 4) {
                    currentAttempt++
                    _autoCreateState.update {
                        it.copy(statusText = "Source 2: Skipping used ${slNum.fullNumber} → Fetching fresh (#$currentAttempt)...")
                    }
                    delay(250L)
                    continue
                }
                allocated = ArzenNumberData(
                    id = slNum.id,
                    number = slNum.number,
                    fullNumber = slNum.fullNumber,
                    nationalNumber = slNum.noPlusNumber,
                    noPlusNumber = slNum.noPlusNumber,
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
                break
            }

            val finalAllocated = allocated ?: return@launch
            recordToHistory(finalAllocated, sourcePanel = 1)
            val effectiveAuto = runAutomation && _autoCreateState.value.isAutoLoopActive
            val shouldCheckFresh = localStore.freshNumberCheckEnabled.value || checkLoopActive

            _autoCreateState.update {
                it.copy(
                    isAllocating = false,
                    isSwapping = false,
                    isAutoLoopActive = effectiveAuto,
                    isCheckingFresh = shouldCheckFresh,
                    isFreshVerified = false,
                    currentNumber = finalAllocated,
                    virtualIdentity = identity,
                    passwordUsed = password,
                    otpCode = finalAllocated.otp,
                    fullSmsMessage = finalAllocated.message,
                    attemptNumber = currentAttempt,
                    statusText = when {
                        shouldCheckFresh -> "Source 2: Checking if ${finalAllocated.fullNumber} is fresh..."
                        effectiveAuto -> "Source 2: Auto-filling & waiting OTP for ${finalAllocated.fullNumber}..."
                        else -> "Source 2 Manual: Work with ${finalAllocated.fullNumber}"
                    },
                    isPollingOtp = true,
                    error = null
                )
            }

            onSessionReady(finalAllocated, identity, password, effectiveAuto, shouldCheckFresh)
            observeOrPollOtp(finalAllocated, sourcePanel = 1, onOtpReceived = onOtpReceived)
        }
    }

    private fun allocateAndPollCloud2009(
        rangeItem: FacebookRangeItem,
        identity: VirtualIdentity,
        password: String,
        attempt: Int,
        runAutomation: Boolean,
        onSessionReady: (ArzenNumberData, VirtualIdentity, String, Boolean, Boolean) -> Unit,
        onOtpReceived: (otp: String, fullMsg: String, number: ArzenNumberData) -> Unit
    ) {
        otpPollingJob = viewModelScope.launch {
            var allocated: ArzenNumberData? = null
            var currentAttempt = attempt
            val freshCheckEnabled = localStore.freshNumberCheckEnabled.value

            for (retryIdx in 0 until 5) {
                val res = cloud2009Api.requestNumber(rangeItem.range)
                if (res.isFailure) {
                    val err = res.exceptionOrNull()
                    _autoCreateState.update {
                        it.copy(
                            isAllocating = false,
                            isSwapping = false,
                            isPollingOtp = false,
                            isCheckingFresh = false,
                            isAutoLoopActive = false,
                            statusText = "Source 3 number failed",
                            error = err?.message ?: "Source 3 number allocation failed"
                        )
                    }
                    return@launch
                }
                val slNum = res.getOrNull() ?: continue
                if (freshCheckEnabled && localStore.isNumberKnownUsed(slNum.noPlusNumber) && retryIdx < 4) {
                    currentAttempt++
                    _autoCreateState.update {
                        it.copy(statusText = "Source 3: Skipping used ${slNum.fullNumber} → Fetching fresh (#$currentAttempt)...")
                    }
                    delay(250L)
                    continue
                }
                allocated = ArzenNumberData(
                    id = slNum.id,
                    number = slNum.number,
                    fullNumber = slNum.fullNumber,
                    nationalNumber = slNum.noPlusNumber,
                    noPlusNumber = slNum.noPlusNumber,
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
                break
            }

            val finalAllocated = allocated ?: return@launch
            recordToHistory(finalAllocated, sourcePanel = 2)
            val effectiveAuto = runAutomation && _autoCreateState.value.isAutoLoopActive
            val shouldCheckFresh = localStore.freshNumberCheckEnabled.value || checkLoopActive

            _autoCreateState.update {
                it.copy(
                    isAllocating = false,
                    isSwapping = false,
                    isAutoLoopActive = effectiveAuto,
                    isCheckingFresh = shouldCheckFresh,
                    isFreshVerified = false,
                    currentNumber = finalAllocated,
                    virtualIdentity = identity,
                    passwordUsed = password,
                    otpCode = finalAllocated.otp,
                    fullSmsMessage = finalAllocated.message,
                    attemptNumber = currentAttempt,
                    statusText = when {
                        shouldCheckFresh -> "Source 3: Checking if ${finalAllocated.fullNumber} is fresh..."
                        effectiveAuto -> "Source 3: Auto-filling & waiting OTP for ${finalAllocated.fullNumber}..."
                        else -> "Source 3 Manual: Work with ${finalAllocated.fullNumber}"
                    },
                    isPollingOtp = true,
                    error = null
                )
            }

            onSessionReady(finalAllocated, identity, password, effectiveAuto, shouldCheckFresh)
            observeOrPollOtp(finalAllocated, sourcePanel = 2, onOtpReceived = onOtpReceived)
        }
    }

    private suspend fun observeOrPollOtp(
        allocated: ArzenNumberData,
        sourcePanel: Int,
        onOtpReceived: (otp: String, fullMsg: String, number: ArzenNumberData) -> Unit
    ) {
        val ctx = appContext
        val serviceStarted = if (ctx != null) {
            OtpWatchService.startWatching(
                context = ctx,
                numberId = allocated.id,
                fullNumber = allocated.fullNumber,
                noPlusNumber = allocated.noPlusNumber,
                sourcePanel = sourcePanel,
                range = allocated.range,
                country = allocated.country,
                dial = allocated.dial
            )
        } else {
            false
        }
        if (!serviceStarted) {
            pollOtpLoop(allocated, sourcePanel = sourcePanel, isResendFastMode = false, onOtpReceived = onOtpReceived)
            return
        }
        val evt = OtpWatchService.liveOtpEvents.first {
            it.noPlusNumber == allocated.noPlusNumber && (it.otp.isNotBlank() || it.status.isNotBlank())
        }
        if (evt.otp.isNotBlank()) {
            val updated = allocated.copy(
                status = evt.status.ifBlank { "success" },
                otp = evt.otp,
                message = evt.message
            )
            recordToHistory(updated, sourcePanel = sourcePanel, otp = evt.otp, message = evt.message)
            _autoCreateState.update {
                it.copy(
                    currentNumber = updated,
                    otpCode = evt.otp,
                    fullSmsMessage = evt.message,
                    isPollingOtp = false,
                    isCheckingFresh = false,
                    isAutoLoopActive = false,
                    statusText = "OTP Ready & Copied: ${evt.otp} • Auto Create OFF"
                )
            }
            onOtpReceived(evt.otp, evt.message, updated)
        } else {
            _autoCreateState.update {
                it.copy(
                    isPollingOtp = false,
                    isCheckingFresh = false,
                    isAutoLoopActive = false,
                    statusText = "Number ${evt.status}"
                )
            }
        }
    }

    private suspend fun pollOtpLoop(
        allocated: ArzenNumberData,
        sourcePanel: Int,
        isResendFastMode: Boolean,
        onOtpReceived: (otp: String, fullMsg: String, number: ArzenNumberData) -> Unit
    ) {
        val startMs = System.currentTimeMillis()
        val maxWaitMs = 1_200_000L
        while (kotlinx.coroutines.currentCoroutineContext().isActive &&
            (System.currentTimeMillis() - startMs) < maxWaitMs
        ) {
            if (sourcePanel == 0) {
                val pollRes = arzenApi.pollNumberOtp(
                    numberId = allocated.id,
                    waitSeconds = if (isResendFastMode) 5 else 15
                )
                val updated = pollRes.getOrNull()
                if (updated != null) {
                    val extractedOtp = updated.otp.ifBlank {
                        Regex("""\b(\d{4,8})\b""").find(updated.message)?.groupValues?.getOrNull(1).orEmpty()
                    }
                    val smsKey = updated.latestSmsKey.ifBlank { "${extractedOtp}_${updated.message.take(24)}" }
                    val isNewOtp = extractedOtp.isNotBlank() &&
                        smsKey !in seenOtpKeys &&
                        "${extractedOtp}_${updated.message.take(24)}" !in seenOtpKeys &&
                        extractedOtp !in seenOtpKeys

                    if (isNewOtp) {
                        seenOtpKeys.add(smsKey)
                        seenOtpKeys.add("${extractedOtp}_${updated.message.take(24)}")
                        seenOtpKeys.add(extractedOtp)
                        recordToHistory(updated, sourcePanel = 0, otp = extractedOtp, message = updated.message)
                        _autoCreateState.update {
                            it.copy(
                                currentNumber = updated,
                                otpCode = extractedOtp,
                                fullSmsMessage = updated.message,
                                isPollingOtp = false,
                                isCheckingFresh = false,
                                isAutoLoopActive = false,
                                statusText = "OTP Ready: $extractedOtp • Auto Create OFF"
                            )
                        }
                        onOtpReceived(extractedOtp, updated.message, updated)
                        return
                    } else if (updated.status != "pending" && updated.status != "success" && !isResendFastMode) {
                        _autoCreateState.update {
                            it.copy(
                                currentNumber = updated,
                                isPollingOtp = false,
                                isCheckingFresh = false,
                                isAutoLoopActive = false,
                                statusText = "Number ${updated.status}"
                            )
                        }
                        return
                    } else {
                        delay(if (isResendFastMode) 600L else 400L)
                    }
                } else {
                    delay(700L)
                }
            } else {
                val pollRes = if (sourcePanel == 1) {
                    smsLyticApi.pollNumberOtp(
                        numberWithoutPlus = allocated.noPlusNumber,
                        waitSeconds = if (isResendFastMode) 12 else 18,
                        ignoreKeys = seenOtpKeys.toSet(),
                        minTimestampSec = resendRequestedAtSec
                    )
                } else {
                    cloud2009Api.pollNumberOtp(
                        numberWithoutPlus = allocated.noPlusNumber,
                        waitSeconds = if (isResendFastMode) 12 else 18,
                        ignoreKeys = seenOtpKeys.toSet(),
                        minTimestampSec = resendRequestedAtSec
                    )
                }
                val updatedSl = pollRes.getOrNull()
                if (updatedSl != null && updatedSl.otp.isNotBlank()) {
                    val key = updatedSl.smsKey.ifBlank { "${updatedSl.otp}_${updatedSl.message.take(24)}" }
                    seenOtpKeys.add(key)
                    seenOtpKeys.add("${updatedSl.otp}_${updatedSl.message.take(24)}")
                    seenOtpKeys.add(updatedSl.otp)
                    val updatedArzen = allocated.copy(
                        status = updatedSl.status,
                        otp = updatedSl.otp,
                        message = updatedSl.message
                    )
                    recordToHistory(updatedArzen, sourcePanel = sourcePanel, otp = updatedSl.otp, message = updatedSl.message)
                    _autoCreateState.update {
                        it.copy(
                            currentNumber = updatedArzen,
                            otpCode = updatedSl.otp,
                            fullSmsMessage = updatedSl.message,
                            isPollingOtp = false,
                            isCheckingFresh = false,
                            isAutoLoopActive = false,
                            statusText = "OTP Ready: ${updatedSl.otp} • Auto Create OFF"
                        )
                    }
                    onOtpReceived(updatedSl.otp, updatedSl.message, updatedArzen)
                    return
                } else {
                    delay(250L)
                }
            }
        }
    }

    fun cancelActiveNumber() {
        otpPollingJob?.cancel()
        otpPollingJob = null
        appContext?.let { OtpWatchService.stopWatching(it) }
        checkLoopActive = false
        lastSwappedNoPlusNumber = ""
        seenOtpKeys.clear()
        resendRequestedAtSec = 0L
        val state = _autoCreateState.value
        val activeNum = state.currentNumber
        _autoCreateState.value = AutoCreateSessionState(isActive = false, isAutoLoopActive = false)
        if (state.sourcePanel == 0 && activeNum != null && activeNum.status == "pending") {
            viewModelScope.launch {
                arzenApi.cancelNumber(activeNum.id)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        otpPollingJob?.cancel()
        consolePollingJob?.cancel()
        smsLyticConsolePollingJob?.cancel()
        cloud2009ConsolePollingJob?.cancel()
    }
}
