package com.pgk.keyboard.core.security

import com.pgk.keyboard.keyboard.layouts.Variant

enum class EnterAction { NEWLINE, GO, SEARCH, SEND, NEXT, DONE, PREVIOUS }

/** What the keyboard may do in the focused field, derived from EditorInfo. */
data class FieldProfile(
    val variant: Variant = Variant.NORMAL,
    val enter: EnterAction = EnterAction.NEWLINE,
    val sensitive: Boolean = false,
    val allowSuggestions: Boolean = true,
    val allowLearning: Boolean = true,
    val capSentences: Boolean = false,
    val capWords: Boolean = false,
    val capAll: Boolean = false,
    val multiline: Boolean = false,
) {
    companion object {
        // Values mirror android.text.InputType and android.view.inputmethod.EditorInfo.
        private const val CLASS_MASK = 0x0000000f
        private const val VARIATION_MASK = 0x00000ff0
        private const val CLASS_TEXT = 1
        private const val CLASS_NUMBER = 2
        private const val CLASS_PHONE = 3
        private const val CLASS_DATETIME = 4
        private const val NUMBER_DECIMAL = 0x2000
        private const val NUMBER_PASSWORD = 0x10
        private const val TEXT_URI = 0x10
        private const val TEXT_EMAIL = 0x20
        private const val TEXT_WEB_EMAIL = 0xd0
        private const val TEXT_PASSWORD = 0x80
        private const val TEXT_VISIBLE_PASSWORD = 0x90
        private const val TEXT_WEB_PASSWORD = 0xe0
        private const val FLAG_CAP_CHARACTERS = 0x1000
        private const val FLAG_CAP_WORDS = 0x2000
        private const val FLAG_CAP_SENTENCES = 0x4000
        private const val FLAG_MULTI_LINE = 0x20000
        private const val FLAG_NO_SUGGESTIONS = 0x80000
        private const val IME_MASK_ACTION = 0xff
        private const val IME_FLAG_NO_ENTER_ACTION = 0x40000000
        private const val IME_FLAG_NO_PERSONALIZED_LEARNING = 0x1000000

        fun of(inputType: Int, imeOptions: Int): FieldProfile {
            val cls = inputType and CLASS_MASK
            val variation = inputType and VARIATION_MASK
            var variant = Variant.NORMAL
            var sensitive = false
            var suggestions = true
            when (cls) {
                CLASS_NUMBER -> {
                    variant = if (inputType and NUMBER_DECIMAL != 0) Variant.DECIMAL else Variant.NUMBER
                    sensitive = variation == NUMBER_PASSWORD
                    suggestions = false
                }
                CLASS_PHONE -> { variant = Variant.PHONE; suggestions = false }
                CLASS_DATETIME -> { variant = Variant.NUMBER; suggestions = false }
                CLASS_TEXT -> when (variation) {
                    TEXT_PASSWORD, TEXT_VISIBLE_PASSWORD, TEXT_WEB_PASSWORD -> {
                        variant = Variant.PASSWORD; sensitive = true; suggestions = false
                    }
                    TEXT_EMAIL, TEXT_WEB_EMAIL -> { variant = Variant.EMAIL; suggestions = false }
                    TEXT_URI -> { variant = Variant.URI; suggestions = false }
                }
            }
            if (cls == CLASS_TEXT && inputType and FLAG_NO_SUGGESTIONS != 0) suggestions = false
            val multiline = cls == CLASS_TEXT && inputType and FLAG_MULTI_LINE != 0
            val enter = if (imeOptions and IME_FLAG_NO_ENTER_ACTION != 0) EnterAction.NEWLINE
            else when (imeOptions and IME_MASK_ACTION) {
                2 -> EnterAction.GO
                3 -> EnterAction.SEARCH
                4 -> EnterAction.SEND
                5 -> EnterAction.NEXT
                6 -> EnterAction.DONE
                7 -> EnterAction.PREVIOUS
                else -> EnterAction.NEWLINE
            }
            val text = cls == CLASS_TEXT && variant == Variant.NORMAL
            return FieldProfile(
                variant = variant,
                enter = enter,
                sensitive = sensitive,
                allowSuggestions = suggestions,
                allowLearning = suggestions && !sensitive && imeOptions and IME_FLAG_NO_PERSONALIZED_LEARNING == 0,
                capSentences = text && inputType and FLAG_CAP_SENTENCES != 0,
                capWords = text && inputType and FLAG_CAP_WORDS != 0,
                capAll = text && inputType and FLAG_CAP_CHARACTERS != 0,
                multiline = multiline,
            )
        }
    }
}
