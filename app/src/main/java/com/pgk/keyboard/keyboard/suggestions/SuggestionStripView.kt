package com.pgk.keyboard.keyboard.suggestions

import android.content.Context
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import com.pgk.keyboard.design.theme.Palette
import com.pgk.keyboard.design.tokens.dp
import com.pgk.keyboard.design.tokens.label
import com.pgk.keyboard.design.tokens.pressable

class SuggestionStripView(context: Context) : LinearLayout(context) {
    var onPick: (Suggestion) -> Unit = {}

    init { layoutDirection = LAYOUT_DIRECTION_LTR }

    /** [message] is shown for loading and empty states. */
    fun show(items: List<Suggestion>, palette: Palette, message: String = "") {
        removeAllViews()
        if (items.isEmpty()) {
            val text = context.label(message, 13f, palette.textSecondary)
            text.gravity = Gravity.CENTER
            addView(text, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
            return
        }
        items.forEachIndexed { index, item ->
            if (index > 0) {
                val divider = View(context)
                divider.setBackgroundColor(palette.divider)
                val params = LayoutParams(context.dp(1), context.dp(18))
                params.gravity = Gravity.CENTER_VERTICAL
                addView(divider, params)
            }
            val emphasised = item.kind == Kind.CORRECTION || item.kind == Kind.SHORTCUT
            val text = context.label(item.text, 16f, if (emphasised) palette.accent else palette.textPrimary)
            text.gravity = Gravity.CENTER
            text.maxLines = 1
            text.ellipsize = TextUtils.TruncateAt.MIDDLE
            text.background = pressable(0, palette.keyPressed, context.dp(10).toFloat())
            text.setOnClickListener { onPick(item) }
            addView(text, LayoutParams(0, LayoutParams.MATCH_PARENT, if (item.kind == Kind.EMOJI) 0.5f else 1f))
        }
    }
}
