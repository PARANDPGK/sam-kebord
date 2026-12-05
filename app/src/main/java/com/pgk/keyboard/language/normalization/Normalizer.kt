package com.pgk.keyboard.language.normalization

/** Builds comparison keys only. Text typed by the user is never rewritten. */
object Normalizer {
    fun matchKey(word: String): String {
        val sb = StringBuilder(word.length)
        for (c in word) {
            when {
                c == 'ي' || c == 'ى' -> sb.append('ی')
                c == 'ك' -> sb.append('ک')
                c == '\u200C' || c == '\u200D' || c == 'ـ' -> Unit
                c in '\u064B'..'\u065F' || c == '\u0670' -> Unit
                c == '’' -> sb.append('\'')
                else -> sb.append(c.lowercaseChar())
            }
        }
        return sb.toString()
    }

    fun isPersian(word: String): Boolean = word.any { it in '\u0600'..'\u06FF' }

    fun isWordChar(c: Char): Boolean =
        Character.isLetter(c) || c == '\u200C' || c == '\'' || c == '’' ||
            c in '\u064B'..'\u065F' || c == '\u0670'

    /** The unfinished word that ends at the cursor, or "". */
    fun currentWord(beforeCursor: CharSequence): String {
        var i = beforeCursor.length
        while (i > 0 && isWordChar(beforeCursor[i - 1])) i--
        return beforeCursor.substring(i, beforeCursor.length)
    }

    /** The last finished word before the current one (within the same sentence). */
    fun previousWord(beforeCursor: CharSequence): String {
        var i = beforeCursor.length - currentWord(beforeCursor).length
        var sawSpace = false
        while (i > 0 && beforeCursor[i - 1] == ' ') { i--; sawSpace = true }
        if (!sawSpace) return ""
        return currentWord(beforeCursor.subSequence(0, i))
    }
}
