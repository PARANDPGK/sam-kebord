package com.pgk.keyboard.panels.media

import android.content.Context
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.pgk.keyboard.design.theme.Palette
import com.pgk.keyboard.design.tokens.dp
import com.pgk.keyboard.design.tokens.label
import com.pgk.keyboard.panels.tools.PanelFrame

/** Used for features that need an online provider; PGK ships with none configured. */
object UnavailablePanel {
    fun create(context: Context, title: String, reason: String, palette: Palette, onBack: () -> Unit): PanelFrame {
        val panel = PanelFrame(context, title, palette, onBack)
        val text = context.label(reason, 14f, palette.textSecondary).apply {
            gravity = Gravity.CENTER
            setPadding(context.dp(24), context.dp(16), context.dp(24), context.dp(16))
        }
        panel.body.addView(text, FrameLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT))
        return panel
    }
}
