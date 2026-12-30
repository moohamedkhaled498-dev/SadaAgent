package com.sada.agent.core

enum class VisionMode(val titleAr: String, val subtitleAr: String) {
    AUTO("تلقائي (ذكاء)", "يرسل لقطة شاشة لـ Gemini فقط عند وجود أيقونات بلا نص أو سؤال بصري"),
    ALWAYS("دائماً", "يرسل لقطة شاشة مع كل أمر أونلاين لتحليل أدق"),
    OFF("إيقاف", "يعتمد على شجرة عناصر الشاشة النصية فقط")
}

enum class WakeEngineMode(val titleAr: String, val subtitleAr: String) {
    VAD_GATED("خفيف (VAD + بوابة صوتية)", "الأفضل للبطارية بدون تحميل موديل: ينام في الهدوء ويفعل التعرف عند سماع كلام فقط"),
    VOSK_OFFLINE("Vosk أوفلاين (أخف محرك)", "يتعرف على جملة التنبيه محلياً 100% بدون إنترنت بعد تحميل الموديل العربي"),
    CLASSIC_LOOP("حلقة SpeechRecognizer", "وضع التوافق التقليدي للأجهزة التي يتعارض فيها AudioRecord")
}

enum class LogSource(val labelAr: String) {
    OFFLINE("أوفلاين"),
    ROUTINE("روتين"),
    GEMINI("Gemini"),
    GEMINI_VISION("Gemini Vision"),
    WAKE("نداء صوتي"),
    SYSTEM("النظام")
}

data class LogEntry(
    val id: Long = System.nanoTime(),
    val timestampMs: Long = System.currentTimeMillis(),
    val source: LogSource,
    val title: String,
    val detail: String = "",
    val success: Boolean = true,
    val usedVision: Boolean = false
)

data class AppSettings(
    val geminiApiKey: String = "",
    val geminiModel: String = DEFAULT_GEMINI_MODEL,
    val visionMode: VisionMode = VisionMode.AUTO,
    val visionMaxDimension: Int = 1024,
    val visionJpegQuality: Int = 72,
    val wakeEngineMode: WakeEngineMode = WakeEngineMode.VAD_GATED,
    val wakeWordPhrases: String = "يا صدى, صدى, sada",
    val vadSensitivity: Int = 55, // 0..100
    val ttsEnabled: Boolean = true,
    val autoStartWakeService: Boolean = false,
    val confirmSensitiveActions: Boolean = true
) {
    companion object {
        const val DEFAULT_GEMINI_MODEL = "gemini-2.5-flash"
        const val DEFAULT_VOSK_MODEL_URL =
            "https://alphacephei.com/vosk/models/vosk-model-small-ar-0.22.zip"
    }

    fun parsedWakePhrases(): List<String> =
        wakeWordPhrases.split(',', '،', '\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .ifEmpty { listOf("يا صدى", "صدى", "sada") }
}

sealed class AgentAction {
    data class OpenApp(val appQuery: String) : AgentAction()
    data class SetFlashlight(val enabled: Boolean) : AgentAction()
    data class AdjustVolume(val mode: VolumeMode, val percent: Int? = null) : AgentAction()
    data class SetBrightness(val percent: Int) : AgentAction()
    data class SetDnd(val enabled: Boolean) : AgentAction()
    data class OpenSettingsPanel(val panel: SettingsPanel) : AgentAction()
    data class SetAlarm(val hour: Int, val minute: Int, val label: String = "") : AgentAction()
    data class SetTimer(val seconds: Int, val label: String = "") : AgentAction()
    data class DialOrCall(val target: String, val directCall: Boolean = false) : AgentAction()
    data class GlobalNav(val nav: NavAction) : AgentAction()
    data class Scroll(val direction: ScrollDirection) : AgentAction()
    data class TapText(val text: String) : AgentAction()
    data class TapNormalized(val xNorm: Int, val yNorm: Int, val description: String = "") : AgentAction()
    data class TypeText(val text: String) : AgentAction()
    data class MediaControl(val command: MediaCommand) : AgentAction()
    data class Delay(val millis: Long) : AgentAction()
    data class Speak(val message: String) : AgentAction()
    data object ReadScreen : AgentAction()
    data object ReportBattery : AgentAction()
    data object ReportTime : AgentAction()
    data object TakeScreenshotInfo : AgentAction()
    data class TriggerVision(val instruction: String) : AgentAction()
    data class RunRoutine(val routineId: String) : AgentAction()
}

enum class VolumeMode { UP, DOWN, MUTE, MAX, SET }
enum class SettingsPanel { WIFI, BLUETOOTH, INTERNET, SOUND, DISPLAY, BATTERY, GENERAL }
enum class NavAction { BACK, HOME, RECENTS, NOTIFICATIONS, QUICK_SETTINGS, LOCK_SCREEN }
enum class ScrollDirection { UP, DOWN, LEFT, RIGHT }
enum class MediaCommand { PLAY_PAUSE, NEXT, PREVIOUS }

data class ActionPlan(
    val actions: List<AgentAction>,
    val replyMessage: String = "",
    val usedVision: Boolean = false
)

data class ExecutionResult(
    val success: Boolean,
    val message: String,
    val usedVision: Boolean = false
)
