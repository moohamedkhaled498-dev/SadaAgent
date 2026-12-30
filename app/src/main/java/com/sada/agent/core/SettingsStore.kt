package com.sada.agent.core

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("sada_settings", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    val current: AppSettings
        get() = _settings.value

    private fun load(): AppSettings {
        val visionName = prefs.getString(KEY_VISION_MODE, VisionMode.AUTO.name)
        val wakeName = prefs.getString(KEY_WAKE_ENGINE, WakeEngineMode.VAD_GATED.name)
        return AppSettings(
            geminiApiKey = prefs.getString(KEY_GEMINI_KEY, "") ?: "",
            geminiModel = prefs.getString(KEY_GEMINI_MODEL, AppSettings.DEFAULT_GEMINI_MODEL)
                ?.takeIf { it.isNotBlank() } ?: AppSettings.DEFAULT_GEMINI_MODEL,
            visionMode = VisionMode.entries.find { it.name == visionName } ?: VisionMode.AUTO,
            visionMaxDimension = prefs.getInt(KEY_VISION_MAX_DIM, 1024).coerceIn(512, 1600),
            visionJpegQuality = prefs.getInt(KEY_VISION_QUALITY, 72).coerceIn(40, 95),
            wakeEngineMode = WakeEngineMode.entries.find { it.name == wakeName } ?: WakeEngineMode.VAD_GATED,
            wakeWordPhrases = prefs.getString(KEY_WAKE_PHRASES, "يا صدى, صدى, sada")
                ?: "يا صدى, صدى, sada",
            vadSensitivity = prefs.getInt(KEY_VAD_SENSITIVITY, 55).coerceIn(10, 95),
            ttsEnabled = prefs.getBoolean(KEY_TTS_ENABLED, true),
            autoStartWakeService = prefs.getBoolean(KEY_AUTO_START_WAKE, false),
            confirmSensitiveActions = prefs.getBoolean(KEY_CONFIRM_SENSITIVE, true)
        )
    }

    fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        prefs.edit()
            .putString(KEY_GEMINI_KEY, next.geminiApiKey.trim())
            .putString(KEY_GEMINI_MODEL, next.geminiModel.trim().ifBlank { AppSettings.DEFAULT_GEMINI_MODEL })
            .putString(KEY_VISION_MODE, next.visionMode.name)
            .putInt(KEY_VISION_MAX_DIM, next.visionMaxDimension)
            .putInt(KEY_VISION_QUALITY, next.visionJpegQuality)
            .putString(KEY_WAKE_ENGINE, next.wakeEngineMode.name)
            .putString(KEY_WAKE_PHRASES, next.wakeWordPhrases)
            .putInt(KEY_VAD_SENSITIVITY, next.vadSensitivity)
            .putBoolean(KEY_TTS_ENABLED, next.ttsEnabled)
            .putBoolean(KEY_AUTO_START_WAKE, next.autoStartWakeService)
            .putBoolean(KEY_CONFIRM_SENSITIVE, next.confirmSensitiveActions)
            .apply()
    }

    companion object {
        private const val KEY_GEMINI_KEY = "gemini_api_key"
        private const val KEY_GEMINI_MODEL = "gemini_model"
        private const val KEY_VISION_MODE = "vision_mode"
        private const val KEY_VISION_MAX_DIM = "vision_max_dim"
        private const val KEY_VISION_QUALITY = "vision_quality"
        private const val KEY_WAKE_ENGINE = "wake_engine"
        private const val KEY_WAKE_PHRASES = "wake_phrases"
        private const val KEY_VAD_SENSITIVITY = "vad_sensitivity"
        private const val KEY_TTS_ENABLED = "tts_enabled"
        private const val KEY_AUTO_START_WAKE = "auto_start_wake"
        private const val KEY_CONFIRM_SENSITIVE = "confirm_sensitive"
    }
}
