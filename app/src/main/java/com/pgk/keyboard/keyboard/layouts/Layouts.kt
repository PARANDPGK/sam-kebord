package com.pgk.keyboard.keyboard.layouts

import com.pgk.keyboard.keyboard.keys.Key
import com.pgk.keyboard.keyboard.keys.KeyCode
import com.pgk.keyboard.keyboard.keys.KeyRow
import com.pgk.keyboard.keyboard.keys.KeyboardLayout
import com.pgk.keyboard.language.english.EnglishLayout
import com.pgk.keyboard.language.persian.PersianLayout

enum class Language(val tag: String, val displayName: String) {
    PERSIAN("fa-IR", "فارسی"),
    ENGLISH("en-US", "English (US)");

    companion object {
        fun fromTag(tag: String): Language? = entries.firstOrNull { it.tag.equals(tag, true) }
    }
}

enum class Page { LETTERS, SYMBOLS, SYMBOLS_2 }

enum class Variant { NORMAL, EMAIL, URI, PASSWORD, NUMBER, DECIMAL, PHONE }

data class LayoutRequest(
    val language: Language,
    val page: Page = Page.LETTERS,
    val variant: Variant = Variant.NORMAL,
    val shifted: Boolean = false,
    val numberRow: Boolean = false,
    val persianDigits: Boolean = true,
    val englishVariant: String = "qwerty",
    val customSymbols: String = "",
    val multipleLanguages: Boolean = true,
)

object Layouts {
    private fun text(s: String, alt: List<String> = emptyList(), w: Float = 1f) =
        Key(KeyCode.TEXT, s, s, alt, w)

    private val backspace = Key(KeyCode.BACKSPACE, "⌫", "", weight = 1.5f)
    private val enter = Key(KeyCode.ENTER, "⏎", "\n", weight = 1.7f)

    fun build(r: LayoutRequest): KeyboardLayout {
        if (r.variant == Variant.NUMBER || r.variant == Variant.DECIMAL) return numeric(r.variant == Variant.DECIMAL)
        if (r.variant == Variant.PHONE) return phone()
        return when (r.page) {
            Page.LETTERS -> letters(r)
            Page.SYMBOLS -> symbols(r, false)
            Page.SYMBOLS_2 -> symbols(r, true)
        }
    }

    private fun digitRow(r: LayoutRequest): KeyRow {
        val persian = r.language == Language.PERSIAN && r.persianDigits && r.variant == Variant.NORMAL
        val main = if (persian) PersianLayout.digits else PersianLayout.latinDigits
        val other = if (persian) PersianLayout.latinDigits else PersianLayout.digits
        return KeyRow(main.mapIndexed { i, d -> text(d, listOf(other[i])) })
    }

    private fun letters(r: LayoutRequest): KeyboardLayout {
        val rows = ArrayList<KeyRow>()
        if (r.numberRow) rows.add(digitRow(r))
        if (r.language == Language.PERSIAN) {
            PersianLayout.rows.forEachIndexed { i, row ->
                val keys = row.map { text(it, PersianLayout.alternates[it].orEmpty()) }
                rows.add(KeyRow(if (i == 2) keys + backspace.copy(weight = 1f) else keys))
            }
        } else {
            val src = EnglishLayout.rows(r.englishVariant)
            src.forEachIndexed { i, row ->
                val keys = row.mapIndexed { column, c ->
                    val label = if (r.shifted) c.uppercaseChar().toString() else c.toString()
                    var alt = EnglishLayout.alternates[c].orEmpty()
                        .map { if (r.shifted && it != "ß") it.uppercase() else it }
                    // Without a number row the top letter row offers digits on long press.
                    if (!r.numberRow && i == 0 && column < 10) alt = listOf(PersianLayout.latinDigits[column]) + alt
                    text(label, alt)
                }
                rows.add(
                    when (i) {
                        1 -> KeyRow(keys, indent = if (row.length < 10) 0.5f else 0f)
                        2 -> KeyRow(
                            listOf(Key(KeyCode.SHIFT, "⇧", "", weight = 1.5f)) + keys + backspace
                        )
                        else -> KeyRow(keys)
                    }
                )
            }
        }
        rows.add(bottomRow(r, symbolsPage = false))
        return KeyboardLayout("letters-${r.language.tag}-${r.variant}", rows)
    }

    private fun bottomRow(r: LayoutRequest, symbolsPage: Boolean): KeyRow {
        val fa = r.language == Language.PERSIAN
        val keys = ArrayList<Key>()
        keys.add(
            if (symbolsPage) Key(KeyCode.LETTERS, if (fa) "ابپ" else "ABC", "", weight = 1.5f)
            else Key(KeyCode.SYMBOLS, if (fa) "۱۲۳؟" else "?123", "", weight = 1.5f)
        )
        if (r.multipleLanguages && r.variant == Variant.NORMAL) keys.add(Key(KeyCode.LANGUAGE, "🌐", ""))
        val comma = if (fa) "،" else ","
        keys.add(
            when (r.variant) {
                Variant.EMAIL -> text("@")
                Variant.URI -> text("/")
                else -> text(comma, if (fa) listOf(",", "؛") else listOf(";"))
            }
        )
        if (fa && !symbolsPage && r.variant == Variant.NORMAL) {
            keys.add(Key(KeyCode.ZWNJ, "نیم‌فاصله", PersianLayout.ZWNJ, weight = 1.3f))
        }
        keys.add(Key(KeyCode.SPACE, r.language.displayName, " ", weight = 4f))
        val dotAlternates = LinkedHashSet<String>()
        if (r.variant == Variant.EMAIL || r.variant == Variant.URI) {
            dotAlternates.addAll(listOf(".com", ".ir", ".org", ".net"))
        } else {
            dotAlternates.addAll(if (fa) listOf("؟", "!", ":", "؛", "«", "»", "…") else listOf("?", "!", ":", "'", "\"", "-", "…"))
        }
        r.customSymbols.codePoints().toArray()
            .filter { !Character.isWhitespace(it) }
            .forEach { dotAlternates.add(String(Character.toChars(it))) }
        keys.add(text(".", dotAlternates.toList().take(14)))
        keys.add(enter)
        // Keep the bottom row the same total width as the letter rows.
        val target = if (fa) 11f else 10f
        val others = keys.filter { it.code != KeyCode.SPACE }.fold(0f) { a, k -> a + k.weight }
        return KeyRow(keys.map { if (it.code == KeyCode.SPACE) it.copy(weight = maxOf(2.5f, target - others)) else it })
    }

    private fun symbols(r: LayoutRequest, second: Boolean): KeyboardLayout {
        val fa = r.language == Language.PERSIAN
        val rows = ArrayList<KeyRow>()
        if (!second) {
            rows.add(digitRow(r))
            rows.add(KeyRow(listOf("@", "#", if (fa) "﷼" else "$", "_", "&", "-", "+", "(", ")", "/").map { symbol(it) }))
            rows.add(
                KeyRow(
                    listOf(Key(KeyCode.SYMBOLS_PAGE, "1/2", "", weight = 1.5f)) +
                        listOf("*", "\"", "'", ":", if (fa) "؛" else ";", "!", if (fa) "؟" else "?").map { symbol(it) } +
                        backspace
                )
            )
        } else {
            rows.add(KeyRow(listOf("~", "`", "|", "•", "√", "π", "÷", "×", "¶", "∆").map { symbol(it) }))
            rows.add(KeyRow(listOf("£", "¢", "€", "¥", "^", "°", "=", "{", "}", "\\").map { symbol(it) }))
            rows.add(
                KeyRow(
                    listOf(Key(KeyCode.SYMBOLS_PAGE, "2/2", "", weight = 1.5f)) +
                        listOf("%", "©", "®", "™", "✓", "[", "]").map { symbol(it) } +
                        backspace
                )
            )
        }
        rows.add(bottomRow(r, symbolsPage = true))
        return KeyboardLayout("symbols-${if (second) 2 else 1}-${r.language.tag}", rows)
    }

    private fun symbol(s: String): Key = text(
        s,
        when (s) {
            "-" -> listOf("–", "—", "·")
            "\"" -> listOf("«", "»", "“", "”", "„")
            "'" -> listOf("‘", "’", "‚")
            "(" -> listOf("<", "[", "{")
            ")" -> listOf(">", "]", "}")
            "%" -> listOf("‰", "٪")
            "$" -> listOf("€", "£", "¥", "﷼")
            else -> emptyList()
        }
    )

    private fun numeric(decimal: Boolean): KeyboardLayout = KeyboardLayout(
        if (decimal) "decimal" else "number",
        listOf(
            KeyRow(listOf(text("1"), text("2"), text("3"), text("-"))),
            KeyRow(listOf(text("4"), text("5"), text("6"), text(if (decimal) "." else ","))),
            KeyRow(listOf(text("7"), text("8"), text("9"), backspace.copy(weight = 1f))),
            KeyRow(listOf(text(","), text("0"), text("."), enter.copy(weight = 1f))),
        )
    )

    private fun phone(): KeyboardLayout = KeyboardLayout(
        "phone",
        listOf(
            KeyRow(listOf(text("1"), text("2"), text("3"), text("-"))),
            KeyRow(listOf(text("4"), text("5"), text("6"), text("+"))),
            KeyRow(listOf(text("7"), text("8"), text("9"), backspace.copy(weight = 1f))),
            KeyRow(listOf(text("*"), text("0", listOf("+")), text("#"), enter.copy(weight = 1f))),
        )
    )
}
