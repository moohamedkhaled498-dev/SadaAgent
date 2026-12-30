package com.sada.agent.routine

import com.sada.agent.core.ArabicTextUtils

object RoutineMatcher {
    private val prefixWords = listOf("شغل", "فعل", "اعمل", "افتح", "ابدأ", "ابدا", "run", "start", "enable")

    fun match(rawCommand: String, routines: List<Routine>): Routine? {
        val normCmd = ArabicTextUtils.normalize(rawCommand)
        if (normCmd.isEmpty()) return null

        val strippedCmd = stripLeadingCommandWord(normCmd)
        val enabled = routines.filter { it.enabled }

        // 1. Exact trigger or exact routine name match
        for (routine in enabled) {
            val candidates = (routine.triggerPhrases + routine.name).map { ArabicTextUtils.normalize(it) }.filter { it.isNotEmpty() }
            if (candidates.any { it == normCmd || it == strippedCmd }) {
                return routine
            }
        }

        // 2. Best contained phrase match (prefer longest matching phrase to avoid accidental short collisions)
        var bestRoutine: Routine? = null
        var bestLength = 0
        for (routine in enabled) {
            val candidates = (routine.triggerPhrases + routine.name).map { ArabicTextUtils.normalize(it) }.filter { it.length >= 3 }
            for (phrase in candidates) {
                if (normCmd.contains(phrase) && phrase.length > bestLength) {
                    bestLength = phrase.length
                    bestRoutine = routine
                }
            }
        }
        return bestRoutine
    }

    private fun stripLeadingCommandWord(normCmd: String): String {
        val tokens = normCmd.split(' ')
        if (tokens.size >= 2 && tokens.first() in prefixWords) {
            return tokens.drop(1).joinToString(" ")
        }
        return normCmd
    }
}
