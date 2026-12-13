package com.example

import com.example.agent.ActionValidator
import com.example.agent.AgentToolCall
import com.example.agent.ValidationResult
import com.example.control.ScreenObservation
import com.example.security.EmergencyStopController
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class EmergencyStopControllerTest {

    @Before
    fun setUp() {
        EmergencyStopController.resetByUser()
    }

    @After
    fun tearDown() {
        EmergencyStopController.resetByUser()
    }

    @Test
    fun `triggerEmergencyStop cancels active jobs, HTTP calls, notifies listeners, and blocks actions until reset`() {
        val scope = CoroutineScope(Dispatchers.Default)
        val job = scope.launch {
            CompletableDeferred<Unit>().await()
        }
        EmergencyStopController.registerJob(job)

        val client = OkHttpClient()
        val call = client.newCall(Request.Builder().url("https://example.com").build())
        EmergencyStopController.registerCall(call)

        var listenerCalled = false
        val listener: () -> Unit = { listenerCalled = true }
        EmergencyStopController.addStopListener(listener)

        EmergencyStopController.triggerEmergencyStop("Unit test emergency stop", "Test")

        assertTrue(EmergencyStopController.isStopped)
        assertTrue(job.isCancelled)
        assertTrue(call.isCanceled())
        assertTrue(listenerCalled)

        // Subsequent job registered while stopped must be cancelled immediately
        val blockedJob = Job()
        EmergencyStopController.registerJob(blockedJob)
        assertTrue(blockedJob.isCancelled)

        // ActionValidator must block all actions while stopped
        val validation = ActionValidator.validate(
            AgentToolCall.PressBack("go back"),
            ScreenObservation("com.demo", "Main", 1080, 2400, emptyList())
        )
        assertTrue(validation is ValidationResult.Blocked)

        // Manual user reset unlocks automation
        EmergencyStopController.resetByUser()
        assertFalse(EmergencyStopController.isStopped)

        EmergencyStopController.removeStopListener(listener)
    }
}
