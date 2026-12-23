package com.example.phonecontrol

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.ui.theme.ItachiTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PhoneControlConsentUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun consentDialogRequiresAcknowledgementBeforeAccepting() {
        var accepted = false
        composeRule.setContent {
            ItachiTheme(darkTheme = true) {
                PhoneControlConsentDialog(
                    onAccept = { accepted = true },
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithTag("phone_control_consent_accept_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("phone_control_consent_checkbox").performScrollTo().performClick()
        composeRule.onNodeWithTag("phone_control_consent_accept_button").performScrollTo().assertIsEnabled().performClick()
        composeRule.waitForIdle()
        assertTrue(accepted)
    }
}
