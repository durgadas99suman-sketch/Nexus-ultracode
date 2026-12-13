package com.example.security

import java.util.Collections
import java.util.concurrent.CopyOnWriteArraySet
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.Call

data class EmergencyStopState(
    val isStopped: Boolean = false,
    val reason: String? = null,
    val triggeredAtMillis: Long? = null,
    val source: String? = null
)

/**
 * Local, AI-independent Emergency Stop controller.
 * Immediately cancels active agent coroutines, aborts in-flight HTTP/SSE calls,
 * clears queued actions, and blocks further automation until the user manually resets it.
 */
object EmergencyStopController {

    private val _state = MutableStateFlow(EmergencyStopState())
    val state: StateFlow<EmergencyStopState> = _state.asStateFlow()

    private val activeJobs = Collections.synchronizedSet(mutableSetOf<Job>())
    private val activeCalls = CopyOnWriteArraySet<Call>()
    private val stopListeners = CopyOnWriteArraySet<() -> Unit>()

    val isStopped: Boolean
        get() = _state.value.isStopped

    fun registerJob(job: Job) {
        if (isStopped) {
            job.cancel()
            return
        }
        activeJobs.add(job)
        job.invokeOnCompletion { activeJobs.remove(job) }
    }

    fun registerCall(call: Call) {
        if (isStopped) {
            call.cancel()
            return
        }
        activeCalls.add(call)
    }

    fun unregisterCall(call: Call) {
        activeCalls.remove(call)
    }

    fun addStopListener(listener: () -> Unit) {
        stopListeners.add(listener)
    }

    fun removeStopListener(listener: () -> Unit) {
        stopListeners.remove(listener)
    }

    fun triggerEmergencyStop(
        reason: String = "Manual Emergency Stop activated by user",
        source: String = "UI"
    ) {
        _state.value = EmergencyStopState(
            isStopped = true,
            reason = reason,
            triggeredAtMillis = System.currentTimeMillis(),
            source = source
        )

        synchronized(activeJobs) {
            activeJobs.toList().forEach { job ->
                runCatching { job.cancel() }
            }
            activeJobs.clear()
        }

        activeCalls.forEach { call ->
            runCatching { call.cancel() }
        }
        activeCalls.clear()

        stopListeners.forEach { listener ->
            runCatching { listener() }
        }
    }

    fun resetByUser() {
        _state.value = EmergencyStopState(isStopped = false)
    }
}
