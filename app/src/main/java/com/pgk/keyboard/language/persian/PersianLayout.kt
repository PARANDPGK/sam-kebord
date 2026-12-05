package com.pgk.keyboard.language.persian

object PersianLayout {
    const val ZWNJ = "\u200C"

    val rows: List<List<String>> = listOf(
        listOf("ض", "ص", "ث", "ق", "ف", "غ", "ع", "ه", "خ", "ح", "ج"),
        listOf("ش", "س", "ی", "ب", "ل", "ا", "ت", "ن", "م", "ک", "گ"),
        listOf("ظ", "ط", "ژ", "ز", "ر", "ذ", "د", "پ", "و", "چ"),
    )

    val alternates: Map<String, List<String>> = mapOf(
        "ا" to listOf("آ", "أ", "إ", "ء", "ٱ"),
        "ی" to listOf("ئ", "ي", "ى"),
        "و" to listOf("ؤ"),
        "ه" to listOf("ۀ", "ة", "ه\u200C"),
        "ک" to listOf("ك"),
        "ت" to listOf("ة"),
        "ف" to listOf("\u064E", "\u064F", "\u0650"),
        "ق" to listOf("\u064B", "\u064C", "\u064D"),
        "ث" to listOf("\u0651", "\u0652"),
    )

    val digits = listOf("۱", "۲", "۳", "۴", "۵", "۶", "۷", "۸", "۹", "۰")
    val latinDigits = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
}
