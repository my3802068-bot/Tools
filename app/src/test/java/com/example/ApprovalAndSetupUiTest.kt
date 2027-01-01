package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.ApprovedKeyEntry
import com.example.data.KeyApprovalManager
import com.example.data.LocalEliteStore
import com.example.data.VirtualIdentity
import com.example.ui.components.AutoCreateSetupSheet
import com.example.ui.components.OwnerKeyApprovalSheet
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ApprovalAndSetupUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `local store approves unlimited api keys beyond 100 and deduplicates`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = LocalEliteStore(context)

        val totalKeys = 160
        for (i in 0 until totalKeys) {
            val key6 = (200_000 + i).toString()
            val entry = store.approveUserKey(key6, "User $i")
            assertNotNull(entry)
        }
        // Re-approve an existing key with an updated note; count must remain 160 (no dupes)
        val duplicateUpdated = store.approveUserKey("200010", "Updated Note")
        assertNotNull(duplicateUpdated)

        assertEquals(totalKeys, store.approvedKeys.value.size)
        val reloaded = LocalEliteStore(context)
        assertEquals(totalKeys, reloaded.approvedKeys.value.size)
        assertEquals(
            "Updated Note",
            reloaded.approvedKeys.value.first { it.deviceKey == "200010" }.note
        )
    }

    @Test
    fun `owner key approval sheet unlocks with master password handles duplicates and approves keys`() {
        val seedEntries = buildList {
            for (i in 0 until 130) {
                val k = (300_000 + i).toString()
                add(ApprovedKeyEntry(k, KeyApprovalManager.computeApprovalCode(k), 1000L + i, "U$i"))
            }
            // Inject deliberate duplicate key to prove LazyColumn never crashes
            add(ApprovedKeyEntry("300005", KeyApprovalManager.computeApprovalCode("300005"), 9999L, "Dup"))
        }

        var approvedList = seedEntries
        var lastDismissed = false

        composeRule.setContent {
            MyApplicationTheme(darkTheme = true) {
                OwnerKeyApprovalSheet(
                    approvedKeys = approvedList,
                    onApproveUserKey = { key6, note ->
                        val entry = ApprovedKeyEntry(
                            deviceKey = key6,
                            approvalCode = KeyApprovalManager.computeApprovalCode(key6),
                            approvedAtMs = System.currentTimeMillis(),
                            note = note
                        )
                        approvedList = listOf(entry) + approvedList
                        entry
                    },
                    onCopyApprovalCode = { _, _ -> },
                    onDismiss = { lastDismissed = true }
                )
            }
        }

        composeRule.onNodeWithTag("owner_gate_password_input")
            .performTextInput(KeyApprovalManager.MASTER_PASSWORD)
        composeRule.onNodeWithTag("owner_gate_verify_button").performClick()

        composeRule.mainClock.advanceTimeBy(200L)
        composeRule.waitForIdle()

        // Verify transition succeeded cleanly with deduplicated count (130) and Unlimited badge
        composeRule.onNodeWithText("Approved Keys (130)").assertIsDisplayed()
        composeRule.onNodeWithText("Unlimited").assertIsDisplayed()

        // Approve a new 6-digit key
        composeRule.onNodeWithTag("owner_target_key_input").performTextInput("987654")
        composeRule.onNodeWithTag("owner_approve_key_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("owner_generated_approval_code", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("Key 987654 Approved!", useUnmergedTree = true).assertIsDisplayed()

        // Close safely after deferred keyboard hide
        composeRule.onNodeWithTag("owner_approval_close_button").performClick()
        composeRule.mainClock.advanceTimeBy(200L)
        composeRule.waitForIdle()
        assertTrue(lastDismissed)
    }

    @Test
    fun `auto create setup sheet saves custom password and closes cleanly`() {
        var savedPassword = ""
        var dismissed = false

        composeRule.setContent {
            MyApplicationTheme(darkTheme = true) {
                AutoCreateSetupSheet(
                    customPassword = "OldPassword1",
                    autoVirtualNameEnabled = true,
                    freshCheckEnabled = true,
                    virtualIdentity = VirtualIdentity("Amina", "Rahman", 12, 5, 1999, "Female"),
                    selectedRange = null,
                    onSavePassword = { savedPassword = it },
                    onToggleAutoVirtualName = {},
                    onToggleFreshCheck = {},
                    onRegenerateVirtualName = {},
                    onUpdateManualName = { _, _ -> },
                    onOpenRangePicker = {},
                    onStartAutoCreate = {},
                    onDismiss = { dismissed = true }
                )
            }
        }

        composeRule.onNodeWithTag("custom_password_input").performTextClearance()
        composeRule.onNodeWithTag("custom_password_input").performTextInput("NewPass@2027")
        composeRule.onNodeWithTag("save_custom_password_button").performClick()
        composeRule.waitForIdle()
        assertEquals("NewPass@2027", savedPassword)

        composeRule.onNodeWithTag("setup_close_button").performClick()
        composeRule.mainClock.advanceTimeBy(200L)
        composeRule.waitForIdle()
        assertTrue(dismissed)
    }
}
