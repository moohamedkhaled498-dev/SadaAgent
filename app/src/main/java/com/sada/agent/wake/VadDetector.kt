package com.sada.agent.wake

import kotlin.math.sqrt

/**
 * Lightweight, pure-Kotlin Voice Activity Detector (RMS energy + Zero-Crossing Rate)
 * with adaptive noise floor so the wake-word engine sleeps through quiet rooms.
 */
class VadDetector(
    sensitivity: Int = 55, // 10..95 (higher = more sensitive)
    private val minFramesForSpeech: Int = 3,
    private val cooldownMs: Long = 2200L
) {
    private var noiseFloorRms = 180.0
    private var consecutiveSpeechFrames = 0
    private var lastTriggerMs = 0L
    private var hasTriggered = false

    @Volatile
    private var currentSensitivity: Int = sensitivity.coerceIn(10, 95)

    fun updateSensitivity(sensitivity: Int) {
        currentSensitivity = sensitivity.coerceIn(10, 95)
    }

    fun reset() {
        consecutiveSpeechFrames = 0
        lastTriggerMs = 0L
        hasTriggered = false
        noiseFloorRms = 180.0
    }

    fun currentThreshold(): Double {
        // Higher sensitivity => lower multiplier above noise floor
        val multiplier = 4.6 - (currentSensitivity / 100.0) * 2.8 // ~1.94 .. 4.32
        val absoluteMin = 260.0 + (100 - currentSensitivity) * 8.0
        return maxOf(noiseFloorRms * multiplier, absoluteMin)
    }

    fun processFrame(samples: ShortArray, count: Int = samples.size, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (count <= 0) return false
        var sumSq = 0.0
        var zeroCrossings = 0
        var prevSign = samples[0] >= 0

        for (i in 0 until count) {
            val s = samples[i].toDouble()
            sumSq += s * s
            val curSign = samples[i] >= 0
            if (curSign != prevSign) zeroCrossings++
            prevSign = curSign
        }

        val rms = sqrt(sumSq / count)
        val zcr = zeroCrossings.toDouble() / count
        val threshold = currentThreshold()

        // Typical human speech has moderate ZCR (avoids pure DC hum and ultra-high white hiss)
        val looksLikeVoiceEnergy = rms >= threshold && zcr in 0.01..0.48

        if (looksLikeVoiceEnergy) {
            consecutiveSpeechFrames++
        } else {
            consecutiveSpeechFrames = 0
            // Slowly adapt ambient noise floor when quiet
            noiseFloorRms = (noiseFloorRms * 0.94 + rms * 0.06).coerceIn(80.0, 2200.0)
        }

        val cooldownOk = !hasTriggered || (nowMs - lastTriggerMs) >= cooldownMs
        if (!cooldownOk) {
            consecutiveSpeechFrames = 0
            return false
        }
        if (consecutiveSpeechFrames >= minFramesForSpeech) {
            consecutiveSpeechFrames = 0
            lastTriggerMs = nowMs
            hasTriggered = true
            return true
        }
        return false
    }

    fun computeRms(samples: ShortArray, count: Int = samples.size): Double {
        if (count <= 0) return 0.0
        var sumSq = 0.0
        for (i in 0 until count) {
            val s = samples[i].toDouble()
            sumSq += s * s
        }
        return sqrt(sumSq / count)
    }
}
