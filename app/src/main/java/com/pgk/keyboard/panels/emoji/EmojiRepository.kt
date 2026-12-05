package com.pgk.keyboard.panels.emoji

data class Emoji(val value: String, val category: String, val keywords: String, val tone: Boolean)

/** Parses assets/emoji.tsv: category, emoji, toneFlag, keywords. */
class EmojiRepository(lines: Sequence<String>) {
    val all: List<Emoji> = lines.mapNotNull {
        val p = it.split('\t')
        if (p.size < 4) null else Emoji(p[1], p[0], p[3], p[2] == "1")
    }.toList()

    val categories: List<String> = all.map { it.category }.distinct()

    fun category(name: String): List<Emoji> = all.filter { it.category == name }

    fun search(query: String): List<Emoji> {
        val q = query.trim().lowercase().replace('ي', 'ی').replace('ك', 'ک')
        if (q.isEmpty()) return emptyList()
        return all.filter { it.keywords.contains(q) }
            .sortedBy { if (it.keywords.split(' ').any { w -> w.startsWith(q) }) 0 else 1 }
            .take(80)
    }

    fun withTone(value: String, tone: Int): String {
        if (tone !in 1..5 || all.none { it.value == value && it.tone }) return value
        val base = value.codePointAt(0)
        val rest = value.substring(Character.charCount(base)).removePrefix("\uFE0F")
        return String(Character.toChars(base)) + String(Character.toChars(0x1F3FA + tone)) + rest
    }
}
