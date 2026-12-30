package com.sada.agent

import com.sada.agent.wake.VadDetector
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class VadDetectorTest {
    private fun sineWave(amplitude: Int, freqHz: Double = 320.0, size: Int = 1600): ShortArray {
        return ShortArray(size) { i ->
            (amplitude * sin(2.0 * PI * freqHz * i / 16000.0)).toInt().toShort()
        }
    }

    @Test
    fun ignoresSilenceFrames() {
        val vad = VadDetector(sensitivity = 55, minFramesForSpeech = 3, cooldownMs = 1000L)
        val quiet = ShortArray(1600) { 20 }
        repeat(10) { idx ->
            assertFalse(vad.processFrame(quiet, nowMs = idx * 100L))
        }
    }

    @Test
    fun triggersOnSustainedVoiceEnergyAndRespectsCooldown() {
        val vad = VadDetector(sensitivity = 60, minFramesForSpeech = 3, cooldownMs = 2000L)
        val voice = sineWave(amplitude = 4500)
        assertFalse(vad.processFrame(voice, nowMs = 100L))
        assertFalse(vad.processFrame(voice, nowMs = 200L))
        assertTrue(vad.processFrame(voice, nowMs = 300L))
        // Immediately after trigger -> blocked by cooldown
        assertFalse(vad.processFrame(voice, nowMs = 400L))
        assertFalse(vad.processFrame(voice, nowMs = 500L))
        assertFalse(vad.processFrame(voice, nowMs = 600L))
        // After cooldown -> triggers again
        assertFalse(vad.processFrame(voice, nowMs = 2500L))
        assertFalse(vad.processFrame(voice, nowMs = 2600L))
        assertTrue(vad.processFrame(voice, nowMs = 2700L))
    }
}
