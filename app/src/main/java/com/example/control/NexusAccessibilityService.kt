package com.example.control

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.agent.ScrollDirection
import com.example.security.EmergencyStopController
import com.example.security.PrivacyRedactor
import java.lang.ref.WeakReference
import kotlin.coroutines.resume
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Native AccessibilityService for observing redacted screen UI hierarchies
 * and dispatching permitted gestures without root or ADB.
 */
class NexusAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instanceRef = WeakReference(this)
        _connected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString()
        if (!pkg.isNullOrBlank()) {
            _activePackage.value = pkg
        }
    }

    override fun onInterrupt() {
        // Immediate cooperative pause when interrupted by system
    }

    override fun onDestroy() {
        super.onDestroy()
        instanceRef = null
        _connected.value = false
    }

    private fun extractScreenObservation(redactSensitive: Boolean): ScreenObservation {
        val root = rootInActiveWindow
        val metrics = resources.displayMetrics
        val pkg = root?.packageName?.toString() ?: _activePackage.value
        val blocked = PrivacyRedactor.isProtectedSystemPackage(pkg)

        if (root == null || blocked) {
            return ScreenObservation(
                packageName = pkg,
                activityHint = if (blocked) "Protected OS / Security Screen" else "Unavailable",
                screenWidth = metrics.widthPixels,
                screenHeight = metrics.heightPixels,
                nodes = emptyList(),
                isDemoMode = false,
                isProtectedBlocked = blocked
            )
        }

        val collected = mutableListOf<UiNodeInfo>()
        traverseNode(root, collected, redactSensitive)
        return ScreenObservation(
            packageName = pkg,
            activityHint = root.window?.title?.toString() ?: pkg,
            screenWidth = metrics.widthPixels,
            screenHeight = metrics.heightPixels,
            nodes = collected,
            isDemoMode = false,
            isProtectedBlocked = false
        )
    }

    private fun traverseNode(
        node: AccessibilityNodeInfo,
        output: MutableList<UiNodeInfo>,
        redactSensitive: Boolean
    ) {
        if (output.size >= 85) return
        val rect = Rect()
        node.getBoundsInScreen(rect)
        val viewId = node.viewIdResourceName.orEmpty()
        val rawText = node.text?.toString()
        val rawDesc = node.contentDescription?.toString()
        val hint = node.hintText?.toString()
        val isSensitive = PrivacyRedactor.isSensitiveNode(node.isPassword, hint, rawDesc, viewId)

        val safeText = PrivacyRedactor.redactNodeText(
            rawText = rawText,
            isPassword = node.isPassword,
            hintText = hint,
            contentDescription = rawDesc,
            viewId = viewId,
            redactOtpAndPayments = redactSensitive
        )
        val safeDesc = PrivacyRedactor.redactNodeText(
            rawText = rawDesc,
            isPassword = node.isPassword,
            hintText = hint,
            contentDescription = rawDesc,
            viewId = viewId,
            redactOtpAndPayments = redactSensitive
        )

        val meaningful = node.isClickable || node.isEditable || node.isScrollable ||
            safeText.isNotBlank() || safeDesc.isNotBlank()

        if (meaningful && rect.width() > 0 && rect.height() > 0) {
            output.add(
                UiNodeInfo(
                    nodeId = "n_${output.size}",
                    className = node.className?.toString().orEmpty(),
                    text = safeText,
                    contentDescription = safeDesc,
                    viewId = viewId,
                    bounds = UiBounds(rect.left, rect.top, rect.right, rect.bottom),
                    isClickable = node.isClickable,
                    isEditable = node.isEditable,
                    isScrollable = node.isScrollable,
                    isEnabled = node.isEnabled,
                    isPasswordRedacted = isSensitive
                )
            )
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            traverseNode(child, output, redactSensitive)
        }
    }

    private suspend fun dispatchPathGesture(path: Path, durationMs: Long): ActionExecutionResult {
        if (EmergencyStopController.isStopped) {
            return ActionExecutionResult(false, "Gesture aborted", "Emergency Stop is active")
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs.coerceIn(40L, 2000L))
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return suspendCancellableCoroutine { cont ->
            val dispatched = dispatchGesture(
                gesture,
                object : GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        if (cont.isActive) {
                            cont.resume(ActionExecutionResult(true, "Gesture completed"))
                        }
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        if (cont.isActive) {
                            cont.resume(ActionExecutionResult(false, "Gesture cancelled", "System cancelled gesture"))
                        }
                    }
                },
                null
            )
            if (!dispatched && cont.isActive) {
                cont.resume(ActionExecutionResult(false, "Gesture rejected", "AccessibilityService failed to dispatch gesture"))
            }
        }
    }

    private fun performTextEntry(text: String, targetBounds: UiBounds?): ActionExecutionResult {
        if (EmergencyStopController.isStopped) {
            return ActionExecutionResult(false, "Typing aborted", "Emergency Stop is active")
        }
        val root = rootInActiveWindow ?: return ActionExecutionResult(false, "No active window", "Accessibility root unavailable")
        val targetNode = findEditableNode(root, targetBounds)
            ?: return ActionExecutionResult(false, "No editable field found", "No matching editable node")
        if (targetNode.isPassword) {
            return ActionExecutionResult(false, "Blocked credential input", "Password fields cannot be automated")
        }
        targetNode.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        val ok = targetNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        return if (ok) {
            ActionExecutionResult(true, "Entered text (${text.length} chars)")
        } else {
            ActionExecutionResult(false, "Failed to enter text", "ACTION_SET_TEXT returned false")
        }
    }

    private fun findEditableNode(root: AccessibilityNodeInfo, targetBounds: UiBounds?): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var fallbackFocused: AccessibilityNodeInfo? = null
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            if (current.isEditable) {
                if (targetBounds != null) {
                    val r = Rect()
                    current.getBoundsInScreen(r)
                    if (r.contains(targetBounds.centerX, targetBounds.centerY)) {
                        return current
                    }
                }
                if (current.isFocused || fallbackFocused == null) {
                    fallbackFocused = current
                }
            }
            for (i in 0 until current.childCount) {
                current.getChild(i)?.let { queue.add(it) }
            }
        }
        return fallbackFocused
    }

    companion object {
        private var instanceRef: WeakReference<NexusAccessibilityService>? = null

        private val _connected = MutableStateFlow(false)
        val connected: StateFlow<Boolean> = _connected.asStateFlow()

        private val _activePackage = MutableStateFlow("None")
        val activePackage: StateFlow<String> = _activePackage.asStateFlow()

        fun captureCurrentScreen(redactSensitive: Boolean): ScreenObservation {
            val svc = instanceRef?.get()
                ?: return ScreenObservation(
                    packageName = "unavailable",
                    activityHint = "Accessibility Service not enabled",
                    screenWidth = 1080,
                    screenHeight = 2400,
                    nodes = emptyList()
                )
            return svc.extractScreenObservation(redactSensitive)
        }

        suspend fun tapAt(x: Int, y: Int): ActionExecutionResult {
            val svc = instanceRef?.get()
                ?: return ActionExecutionResult(false, "Accessibility not connected", "Enable Accessibility Service in Control Center")
            val path = Path().apply { moveTo(x.toFloat(), y.toFloat()) }
            return svc.dispatchPathGesture(path, 85L)
        }

        suspend fun swipe(startX: Int, startY: Int, endX: Int, endY: Int, durationMs: Long): ActionExecutionResult {
            val svc = instanceRef?.get()
                ?: return ActionExecutionResult(false, "Accessibility not connected", "Enable Accessibility Service in Control Center")
            val path = Path().apply {
                moveTo(startX.toFloat(), startY.toFloat())
                lineTo(endX.toFloat(), endY.toFloat())
            }
            return svc.dispatchPathGesture(path, durationMs)
        }

        suspend fun scrollDirection(direction: ScrollDirection, width: Int, height: Int): ActionExecutionResult {
            val w = width.coerceAtLeast(720)
            val h = height.coerceAtLeast(1280)
            val cx = w / 2
            val cy = h / 2
            return when (direction) {
                ScrollDirection.DOWN -> swipe(cx, (h * 0.72f).toInt(), cx, (h * 0.28f).toInt(), 360L)
                ScrollDirection.UP -> swipe(cx, (h * 0.28f).toInt(), cx, (h * 0.72f).toInt(), 360L)
                ScrollDirection.LEFT -> swipe((w * 0.8f).toInt(), cy, (w * 0.2f).toInt(), cy, 320L)
                ScrollDirection.RIGHT -> swipe((w * 0.2f).toInt(), cy, (w * 0.8f).toInt(), cy, 320L)
            }
        }

        fun typeIntoFocusedOrBounds(text: String, bounds: UiBounds?): ActionExecutionResult {
            val svc = instanceRef?.get()
                ?: return ActionExecutionResult(false, "Accessibility not connected", "Enable Accessibility Service in Control Center")
            return svc.performTextEntry(text, bounds)
        }

        fun pressBack(): ActionExecutionResult {
            if (EmergencyStopController.isStopped) {
                return ActionExecutionResult(false, "Back aborted", "Emergency Stop is active")
            }
            val svc = instanceRef?.get()
                ?: return ActionExecutionResult(false, "Accessibility not connected", "Enable Accessibility Service in Control Center")
            val ok = svc.performGlobalAction(GLOBAL_ACTION_BACK)
            return ActionExecutionResult(ok, if (ok) "Pressed Back" else "Failed to press Back")
        }
    }
}
