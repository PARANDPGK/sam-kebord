package com.pgk.keyboard.language.dictionary

import com.pgk.keyboard.language.normalization.Normalizer

data class Entry(val word: String, val key: String, val rank: Int)

/** Immutable frequency-ordered word list. Line order = frequency rank. */
class Dictionary(words: List<String>) {
    val entries: List<Entry> = words.asSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("#") }
        .map { it to Normalizer.matchKey(it) }
        .distinctBy { it.second }
        .mapIndexed { i, p -> Entry(p.first, p.second, i) }
        .toList()

    private val byKey: Map<String, Entry> = entries.associateBy { it.key }
    private val sorted: List<Entry> = entries.sortedBy { it.key }

    fun lookup(word: String): Entry? = byKey[Normalizer.matchKey(word)]

    fun completions(prefix: String, limit: Int = 64): List<Entry> {
        val key = Normalizer.matchKey(prefix)
        if (key.isEmpty()) return emptyList()
        var lo = 0
        var hi = sorted.size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (sorted[mid].key < key) lo = mid + 1 else hi = mid
        }
        val out = ArrayList<Entry>()
        while (lo < sorted.size && sorted[lo].key.startsWith(key)) out.add(sorted[lo++])
        out.sortBy { it.rank }
        return if (out.size > limit) out.subList(0, limit) else out
    }
}
