package com.sada.agent

import com.sada.agent.agent.GeminiResponseParser
import com.sada.agent.core.AgentAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiResponseParserTest {
    @Test
    fun parsesVisionTapCoordinatesFromCodeFenceJson() {
        val raw = """
            ```json
            {
              "reply": "ضغطت على أيقونة الإرسال",
              "actions": [
                {"type": "tap_xy", "x": 500, "y": 900, "description": "زر الإرسال"}
              ]
            }
            ```
        """.trimIndent()
        val plan = GeminiResponseParser.parse(raw, usedVision = true)
        assertTrue(plan.usedVision)
        assertEquals("ضغطت على أيقونة الإرسال", plan.replyMessage)
        assertEquals(AgentAction.TapNormalized(500, 900, "زر الإرسال"), plan.actions.first())
    }

    @Test
    fun convertsNormalizedCoordinatesToScreenPixels() {
        assertEquals(540, GeminiResponseParser.normalizedToPixel(500, 1080))
        assertEquals(0, GeminiResponseParser.normalizedToPixel(-10, 1080))
        assertEquals(1079, GeminiResponseParser.normalizedToPixel(1500, 1080))
    }

    @Test
    fun fallsBackToSpeakWhenResponseIsPlainText() {
        val plan = GeminiResponseParser.parse("الشاشة تعرض محادثة واتساب", usedVision = true)
        assertEquals(1, plan.actions.size)
        assertTrue(plan.actions.first() is AgentAction.Speak)
    }
}
