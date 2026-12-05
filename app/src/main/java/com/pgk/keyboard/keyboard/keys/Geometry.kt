package com.pgk.keyboard.keyboard.keys

data class Box(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val centerX get() = (left + right) / 2f
    val centerY get() = (top + bottom) / 2f
    val width get() = right - left
    val height get() = bottom - top
    fun contains(x: Float, y: Float) = x >= left && x < right && y >= top && y < bottom
}

/** [touch] tiles the whole keyboard (no dead gaps); [visual] is the drawn cap. */
data class PlacedKey(val key: Key, val touch: Box, val visual: Box)

object Geometry {
    fun place(layout: KeyboardLayout, width: Float, height: Float, hGap: Float, vGap: Float): List<PlacedKey> {
        if (layout.rows.isEmpty() || width <= 0f || height <= 0f) return emptyList()
        val rowHeight = height / layout.rows.size
        // All rows share one unit so that letter keys have equal width across rows.
        val maxWeight = layout.rows.maxOf { it.totalWeight }
        val out = ArrayList<PlacedKey>()
        layout.rows.forEachIndexed { r, row ->
            val unit = width / maxWeight
            val extra = (maxWeight - row.totalWeight) / 2f
            var x = (row.indent + extra) * unit
            val top = r * rowHeight
            row.keys.forEachIndexed { i, key ->
                val w = key.weight * unit
                val touchLeft = if (i == 0) 0f else x
                val touchRight = if (i == row.keys.lastIndex) width else x + w
                out.add(
                    PlacedKey(
                        key,
                        Box(touchLeft, top, touchRight, top + rowHeight),
                        Box(x + hGap / 2f, top + vGap / 2f, x + w - hGap / 2f, top + rowHeight - vGap / 2f),
                    )
                )
                x += w
            }
        }
        return out
    }

    fun hit(keys: List<PlacedKey>, x: Float, y: Float): PlacedKey? =
        keys.firstOrNull { it.touch.contains(x, y) }
            ?: keys.minByOrNull {
                val dx = it.visual.centerX - x
                val dy = it.visual.centerY - y
                dx * dx + dy * dy
            }
}
