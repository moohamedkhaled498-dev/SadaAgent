package com.sada.agent

import com.sada.agent.agent.OfflineCommandParser
import com.sada.agent.core.AgentAction
import com.sada.agent.core.NavAction
import com.sada.agent.core.ScrollDirection
import com.sada.agent.core.SettingsPanel
import com.sada.agent.core.VolumeMode
import com.sada.agent.routine.DefaultRoutines
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineCommandParserTest {
    private val routines = DefaultRoutines.all()

    @Test
    fun matchesRoutinesBeforeGenericCommands() {
        val sleep = OfflineCommandParser.parse("وضع النوم", routines)
        assertEquals(AgentAction.RunRoutine("sleep_mode"), sleep)

        val drive = OfflineCommandParser.parse("شغل وضع السواقة", routines)
        assertEquals(AgentAction.RunRoutine("driving_mode"), drive)
    }

    @Test
    fun parsesFlashlightOnAndOff() {
        assertEquals(AgentAction.SetFlashlight(true), OfflineCommandParser.parse("شغل الكشاف"))
        assertEquals(AgentAction.SetFlashlight(false), OfflineCommandParser.parse("اطفي الكشاف"))
    }

    @Test
    fun parsesVolumeAndBrightness() {
        assertEquals(AgentAction.AdjustVolume(VolumeMode.MUTE), OfflineCommandParser.parse("اكتم الصوت"))
        assertEquals(AgentAction.AdjustVolume(VolumeMode.SET, 40), OfflineCommandParser.parse("خلي الصوت ٤٠"))
        assertEquals(AgentAction.SetBrightness(20), OfflineCommandParser.parse("وطي السطوع"))
        assertEquals(AgentAction.SetBrightness(85), OfflineCommandParser.parse("اضبط الاضاءة 85"))
    }

    @Test
    fun parsesOpenAppAndSettings() {
        assertEquals(AgentAction.OpenApp("واتساب"), OfflineCommandParser.parse("افتح واتساب"))
        assertEquals(AgentAction.OpenSettingsPanel(SettingsPanel.WIFI), OfflineCommandParser.parse("افتح واي فاي"))
        assertEquals(AgentAction.OpenSettingsPanel(SettingsPanel.BLUETOOTH), OfflineCommandParser.parse("افتح البلوتوث"))
    }

    @Test
    fun parsesVisionTriggerAndInfoCommands() {
        assertTrue(OfflineCommandParser.parse("شايف إيه في الشاشة؟") is AgentAction.TriggerVision)
        assertEquals(AgentAction.ReportBattery, OfflineCommandParser.parse("البطارية كام"))
        assertEquals(AgentAction.ReportTime, OfflineCommandParser.parse("الساعة كام"))
    }

    @Test
    fun parsesAlarmTimerAndNavigation() {
        assertEquals(AgentAction.SetTimer(300, "مؤقت صدى"), OfflineCommandParser.parse("مؤقت 5 دقائق"))
        assertEquals(AgentAction.SetAlarm(19, 30, "منبه صدى"), OfflineCommandParser.parse("اضبط منبه 7 30 مساء"))
        assertEquals(AgentAction.GlobalNav(NavAction.BACK), OfflineCommandParser.parse("ارجع"))
        assertEquals(AgentAction.Scroll(ScrollDirection.DOWN), OfflineCommandParser.parse("انزل لتحت"))
    }

    @Test
    fun returnsNullForComplexQueryForGemini() {
        assertNull(OfflineCommandParser.parse("لخصلي آخر رسالة جاتلي وابعتلهم رد مناسب"))
    }
}
