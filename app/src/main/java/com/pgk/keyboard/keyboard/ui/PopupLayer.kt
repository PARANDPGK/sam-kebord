package com.pgk.keyboard.keyboard.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import com.pgk.keyboard.design.theme.Palette
import com.pgk.keyboard.design.tokens.Dimens
import com.pgk.keyboard.design.tokens.dpf
import com.pgk.keyboard.keyboard.keys.PopupPlan

/** Draws long-press alternatives above everything. It never receives touches. */
class PopupLayer(context: Context) : View(context) {
    private var plan: PopupPlan? = null
    private var items: List<String> = emptyList()
    private var selected = 0
    private var palette = Palette.LIGHT
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val rect = RectF()

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    fun show(plan: PopupPlan, items: List<String>, selected: Int, palette: Palette, animate: Boolean) {
        this.plan = plan
        this.items = items
        this.selected = selected
        this.palette = palette
        if (animate) { alpha = 0f; animate().alpha(1f).setDuration(70).start() } else alpha = 1f
        invalidate()
    }

    fun select(index: Int) {
        if (index != selected) { selected = index; invalidate() }
    }

    fun hide() {
        animate().cancel()
        plan = null
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val p = plan ?: return
        val radius = context.dpf(Dimens.KEY_RADIUS * 1.5f)
        fill.color = palette.popup
        fill.setShadowLayer(context.dpf(6f), 0f, context.dpf(2f), 0x44000000)
        rect.set(p.box.left, p.box.top, p.box.right, p.box.bottom)
        canvas.drawRoundRect(rect, radius, radius, fill)
        fill.clearShadowLayer()
        text.textSize = context.dpf(Dimens.LABEL_SP.toFloat())
        items.forEachIndexed { i, item ->
            val c = p.cell(i)
            if (i == selected) {
                fill.color = palette.accent
                rect.set(c.left + 4, c.top + 4, c.right - 4, c.bottom - 4)
                canvas.drawRoundRect(rect, radius, radius, fill)
            }
            text.color = if (i == selected) palette.onAccent else palette.textPrimary
            val shown = printable(item)
            text.textSize = context.dpf(if (shown.length > 2) 15f else 22f)
            canvas.drawText(shown, c.centerX, c.centerY - (text.ascent() + text.descent()) / 2f, text)
        }
    }

    private fun printable(s: String): String =
        if (s.length == 1 && s[0] in 'ً'..'ْ') "◌$s" else s
}
