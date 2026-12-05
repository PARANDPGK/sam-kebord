package com.pgk.keyboard.keyboard.suggestions

import com.pgk.keyboard.language.dictionary.Dictionary
import com.pgk.keyboard.language.dictionary.UserModel
import com.pgk.keyboard.language.normalization.Normalizer

enum class Kind { TYPED, COMPLETION, CORRECTION, NEXT, EMOJI, SHORTCUT }

data class Suggestion(val text: String, val kind: Kind)

data class SuggestOptions(
    val predictive: Boolean = true,
    val correction: Boolean = true,
    val nextWord: Boolean = true,
    val emoji: Boolean = true,
    val personalized: Boolean = true,
    val shortcuts: Map<String, String> = emptyMap(),
)

class SuggestionEngine(
    private val dictionary: Dictionary,
    private val user: UserModel,
    private val bigrams: Map<String, List<String>> = emptyMap(),
    private val emojiWords: Map<String, String> = emptyMap(),
) {
    fun suggest(current: String, previous: String, options: SuggestOptions): List<Suggestion> {
        val out = LinkedHashMap<String, Suggestion>()
        fun add(text: String, kind: Kind) { if (text !in out) out[text] = Suggestion(text, kind) }

        if (current.isEmpty()) {
            if (previous.isNotEmpty() && options.nextWord && options.predictive) {
                if (options.personalized) user.next(previous).forEach { add(it, Kind.NEXT) }
                bigrams[Normalizer.matchKey(previous)].orEmpty().forEach { add(it, Kind.NEXT) }
            }
            val result = out.values.take(3).toMutableList()
            if (options.emoji) emojiWords[Normalizer.matchKey(previous)]?.let {
                if (result.size == 3) result.removeAt(2)
                result.add(Suggestion(it, Kind.EMOJI))
            }
            return result
        }

        options.shortcuts[current]?.let { add(it, Kind.SHORTCUT) }
        if (!options.predictive && !options.correction) return out.values.toList()
        add(current, Kind.TYPED)
        val known = dictionary.lookup(current) != null
        if (options.correction && !known) {
            corrections(current).take(2).forEach { add(matchCase(current, it), Kind.CORRECTION) }
        }
        if (options.predictive) {
            if (options.personalized) user.completions(current).forEach { add(it, Kind.COMPLETION) }
            dictionary.completions(current).sortedBy { score(it.word, it.rank, previous, options) }
                .take(6).forEach { add(matchCase(current, it.word), Kind.COMPLETION) }
        }
        val result = out.values.take(3).toMutableList()
        if (options.emoji) emojiWords[Normalizer.matchKey(current)]?.let {
            if (result.size == 3) result.removeAt(2)
            result.add(Suggestion(it, Kind.EMOJI))
        }
        return result
    }

    private fun score(word: String, rank: Int, previous: String, options: SuggestOptions): Int {
        var s = rank
        if (options.personalized) s -= user.count(word) * 200
        if (previous.isNotEmpty() && bigrams[Normalizer.matchKey(previous)]?.contains(word) == true) s -= 500
        return s
    }

    fun corrections(word: String): List<String> {
        val key = Normalizer.matchKey(word)
        if (key.length < 3 || key.any { it.isDigit() }) return emptyList()
        val max = if (key.length >= 6) 2 else 1
        return dictionary.entries.asSequence()
            .filter { kotlin.math.abs(it.key.length - key.length) <= max }
            .map { it to distance(key, it.key, max) }
            .filter { it.second in 1..max }
            .sortedWith(compareBy({ it.second }, { it.first.rank }))
            .map { it.first.word }
            .take(3)
            .toList()
    }

    /**
     * The replacement to apply when a separator is typed, or null.
     * Deliberately conservative: unknown, never-learned words one edit away from a common word.
     */
    fun autoReplacement(word: String, options: SuggestOptions): String? {
        options.shortcuts[word]?.let { return it }
        if (!options.correction || word.length < 3) return null
        if (dictionary.lookup(word) != null || user.count(word) > 0) return null
        if (word.drop(1).any { it.isUpperCase() }) return null
        val key = Normalizer.matchKey(word)
        val best = corrections(word).firstOrNull() ?: return null
        if (distance(key, Normalizer.matchKey(best), 1) != 1) return null
        return matchCase(word, best)
    }

    companion object {
        fun matchCase(typed: String, candidate: String): String = when {
            typed.length > 1 && typed.all { !it.isLetter() || it.isUpperCase() } && typed.any { it.isUpperCase() } ->
                candidate.uppercase()
            typed.firstOrNull()?.isUpperCase() == true -> candidate.replaceFirstChar { it.uppercaseChar() }
            else -> candidate
        }

        /** Optimal string alignment distance; returns max+1 as soon as it exceeds [max]. */
        fun distance(a: String, b: String, max: Int): Int {
            if (kotlin.math.abs(a.length - b.length) > max) return max + 1
            var prev2 = IntArray(b.length + 1)
            var prev = IntArray(b.length + 1) { it }
            for (i in 1..a.length) {
                val cur = IntArray(b.length + 1)
                cur[0] = i
                var best = i
                for (j in 1..b.length) {
                    val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                    var v = minOf(cur[j - 1] + 1, prev[j] + 1, prev[j - 1] + cost)
                    if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) v = minOf(v, prev2[j - 2] + 1)
                    cur[j] = v
                    best = minOf(best, v)
                }
                if (best > max) return max + 1
                prev2 = prev
                prev = cur
            }
            return minOf(prev[b.length], max + 1)
        }
    }
}
