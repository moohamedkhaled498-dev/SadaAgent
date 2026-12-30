package com.sada.agent.agent

import com.sada.agent.core.AgentAction
import com.sada.agent.core.ExecutionResult
import com.sada.agent.core.LogSource
import com.sada.agent.core.LogStore
import com.sada.agent.core.SettingsStore
import com.sada.agent.core.VisionMode
import com.sada.agent.routine.Routine
import com.sada.agent.routine.RoutineExecutor
import com.sada.agent.routine.RoutineStore
import com.sada.agent.service.SadaAccessibilityService
import com.sada.agent.service.SpeechController

class AgentOrchestrator(
    private val settingsStore: SettingsStore,
    private val routineStore: RoutineStore,
    private val logStore: LogStore,
    private val actionExecutor: ActionExecutor,
    private val routineExecutor: RoutineExecutor,
    private val geminiClient: GeminiClient,
    private val speechController: SpeechController
) {
    suspend fun handleCommand(rawCommand: String): ExecutionResult {
        val command = rawCommand.trim()
        if (command.isEmpty()) return ExecutionResult(false, "اكتب أو قل أمراً أولاً.")

        val settings = settingsStore.current
        val offlineAction = OfflineCommandParser.parse(command, routineStore.routines.value)

        // 1. Matched Routine
        if (offlineAction is AgentAction.RunRoutine) {
            val routine = routineStore.findById(offlineAction.routineId)
            if (routine != null) {
                return runRoutine(routine)
            }
        }

        // 2. Explicit Vision trigger goes straight to Gemini Vision
        if (offlineAction is AgentAction.TriggerVision) {
            return runWithGemini(command, forceVision = true)
        }

        // 3. Offline instant command
        if (offlineAction != null) {
            val result = actionExecutor.execute(offlineAction)
            logStore.add(
                source = LogSource.OFFLINE,
                title = command,
                detail = result.message,
                success = result.success
            )
            if (settings.ttsEnabled && offlineAction !is AgentAction.Speak && offlineAction !is AgentAction.ReadScreen &&
                offlineAction !is AgentAction.ReportBattery && offlineAction !is AgentAction.ReportTime
            ) {
                speechController.speak(result.message)
            }
            return result
        }

        // 4. Online Gemini (with automatic Vision fallback when icons lack text)
        return runWithGemini(command, forceVision = false)
    }

    suspend fun runRoutine(routine: Routine): ExecutionResult {
        val result = routineExecutor.run(routine)
        logStore.add(
            source = LogSource.ROUTINE,
            title = "${routine.iconEmoji} ${routine.name}",
            detail = result.message,
            success = result.success
        )
        return result
    }

    suspend fun runVisionInspection(prompt: String = "صف لي الشاشة باختصار وحدد أهم الأزرار الظاهرة."): ExecutionResult {
        return runWithGemini(prompt, forceVision = true)
    }

    private suspend fun runWithGemini(command: String, forceVision: Boolean): ExecutionResult {
        val settings = settingsStore.current
        if (settings.geminiApiKey.isBlank()) {
            val msg = if (forceVision) {
                "ميزة رؤية الشاشة (Vision) تحتاج Gemini API Key من تبويب الإعدادات."
            } else {
                "لم أفهم الأمر أوفلاين. جرّب أمراً مدعوماً أو أضف Gemini API Key في الإعدادات للذكاء الأونلاين."
            }
            logStore.add(LogSource.SYSTEM, command, msg, success = false)
            return ExecutionResult(false, msg)
        }

        val svc = SadaAccessibilityService.instance
        val (pkg, elements) = svc?.collectUiElements() ?: Pair("unknown", emptyList())
        val compactTree = if (elements.isEmpty()) {
            "No accessibility tree available."
        } else {
            ScreenTreeFormatter.formatCompact(pkg, elements)
        }

        val shouldCapture = when {
            forceVision && settings.visionMode != VisionMode.OFF -> true
            forceVision -> true // Explicit manual Vision request always attempts capture
            else -> ScreenTreeFormatter.shouldUseVision(command, elements, settings.visionMode)
        }

        val screenshotBase64 = if (shouldCapture && svc != null) {
            svc.captureScreenshotBase64(
                maxDimension = settings.visionMaxDimension,
                jpegQuality = settings.visionJpegQuality
            )
        } else null

        val planResult = geminiClient.planAction(
            userCommand = command,
            screenSummary = compactTree,
            screenshotJpegBase64 = screenshotBase64,
            settings = settings
        )

        val plan = planResult.getOrElse { err ->
            val msg = err.message ?: "تعذر الاتصال بـ Gemini"
            logStore.add(
                source = if (shouldCapture) LogSource.GEMINI_VISION else LogSource.GEMINI,
                title = command,
                detail = msg,
                success = false,
                usedVision = screenshotBase64 != null
            )
            return ExecutionResult(false, msg, usedVision = screenshotBase64 != null)
        }

        val results = mutableListOf<ExecutionResult>()
        for (action in plan.actions) {
            if (action is AgentAction.Speak) {
                if (settings.ttsEnabled) speechController.speak(action.message)
                results.add(ExecutionResult(true, action.message, usedVision = plan.usedVision))
            } else {
                results.add(actionExecutor.execute(action))
            }
        }

        val allOk = results.all { it.success }
        val finalMsg = plan.replyMessage.ifBlank {
            results.joinToString(" • ") { it.message }.ifBlank { "تم التنفيذ" }
        }
        logStore.add(
            source = if (plan.usedVision) LogSource.GEMINI_VISION else LogSource.GEMINI,
            title = command,
            detail = finalMsg,
            success = allOk,
            usedVision = plan.usedVision
        )
        return ExecutionResult(allOk, finalMsg, usedVision = plan.usedVision)
    }
}
