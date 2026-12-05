package com.pgk.keyboard.settings.screens

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.SpeechRecognizer
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.View
import android.view.WindowInsets
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import com.pgk.keyboard.core.input.ShiftState
import com.pgk.keyboard.core.security.EnterAction
import com.pgk.keyboard.design.theme.Palette
import com.pgk.keyboard.design.theme.ThemeResolver
import com.pgk.keyboard.design.tokens.Dimens
import com.pgk.keyboard.design.tokens.chip
import com.pgk.keyboard.design.tokens.dp
import com.pgk.keyboard.design.tokens.label
import com.pgk.keyboard.keyboard.layouts.Language
import com.pgk.keyboard.keyboard.layouts.LayoutRequest
import com.pgk.keyboard.keyboard.layouts.Layouts
import com.pgk.keyboard.keyboard.ui.KeyboardView
import com.pgk.keyboard.keyboard.ui.ToolInfo
import com.pgk.keyboard.platform.locale.L
import com.pgk.keyboard.settings.components.SettingsUi
import com.pgk.keyboard.settings.data.KeyboardMode
import com.pgk.keyboard.settings.data.Prefs
import com.pgk.keyboard.settings.data.SwitchMethod
import com.pgk.keyboard.settings.data.ThemeMode
import com.pgk.keyboard.settings.repository.LocalData
import com.pgk.keyboard.settings.repository.SettingsRepository

class SettingsActivity : Activity() {
    private enum class Screen { HOME, LANGUAGES, TYPING, SHORTCUTS, WORDS, STYLE, TOOLBAR, TOUCH, VOICE, CLIPBOARD, ABOUT, PRIVACY, LICENSES }

    private lateinit var settings: SettingsRepository
    private lateinit var data: LocalData
    private var palette = Palette.LIGHT
    private var stack = ArrayList<Screen>()
    private var scroll: ScrollView? = null
    private var preview: KeyboardView? = null
    private var renderedScreen: Screen? = null

    private var renderedLook: Pair<ThemeMode, Boolean>? = null
    private val listener: (Prefs) -> Unit = {
        // The home page holds the test field; rebuild it only when its colours change.
        if (renderedScreen != Screen.HOME || renderedLook != it.theme to it.highContrast) render()
    }
    private val prefs get() = settings.current

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        L.init(this)
        settings = SettingsRepository.get(this)
        data = LocalData.get(this)
        val saved = savedInstanceState?.getStringArrayList("stack")
        stack = ArrayList(saved?.map { Screen.valueOf(it) } ?: listOf(Screen.HOME))
        openRequested(intent)
        window.decorView.layoutDirection = if (L.fa) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openRequested(intent)
        render()
    }

    private fun openRequested(intent: Intent?) {
        val name = intent?.getStringExtra(EXTRA_PAGE) ?: return
        val screen = Screen.entries.firstOrNull { it.name == name } ?: return
        stack.remove(screen)
        stack.add(screen)
    }

    override fun onStart() {
        super.onStart()
        settings.observe(listener)
    }

    override fun onStop() {
        settings.remove(listener)
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putStringArrayList("stack", ArrayList(stack.map { it.name }))
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // The enabled/selected state changes outside this screen.
        if (hasFocus && stack.last() == Screen.HOME) render()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        render()
    }

    @Deprecated("Framework back handling; sufficient for a single activity page stack.")
    override fun onBackPressed() {
        if (stack.size > 1) {
            stack.removeAt(stack.lastIndex)
            render()
        } else {
            @Suppress("DEPRECATION")
            super.onBackPressed()
        }
    }

    private fun open(screen: Screen) {
        stack.add(screen)
        render()
    }

    private fun update(change: (Prefs) -> Prefs) = settings.update(change)

    private fun title(screen: Screen): String = when (screen) {
        Screen.HOME -> "PGK Keyboard"
        Screen.LANGUAGES -> L.t("Languages and types", "زبان‌ها و انواع")
        Screen.TYPING -> L.t("Smart typing", "تایپ هوشمند")
        Screen.SHORTCUTS -> L.t("Text shortcuts", "میان‌برهای متنی")
        Screen.WORDS -> L.t("Learned words", "واژه‌های آموخته‌شده")
        Screen.STYLE -> L.t("Style and layout", "ظاهر و چیدمان")
        Screen.TOOLBAR -> L.t("Keyboard toolbar", "نوار ابزار صفحه‌کلید")
        Screen.TOUCH -> L.t("Swipe, touch and feedback", "کشیدن، لمس و بازخورد")
        Screen.VOICE -> L.t("Voice input", "تایپ صوتی")
        Screen.CLIPBOARD -> L.t("Clipboard", "کلیپ‌بورد")
        Screen.ABOUT -> L.t("About and reset", "درباره و بازنشانی")
        Screen.PRIVACY -> L.t("Privacy policy", "سیاست حریم خصوصی")
        Screen.LICENSES -> L.t("Open-source licenses", "مجوزهای متن‌باز")
    }

    private fun render() {
        val screen = stack.last()
        palette = ThemeResolver.palette(this, prefs)
        val keepScroll = if (renderedScreen == screen) scroll?.scrollY ?: 0 else 0
        renderedScreen = screen
        renderedLook = prefs.theme to prefs.highContrast

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(palette.page)
        val page = LinearLayout(this)
        page.orientation = LinearLayout.VERTICAL
        val pad = dp(Dimens.PAGE_PADDING)
        page.setPadding(pad, pad, pad, pad * 2)

        val heading = label(title(screen), if (screen == Screen.HOME) 34f else 28f, palette.textPrimary)
        heading.setPadding(dp(8), dp(if (screen == Screen.HOME) 40 else 16), dp(8), dp(20))
        if (screen != Screen.HOME) {
            page.addView(chip(L.t("‹ Back", "› بازگشت"), palette) {
                @Suppress("DEPRECATION")
                onBackPressed()
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }
        page.addView(heading)
        val ui = SettingsUi(this, palette, page)
        preview = null
        when (screen) {
            Screen.HOME -> home(ui, page)
            Screen.LANGUAGES -> languages(ui)
            Screen.TYPING -> typing(ui)
            Screen.SHORTCUTS -> shortcuts(ui)
            Screen.WORDS -> words(ui)
            Screen.STYLE -> style(ui)
            Screen.TOOLBAR -> toolbar(ui)
            Screen.TOUCH -> touch(ui)
            Screen.VOICE -> voice(ui)
            Screen.CLIPBOARD -> clipboard(ui)
            Screen.ABOUT -> about(ui)
            Screen.PRIVACY -> ui.info(L.t("Your data stays on this device", "داده‌های شما روی همین دستگاه می‌ماند"), privacyText())
            Screen.LICENSES -> ui.info(
                "Kotlin, kotlinx.coroutines, AndroidX DataStore",
                "Apache License 2.0 — https://www.apache.org/licenses/LICENSE-2.0\n" +
                    L.t("Emoji search names come from the Unicode Character Database (Unicode License).",
                        "نام‌های جستجوی شکلک از پایگاه داده نویسه‌های یونیکد (مجوز یونیکد) است."),
            )
        }
        val scroller = ScrollView(this)
        scroller.addView(page)
        root.addView(scroller, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        scroll = scroller
        if (screen == Screen.STYLE) {
            val view = KeyboardView(this, null)
            preview = view
            view.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            showPreview(prefs)
            root.addView(label(L.t("Preview", "پیش‌نمایش"), 13f, palette.textSecondary).apply { setPadding(pad, dp(4), pad, dp(4)) })
            val box = LinearLayout(this)
            box.layoutDirection = View.LAYOUT_DIRECTION_LTR
            box.addView(view, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            root.addView(box)
        }
        root.setOnApplyWindowInsetsListener { v, insets ->
            if (Build.VERSION.SDK_INT >= 30) {
                val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime())
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            } else {
                @Suppress("DEPRECATION")
                v.setPadding(insets.systemWindowInsetLeft, insets.systemWindowInsetTop,
                    insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
            }
            insets
        }
        setContentView(root)
        window.decorView.setBackgroundColor(palette.page)
        applyBarIcons()
        root.requestApplyInsets()
        scroller.post { scroller.scrollTo(0, keepScroll) }
    }

    private fun applyBarIcons() {
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = if (palette.dark) 0
        else View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
    }

    private fun showPreview(p: Prefs) {
        val view = preview ?: return
        val layout = Layouts.build(
            LayoutRequest(
                language = p.defaultLanguage, numberRow = p.numberRow, persianDigits = p.persianDigits,
                englishVariant = p.englishVariant, customSymbols = p.customSymbols,
                multipleLanguages = p.languages.size > 1,
            )
        )
        view.configure(layout, ThemeResolver.palette(this, p), p, ShiftState.OFF, EnterAction.NEWLINE, false)
    }

    // ---- Home ----

    private fun imeEnabled(): Boolean =
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).enabledInputMethodList.any { it.packageName == packageName }

    private fun imeSelected(): Boolean =
        Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)?.startsWith("$packageName/") == true

    private data class Section(val screen: Screen, val summary: String, val keywords: String)

    private fun sections() = listOf(
        Section(Screen.LANGUAGES, L.t("Persian, English, layouts", "فارسی، انگلیسی، چیدمان"),
            "language زبان persian فارسی english انگلیسی qwerty azerty default پیش‌فرض digits اعداد"),
        Section(Screen.TYPING, L.t("Predictions, correction, shortcuts", "پیشنهاد، تصحیح، میان‌بر"),
            "predictive پیشنهاد replace تصحیح capital حرف بزرگ space فاصله punctuation نقطه spell املا emoji شکلک learn یادگیری shortcut میان‌بر"),
        Section(Screen.STYLE, L.t("Theme, size, modes", "پوسته، اندازه، حالت‌ها"),
            "theme پوسته dark تیره light روشن contrast کنتراست height ارتفاع width عرض size اندازه spacing فاصله font قلم number عدد one handed یک‌دستی floating شناور symbols نمادها"),
        Section(Screen.TOOLBAR, L.t("Order and visibility of tools", "ترتیب و نمایش ابزارها"), "toolbar نوار ابزار emoji clipboard order ترتیب"),
        Section(Screen.TOUCH, L.t("Swipe typing, vibration, sound", "تایپ کشیدنی، لرزش، صدا"),
            "swipe کشیدن cursor مکان‌نما long press نگه داشتن repeat تکرار vibration لرزش haptic sound صدا animation پویانمایی"),
        Section(Screen.VOICE, L.t("Speech recognition and permission", "تشخیص گفتار و مجوز"), "voice صوتی microphone میکروفون speech گفتار"),
        Section(Screen.CLIPBOARD, L.t("History and expiry", "تاریخچه و انقضا"), "clipboard کلیپ‌بورد copy کپی history تاریخچه"),
        Section(Screen.ABOUT, L.t("Version, privacy, reset", "نسخه، حریم خصوصی، بازنشانی"),
            "about درباره version نسخه privacy حریم reset بازنشانی license مجوز feedback بازخورد"),
    )

    private fun home(ui: SettingsUi, page: LinearLayout) {
        val enabled = imeEnabled()
        val selected = imeSelected()
        ui.section(L.t("Setup", "راه‌اندازی"))
        ui.navigate(
            L.t("1. Enable PGK Keyboard", "۱. فعال کردن PGK Keyboard"),
            if (enabled) L.t("Done", "انجام شد") else L.t("Open Android keyboard settings", "باز کردن تنظیمات صفحه‌کلید اندروید"),
        ) { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }
        ui.navigate(
            L.t("2. Choose PGK as your keyboard", "۲. انتخاب PGK به‌عنوان صفحه‌کلید"),
            if (selected) L.t("Done", "انجام شد") else L.t("Show keyboard picker", "نمایش انتخاب‌گر صفحه‌کلید"),
        ) { (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker() }
        val test = EditText(this)
        test.hint = L.t("Try the keyboard here", "اینجا صفحه‌کلید را امتحان کنید")
        test.setTextColor(palette.textPrimary)
        test.setHintTextColor(palette.textSecondary)
        test.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        test.setPadding(dp(20), dp(16), dp(20), dp(16))
        test.background = null
        ui.view(test)

        val search = EditText(this)
        search.hint = L.t("Search settings", "جستجو در تنظیمات")
        search.setSingleLine()
        search.setTextColor(palette.textPrimary)
        search.setHintTextColor(palette.textSecondary)
        page.addView(search)
        val results = LinearLayout(this)
        results.orientation = LinearLayout.VERTICAL
        page.addView(results)
        fun list(query: String) {
            results.removeAllViews()
            val list = SettingsUi(this, palette, results)
            val q = query.trim().lowercase()
            val found = sections().filter {
                q.isEmpty() || (title(it.screen) + " " + it.summary + " " + it.keywords).lowercase().contains(q)
            }
            list.section()
            if (found.isEmpty()) list.info(L.t("No results", "نتیجه‌ای پیدا نشد"))
            found.forEach { section -> list.navigate(title(section.screen), section.summary) { open(section.screen) } }
        }
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) = list(s?.toString().orEmpty())
        })
        list("")
    }

    // ---- Pages ----

    private fun languages(ui: SettingsUi) {
        val p = prefs
        ui.section(L.t("Enabled languages (turn on to add, off to remove)", "زبان‌های فعال (روشن: افزودن، خاموش: حذف)"))
        Language.entries.forEach { language ->
            val on = language in p.languages
            // At least one language must stay enabled.
            ui.toggle(language.displayName, language.tag, on, enabled = !(on && p.languages.size == 1)) { checked ->
                update {
                    val next = if (checked) (it.languages + language).distinct() else it.languages - language
                    if (next.isEmpty()) it else it.copy(
                        languages = next,
                        defaultLanguage = if (it.defaultLanguage in next) it.defaultLanguage else next.first(),
                    )
                }
            }
        }
        ui.section(L.t("Options", "گزینه‌ها"))
        ui.choice(L.t("Default language", "زبان پیش‌فرض"), p.languages.map { it to it.displayName }, p.defaultLanguage) { v ->
            update { it.copy(defaultLanguage = v) }
        }
        ui.choice(L.t("English layout", "چیدمان انگلیسی"), listOf("qwerty" to "QWERTY", "qwertz" to "QWERTZ", "azerty" to "AZERTY"), p.englishVariant) { v ->
            update { it.copy(englishVariant = v) }
        }
        ui.info(L.t("Persian layout", "چیدمان فارسی"), L.t("Standard", "استاندارد"))
        ui.toggle(L.t("Persian digits", "اعداد فارسی"), L.t("Long press a digit for the other form", "برای شکل دیگر، عدد را نگه دارید"), p.persianDigits) { v ->
            update { it.copy(persianDigits = v) }
        }
        ui.choice(
            L.t("Language switching", "روش تغییر زبان"),
            listOf(
                SwitchMethod.KEY to L.t("Globe key", "کلید کره"),
                SwitchMethod.SPACE_LONG_PRESS to L.t("Globe key or long-press space", "کلید کره یا نگه داشتن فاصله"),
            ),
            p.switchMethod,
        ) { v -> update { it.copy(switchMethod = v) } }
    }

    private fun typing(ui: SettingsUi) {
        val p = prefs
        fun t(title: String, summary: String?, value: Boolean, change: (Prefs, Boolean) -> Prefs) =
            ui.toggle(title, summary, value) { v -> update { change(it, v) } }
        ui.section()
        t(L.t("Predictive text", "متن پیش‌بینی‌شده"), null, p.predictive) { s, v -> s.copy(predictive = v) }
        t(L.t("Spell checking", "بررسی املا"), L.t("Offer corrections for unknown words", "پیشنهاد اصلاح برای واژه‌های ناشناخته"), p.spellCheck) { s, v -> s.copy(spellCheck = v) }
        t(L.t("Auto replace", "جایگزینی خودکار"), L.t("Needs spell checking. Backspace undoes it.", "به بررسی املا نیاز دارد. با پاک‌کن برمی‌گردد."), p.autoReplace) { s, v -> s.copy(autoReplace = v) }
        t(L.t("Next-word suggestions", "پیشنهاد واژه بعدی"), null, p.nextWord) { s, v -> s.copy(nextWord = v) }
        t(L.t("Emoji suggestions", "پیشنهاد شکلک"), null, p.emojiSuggestions) { s, v -> s.copy(emojiSuggestions = v) }
        t(L.t("Personalised suggestions", "پیشنهادهای شخصی‌شده"), L.t("Learn words on this device only", "یادگیری واژه‌ها فقط روی همین دستگاه"), p.personalized) { s, v -> s.copy(personalized = v) }
        ui.section()
        t(L.t("Auto capitalisation", "حرف بزرگ خودکار"), L.t("English", "انگلیسی"), p.autoCap) { s, v -> s.copy(autoCap = v) }
        t(L.t("Auto spacing", "فاصله‌گذاری خودکار"), L.t("Space after a chosen suggestion", "فاصله پس از انتخاب پیشنهاد"), p.autoSpace) { s, v -> s.copy(autoSpace = v) }
        t(L.t("Auto punctuation", "نشانه‌گذاری خودکار"), L.t("Double space types a period", "دو بار فاصله، نقطه می‌گذارد"), p.doubleSpacePeriod) { s, v -> s.copy(doubleSpacePeriod = v) }
        ui.section()
        t(L.t("Use text shortcuts", "استفاده از میان‌برها"), null, p.shortcutsEnabled) { s, v -> s.copy(shortcutsEnabled = v) }
        ui.navigate(L.t("Text shortcuts", "میان‌برهای متنی")) { open(Screen.SHORTCUTS) }
        ui.navigate(L.t("Learned words", "واژه‌های آموخته‌شده")) { open(Screen.WORDS) }
    }

    private fun shortcuts(ui: SettingsUi) {
        ui.section()
        ui.navigate(L.t("＋ Add shortcut", "＋ افزودن میان‌بر")) {
            val form = LinearLayout(this)
            form.orientation = LinearLayout.VERTICAL
            form.setPadding(dp(24), dp(8), dp(24), 0)
            val key = EditText(this).apply { hint = L.t("Shortcut (one word)", "میان‌بر (یک واژه)"); setSingleLine() }
            val value = EditText(this).apply { hint = L.t("Full text", "متن کامل") }
            form.addView(key)
            form.addView(value)
            AlertDialog.Builder(this).setTitle(L.t("New shortcut", "میان‌بر جدید")).setView(form)
                .setPositiveButton(L.t("Save", "ذخیره")) { _, _ ->
                    val k = key.text.toString().trim()
                    val v = value.text.toString()
                    if (k.isNotEmpty() && !k.contains(' ') && v.isNotBlank()) {
                        data.shortcuts[k] = v
                        data.saveShortcuts()
                        render()
                    }
                }
                .setNegativeButton(L.t("Cancel", "انصراف"), null).show()
        }
        data.shortcuts.entries.toList().forEach { (k, v) ->
            ui.navigate(k, v) {
                ui.confirm(L.t("Delete shortcut?", "میان‌بر حذف شود؟"), "$k → $v") {
                    data.shortcuts.remove(k)
                    data.saveShortcuts()
                    render()
                }
            }
        }
    }

    private fun words(ui: SettingsUi) {
        val words = data.userModel.all()
        ui.section()
        if (words.isEmpty()) ui.info(L.t("No learned words", "واژه‌ای آموخته نشده"))
        words.take(300).forEach { (word, count) ->
            ui.navigate(word, L.t("Used $count times · tap to remove", "$count بار استفاده · برای حذف بزنید")) {
                ui.confirm(L.t("Remove word?", "واژه حذف شود؟"), word) {
                    data.userModel.remove(word)
                    data.saveWords()
                    render()
                }
            }
        }
    }

    private fun style(ui: SettingsUi) {
        val p = prefs
        ui.section(L.t("Theme", "پوسته"))
        ui.choice(
            L.t("Theme", "پوسته"),
            listOf(
                ThemeMode.SYSTEM to L.t("Follow system", "هماهنگ با سیستم"),
                ThemeMode.LIGHT to L.t("Light", "روشن"),
                ThemeMode.DARK to L.t("Dark", "تیره"),
            ),
            p.theme,
        ) { v -> update { it.copy(theme = v) } }
        ui.toggle(L.t("High contrast", "کنتراست بالا"), null, p.highContrast) { v -> update { it.copy(highContrast = v) } }

        fun size(title: String, value: Int, range: IntRange, step: Int, unit: String, change: (Prefs, Int) -> Prefs) =
            ui.slider(title, value, range, step, { "$it$unit" }, onPreview = { showPreview(change(prefs, it)) }) { v ->
                update { change(it, v) }
            }
        ui.section(L.t("Size", "اندازه"))
        size(L.t("Keyboard height", "ارتفاع صفحه‌کلید"), p.heightPercent, 75..135, 5, "%") { s, v -> s.copy(heightPercent = v) }
        size(L.t("Keyboard width", "عرض صفحه‌کلید"), p.widthPercent, 80..100, 2, "%") { s, v -> s.copy(widthPercent = v) }
        size(L.t("Key spacing", "فاصله کلیدها"), p.keySpacingDp, 2..9, 1, " dp") { s, v -> s.copy(keySpacingDp = v) }
        size(L.t("Font size", "اندازه قلم"), p.fontPercent, 80..130, 5, "%") { s, v -> s.copy(fontPercent = v) }

        ui.section(L.t("Keys", "کلیدها"))
        ui.toggle(L.t("Number row", "ردیف اعداد"), null, p.numberRow) { v -> update { it.copy(numberRow = v) } }
        ui.toggle(L.t("Show alternative characters", "نمایش نویسه‌های جایگزین"), null, p.altHints) { v -> update { it.copy(altHints = v) } }
        ui.navigate(L.t("Custom symbols", "نمادهای دلخواه"), p.customSymbols.ifEmpty { L.t("Added to the long press of the period key", "به نگه داشتن کلید نقطه افزوده می‌شود") }) {
            val field = EditText(this)
            field.setText(prefs.customSymbols)
            AlertDialog.Builder(this).setTitle(L.t("Custom symbols", "نمادهای دلخواه")).setView(field)
                .setPositiveButton(L.t("Save", "ذخیره")) { _, _ ->
                    update { it.copy(customSymbols = field.text.toString().replace("\n", "").replace("\t", "").take(12)) }
                }
                .setNegativeButton(L.t("Cancel", "انصراف"), null).show()
        }
        ui.navigate(L.t("Keyboard toolbar", "نوار ابزار صفحه‌کلید")) { open(Screen.TOOLBAR) }

        ui.section(L.t("Mode", "حالت"))
        ui.choice(
            L.t("Keyboard mode", "حالت صفحه‌کلید"),
            listOf(
                KeyboardMode.STANDARD to L.t("Standard", "استاندارد"),
                KeyboardMode.ONE_HANDED_LEFT to L.t("One-handed, left", "یک‌دستی، چپ"),
                KeyboardMode.ONE_HANDED_RIGHT to L.t("One-handed, right", "یک‌دستی، راست"),
                KeyboardMode.FLOATING to L.t("Floating", "شناور"),
            ),
            p.mode,
        ) { v -> update { it.copy(mode = v) } }
        ui.slider(L.t("One-handed width", "عرض حالت یک‌دستی"), p.oneHandedPercent, 65..90, 5, { "$it%" }) { v -> update { it.copy(oneHandedPercent = v) } }
        ui.slider(L.t("Floating size", "اندازه حالت شناور"), p.floatingPercent, 60..95, 5, { "$it%" }) { v -> update { it.copy(floatingPercent = v) } }
        ui.navigate(L.t("Reset floating position", "بازنشانی جایگاه شناور")) { update { it.copy(floatX = 50, floatY = 100) } }
    }

    private fun toolbar(ui: SettingsUi) {
        val p = prefs
        ui.section()
        ui.toggle(L.t("Show toolbar", "نمایش نوار ابزار"), L.t("The first six visible tools appear on the bar", "شش ابزار اول روی نوار دیده می‌شوند"), p.toolbarVisible) { v ->
            update { it.copy(toolbarVisible = v) }
        }
        ui.section(L.t("Tools: switch for visibility, tap to move up", "ابزارها: کلید برای نمایش، لمس برای انتقال به بالا"))
        p.toolOrder.forEachIndexed { index, tool ->
            ui.toggle(ToolInfo.name(tool), null, tool !in p.hiddenTools) { visible ->
                update { it.copy(hiddenTools = if (visible) it.hiddenTools - tool else it.hiddenTools + tool) }
            }
            if (index > 0) {
                ui.navigate(L.t("↑ Move ${ToolInfo.name(tool)} up", "↑ انتقال ${ToolInfo.name(tool)} به بالا")) {
                    update {
                        val order = it.toolOrder.toMutableList()
                        val i = order.indexOf(tool)
                        if (i > 0) { order.removeAt(i); order.add(i - 1, tool) }
                        it.copy(toolOrder = order)
                    }
                }
            }
        }
    }

    private fun touch(ui: SettingsUi) {
        val p = prefs
        ui.section(L.t("Swipe", "کشیدن"))
        ui.toggle(L.t("Swipe typing", "تایپ کشیدنی"), L.t("Slide across letters. Limited to the built-in word list.", "انگشت را روی حروف بکشید. محدود به واژه‌نامه داخلی."), p.swipeTyping) { v ->
            update { it.copy(swipeTyping = v) }
        }
        ui.toggle(L.t("Cursor control", "کنترل مکان‌نما"), L.t("Slide on the space bar", "کشیدن روی کلید فاصله"), p.cursorControl) { v ->
            update { it.copy(cursorControl = v) }
        }
        ui.section(L.t("Touch", "لمس"))
        ui.slider(L.t("Long-press delay", "تاخیر نگه داشتن"), p.longPressMs, 150..700, 50, { "$it ms" }) { v -> update { it.copy(longPressMs = v) } }
        ui.slider(L.t("Backspace repeat interval", "فاصله تکرار پاک‌کن"), p.repeatMs, 25..150, 5, { "$it ms" }) { v -> update { it.copy(repeatMs = v) } }
        ui.toggle(L.t("Touch animation", "پویانمایی لمس"), L.t("Turn off to reduce motion", "برای کاهش حرکت خاموش کنید"), p.animations) { v ->
            update { it.copy(animations = v) }
        }
        ui.section(L.t("Feedback", "بازخورد"))
        ui.toggle(L.t("Key vibration", "لرزش کلید"), null, p.vibrate) { v -> update { it.copy(vibrate = v) } }
        ui.slider(
            L.t("Vibration strength (if the device supports it)", "شدت لرزش (در صورت پشتیبانی دستگاه)"),
            p.vibrationStrength, 0..100, 10, { if (it == 0) L.t("System", "سیستم") else "$it%" },
        ) { v -> update { it.copy(vibrationStrength = v) } }
        ui.toggle(L.t("Key sound", "صدای کلید"), L.t("Follows system sound rules", "تابع تنظیمات صدای سیستم"), p.sound) { v -> update { it.copy(sound = v) } }
        ui.slider(L.t("Sound volume", "بلندی صدا"), p.soundVolume, 0..100, 10, { "$it%" }) { v -> update { it.copy(soundVolume = v) } }
    }

    private fun voice(ui: SettingsUi) {
        val available = SpeechRecognizer.isRecognitionAvailable(this)
        val granted = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        ui.section()
        ui.info(
            L.t("How it works", "نحوه کار"),
            L.t(
                "The microphone is used only after you tap Start. Audio is handled by your device's speech service, which may use the Internet under its own privacy policy. PGK stores no audio.",
                "میکروفون فقط پس از زدن «شروع» استفاده می‌شود. صدا را سرویس گفتار دستگاه پردازش می‌کند که ممکن است طبق سیاست خودش از اینترنت استفاده کند. PGK صدایی ذخیره نمی‌کند.",
            ),
        )
        ui.info(L.t("Speech service", "سرویس گفتار"), if (available) L.t("Available", "موجود") else L.t("Not found on this device", "روی این دستگاه پیدا نشد"))
        if (granted) ui.info(L.t("Microphone permission", "مجوز میکروفون"), L.t("Granted", "داده شده"))
        else ui.navigate(L.t("Allow microphone", "اجازه میکروفون"), L.t("Needed only for voice input", "فقط برای تایپ صوتی لازم است")) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1)
        }
    }

    private fun clipboard(ui: SettingsUi) {
        val p = prefs
        ui.section()
        ui.toggle(L.t("Clipboard history", "تاریخچه کلیپ‌بورد"), L.t("Stored only on this device", "فقط روی همین دستگاه ذخیره می‌شود"), p.clipboardHistory) { v ->
            update { it.copy(clipboardHistory = v) }
        }
        ui.choice(
            L.t("Delete unpinned items after", "حذف موارد سنجاق‌نشده پس از"),
            listOf(60 to L.t("1 hour", "۱ ساعت"), 1440 to L.t("1 day", "۱ روز"), 10080 to L.t("1 week", "۱ هفته"), 0 to L.t("Never", "هرگز")),
            p.clipboardExpiryMinutes,
        ) { v -> update { it.copy(clipboardExpiryMinutes = v) } }
        ui.navigate(L.t("Clear clipboard history", "پاک کردن تاریخچه کلیپ‌بورد")) {
            ui.confirm(L.t("Clear clipboard history?", "تاریخچه پاک شود؟"), L.t("Pinned items are removed too.", "موارد سنجاق‌شده هم حذف می‌شوند.")) {
                data.clipboard.clear()
                data.saveClipboard()
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun about(ui: SettingsUi) {
        val version = packageManager.getPackageInfo(packageName, 0).versionName ?: ""
        ui.section()
        ui.info("PGK Keyboard", L.t("Version $version", "نسخه $version"))
        ui.navigate(L.t("Privacy policy", "سیاست حریم خصوصی")) { open(Screen.PRIVACY) }
        ui.navigate(L.t("Open-source licenses", "مجوزهای متن‌باز")) { open(Screen.LICENSES) }
        ui.navigate(L.t("Send feedback", "ارسال بازخورد"), L.t("Opens the share sheet; nothing is sent automatically", "پنجره اشتراک‌گذاری باز می‌شود؛ چیزی خودکار ارسال نمی‌شود")) {
            val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, "PGK Keyboard $version")
                .putExtra(Intent.EXTRA_TEXT, "PGK Keyboard $version · Android ${Build.VERSION.RELEASE} · ${Build.MODEL}\n\n")
            startActivity(Intent.createChooser(send, L.t("Send feedback", "ارسال بازخورد")))
        }
        ui.section(L.t("Reset", "بازنشانی"))
        ui.navigate(L.t("Reset keyboard settings", "بازنشانی تنظیمات")) {
            ui.confirm(L.t("Reset all settings?", "همه تنظیمات بازنشانی شود؟"), L.t("Words and clipboard are kept.", "واژه‌ها و کلیپ‌بورد می‌مانند.")) { settings.reset() }
        }
        ui.navigate(L.t("Clear learned dictionary", "پاک کردن واژه‌نامه آموخته‌شده")) {
            ui.confirm(L.t("Clear learned words?", "واژه‌های آموخته‌شده پاک شود؟"), L.t("Recent emoji are cleared too.", "شکلک‌های اخیر هم پاک می‌شوند.")) {
                data.userModel.clear()
                data.saveWords()
                data.clearEmoji()
            }
        }
        ui.navigate(L.t("Clear local clipboard history", "پاک کردن تاریخچه کلیپ‌بورد")) {
            ui.confirm(L.t("Clear clipboard history?", "تاریخچه پاک شود؟"), L.t("This cannot be undone.", "قابل بازگشت نیست.")) {
                data.clipboard.clear()
                data.saveClipboard()
            }
        }
    }

    private fun privacyText(): String = L.t(
        "PGK has no Internet permission and sends nothing. It does not log what you type.\n\n" +
            "Stored only in the app's private storage: your settings, learned words and word pairs, text shortcuts, recent emoji, and clipboard history if you turn it on. These are excluded from Android backup.\n\n" +
            "Password fields: no suggestions, no learning, no clipboard history.\n\n" +
            "Microphone: used only when you start voice input; recognition is performed by your device's speech service.\n\n" +
            "You can delete all stored data from About and reset, or by uninstalling the app.",
        "PGK مجوز اینترنت ندارد و چیزی ارسال نمی‌کند. آنچه تایپ می‌کنید ثبت (لاگ) نمی‌شود.\n\n" +
            "فقط در حافظه خصوصی برنامه ذخیره می‌شود: تنظیمات، واژه‌ها و جفت‌واژه‌های آموخته‌شده، میان‌برها، شکلک‌های اخیر و در صورت روشن کردن، تاریخچه کلیپ‌بورد. این داده‌ها در پشتیبان‌گیری اندروید قرار نمی‌گیرند.\n\n" +
            "کادرهای رمز: بدون پیشنهاد، بدون یادگیری، بدون تاریخچه کلیپ‌بورد.\n\n" +
            "میکروفون: فقط وقتی تایپ صوتی را شروع کنید؛ تشخیص را سرویس گفتار دستگاه انجام می‌دهد.\n\n" +
            "همه داده‌ها را می‌توانید از «درباره و بازنشانی» یا با حذف برنامه پاک کنید.",
    )

    companion object {
        const val EXTRA_PAGE = "com.pgk.keyboard.PAGE"
    }
}
