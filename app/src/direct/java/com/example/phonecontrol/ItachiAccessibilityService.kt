package com.example.phonecontrol

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Color
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.LinearLayout
import android.widget.TextView
import com.example.core.ControlActionEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.math.abs

/**
 * Personal sideloaded ("direct" flavor) AccessibilityService.
 * Strictly excluded from the Google Play flavor.
 *
 * Capabilities: read active screen snapshot, tap, type, scroll, go back, open apps.
 * Safety controls:
 * - Floating Stop overlay (TYPE_ACCESSIBILITY_OVERLAY) with live step count and inline Approve/Cancel for send/delete/buy.
 * - Non-blocking outside-touch watcher (FLAG_WATCH_OUTSIDE_TOUCH) + TYPE_TOUCH_INTERACTION_START to stop on user touch.
 * - Never reads text inside password fields (masks as [PASSWORD_FIELD]).
 */
class ItachiAccessibilityService : AccessibilityService() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var windowManager: WindowManager? = null

    private var stopOverlayView: View? = null
    private var touchWatchView: View? = null
    private var stepTextView: TextView? = null
    private var confirmPanel: LinearLayout? = null
    private var confirmTitleView: TextView? = null
    private var confirmDetailView: TextView? = null

    @Volatile
    private var agentActionGuardUntilMs: Long = 0L

    @Volatile
    private var automationActive: Boolean = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        instance = this
        _isConnected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || !automationActive) return
        if (event.eventType == AccessibilityEvent.TYPE_TOUCH_INTERACTION_START) {
            maybeStopForUserTouch("Stopped: you touched the screen.")
        }
    }

    override fun onInterrupt() {
        if (automationActive) {
            PhoneControlCoordinator.stop("Stopped: AccessibilityService interrupted by system.")
        }
    }

    override fun onDestroy() {
        hideOverlays()
        if (instance === this) {
            instance = null
        }
        _isConnected.value = false
        automationActive = false
        PhoneControlCoordinator.stop("Stopped: AccessibilityService disconnected.")
        super.onDestroy()
    }

    private fun markAgentGestureWindow(durationMs: Long) {
        val until = SystemClock.uptimeMillis() + durationMs
        if (until > agentActionGuardUntilMs) {
            agentActionGuardUntilMs = until
        }
    }

    private fun maybeStopForUserTouch(reason: String) {
        if (!automationActive) return
        if (SystemClock.uptimeMillis() <= agentActionGuardUntilMs) return
        PhoneControlCoordinator.stop(reason)
    }

    fun setAutomationOverlayVisible(
        visible: Boolean,
        stepLabel: String = "0/${PhoneControlSafety.MAX_STEPS}",
        pending: PendingConfirmation? = null,
    ) {
        automationActive = visible
        mainHandler.post {
            if (!visible) {
                hideOverlays()
                return@post
            }
            if (stopOverlayView == null) {
                attachStopAndWatchOverlays()
            }
            stepTextView?.text = stepLabel
            if (pending != null) {
                confirmTitleView?.text = "Confirm ${pending.category}?"
                confirmDetailView?.text = pending.targetLabel.take(48)
                confirmPanel?.visibility = View.VISIBLE
            } else {
                confirmPanel?.visibility = View.GONE
            }
        }
    }

    private fun attachStopAndWatchOverlays() {
        val wm = windowManager ?: (getSystemService(Context.WINDOW_SERVICE) as WindowManager).also {
            windowManager = it
        }
        val density = resources.displayMetrics.density
        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_SYSTEM_OVERLAY
        }

        // 1. Transparent 1x1 outside-touch detector (never blocks or delays normal touches).
        if (touchWatchView == null) {
            val watch = View(this).apply {
                alpha = 0f
                setOnTouchListener { _, event ->
                    if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                        maybeStopForUserTouch("Stopped: you touched the screen.")
                    }
                    false
                }
            }
            val watchLp = WindowManager.LayoutParams(
                1,
                1,
                overlayType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = 0
                y = 0
            }
            try {
                wm.addView(watch, watchLp)
                touchWatchView = watch
            } catch (_: Exception) {
                touchWatchView = null
            }
        }

        // 2. Visible draggable floating Stop pill (+ inline confirmation controls for send/delete/buy).
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((10 * density).toInt(), (8 * density).toInt(), (10 * density).toInt(), (8 * density).toInt())
            background = GradientDrawable().apply {
                cornerRadius = 18 * density
                setColor(Color.parseColor("#F010151E"))
                setStroke((1.5f * density).toInt(), Color.parseColor("#EF4444"))
            }
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val stepTv = TextView(this).apply {
            text = "0/${PhoneControlSafety.MAX_STEPS}"
            textSize = 12f
            setTextColor(Color.parseColor("#E2E8F0"))
            setPadding((4 * density).toInt(), (4 * density).toInt(), (10 * density).toInt(), (4 * density).toInt())
        }
        stepTextView = stepTv

        val stopBtn = TextView(this).apply {
            text = "STOP"
            textSize = 13f
            gravity = Gravity.CENTER
            minHeight = (48 * density).toInt()
            minWidth = (64 * density).toInt()
            setTextColor(Color.WHITE)
            setPadding((14 * density).toInt(), (8 * density).toInt(), (14 * density).toInt(), (8 * density).toInt())
            contentDescription = "Stop phone control immediately"
            background = GradientDrawable().apply {
                cornerRadius = 12 * density
                setColor(Color.parseColor("#DC2626"))
            }
            setOnClickListener {
                PhoneControlCoordinator.stop("Stopped: you tapped the floating Stop button.")
            }
        }

        topRow.addView(stepTv)
        topRow.addView(stopBtn)
        root.addView(topRow)

        val confirmBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(0, (8 * density).toInt(), 0, 0)
        }
        val cTitle = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.parseColor("#FBBF24"))
        }
        val cDetail = TextView(this).apply {
            textSize = 11f
            setTextColor(Color.parseColor("#CBD5E1"))
            maxLines = 2
        }
        val cButtons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, (6 * density).toInt(), 0, 0)
        }
        val approveBtn = TextView(this).apply {
            text = "Approve"
            textSize = 12f
            gravity = Gravity.CENTER
            minHeight = (48 * density).toInt()
            setTextColor(Color.parseColor("#0B1117"))
            setPadding((12 * density).toInt(), (8 * density).toInt(), (12 * density).toInt(), (8 * density).toInt())
            background = GradientDrawable().apply {
                cornerRadius = 10 * density
                setColor(Color.parseColor("#22D3EE"))
            }
            setOnClickListener {
                markAgentGestureWindow(400L)
                PhoneControlCoordinator.respondToConfirmation(approved = true)
            }
        }
        val cancelBtn = TextView(this).apply {
            text = "Cancel"
            textSize = 12f
            gravity = Gravity.CENTER
            minHeight = (48 * density).toInt()
            setTextColor(Color.parseColor("#F8FAFC"))
            setPadding((12 * density).toInt(), (8 * density).toInt(), (12 * density).toInt(), (8 * density).toInt())
            background = GradientDrawable().apply {
                cornerRadius = 10 * density
                setColor(Color.parseColor("#334155"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                marginStart = (8 * density).toInt()
            }
            setOnClickListener {
                markAgentGestureWindow(400L)
                PhoneControlCoordinator.respondToConfirmation(approved = false)
            }
        }
        cButtons.addView(approveBtn)
        cButtons.addView(cancelBtn)
        confirmBox.addView(cTitle)
        confirmBox.addView(cDetail)
        confirmBox.addView(cButtons)
        root.addView(confirmBox)

        confirmPanel = confirmBox
        confirmTitleView = cTitle
        confirmDetailView = cDetail

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = (12 * density).toInt()
            y = (76 * density).toInt()
        }

        // Allow dragging the floating pill by its step text label.
        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        stepTv.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    markAgentGestureWindow(600L)
                    startX = lp.x
                    startY = lp.y
                    touchX = event.rawX
                    touchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    markAgentGestureWindow(600L)
                    lp.x = startX - (event.rawX - touchX).toInt()
                    lp.y = startY + (event.rawY - touchY).toInt()
                    try {
                        wm.updateViewLayout(root, lp)
                    } catch (_: Exception) {
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    abs(event.rawX - touchX) > 4 || abs(event.rawY - touchY) > 4
                }
                else -> false
            }
        }

        try {
            wm.addView(root, lp)
            stopOverlayView = root
        } catch (_: Exception) {
            stopOverlayView = null
        }
    }

    private fun hideOverlays() {
        val wm = windowManager
        stopOverlayView?.let { v ->
            try {
                wm?.removeView(v)
            } catch (_: Exception) {
            }
        }
        touchWatchView?.let { v ->
            try {
                wm?.removeView(v)
            } catch (_: Exception) {
            }
        }
        stopOverlayView = null
        touchWatchView = null
        stepTextView = null
        confirmPanel = null
        confirmTitleView = null
        confirmDetailView = null
    }

    fun captureSnapshot(): ScreenSnapshot {
        val root = rootInActiveWindow ?: return ScreenSnapshot(
            packageName = "",
            className = "",
            nodes = emptyList(),
            hasPasswordField = false,
            capturedAtMs = System.currentTimeMillis(),
        )

        val pkg = root.packageName?.toString().orEmpty()
        val cls = root.className?.toString().orEmpty()
        val collected = mutableListOf<ScreenNode>()
        var hasPassword = false

        fun walk(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || depth > 14 || collected.size >= PhoneControlSafety.MAX_NODES) return
            if (node.isPassword) {
                hasPassword = true
            }
            val rect = Rect()
            node.getBoundsInScreen(rect)
            val bounds = ScreenBounds(rect.left, rect.top, rect.right, rect.bottom)
            val safeText = if (node.isPassword) {
                "[PASSWORD_FIELD]"
            } else {
                PhoneControlSafety.sanitizeScreenText(node.text?.toString().orEmpty())
            }
            val safeDesc = if (node.isPassword) {
                ""
            } else {
                PhoneControlSafety.sanitizeScreenText(node.contentDescription?.toString().orEmpty(), 80)
            }
            val viewId = node.viewIdResourceName.orEmpty()
            val interactive = node.isClickable || node.isEditable || node.isScrollable || node.isPassword
            val meaningfulText = safeText.isNotBlank() || safeDesc.isNotBlank()

            if (node.isVisibleToUser && bounds.isValid && (interactive || meaningfulText)) {
                collected.add(
                    ScreenNode(
                        id = collected.size + 1,
                        text = safeText,
                        contentDescription = safeDesc,
                        viewId = viewId,
                        className = node.className?.toString().orEmpty(),
                        bounds = bounds,
                        isClickable = node.isClickable,
                        isEditable = node.isEditable,
                        isScrollable = node.isScrollable,
                        isPassword = node.isPassword,
                        isChecked = node.isChecked,
                    )
                )
            }

            for (i in 0 until node.childCount) {
                if (collected.size >= PhoneControlSafety.MAX_NODES) break
                walk(node.getChild(i), depth + 1)
            }
        }

        walk(root, 0)
        return ScreenSnapshot(
            packageName = pkg,
            className = cls,
            nodes = collected,
            hasPasswordField = hasPassword,
            capturedAtMs = System.currentTimeMillis(),
        )
    }

    private fun findMatchingNode(root: AccessibilityNodeInfo?, target: ScreenNode): AccessibilityNodeInfo? {
        if (root == null) return null
        val rect = Rect()
        fun search(node: AccessibilityNodeInfo?, depth: Int): AccessibilityNodeInfo? {
            if (node == null || depth > 14) return null
            node.getBoundsInScreen(rect)
            val sameBounds = rect.left == target.bounds.left &&
                rect.top == target.bounds.top &&
                rect.right == target.bounds.right &&
                rect.bottom == target.bounds.bottom
            if (sameBounds && node.className?.toString().orEmpty() == target.className) {
                return node
            }
            for (i in 0 until node.childCount) {
                val found = search(node.getChild(i), depth + 1)
                if (found != null) return found
            }
            return null
        }
        return search(root, 0)
    }

    private fun findScrollableNode(root: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (root == null) return null
        fun search(node: AccessibilityNodeInfo?, depth: Int): AccessibilityNodeInfo? {
            if (node == null || depth > 12) return null
            if (node.isScrollable && node.isVisibleToUser) return node
            for (i in 0 until node.childCount) {
                val found = search(node.getChild(i), depth + 1)
                if (found != null) return found
            }
            return null
        }
        return search(root, 0)
    }

    suspend fun performTap(target: ScreenNode): ExecutionOutcome {
        if (target.isPassword) return ExecutionOutcome(false, "Blocked tapping a password field.")
        markAgentGestureWindow(650L)
        val live = findMatchingNode(rootInActiveWindow, target)
        if (live != null && live.isClickable) {
            val clicked = live.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            if (clicked) return ExecutionOutcome(true, "Clicked node [${target.id}] \"${target.displayLabel}\".")
        }
        if (!target.bounds.isValid) {
            return ExecutionOutcome(false, "Target node [${target.id}] has invalid screen bounds.")
        }
        val ok = dispatchTapGesture(target.bounds.centerX.toFloat(), target.bounds.centerY.toFloat())
        return if (ok) {
            ExecutionOutcome(true, "Tapped at (${target.bounds.centerX}, ${target.bounds.centerY}) for \"${target.displayLabel}\".")
        } else {
            ExecutionOutcome(false, "Tap gesture was cancelled or rejected by Android.")
        }
    }

    fun performType(target: ScreenNode, text: String): ExecutionOutcome {
        if (target.isPassword) return ExecutionOutcome(false, "Blocked typing into a password field.")
        val live = findMatchingNode(rootInActiveWindow, target)
            ?: return ExecutionOutcome(false, "Editable field [${target.id}] is no longer on screen.")
        if (live.isPassword) return ExecutionOutcome(false, "Blocked typing into a password field.")
        if (!live.isEditable) return ExecutionOutcome(false, "Target [${target.id}] is not editable.")
        markAgentGestureWindow(650L)
        live.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        val ok = live.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        return if (ok) {
            ExecutionOutcome(true, "Typed ${text.length} character(s) into \"${target.displayLabel}\".")
        } else {
            ExecutionOutcome(false, "Android rejected ACTION_SET_TEXT on \"${target.displayLabel}\".")
        }
    }

    suspend fun performScroll(direction: ScrollDirection): ExecutionOutcome {
        markAgentGestureWindow(800L)
        val scrollable = findScrollableNode(rootInActiveWindow)
        if (scrollable != null && (direction == ScrollDirection.DOWN || direction == ScrollDirection.UP)) {
            val action = if (direction == ScrollDirection.DOWN) {
                AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
            } else {
                AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
            }
            if (scrollable.performAction(action)) {
                return ExecutionOutcome(true, "Scrolled ${direction.name.lowercase()} on active list.")
            }
        }
        val metrics = resources.displayMetrics
        val w = metrics.widthPixels.toFloat()
        val h = metrics.heightPixels.toFloat()
        val (sx, sy, ex, ey) = when (direction) {
            ScrollDirection.DOWN -> listOf(w * 0.5f, h * 0.72f, w * 0.5f, h * 0.28f)
            ScrollDirection.UP -> listOf(w * 0.5f, h * 0.28f, w * 0.5f, h * 0.72f)
            ScrollDirection.LEFT -> listOf(w * 0.80f, h * 0.5f, w * 0.20f, h * 0.5f)
            ScrollDirection.RIGHT -> listOf(w * 0.20f, h * 0.5f, w * 0.80f, h * 0.5f)
        }
        val ok = dispatchSwipeGesture(sx, sy, ex, ey, 280L)
        return if (ok) {
            ExecutionOutcome(true, "Swiped ${direction.name.lowercase()}.")
        } else {
            ExecutionOutcome(false, "Scroll gesture was cancelled or rejected.")
        }
    }

    fun performGoBack(): ExecutionOutcome {
        markAgentGestureWindow(500L)
        val ok = performGlobalAction(GLOBAL_ACTION_BACK)
        return if (ok) {
            ExecutionOutcome(true, "Pressed system Back.")
        } else {
            ExecutionOutcome(false, "System Back action returned false.")
        }
    }

    fun performOpenApp(appName: String): ExecutionOutcome {
        if (PhoneControlSafety.isBlockedAppName(appName)) {
            return ExecutionOutcome(false, "Blocked opening sensitive app \"$appName\".")
        }
        markAgentGestureWindow(900L)
        val res = ControlActionEngine.openInstalledApp(this, appName)
        return ExecutionOutcome(res.succeeded, res.evidence)
    }

    private suspend fun dispatchTapGesture(x: Float, y: Float): Boolean {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 60L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGestureAwait(gesture)
    }

    private suspend fun dispatchSwipeGesture(
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        durationMs: Long,
    ): Boolean {
        val path = Path().apply {
            moveTo(startX, startY)
            lineTo(endX, endY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGestureAwait(gesture)
    }

    private suspend fun dispatchGestureAwait(gesture: GestureDescription): Boolean {
        return withTimeoutOrNull(2_000L) {
            suspendCancellableCoroutine { cont ->
                val started = dispatchGesture(
                    gesture,
                    object : GestureResultCallback() {
                        override fun onCompleted(gestureDescription: GestureDescription?) {
                            if (cont.isActive) cont.resume(true)
                        }

                        override fun onCancelled(gestureDescription: GestureDescription?) {
                            if (cont.isActive) cont.resume(false)
                        }
                    },
                    mainHandler,
                )
                if (!started && cont.isActive) {
                    cont.resume(false)
                }
            }
        } ?: false
    }

    companion object {
        @Volatile
        var instance: ItachiAccessibilityService? = null
            private set

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()
    }
}
