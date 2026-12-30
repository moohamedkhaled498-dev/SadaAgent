package com.sada.agent.core

object ArabicTextUtils {
    private val diacriticsRegex = Regex("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]")
    private val punctuationRegex = Regex("[^\\p{L}\\p{N}\\s]")
    private val multiSpaceRegex = Regex("\\s+")

    private val arabicDigits = mapOf(
        '٠' to '0', '١' to '1', '٢' to '2', '٣' to '3', '٤' to '4',
        '٥' to '5', '٦' to '6', '٧' to '7', '٨' to '8', '٩' to '9',
        '۰' to '0', '۱' to '1', '۲' to '2', '۳' to '3', '۴' to '4',
        '۵' to '5', '۶' to '6', '۷' to '7', '۸' to '8', '۹' to '9'
    )

    fun normalize(input: String): String {
        if (input.isBlank()) return ""
        val sb = StringBuilder(input.length)
        for (ch in input.lowercase()) {
            when (ch) {
                'أ', 'إ', 'آ', 'ٱ' -> sb.append('ا')
                'ى' -> sb.append('ي')
                'ة' -> sb.append('ه')
                'ؤ' -> sb.append('و')
                'ئ' -> sb.append('ي')
                else -> sb.append(arabicDigits[ch] ?: ch)
            }
        }
        return sb.toString()
            .replace(diacriticsRegex, "")
            .replace(punctuationRegex, " ")
            .replace(multiSpaceRegex, " ")
            .trim()
    }

    fun extractFirstInt(input: String): Int? {
        val norm = normalize(input)
        val match = Regex("\\d+").find(norm) ?: return null
        return match.value.toIntOrNull()
    }

    fun containsAny(normalizedText: String, vararg keywords: String): Boolean =
        keywords.any { kw ->
            val nkw = normalize(kw)
            nkw.isNotEmpty() && normalizedText.contains(nkw)
        }
}
