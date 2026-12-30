package com.sada.agent

import com.sada.agent.agent.ScreenTreeFormatter
import com.sada.agent.agent.UiElementSummary
import com.sada.agent.core.VisionMode
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenTreeFormatterTest {
    private fun el(text: String = "", desc: String = "", click: Boolean = false) = UiElementSummary(
        className = "android.widget.ImageButton",
        text = text,
        contentDesc = desc,
        viewId = "btn",
        clickable = click,
        editable = false,
        boundsLeft = 0,
        boundsTop = 0,
        boundsRight = 100,
        boundsBottom = 100
    )

    @Test
    fun triggersVisionOnUnlabeledIconButtonsInAutoMode() {
        val screen = listOf(
            el(text = "الإعدادات", click = true),
            el(text = "الملف الشخصي", click = true),
            el(text = "المزيد", click = false),
            el(text = "", click = true),
            el(text = "", click = true)
        )
        assertTrue(ScreenTreeFormatter.shouldUseVision("اضغط على الأيقونة فوق", screen, VisionMode.AUTO))
        assertTrue(ScreenTreeFormatter.shouldUseVision("افتح الزر التاني", screen, VisionMode.AUTO))
    }

    @Test
    fun skipsVisionOnCleanLabeledScreenInAutoMode() {
        val screen = listOf(
            el(text = "الرئيسية", click = true),
            el(text = "الرسائل", click = true),
            el(text = "الإشعارات", click = true),
            el(text = "الإعدادات", click = true)
        )
        assertFalse(ScreenTreeFormatter.shouldUseVision("افتح الرسائل", screen, VisionMode.AUTO))
    }

    @Test
    fun respectsAlwaysAndOffModes() {
        val cleanScreen = listOf(
            el(text = "أ", click = true),
            el(text = "ب", click = true),
            el(text = "ج", click = true),
            el(text = "د", click = true)
        )
        assertTrue(ScreenTreeFormatter.shouldUseVision("افتح أ", cleanScreen, VisionMode.ALWAYS))
        assertFalse(ScreenTreeFormatter.shouldUseVision("شايف إيه؟", cleanScreen, VisionMode.OFF))
    }

    @Test
    fun compactFormatMarksUnlabeledIcons() {
        val text = ScreenTreeFormatter.formatCompact("com.example", listOf(el(click = true)))
        assertTrue(text.contains("<NO_TEXT_ICON>"))
    }
}
