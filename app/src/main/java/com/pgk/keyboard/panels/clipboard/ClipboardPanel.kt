package com.pgk.keyboard.panels.clipboard

import android.content.Context
import android.text.TextUtils
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import com.pgk.keyboard.R
import com.pgk.keyboard.design.theme.Palette
import com.pgk.keyboard.design.tokens.chip
import com.pgk.keyboard.design.tokens.dp
import com.pgk.keyboard.design.tokens.iconButton
import com.pgk.keyboard.design.tokens.label
import com.pgk.keyboard.design.tokens.pressable
import com.pgk.keyboard.panels.tools.PanelFrame
import com.pgk.keyboard.platform.locale.L

class ClipboardPanel(
    context: Context,
    private val palette: Palette,
    private val store: ClipboardStore,
    private val snippets: Map<String, String>,
    private val expiryMinutes: Int,
    private val enabled: Boolean,
    private val onEnable: () -> Unit,
    private val onInsert: (String) -> Unit,
    private val onCopy: (String) -> Unit,
    private val onChanged: () -> Unit,
    onBack: () -> Unit,
) {
    val view = PanelFrame(context, L.t("Clipboard", "کلیپ‌بورد"), palette, onBack)
    private val context = view.context
    private val list = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    private var confirmClear = false

    init {
        val scroll = ScrollView(context)
        scroll.addView(list)
        view.body.addView(scroll)
        if (enabled) {
            val clear = context.chip(L.t("Clear all", "پاک کردن همه"), palette) {}
            clear.setOnClickListener {
                if (confirmClear) {
                    store.clear()
                    onChanged()
                    confirmClear = false
                    clear.text = L.t("Clear all", "پاک کردن همه")
                    render()
                } else {
                    confirmClear = true
                    clear.text = L.t("Tap again to confirm", "برای تایید دوباره بزنید")
                }
            }
            view.header.addView(clear)
        }
        render()
    }

    private fun note(text: String) {
        list.addView(context.label(text, 13f, palette.textSecondary).apply {
            setPadding(context.dp(16), context.dp(8), context.dp(16), context.dp(8))
        })
    }

    private fun entry(text: String, onTap: () -> Unit): LinearLayout {
        val row = LinearLayout(context)
        row.gravity = Gravity.CENTER_VERTICAL
        row.background = pressable(palette.key, palette.keyPressed, context.dp(12).toFloat())
        val body = context.label(text, 14f, palette.textPrimary)
        body.maxLines = 2
        body.ellipsize = TextUtils.TruncateAt.END
        body.setPadding(context.dp(12), context.dp(10), context.dp(8), context.dp(10))
        row.addView(body, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        row.setOnClickListener { onTap() }
        val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        params.setMargins(context.dp(8), context.dp(3), context.dp(8), context.dp(3))
        list.addView(row, params)
        return row
    }

    private fun render() {
        list.removeAllViews()
        if (!enabled) {
            note(L.t(
                "Clipboard history is off. When on, text you copy while PGK is active is kept on this device only.",
                "تاریخچه کلیپ‌بورد خاموش است. اگر روشن شود، متنی که هنگام فعال بودن PGK کپی می‌کنید فقط روی همین دستگاه نگه داشته می‌شود.",
            ))
            list.addView(context.chip(L.t("Turn on history", "روشن کردن تاریخچه"), palette, true, onEnable))
        } else {
            val items = store.list(System.currentTimeMillis(), expiryMinutes)
            if (items.isEmpty()) note(L.t("No copied text yet", "هنوز متنی کپی نشده"))
            for (item in items) {
                val row = entry(item.text) { onInsert(item.text) }
                val size = LinearLayout.LayoutParams(context.dp(40), context.dp(40))
                val pin = context.iconButton(R.drawable.ic_pin, L.t("Pin", "سنجاق"), palette) {
                    store.togglePin(item.id); onChanged(); render()
                }
                if (item.pinned) pin.setColorFilter(palette.accent)
                row.addView(pin, size)
                row.addView(context.iconButton(R.drawable.ic_copy, L.t("Copy", "کپی"), palette) { onCopy(item.text) }, size)
                row.addView(context.iconButton(R.drawable.ic_delete, L.t("Delete", "حذف"), palette) {
                    store.delete(item.id); onChanged(); render()
                }, size)
            }
        }
        if (snippets.isNotEmpty()) {
            note(L.t("Text snippets", "متن‌های آماده"))
            snippets.values.forEach { value -> entry(value) { onInsert(value) } }
        }
    }
}
