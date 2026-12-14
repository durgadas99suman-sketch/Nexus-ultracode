package com.example.control

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.example.security.EmergencyStopController
import com.example.security.PrivacyRedactor

class AppLauncher(private val context: Context) {

    fun launchApp(appNameOrPackage: String): ActionExecutionResult {
        if (EmergencyStopController.isStopped) {
            return ActionExecutionResult(false, "App launch aborted", "Emergency Stop is active")
        }
        val query = appNameOrPackage.trim()
        if (query.isEmpty()) {
            return ActionExecutionResult(false, "Invalid app name", "Empty app identifier")
        }
        if (PrivacyRedactor.isProtectedSystemPackage(query)) {
            return ActionExecutionResult(false, "Blocked protected package", "Security boundary prevented opening $query")
        }

        val pm = context.packageManager
        val directIntent = pm.getLaunchIntentForPackage(query)
        if (directIntent != null) {
            directIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return runCatching {
                context.startActivity(directIntent)
                ActionExecutionResult(true, "Launched package $query")
            }.getOrElse {
                ActionExecutionResult(false, "Failed to launch $query", it.message)
            }
        }

        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val activities = pm.queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL)
        val matched = activities.firstOrNull { resolveInfo ->
            val label = resolveInfo.loadLabel(pm).toString()
            label.equals(query, ignoreCase = true) || label.contains(query, ignoreCase = true)
        } ?: return ActionExecutionResult(
            success = false,
            summary = "App '$query' not installed",
            errorReason = "No launchable app matching '$query' was found on this device"
        )

        val pkg = matched.activityInfo.packageName
        val launch = pm.getLaunchIntentForPackage(pkg)
            ?: return ActionExecutionResult(false, "No launch intent for $pkg", "Missing launch activity")
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(launch)
            ActionExecutionResult(true, "Launched ${matched.loadLabel(pm)} ($pkg)")
        }.getOrElse {
            ActionExecutionResult(false, "Launch error for $pkg", it.message)
        }
    }
}
