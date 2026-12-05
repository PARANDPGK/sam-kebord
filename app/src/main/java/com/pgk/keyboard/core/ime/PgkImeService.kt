package com.pgk.keyboard.core.ime

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.speech.SpeechRecognizer
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.view.inputmethod.InputMethodSubtype
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.Toast
import com.pgk.keyboard.core.input.InputController
import com.pgk.keyboard.core.input.ShiftState
import com.pgk.keyboard.core.input.TextRules
import com.pgk.keyboard.design.theme.Palette
import com.pgk.keyboard.design.theme.ThemeResolver
import com.pgk.keyboard.design.tokens.chip
import com.pgk.keyboard.design.tokens.dp
import com.pgk.keyboard.design.tokens.label
import com.pgk.keyboard.keyboard.gestures.Pt
import com.pgk.keyboard.keyboard.gestures.SwipeRecognizer
import com.pgk.keyboard.keyboard.keys.Key
import com.pgk.keyboard.keyboard.keys.KeyCode
import com.pgk.keyboard.keyboard.layouts.Language
import com.pgk.keyboard.keyboard.layouts.LayoutRequest
import com.pgk.keyboard.keyboard.layouts.Layouts
import com.pgk.keyboard.keyboard.layouts.Page
import com.pgk.keyboard.keyboard.layouts.Variant
import com.pgk.keyboard.keyboard.suggestions.Kind
import com.pgk.keyboard.keyboard.suggestions.Suggestion
import com.pgk.keyboard.keyboard.suggestions.SuggestionEngine
import com.pgk.keyboard.keyboard.ui.ImeRootView
import com.pgk.keyboard.keyboard.ui.KeyListener
import com.pgk.keyboard.keyboard.ui.ToolInfo
import com.pgk.keyboard.language.dictionary.Dictionary
import com.pgk.keyboard.language.normalization.Normalizer
import com.pgk.keyboard.panels.clipboard.ClipboardPanel
import com.pgk.keyboard.panels.editing.EditingPanel
import com.pgk.keyboard.panels.emoji.EmojiPanel
import com.pgk.keyboard.panels.emoji.EmojiRepository
import com.pgk.keyboard.panels.media.UnavailablePanel
import com.pgk.keyboard.panels.tools.ToolsPanel
import com.pgk.keyboard.panels.voice.VoicePanel
import com.pgk.keyboard.platform.feedback.Feedback
import com.pgk.keyboard.platform.locale.L
import com.pgk.keyboard.settings.data.KeyboardMode
import com.pgk.keyboard.settings.data.Prefs
import com.pgk.keyboard.settings.data.Tool
import com.pgk.keyboard.settings.repository.LocalData
import com.pgk.keyboard.settings.repository.SettingsRepository
import com.pgk.keyboard.settings.screens.SettingsActivity
import java.util.concurrent.Executors

class PgkImeService : InputMethodService(), KeyListener {
    private lateinit var settings: SettingsRepository
    private lateinit var data: LocalData
    private lateinit var input: InputController
    private lateinit var feedback: Feedback
    private var root: ImeRootView? = null
    private var palette = Palette.LIGHT
    private var prefs = Prefs()

    private var language = Language.PERSIAN
    private var page = Page.LETTERS
    private var shift = ShiftState.OFF
    private var lastShiftTap = 0L

    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    @Volatile private var engines: Map<Language, SuggestionEngine> = emptyMap()
    @Volatile private var dictionaries: Map<Language, Dictionary> = emptyMap()
    @Volatile private var emojiRepository: EmojiRepository? = null
    private var suggestionRequest = 0
    private var swipeAlternatives: List<Suggestion> = emptyList()
    private var voice: VoicePanel? = null
    private var emojiQuery: StringBuilder? = null

    private val prefsListener: (Prefs) -> Unit = { next ->
        val previousDefault = prefs.defaultLanguage
        prefs = next
        input.prefs = next
        if (language !in next.languages || previousDefault != next.defaultLanguage) language = next.defaultLanguage
        render()
    }

    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener { captureClip() }

    override fun onCreate() {
        super.onCreate()
        L.init(this)
        settings = SettingsRepository.get(this)
        data = LocalData.get(this)
        feedback = Feedback(this)
        input = InputController({ currentInputConnection }, data.userModel)
        prefs = settings.current
        language = prefs.defaultLanguage
        loadResources()
        clipboard().addPrimaryClipChangedListener(clipListener)
        settings.observe(prefsListener)
    }

    private fun loadResources() {
        worker.execute {
            fun lines(name: String) = assets.open(name).bufferedReader().use { it.readLines() }
            val bigrams = lines("bigrams.tsv").mapNotNull {
                val p = it.split('\t')
                if (p.size == 2) Normalizer.matchKey(p[0]) to p[1].split(' ') else null
            }.toMap()
            val emojiWords = lines("emojiwords.tsv").mapNotNull {
                val p = it.split('\t')
                if (p.size == 2) Normalizer.matchKey(p[0]) to p[1] else null
            }.toMap()
            val loaded = mapOf(Language.ENGLISH to Dictionary(lines("en.txt")), Language.PERSIAN to Dictionary(lines("fa.txt")))
            dictionaries = loaded
            engines = loaded.mapValues { SuggestionEngine(it.value, data.userModel, bigrams, emojiWords) }
            emojiRepository = EmojiRepository(lines("emoji.tsv").asSequence())
            main.post { updateSuggestions() }
        }
    }

    override fun onDestroy() {
        settings.remove(prefsListener)
        clipboard().removePrimaryClipChangedListener(clipListener)
        voice?.stop()
        main.removeCallbacksAndMessages(null)
        data.saveWords()
        worker.shutdown()
        super.onDestroy()
    }

    // ---- Lifecycle ----

    override fun onCreateInputView(): View {
        val view = ImeRootView(
            this,
            onModeChange = { mode -> settings.update { it.copy(mode = mode) } },
            onFloatMoved = { x, y -> settings.update { it.copy(floatX = x, floatY = y) } },
        )
        view.keyboard.listener = this
        view.suggestions.onPick = { pick(it) }
        root = view
        render()
        return view
    }

    override fun onStartInput(attribute: EditorInfo?, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        input.start(attribute)
        input.prefs = prefs
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        L.init(this)
        input.start(info)
        page = Page.LETTERS
        closePanel()
        updateShiftFromText()
        render()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        root?.keyboard?.cancelAll()
        closePanel()
        data.saveWords()
        super.onFinishInputView(finishingInput)
    }

    override fun onUpdateSelection(
        oldSelStart: Int, oldSelEnd: Int, newSelStart: Int, newSelEnd: Int, candidatesStart: Int, candidatesEnd: Int,
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        updateShiftFromText()
        updateSuggestions()
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        L.init(this)
        closePanel()
        render()
    }

    override fun onCurrentInputMethodSubtypeChanged(newSubtype: InputMethodSubtype?) {
        super.onCurrentInputMethodSubtypeChanged(newSubtype)
        val next = Language.fromTag(newSubtype?.languageTag.orEmpty()) ?: return
        if (next in prefs.languages) {
            language = next
            page = Page.LETTERS
            render()
        }
    }

    override fun onComputeInsets(outInsets: Insets) {
        super.onComputeInsets(outInsets)
        val view = root ?: return
        if (view.floating && isInputViewShown) {
            // The app keeps its full height; only the keyboard card receives touches.
            val decor = window?.window?.decorView ?: return
            outInsets.contentTopInsets = decor.height
            outInsets.visibleTopInsets = decor.height
            outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_REGION
            outInsets.touchableRegion.set(view.cardBounds())
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK && root?.hasPanel == true && isInputViewShown) {
            closePanel()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    // ---- Rendering ----

    /** Password, email and address fields always get the Latin layout first. */
    private fun effectiveLanguage(): Language = when (input.profile.variant) {
        Variant.PASSWORD, Variant.EMAIL, Variant.URI -> Language.ENGLISH
        else -> language
    }

    private fun render() {
        val view = root ?: return
        palette = ThemeResolver.palette(this, prefs)
        view.apply(prefs, palette)
        view.setToolbarVisible(prefs.toolbarVisible)
        view.toolbar.show(prefs.toolOrder.filter { it !in prefs.hiddenTools }, palette, ::openTool) { openMore() }
        if (!view.hasPanel) view.setSuggestionsVisible(suggestionsWanted() && emojiQuery == null)
        renderKeys()
        updateSuggestions()
        window?.window?.let {
            @Suppress("DEPRECATION")
            it.navigationBarColor = if (view.floating) 0 else palette.background
        }
    }

    private fun renderKeys() {
        val view = root ?: return
        val profile = input.profile
        val lang = effectiveLanguage()
        val layout = Layouts.build(
            LayoutRequest(
                language = lang,
                page = page,
                variant = profile.variant,
                shifted = shift != ShiftState.OFF,
                numberRow = prefs.numberRow || profile.variant == Variant.PASSWORD,
                persianDigits = prefs.persianDigits,
                englishVariant = prefs.englishVariant,
                customSymbols = prefs.customSymbols,
                multipleLanguages = prefs.languages.size > 1,
            )
        )
        // Shift changes labels, so the layout id must change with it to repaint.
        view.keyboard.configure(
            layout, palette, prefs, shift, profile.enter,
            swipeAllowed = page == Page.LETTERS && profile.allowSuggestions && emojiQuery == null,
        )
    }

    private fun updateShiftFromText() {
        if (shift == ShiftState.LOCKED || shift == ShiftState.ON) return
        val profile = input.profile
        val want = when {
            effectiveLanguage() != Language.ENGLISH || !prefs.autoCap -> false
            profile.capAll -> true
            profile.capWords -> input.before(1).let { it.isEmpty() || it.last().isWhitespace() }
            profile.capSentences -> TextRules.shouldCapitalize(input.before())
            else -> false
        }
        val next = if (want) ShiftState.AUTO else ShiftState.OFF
        if (next != shift) {
            shift = next
            renderKeys()
        }
    }

    // ---- Suggestions ----

    private fun suggestionsWanted() =
        input.profile.allowSuggestions && (prefs.predictive || prefs.spellCheck || prefs.shortcutsEnabled)

    private fun updateSuggestions() {
        val view = root ?: return
        if (!suggestionsWanted() || view.hasPanel || emojiQuery != null) return
        val engine = engines[effectiveLanguage()]
        if (engine == null) {
            view.suggestions.show(emptyList(), palette, L.t("Loading dictionary…", "در حال بارگذاری واژه‌نامه…"))
            return
        }
        input.engine = engine
        if (input.isAfterSwipe()) {
            suggestionRequest++
            view.suggestions.show(swipeAlternatives, palette)
            return
        }
        val before = input.before()
        val current = Normalizer.currentWord(before)
        val previous = Normalizer.previousWord(before)
        val options = input.options(HashMap(data.shortcuts))
        val request = ++suggestionRequest
        worker.execute {
            val result = engine.suggest(current, previous, options)
            main.post { if (request == suggestionRequest) root?.suggestions?.show(result, palette) }
        }
    }

    private fun pick(suggestion: Suggestion) {
        input.apply(suggestion)
        updateSuggestions()
    }

    // ---- Keys ----

    override fun onPressFeedback(code: KeyCode) {
        root?.keyboard?.let { feedback.key(it, code, prefs) }
    }

    override fun onKey(key: Key, text: String) {
        if (emojiQuery != null && handleSearchKey(key, text)) return
        when (key.code) {
            KeyCode.TEXT, KeyCode.SPACE, KeyCode.ZWNJ -> {
                input.engine = engines[effectiveLanguage()]
                input.type(text, data.shortcuts)
                if (shift == ShiftState.ON || shift == ShiftState.AUTO) {
                    shift = TextRules.afterCharacter(shift)
                    renderKeys()
                }
                // Like most keyboards, space returns from the symbol pages to letters.
                if (key.code == KeyCode.SPACE && page != Page.LETTERS) {
                    page = Page.LETTERS
                    renderKeys()
                }
                updateShiftFromText()
                updateSuggestions()
            }
            KeyCode.BACKSPACE -> { input.backspace(); updateShiftFromText(); updateSuggestions() }
            KeyCode.ENTER -> { input.enter(); updateShiftFromText(); updateSuggestions() }
            KeyCode.SHIFT -> {
                val now = android.os.SystemClock.uptimeMillis()
                shift = TextRules.onShiftTap(shift, now, lastShiftTap)
                lastShiftTap = now
                renderKeys()
            }
            KeyCode.SYMBOLS -> { page = Page.SYMBOLS; renderKeys() }
            KeyCode.SYMBOLS_PAGE -> { page = if (page == Page.SYMBOLS) Page.SYMBOLS_2 else Page.SYMBOLS; renderKeys() }
            KeyCode.LETTERS -> { page = Page.LETTERS; renderKeys() }
            KeyCode.LANGUAGE -> onSwitchLanguage()
        }
    }

    override fun onSwitchLanguage() {
        val list = prefs.languages
        if (list.size < 2) return
        language = list[(list.indexOf(effectiveLanguage()) + 1) % list.size]
        // In Latin-only fields the user may still switch explicitly.
        if (input.profile.variant in setOf(Variant.EMAIL, Variant.URI)) input.profile = input.profile.copy(variant = Variant.NORMAL)
        page = Page.LETTERS
        shift = ShiftState.OFF
        input.forget()
        updateShiftFromText()
        renderKeys()
        updateSuggestions()
    }

    override fun onShowKeyboardPicker() {
        (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
    }

    override fun onCursorMove(steps: Int) = input.moveCursor(steps)

    override fun onSwipe(path: List<Pt>) {
        val keyboard = root?.keyboard ?: return
        val lang = effectiveLanguage()
        val dictionary = dictionaries[lang] ?: return
        val centers = SwipeRecognizer.centersOf(keyboard.letterCenters())
        val width = keyboard.letterKeyWidth()
        val capital = shift != ShiftState.OFF
        val locked = shift == ShiftState.LOCKED
        worker.execute {
            val words = SwipeRecognizer(dictionary, centers, width).recognize(path).map {
                when {
                    locked -> it.uppercase()
                    capital -> it.replaceFirstChar { c -> c.uppercaseChar() }
                    else -> it
                }
            }
            main.post {
                if (words.isEmpty()) return@post
                swipeAlternatives = words.drop(1).map { Suggestion(it, Kind.COMPLETION) }
                input.commitSwipe(words.first())
                if (shift != ShiftState.LOCKED) { shift = ShiftState.OFF; renderKeys() }
                updateSuggestions()
            }
        }
    }

    // ---- Tools and panels ----

    private fun panel(view: View) {
        emojiQuery = null
        root?.searchArea?.removeAllViews()
        root?.showPanel(view, prefs.animations)
    }

    private fun closePanel() {
        voice?.stop()
        voice = null
        emojiQuery = null
        root?.let {
            it.searchArea.removeAllViews()
            it.showPanel(null, false)
            it.setSuggestionsVisible(suggestionsWanted())
        }
        updateSuggestions()
    }

    private fun openMore() {
        voice?.stop()
        panel(
            ToolsPanel.create(this, palette, prefs.toolOrder, ::openTool, {
                closePanel()
                onShowKeyboardPicker()
            }) { closePanel() }
        )
    }

    private fun openTool(tool: Tool) {
        voice?.stop()
        voice = null
        root?.keyboard?.let { feedback.key(it, KeyCode.TEXT, prefs) }
        when (tool) {
            Tool.EMOJI -> openEmoji()
            Tool.CLIPBOARD -> openClipboard()
            Tool.EDITING -> panel(EditingPanel.create(this, palette, input) { closePanel() })
            Tool.SETTINGS -> openSettings(null)
            Tool.VOICE -> openVoice()
            Tool.ONE_HANDED -> {
                closePanel()
                settings.update {
                    it.copy(mode = if (it.mode == KeyboardMode.ONE_HANDED_RIGHT) KeyboardMode.STANDARD else KeyboardMode.ONE_HANDED_RIGHT)
                }
            }
            Tool.FLOATING -> {
                closePanel()
                settings.update {
                    if (it.mode == KeyboardMode.FLOATING) it.copy(mode = KeyboardMode.STANDARD)
                    else it.copy(mode = KeyboardMode.FLOATING, floatX = 50, floatY = 100)
                }
            }
            Tool.TRANSLATE -> unavailable(tool, L.t(
                "No translation provider is included. PGK has no Internet permission, so your text is never sent anywhere.",
                "هیچ سرویس ترجمه‌ای در این نسخه نیست. PGK مجوز اینترنت ندارد و متن شما جایی ارسال نمی‌شود.",
            ))
            Tool.GIF, Tool.STICKERS -> unavailable(tool, L.t(
                "Unavailable: no media provider is configured in this version.",
                "در دسترس نیست: در این نسخه سرویس‌دهنده‌ای برای رسانه تنظیم نشده است.",
            ))
        }
    }

    private fun unavailable(tool: Tool, reason: String) {
        panel(UnavailablePanel.create(this, ToolInfo.name(tool), reason, palette) { closePanel() })
    }

    private fun openSettings(page: String?) {
        requestHideSelf(0)
        startActivity(
            Intent(this, SettingsActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(SettingsActivity.EXTRA_PAGE, page)
        )
    }

    private fun openVoice() {
        if (input.profile.sensitive) {
            Toast.makeText(this, L.t("Voice input is off for password fields", "در کادر رمز، تایپ صوتی غیرفعال است"), Toast.LENGTH_SHORT).show()
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            unavailable(Tool.VOICE, L.t("This device has no speech recognition service.", "این دستگاه سرویس تشخیص گفتار ندارد."))
            return
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            openSettings("VOICE")
            return
        }
        val next = VoicePanel(this, palette, effectiveLanguage().tag, { input.insert(it) }) { closePanel() }
        panel(next.view)
        voice = next
    }

    private fun openEmoji() {
        val repository = emojiRepository ?: return
        panel(
            EmojiPanel(
                this, repository, palette, data.emojiUse, prefs.skinTone,
                onTone = { tone -> settings.update { it.copy(skinTone = tone) } },
                onEmoji = { insertEmoji(it) },
                onSearch = { startEmojiSearch() },
                onDelete = { input.backspace() },
                onBack = { closePanel() },
            )
        )
    }

    private fun insertEmoji(value: String) {
        input.insert(value)
        if (!input.profile.sensitive) data.useEmoji(value)
    }

    /** Search mode: the normal keys type into a query instead of the app. */
    private fun startEmojiSearch() {
        val view = root ?: return
        closePanel()
        emojiQuery = StringBuilder()
        page = Page.LETTERS
        view.setSuggestionsVisible(false)
        renderKeys()
        renderSearch()
    }

    private fun renderSearch() {
        val view = root ?: return
        val query = emojiQuery ?: return
        view.searchArea.removeAllViews()
        val column = LinearLayout(this)
        column.orientation = LinearLayout.VERTICAL
        val header = LinearLayout(this)
        val field = label(
            "🔍 " + if (query.isEmpty()) L.t("Type to search emoji", "برای جستجو تایپ کنید") else query.toString(),
            15f, palette.textPrimary,
        )
        field.setPadding(dp(12), dp(6), dp(8), dp(6))
        header.addView(field, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        header.addView(chip("✕", palette) { closePanel() })
        column.addView(header)
        val strip = LinearLayout(this)
        emojiRepository?.search(query.toString())?.take(30)?.forEach { emoji ->
            val value = emojiRepository?.withTone(emoji.value, prefs.skinTone) ?: emoji.value
            strip.addView(chip(value, palette) { insertEmoji(value) })
        }
        val scroll = HorizontalScrollView(this)
        scroll.addView(strip)
        column.addView(scroll, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(44)))
        view.searchArea.addView(column)
    }

    private fun handleSearchKey(key: Key, text: String): Boolean {
        val query = emojiQuery ?: return false
        when (key.code) {
            KeyCode.TEXT, KeyCode.SPACE, KeyCode.ZWNJ -> query.append(text.lowercase())
            KeyCode.BACKSPACE -> if (query.isNotEmpty()) query.deleteCharAt(query.length - 1)
            KeyCode.ENTER -> { closePanel(); return true }
            else -> return false
        }
        renderSearch()
        return true
    }

    // ---- Clipboard ----

    private fun clipboard() = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager

    private fun captureClip() {
        if (!prefs.clipboardHistory || input.profile.sensitive) return
        val clip = clipboard().primaryClip ?: return
        // Apps mark passwords and similar data as sensitive; those are never stored.
        if (clip.description.extras?.getBoolean("android.content.extra.IS_SENSITIVE") == true) return
        val text = clip.getItemAt(0)?.text?.toString() ?: return
        data.clipboard.add(text, System.currentTimeMillis())
        data.saveClipboard()
    }

    private fun openClipboard() {
        if (input.profile.sensitive) {
            unavailable(Tool.CLIPBOARD, L.t("Clipboard history is hidden in password fields.", "در کادر رمز، تاریخچه کلیپ‌بورد نمایش داده نمی‌شود."))
            return
        }
        captureClip()
        val view = ClipboardPanel(
            this, palette, data.clipboard,
            if (prefs.shortcutsEnabled) data.shortcuts else emptyMap(),
            prefs.clipboardExpiryMinutes, prefs.clipboardHistory,
            onEnable = {
                settings.update { it.copy(clipboardHistory = true) }
                openClipboard()
            },
            onInsert = { input.insert(it) },
            onCopy = { clipboard().setPrimaryClip(ClipData.newPlainText("PGK", it)) },
            onChanged = { data.saveClipboard() },
            onBack = { closePanel() },
        ).view
        panel(view)
    }
}
