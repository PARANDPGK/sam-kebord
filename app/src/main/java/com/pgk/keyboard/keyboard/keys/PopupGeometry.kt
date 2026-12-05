package com.pgk.keyboard.keyboard.keys

/** Placement of the long-press popup. Always fully inside the given area. */
data class PopupPlan(val box: Box, val columns: Int, val rows: Int, val cellWidth: Float, val cellHeight: Float, val count: Int) {
    fun cell(i: Int): Box {
        val l = box.left + (i % columns) * cellWidth
        // The first row sits nearest to the finger (bottom).
        val t = box.bottom - (i / columns + 1) * cellHeight
        return Box(l, t, l + cellWidth, t + cellHeight)
    }

    /** Nearest cell to a touch point, so the finger never has to be inside the popup. */
    fun select(x: Float, y: Float): Int {
        val column = ((x - box.left) / cellWidth).toInt().coerceIn(0, columns - 1)
        val row = ((box.bottom - y) / cellHeight).toInt().coerceIn(0, rows - 1)
        return (row * columns + column).coerceAtMost(count - 1)
    }

    companion object {
        fun of(count: Int, anchor: Box, areaWidth: Float, cellWidth: Float, cellHeight: Float): PopupPlan {
            val columns = minOf(count, 7, maxOf(1, (areaWidth / cellWidth).toInt()))
            val rows = (count + columns - 1) / columns
            val w = columns * cellWidth
            val h = rows * cellHeight
            val left = (anchor.centerX - cellWidth / 2f).coerceIn(0f, maxOf(0f, areaWidth - w))
            val top = maxOf(0f, anchor.top - h)
            return PopupPlan(Box(left, top, left + w, top + h), columns, rows, cellWidth, cellHeight, count)
        }
    }
}
