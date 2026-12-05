package com.pgk.keyboard.keyboard.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeProvider
import com.pgk.keyboard.R
import com.pgk.keyboard.core.input.ShiftState
import com.pgk.keyboard.core.security.EnterAction
import com.pgk.keyboard.design.theme.Palette
import com.pgk.keyboard.design.tokens.Dimens
import com.pgk.keyboard.design.tokens.dpf
import com.pgk.keyboard.keyboard.gestures.Pt
import com.pgk.keyboard.keyboard.keys.Box
import com.pgk.keyboard.keyboard.keys.Geometry
import com.pgk.keyboard.keyboard.keys.Key
import com.pgk.keyboard.keyboard.keys.KeyCode
import com.pgk.keyboard.keyboard.keys.KeyboardLayout
import com.pgk.keyboard.keyboard.keys.PlacedKey
import com.pgk.keyboard.keyboard.keys.PopupPlan
import com.pgk.keyboard.platform.locale.L
import com.pgk.keyboard.settings.data.Prefs
import com.pgk.keyboard.settings.data.SwitchMethod
import kotlin.math.abs
import kotlin.math.hypot

interface KeyListener {
    /** A key was activated. [text] differs from key.output when an alternative was picked. */
    fun onKey(key: Key, text: String)
    fun onPressFeedback(code: KeyCode)
    fun onSwipe(path: List<Pt>)
    fun onCursorMove(steps: Int)
    fun onSwitchLanguage()
    fun onShowKeyboardPicker()
}

@SuppressLint("ViewConstructor")
class KeyboardView(context: Context, private val popups: PopupLayer?) : View(context) {
    var listener: KeyListener? = null

    private var layout = KeyboardLayout("empty", emptyList())
    private var palette = Palette.LIGHT
    private var prefs = Prefs()
    private var shift = ShiftState.OFF
    private var enterAction = EnterAction.NEWLINE
    private var swipeAllowed = false
    private var placed: List<PlacedKey> = emptyList()

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val trail = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val trailPath = Path()
    private val rect = RectF()
    private val handler = Handler(Looper.getMainLooper())
    private val iconBounds = Rect()
    private val icons = HashMap<Int, android.graphics.drawable.Drawable>()

    private inner class Press(val id: Int, var target: PlacedKey, val downX: Float, val downY: Float) {
        var plan: PopupPlan? = null
        var choices: List<String> = emptyList()
        var selected = 0
        var consumed = false
        var cursorMode = false
        var cursorX = downX
        var path: ArrayList<Pt>? = null
        var longPress: Runnable? = null
        var repeat: Runnable? = null
    }

    private val presses = LinkedHashMap<Int, Press>()

    fun configure(
        layout: KeyboardLayout, palette: Palette, prefs: Prefs,
        shift: ShiftState, enterAction: EnterAction, swipeAllowed: Boolean,
    ) {
        val sameLayout = this.layout.id == layout.id && this.layout.rows.size == layout.rows.size
        if (!sameLayout) cancelAll()
        this.layout = layout
        this.palette = palette
        this.prefs = prefs
        this.shift = shift
        this.enterAction = enterAction
        this.swipeAllowed = swipeAllowed
        val before = placed
        place()
        // Keys under a finger must pick up new labels (e.g. shift released mid-word).
        if (sameLayout) presses.values.forEach { press ->
            val i = before.indexOfFirst { it === press.target }
            placed.getOrNull(i)?.let { press.target = it }
        }
        requestLayout()
        invalidate()
        sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
    }

    private fun landscape() = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    fun preferredHeight(): Int {
        val base = when {
            landscape() -> Dimens.KEY_ROW_HEIGHT_LANDSCAPE
            layout.rows.size > 4 -> Dimens.KEY_ROW_HEIGHT_WITH_NUMBERS
            else -> Dimens.KEY_ROW_HEIGHT
        }
        return (context.dpf(base.toFloat()) * layout.rows.size * prefs.heightPercent / 100f +
            context.dpf(Dimens.PADDING_V * 2f)).toInt()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), preferredHeight())
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) = place()

    private fun place() {
        val padH = context.dpf(Dimens.PADDING_H.toFloat())
        val padV = context.dpf(Dimens.PADDING_V.toFloat())
        placed = Geometry.place(
            layout, width - padH * 2, height - padV * 2,
            context.dpf(prefs.keySpacingDp.toFloat()),
            context.dpf((if (landscape()) Dimens.ROW_GAP - 3 else Dimens.ROW_GAP).toFloat()),
        ).map { PlacedKey(it.key, it.touch.shift(padH, padV), it.visual.shift(padH, padV)) }
    }

    private fun Box.shift(dx: Float, dy: Float) = Box(left + dx, top + dy, right + dx, bottom + dy)

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(palette.background)
        val radius = context.dpf(Dimens.KEY_RADIUS.toFloat())
        val pressed = presses.values.map { it.target.key }
        for (p in placed) {
            val k = p.key
            val v = p.visual
            val isPressed = pressed.any { it === k }
            fill.color = when {
                isPressed -> palette.keyPressed
                k.code == KeyCode.ENTER && enterAction != EnterAction.NEWLINE -> palette.accent
                k.isAction -> palette.keyAction
                else -> palette.key
            }
            val inset = if (isPressed && prefs.animations) context.dpf(1.5f) else 0f
            rect.set(v.left + inset, v.top + inset, v.right - inset, v.bottom - inset)
            canvas.drawRoundRect(rect, radius, radius, fill)
            drawContent(canvas, p)
        }
        val path = presses.values.firstOrNull { it.path != null }?.path
        if (path != null && path.size > 1) {
            trail.color = palette.accent
            trail.alpha = 150
            trail.strokeWidth = context.dpf(6f)
            trailPath.reset()
            trailPath.moveTo(path[0].x, path[0].y)
            path.forEach { trailPath.lineTo(it.x, it.y) }
            canvas.drawPath(trailPath, trail)
        }
    }

    private fun drawContent(canvas: Canvas, p: PlacedKey) {
        val k = p.key
        val v = p.visual
        val onAccent = k.code == KeyCode.ENTER && enterAction != EnterAction.NEWLINE
        val color = if (onAccent) palette.onAccent else palette.textPrimary
        val icon = iconFor(k.code)
        if (icon != 0) {
            val d = icons.getOrPut(icon) { context.getDrawable(icon)!!.mutate() }
            val half = (context.dpf(Dimens.ICON.toFloat()) / 2f).toInt()
            iconBounds.set(
                v.centerX.toInt() - half, v.centerY.toInt() - half,
                v.centerX.toInt() + half, v.centerY.toInt() + half,
            )
            d.bounds = iconBounds
            d.setTint(if (k.code == KeyCode.SHIFT && shift != ShiftState.OFF) palette.accent else color)
            d.draw(canvas)
            return
        }
        val scale = prefs.fontPercent / 100f * resources.configuration.fontScale.coerceIn(0.85f, 1.3f)
        val small = k.code != KeyCode.TEXT
        var size = context.dpf(if (small) Dimens.LABEL_SMALL_SP else Dimens.LABEL_SP) * scale
        text.typeface = Typeface.DEFAULT
        text.textSize = size
        text.color = if (k.code == KeyCode.SPACE || k.code == KeyCode.ZWNJ) palette.textSecondary else color
        val room = v.width - context.dpf(4f)
        val measured = text.measureText(k.label)
        if (measured > room) { size *= room / measured; text.textSize = size }
        canvas.drawText(k.label, v.centerX, v.centerY - (text.ascent() + text.descent()) / 2f, text)
        if (prefs.altHints && k.code == KeyCode.TEXT && k.alternates.isNotEmpty()) {
            val hint = k.alternates.first()
            text.textSize = context.dpf(Dimens.HINT_SP) * scale
            text.color = palette.textSecondary
            val shown = if (hint.length == 1 && hint[0] in 'ً'..'ْ') "◌$hint" else hint
            canvas.drawText(shown, v.right - context.dpf(7f), v.top - text.ascent() + context.dpf(1f), text)
        }
    }

    private fun iconFor(code: KeyCode): Int = when (code) {
        KeyCode.BACKSPACE -> R.drawable.ic_backspace
        KeyCode.SHIFT -> if (shift == ShiftState.LOCKED) R.drawable.ic_shift_lock else R.drawable.ic_shift
        KeyCode.LANGUAGE -> R.drawable.ic_globe
        KeyCode.ENTER -> when (enterAction) {
            EnterAction.NEWLINE -> R.drawable.ic_enter
            EnterAction.SEARCH -> R.drawable.ic_search
            EnterAction.SEND -> R.drawable.ic_send
            EnterAction.DONE -> R.drawable.ic_done
            EnterAction.PREVIOUS -> R.drawable.ic_back
            EnterAction.GO, EnterAction.NEXT -> R.drawable.ic_next
        }
        else -> 0
    }

    // ---- Touch ----

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = event.actionIndex
                down(event.getPointerId(i), event.getX(i), event.getY(i))
            }
            MotionEvent.ACTION_MOVE -> for (i in 0 until event.pointerCount) {
                val press = presses[event.getPointerId(i)] ?: continue
                press.path?.let { path ->
                    for (h in 0 until event.historySize) path.add(Pt(event.getHistoricalX(i, h), event.getHistoricalY(i, h)))
                }
                move(press, event.getX(i), event.getY(i))
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val i = event.actionIndex
                up(event.getPointerId(i), event.getY(i))
            }
            MotionEvent.ACTION_CANCEL -> cancelAll()
        }
        invalidate()
        return true
    }

    private fun down(id: Int, x: Float, y: Float) {
        // Fast typing overlaps fingers: finish earlier letters first to keep their order.
        for (other in presses.values.toList()) {
            if (other.target.key.code == KeyCode.TEXT || other.target.key.code == KeyCode.SPACE) finish(other, commit = true)
        }
        val target = Geometry.hit(placed, x, y) ?: return
        val press = Press(id, target, x, y)
        presses[id] = press
        val code = target.key.code
        listener?.onPressFeedback(code)
        if (code == KeyCode.BACKSPACE) {
            listener?.onKey(target.key, "")
            press.consumed = true
            val repeat = object : Runnable {
                override fun run() {
                    listener?.onKey(press.target.key, "")
                    handler.postDelayed(this, prefs.repeatMs.toLong())
                }
            }
            press.repeat = repeat
            handler.postDelayed(repeat, maxOf(prefs.longPressMs, 250).toLong())
            return
        }
        val longPress = Runnable { onLongPress(press) }
        press.longPress = longPress
        handler.postDelayed(longPress, prefs.longPressMs.toLong())
    }

    private fun onLongPress(press: Press) {
        val key = press.target.key
        when {
            key.code == KeyCode.LANGUAGE -> { press.consumed = true; listener?.onShowKeyboardPicker() }
            key.code == KeyCode.SPACE && prefs.switchMethod == SwitchMethod.SPACE_LONG_PRESS && !press.cursorMode -> {
                press.consumed = true
                listener?.onSwitchLanguage()
            }
            key.code == KeyCode.TEXT && key.alternates.isNotEmpty() && popups != null && press.path == null -> {
                val choices = key.alternates
                val here = IntArray(2).also { getLocationInWindow(it) }
                val there = IntArray(2).also { popups.getLocationInWindow(it) }
                val dx = (here[0] - there[0]).toFloat()
                val dy = (here[1] - there[1]).toFloat()
                val plan = PopupPlan.of(
                    choices.size, press.target.visual.shift(dx, dy), popups.width.toFloat(),
                    context.dpf(Dimens.POPUP_CELL.toFloat()), context.dpf(Dimens.POPUP_HEIGHT.toFloat()),
                )
                press.plan = plan
                press.choices = choices
                press.selected = 0
                popups.show(plan, choices, 0, palette, prefs.animations)
                listener?.onPressFeedback(key.code)
            }
        }
    }

    private fun move(press: Press, x: Float, y: Float) {
        val plan = press.plan
        if (plan != null && popups != null) {
            if (hypot(x - press.downX, y - press.downY) > context.dpf(8f)) {
                val here = IntArray(2).also { getLocationInWindow(it) }
                val there = IntArray(2).also { popups.getLocationInWindow(it) }
                press.selected = plan.select(x + here[0] - there[0], y + here[1] - there[1])
                popups.select(press.selected)
            }
            return
        }
        val key = press.target.key
        if (key.code == KeyCode.SPACE && prefs.cursorControl && !press.consumed) {
            if (!press.cursorMode && abs(x - press.downX) > context.dpf(24f)) {
                press.cursorMode = true
                press.cursorX = x
                press.longPress?.let { handler.removeCallbacks(it) }
            }
            if (press.cursorMode) {
                val step = context.dpf(12f)
                val steps = ((x - press.cursorX) / step).toInt()
                if (steps != 0) {
                    press.cursorX += steps * step
                    listener?.onCursorMove(steps)
                }
            }
            return
        }
        if (press.path != null) {
            press.path?.add(Pt(x, y))
            return
        }
        if (press.consumed) return
        val letter = key.code == KeyCode.TEXT && key.output.length == 1 && Character.isLetter(key.output[0])
        if (swipeAllowed && prefs.swipeTyping && letter && presses.size == 1 &&
            hypot(x - press.downX, y - press.downY) > press.target.visual.width * 0.9f
        ) {
            press.longPress?.let { handler.removeCallbacks(it) }
            press.path = arrayListOf(Pt(press.downX, press.downY), Pt(x, y))
            return
        }
        // Sliding to a neighbouring key corrects the target before release.
        val now = Geometry.hit(placed, x, y) ?: return
        if (now.key !== key && key.code == KeyCode.TEXT && now.key.code == KeyCode.TEXT &&
            hypot(x - press.downX, y - press.downY) > context.dpf(12f)
        ) {
            press.target = now
            press.longPress?.let { handler.removeCallbacks(it); handler.postDelayed(it, prefs.longPressMs.toLong()) }
        }
    }

    private fun up(id: Int, y: Float) {
        val press = presses[id] ?: return
        val path = press.path
        if (path != null) {
            release(press)
            // Dragging well above the keyboard cancels the gesture.
            if (y > -context.dpf(24f)) listener?.onSwipe(path.toList())
            return
        }
        finish(press, commit = true)
    }

    private fun finish(press: Press, commit: Boolean) {
        val key = press.target.key
        val popupChoice = if (press.plan != null) press.choices.getOrNull(press.selected) else null
        val send = commit && !press.consumed && !press.cursorMode && press.path == null
        release(press)
        if (send) {
            when {
                popupChoice != null -> listener?.onKey(key, popupChoice)
                key.code == KeyCode.LANGUAGE -> listener?.onSwitchLanguage()
                else -> listener?.onKey(key, key.output)
            }
        }
    }

    private fun release(press: Press) {
        press.longPress?.let { handler.removeCallbacks(it) }
        press.repeat?.let { handler.removeCallbacks(it) }
        if (press.plan != null) popups?.hide()
        presses.remove(press.id)
        invalidate()
    }

    fun cancelAll() {
        presses.values.toList().forEach { release(it) }
    }

    /** Key centres for the swipe recogniser, in view coordinates. */
    fun letterCenters(): List<Pair<String, Pt>> = placed
        .filter { it.key.code == KeyCode.TEXT && it.key.output.length == 1 && Character.isLetter(it.key.output[0]) }
        .map { it.key.output to Pt(it.visual.centerX, it.visual.centerY) }

    fun letterKeyWidth(): Float = placed.firstOrNull { it.key.code == KeyCode.TEXT }?.visual?.width ?: 0f

    override fun onDetachedFromWindow() {
        cancelAll()
        super.onDetachedFromWindow()
    }

    // ---- Accessibility: each key is exposed as a virtual button ----

    private var focusedKey = -1
    private var hoveredKey = -1

    private fun describe(key: Key): String = when (key.code) {
        KeyCode.SHIFT -> L.t("Shift", "شیفت")
        KeyCode.BACKSPACE -> L.t("Delete", "حذف")
        KeyCode.ENTER -> L.t("Enter", "اینتر")
        KeyCode.SPACE -> L.t("Space", "فاصله")
        KeyCode.LANGUAGE -> L.t("Switch language", "تغییر زبان")
        KeyCode.ZWNJ -> L.t("Half space", "نیم‌فاصله")
        KeyCode.SYMBOLS, KeyCode.SYMBOLS_PAGE -> L.t("Symbols", "نمادها")
        KeyCode.LETTERS -> L.t("Letters", "حروف")
        KeyCode.TEXT -> key.label
    }

    private val provider = object : AccessibilityNodeProvider() {
        override fun createAccessibilityNodeInfo(virtualViewId: Int): AccessibilityNodeInfo? {
            if (virtualViewId == AccessibilityNodeProvider.HOST_VIEW_ID) {
                @Suppress("DEPRECATION")
                val host = AccessibilityNodeInfo.obtain(this@KeyboardView)
                onInitializeAccessibilityNodeInfo(host)
                placed.indices.forEach { host.addChild(this@KeyboardView, it) }
                return host
            }
            val p = placed.getOrNull(virtualViewId) ?: return null
            @Suppress("DEPRECATION")
            val node = AccessibilityNodeInfo.obtain(this@KeyboardView, virtualViewId)
            node.packageName = context.packageName
            node.className = "android.widget.Button"
            node.setParent(this@KeyboardView)
            node.contentDescription = describe(p.key)
            val bounds = Rect(p.touch.left.toInt(), p.touch.top.toInt(), p.touch.right.toInt(), p.touch.bottom.toInt())
            @Suppress("DEPRECATION")
            node.setBoundsInParent(bounds)
            val origin = IntArray(2).also { getLocationOnScreen(it) }
            bounds.offset(origin[0], origin[1])
            node.setBoundsInScreen(bounds)
            node.isEnabled = true
            node.isClickable = true
            node.isVisibleToUser = true
            node.isAccessibilityFocused = focusedKey == virtualViewId
            node.addAction(
                if (focusedKey == virtualViewId) AccessibilityNodeInfo.AccessibilityAction.ACTION_CLEAR_ACCESSIBILITY_FOCUS
                else AccessibilityNodeInfo.AccessibilityAction.ACTION_ACCESSIBILITY_FOCUS
            )
            node.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK)
            return node
        }

        override fun performAction(virtualViewId: Int, action: Int, arguments: Bundle?): Boolean {
            val p = placed.getOrNull(virtualViewId) ?: return false
            return when (action) {
                AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS -> {
                    focusedKey = virtualViewId
                    announce(virtualViewId, AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED)
                    invalidate()
                    true
                }
                AccessibilityNodeInfo.ACTION_CLEAR_ACCESSIBILITY_FOCUS -> {
                    focusedKey = -1
                    announce(virtualViewId, AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUS_CLEARED)
                    true
                }
                AccessibilityNodeInfo.ACTION_CLICK -> {
                    if (p.key.code == KeyCode.LANGUAGE) listener?.onSwitchLanguage() else listener?.onKey(p.key, p.key.output)
                    announce(virtualViewId, AccessibilityEvent.TYPE_VIEW_CLICKED)
                    true
                }
                else -> false
            }
        }
    }

    override fun getAccessibilityNodeProvider(): AccessibilityNodeProvider = provider

    private fun announce(id: Int, type: Int) {
        val p = placed.getOrNull(id) ?: return
        val manager = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        if (!manager.isEnabled) return
        @Suppress("DEPRECATION")
        val event = AccessibilityEvent.obtain(type)
        event.packageName = context.packageName
        event.className = "android.widget.Button"
        event.contentDescription = describe(p.key)
        event.setSource(this, id)
        parent?.requestSendAccessibilityEvent(this, event)
    }

    override fun dispatchHoverEvent(event: MotionEvent): Boolean {
        val manager = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        if (!manager.isTouchExplorationEnabled) return super.dispatchHoverEvent(event)
        val hit = Geometry.hit(placed, event.x, event.y)
        val id = placed.indexOf(hit)
        if (event.action == MotionEvent.ACTION_HOVER_EXIT) {
            hoveredKey = -1
        } else if (id >= 0 && id != hoveredKey) {
            hoveredKey = id
            announce(id, AccessibilityEvent.TYPE_VIEW_HOVER_ENTER)
        }
        return true
    }

    /** Used to time double taps on shift. */
    fun now(): Long = SystemClock.uptimeMillis()
}
