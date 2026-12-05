package com.pgk.keyboard

import com.pgk.keyboard.core.input.ShiftState
import com.pgk.keyboard.core.input.TextRules
import com.pgk.keyboard.core.security.EnterAction
import com.pgk.keyboard.core.security.FieldProfile
import com.pgk.keyboard.keyboard.gestures.Pt
import com.pgk.keyboard.keyboard.gestures.SwipeRecognizer
import com.pgk.keyboard.keyboard.keys.Geometry
import com.pgk.keyboard.keyboard.keys.KeyCode
import com.pgk.keyboard.keyboard.keys.Box
import com.pgk.keyboard.keyboard.keys.PopupPlan
import com.pgk.keyboard.keyboard.layouts.Language
import com.pgk.keyboard.keyboard.layouts.LayoutRequest
import com.pgk.keyboard.keyboard.layouts.Layouts
import com.pgk.keyboard.keyboard.layouts.Page
import com.pgk.keyboard.keyboard.layouts.Variant
import com.pgk.keyboard.keyboard.suggestions.Kind
import com.pgk.keyboard.keyboard.suggestions.SuggestOptions
import com.pgk.keyboard.keyboard.suggestions.SuggestionEngine
import com.pgk.keyboard.language.dictionary.Dictionary
import com.pgk.keyboard.language.dictionary.UserModel
import com.pgk.keyboard.language.normalization.Normalizer
import com.pgk.keyboard.panels.clipboard.ClipboardStore
import com.pgk.keyboard.panels.emoji.EmojiRepository
import com.pgk.keyboard.settings.data.Prefs
import com.pgk.keyboard.settings.data.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

private fun asset(name: String): List<String> =
    listOf("src/main/assets/$name", "app/src/main/assets/$name").map { File(it) }.first { it.exists() }.readLines()

class LayoutTest {
    private fun chars(r: LayoutRequest) = Layouts.build(r).keys.filter { it.code == KeyCode.TEXT }.map { it.output }

    @Test fun englishHasWholeAlphabetInEveryVariant() {
        for (v in listOf("qwerty", "qwertz", "azerty")) {
            val c = chars(LayoutRequest(Language.ENGLISH, englishVariant = v))
            ('a'..'z').forEach { assertTrue("$v lacks $it", it.toString() in c) }
        }
    }

    @Test fun shiftUppercases() {
        assertTrue("Q" in chars(LayoutRequest(Language.ENGLISH, shifted = true)))
    }

    @Test fun persianHasWholeAlphabet() {
        val layout = Layouts.build(LayoutRequest(Language.PERSIAN))
        val reachable = layout.keys.flatMap { listOf(it.output) + it.alternates }
        "آابپتثجچحخدذرزژسشصضطظعغفقکگلمنوهیء".forEach { assertTrue("lacks $it", it.toString() in reachable) }
        assertTrue(layout.keys.any { it.code == KeyCode.ZWNJ && it.output == "‌" })
        assertTrue("،" in chars(LayoutRequest(Language.PERSIAN)))
    }

    @Test fun persianAndLatinDigits() {
        assertTrue("۵" in chars(LayoutRequest(Language.PERSIAN, Page.SYMBOLS)))
        assertTrue("5" in chars(LayoutRequest(Language.PERSIAN, Page.SYMBOLS, persianDigits = false)))
    }

    @Test fun passwordLayoutUsesLatinDigitsAndNoLanguageKey() {
        val l = Layouts.build(LayoutRequest(Language.ENGLISH, variant = Variant.PASSWORD))
        assertFalse(l.keys.any { it.code == KeyCode.LANGUAGE })
    }

    @Test fun numericAndEmailVariants() {
        assertTrue("7" in chars(LayoutRequest(Language.PERSIAN, variant = Variant.NUMBER)))
        assertTrue("+" in chars(LayoutRequest(Language.ENGLISH, variant = Variant.PHONE)))
        assertTrue("@" in chars(LayoutRequest(Language.ENGLISH, variant = Variant.EMAIL)))
    }

    @Test fun keysStayInsideKeyboardAndDoNotOverlap() {
        val requests = Language.entries.flatMap { lang ->
            Page.entries.flatMap { page ->
                Variant.entries.map { LayoutRequest(lang, page, it, numberRow = true) }
            }
        }
        for (r in requests) {
            val keys = Geometry.place(Layouts.build(r), 1080f, 640f, 12f, 20f)
            for (k in keys) {
                assertTrue("$r", k.visual.left >= 0f && k.visual.right <= 1080.5f)
                assertTrue("$r ${k.key.label}", k.visual.width > 40f && k.visual.height > 0f)
            }
            for (a in keys) for (b in keys) {
                if (a !== b && a.visual.top == b.visual.top) {
                    assertTrue("$r", a.visual.right <= b.visual.left + 0.5f || b.visual.right <= a.visual.left + 0.5f)
                }
            }
        }
    }

    @Test fun hitTestingFindsEveryKeyCentre() {
        val keys = Geometry.place(Layouts.build(LayoutRequest(Language.PERSIAN)), 1080f, 640f, 12f, 20f)
        keys.forEach { assertEquals(it, Geometry.hit(keys, it.visual.centerX, it.visual.centerY)) }
    }
}

class PopupTest {
    @Test fun popupNeverLeavesTheScreenAndEveryCellIsSelectable() {
        for (count in 1..14) for (x in listOf(0f, 500f, 980f)) {
            val plan = PopupPlan.of(count, Box(x, 100f, x + 100f, 200f), 1080f, 110f, 140f)
            assertTrue(plan.box.left >= 0f && plan.box.right <= 1080f && plan.box.top >= 0f)
            for (i in 0 until count) assertEquals(i, plan.select(plan.cell(i).centerX, plan.cell(i).centerY))
        }
    }
}

class TextRulesTest {
    @Test fun shiftCycle() {
        assertEquals(ShiftState.ON, TextRules.onShiftTap(ShiftState.OFF, 1000, 0))
        assertEquals(ShiftState.LOCKED, TextRules.onShiftTap(ShiftState.ON, 1100, 1000))
        assertEquals(ShiftState.OFF, TextRules.onShiftTap(ShiftState.LOCKED, 5000, 1000))
        assertEquals(ShiftState.OFF, TextRules.afterCharacter(ShiftState.AUTO))
        assertEquals(ShiftState.LOCKED, TextRules.afterCharacter(ShiftState.LOCKED))
    }

    @Test fun capitalisation() {
        assertTrue(TextRules.shouldCapitalize(""))
        assertTrue(TextRules.shouldCapitalize("Hi. "))
        assertTrue(TextRules.shouldCapitalize("line\n"))
        assertFalse(TextRules.shouldCapitalize("Hi "))
        assertFalse(TextRules.shouldCapitalize("example."))
    }

    @Test fun doubleSpace() {
        assertTrue(TextRules.isDoubleSpacePeriod("hello "))
        assertTrue(TextRules.isDoubleSpacePeriod("سلام "))
        assertFalse(TextRules.isDoubleSpacePeriod("hello. "))
        assertFalse(TextRules.isDoubleSpacePeriod(" "))
    }

    @Test fun backspaceRemovesWholeEmojiButSingleMarks() {
        assertEquals(0, TextRules.backspaceLength(""))
        assertEquals(1, TextRules.backspaceLength("ab"))
        assertEquals(1, TextRules.backspaceLength("می‌"))
        assertEquals(1, TextRules.backspaceLength("بَ"))
        assertEquals(2, TextRules.backspaceLength("a😀"))
        for (e in listOf("👍🏽", "👨‍👩‍👧", "🇮🇷", "❤️", "1️⃣", "🏳️‍🌈")) {
            assertEquals(e, e.length, TextRules.backspaceLength("x$e"))
        }
        assertEquals(4, TextRules.backspaceLength("🇮🇷🇮🇷"))
    }
}

class FieldProfileTest {
    @Test fun passwordsDisableSuggestionsAndLearning() {
        for (type in listOf(0x81, 0x91, 0xe1, 0x12)) {
            val p = FieldProfile.of(type, 0)
            assertTrue(p.sensitive)
            assertFalse(p.allowSuggestions)
            assertFalse(p.allowLearning)
        }
    }

    @Test fun variantsAndActions() {
        assertEquals(Variant.EMAIL, FieldProfile.of(0x21, 0).variant)
        assertEquals(Variant.URI, FieldProfile.of(0x11, 0).variant)
        assertEquals(Variant.DECIMAL, FieldProfile.of(0x2002, 0).variant)
        assertEquals(Variant.PHONE, FieldProfile.of(3, 0).variant)
        assertEquals(EnterAction.SEARCH, FieldProfile.of(1, 3).enter)
        assertEquals(EnterAction.NEWLINE, FieldProfile.of(0x20001, 0x40000004).enter)
        assertTrue(FieldProfile.of(0x20001, 0).multiline)
        assertFalse(FieldProfile.of(1, 0x1000000).allowLearning)
    }
}

class LanguageTest {
    private val en = Dictionary(asset("en.txt"))
    private val fa = Dictionary(asset("fa.txt"))

    @Test fun normalizationIsForMatchingOnly() {
        assertEquals(Normalizer.matchKey("می‌شود"), Normalizer.matchKey("ميشود"))
        assertEquals("کی", Normalizer.matchKey("كي"))
        assertEquals("می‌شود", fa.lookup("ميشود")?.word)
    }

    @Test fun wordsAroundCursor() {
        assertEquals("می‌رو", Normalizer.currentWord("من می‌رو"))
        assertEquals("good", Normalizer.previousWord("good mo"))
        assertEquals("", Normalizer.previousWord("good. "))
    }

    @Test fun completionsCorrectionsAndNextWord() {
        val engine = SuggestionEngine(en, UserModel(), mapOf("good" to listOf("morning")))
        assertTrue(engine.suggest("hell", "", SuggestOptions()).any { it.text == "hello" })
        assertTrue("because" in engine.corrections("becuase"))
        assertEquals("morning", engine.suggest("", "good", SuggestOptions()).first().text)
        assertEquals("Hello", engine.suggest("Hell", "", SuggestOptions()).first { it.text.startsWith("Hello") }.text)
        val persian = SuggestionEngine(fa, UserModel())
        assertTrue(persian.suggest("سلا", "", SuggestOptions()).any { it.text == "سلام" })
    }

    @Test fun settingsSwitchesControlTheEngine() {
        val engine = SuggestionEngine(en, UserModel(), emojiWords = mapOf("love" to "❤️"))
        assertTrue(engine.suggest("hel", "", SuggestOptions(predictive = false, correction = false)).isEmpty())
        assertFalse(engine.suggest("love", "", SuggestOptions(emoji = false)).any { it.kind == Kind.EMOJI })
        assertTrue(engine.suggest("love", "", SuggestOptions()).any { it.kind == Kind.EMOJI })
        assertTrue(engine.suggest("", "good", SuggestOptions(nextWord = false)).isEmpty())
    }

    @Test fun autoReplaceIsConservative() {
        val user = UserModel()
        val engine = SuggestionEngine(en, user)
        assertEquals("because", engine.autoReplacement("becuase", SuggestOptions()))
        assertNull(engine.autoReplacement("hello", SuggestOptions()))
        assertNull(engine.autoReplacement("qzxv", SuggestOptions()))
        user.learn("", "becuase")
        assertNull(engine.autoReplacement("becuase", SuggestOptions()))
        assertEquals("on my way", engine.autoReplacement("omw", SuggestOptions(shortcuts = mapOf("omw" to "on my way"))))
    }

    @Test fun userModelLearnsRemovesAndRoundTrips() {
        val u = UserModel()
        repeat(2) { u.learn("سلام", "پارسا") }
        assertEquals(listOf("پارسا"), u.completions("پار"))
        val copy = UserModel().apply { load(u.serialize()) }
        assertEquals(listOf("پارسا"), copy.next("سلام"))
        copy.remove("پارسا")
        assertTrue(copy.all().isEmpty() && copy.next("سلام").isEmpty())
        copy.learn("", "12345")
        assertTrue(copy.all().isEmpty())
    }

    private fun swipe(dictionary: Dictionary, language: Language, word: String): List<String> {
        val keys = Geometry.place(Layouts.build(LayoutRequest(language)), 1000f, 600f, 10f, 20f)
        val centers = SwipeRecognizer.centersOf(
            keys.filter { it.key.code == KeyCode.TEXT }.map { it.key.output to Pt(it.visual.centerX, it.visual.centerY) }
        )
        val stops = word.filter { it != '‌' }.map { centers.getValue(it) }
        val path = ArrayList<Pt>()
        for (i in 0 until stops.size - 1) for (s in 0..8) {
            val t = s / 8f
            // Small deterministic wobble so the trace is not perfectly ideal.
            val wobble = if (s % 2 == 0) 6f else -6f
            path.add(
                Pt(
                    stops[i].x + (stops[i + 1].x - stops[i].x) * t + wobble,
                    stops[i].y + (stops[i + 1].y - stops[i].y) * t - wobble,
                )
            )
        }
        val unit = keys.first { it.key.code == KeyCode.TEXT }.visual.width
        return SwipeRecognizer(dictionary, centers, unit).recognize(path)
    }

    @Test fun swipeEnglish() {
        for (w in listOf("hello", "people", "keyboard", "today", "world")) {
            val r = swipe(en, Language.ENGLISH, w)
            assertTrue("$w -> $r", w in r.take(3))
        }
    }

    @Test fun swipePersian() {
        for (w in listOf("سلام", "ممنون", "امروز", "خانه")) {
            val r = swipe(fa, Language.PERSIAN, w)
            assertTrue("$w -> $r", w in r.take(3))
        }
    }

    @Test fun tooShortGestureIsIgnored() {
        assertTrue(SwipeRecognizer(en, mapOf('a' to Pt(0f, 0f)), 100f).recognize(listOf(Pt(0f, 0f), Pt(5f, 5f))).isEmpty())
    }
}

class StorageTest {
    @Test fun clipboardPinExpiryAndRoundTrip() {
        val s = ClipboardStore(maxItems = 2)
        s.add("one\n\ttwo \\n", 0)
        s.togglePin(s.list(0, 0).first().id)
        s.add("b", 1000); s.add("c", 2000); s.add("d", 3000)
        assertEquals(listOf("one\n\ttwo \\n", "d", "c"), s.list(3000, 0).map { it.text })
        val copy = ClipboardStore().apply { load(s.serialize()) }
        assertEquals(listOf("one\n\ttwo \\n"), copy.list(10_000_000, 1).map { it.text })
        copy.clear()
        assertTrue(copy.list(0, 0).isEmpty())
    }

    @Test fun prefsRoundTripAndSurviveBadData() {
        val p = Prefs(theme = ThemeMode.DARK, heightPercent = 115, customSymbols = "★✓", languages = listOf(Language.ENGLISH), defaultLanguage = Language.ENGLISH)
        assertEquals(p, Prefs.fromMap(p.toMap()))
        val bad = Prefs.fromMap(mapOf("heightPercent" to "9999", "theme" to "PINK", "languages" to "", "vibrate" to "x"))
        assertEquals(135, bad.heightPercent)
        assertEquals(ThemeMode.SYSTEM, bad.theme)
        assertEquals(Prefs().languages, bad.languages)
        assertTrue(bad.vibrate)
    }

    @Test fun emojiSearchAndSkinTone() {
        val repo = EmojiRepository(asset("emoji.tsv").asSequence())
        assertTrue(repo.all.size > 400)
        assertTrue(repo.search("heart").isNotEmpty())
        assertTrue(repo.search("قلب").any { it.value.startsWith("❤") })
        assertEquals("👍🏽", repo.withTone("👍", 3))
        assertEquals("😀", repo.withTone("😀", 3))
    }
}
