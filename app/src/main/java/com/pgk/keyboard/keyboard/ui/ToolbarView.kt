package com.pgk.keyboard.keyboard.ui

import android.content.Context
import android.view.Gravity
import android.widget.LinearLayout
import com.pgk.keyboard.R
import com.pgk.keyboard.design.theme.Palette
import com.pgk.keyboard.design.tokens.iconButton
import com.pgk.keyboard.platform.locale.L
import com.pgk.keyboard.settings.data.Tool

object ToolInfo {
    fun icon(tool: Tool): Int = when (tool) {
        Tool.EMOJI -> R.drawable.ic_emoji
        Tool.CLIPBOARD -> R.drawable.ic_clipboard
        Tool.EDITING -> R.drawable.ic_editing
        Tool.SETTINGS -> R.drawable.ic_settings
        Tool.VOICE -> R.drawable.ic_mic
        Tool.ONE_HANDED -> R.drawable.ic_one_hand
        Tool.FLOATING -> R.drawable.ic_floating
        Tool.TRANSLATE -> R.drawable.ic_translate
        Tool.GIF -> R.drawable.ic_gif
        Tool.STICKERS -> R.drawable.ic_sticker
    }

    fun name(tool: Tool): String = when (tool) {
        Tool.EMOJI -> L.t("Emoji", "شکلک")
        Tool.CLIPBOARD -> L.t("Clipboard", "کلیپ‌بورد")
        Tool.EDITING -> L.t("Text editing", "ویرایش متن")
        Tool.SETTINGS -> L.t("Keyboard settings", "تنظیمات صفحه‌کلید")
        Tool.VOICE -> L.t("Voice input", "تایپ صوتی")
        Tool.ONE_HANDED -> L.t("One-handed", "یک‌دستی")
        Tool.FLOATING -> L.t("Floating", "شناور")
        Tool.TRANSLATE -> L.t("Translate", "ترجمه")
        Tool.GIF -> L.t("GIF", "گیف")
        Tool.STICKERS -> L.t("Stickers", "استیکر")
    }
}

class ToolbarView(context: Context) : LinearLayout(context) {
    init {
        layoutDirection = LAYOUT_DIRECTION_LTR
        gravity = Gravity.CENTER_VERTICAL
    }

    /** Shows at most six tools so the bar stays balanced; the rest live under More. */
    fun show(tools: List<Tool>, palette: Palette, onTool: (Tool) -> Unit, onMore: () -> Unit) {
        removeAllViews()
        for (tool in tools.take(6)) {
            addView(
                context.iconButton(ToolInfo.icon(tool), ToolInfo.name(tool), palette) { onTool(tool) },
                LayoutParams(0, LayoutParams.MATCH_PARENT, 1f),
            )
        }
        addView(
            context.iconButton(R.drawable.ic_more, L.t("More tools", "ابزارهای بیشتر"), palette, onMore),
            LayoutParams(0, LayoutParams.MATCH_PARENT, 1f),
        )
    }
}
