package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.security.EmergencyStopController
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NexusRobolectricUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun setUp() {
        EmergencyStopController.resetByUser()
    }

    @After
    fun tearDown() {
        EmergencyStopController.resetByUser()
    }

    @Test
    fun `persistent emergency stop button activates and resets cleanly`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("emergency_stop_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertTrue(EmergencyStopController.isStopped)
        composeRule.onNodeWithTag("reset_emergency_stop_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertFalse(EmergencyStopController.isStopped)
        composeRule.onNodeWithTag("emergency_stop_button").assertIsDisplayed()
    }

    @Test
    fun `bottom navigation switches across all five operator sections`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_control").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("control_center_list").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_models").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("model_hub_list").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_tasks").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("task_manager_list").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_list").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_home").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_prompt_input").assertIsDisplayed()
    }
}
