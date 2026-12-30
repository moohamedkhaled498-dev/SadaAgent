package com.sada.agent

import com.sada.agent.routine.DefaultRoutines
import com.sada.agent.routine.Routine
import com.sada.agent.routine.RoutineJsonCodec
import com.sada.agent.routine.RoutineMatcher
import com.sada.agent.routine.RoutineStep
import com.sada.agent.routine.RoutineStepType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class RoutineMatcherAndCodecTest {
    @Test
    fun matchesEgyptianAliasTriggers() {
        val defaults = DefaultRoutines.all()
        assertEquals("sleep_mode", RoutineMatcher.match("عايز أنام", defaults)?.id)
        assertEquals("driving_mode", RoutineMatcher.match("فعل وضع القيادة", defaults)?.id)
        assertEquals("work_focus", RoutineMatcher.match("ابدأ بومودورو", defaults)?.id)
    }

    @Test
    fun ignoresDisabledRoutines() {
        val disabled = DefaultRoutines.all().map {
            if (it.id == "sleep_mode") it.copy(enabled = false) else it
        }
        assertNull(RoutineMatcher.match("وضع النوم", disabled))
    }

    @Test
    fun encodesAndDecodesRoutinesLosslessly() {
        val custom = listOf(
            Routine(
                id = "gym_mode",
                name = "وضع الجيم",
                iconEmoji = "💪",
                description = "رفع الصوت وتشغيل سبوتيفاي",
                triggerPhrases = listOf("وضع الجيم", "رايح اتمرن"),
                steps = listOf(
                    RoutineStep(RoutineStepType.SET_VOLUME, "90"),
                    RoutineStep(RoutineStepType.OPEN_APP, "spotify"),
                    RoutineStep(RoutineStepType.SPEAK, "عاش يا بطل")
                ),
                enabled = true
            )
        )
        val encoded = RoutineJsonCodec.encode(custom)
        val decoded = RoutineJsonCodec.decode(encoded)
        assertEquals(1, decoded.size)
        assertEquals("gym_mode", decoded[0].id)
        assertEquals("وضع الجيم", decoded[0].name)
        assertEquals(3, decoded[0].steps.size)
        assertEquals(RoutineStepType.SET_VOLUME, decoded[0].steps[0].type)
        assertNotNull(RoutineMatcher.match("رايح اتمرن", decoded))
    }
}
