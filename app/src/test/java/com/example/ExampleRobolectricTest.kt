package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun appLaunchesDirectlyToAssistantDashboardWithoutLogin() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Aaiyra", context.getString(R.string.app_name))

        composeRule.waitForIdle()
        composeRule.onNodeWithText("AAIYRA LIVE").assertIsDisplayed()
        composeRule.onNodeWithTag("prompt_text_field").assertIsDisplayed()
        composeRule.onNodeWithTag("send_or_mic_button").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_live_voice").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_sessions").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_owner_dashboard").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_voice_settings").assertIsDisplayed()

        // Ensure no login or signup screens exist
        composeRule.onNodeWithText("Sign in with Google").assertDoesNotExist()
        composeRule.onNodeWithText("Sign Out").assertDoesNotExist()
    }
}
