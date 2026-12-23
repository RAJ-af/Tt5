package com.example.service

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
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.core.GuardianBus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

/**
 * Optional, user-consented floating ambient bubble overlay (SYSTEM_ALERT_WINDOW).
 * Non-blocking when collapsed (FLAG_NOT_FOCUSABLE), draggable, includes immediate Stop control,
 * and never inspects banking, UPI, password, or OTP screens.
 */
class FloatingBubbleService : Service() {

    private var windowManager: WindowManager? = null
    private var rootView: View? = null
    private var expandedPanel: LinearLayout? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var expanded = false

    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this)) {
            _running.value = false
            stopSelf()
            return
        }
        val notif = NotificationHelper.buildOverlayForegroundNotification(this)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceCompat.startForeground(
                    this,
                    NotificationHelper.NOTIF_ID_OVERLAY,
                    notif,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
                )
            } else {
                startForeground(NotificationHelper.NOTIF_ID_OVERLAY, notif)
            }
        } catch (_: Exception) {
            _running.value = false
            stopSelf()
            return
        }
        attachOverlay()
        _running.value = rootView != null
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == NotificationHelper.ACTION_STOP_BUBBLE) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    private fun attachOverlay() {
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        windowManager = wm
        val density = resources.displayMetrics.density
        val bubbleSize = (54 * density).toInt()

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val bubble = TextView(this).apply {
            text = "I"
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#22D3EE"))
            contentDescription = "Itachi floating core bubble. Drag to move or tap for quick actions."
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#E60A0D12"))
                setStroke((2 * density).toInt(), Color.parseColor("#22D3EE"))
            }
            layoutParams = LinearLayout.LayoutParams(bubbleSize, bubbleSize)
        }

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            visibility = View.GONE
            setPadding((10 * density).toInt(), (6 * density).toInt(), (10 * density).toInt(), (6 * density).toInt())
            background = GradientDrawable().apply {
                cornerRadius = 24 * density
                setColor(Color.parseColor("#EE11161F"))
                setStroke((1 * density).toInt(), Color.parseColor("#273142"))
            }
            val openBtn = TextView(this@FloatingBubbleService).apply {
                text = "Open"
                textSize = 13f
                setTextColor(Color.parseColor("#F1F5F9"))
                setPadding((12 * density).toInt(), (10 * density).toInt(), (12 * density).toInt(), (10 * density).toInt())
                setOnClickListener {
                    try {
                        startActivity(
                            Intent(this@FloatingBubbleService, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                            }
                        )
                    } catch (_: Exception) {
                    }
                    togglePanel()
                }
            }
            val stopBtn = TextView(this@FloatingBubbleService).apply {
                text = "Stop"
                textSize = 13f
                setTextColor(Color.parseColor("#EF4444"))
                setPadding((12 * density).toInt(), (10 * density).toInt(), (12 * density).toInt(), (10 * density).toInt())
                setOnClickListener {
                    GuardianBus.triggerEmergencyStop("Stopped from floating bubble")
                    stopSelf()
                }
            }
            addView(openBtn)
            addView(stopBtn)
        }
        expandedPanel = panel

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (16 * density).toInt()
            y = (180 * density).toInt()
        }
        layoutParams = lp

        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        bubble.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = lp.x
                    startY = lp.y
                    touchX = event.rawX
                    touchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    lp.x = startX + (event.rawX - touchX).toInt()
                    lp.y = startY + (event.rawY - touchY).toInt()
                    try {
                        wm.updateViewLayout(container, lp)
                    } catch (_: Exception) {
                        _running.value = false
                        stopSelf()
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (abs(event.rawX - touchX) < 12 && abs(event.rawY - touchY) < 12) {
                        togglePanel()
                    }
                    true
                }
                else -> false
            }
        }

        container.addView(bubble)
        container.addView(panel, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply {
            marginStart = (6 * density).toInt()
        })

        rootView = container
        try {
            wm.addView(container, lp)
        } catch (_: Exception) {
            _running.value = false
            stopSelf()
        }
    }

    private fun togglePanel() {
        expanded = !expanded
        expandedPanel?.visibility = if (expanded) View.VISIBLE else View.GONE
    }

    override fun onDestroy() {
        rootView?.let { v ->
            try {
                windowManager?.removeView(v)
            } catch (_: Exception) {
            }
        }
        rootView = null
        expandedPanel = null
        _running.value = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private val _running = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _running.asStateFlow()

        fun start(context: Context): Boolean {
            if (!Settings.canDrawOverlays(context)) return false
            val intent = Intent(context, FloatingBubbleService::class.java)
            return try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
                true
            } catch (_: Exception) {
                false
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, FloatingBubbleService::class.java))
        }
    }
}
