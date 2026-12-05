package com.pgk.keyboard.keyboard.keys

enum class KeyCode {
    TEXT, SHIFT, BACKSPACE, ENTER, SPACE, SYMBOLS, SYMBOLS_PAGE, LETTERS, LANGUAGE, ZWNJ
}

/** One key. [weight] is relative width inside its row. */
data class Key(
    val code: KeyCode,
    val label: String = "",
    val output: String = label,
    val alternates: List<String> = emptyList(),
    val weight: Float = 1f,
) {
    val isAction: Boolean get() = code != KeyCode.TEXT && code != KeyCode.SPACE && code != KeyCode.ZWNJ
}

/** [indent] is empty space (in weight units) added on both sides of the row. */
data class KeyRow(val keys: List<Key>, val indent: Float = 0f) {
    val totalWeight: Float get() = keys.fold(0f) { a, k -> a + k.weight } + indent * 2
}

data class KeyboardLayout(val id: String, val rows: List<KeyRow>) {
    val keys: List<Key> get() = rows.flatMap { it.keys }
}
