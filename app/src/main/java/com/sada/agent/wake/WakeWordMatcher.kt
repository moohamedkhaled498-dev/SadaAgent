package com.sada.agent.wake

import com.sada.agent.core.ArabicTextUtils

object WakeWordMatcher {
    /**
     * Checks if the recognized phrase contains any configured wake phrase,
     * and returns the trailing command (if the user spoke wake word + command in one sentence).
     */
    fun matchAndStrip(transcript: String, wakePhrases: List<String>): WakeMatchResult? {
        val normText = ArabicTextUtils.normalize(transcript)
        if (normText.isEmpty()) return null

        val sortedPhrases = wakePhrases
            .map { it to ArabicTextUtils.normalize(it) }
            .filter { it.second.isNotEmpty() }
            .sortedByDescending { it.second.length }

        for ((original, normPhrase) in sortedPhrases) {
            val idx = normText.indexOf(normPhrase)
            if (idx >= 0) {
                val after = normText.substring(idx + normPhrase.length).trim()
                // Guard against accidental substring inside much longer unrelated words
                val beforeOk = idx == 0 || normText[idx - 1] == ' '
                val afterBoundaryIdx = idx + normPhrase.length
                val afterOk = afterBoundaryIdx == normText.length || normText[afterBoundaryIdx] == ' '
                if (beforeOk && afterOk) {
                    return WakeMatchResult(
                        matchedPhrase = original,
                        inlineCommand = after
                    )
                }
            }
        }
        return null
    }
}

data class WakeMatchResult(
    val matchedPhrase: String,
    val inlineCommand: String
)
