package com.pgk.keyboard.panels.editing

import android.content.Context
import android.view.KeyEvent
import android.widget.LinearLayout
import android.widget.Toast
import com.pgk.keyboard.core.input.InputController
import com.pgk.keyboard.design.theme.Palette
import com.pgk.keyboard.design.tokens.chip
import com.pgk.keyboard.design.tokens.dp
import com.pgk.keyboard.panels.tools.PanelFrame
import com.pgk.keyboard.platform.locale.L

object EditingPanel {
    fun create(context: Context, palette: Palette, input: InputController, onBack: () -> Unit): PanelFrame {
        val panel = PanelFrame(context, L.t("Text editing", "ویرایش متن"), palette, onBack)
        var selecting = false
        val column = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

        fun menu(id: Int) {
            if (!input.menuAction(id)) {
                Toast.makeText(context, L.t("Not supported in this field", "در این کادر پشتیبانی نمی‌شود"), Toast.LENGTH_SHORT).show()
            }
        }

        fun row(vararg cells: Pair<String, () -> Unit>) {
            val line = LinearLayout(context)
            line.layoutDirection = LinearLayout.LAYOUT_DIRECTION_LTR
            for ((text, action) in cells) {
                val button = context.chip(text, palette) { action() }
                val params = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
                params.setMargins(context.dp(3), context.dp(3), context.dp(3), context.dp(3))
                line.addView(button, params)
            }
            column.addView(line, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        }

        val selectLabel = L.t("Select", "انتخاب")
        row(
            "↑" to { input.sendKey(KeyEvent.KEYCODE_DPAD_UP, selecting) },
            "⇤" to { input.sendKey(KeyEvent.KEYCODE_MOVE_HOME, selecting) },
            "⇥" to { input.sendKey(KeyEvent.KEYCODE_MOVE_END, selecting) },
            "⌫" to { input.backspace() },
        )
        var selectButton: android.widget.TextView? = null
        row(
            "←" to { input.moveCursor(-1, selecting) },
            selectLabel to {
                selecting = !selecting
                selectButton?.text = if (selecting) "✓ $selectLabel" else selectLabel
            },
            "→" to { input.moveCursor(1, selecting) },
            L.t("Select all", "انتخاب همه") to { menu(android.R.id.selectAll) },
        )
        selectButton = (column.getChildAt(1) as LinearLayout).getChildAt(1) as android.widget.TextView
        row(
            "↓" to { input.sendKey(KeyEvent.KEYCODE_DPAD_DOWN, selecting) },
            L.t("Cut", "برش") to { menu(android.R.id.cut) },
            L.t("Copy", "کپی") to { menu(android.R.id.copy) },
            L.t("Paste", "چسباندن") to { menu(android.R.id.paste) },
        )
        row(
            L.t("Undo", "واگرد") to { menu(android.R.id.undo) },
            L.t("Redo", "ازنو") to { menu(android.R.id.redo) },
        )
        panel.body.addView(column)
        return panel
    }
}
