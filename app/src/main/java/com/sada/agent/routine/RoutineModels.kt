package com.sada.agent.routine

enum class RoutineStepType(val labelAr: String, val hintAr: String) {
    SET_BRIGHTNESS("ضبط السطوع (%)", "رقم من 1 إلى 100 مثل: 15"),
    SET_VOLUME("ضبط صوت الوسائط (%)", "رقم من 0 إلى 100 مثل: 80"),
    SET_DND("وضع عدم الإزعاج", "on للتفعيل أو off للإيقاف"),
    SET_FLASHLIGHT("الكشاف", "on للتشغيل أو off للإيقاف"),
    OPEN_APP("فتح تطبيق", "مثال: الخرائط، واتساب، يوتيوب"),
    OPEN_PANEL("فتح لوحة إعدادات", "wifi, bluetooth, battery, sound, display"),
    SET_TIMER("ضبط مؤقت (دقائق)", "مثال: 25"),
    MEDIA_CONTROL("تحكم بالوسائط", "play_pause, next, previous"),
    DELAY_MS("انتظار (ثوانٍ)", "مثال: 1"),
    SPEAK("نطق رسالة صوتية", "مثال: تصبح على خير"),
    CUSTOM_COMMAND("أمر مخصص", "مثال: وطي الصوت أو افتح يوتيوب")
}

data class RoutineStep(
    val type: RoutineStepType,
    val value: String = ""
)

data class Routine(
    val id: String,
    val name: String,
    val iconEmoji: String = "⚡",
    val description: String = "",
    val triggerPhrases: List<String>,
    val steps: List<RoutineStep>,
    val enabled: Boolean = true,
    val isBuiltIn: Boolean = false
)
