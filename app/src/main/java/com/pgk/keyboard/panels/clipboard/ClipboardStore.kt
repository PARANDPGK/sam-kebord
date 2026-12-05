package com.pgk.keyboard.panels.clipboard

data class ClipItem(val id: Long, val text: String, val time: Long, val pinned: Boolean)

/** Local-only clipboard history. Pinned items never expire. */
class ClipboardStore(private val maxItems: Int = 30) {
    private val items = ArrayList<ClipItem>()
    private var nextId = 1L

    @Synchronized
    fun add(text: String, now: Long) {
        if (text.isBlank() || text.length > 20_000) return
        val old = items.firstOrNull { it.text == text }
        if (old != null) items.remove(old)
        items.add(0, ClipItem(nextId++, text, now, old?.pinned == true))
        while (items.count { !it.pinned } > maxItems) items.removeAt(items.indexOfLast { !it.pinned })
    }

    @Synchronized
    fun list(now: Long, expiryMinutes: Int): List<ClipItem> {
        if (expiryMinutes > 0) items.removeAll { !it.pinned && now - it.time > expiryMinutes * 60_000L }
        return items.sortedWith(compareByDescending<ClipItem> { it.pinned }.thenByDescending { it.time })
    }

    @Synchronized
    fun togglePin(id: Long) {
        val i = items.indexOfFirst { it.id == id }
        if (i >= 0) items[i] = items[i].copy(pinned = !items[i].pinned)
    }

    @Synchronized fun delete(id: Long) { items.removeAll { it.id == id } }
    @Synchronized fun clear() { items.clear() }

    @Synchronized
    fun serialize(): String = items.joinToString("\n") {
        "${it.time}\t${if (it.pinned) 1 else 0}\t${escape(it.text)}"
    }

    @Synchronized
    fun load(data: String) {
        items.clear()
        data.lineSequence().forEach { line ->
            val p = line.split('\t', limit = 3)
            val time = p.getOrNull(0)?.toLongOrNull() ?: return@forEach
            if (p.size == 3) items.add(ClipItem(nextId++, unescape(p[2]), time, p[1] == "1"))
        }
    }

    companion object {
        fun escape(s: String): String =
            s.replace("\\", "\\\\").replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t")

        fun unescape(s: String): String {
            val out = StringBuilder(s.length)
            var i = 0
            while (i < s.length) {
                if (s[i] == '\\' && i + 1 < s.length) {
                    out.append(when (s[i + 1]) { 'n' -> '\n'; 'r' -> '\r'; 't' -> '\t'; else -> s[i + 1] })
                    i += 2
                } else out.append(s[i++])
            }
            return out.toString()
        }
    }
}
