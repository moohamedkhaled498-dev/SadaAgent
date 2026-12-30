package com.sada.agent.agent

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.provider.AlarmClock
import android.provider.Settings
import android.view.KeyEvent
import com.sada.agent.core.AgentAction
import com.sada.agent.core.ArabicTextUtils
import com.sada.agent.core.ExecutionResult
import com.sada.agent.core.MediaCommand
import com.sada.agent.core.SettingsPanel
import com.sada.agent.core.VolumeMode
import com.sada.agent.service.SadaAccessibilityService
import com.sada.agent.service.SpeechController
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ActionExecutor(
    private val context: Context,
    private val speechController: SpeechController,
    private val isTtsEnabled: () -> Boolean
) {
    private val appAliases = mapOf(
        "واتس" to "whatsapp",
        "واتساب" to "whatsapp",
        "فيس" to "facebook",
        "فيسبوك" to "facebook",
        "انستا" to "instagram",
        "انستجرام" to "instagram",
        "يوتيوب" to "youtube",
        "خرائط" to "maps",
        "خريطه" to "maps",
        "جوجل ماب" to "maps",
        "جوجل" to "google",
        "كروم" to "chrome",
        "كاميرا" to "camera",
        "تليجرام" to "telegram",
        "تيليجرام" to "telegram",
        "تيك توك" to "tiktok",
        "سبوتيفاي" to "spotify",
        "مكالمات" to "phone",
        "تليفون" to "phone",
        "رسائل" to "messages",
        "اله حاسبه" to "calculator",
        "حاسبه" to "calculator",
        "ساعه" to "clock",
        "تقويم" to "calendar",
        "صور" to "photos"
    )

    suspend fun execute(action: AgentAction): ExecutionResult {
        return try {
            when (action) {
                is AgentAction.OpenApp -> openApp(action.appQuery)
                is AgentAction.SetFlashlight -> setFlashlight(action.enabled)
                is AgentAction.AdjustVolume -> adjustVolume(action.mode, action.percent)
                is AgentAction.SetBrightness -> setBrightness(action.percent)
                is AgentAction.SetDnd -> setDnd(action.enabled)
                is AgentAction.OpenSettingsPanel -> openSettingsPanel(action.panel)
                is AgentAction.SetAlarm -> setAlarm(action.hour, action.minute, action.label)
                is AgentAction.SetTimer -> setTimer(action.seconds, action.label)
                is AgentAction.DialOrCall -> dialOrCall(action.target, action.directCall)
                is AgentAction.GlobalNav -> {
                    val svc = SadaAccessibilityService.instance
                        ?: return ExecutionResult(false, "فعّل خدمة إمكانية الوصول (Accessibility) أولاً.")
                    val ok = svc.performNav(action.nav)
                    ExecutionResult(ok, if (ok) "تم تنفيذ التنقل" else "تعذر تنفيذ التنقل")
                }
                is AgentAction.Scroll -> {
                    val svc = SadaAccessibilityService.instance
                        ?: return ExecutionResult(false, "فعّل خدمة إمكانية الوصول (Accessibility) أولاً.")
                    val ok = svc.performScroll(action.direction)
                    ExecutionResult(ok, if (ok) "تم التمرير" else "تعذر التمرير")
                }
                is AgentAction.TapText -> {
                    val svc = SadaAccessibilityService.instance
                        ?: return ExecutionResult(false, "فعّل خدمة إمكانية الوصول (Accessibility) أولاً.")
                    val ok = svc.tapByText(action.text)
                    ExecutionResult(ok, if (ok) "تم الضغط على: ${action.text}" else "لم أجد عنصر باسم: ${action.text}")
                }
                is AgentAction.TapNormalized -> {
                    val svc = SadaAccessibilityService.instance
                        ?: return ExecutionResult(false, "فعّل خدمة إمكانية الوصول (Accessibility) أولاً.")
                    val ok = svc.tapNormalized(action.xNorm, action.yNorm)
                    val label = action.description.ifBlank { "(${action.xNorm}, ${action.yNorm})" }
                    ExecutionResult(ok, if (ok) "تم الضغط البصري على: $label" else "تعذر تنفيذ النقر البصري", usedVision = true)
                }
                is AgentAction.TypeText -> {
                    val svc = SadaAccessibilityService.instance
                        ?: return ExecutionResult(false, "فعّل خدمة إمكانية الوصول (Accessibility) أولاً.")
                    val ok = svc.typeInFocusedField(action.text)
                    ExecutionResult(ok, if (ok) "تمت الكتابة" else "افتح حقل كتابة أولاً")
                }
                is AgentAction.MediaControl -> mediaControl(action.command)
                is AgentAction.Delay -> {
                    delay(action.millis.coerceIn(50L, 10_000L))
                    ExecutionResult(true, "تم الانتظار ${action.millis / 1000.0} ث")
                }
                is AgentAction.Speak -> {
                    if (isTtsEnabled()) speechController.speak(action.message)
                    ExecutionResult(true, action.message)
                }
                AgentAction.ReadScreen -> readScreen()
                AgentAction.ReportBattery -> reportBattery()
                AgentAction.ReportTime -> reportTime()
                AgentAction.TakeScreenshotInfo -> ExecutionResult(true, "تم التقاط الشاشة للتحليل", usedVision = true)
                is AgentAction.TriggerVision -> ExecutionResult(false, "يُعالج عبر Gemini Vision")
                is AgentAction.RunRoutine -> ExecutionResult(false, "يُعالج عبر مشغّل الروتين")
            }
        } catch (e: Exception) {
            ExecutionResult(false, "خطأ أثناء التنفيذ: ${e.message ?: "غير معروف"}")
        }
    }

    private fun openApp(rawQuery: String): ExecutionResult {
        val norm = ArabicTextUtils.normalize(rawQuery)
        val expanded = appAliases.entries.firstOrNull { norm.contains(ArabicTextUtils.normalize(it.key)) }?.value ?: norm

        val pm = context.packageManager
        val launchIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(launchIntent, PackageManager.MATCH_DEFAULT_ONLY)

        val match = apps.firstOrNull { info ->
            val label = ArabicTextUtils.normalize(info.loadLabel(pm).toString())
            val pkg = info.activityInfo.packageName.lowercase()
            label == norm || label.contains(norm) || label.contains(expanded) || pkg.contains(expanded)
        } ?: return ExecutionResult(false, "لم أجد تطبيق باسم: $rawQuery")

        val intent = pm.getLaunchIntentForPackage(match.activityInfo.packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ?: return ExecutionResult(false, "تعذر فتح: $rawQuery")

        context.startActivity(intent)
        return ExecutionResult(true, "تم فتح ${match.loadLabel(pm)}")
    }

    private fun setFlashlight(enabled: Boolean): ExecutionResult {
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
            val chars = cameraManager.getCameraCharacteristics(id)
            chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return ExecutionResult(false, "الجهاز لا يحتوي على فلاش")

        cameraManager.setTorchMode(cameraId, enabled)
        return ExecutionResult(true, if (enabled) "تم تشغيل الكشاف" else "تم إغلاق الكشاف")
    }

    private fun adjustVolume(mode: VolumeMode, percent: Int?): ExecutionResult {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        when (mode) {
            VolumeMode.UP -> audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
            VolumeMode.DOWN -> audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
            VolumeMode.MUTE -> audio.setStreamVolume(AudioManager.STREAM_MUSIC, 0, AudioManager.FLAG_SHOW_UI)
            VolumeMode.MAX -> audio.setStreamVolume(AudioManager.STREAM_MUSIC, max, AudioManager.FLAG_SHOW_UI)
            VolumeMode.SET -> {
                val target = ((percent ?: 50).coerceIn(0, 100) / 100.0 * max).toInt()
                audio.setStreamVolume(AudioManager.STREAM_MUSIC, target, AudioManager.FLAG_SHOW_UI)
            }
        }
        val msg = when (mode) {
            VolumeMode.UP -> "تم رفع الصوت"
            VolumeMode.DOWN -> "تم خفض الصوت"
            VolumeMode.MUTE -> "تم كتم صوت الوسائط"
            VolumeMode.MAX -> "تم ضبط الصوت على الحد الأقصى"
            VolumeMode.SET -> "تم ضبط الصوت على ${percent ?: 50}%"
        }
        return ExecutionResult(true, msg)
    }

    private fun setBrightness(percent: Int): ExecutionResult {
        val clamped = percent.coerceIn(1, 100)
        if (!Settings.System.canWrite(context)) {
            val intent = Intent(
                Settings.ACTION_MANAGE_WRITE_SETTINGS,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            return ExecutionResult(false, "فعّل صلاحية تعديل إعدادات النظام لضبط السطوع")
        }
        val value = (clamped / 100.0 * 255).toInt().coerceIn(5, 255)
        Settings.System.putInt(
            context.contentResolver,
            Settings.System.SCREEN_BRIGHTNESS_MODE,
            Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
        )
        Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, value)
        return ExecutionResult(true, "تم ضبط السطوع على $clamped%")
    }

    private fun setDnd(enabled: Boolean): ExecutionResult {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!nm.isNotificationPolicyAccessGranted) {
            val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            return ExecutionResult(false, "فعّل صلاحية الوصول لعدم الإزعاج (DND) أولاً")
        }
        val filter = if (enabled) NotificationManager.INTERRUPTION_FILTER_PRIORITY
        else NotificationManager.INTERRUPTION_FILTER_ALL
        nm.setInterruptionFilter(filter)
        return ExecutionResult(true, if (enabled) "تم تفعيل وضع عدم الإزعاج" else "تم إيقاف وضع عدم الإزعاج")
    }

    private fun openSettingsPanel(panel: SettingsPanel): ExecutionResult {
        val action = when (panel) {
            SettingsPanel.WIFI -> Settings.ACTION_WIFI_SETTINGS
            SettingsPanel.BLUETOOTH -> Settings.ACTION_BLUETOOTH_SETTINGS
            SettingsPanel.INTERNET -> if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                Settings.Panel.ACTION_INTERNET_CONNECTIVITY
            } else Settings.ACTION_WIRELESS_SETTINGS
            SettingsPanel.SOUND -> Settings.ACTION_SOUND_SETTINGS
            SettingsPanel.DISPLAY -> Settings.ACTION_DISPLAY_SETTINGS
            SettingsPanel.BATTERY -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            SettingsPanel.GENERAL -> Settings.ACTION_SETTINGS
        }
        context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return ExecutionResult(true, "تم فتح الإعدادات المطلوبة")
    }

    private fun setAlarm(hour: Int, minute: Int, label: String): ExecutionResult {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "منبه صدى" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return ExecutionResult(true, String.format(Locale.US, "تم ضبط المنبه الساعة %02d:%02d", hour, minute))
    }

    private fun setTimer(seconds: Int, label: String): ExecutionResult {
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "مؤقت صدى" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        val mins = seconds / 60
        val desc = if (mins >= 1 && seconds % 60 == 0) "$mins دقيقة" else "$seconds ثانية"
        return ExecutionResult(true, "تم ضبط مؤقت لمدة $desc")
    }

    private fun dialOrCall(target: String, directCall: Boolean): ExecutionResult {
        val action = if (directCall) Intent.ACTION_CALL else Intent.ACTION_DIAL
        val intent = Intent(action, Uri.parse("tel:$target")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return ExecutionResult(true, "تم فتح الاتصال بالرقم $target")
    }

    private fun mediaControl(cmd: MediaCommand): ExecutionResult {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val keyCode = when (cmd) {
            MediaCommand.PLAY_PAUSE -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
            MediaCommand.NEXT -> KeyEvent.KEYCODE_MEDIA_NEXT
            MediaCommand.PREVIOUS -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
        }
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        return ExecutionResult(true, "تم إرسال أمر الوسائط")
    }

    private fun readScreen(): ExecutionResult {
        val svc = SadaAccessibilityService.instance
            ?: return ExecutionResult(false, "فعّل خدمة إمكانية الوصول لقراءة الشاشة.")
        val summary = svc.readVisibleTextSummary()
        if (summary.isBlank()) {
            return ExecutionResult(true, "لا يوجد نص واضح على الشاشة — جرّب أمر (شايف إيه؟) مع Gemini Vision")
        }
        if (isTtsEnabled()) speechController.speak(summary)
        return ExecutionResult(true, summary)
    }

    private fun reportBattery(): ExecutionResult {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val pct = if (level >= 0 && scale > 0) (level * 100 / scale) else -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val msg = if (pct >= 0) {
            "البطارية $pct% ${if (charging) "وجاري الشحن" else ""}".trim()
        } else "تعذر قراءة نسبة البطارية"
        if (isTtsEnabled()) speechController.speak(msg)
        return ExecutionResult(true, msg)
    }

    private fun reportTime(): ExecutionResult {
        val fmt = SimpleDateFormat("hh:mm a", Locale("ar", "EG"))
        val msg = "الساعة الآن ${fmt.format(Date())}"
        if (isTtsEnabled()) speechController.speak(msg)
        return ExecutionResult(true, msg)
    }
}
