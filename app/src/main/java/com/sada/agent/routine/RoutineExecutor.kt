package com.sada.agent.routine

import com.sada.agent.agent.ActionExecutor
import com.sada.agent.agent.OfflineCommandParser
import com.sada.agent.core.AgentAction
import com.sada.agent.core.ExecutionResult
import com.sada.agent.core.SettingsPanel

class RoutineExecutor(
    private val actionExecutor: ActionExecutor
) {
    suspend fun run(routine: Routine): ExecutionResult {
        if (routine.steps.isEmpty()) {
            return ExecutionResult(false, "الروتين \"${routine.name}\" لا يحتوي على خطوات.")
        }

        val summaries = mutableListOf<String>()
        var allOk = true

        for (step in routine.steps) {
            val action = stepToAction(step)
            if (action == null) {
                summaries.add("خطوة غير معروفة: ${step.type.labelAr}")
                allOk = false
                continue
            }
            val res = actionExecutor.execute(action)
            if (!res.success) allOk = false
            summaries.add(res.message)
        }

        return ExecutionResult(
            success = allOk,
            message = summaries.joinToString(" • ").ifBlank { "تم تنفيذ ${routine.name}" }
        )
    }

    private fun stepToAction(step: RoutineStep): AgentAction? {
        val v = step.value.trim()
        return when (step.type) {
            RoutineStepType.SET_BRIGHTNESS -> AgentAction.SetBrightness(v.toIntOrNull()?.coerceIn(1, 100) ?: 50)
            RoutineStepType.SET_VOLUME -> AgentAction.AdjustVolume(
                com.sada.agent.core.VolumeMode.SET,
                v.toIntOrNull()?.coerceIn(0, 100) ?: 50
            )
            RoutineStepType.SET_DND -> AgentAction.SetDnd(isTruthy(v))
            RoutineStepType.SET_FLASHLIGHT -> AgentAction.SetFlashlight(isTruthy(v))
            RoutineStepType.OPEN_APP -> if (v.isNotEmpty()) AgentAction.OpenApp(v) else null
            RoutineStepType.OPEN_PANEL -> {
                val panel = when (v.lowercase()) {
                    "wifi" -> SettingsPanel.WIFI
                    "bluetooth" -> SettingsPanel.BLUETOOTH
                    "internet" -> SettingsPanel.INTERNET
                    "sound" -> SettingsPanel.SOUND
                    "display" -> SettingsPanel.DISPLAY
                    "battery" -> SettingsPanel.BATTERY
                    else -> SettingsPanel.GENERAL
                }
                AgentAction.OpenSettingsPanel(panel)
            }
            RoutineStepType.SET_TIMER -> {
                val mins = v.toIntOrNull()?.coerceAtLeast(1) ?: 5
                AgentAction.SetTimer(mins * 60, "مؤقت روتين")
            }
            RoutineStepType.MEDIA_CONTROL -> {
                val cmd = when (v.lowercase()) {
                    "next" -> com.sada.agent.core.MediaCommand.NEXT
                    "previous", "prev" -> com.sada.agent.core.MediaCommand.PREVIOUS
                    else -> com.sada.agent.core.MediaCommand.PLAY_PAUSE
                }
                AgentAction.MediaControl(cmd)
            }
            RoutineStepType.DELAY_MS -> {
                val sec = v.toDoubleOrNull()?.coerceIn(0.1, 10.0) ?: 1.0
                AgentAction.Delay((sec * 1000).toLong())
            }
            RoutineStepType.SPEAK -> if (v.isNotEmpty()) AgentAction.Speak(v) else null
            RoutineStepType.CUSTOM_COMMAND -> OfflineCommandParser.parse(v, emptyList())
        }
    }

    private fun isTruthy(v: String): Boolean {
        val low = v.lowercase()
        return low in setOf("on", "true", "1", "yes", "enable", "تفعيل", "تشغيل", "نعم")
    }
}
