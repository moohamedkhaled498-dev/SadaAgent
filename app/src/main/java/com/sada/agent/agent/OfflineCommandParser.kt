package com.sada.agent.agent

import com.sada.agent.core.AgentAction
import com.sada.agent.core.ArabicTextUtils
import com.sada.agent.core.MediaCommand
import com.sada.agent.core.NavAction
import com.sada.agent.core.ScrollDirection
import com.sada.agent.core.SettingsPanel
import com.sada.agent.core.VolumeMode
import com.sada.agent.routine.Routine
import com.sada.agent.routine.RoutineMatcher

object OfflineCommandParser {
    private val openAppPrefixes = listOf(
        "افتحلي", "افتح لي", "افتح", "شغللي", "شغل", "خش على", "ادخل على", "open"
    )

    private val tapPrefixes = listOf(
        "اضغط على", "اضغط", "دوس على", "دوس", "اكبس على", "اختار", "click", "tap"
    )

    private val typePrefixes = listOf(
        "اكتبلي", "اكتب", "سجل", "type"
    )

    fun parse(rawCommand: String, routines: List<Routine> = emptyList()): AgentAction? {
        val norm = ArabicTextUtils.normalize(rawCommand)
        if (norm.isEmpty()) return null

        // 1. Custom/Built-in Routines always take priority
        val matchedRoutine = RoutineMatcher.match(rawCommand, routines)
        if (matchedRoutine != null) {
            return AgentAction.RunRoutine(matchedRoutine.id)
        }

        // 2. Flashlight
        if (ArabicTextUtils.containsAny(norm, "كشاف", "فلاش", "نور", "flashlight", "torch")) {
            return when {
                ArabicTextUtils.containsAny(norm, "اطفي", "اقفل", "طفي", "ايقاف", "off", "close", "stop") ->
                    AgentAction.SetFlashlight(false)
                ArabicTextUtils.containsAny(norm, "افتح", "شغل", "ولع", "نور", "on", "open", "start") ->
                    AgentAction.SetFlashlight(true)
                else -> AgentAction.SetFlashlight(true)
            }
        }

        // 3. Do Not Disturb
        if (ArabicTextUtils.containsAny(norm, "عدم الازعاج", "عدم ازعاج", "صامت", "dnd", "do not disturb")) {
            val disable = ArabicTextUtils.containsAny(norm, "اقفل", "اطفي", "الغي", "ايقاف", "فك", "شيل", "off", "disable")
            return AgentAction.SetDnd(!disable)
        }

        // 4. Brightness
        if (ArabicTextUtils.containsAny(norm, "سطوع", "اضاءه", "اضاءة", "نور الشاشه", "brightness")) {
            val pct = ArabicTextUtils.extractFirstInt(norm)
            return when {
                pct != null -> AgentAction.SetBrightness(pct.coerceIn(1, 100))
                ArabicTextUtils.containsAny(norm, "اعلى", "اخر", "اقصى", "max") -> AgentAction.SetBrightness(100)
                ArabicTextUtils.containsAny(norm, "وطي", "قلل", "خفض", "اقل", "منخفض", "low", "min") -> AgentAction.SetBrightness(20)
                ArabicTextUtils.containsAny(norm, "علي", "زود", "ارفع", "up") -> AgentAction.SetBrightness(80)
                else -> AgentAction.SetBrightness(50)
            }
        }

        // 5. Volume
        if (ArabicTextUtils.containsAny(norm, "صوت", "ميديا", "وسائط", "volume", "اكتم", "ميوت", "mute")) {
            val pct = ArabicTextUtils.extractFirstInt(norm)
            return when {
                ArabicTextUtils.containsAny(norm, "اكتم", "ميوت", "mute", "كتم", "صفر") ->
                    AgentAction.AdjustVolume(VolumeMode.MUTE)
                ArabicTextUtils.containsAny(norm, "اخر", "اقصى", "ماكس", "max") ->
                    AgentAction.AdjustVolume(VolumeMode.MAX)
                pct != null ->
                    AgentAction.AdjustVolume(VolumeMode.SET, pct.coerceIn(0, 100))
                ArabicTextUtils.containsAny(norm, "وطي", "قلل", "خفض", "down", "lower") ->
                    AgentAction.AdjustVolume(VolumeMode.DOWN)
                ArabicTextUtils.containsAny(norm, "علي", "زود", "ارفع", "up", "higher") ->
                    AgentAction.AdjustVolume(VolumeMode.UP)
                else -> AgentAction.AdjustVolume(VolumeMode.UP)
            }
        }

        // 6. Media control
        if (ArabicTextUtils.containsAny(norm, "اغنيه", "فيديو", "موسيقى", "تشغيل", "ايقاف مؤقت", "بوز", "اللي بعده", "اللي قبله", "next track", "pause", "resume")) {
            return when {
                ArabicTextUtils.containsAny(norm, "بعد", "التالي", "next") -> AgentAction.MediaControl(MediaCommand.NEXT)
                ArabicTextUtils.containsAny(norm, "قبل", "السابق", "previous", "prev") -> AgentAction.MediaControl(MediaCommand.PREVIOUS)
                else -> AgentAction.MediaControl(MediaCommand.PLAY_PAUSE)
            }
        }

        // 7. Vision / Screenshot inspection explicit command
        if (ArabicTextUtils.containsAny(norm, "شايف ايه", "ايه اللي في الشاشة", "حلل الشاشة", "بص علي الشاشة", "بص على الشاشة", "وصف الشاشة", "what do you see", "analyze screen")) {
            return AgentAction.TriggerVision(rawCommand)
        }

        // 8. Battery & Time info
        if (ArabicTextUtils.containsAny(norm, "بطاريه", "بطارية", "الشحن", "شحن كام", "battery")) {
            if (!ArabicTextUtils.containsAny(norm, "اعدادات", "افتح", "settings")) {
                return AgentAction.ReportBattery
            }
        }
        if (ArabicTextUtils.containsAny(norm, "الساعه كام", "الوقت كام", "كم الساعه", "what time")) {
            return AgentAction.ReportTime
        }

        // 9. Settings panels
        if (ArabicTextUtils.containsAny(norm, "واي فاي", "وايفاي", "wifi")) {
            return AgentAction.OpenSettingsPanel(SettingsPanel.WIFI)
        }
        if (ArabicTextUtils.containsAny(norm, "بلوتوث", "bluetooth")) {
            return AgentAction.OpenSettingsPanel(SettingsPanel.BLUETOOTH)
        }
        if (ArabicTextUtils.containsAny(norm, "الانترنت", "باقة", "داتا", "موبايل داتا", "internet")) {
            return AgentAction.OpenSettingsPanel(SettingsPanel.INTERNET)
        }
        if (ArabicTextUtils.containsAny(norm, "اعدادات البطاريه", "اعدادات البطارية")) {
            return AgentAction.OpenSettingsPanel(SettingsPanel.BATTERY)
        }
        if (ArabicTextUtils.containsAny(norm, "اعدادات الصوت")) {
            return AgentAction.OpenSettingsPanel(SettingsPanel.SOUND)
        }
        if (ArabicTextUtils.containsAny(norm, "اعدادات الشاشه", "اعدادات الشاشة")) {
            return AgentAction.OpenSettingsPanel(SettingsPanel.DISPLAY)
        }
        if (norm == "الاعدادات" || norm == "افتح الاعدادات" || norm == "settings") {
            return AgentAction.OpenSettingsPanel(SettingsPanel.GENERAL)
        }

        // 10. Timer
        if (ArabicTextUtils.containsAny(norm, "مؤقت", "تايمر", "timer")) {
            val num = ArabicTextUtils.extractFirstInt(norm) ?: 5
            val seconds = when {
                ArabicTextUtils.containsAny(norm, "ثانيه", "ثواني", "second") -> num
                ArabicTextUtils.containsAny(norm, "ساعه", "ساعات", "hour") -> num * 3600
                else -> num * 60
            }
            return AgentAction.SetTimer(seconds, "مؤقت صدى")
        }

        // 11. Alarm
        if (ArabicTextUtils.containsAny(norm, "منبه", "alarm")) {
            val numbers = Regex("\\d+").findAll(norm).mapNotNull { it.value.toIntOrNull() }.toList()
            var hour = numbers.getOrNull(0) ?: 7
            val minute = numbers.getOrNull(1) ?: 0
            if (ArabicTextUtils.containsAny(norm, "مساء", "بالليل", "بليل", "م", "pm") && hour in 1..11) {
                hour += 12
            } else if (ArabicTextUtils.containsAny(norm, "صباحا", "الصبح", "ص", "am") && hour == 12) {
                hour = 0
            }
            return AgentAction.SetAlarm(hour.coerceIn(0, 23), minute.coerceIn(0, 59), "منبه صدى")
        }

        // 12. Global Navigation
        if (ArabicTextUtils.containsAny(norm, "ارجع", "رجوع", "اللي فات", "back")) {
            return AgentAction.GlobalNav(NavAction.BACK)
        }
        if (ArabicTextUtils.containsAny(norm, "الرئيسيه", "الهوم", "اطلع بره", "home")) {
            return AgentAction.GlobalNav(NavAction.HOME)
        }
        if (ArabicTextUtils.containsAny(norm, "التطبيقات المفتوحه", "الاخيره", "recents")) {
            return AgentAction.GlobalNav(NavAction.RECENTS)
        }
        if (ArabicTextUtils.containsAny(norm, "الاشعارات", "افتح الاشعارات", "notifications")) {
            return AgentAction.GlobalNav(NavAction.NOTIFICATIONS)
        }
        if (ArabicTextUtils.containsAny(norm, "الاعدادات السريعه", "quick settings")) {
            return AgentAction.GlobalNav(NavAction.QUICK_SETTINGS)
        }

        // 13. Scrolling
        if (ArabicTextUtils.containsAny(norm, "انزل لتحت", "انزل", "اسكرول لتحت", "مرر لاسفل", "scroll down")) {
            return AgentAction.Scroll(ScrollDirection.DOWN)
        }
        if (ArabicTextUtils.containsAny(norm, "اطلع لفوق", "اسكرول لفوق", "مرر لاعلى", "scroll up")) {
            return AgentAction.Scroll(ScrollDirection.UP)
        }

        // 14. Read Screen
        if (ArabicTextUtils.containsAny(norm, "اقرا الشاشة", "اقرا الشاشه", "read screen")) {
            return AgentAction.ReadScreen
        }

        // 15. Phone dial/call
        if (ArabicTextUtils.containsAny(norm, "اتصل ب", "كلم ", "رن علي", "رن على", "call ")) {
            val numberMatch = Regex("[+\\d][\\d\\s-]{4,}").find(rawCommand.replace('٠', '0').replace('١', '1')
                .replace('٢', '2').replace('٣', '3').replace('٤', '4').replace('٥', '5')
                .replace('٦', '6').replace('٧', '7').replace('٨', '8').replace('٩', '9'))
            if (numberMatch != null) {
                return AgentAction.DialOrCall(numberMatch.value.replace(Regex("[\\s-]"), ""), directCall = false)
            }
        }

        // 16. Type text
        for (prefix in typePrefixes) {
            val pNorm = ArabicTextUtils.normalize(prefix)
            if (norm.startsWith("$pNorm ")) {
                val payload = rawCommand.trim().drop(prefix.length).trim()
                if (payload.isNotEmpty()) return AgentAction.TypeText(payload)
            }
        }

        // 17. Tap text directly
        for (prefix in tapPrefixes) {
            val pNorm = ArabicTextUtils.normalize(prefix)
            if (norm.startsWith("$pNorm ")) {
                val target = rawCommand.trim().drop(prefix.length).trim()
                if (target.isNotEmpty()) return AgentAction.TapText(target)
            }
        }

        // 18. Open app
        for (prefix in openAppPrefixes) {
            val pNorm = ArabicTextUtils.normalize(prefix)
            if (norm.startsWith("$pNorm ")) {
                val appName = norm.removePrefix(pNorm).trim()
                if (appName.isNotEmpty()) return AgentAction.OpenApp(appName)
            }
        }

        return null
    }
}
