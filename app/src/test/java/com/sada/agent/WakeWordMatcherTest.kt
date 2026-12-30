package com.sada.agent

import com.sada.agent.wake.WakeWordMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class WakeWordMatcherTest {
    private val phrases = listOf("يا صدى", "صدى", "sada")

    @Test
    fun matchesArabicWakeWordAndStripsInlineCommand() {
        val res = WakeWordMatcher.matchAndStrip("يا صَدَى افتح واتساب", phrases)
        assertNotNull(res)
        assertEquals("يا صدى", res?.matchedPhrase)
        assertEquals("افتح واتساب", res?.inlineCommand)
    }

    @Test
    fun matchesEnglishWakeWordCaseInsensitive() {
        val res = WakeWordMatcher.matchAndStrip("Sada turn on flashlight", phrases)
        assertNotNull(res)
        assertEquals("turn on flashlight", res?.inlineCommand)
    }

    @Test
    fun ignoresSubstringInsideAnotherWord() {
        assertNull(WakeWordMatcher.matchAndStrip("اصدقاء الصداقة", phrases))
    }
}
