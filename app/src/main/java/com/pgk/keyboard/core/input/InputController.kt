package com.pgk.keyboard.core.input

import android.os.SystemClock
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import com.pgk.keyboard.core.security.EnterAction
import com.pgk.keyboard.core.security.FieldProfile
import com.pgk.keyboard.keyboard.suggestions.Kind
import com.pgk.keyboard.keyboard.suggestions.SuggestOptions
import com.pgk.keyboard.keyboard.suggestions.Suggestion
import com.pgk.keyboard.keyboard.suggestions.SuggestionEngine
import com.pgk.keyboard.language.dictionary.UserModel
import com.pgk.keyboard.language.normalization.Normalizer
import com.pgk.keyboard.settings.data.Prefs

/** All editing of the host app's text goes through here. Typed text is never logged. */
class InputController(
    private val connection: () -> InputConnection?,
    private val user: UserModel,
) {
    var profile = FieldProfile()
    var prefs = Prefs()
    var engine: SuggestionEngine? = null
    var onLearned: () -> Unit = {}
    private var editorInfo: EditorInfo? = null

    /** (typed word, replacement + separator) so that one backspace can undo an auto-replace. */
    private var lastReplacement: Pair<String, String>? = null
    private var autoSpaced = false
    private var swipedWord: String? = null

    fun start(info: EditorInfo?) {
        editorInfo = info
        profile = FieldProfile.of(info?.inputType ?: 0, info?.imeOptions ?: 0)
        forget()
    }

    fun forget() {
        lastReplacement = null
        autoSpaced = false
        swipedWord = null
    }

    fun before(n: Int = 64): CharSequence = connection()?.getTextBeforeCursor(n, 0) ?: ""

    fun options(shortcuts: Map<String, String>) = SuggestOptions(
        predictive = prefs.predictive,
        correction = prefs.spellCheck,
        nextWord = prefs.nextWord,
        emoji = prefs.emojiSuggestions,
        personalized = prefs.personalized && profile.allowLearning,
        shortcuts = if (prefs.shortcutsEnabled) shortcuts else emptyMap(),
    )

    private fun learnCurrent() {
        if (!profile.allowLearning || !prefs.personalized) return
        val text = before()
        val word = Normalizer.currentWord(text)
        if (word.isNotEmpty()) {
            user.learn(Normalizer.previousWord(text), word)
            onLearned()
        }
    }

    fun type(value: String, shortcuts: Map<String, String>) {
        val ic = connection() ?: return
        val separator = value == " " || value == "\n" || TextRules.swallowsSpace(value)
        ic.beginBatchEdit()
        var replaced: Pair<String, String>? = null
        if (separator && profile.allowSuggestions) {
            val word = Normalizer.currentWord(before())
            if (word.isNotEmpty()) {
                var options = options(shortcuts)
                if (!prefs.autoReplace) options = options.copy(correction = false)
                val fix = engine?.autoReplacement(word, options)
                if (fix != null && fix != word) {
                    ic.deleteSurroundingText(word.length, 0)
                    ic.commitText(fix, 1)
                    replaced = word to fix + value
                }
                learnCurrent()
            }
        }
        val punctuation = TextRules.swallowsSpace(value)
        if (punctuation && autoSpaced && prefs.autoSpace && before(1).toString() == " ") {
            ic.deleteSurroundingText(1, 0)
            ic.commitText("$value ", 1)
        } else if (value == " " && prefs.doubleSpacePeriod && profile.allowSuggestions &&
            TextRules.isDoubleSpacePeriod(before(2))
        ) {
            ic.deleteSurroundingText(1, 0)
            ic.commitText(". ", 1)
        } else {
            ic.commitText(value, 1)
        }
        ic.endBatchEdit()
        forget()
        lastReplacement = replaced
    }

    fun backspace() {
        val ic = connection() ?: return
        val replaced = lastReplacement
        val swiped = swipedWord
        forget()
        if (!ic.getSelectedText(0).isNullOrEmpty()) {
            ic.commitText("", 1)
            return
        }
        val text = before()
        if (replaced != null && text.endsWith(replaced.second)) {
            ic.beginBatchEdit()
            ic.deleteSurroundingText(replaced.second.length, 0)
            ic.commitText(replaced.first, 1)
            ic.endBatchEdit()
            return
        }
        // Right after a swipe, one backspace removes the whole swiped word.
        if (swiped != null && text.endsWith(swiped)) {
            ic.deleteSurroundingText(swiped.length, 0)
            return
        }
        val length = TextRules.backspaceLength(text)
        if (length == 0 || editorInfo?.inputType == 0) sendKey(KeyEvent.KEYCODE_DEL)
        else ic.deleteSurroundingText(length, 0)
    }

    fun enter() {
        val ic = connection() ?: return
        learnCurrent()
        forget()
        val info = editorInfo
        if (profile.enter != EnterAction.NEWLINE && info != null) {
            val custom = info.actionLabel != null && info.actionId != 0
            ic.performEditorAction(if (custom) info.actionId else info.imeOptions and EditorInfo.IME_MASK_ACTION)
        } else if (profile.multiline) {
            ic.commitText("\n", 1)
        } else {
            sendKey(KeyEvent.KEYCODE_ENTER)
        }
    }

    fun apply(suggestion: Suggestion) {
        val ic = connection() ?: return
        val word = Normalizer.currentWord(before())
        val space = if (prefs.autoSpace) " " else ""
        ic.beginBatchEdit()
        val swiped = swipedWord
        if (swiped != null && before().endsWith(swiped)) {
            // Choosing an alternative replaces the swiped word.
            ic.deleteSurroundingText(swiped.length, 0)
            ic.commitText(suggestion.text + space, 1)
        } else when (suggestion.kind) {
            Kind.EMOJI -> ic.commitText(suggestion.text, 1)
            Kind.NEXT -> ic.commitText(suggestion.text + space, 1)
            else -> {
                if (word.isNotEmpty()) ic.deleteSurroundingText(word.length, 0)
                ic.commitText(suggestion.text + space, 1)
                if (profile.allowLearning && prefs.personalized) {
                    user.learn(Normalizer.previousWord(before().trimEnd().toString()), suggestion.text)
                    onLearned()
                }
            }
        }
        ic.endBatchEdit()
        forget()
        autoSpaced = suggestion.kind != Kind.EMOJI && space.isNotEmpty()
    }

    fun commitSwipe(word: String) {
        val ic = connection() ?: return
        val text = before(2)
        val lead = if (text.isNotEmpty() && !text.last().isWhitespace()) " " else ""
        ic.commitText("$lead$word ", 1)
        forget()
        swipedWord = "$word "
        autoSpaced = true
    }

    /** True while the cursor still sits right after a swiped word. */
    fun isAfterSwipe(): Boolean = swipedWord?.let { before().endsWith(it) } == true

    fun insert(text: String) {
        connection()?.commitText(text, 1)
        forget()
    }

    fun moveCursor(steps: Int, selecting: Boolean = false) {
        // In right-to-left text the visual direction is decided by the editor, which handles DPAD keys.
        val code = if (steps < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT
        repeat(minOf(kotlin.math.abs(steps), 12)) { sendKey(code, selecting) }
        forget()
    }

    fun sendKey(code: Int, shift: Boolean = false) {
        val ic = connection() ?: return
        val now = SystemClock.uptimeMillis()
        val meta = if (shift) KeyEvent.META_SHIFT_ON or KeyEvent.META_SHIFT_LEFT_ON else 0
        ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0, meta))
        ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0, meta))
    }

    /** Returns false when the editor reports that it cannot perform the operation. */
    fun menuAction(id: Int): Boolean {
        forget()
        return connection()?.performContextMenuAction(id) == true
    }
}
