package com.pgk.keyboard.panels.emoji

import android.content.Context
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.GridView
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import com.pgk.keyboard.R
import com.pgk.keyboard.design.theme.Palette
import com.pgk.keyboard.design.tokens.chip
import com.pgk.keyboard.design.tokens.dp
import com.pgk.keyboard.design.tokens.iconButton
import com.pgk.keyboard.design.tokens.label
import com.pgk.keyboard.design.tokens.pressable
import com.pgk.keyboard.panels.tools.PanelFrame
import com.pgk.keyboard.platform.locale.L

class EmojiPanel(
    context: Context,
    private val repository: EmojiRepository,
    private val palette: Palette,
    private val usage: LinkedHashMap<String, Int>,
    private var tone: Int,
    private val onTone: (Int) -> Unit,
    private val onEmoji: (String) -> Unit,
    onSearch: () -> Unit,
    onDelete: () -> Unit,
    onBack: () -> Unit,
) : LinearLayout(context) {

    private val frame = PanelFrame(context, "", palette, onBack)
    private val tabs = LinearLayout(context)
    private val grid = GridView(context)
    private val empty = context.label(L.t("Nothing here yet", "هنوز چیزی اینجا نیست"), 14f, palette.textSecondary)
    private var selected = if (usage.isEmpty()) "smileys" else "recent"
    private var shown: List<String> = emptyList()

    private val names = linkedMapOf(
        "recent" to "🕘", "frequent" to "⭐", "smileys" to "😀", "people" to "👍", "nature" to "🐱",
        "food" to "🍎", "activity" to "⚽", "travel" to "🚗", "objects" to "💡", "symbols" to "❤️",
    )

    private val adapter = object : BaseAdapter() {
        override fun getCount() = shown.size
        override fun getItem(position: Int) = shown[position]
        override fun getItemId(position: Int) = position.toLong()
        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val cell = convertView as? TextView ?: TextView(context).apply {
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
                minHeight = context.dp(46)
            }
            cell.text = shown[position]
            return cell
        }
    }

    init {
        orientation = VERTICAL
        frame.header.addView(
            context.chip("🔍 " + L.t("Search emoji", "جستجوی شکلک"), palette) { onSearch() },
            LayoutParams(0, context.dp(36), 3f),
        )
        frame.header.addView(
            context.chip("✋", palette) { toggleTones() }.apply { contentDescription = L.t("Skin tone", "رنگ پوست") },
            LayoutParams(context.dp(44), context.dp(36)),
        )
        frame.header.addView(
            context.iconButton(R.drawable.ic_backspace, L.t("Delete", "حذف"), palette, onDelete),
            LayoutParams(context.dp(48), context.dp(40)),
        )
        grid.numColumns = GridView.AUTO_FIT
        grid.columnWidth = context.dp(46)
        grid.stretchMode = GridView.STRETCH_COLUMN_WIDTH
        grid.adapter = adapter
        grid.setOnItemClickListener { _, _, position, _ -> onEmoji(repository.withTone(shown[position], tone)) }
        frame.body.addView(grid)
        empty.gravity = Gravity.CENTER
        frame.body.addView(empty)
        addView(frame, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
        val scroll = HorizontalScrollView(context)
        scroll.isHorizontalScrollBarEnabled = false
        scroll.addView(tabs)
        addView(scroll, LayoutParams(LayoutParams.MATCH_PARENT, context.dp(42)))
        setBackgroundColor(palette.background)
        show(selected)
    }

    private fun toggleTones() {
        tabs.removeAllViews()
        val samples = listOf("✋", "✋🏻", "✋🏼", "✋🏽", "✋🏾", "✋🏿")
        samples.forEachIndexed { index, sample ->
            tabs.addView(
                context.chip(sample, palette, index == tone) {
                    tone = index
                    onTone(index)
                    show(selected)
                },
                LayoutParams(context.dp(52), context.dp(38)),
            )
        }
    }

    private fun show(category: String) {
        selected = category
        shown = when (category) {
            "recent" -> usage.keys.toList().asReversed().take(40)
            "frequent" -> usage.entries.sortedByDescending { it.value }.map { it.key }.take(40)
            else -> repository.category(category).map { repository.withTone(it.value, tone) }
        }
        adapter.notifyDataSetChanged()
        grid.setSelection(0)
        empty.visibility = if (shown.isEmpty()) View.VISIBLE else View.GONE
        tabs.removeAllViews()
        for ((id, icon) in names) {
            val tab = context.label(icon, 18f, palette.textPrimary)
            tab.gravity = Gravity.CENTER
            tab.contentDescription = id
            tab.background = pressable(if (id == category) palette.keyAction else 0, palette.keyPressed, context.dp(12).toFloat())
            tab.setOnClickListener { show(id) }
            tabs.addView(tab, LayoutParams(context.dp(42), context.dp(38)))
        }
    }
}
