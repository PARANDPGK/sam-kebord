package com.pgk.keyboard.panels.tools

import android.content.Context
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.pgk.keyboard.R
import com.pgk.keyboard.design.theme.Palette
import com.pgk.keyboard.design.tokens.dp
import com.pgk.keyboard.design.tokens.iconButton
import com.pgk.keyboard.design.tokens.label
import com.pgk.keyboard.platform.locale.L

/** Common header (back + title) and body area for every tool panel. */
class PanelFrame(context: Context, title: String, palette: Palette, onBack: () -> Unit) : LinearLayout(context) {
    val header = LinearLayout(context)
    val body = FrameLayout(context)

    init {
        orientation = VERTICAL
        setBackgroundColor(palette.background)
        header.gravity = Gravity.CENTER_VERTICAL
        header.setPadding(context.dp(4), 0, context.dp(4), 0)
        header.addView(
            context.iconButton(R.drawable.ic_back, L.t("Back to keyboard", "بازگشت به صفحه‌کلید"), palette, onBack),
            LayoutParams(context.dp(44), context.dp(40)),
        )
        header.addView(context.label(title, 15f, palette.textPrimary), LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        addView(header, LayoutParams(LayoutParams.MATCH_PARENT, context.dp(42)))
        addView(body, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
    }
}
