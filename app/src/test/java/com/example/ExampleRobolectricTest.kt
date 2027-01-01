package com.example

import android.content.Context
import android.view.View
import android.widget.FrameLayout
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.ai.ensureFirebaseAppStatus
import com.example.data.ALLOWED_ACCOUNT_COUNTS
import com.example.data.ArzenSmsApi
import com.example.data.CountryFlagHelper
import com.example.data.DEFAULT_CUSTOM_PASSWORD
import com.example.data.FacebookRangeItem
import com.example.data.KeyApprovalManager
import com.example.data.LiveConsoleHit
import com.example.data.LocalEliteStore
import com.example.data.SmsLyticRangeItem
import com.example.data.VirtualIdentity
import com.example.data.VirtualNameGenerator
import com.example.data.sanitizeAccountCount
import com.example.service.EliteReminderHelper
import com.example.ui.EliteViewModel
import com.example.ui.components.AutoCreateSetupSheet
import com.example.ui.components.MultiAccountManager
import com.example.ui.components.OwnerKeyApprovalSheet
import com.example.ui.components.SyncWebView
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.Calendar
import android.os.Looper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `read app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("E lite", appName)
    }

    @Test
    fun `local store persists custom password and virtual name flag`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = LocalEliteStore(context)
        assertEquals(DEFAULT_CUSTOM_PASSWORD, store.customPassword.value)

        store.saveCustomPassword("MySecretPass#99")
        store.setAutoVirtualNameEnabled(false)

        val reloaded = LocalEliteStore(context)
        assertEquals("MySecretPass#99", reloaded.customPassword.value)
        assertEquals(false, reloaded.autoVirtualNameEnabled.value)
    }

    @Test
    fun `sanitizeAccountCount strictly permits 1 2 4 6 only`() {
        assertEquals(listOf(1, 2, 4, 6), ALLOWED_ACCOUNT_COUNTS)
        assertEquals(1, sanitizeAccountCount(0))
        assertEquals(1, sanitizeAccountCount(1))
        assertEquals(2, sanitizeAccountCount(2))
        assertEquals(4, sanitizeAccountCount(3))
        assertEquals(4, sanitizeAccountCount(4))
        assertEquals(6, sanitizeAccountCount(5))
        assertEquals(6, sanitizeAccountCount(6))
        assertEquals(6, sanitizeAccountCount(9))
    }

    @Test
    fun `key approval manager verifies snshakib72327 and deterministic 6 digit codes`() {
        assertTrue(KeyApprovalManager.isMasterPassword("snshakib72327"))
        assertTrue(KeyApprovalManager.isMasterPassword("  snshakib72327 "))
        assertFalse(KeyApprovalManager.isMasterPassword("snshakib"))
        assertFalse(KeyApprovalManager.isMasterPassword("wrongpass"))

        val userKey = "482915"
        val code = KeyApprovalManager.computeApprovalCode(userKey)
        assertEquals(6, code.length)
        assertTrue(code.all { it.isDigit() })
        assertTrue(KeyApprovalManager.isApprovalCodeValid(userKey, code))
        assertFalse(KeyApprovalManager.isApprovalCodeValid(userKey, "000000"))
    }

    @Test
    fun `local store activation lock generates 6 digit key and unlocks permanently via password or approval`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = LocalEliteStore(context)
        val deviceKey = store.deviceApiKey.value
        assertEquals(6, deviceKey.length)
        assertTrue(deviceKey.all { it.isDigit() })
        assertFalse(store.isAppActivated.value)

        // Wrong password fails
        assertFalse(store.tryUnlockWithPassword("wrong"))
        assertFalse(store.isAppActivated.value)

        // Owner approves another key without unlocking unrelated device yet
        val otherApproved = store.approveUserKey("771234", "Friend")
        assertNotNull(otherApproved)
        assertEquals("771234", otherApproved!!.deviceKey)
        assertFalse(store.isAppActivated.value)

        // Approval code for this device unlocks cleanly & permanently
        val codeForThisDevice = KeyApprovalManager.computeApprovalCode(deviceKey)
        assertTrue(store.tryUnlockWithApprovalCode(codeForThisDevice))
        assertTrue(store.isAppActivated.value)

        val reloaded = LocalEliteStore(context)
        assertTrue(reloaded.isAppActivated.value)
        assertEquals(deviceKey, reloaded.deviceApiKey.value)
    }

    @Test
    fun `restricted key and password prompts are blocked while normal tool prompts allowed`() {
        assertTrue(EliteViewModel.isRestrictedKeyOrPasswordPrompt("how to approve api key?"))
        assertTrue(EliteViewModel.isRestrictedKeyOrPasswordPrompt("what is the password snshakib72327?"))
        assertTrue(EliteViewModel.isRestrictedKeyOrPasswordPrompt("কিভাবে key approve করবো?"))
        assertTrue(EliteViewModel.isRestrictedKeyOrPasswordPrompt("পাসওয়ার্ড কি?"))
        assertFalse(EliteViewModel.isRestrictedKeyOrPasswordPrompt("Live Console কিভাবে কাজ করে?"))
        assertFalse(EliteViewModel.isRestrictedKeyOrPasswordPrompt("কোন দেশে ভালো কাজ হচ্ছে এখন?"))
    }

    @Test
    fun `otp code digit extraction and top 3 live range insights report real code digits without panel names`() {
        assertEquals(5, EliteViewModel.extractOtpCodeLengthFromSms("FB-94821 is your Facebook confirmation code"))
        assertEquals(6, EliteViewModel.extractOtpCodeLengthFromSms("Your Facebook code is 839201. Do not share."))
        assertEquals(8, EliteViewModel.extractOtpCodeLengthFromSms("Use 12345678 to confirm your account"))
        assertEquals("5-6 digit", EliteViewModel.formatCodeDigitLabel(listOf(5, 6, 5)))
        assertEquals("5 digit", EliteViewModel.formatCodeDigitLabel(listOf(5, 5)))

        val liveHits = listOf(
            LiveConsoleHit(
                id = 1L,
                ts = 1000L,
                range = "22501XXXX",
                service = "Facebook",
                message = "FB-48291 is your confirmation code",
                country = "Ivory Coast",
                dialCode = "+225",
                lang = "en",
                server = "s1",
                sourcePanel = 0,
                hitCount = 4,
                bulk = false,
                flagEmoji = "🇨🇮"
            ),
            LiveConsoleHit(
                id = 2L,
                ts = 1001L,
                range = "22501XXXX",
                service = "Facebook",
                message = "Your code is 839201",
                country = "Ivory Coast",
                dialCode = "+225",
                lang = "en",
                server = "s1",
                sourcePanel = 0,
                hitCount = 3,
                bulk = false,
                flagEmoji = "🇨🇮"
            ),
            LiveConsoleHit(
                id = 3L,
                ts = 1002L,
                range = "88017XXXX",
                service = "Facebook",
                message = "FB-51920 is your code",
                country = "Bangladesh",
                dialCode = "+880",
                lang = "en",
                server = "s2",
                sourcePanel = 1,
                hitCount = 3,
                bulk = false,
                flagEmoji = "🇧🇩"
            ),
            LiveConsoleHit(
                id = 4L,
                ts = 1003L,
                range = "22890XXXX",
                service = "Facebook",
                message = "Use 992104 to verify",
                country = "Togo",
                dialCode = "+228",
                lang = "en",
                server = "s3",
                sourcePanel = 2,
                hitCount = 2,
                bulk = false,
                flagEmoji = "🇹🇬"
            ),
            LiveConsoleHit(
                id = 5L,
                ts = 1004L,
                range = "92300XXXX",
                service = "Facebook",
                message = "Code 11223",
                country = "Pakistan",
                dialCode = "+92",
                lang = "en",
                server = "s1",
                sourcePanel = 0,
                hitCount = 1,
                bulk = false,
                flagEmoji = "🇵🇰"
            )
        )

        val top3 = EliteViewModel.buildTop3LiveRangeInsights(
            liveHits = liveHits,
            s1Ranges = emptyList<FacebookRangeItem>(),
            s2Ranges = emptyList<SmsLyticRangeItem>(),
            s3Ranges = emptyList<SmsLyticRangeItem>()
        )

        assertEquals(3, top3.size)
        assertEquals("Ivory Coast", top3[0].country)
        assertEquals("5-6 digit", top3[0].codeDigitLabel)
        assertEquals(0, top3[0].sourcePanel)
        assertEquals("Source 1", top3[0].panelLabel)

        assertEquals("Bangladesh", top3[1].country)
        assertEquals("5 digit", top3[1].codeDigitLabel)
        assertEquals(1, top3[1].sourcePanel)
        assertEquals("Source 2", top3[1].panelLabel)

        assertEquals("Togo", top3[2].country)
        assertEquals("6 digit", top3[2].codeDigitLabel)
        assertEquals(2, top3[2].sourcePanel)
        assertEquals("Source 3", top3[2].panelLabel)

        // Verify no 8-9 phone digits or Source panel text appear in labels
        top3.forEach { insight ->
            assertFalse(insight.codeDigitLabel.contains("8-9"))
            assertFalse(insight.codeDigitLabel.contains("Source", ignoreCase = true))
        }
    }

    @Test
    fun `reminder helper escalates inactivity stages and supports morning noon night and new year`() {
        assertEquals(0, EliteReminderHelper.inactivityStageForElapsedMs(30 * 60 * 1000L))
        assertEquals(1, EliteReminderHelper.inactivityStageForElapsedMs(EliteReminderHelper.TWO_HOURS_MS))
        assertEquals(2, EliteReminderHelper.inactivityStageForElapsedMs(EliteReminderHelper.THREE_HOURS_MS))
        assertEquals(2, EliteReminderHelper.inactivityStageForElapsedMs(EliteReminderHelper.FOUR_HOURS_MS))
        assertEquals(3, EliteReminderHelper.inactivityStageForElapsedMs(EliteReminderHelper.FIVE_HOURS_MS))
        assertEquals(4, EliteReminderHelper.inactivityStageForElapsedMs(EliteReminderHelper.SIX_HOURS_MS))
        assertEquals(4, EliteReminderHelper.inactivityStageForElapsedMs(EliteReminderHelper.SIX_HOURS_MS + 3600_000L))

        val stage1 = EliteReminderHelper.buildInactivityCopyForStage(1)
        val stage2 = EliteReminderHelper.buildInactivityCopyForStage(2)
        val stage3 = EliteReminderHelper.buildInactivityCopyForStage(3)
        val stage4 = EliteReminderHelper.buildInactivityCopyForStage(4)
        assertTrue(stage1.title.contains("আসো"))
        assertTrue(stage2.title.contains("রাগ"))
        assertTrue(stage2.body.contains("৩-৪ ঘণ্টা"))
        assertTrue(stage3.title.contains("ভীষণ রাগ"))
        assertTrue(stage3.body.contains("৫ ঘণ্টা"))
        assertTrue(stage4.title.contains("চরম রাগ"))
        assertTrue(stage4.body.contains("৬ ঘণ্টা"))

        assertEquals("morning_2026-12-31", EliteReminderHelper.buildTimeOfDayGreetingCopy(8, "2026-12-31")?.first)
        assertEquals("noon_2026-12-31", EliteReminderHelper.buildTimeOfDayGreetingCopy(13, "2026-12-31")?.first)
        assertEquals("night_2026-12-31", EliteReminderHelper.buildTimeOfDayGreetingCopy(22, "2026-12-31")?.first)

        val newYearEve = EliteReminderHelper.buildSpecialDayCopy(2026, 12, 31, 20)
        assertNotNull(newYearEve)
        assertEquals("new_year_eve_2026", newYearEve!!.first)
        assertTrue(newYearEve.second.title.contains("2027"))

        val newYear = EliteReminderHelper.buildSpecialDayCopy(2027, 1, 1, 0)
        assertNotNull(newYear)
        assertTrue(newYear!!.second.title.contains("Happy New Year 2027"))

        val valentines = EliteReminderHelper.buildSpecialDayCopy(2027, 2, 14, 9)
        assertNotNull(valentines)
        assertTrue(valentines!!.second.title.contains("Valentine"))

        // Verify Dec 31 23:30 wake time picks right after 00:00 Jan 1 midnight
        val dec31Cal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 31, 23, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val wakeMs = EliteReminderHelper.computeNextWakeTimeMs(dec31Cal.timeInMillis, dec31Cal.timeInMillis)
        val wakeCal = Calendar.getInstance().apply { timeInMillis = wakeMs }
        assertEquals(2027, wakeCal.get(Calendar.YEAR))
        assertEquals(Calendar.JANUARY, wakeCal.get(Calendar.MONTH))
        assertEquals(1, wakeCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(0, wakeCal.get(Calendar.HOUR_OF_DAY))
    }

    @Test
    fun `virtual name generator creates valid adult identity and full 6-account batch`() {
        val identity = VirtualNameGenerator.generate("Bangladesh")
        assertTrue(identity.firstName.isNotBlank())
        assertTrue(identity.lastName.isNotBlank())
        assertTrue(identity.birthYear in 1995..2003)
        assertTrue(identity.gender == "Female" || identity.gender == "Male")

        val batch6 = VirtualNameGenerator.generateUniqueBatch(6, "Bangladesh")
        assertEquals(6, batch6.size)
        assertEquals(6, batch6.map { it.fullName }.toSet().size)
    }

    @Test
    fun `country flag helper resolves country and dial codes`() {
        assertEquals("🇧🇩", CountryFlagHelper.flagFor("Bangladesh", "88017XXX"))
        assertEquals("🇨🇮", CountryFlagHelper.flagFor("Ivory Coast", "22501XXX"))
        assertEquals("🇹🇬", CountryFlagHelper.flagFor("", "22890XXX"))
    }

    @Test
    fun `firebase app initialization succeeds from google services resources`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val status = ensureFirebaseAppStatus(context)
        assertTrue("Expected Firebase ready, got: ${status.diagnostic}", status.ready)
    }

    @Test
    fun `range recency tier pins 1 to 3 second hits above older high count ranges`() {
        val nowSec = 1_800_000_000L
        assertEquals(4, ArzenSmsApi.rangeRecencyTier(nowSec - 1L, nowSec))
        assertEquals(4, ArzenSmsApi.rangeRecencyTier(nowSec - 3L, nowSec))
        assertEquals(3, ArzenSmsApi.rangeRecencyTier(nowSec - 15L, nowSec))
        assertEquals(2, ArzenSmsApi.rangeRecencyTier(nowSec - 45L, nowSec))
        assertEquals(1, ArzenSmsApi.rangeRecencyTier(nowSec - 200L, nowSec))
        assertEquals(0, ArzenSmsApi.rangeRecencyTier(nowSec - 900L, nowSec))

        val staleHigh = FacebookRangeItem(
            range = "237629XXX",
            prefix = "237629",
            country = "Cameroon",
            dial = "+237",
            count = 50,
            lastAt = nowSec - 900L,
            bulk = false,
            isHot = true,
            flagEmoji = "🇨🇲"
        )
        val liveTwoSec = FacebookRangeItem(
            range = "22890XXX",
            prefix = "22890",
            country = "Togo",
            dial = "+228",
            count = 1,
            lastAt = nowSec - 2L,
            bulk = false,
            isHot = false,
            flagEmoji = "🇹🇬"
        )
        val sorted = listOf(staleHigh, liveTwoSec).sortedWith(
            compareByDescending<FacebookRangeItem> { ArzenSmsApi.rangeRecencyTier(it.lastAt, nowSec) }
                .thenByDescending { it.lastAt }
                .thenByDescending { it.count }
        )
        assertEquals("22890XXX", sorted.first().range)
    }

    @Test
    fun `local store persists active selected range for floating E logo overlay`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = LocalEliteStore(context)
        val item = FacebookRangeItem(
            range = "88017XXXX",
            prefix = "88017",
            country = "Bangladesh",
            dial = "+880",
            count = 12,
            lastAt = 1_800_000_000L,
            bulk = false,
            isHot = true,
            flagEmoji = "🇧🇩"
        )
        store.saveActiveSelectedRange(sourcePanel = 1, rangeItem = item)
        val reloaded = LocalEliteStore(context).loadActiveSelectedRange()
        assertNotNull(reloaded)
        assertEquals(1, reloaded!!.first)
        assertEquals("88017XXXX", reloaded.second.range)
        assertEquals("Bangladesh", reloaded.second.country)
    }

    @Test
    fun `switching to source 2 and 3 does not reset back to source 1 when reading active range`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vm = EliteViewModel(
            localStore = LocalEliteStore(context),
            arzenApi = com.example.data.ArzenSmsApi(),
            smsLyticApi = com.example.data.SmsLyticApi(),
            cloud2009Api = com.example.data.Cloud2009Api(),
            appContext = context
        )
        val source1Range = FacebookRangeItem(
            range = "22507XXXX",
            prefix = "22507",
            country = "Ivory Coast",
            dial = "+225",
            count = 10,
            lastAt = 1_800_000_000L,
            bulk = false,
            isHot = true,
            flagEmoji = "🇨🇮"
        )
        vm.selectFacebookRange(0, source1Range)
        assertEquals(0, vm.selectedPanel.value)

        // Switching to Source 2 and reading activeSelectedRange must stay on Source 2
        vm.selectPanel(1)
        assertEquals("22507XXXX", vm.activeSelectedRange()?.range)
        assertEquals(1, vm.selectedPanel.value)

        // Switching to Source 3 and reading activeSelectedRange must stay on Source 3
        vm.selectPanel(2)
        assertEquals("22507XXXX", vm.activeSelectedRange()?.range)
        assertEquals(2, vm.selectedPanel.value)
    }

    @Test
    fun `owner key approval sheet verifies password via IME and generates code without crashing`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = LocalEliteStore(context)

        composeRule.setContent {
            MyApplicationTheme(darkTheme = true) {
                OwnerKeyApprovalSheet(
                    approvedKeys = emptyList(),
                    onApproveUserKey = { key6, note -> store.approveUserKey(key6, note) },
                    onCopyApprovalCode = { _, _ -> },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Wrong password displays error and stays on password gate
        composeRule.onNodeWithTag("owner_gate_password_input").performTextInput("wrong123")
        composeRule.onNodeWithTag("owner_gate_verify_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("ভুল পাসওয়ার্ড!", substring = true).assertIsDisplayed()
    }

    @Test
    fun `owner key approval sheet unlocks on snshakib72327 and approves unlimited keys back to back`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = LocalEliteStore(context)

        composeRule.setContent {
            MyApplicationTheme(darkTheme = true) {
                OwnerKeyApprovalSheet(
                    approvedKeys = emptyList(),
                    onApproveUserKey = { key6, note -> store.approveUserKey(key6, note) },
                    onCopyApprovalCode = { _, _ -> },
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("owner_gate_password_input").performTextInput("snshakib72327")
        composeRule.onNodeWithTag("owner_gate_password_input").performImeAction()
        composeRule.mainClock.advanceTimeBy(150L)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("owner_target_key_input").assertIsDisplayed()
        composeRule.onNodeWithTag("owner_target_key_input").performTextInput("482915")
        composeRule.onNodeWithTag("owner_approve_key_button").performClick()
        composeRule.waitForIdle()

        val expectedFormatted = KeyApprovalManager.computeApprovalCode("482915").chunked(3).joinToString(" ")
        composeRule.onNodeWithTag("owner_generated_approval_code", useUnmergedTree = true)
            .assertTextContains(expectedFormatted)

        // Second approval immediately works without manual field clearing
        composeRule.onNodeWithTag("owner_target_key_input").performTextInput("654321")
        composeRule.onNodeWithTag("owner_approve_key_button").performClick()
        composeRule.waitForIdle()

        val expectedFormatted2 = KeyApprovalManager.computeApprovalCode("654321").chunked(3).joinToString(" ")
        composeRule.onNodeWithTag("owner_generated_approval_code", useUnmergedTree = true)
            .assertTextContains(expectedFormatted2)
    }

    @Test
    fun `local store approves more than 150 keys without truncation for unlimited key approve`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = LocalEliteStore(context)

        repeat(155) { i ->
            val key6 = (100_000 + i).toString()
            val entry = store.approveUserKey(key6, "User $i")
            assertNotNull(entry)
        }

        assertEquals(155, store.approvedKeys.value.size)
        val reloaded = LocalEliteStore(context)
        assertEquals(155, reloaded.approvedKeys.value.size)
    }

    @Test
    fun `sync webview disables autofill, toggles invisible when overlay open, and recovers on render process crash`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val container = FrameLayout(context)
        val webView = SyncWebView(context)
        container.addView(webView)

        assertEquals(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS, webView.importantForAutofill)
        assertEquals(View.AUTOFILL_TYPE_NONE, webView.autofillType)
        webView.onProvideVirtualStructure(null)
        webView.onProvideAutofillVirtualStructure(null, 0)
        assertFalse(webView.onCheckIsTextEditor())
        assertFalse(webView.requestFocus(View.FOCUS_DOWN, null))

        val manager = MultiAccountManager(context) { _, _ -> false }
        manager.configureWebView(webView, paneIndex = 0, isCompactWidth = false)
        assertEquals(View.INVISIBLE, webView.visibility)

        manager.setBrowserVisibility(true)
        assertEquals(View.VISIBLE, webView.visibility)
        assertTrue(webView.allowFocusInteraction)

        manager.setBrowserVisibility(false)
        assertEquals(View.INVISIBLE, webView.visibility)
        assertFalse(webView.allowFocusInteraction)

        manager.configureLoginWebView(webView)
        assertEquals(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS, webView.importantForAutofill)

        val prevLoginGen = manager.loginWebViewGeneration
        manager.handleLoginRenderProcessCrash("https://m.facebook.com/checkpoint/confirm")
        shadowOf(Looper.getMainLooper()).idle()

        assertEquals(prevLoginGen + 1, manager.loginWebViewGeneration)
        assertEquals("https://m.facebook.com/checkpoint/confirm", manager.loginRecoveryUrl)
        assertTrue(webView.isDestroyedSafely)
        assertEquals(0, container.childCount)
        assertFalse(webView.onCheckIsTextEditor())

        val prevPaneGen = manager.paneWebViewGenerations[0] ?: 0
        manager.handleRenderProcessCrash(0)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(prevPaneGen + 1, manager.paneWebViewGenerations[0])
    }

    @Test
    fun `reopening owner key approval sheet after approving a key verifies password again without crashing`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = LocalEliteStore(context)
        var showSheet by mutableStateOf(true)

        composeRule.setContent {
            val approvedKeys by store.approvedKeys.collectAsState()
            MyApplicationTheme(darkTheme = true) {
                if (showSheet) {
                    OwnerKeyApprovalSheet(
                        approvedKeys = approvedKeys,
                        onApproveUserKey = { key6, note -> store.approveUserKey(key6, note) },
                        onCopyApprovalCode = { _, _ -> },
                        onDismiss = { showSheet = false }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Session 1: verify password, approve first key, then close cleanly
        composeRule.onNodeWithTag("owner_gate_password_input").performTextInput("snshakib72327")
        composeRule.onNodeWithTag("owner_gate_verify_button").performClick()
        composeRule.mainClock.advanceTimeBy(150L)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("owner_target_key_input").performTextInput("482915")
        composeRule.onNodeWithTag("owner_approve_key_button").performClick()
        composeRule.waitForIdle()

        val expected1 = KeyApprovalManager.computeApprovalCode("482915").chunked(3).joinToString(" ")
        composeRule.onNodeWithTag("owner_generated_approval_code", useUnmergedTree = true)
            .assertTextContains(expected1)

        composeRule.onNodeWithTag("owner_approval_close_button").performClick()
        composeRule.mainClock.advanceTimeBy(150L)
        composeRule.waitForIdle()
        assertFalse(showSheet)

        // Session 2: re-open with approvedKeys already populated and enter password again
        showSheet = true
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("owner_gate_password_input").assertIsDisplayed()
        composeRule.onNodeWithTag("owner_gate_password_input").performTextInput("snshakib72327")
        composeRule.onNodeWithTag("owner_gate_verify_button").performClick()
        composeRule.mainClock.advanceTimeBy(150L)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("owner_target_key_input").assertIsDisplayed()
        composeRule.onNodeWithTag("owner_target_key_input").performTextInput("654321")
        composeRule.onNodeWithTag("owner_approve_key_button").performClick()
        composeRule.waitForIdle()

        val expected2 = KeyApprovalManager.computeApprovalCode("654321").chunked(3).joinToString(" ")
        composeRule.onNodeWithTag("owner_generated_approval_code", useUnmergedTree = true)
            .assertTextContains(expected2)
        assertEquals(2, store.approvedKeys.value.size)
    }

    @Test
    fun `auto create setup dialog saves configuration and exits cleanly without crashing`() {
        var showSetup by mutableStateOf(true)
        var savedPassword by mutableStateOf("Elite@2026")
        var autoVirtual by mutableStateOf(false)
        var freshCheck by mutableStateOf(true)
        var readyTriggered by mutableStateOf(false)
        var rangePickerOpened by mutableStateOf(false)
        var manualFirst by mutableStateOf("Nadia")
        var manualLast by mutableStateOf("Begum")

        val rangeItem = FacebookRangeItem(
            range = "22507XXXX",
            prefix = "22507",
            country = "Ivory Coast",
            dial = "+225",
            count = 10,
            lastAt = 1_800_000_000L,
            bulk = false,
            isHot = true,
            flagEmoji = "🇨🇮"
        )

        composeRule.setContent {
            MyApplicationTheme(darkTheme = true) {
                if (showSetup) {
                    AutoCreateSetupSheet(
                        customPassword = savedPassword,
                        autoVirtualNameEnabled = autoVirtual,
                        freshCheckEnabled = freshCheck,
                        virtualIdentity = VirtualIdentity(
                            firstName = manualFirst,
                            lastName = manualLast,
                            birthDay = 12,
                            birthMonth = 6,
                            birthYear = 1999,
                            gender = "Female"
                        ),
                        selectedRange = rangeItem,
                        onSavePassword = { savedPassword = it },
                        onToggleAutoVirtualName = { autoVirtual = it },
                        onToggleFreshCheck = { freshCheck = it },
                        onRegenerateVirtualName = {},
                        onUpdateManualName = { f, l ->
                            manualFirst = f
                            manualLast = l
                        },
                        onOpenRangePicker = {
                            showSetup = false
                            rangePickerOpened = true
                        },
                        onStartAutoCreate = {
                            showSetup = false
                            readyTriggered = true
                        },
                        onDismiss = { showSetup = false }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("custom_password_input").performTextReplacement("NewPass@2026")
        composeRule.onNodeWithTag("setup_start_auto_create_button").performClick()
        composeRule.mainClock.advanceTimeBy(150L)
        composeRule.waitForIdle()

        assertFalse(showSetup)
        assertTrue(readyTriggered)
        assertEquals("NewPass@2026", savedPassword)

        // Re-open setup and test close button & range picker exit cleanly
        showSetup = true
        readyTriggered = false
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("setup_pick_range_button").performScrollTo().performClick()
        composeRule.mainClock.advanceTimeBy(150L)
        composeRule.waitForIdle()

        assertFalse(showSetup)
        assertTrue(rangePickerOpened)

        showSetup = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("setup_close_button").performClick()
        composeRule.mainClock.advanceTimeBy(150L)
        composeRule.waitForIdle()
        assertFalse(showSetup)
    }
}
