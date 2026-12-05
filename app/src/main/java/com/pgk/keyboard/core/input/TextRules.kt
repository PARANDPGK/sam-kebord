package com.pgk.keyboard.core.input

enum class ShiftState { OFF, ON, AUTO, LOCKED }

object TextRules {
    private const val DOUBLE_TAP_MS = 350L

    fun onShiftTap(state: ShiftState, now: Long, lastTap: Long): ShiftState = when {
        state == ShiftState.LOCKED -> ShiftState.OFF
        now - lastTap <= DOUBLE_TAP_MS -> ShiftState.LOCKED
        state == ShiftState.OFF -> ShiftState.ON
        else -> ShiftState.OFF
    }

    fun afterCharacter(state: ShiftState): ShiftState =
        if (state == ShiftState.LOCKED) state else ShiftState.OFF

    /** Capitalise at the start of a field, a line, or a sentence. */
    fun shouldCapitalize(beforeCursor: CharSequence): Boolean {
        var i = beforeCursor.length
        var spaces = 0
        while (i > 0 && beforeCursor[i - 1] == ' ') { i--; spaces++ }
        if (i == 0 || beforeCursor[i - 1] == '\n') return true
        return spaces > 0 && beforeCursor[i - 1] in ".!?؟"
    }

    /** True when "word␠" followed by another space should become "word.␠". */
    fun isDoubleSpacePeriod(beforeCursor: CharSequence): Boolean {
        val n = beforeCursor.length
        return n >= 2 && beforeCursor[n - 1] == ' ' && Character.isLetterOrDigit(beforeCursor[n - 2])
    }

    /** Punctuation that should hug the preceding word after an auto-inserted space. */
    fun swallowsSpace(punctuation: String): Boolean = punctuation in setOf(".", ",", "!", "?", "،", "؟", "؛", ":", ";")

    /**
     * UTF-16 length that one backspace removes: a whole emoji sequence, a CRLF,
     * otherwise a single code point (so Persian diacritics and ZWNJ delete one at a time).
     */
    fun backspaceLength(before: CharSequence): Int {
        val n = before.length
        if (n == 0) return 0
        if (n >= 2 && before[n - 2] == '\r' && before[n - 1] == '\n') return 2
        if (before[n - 1] == '\u20E3') {
            var k = n - 1
            if (k > 0 && before[k - 1] == '\uFE0F') k--
            if (k > 0 && (before[k - 1] in '0'..'9' || before[k - 1] == '#' || before[k - 1] == '*')) k--
            return n - k
        }
        var i = n
        fun cpAt(end: Int): Int = Character.codePointBefore(before, end)
        fun width(cp: Int) = Character.charCount(cp)
        var cp = cpAt(i)
        i -= width(cp)

        if (isRegional(cp)) {
            var run = 1
            var j = i
            while (j > 0 && isRegional(cpAt(j))) { j -= width(cpAt(j)); run++ }
            if (run % 2 == 0) i -= width(cpAt(i))
            return n - i
        }
        while (true) {
            // Skip back over modifiers that belong to the preceding emoji.
            while (i > 0 && isExtender(cp)) {
                val p = cpAt(i)
                if (isEmojiBase(p) || isExtender(p)) { cp = p; i -= width(p) } else break
            }
            if (i > 0 && cpAt(i) == 0x200D && isEmojiBase(cp)) {
                val joiner = i - 1
                if (joiner > 0 && (isEmojiBase(cpAt(joiner)) || isExtender(cpAt(joiner)))) {
                    i = joiner
                    cp = cpAt(i)
                    i -= width(cp)
                    continue
                }
            }
            break
        }
        return n - i
    }

    private fun isRegional(cp: Int) = cp in 0x1F1E6..0x1F1FF
    private fun isExtender(cp: Int) =
        cp == 0xFE0F || cp == 0xFE0E || cp == 0x20E3 || cp in 0x1F3FB..0x1F3FF || cp in 0xE0020..0xE007F
    private fun isEmojiBase(cp: Int) =
        (cp in 0x1F000..0x1FAFF && cp !in 0x1F3FB..0x1F3FF) || cp in 0x2600..0x27BF || cp in 0x2300..0x23FF
}
