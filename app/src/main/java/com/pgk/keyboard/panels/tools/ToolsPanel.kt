package com.pgk.keyboard.panels.tools

import android.content.Context
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import com.pgk.keyboard.R
import com.pgk.keyboard.design.theme.Palette
import com.pgk.keyboard.design.tokens.Dimens
import com.pgk.keyboard.design.tokens.dp
import com.pgk.keyboard.design.tokens.label
import com.pgk.keyboard.design.tokens.pressable
import com.pgk.keyboard.keyboard.ui.ToolInfo
import com.pgk.keyboard.platform.locale.L
import com.pgk.keyboard.settings.data.Tool

/** Overflow grid with every tool, plus switching to another keyboard. */
object ToolsPanel {
    private val unavailable = setOf(Tool.TRANSLATE, Tool.GIF, Tool.STICKERS)

    fun create(
        context: Context, palette: Palette, order: List<Tool>,
        onTool: (Tool) -> Unit, onSwitchKeyboard: () -> Unit, onBack: () -> Unit,
    ): PanelFrame {
        val panel = PanelFrame(context, L.t("More tools", "ابزارهای بیشتر"), palette, onBack)
        val cells = order.map { tool ->
            val name = if (tool in unavailable) ToolInfo.name(tool) + "\n" + L.t("(unavailable)", "(ناموجود)") else ToolInfo.name(tool)
            Triple(ToolInfo.icon(tool), name, { onTool(tool) })
        } + Triple(R.drawable.ic_globe, L.t("Switch keyboard", "تغییر صفحه‌کلید"), onSwitchKeyboard)

        val column = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        cells.chunked(4).forEach { group ->
            val row = LinearLayout(context)
            group.forEach { (icon, name, action) ->
                val cell = LinearLayout(context)
                cell.orientation = LinearLayout.VERTICAL
                cell.gravity = Gravity.CENTER_HORIZONTAL
                cell.setPadding(context.dp(4), context.dp(10), context.dp(4), context.dp(10))
                cell.background = pressable(0, palette.keyPressed, context.dp(14).toFloat())
                val image = ImageView(context)
                image.setImageResource(icon)
                image.setColorFilter(palette.textPrimary)
                cell.addView(image, LinearLayout.LayoutParams(context.dp(Dimens.ICON + 4), context.dp(Dimens.ICON + 4)))
                val text = context.label(name, 11f, palette.textSecondary)
                text.gravity = Gravity.CENTER
                cell.addView(text)
                cell.contentDescription = name
                cell.setOnClickListener { action() }
                row.addView(cell, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            }
            repeat(4 - group.size) { row.addView(LinearLayout(context), LinearLayout.LayoutParams(0, 1, 1f)) }
            column.addView(row)
        }
        val scroll = ScrollView(context)
        scroll.addView(column)
        panel.body.addView(scroll)
        return panel
    }
}
