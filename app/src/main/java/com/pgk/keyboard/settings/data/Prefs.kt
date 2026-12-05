package com.pgk.keyboard.settings.data

import com.pgk.keyboard.keyboard.layouts.Language

enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class KeyboardMode { STANDARD, ONE_HANDED_LEFT, ONE_HANDED_RIGHT, FLOATING }
enum class SwitchMethod { KEY, SPACE_LONG_PRESS }
enum class Tool { EMOJI, CLIPBOARD, EDITING, SETTINGS, VOICE, ONE_HANDED, FLOATING, TRANSLATE, GIF, STICKERS }

data class Prefs(
    val languages: List<Language> = listOf(Language.PERSIAN, Language.ENGLISH),
    val defaultLanguage: Language = Language.PERSIAN,
    val englishVariant: String = "qwerty",
    val switchMethod: SwitchMethod = SwitchMethod.KEY,
    val persianDigits: Boolean = true,

    val predictive: Boolean = true,
    val autoReplace: Boolean = false,
    val autoCap: Boolean = true,
    val autoSpace: Boolean = true,
    val doubleSpacePeriod: Boolean = true,
    val spellCheck: Boolean = true,
    val emojiSuggestions: Boolean = true,
    val nextWord: Boolean = true,
    val personalized: Boolean = true,
    val shortcutsEnabled: Boolean = true,

    val theme: ThemeMode = ThemeMode.SYSTEM,
    val highContrast: Boolean = false,
    val toolbarVisible: Boolean = true,
    val toolOrder: List<Tool> = Tool.entries.toList(),
    val hiddenTools: Set<Tool> = setOf(Tool.TRANSLATE, Tool.GIF, Tool.STICKERS, Tool.FLOATING, Tool.ONE_HANDED),
    val heightPercent: Int = 100,
    val widthPercent: Int = 100,
    val oneHandedPercent: Int = 80,
    val floatingPercent: Int = 80,
    val keySpacingDp: Int = 5,
    val fontPercent: Int = 100,
    val numberRow: Boolean = false,
    val altHints: Boolean = true,
    val customSymbols: String = "",
    val mode: KeyboardMode = KeyboardMode.STANDARD,
    val floatX: Int = 50,
    val floatY: Int = 100,

    val swipeTyping: Boolean = true,
    val cursorControl: Boolean = true,
    val longPressMs: Int = 300,
    val repeatMs: Int = 50,
    val vibrate: Boolean = true,
    val vibrationStrength: Int = 0,
    val sound: Boolean = false,
    val soundVolume: Int = 50,
    val animations: Boolean = true,

    val clipboardHistory: Boolean = false,
    val clipboardExpiryMinutes: Int = 60,
    val skinTone: Int = 0,
) {
    fun toMap(): Map<String, String> = linkedMapOf(
        "languages" to languages.joinToString(",") { it.name },
        "defaultLanguage" to defaultLanguage.name,
        "englishVariant" to englishVariant,
        "switchMethod" to switchMethod.name,
        "persianDigits" to "$persianDigits",
        "predictive" to "$predictive",
        "autoReplace" to "$autoReplace",
        "autoCap" to "$autoCap",
        "autoSpace" to "$autoSpace",
        "doubleSpacePeriod" to "$doubleSpacePeriod",
        "spellCheck" to "$spellCheck",
        "emojiSuggestions" to "$emojiSuggestions",
        "nextWord" to "$nextWord",
        "personalized" to "$personalized",
        "shortcutsEnabled" to "$shortcutsEnabled",
        "theme" to theme.name,
        "highContrast" to "$highContrast",
        "toolbarVisible" to "$toolbarVisible",
        "toolOrder" to toolOrder.joinToString(",") { it.name },
        "hiddenTools" to hiddenTools.joinToString(",") { it.name },
        "heightPercent" to "$heightPercent",
        "widthPercent" to "$widthPercent",
        "oneHandedPercent" to "$oneHandedPercent",
        "floatingPercent" to "$floatingPercent",
        "keySpacingDp" to "$keySpacingDp",
        "fontPercent" to "$fontPercent",
        "numberRow" to "$numberRow",
        "altHints" to "$altHints",
        "customSymbols" to customSymbols,
        "mode" to mode.name,
        "floatX" to "$floatX",
        "floatY" to "$floatY",
        "swipeTyping" to "$swipeTyping",
        "cursorControl" to "$cursorControl",
        "longPressMs" to "$longPressMs",
        "repeatMs" to "$repeatMs",
        "vibrate" to "$vibrate",
        "vibrationStrength" to "$vibrationStrength",
        "sound" to "$sound",
        "soundVolume" to "$soundVolume",
        "animations" to "$animations",
        "clipboardHistory" to "$clipboardHistory",
        "clipboardExpiryMinutes" to "$clipboardExpiryMinutes",
        "skinTone" to "$skinTone",
    )

    companion object {
        /** Tolerant decoding: unknown or damaged values fall back to defaults. */
        fun fromMap(m: Map<String, String>): Prefs {
            val d = Prefs()
            fun b(k: String, v: Boolean) = m[k]?.toBooleanStrictOrNull() ?: v
            fun i(k: String, v: Int, range: IntRange) = (m[k]?.toIntOrNull() ?: v).coerceIn(range.first, range.last)
            fun <T : Enum<T>> list(k: String, all: List<T>): List<T>? =
                m[k]?.split(',')?.mapNotNull { n -> all.firstOrNull { it.name == n } }?.distinct()
            fun <T : Enum<T>> one(k: String, all: List<T>, v: T): T = all.firstOrNull { it.name == m[k] } ?: v

            val languages = list("languages", Language.entries.toList())?.takeIf { it.isNotEmpty() } ?: d.languages
            val default = one("defaultLanguage", Language.entries.toList(), d.defaultLanguage)
            val order = list("toolOrder", Tool.entries.toList()).orEmpty()
            return Prefs(
                languages = languages,
                defaultLanguage = if (default in languages) default else languages.first(),
                englishVariant = m["englishVariant"] ?: d.englishVariant,
                switchMethod = one("switchMethod", SwitchMethod.entries.toList(), d.switchMethod),
                persianDigits = b("persianDigits", d.persianDigits),
                predictive = b("predictive", d.predictive),
                autoReplace = b("autoReplace", d.autoReplace),
                autoCap = b("autoCap", d.autoCap),
                autoSpace = b("autoSpace", d.autoSpace),
                doubleSpacePeriod = b("doubleSpacePeriod", d.doubleSpacePeriod),
                spellCheck = b("spellCheck", d.spellCheck),
                emojiSuggestions = b("emojiSuggestions", d.emojiSuggestions),
                nextWord = b("nextWord", d.nextWord),
                personalized = b("personalized", d.personalized),
                shortcutsEnabled = b("shortcutsEnabled", d.shortcutsEnabled),
                theme = one("theme", ThemeMode.entries.toList(), d.theme),
                highContrast = b("highContrast", d.highContrast),
                toolbarVisible = b("toolbarVisible", d.toolbarVisible),
                toolOrder = order + Tool.entries.filter { it !in order },
                hiddenTools = list("hiddenTools", Tool.entries.toList())?.toSet() ?: d.hiddenTools,
                heightPercent = i("heightPercent", d.heightPercent, 75..135),
                widthPercent = i("widthPercent", d.widthPercent, 80..100),
                oneHandedPercent = i("oneHandedPercent", d.oneHandedPercent, 65..90),
                floatingPercent = i("floatingPercent", d.floatingPercent, 60..95),
                keySpacingDp = i("keySpacingDp", d.keySpacingDp, 2..9),
                fontPercent = i("fontPercent", d.fontPercent, 80..130),
                numberRow = b("numberRow", d.numberRow),
                altHints = b("altHints", d.altHints),
                customSymbols = m["customSymbols"] ?: d.customSymbols,
                mode = one("mode", KeyboardMode.entries.toList(), d.mode),
                floatX = i("floatX", d.floatX, 0..100),
                floatY = i("floatY", d.floatY, 0..100),
                swipeTyping = b("swipeTyping", d.swipeTyping),
                cursorControl = b("cursorControl", d.cursorControl),
                longPressMs = i("longPressMs", d.longPressMs, 150..700),
                repeatMs = i("repeatMs", d.repeatMs, 25..150),
                vibrate = b("vibrate", d.vibrate),
                vibrationStrength = i("vibrationStrength", d.vibrationStrength, 0..100),
                sound = b("sound", d.sound),
                soundVolume = i("soundVolume", d.soundVolume, 0..100),
                animations = b("animations", d.animations),
                clipboardHistory = b("clipboardHistory", d.clipboardHistory),
                clipboardExpiryMinutes = i("clipboardExpiryMinutes", d.clipboardExpiryMinutes, 0..10080),
                skinTone = i("skinTone", d.skinTone, 0..5),
            )
        }
    }
}
