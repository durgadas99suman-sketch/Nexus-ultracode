package com.example.control

import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.NexusApplication
import com.example.R
import com.example.security.EmergencyStopController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Visible foreground service displaying ongoing automation status,
 * a persistent Emergency Stop notification action, and an optional
 * user-approved floating Emergency Stop overlay button.
 */
class AutomationForegroundService : Service() {

    private var windowManager: WindowManager? = null
    private var overlayView: View? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_EMERGENCY_STOP -> {
                EmergencyStopController.triggerEmergencyStop(
                    reason = "Emergency Stop pressed from foreground notification",
                    source = "Notification"
                )
                removeOverlay()
                stopForeground(STOP_FOREGROUND_REMOVE)
                _isRunning.value = false
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_STOP_SERVICE -> {
                removeOverlay()
                stopForeground(STOP_FOREGROUND_REMOVE)
                _isRunning.value = false
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_UPDATE_OVERLAY -> {
                val showOverlay = intent.getBooleanExtra(EXTRA_SHOW_OVERLAY, false)
                if (showOverlay) showOverlayIfPermitted() else removeOverlay()
                return START_STICKY
            }
            else -> {
                val statusText = intent?.getStringExtra(EXTRA_STATUS) ?: "Automation active — tap Emergency Stop anytime."
                val showOverlay = intent?.getBooleanExtra(EXTRA_SHOW_OVERLAY, false) ?: false
                startForegroundCompat(buildNotification(statusText))
                _isRunning.value = true
                if (showOverlay) {
                    showOverlayIfPermitted()
                }
            }
        }
        return START_STICKY
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(statusText: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            100,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            101,
            Intent(this, AutomationForegroundService::class.java).apply {
                action = ACTION_EMERGENCY_STOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, NexusApplication.CHANNEL_AUTOMATION)
            .setSmallIcon(R.drawable.nexus_logo)
            .setContentTitle("NEXUS ULTRA CODE — Automation Active")
            .setContentText(statusText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openIntent)
            .addAction(
                android.R.drawable.ic_delete,
                getString(R.string.emergency_stop),
                stopIntent
            )
            .build()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showOverlayIfPermitted() {
        if (!Settings.canDrawOverlays(this) || overlayView != null) return
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        windowManager = wm

        val button = Button(this).apply {
            text = "STOP"
            setTextColor(Color.WHITE)
            textSize = 13f
            isAllCaps = true
            setPadding(34, 18, 34, 18)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 48f
                setColor(Color.parseColor("#E11D48"))
                setStroke(3, Color.parseColor("#FDA4AF"))
            }
            setOnClickListener {
                EmergencyStopController.triggerEmergencyStop(
                    reason = "Emergency Stop pressed from floating overlay",
                    source = "FloatingOverlay"
                )
                removeOverlay()
            }
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = 24
            y = 220
        }

        var initX = 0
        var initY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false
        button.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initX = params.x
                    initY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (touchX - event.rawX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (kotlin.math.abs(dx) > 8 || kotlin.math.abs(dy) > 8) moved = true
                    params.x = initX + dx
                    params.y = initY + dy
                    wm.updateViewLayout(v, params)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) v.performClick()
                    true
                }
                else -> false
            }
        }

        runCatching {
            wm.addView(button, params)
            overlayView = button
            _overlayVisible.value = true
        }
    }

    private fun removeOverlay() {
        val view = overlayView ?: return
        runCatching { windowManager?.removeView(view) }
        overlayView = null
        _overlayVisible.value = false
    }

    override fun onDestroy() {
        removeOverlay()
        _isRunning.value = false
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.nexusultracode.operator.START_AUTOMATION"
        const val ACTION_STOP_SERVICE = "com.nexusultracode.operator.STOP_SERVICE"
        const val ACTION_EMERGENCY_STOP = "com.nexusultracode.operator.EMERGENCY_STOP"
        const val ACTION_UPDATE_OVERLAY = "com.nexusultracode.operator.UPDATE_OVERLAY"
        const val EXTRA_STATUS = "extra_status"
        const val EXTRA_SHOW_OVERLAY = "extra_show_overlay"
        private const val NOTIFICATION_ID = 4101

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        private val _overlayVisible = MutableStateFlow(false)
        val overlayVisible: StateFlow<Boolean> = _overlayVisible.asStateFlow()

        fun start(context: Context, status: String, showOverlay: Boolean) {
            val intent = Intent(context, AutomationForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_STATUS, status)
                putExtra(EXTRA_SHOW_OVERLAY, showOverlay)
            }
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            context.startService(
                Intent(context, AutomationForegroundService::class.java).apply {
                    action = ACTION_STOP_SERVICE
                }
            )
        }

        fun updateOverlay(context: Context, show: Boolean) {
            if (!_isRunning.value) return
            context.startService(
                Intent(context, AutomationForegroundService::class.java).apply {
                    action = ACTION_UPDATE_OVERLAY
                    putExtra(EXTRA_SHOW_OVERLAY, show)
                }
            )
        }
    }
}
