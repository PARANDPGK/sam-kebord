package com.pgk.keyboard.language.english

object EnglishLayout {
    val variants = listOf("qwerty", "qwertz", "azerty")

    fun rows(variant: String): List<String> = when (variant) {
        "qwertz" -> listOf("qwertzuiop", "asdfghjkl", "yxcvbnm")
        "azerty" -> listOf("azertyuiop", "qsdfghjklm", "wxcvbn")
        else -> listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")
    }

    val alternates: Map<Char, List<String>> = mapOf(
        'a' to listOf("à", "á", "â", "ä", "å", "æ", "ã"),
        'c' to listOf("ç", "ć", "č"),
        'e' to listOf("è", "é", "ê", "ë", "ē"),
        'i' to listOf("ì", "í", "î", "ï", "ī"),
        'n' to listOf("ñ", "ń"),
        'o' to listOf("ò", "ó", "ô", "ö", "õ", "ø", "œ"),
        's' to listOf("ß", "ś", "š"),
        'u' to listOf("ù", "ú", "û", "ü", "ū"),
        'y' to listOf("ý", "ÿ"),
        'z' to listOf("ź", "ż", "ž"),
    )
}
