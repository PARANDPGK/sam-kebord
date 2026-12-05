package com.pgk.keyboard.settings.components

import android.app.Activity
import android.app.AlertDialog
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Switch
import com.pgk.keyboard.design.theme.Palette
import com.pgk.keyboard.design.tokens.Dimens
import com.pgk.keyboard.design.tokens.dp
import com.pgk.keyboard.design.tokens.label
import com.pgk.keyboard.design.tokens.pressable
import com.pgk.keyboard.design.tokens.rounded
import com.pgk.keyboard.platform.locale.L

/** Rows grouped into rounded cards. */
class SettingsUi(private val activity: Activity, private val palette: Palette, private val page: LinearLayout) {
    private var card: LinearLayout? = null

    fun section(title: String? = null) {
        if (title != null) {
            val header = activity.label(title, 14f, palette.textSecondary)
            header.setPadding(activity.dp(20), activity.dp(14), activity.dp(20), activity.dp(6))
            page.addView(header)
        }
        val next = LinearLayout(activity)
        next.orientation = LinearLayout.VERTICAL
        next.background = rounded(palette.card, activity.dp(Dimens.CARD_RADIUS).toFloat())
        next.clipToOutline = true
        val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        params.bottomMargin = activity.dp(12)
        page.addView(next, params)
        card = next
    }

    private fun target(): LinearLayout = card ?: run { section(); card!! }

    private fun add(view: View) {
        val box = target()
        if (box.childCount > 0) {
            val line = View(activity)
            line.setBackgroundColor(palette.divider)
            val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1)
            params.marginStart = activity.dp(20)
            params.marginEnd = activity.dp(20)
            box.addView(line, params)
        }
        box.addView(view)
    }

    private fun row(title: String, summary: String?, onClick: (() -> Unit)?): LinearLayout {
        val row = LinearLayout(activity)
        row.gravity = Gravity.CENTER_VERTICAL
        row.minimumHeight = activity.dp(Dimens.SETTING_ROW_MIN)
        row.setPadding(activity.dp(20), activity.dp(10), activity.dp(20), activity.dp(10))
        val texts = LinearLayout(activity)
        texts.orientation = LinearLayout.VERTICAL
        texts.addView(activity.label(title, 17f, palette.textPrimary))
        if (!summary.isNullOrEmpty()) texts.addView(activity.label(summary, 13f, palette.textSecondary))
        row.addView(texts, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        if (onClick != null) {
            row.background = pressable(0, palette.keyPressed, 0f)
            row.setOnClickListener { onClick() }
        }
        return row
    }

    fun navigate(title: String, summary: String? = null, onClick: () -> Unit) = add(row(title, summary, onClick))

    fun info(title: String, summary: String? = null) = add(row(title, summary, null))

    fun toggle(title: String, summary: String?, value: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
        val switch = Switch(activity)
        switch.isChecked = value
        switch.isEnabled = enabled
        switch.contentDescription = title
        val row = row(title, summary, if (enabled) ({ switch.toggle() }) else null)
        switch.setOnCheckedChangeListener { _, checked -> onChange(checked) }
        row.addView(switch)
        add(row)
    }

    fun <T> choice(title: String, options: List<Pair<T, String>>, value: T, onChange: (T) -> Unit) {
        val index = options.indexOfFirst { it.first == value }
        add(row(title, options.getOrNull(index)?.second) {
            AlertDialog.Builder(activity)
                .setTitle(title)
                .setSingleChoiceItems(options.map { it.second }.toTypedArray(), index) { dialog, which ->
                    dialog.dismiss()
                    onChange(options[which].first)
                }
                .setNegativeButton(L.t("Cancel", "انصراف"), null)
                .show()
        })
    }

    /** [onPreview] fires while dragging, [onChange] when the finger lifts. */
    fun slider(
        title: String, value: Int, range: IntRange, step: Int, format: (Int) -> String,
        onPreview: (Int) -> Unit = {}, onChange: (Int) -> Unit,
    ) {
        val column = LinearLayout(activity)
        column.orientation = LinearLayout.VERTICAL
        column.setPadding(activity.dp(20), activity.dp(10), activity.dp(20), activity.dp(10))
        val heading = activity.label("$title: ${format(value)}", 16f, palette.textPrimary)
        column.addView(heading)
        val bar = SeekBar(activity)
        bar.max = (range.last - range.first) / step
        bar.progress = (value - range.first) / step
        bar.contentDescription = title
        bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val next = range.first + progress * step
                heading.text = "$title: ${format(next)}"
                if (fromUser) onPreview(next)
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                onChange(range.first + bar.progress * step)
            }
        })
        column.addView(bar, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, activity.dp(40)))
        add(column)
    }

    fun view(view: View) = add(view)

    fun confirm(title: String, message: String, action: () -> Unit) {
        AlertDialog.Builder(activity)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton(L.t("Confirm", "تایید")) { _, _ -> action() }
            .setNegativeButton(L.t("Cancel", "انصراف"), null)
            .show()
    }
}
