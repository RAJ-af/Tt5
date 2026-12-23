package com.example.service

import android.animation.ValueAnimator
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.LinearInterpolator
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.core.GuardianBus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Reverse-engineered floating holographic overlay matching techgptoffical/ITACHI:
 * - Collapsed: animated 62dp Oculus Eye orb (deep sapphire fibrous iris, spinning 3-segment cage,
 *   radial dial ticks, glossy dome reflection highlight).
 * - Expanded: chamfered octagonal holographic glass HUD strip with circular ring buttons:
 *   Talk / Open / Visor (full-edge non-touchable ambient rim) / Stop.
 * - Optional Ambient Visor Rim: ultra-thin non-touchable edge glow with top `IRA` micro-crown,
 *   never blocking touches underneath (FLAG_NOT_TOUCHABLE | FLAG_NOT_FOCUSABLE).
 * - Never inspects banking, UPI, password, or OTP screens.
 */
class FloatingBubbleService : Service() {

    private var windowManager: WindowManager? = null
    private var rootView: View? = null
    private var visorRimView: View? = null
    private var expandedPanel: LinearLayout? = null
    private var eyeView: MiniOculusOverlayView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var expanded = false
    private var visorEnabled = false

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
        when (intent?.action) {
            NotificationHelper.ACTION_STOP_BUBBLE -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_VISOR -> {
                toggleVisorRim()
            }
        }
        return START_STICKY
    }

    private fun overlayWindowType(): Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
    } else {
        @Suppress("DEPRECATION")
        WindowManager.LayoutParams.TYPE_PHONE
    }

    private fun attachOverlay() {
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        windowManager = wm
        val density = resources.displayMetrics.density
        val orbSize = (62 * density).toInt()

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val oculus = MiniOculusOverlayView(this).apply {
            contentDescription = "IRA floating holographic eye. Drag to move or tap for cockpit actions."
            layoutParams = LinearLayout.LayoutParams(orbSize, orbSize)
        }
        eyeView = oculus

        // Chamfered glass floating HUD action strip (exact ITACHI Dock look)
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            setPadding((14 * density).toInt(), (8 * density).toInt(), (14 * density).toInt(), (8 * density).toInt())
            background = ChamferedHudDrawable(density)

            addView(
                makeHudStripButton(density, "IRA", "#84D6FF", isLabel = true) {
                    launchIra()
                    togglePanel()
                },
            )
            addView(makeHudStripDivider(density))
            addView(
                makeHudRingButton(density, "OPEN", "#2494FF") {
                    launchIra()
                    togglePanel()
                },
            )
            addView(
                makeHudRingButton(density, "RIM", "#84D6FF") {
                    toggleVisorRim()
                },
            )
            addView(
                makeHudRingButton(density, "STOP", "#FF3B42") {
                    GuardianBus.triggerEmergencyStop("Stopped from IRA floating HUD")
                    stopSelf()
                },
            )
        }
        expandedPanel = panel

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (14 * density).toInt()
            y = (160 * density).toInt()
        }
        layoutParams = lp

        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        oculus.setOnTouchListener { _, event ->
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

        container.addView(oculus)
        container.addView(
            panel,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                marginStart = (8 * density).toInt()
            },
        )

        rootView = container
        try {
            wm.addView(container, lp)
        } catch (_: Exception) {
            _running.value = false
            stopSelf()
        }
    }

    private fun launchIra() {
        try {
            startActivity(
                Intent(this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                },
            )
        } catch (_: Exception) {
        }
    }

    private fun makeHudStripButton(
        density: Float,
        label: String,
        hex: String,
        isLabel: Boolean = false,
        onClick: () -> Unit,
    ): TextView = TextView(this).apply {
        text = label
        textSize = if (isLabel) 11f else 12f
        letterSpacing = if (isLabel) 0.22f else 0.08f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        setTextColor(Color.parseColor(hex))
        setPadding((6 * density).toInt(), (8 * density).toInt(), (6 * density).toInt(), (8 * density).toInt())
        setOnClickListener { onClick() }
    }

    private fun makeHudStripDivider(density: Float): View = View(this).apply {
        layoutParams = LinearLayout.LayoutParams((1 * density).toInt(), (24 * density).toInt()).apply {
            marginStart = (4 * density).toInt()
            marginEnd = (6 * density).toInt()
        }
        setBackgroundColor(Color.parseColor("#662494FF"))
    }

    private fun makeHudRingButton(
        density: Float,
        label: String,
        hex: String,
        onClick: () -> Unit,
    ): TextView = TextView(this).apply {
        text = label
        textSize = 10f
        letterSpacing = 0.08f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        gravity = Gravity.CENTER
        setTextColor(Color.parseColor("#EDF7FF"))
        val sizePx = (44 * density).toInt()
        layoutParams = LinearLayout.LayoutParams(sizePx, sizePx).apply {
            marginStart = (4 * density).toInt()
            marginEnd = (4 * density).toInt()
        }
        background = RingButtonDrawable(density, Color.parseColor(hex))
        setOnClickListener { onClick() }
    }

    private fun togglePanel() {
        expanded = !expanded
        expandedPanel?.visibility = if (expanded) View.VISIBLE else View.GONE
    }

    /**
     * Toggles ITACHI's signature non-touchable full-edge Ambient Visor Rim (`"one thin line at the top"`).
     */
    private fun toggleVisorRim() {
        val wm = windowManager ?: return
        if (visorEnabled) {
            visorRimView?.let {
                try {
                    wm.removeView(it)
                } catch (_: Exception) {
                }
            }
            visorRimView = null
            visorEnabled = false
            _visorActive.value = false
            return
        }
        val rim = AmbientVisorRimView(this)
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        )
        try {
            wm.addView(rim, lp)
            visorRimView = rim
            visorEnabled = true
            _visorActive.value = true
        } catch (_: Exception) {
            visorEnabled = false
            _visorActive.value = false
        }
    }

    override fun onDestroy() {
        eyeView?.stopAnimation()
        visorRimView?.let { v ->
            try {
                windowManager?.removeView(v)
            } catch (_: Exception) {
            }
        }
        rootView?.let { v ->
            try {
                windowManager?.removeView(v)
            } catch (_: Exception) {
            }
        }
        visorRimView = null
        rootView = null
        expandedPanel = null
        eyeView = null
        _running.value = false
        _visorActive.value = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_TOGGLE_VISOR = "com.example.service.ACTION_TOGGLE_VISOR"

        private val _running = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _running.asStateFlow()

        private val _visorActive = MutableStateFlow(false)
        val visorActive: StateFlow<Boolean> = _visorActive.asStateFlow()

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

        fun toggleVisor(context: Context): Boolean {
            if (!Settings.canDrawOverlays(context)) return false
            val intent = Intent(context, FloatingBubbleService::class.java).apply {
                action = ACTION_TOGGLE_VISOR
            }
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

/**
 * Custom hardware-drawn mini holographic Oculus Eye orb matching techgptoffical/ITACHI's floating eye.
 */
private class MiniOculusOverlayView(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var spinDeg = 0f
    private val animator = ValueAnimator.ofFloat(0f, 360f).apply {
        duration = 14_000L
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            spinDeg = it.animatedValue as Float
            invalidate()
        }
    }

    init {
        animator.start()
    }

    fun stopAnimation() {
        animator.cancel()
    }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = minOf(cx, cy) * 0.92f
        val cyan = Color.parseColor("#2494FF")
        val hot = Color.parseColor("#84D6FF")

        // Outer soft halo
        paint.style = Paint.Style.FILL
        paint.shader = RadialGradient(
            cx, cy, r,
            intArrayOf(Color.parseColor("#882494FF"), Color.parseColor("#00000000")),
            floatArrayOf(0.55f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(cx, cy, r, paint)
        paint.shader = null

        // Outer 24-tick radial dial
        paint.color = Color.parseColor("#B02494FF")
        paint.strokeWidth = r * 0.045f
        for (i in 0 until 24) {
            val rad = (i * 15f) * (PI / 180.0)
            val inner = r * (if (i % 6 == 0) 0.78f else 0.84f)
            canvas.drawLine(
                cx + (inner * cos(rad)).toFloat(),
                cy + (inner * sin(rad)).toFloat(),
                cx + (r * 0.93f * cos(rad)).toFloat(),
                cy + (r * 0.93f * sin(rad)).toFloat(),
                paint,
            )
        }

        // Spinning 3-segment metallic arcs
        canvas.save()
        canvas.rotate(spinDeg, cx, cy)
        paint.style = Paint.Style.STROKE
        paint.color = cyan
        paint.strokeWidth = r * 0.09f
        val arcRect = RectF(cx - r * 0.69f, cy - r * 0.69f, cx + r * 0.69f, cy + r * 0.69f)
        canvas.drawArc(arcRect, -20f, 96f, false, paint)
        canvas.drawArc(arcRect, 100f, 64f, false, paint)
        canvas.drawArc(arcRect, 184f, 134f, false, paint)
        canvas.restore()

        // Sapphire glass iris sphere
        val irisR = r * 0.56f
        paint.style = Paint.Style.FILL
        paint.shader = RadialGradient(
            cx, cy, irisR,
            intArrayOf(Color.parseColor("#0A4DA8"), Color.parseColor("#031C45"), Color.parseColor("#010814")),
            floatArrayOf(0.2f, 0.7f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(cx, cy, irisR, paint)
        paint.shader = null

        // Iris fibrous ticks
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = r * 0.025f
        paint.color = Color.parseColor("#7084D6FF")
        for (i in 0 until 24) {
            val rad = (i * 15f + spinDeg * 0.4f) * (PI / 180.0)
            canvas.drawLine(
                cx + (irisR * 0.42f * cos(rad)).toFloat(),
                cy + (irisR * 0.42f * sin(rad)).toFloat(),
                cx + (irisR * 0.85f * cos(rad)).toFloat(),
                cy + (irisR * 0.85f * sin(rad)).toFloat(),
                paint,
            )
        }

        // Pupil + hot rim + center glint
        val pupilR = irisR * 0.36f
        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#01050D")
        canvas.drawCircle(cx, cy, pupilR, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = r * 0.04f
        paint.color = hot
        canvas.drawCircle(cx, cy, pupilR, paint)
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        canvas.drawCircle(cx, cy, pupilR * 0.25f, paint)

        // Dome reflection highlight
        canvas.save()
        canvas.rotate(-28f, cx - irisR * 0.32f, cy - irisR * 0.34f)
        paint.color = Color.parseColor("#DCFFFFFF")
        canvas.drawOval(
            RectF(cx - irisR * 0.54f, cy - irisR * 0.42f, cx - irisR * 0.12f, cy - irisR * 0.26f),
            paint,
        )
        canvas.restore()
    }
}

/**
 * Chamfered holographic glass drawable matching `ps_glass` in techgptoffical/ITACHI.
 */
private class ChamferedHudDrawable(private val density: Float) : android.graphics.drawable.Drawable() {
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.4f * density
        color = Color.parseColor("#C82494FF")
    }
    private val hotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.2f * density
        strokeCap = Paint.Cap.ROUND
        color = Color.parseColor("#FF84D6FF")
    }

    override fun draw(canvas: Canvas) {
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        val cut = 11f * density
        val p = Path().apply {
            moveTo(cut, 0f)
            lineTo(w - cut, 0f)
            lineTo(w, cut)
            lineTo(w, h - cut)
            lineTo(w - cut, h)
            lineTo(cut, h)
            lineTo(0f, h - cut)
            lineTo(0f, cut)
            close()
        }
        fillPaint.shader = LinearGradient(
            0f, 0f, 0f, h,
            Color.parseColor("#E6062140"),
            Color.parseColor("#E6010914"),
            Shader.TileMode.CLAMP,
        )
        canvas.drawPath(p, fillPaint)
        canvas.drawPath(p, strokePaint)
        canvas.drawLine(0f, cut, cut, 0f, hotPaint)
        canvas.drawLine(w - cut, 0f, w, cut, hotPaint)
        canvas.drawLine(0f, h - cut, cut, h, hotPaint)
        canvas.drawLine(w - cut, h, w, h - cut, hotPaint)
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

private class RingButtonDrawable(private val density: Float, private val ringColor: Int) :
    android.graphics.drawable.Drawable() {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#C8031224") }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.6f * density
        color = ringColor
    }

    override fun draw(canvas: Canvas) {
        val cx = bounds.width() / 2f
        val cy = bounds.height() / 2f
        val r = minOf(cx, cy) - 2f * density
        canvas.drawCircle(cx, cy, r, fill)
        canvas.drawCircle(cx, cy, r, stroke)
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

/**
 * Full-screen ultra-thin non-touchable perimeter visor line with top `IRA` crown micro-line
 * mirroring ITACHI's `"one thin line at the top of the screen"`.
 */
private class AmbientVisorRimView(context: Context) : View(context) {
    private val density = context.resources.displayMetrics.density
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.6f * density
        color = Color.parseColor("#882494FF")
    }
    private val lampPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3.2f * density
        strokeCap = Paint.Cap.ROUND
        color = Color.parseColor("#E684D6FF")
    }
    private val crownPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#CC05172D")
        style = Paint.Style.FILL
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFEDF7FF")
        textSize = 9.5f * density
        letterSpacing = 0.25f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val pad = 3f * density
        val cut = 20f * density
        val rim = Path().apply {
            moveTo(pad + cut, pad)
            lineTo(w - pad - cut, pad)
            lineTo(w - pad, pad + cut)
            lineTo(w - pad, h - pad - cut)
            lineTo(w - pad - cut, h - pad)
            lineTo(pad + cut, h - pad)
            lineTo(pad, h - pad - cut)
            lineTo(pad, pad + cut)
            close()
        }
        canvas.drawPath(rim, linePaint)
        // Corner lamp strips
        canvas.drawLine(pad, h - pad - cut * 1.1f, pad + cut * 1.1f, h - pad, lampPaint)
        canvas.drawLine(w - pad, h - pad - cut * 1.1f, w - pad - cut * 1.1f, h - pad, lampPaint)
        // Top IRA micro-crown notch
        val cw = 112f * density
        val ch = 16f * density
        val cx = w / 2f
        val notch = Path().apply {
            moveTo(cx - cw / 2f, 0f)
            lineTo(cx + cw / 2f, 0f)
            lineTo(cx + cw / 2f - 10f * density, ch)
            lineTo(cx - cw / 2f + 10f * density, ch)
            close()
        }
        canvas.drawPath(notch, crownPaint)
        canvas.drawLine(cx - cw / 2f + 10f * density, ch, cx + cw / 2f - 10f * density, ch, lampPaint)
        canvas.drawText("IRA", cx, ch - 4.5f * density, textPaint)
    }
}
