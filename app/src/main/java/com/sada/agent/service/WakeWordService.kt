package com.sada.agent.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.sada.agent.MainActivity
import com.sada.agent.R
import com.sada.agent.SadaApplication
import com.sada.agent.core.LogSource
import com.sada.agent.core.WakeEngineMode
import com.sada.agent.wake.VadDetector
import com.sada.agent.wake.WakeWordMatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import java.util.Locale

data class WakeServiceStats(
    val running: Boolean = false,
    val activeEngineLabel: String = "متوقف",
    val statusText: String = "الخدمة متوقفة",
    val wakeTriggers: Int = 0,
    val quietFramesSkipped: Long = 0L,
    val totalFramesChecked: Long = 0L,
    val lastHeard: String = ""
) {
    val savedPercent: Int
        get() = if (totalFramesChecked <= 0) 0 else ((quietFramesSkipped * 100L) / totalFramesChecked).toInt().coerceIn(0, 99)
}

class WakeWordService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var workerJob: Job? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var voskModel: Model? = null
    private var awaitingCommandAfterWake = false
    private val vadDetector = VadDetector()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopEverything()
            stopSelf()
            return START_NOT_STICKY
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            _stats.value = WakeServiceStats(
                running = false,
                activeEngineLabel = "صلاحية مفقودة",
                statusText = "فعّل صلاحية الميكروفون أولاً"
            )
            stopSelf()
            return START_NOT_STICKY
        }

        try {
            val notification = buildNotification("جاري تشغيل الاستماع الخفيف...")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (e: Exception) {
            _stats.value = WakeServiceStats(
                running = false,
                activeEngineLabel = "تعذر التشغيل",
                statusText = e.message ?: "تعذر بدء خدمة الخلفية"
            )
            stopSelf()
            return START_NOT_STICKY
        }
        startActiveEngine()
        return START_STICKY
    }

    override fun onDestroy() {
        stopEverything()
        scope.cancel()
        super.onDestroy()
    }

    private fun startActiveEngine() {
        stopWorkerOnly()
        val app = application as SadaApplication
        val settings = app.settingsStore.current
        vadDetector.updateSensitivity(settings.vadSensitivity)

        when (settings.wakeEngineMode) {
            WakeEngineMode.VOSK_OFFLINE -> {
                val modelDir = app.voskModelManager.getReadyModelDir()
                if (modelDir != null) {
                    _stats.value = _stats.value.copy(
                        running = true,
                        activeEngineLabel = "Vosk أوفلاين",
                        statusText = "استماع محلي خفيف (${settings.parsedWakePhrases().first()})"
                    )
                    updateNotification("Vosk أوفلاين نشط")
                    workerJob = scope.launch { runVoskLoop(modelDir.absolutePath) }
                } else {
                    // Graceful automatic fallback to low-power VAD_GATED mode
                    app.logStore.add(
                        LogSource.WAKE,
                        "موديل Vosk غير محمّل",
                        "تم التحويل تلقائياً إلى وضع VAD الخفيف حتى تقوم بتحميل الموديل من الإعدادات."
                    )
                    startVadGatedMode("VAD خفيف (بديل مؤقت لـ Vosk)")
                }
            }
            WakeEngineMode.VAD_GATED -> startVadGatedMode("VAD خفيف")
            WakeEngineMode.CLASSIC_LOOP -> {
                _stats.value = _stats.value.copy(
                    running = true,
                    activeEngineLabel = "SpeechRecognizer",
                    statusText = "استماع متواصل (وضع التوافق)"
                )
                updateNotification("الاستماع المتواصل نشط")
                mainHandler.post { startSpeechRecognizerOnce(expectCommandDirectly = false, continueLoop = true) }
            }
        }
    }

    private fun startVadGatedMode(label: String) {
        val app = application as SadaApplication
        val firstPhrase = app.settingsStore.current.parsedWakePhrases().first()
        _stats.value = _stats.value.copy(
            running = true,
            activeEngineLabel = label,
            statusText = "هادئ (توفير بطارية) — قل \"$firstPhrase\""
        )
        updateNotification("$label نشط")
        workerJob = scope.launch { runVadLoop() }
    }

    private suspend fun runVadLoop() {
        val sampleRate = 16000
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(3200)
        val frameSize = 1600 // 100ms chunks
        val buffer = ShortArray(frameSize)

        var recorder: AudioRecord? = null
        try {
            recorder = try {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf
                )
            } catch (_: SecurityException) {
                return
            }

            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                _stats.value = _stats.value.copy(statusText = "تعذر تشغيل الميكروفون (AudioRecord)")
                return
            }

            recorder.startRecording()
            vadDetector.reset()

            while (scope.isActive) {
                if (awaitingCommandAfterWake) {
                    delay(180)
                    continue
                }
                val read = recorder.read(buffer, 0, frameSize)
                if (read > 0) {
                    val settings = (application as SadaApplication).settingsStore.current
                    vadDetector.updateSensitivity(settings.vadSensitivity)
                    val speechDetected = vadDetector.processFrame(buffer, read)
                    val cur = _stats.value
                    val total = cur.totalFramesChecked + 1
                    val skipped = if (speechDetected) cur.quietFramesSkipped else cur.quietFramesSkipped + 1
                    _stats.value = cur.copy(
                        totalFramesChecked = total,
                        quietFramesSkipped = skipped
                    )

                    if (speechDetected) {
                        // Pause AudioRecord briefly while SpeechRecognizer verifies wake phrase
                        try {
                            recorder.stop()
                        } catch (_: Exception) {
                        }
                        awaitingCommandAfterWake = true
                        _stats.value = _stats.value.copy(statusText = "تم رصد صوت — جاري التحقق من جملة التنبيه...")
                        mainHandler.post {
                            startSpeechRecognizerOnce(expectCommandDirectly = false, continueLoop = false)
                        }
                        // Wait until SpeechRecognizer callback resets awaitingCommandAfterWake
                        var waitMs = 0
                        while (awaitingCommandAfterWake && scope.isActive && waitMs < 9000) {
                            delay(200)
                            waitMs += 200
                        }
                        awaitingCommandAfterWake = false
                        if (scope.isActive) {
                            try {
                                recorder.startRecording()
                            } catch (_: Exception) {
                            }
                            _stats.value = _stats.value.copy(statusText = "هادئ (توفير بطارية) — بانتظار النداء")
                        }
                    }
                } else {
                    delay(60)
                }
            }
        } finally {
            try {
                recorder?.stop()
                recorder?.release()
            } catch (_: Exception) {
            }
        }
    }

    private suspend fun runVoskLoop(modelPath: String) {
        val sampleRate = 16000
        val app = application as SadaApplication
        val phrases = app.settingsStore.current.parsedWakePhrases()
        val grammar = JSONArray().apply {
            phrases.forEach { put(it.lowercase()) }
            put("[unk]")
        }.toString()

        var recorder: AudioRecord? = null
        var recognizer: Recognizer? = null
        try {
            voskModel = Model(modelPath)
            recognizer = Recognizer(voskModel, sampleRate.toFloat(), grammar)

            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)
            val buffer = ShortArray(1600)

            recorder = try {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf
                )
            } catch (_: SecurityException) {
                return
            }

            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                _stats.value = _stats.value.copy(statusText = "تعذر تشغيل الميكروفون لـ Vosk")
                return
            }

            recorder.startRecording()
            vadDetector.reset()

            while (scope.isActive) {
                if (awaitingCommandAfterWake) {
                    delay(180)
                    continue
                }
                val read = recorder.read(buffer, 0, buffer.size)
                if (read > 0) {
                    val rms = vadDetector.computeRms(buffer, read)
                    val cur = _stats.value
                    val total = cur.totalFramesChecked + 1
                    // Gate quiet silence even inside Vosk to save extra CPU cycles!
                    if (rms < 160.0) {
                        _stats.value = cur.copy(
                            totalFramesChecked = total,
                            quietFramesSkipped = cur.quietFramesSkipped + 1
                        )
                        continue
                    }
                    _stats.value = cur.copy(totalFramesChecked = total)

                    val isFinal = recognizer.acceptWaveForm(buffer, read)
                    val jsonStr = if (isFinal) recognizer.result else recognizer.partialResult
                    val text = extractVoskText(jsonStr)
                    if (text.isNotBlank()) {
                        val match = WakeWordMatcher.matchAndStrip(text, app.settingsStore.current.parsedWakePhrases())
                        if (match != null) {
                            recognizer.reset()
                            onWakeTriggered(match.inlineCommand, recorder)
                        }
                    }
                } else {
                    delay(50)
                }
            }
        } catch (e: Exception) {
            app.logStore.add(
                LogSource.WAKE,
                "خطأ في محرك Vosk",
                e.message ?: "تعذر تحميل الموديل، تم العودة لوضع VAD.",
                success = false
            )
            startVadGatedMode("VAD خفيف")
        } finally {
            try {
                recorder?.stop()
                recorder?.release()
            } catch (_: Exception) {
            }
            recognizer?.close()
            voskModel?.close()
            voskModel = null
        }
    }

    private suspend fun onWakeTriggered(inlineCommand: String, activeRecorder: AudioRecord?) {
        val app = application as SadaApplication
        _stats.value = _stats.value.copy(
            wakeTriggers = _stats.value.wakeTriggers + 1,
            statusText = "تم سماع النداء! جاري الاستماع للأمر..."
        )
        app.logStore.add(LogSource.WAKE, "تم تفعيل صدى بالنداء الصوتي", inlineCommand.ifBlank { "بانتظار الأمر..." })

        if (inlineCommand.isNotBlank()) {
            app.orchestrator.handleCommand(inlineCommand)
            return
        }

        try {
            activeRecorder?.stop()
        } catch (_: Exception) {
        }
        awaitingCommandAfterWake = true
        if (app.settingsStore.current.ttsEnabled) {
            app.speechController.speak("أيوة، معاك")
            delay(500)
        }
        mainHandler.post {
            startSpeechRecognizerOnce(expectCommandDirectly = true, continueLoop = false)
        }
        var waitMs = 0
        while (awaitingCommandAfterWake && scope.isActive && waitMs < 9000) {
            delay(200)
            waitMs += 200
        }
        awaitingCommandAfterWake = false
        try {
            activeRecorder?.startRecording()
        } catch (_: Exception) {
        }
    }

    private fun startSpeechRecognizerOnce(expectCommandDirectly: Boolean, continueLoop: Boolean) {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            awaitingCommandAfterWake = false
            _stats.value = _stats.value.copy(statusText = "خدمة التعرف الصوتي غير متوفرة على الجهاز")
            return
        }

        try {
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }

        val sr = SpeechRecognizer.createSpeechRecognizer(this)
        speechRecognizer = sr
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}

            override fun onError(error: Int) {
                awaitingCommandAfterWake = false
                if (continueLoop && _stats.value.running) {
                    mainHandler.postDelayed({
                        if (_stats.value.running) startSpeechRecognizerOnce(false, true)
                    }, 900)
                }
            }

            override fun onResults(results: Bundle?) {
                val best = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull().orEmpty()
                val app = application as SadaApplication
                if (best.isNotBlank()) {
                    _stats.value = _stats.value.copy(lastHeard = best)
                }

                if (expectCommandDirectly) {
                    if (best.isNotBlank()) {
                        scope.launch { app.orchestrator.handleCommand(best) }
                    }
                    awaitingCommandAfterWake = false
                } else {
                    val match = WakeWordMatcher.matchAndStrip(best, app.settingsStore.current.parsedWakePhrases())
                    if (match != null) {
                        _stats.value = _stats.value.copy(wakeTriggers = _stats.value.wakeTriggers + 1)
                        app.logStore.add(LogSource.WAKE, "تم رصد: ${match.matchedPhrase}", match.inlineCommand)
                        if (match.inlineCommand.isNotBlank()) {
                            scope.launch { app.orchestrator.handleCommand(match.inlineCommand) }
                            awaitingCommandAfterWake = false
                        } else {
                            if (app.settingsStore.current.ttsEnabled) app.speechController.speak("معاك")
                            mainHandler.postDelayed({
                                startSpeechRecognizerOnce(expectCommandDirectly = true, continueLoop = continueLoop)
                            }, 450)
                            return
                        }
                    } else {
                        awaitingCommandAfterWake = false
                    }
                }

                if (continueLoop && _stats.value.running) {
                    mainHandler.postDelayed({
                        if (_stats.value.running) startSpeechRecognizerOnce(false, true)
                    }, 700)
                }
            }
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-EG")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        try {
            sr.startListening(intent)
        } catch (_: Exception) {
            awaitingCommandAfterWake = false
        }
    }

    private fun extractVoskText(jsonStr: String): String {
        return try {
            val obj = JSONObject(jsonStr)
            obj.optString("text", "").ifBlank { obj.optString("partial", "") }
        } catch (_: Exception) {
            ""
        }
    }

    private fun stopWorkerOnly() {
        workerJob?.cancel()
        workerJob = null
        awaitingCommandAfterWake = false
        mainHandler.post {
            try {
                speechRecognizer?.cancel()
                speechRecognizer?.destroy()
                speechRecognizer = null
            } catch (_: Exception) {
            }
        }
    }

    private fun stopEverything() {
        stopWorkerOnly()
        _stats.value = WakeServiceStats(running = false, activeEngineLabel = "متوقف", statusText = "الخدمة متوقفة")
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "خدمة النداء الصوتي (صدى)",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "إشعار خفيف أثناء الاستماع لجملة التنبيه"
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(text: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this, 1, Intent(this, WakeWordService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("مساعد صدى")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_sada_notification)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .addAction(0, "إيقاف", stopIntent)
            .build()
    }

    private fun updateNotification(text: String) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIFICATION_ID, buildNotification(text))
    }

    companion object {
        const val ACTION_START = "com.sada.agent.WAKE_START"
        const val ACTION_STOP = "com.sada.agent.WAKE_STOP"
        private const val CHANNEL_ID = "sada_wake_channel"
        private const val NOTIFICATION_ID = 2042

        private val _stats = MutableStateFlow(WakeServiceStats())
        val stats: StateFlow<WakeServiceStats> = _stats.asStateFlow()

        fun start(context: Context) {
            val intent = Intent(context, WakeWordService::class.java).setAction(ACTION_START)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, WakeWordService::class.java).setAction(ACTION_STOP)
            context.startService(intent)
        }
    }
}
