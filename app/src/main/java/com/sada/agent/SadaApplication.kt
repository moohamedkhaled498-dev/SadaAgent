package com.sada.agent

import android.app.Application
import com.sada.agent.agent.ActionExecutor
import com.sada.agent.agent.AgentOrchestrator
import com.sada.agent.agent.GeminiClient
import com.sada.agent.core.LogStore
import com.sada.agent.core.SettingsStore
import com.sada.agent.routine.RoutineExecutor
import com.sada.agent.routine.RoutineStore
import com.sada.agent.service.SpeechController
import com.sada.agent.wake.VoskModelManager

class SadaApplication : Application() {
    lateinit var settingsStore: SettingsStore
        private set
    lateinit var logStore: LogStore
        private set
    lateinit var routineStore: RoutineStore
        private set
    lateinit var voskModelManager: VoskModelManager
        private set
    lateinit var speechController: SpeechController
        private set
    lateinit var actionExecutor: ActionExecutor
        private set
    lateinit var routineExecutor: RoutineExecutor
        private set
    lateinit var geminiClient: GeminiClient
        private set
    lateinit var orchestrator: AgentOrchestrator
        private set

    override fun onCreate() {
        super.onCreate()
        settingsStore = SettingsStore(this)
        logStore = LogStore()
        routineStore = RoutineStore(this)
        voskModelManager = VoskModelManager(this)
        speechController = SpeechController(this)
        actionExecutor = ActionExecutor(
            context = this,
            speechController = speechController,
            isTtsEnabled = { settingsStore.current.ttsEnabled }
        )
        routineExecutor = RoutineExecutor(actionExecutor)
        geminiClient = GeminiClient()
        orchestrator = AgentOrchestrator(
            settingsStore = settingsStore,
            routineStore = routineStore,
            logStore = logStore,
            actionExecutor = actionExecutor,
            routineExecutor = routineExecutor,
            geminiClient = geminiClient,
            speechController = speechController
        )
    }

    override fun onTerminate() {
        speechController.shutdown()
        super.onTerminate()
    }
}
