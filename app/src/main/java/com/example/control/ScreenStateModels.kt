package com.example.control

data class UiBounds(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val centerX: Int get() = (left + right) / 2
    val centerY: Int get() = (top + bottom) / 2
    val width: Int get() = (right - left).coerceAtLeast(0)
    val height: Int get() = (bottom - top).coerceAtLeast(0)
}

data class UiNodeInfo(
    val nodeId: String,
    val className: String,
    val text: String,
    val contentDescription: String,
    val viewId: String,
    val bounds: UiBounds,
    val isClickable: Boolean,
    val isEditable: Boolean,
    val isScrollable: Boolean,
    val isEnabled: Boolean,
    val isPasswordRedacted: Boolean = false
) {
    fun primaryLabel(): String = when {
        text.isNotBlank() -> text
        contentDescription.isNotBlank() -> contentDescription
        viewId.isNotBlank() -> viewId.substringAfterLast('/')
        else -> className.substringAfterLast('.')
    }
}

data class ScreenObservation(
    val packageName: String,
    val activityHint: String,
    val screenWidth: Int,
    val screenHeight: Int,
    val nodes: List<UiNodeInfo>,
    val screenshotBase64Jpeg: String? = null,
    val isDemoMode: Boolean = false,
    val isProtectedBlocked: Boolean = false,
    val timestampMillis: Long = System.currentTimeMillis()
) {
    fun toCompactPromptText(maxNodes: Int = 48): String {
        if (isProtectedBlocked) {
            return "PROTECTED SCREEN ($packageName): Content redacted and automation blocked by privacy/security policy."
        }
        val header = buildString {
            appendLine("App Package: $packageName (${activityHint.ifBlank { "main" }})")
            appendLine("Display Size: ${screenWidth}x${screenHeight} | Demo=$isDemoMode | ScreenshotAttached=${screenshotBase64Jpeg != null}")
            appendLine("Visible Interactive & Informational Elements (${nodes.size} total):")
        }
        val lines = nodes.take(maxNodes).joinToString("\n") { node ->
            val flags = buildList {
                if (node.isClickable) add("clickable")
                if (node.isEditable) add("editable")
                if (node.isScrollable) add("scrollable")
                if (!node.isEnabled) add("disabled")
                if (node.isPasswordRedacted) add("redacted")
            }.joinToString(",")
            "- [${node.nodeId}] ${node.primaryLabel()} | role=${node.className.substringAfterLast('.')} | bounds=(${node.bounds.left},${node.bounds.top},${node.bounds.right},${node.bounds.bottom}) | flags=[$flags]"
        }
        return header + lines
    }
}

data class ActionExecutionResult(
    val success: Boolean,
    val summary: String,
    val errorReason: String? = null
)

data class DeviceControlStatus(
    val accessibilityConnected: Boolean = false,
    val mediaProjectionActive: Boolean = false,
    val overlayPermissionGranted: Boolean = false,
    val notificationsGranted: Boolean = false,
    val foregroundServiceRunning: Boolean = false,
    val floatingOverlayVisible: Boolean = false,
    val activePackage: String = "None"
)
