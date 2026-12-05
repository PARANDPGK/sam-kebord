package com.pgk.keyboard.settings.repository

import android.content.Context
import com.pgk.keyboard.language.dictionary.UserModel
import com.pgk.keyboard.panels.clipboard.ClipboardStore
import java.io.File
import java.util.concurrent.Executors

/** App-private files: learned words, clipboard history, shortcuts, emoji usage. */
class LocalData private constructor(private val dir: File) {
    private val io = Executors.newSingleThreadExecutor()
    val userModel = UserModel()
    val clipboard = ClipboardStore()
    val shortcuts = LinkedHashMap<String, String>()
    /** Emoji to use count; iteration order is least recently used first. */
    val emojiUse = LinkedHashMap<String, Int>()

    init {
        userModel.load(read("learned.tsv"))
        clipboard.load(read("clipboard.tsv"))
        read("shortcuts.tsv").lineSequence().forEach {
            val p = it.split('\t', limit = 2)
            if (p.size == 2) shortcuts[ClipboardStore.unescape(p[0])] = ClipboardStore.unescape(p[1])
        }
        read("emoji_use.tsv").lineSequence().forEach {
            val p = it.split('\t')
            val n = p.getOrNull(1)?.toIntOrNull()
            if (n != null) emojiUse[p[0]] = n
        }
    }

    private fun read(name: String): String = try {
        File(dir, name).takeIf { it.exists() }?.readText().orEmpty()
    } catch (e: java.io.IOException) {
        android.util.Log.w("PGK", "Could not read a local data file", e)
        ""
    }

    private fun write(name: String, content: String) {
        io.execute {
            try {
                val tmp = File(dir, "$name.tmp")
                tmp.writeText(content)
                if (!tmp.renameTo(File(dir, name))) android.util.Log.w("PGK", "Could not replace a local data file")
            } catch (e: java.io.IOException) {
                android.util.Log.w("PGK", "Could not write a local data file", e)
            }
        }
    }

    fun saveWords() = write("learned.tsv", userModel.serialize())
    fun saveClipboard() = write("clipboard.tsv", clipboard.serialize())
    fun saveShortcuts() = write(
        "shortcuts.tsv",
        shortcuts.entries.joinToString("\n") { ClipboardStore.escape(it.key) + "\t" + ClipboardStore.escape(it.value) },
    )

    fun useEmoji(value: String) {
        val n = emojiUse.remove(value) ?: 0
        emojiUse[value] = n + 1
        while (emojiUse.size > 200) emojiUse.remove(emojiUse.keys.first())
        write("emoji_use.tsv", emojiUse.entries.joinToString("\n") { "${it.key}\t${it.value}" })
    }

    fun clearEmoji() {
        emojiUse.clear()
        write("emoji_use.tsv", "")
    }

    companion object {
        @Volatile private var instance: LocalData? = null
        fun get(context: Context): LocalData = instance ?: synchronized(this) {
            instance ?: LocalData(context.applicationContext.filesDir).also { instance = it }
        }
    }
}
