package com.pgk.keyboard.language.dictionary

import com.pgk.keyboard.language.normalization.Normalizer

/** Words and word pairs learned on this device. Never leaves app storage. */
class UserModel {
    private val words = LinkedHashMap<String, Int>()
    private val pairs = LinkedHashMap<String, Int>()

    @Synchronized
    fun learn(previous: String, word: String) {
        if (word.length < 2 || word.length > 40 || word.any { !Normalizer.isWordChar(it) }) return
        words[word] = (words[word] ?: 0) + 1
        if (previous.isNotEmpty()) {
            val p = "$previous $word"
            pairs[p] = (pairs[p] ?: 0) + 1
        }
        trim(words, 4000)
        trim(pairs, 6000)
    }

    private fun trim(map: LinkedHashMap<String, Int>, max: Int) {
        if (map.size <= max) return
        val drop = map.entries.sortedBy { it.value }.take(map.size - max).map { it.key }
        drop.forEach { map.remove(it) }
    }

    @Synchronized fun count(word: String): Int = words[word] ?: 0

    @Synchronized fun all(): List<Pair<String, Int>> =
        words.entries.map { it.key to it.value }.sortedByDescending { it.second }

    @Synchronized
    fun completions(prefix: String): List<String> {
        val key = Normalizer.matchKey(prefix)
        if (key.isEmpty()) return emptyList()
        // A word typed only once may be a typo; offer it after the second use.
        return words.entries.filter { it.value >= 2 && Normalizer.matchKey(it.key).startsWith(key) }
            .sortedByDescending { it.value }.map { it.key }.take(8)
    }

    @Synchronized
    fun next(previous: String): List<String> {
        val head = "$previous "
        return pairs.entries.filter { it.key.startsWith(head) }
            .sortedByDescending { it.value }.map { it.key.substring(head.length) }.take(5)
    }

    @Synchronized
    fun remove(word: String) {
        words.remove(word)
        pairs.keys.filter { it.startsWith("$word ") || it.endsWith(" $word") }.forEach { pairs.remove(it) }
    }

    @Synchronized fun clear() { words.clear(); pairs.clear() }

    @Synchronized
    fun serialize(): String = buildString {
        words.forEach { append("W\t").append(it.key).append('\t').append(it.value).append('\n') }
        pairs.forEach { append("P\t").append(it.key).append('\t').append(it.value).append('\n') }
    }

    @Synchronized
    fun load(data: String) {
        words.clear(); pairs.clear()
        data.lineSequence().forEach { line ->
            val parts = line.split('\t')
            val n = parts.getOrNull(2)?.toIntOrNull() ?: return@forEach
            if (parts[0] == "W") words[parts[1]] = n else if (parts[0] == "P") pairs[parts[1]] = n
        }
    }
}
