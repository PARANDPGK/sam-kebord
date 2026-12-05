package com.pgk.keyboard.keyboard.gestures

import com.pgk.keyboard.language.dictionary.Dictionary
import com.pgk.keyboard.language.normalization.Normalizer
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.ln

data class Pt(val x: Float, val y: Float)

/**
 * Shape-matching swipe decoder: compares the traced path with the ideal path
 * through the key centres of each dictionary word.
 */
class SwipeRecognizer(
    private val dictionary: Dictionary,
    private val centers: Map<Char, Pt>,
    private val keyWidth: Float,
) {
    private val samples = 40

    private fun keyFor(c: Char): Pt? = centers[c] ?: centers[
        when (c) {
            'آ', 'أ', 'إ', 'ء' -> 'ا'
            'ئ' -> 'ی'
            'ؤ' -> 'و'
            'ة', 'ۀ' -> 'ه'
            else -> c
        }
    ]

    private fun idealPath(key: String): List<Pt>? {
        val out = ArrayList<Pt>(key.length)
        for (c in key) {
            if (c == '\'') continue
            val p = keyFor(c) ?: return null
            if (out.lastOrNull() != p) out.add(p)
        }
        return out
    }

    fun recognize(path: List<Pt>, limit: Int = 4): List<String> {
        if (path.size < 2 || keyWidth <= 0f || length(path) < keyWidth) return emptyList()
        val user = resample(path)
        val start = path.first()
        val end = path.last()
        val userLength = length(path)
        val scored = ArrayList<Pair<Float, String>>()
        for (e in dictionary.entries) {
            if (e.key.length < 2) continue
            val first = keyFor(e.key.first()) ?: continue
            val last = keyFor(e.key.last()) ?: continue
            val ds = dist(first, start) / keyWidth
            val de = dist(last, end) / keyWidth
            if (ds > 1.3f || de > 1.3f) continue
            val ideal = idealPath(e.key) ?: continue
            if (ideal.size < 2) continue
            val idealLength = length(ideal)
            if (abs(idealLength - userLength) > maxOf(keyWidth * 3f, userLength * 0.45f)) continue
            val shape = resample(ideal)
            var sum = 0f
            for (i in 0 until samples) sum += dist(user[i], shape[i])
            val cost = sum / samples / keyWidth +
                0.35f * (ds + de) +
                0.15f * abs(idealLength - userLength) / keyWidth +
                0.04f * ln(2f + e.rank)
            if (cost < 2.6f) scored.add(cost to e.word)
        }
        return scored.sortedBy { it.first }.take(limit).map { it.second }
    }

    private fun resample(path: List<Pt>): List<Pt> {
        val total = length(path)
        if (total == 0f) return List(samples) { path.first() }
        val step = total / (samples - 1)
        val out = ArrayList<Pt>(samples)
        out.add(path.first())
        var segment = 0
        var walked = 0f
        for (i in 1 until samples) {
            val target = step * i
            while (segment < path.size - 2 && walked + dist(path[segment], path[segment + 1]) < target) {
                walked += dist(path[segment], path[segment + 1])
                segment++
            }
            val a = path[segment]
            val b = path[segment + 1]
            val len = dist(a, b)
            val t = if (len == 0f) 0f else ((target - walked) / len).coerceIn(0f, 1f)
            out.add(Pt(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t))
        }
        return out
    }

    private fun length(path: List<Pt>): Float {
        var s = 0f
        for (i in 1 until path.size) s += dist(path[i - 1], path[i])
        return s
    }

    private fun dist(a: Pt, b: Pt) = hypot(a.x - b.x, a.y - b.y)

    companion object {
        /** Maps each single-letter key label to its centre. */
        fun centersOf(labels: List<Pair<String, Pt>>): Map<Char, Pt> =
            labels.filter { it.first.length == 1 }
                .associate { Normalizer.matchKey(it.first).firstOrNull().let { c -> (c ?: ' ') to it.second } }
    }
}
