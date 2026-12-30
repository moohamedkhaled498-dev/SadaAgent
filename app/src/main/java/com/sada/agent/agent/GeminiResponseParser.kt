package com.sada.agent.agent

import com.sada.agent.core.ActionPlan
import com.sada.agent.core.AgentAction
import com.sada.agent.core.MediaCommand
import com.sada.agent.core.NavAction
import com.sada.agent.core.ScrollDirection
import com.sada.agent.core.SettingsPanel
import com.sada.agent.core.VolumeMode
import org.json.JSONArray
import org.json.JSONObject

object GeminiResponseParser {
    fun stripCodeFences(raw: String): String {
        val trimmed = raw.trim()
        val fenceRegex = Regex("```(?:json)?\\s*([\\s\\S]*?)\\s*```", RegexOption.IGNORE_CASE)
        val match = fenceRegex.find(trimmed)
        return match?.groupValues?.get(1)?.trim() ?: trimmed
    }

    fun normalizedToPixel(normCoord: Int, maxPixels: Int): Int {
        val clamped = normCoord.coerceIn(0, 1000)
        return ((clamped / 1000.0) * maxPixels.coerceAtLeast(1)).toInt().coerceIn(0, (maxPixels - 1).coerceAtLeast(0))
    }

    fun parse(rawText: String, usedVision: Boolean): ActionPlan {
        val cleaned = stripCodeFences(rawText)
        val jsonObject = try {
            val start = cleaned.indexOf('{')
            val end = cleaned.lastIndexOf('}')
            if (start >= 0 && end > start) {
                JSONObject(cleaned.substring(start, end + 1))
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } ?: return ActionPlan(
            actions = if (cleaned.isNotBlank()) listOf(AgentAction.Speak(cleaned.take(300))) else emptyList(),
            replyMessage = cleaned.take(500),
            usedVision = usedVision
        )

        val reply = jsonObject.optString("reply", "").ifBlank {
            jsonObject.optString("message", "")
        }
        val actionsArray = jsonObject.optJSONArray("actions") ?: JSONArray()
        val actions = mutableListOf<AgentAction>()

        for (i in 0 until actionsArray.length()) {
            val item = actionsArray.optJSONObject(i) ?: continue
            parseAction(item)?.let { actions.add(it) }
        }

        if (actions.isEmpty() && reply.isNotBlank()) {
            actions.add(AgentAction.Speak(reply))
        }

        return ActionPlan(
            actions = actions,
            replyMessage = reply,
            usedVision = usedVision
        )
    }

    private fun parseAction(obj: JSONObject): AgentAction? {
        val type = obj.optString("type", "").lowercase().trim()
        return when (type) {
            "open_app" -> obj.optString("target").ifBlank { obj.optString("app") }
                .takeIf { it.isNotBlank() }?.let { AgentAction.OpenApp(it) }

            "tap_text" -> obj.optString("text").ifBlank { obj.optString("target") }
                .takeIf { it.isNotBlank() }?.let { AgentAction.TapText(it) }

            "tap_xy", "tap_coords", "tap_normalized" -> {
                if (obj.has("x") && obj.has("y")) {
                    AgentAction.TapNormalized(
                        xNorm = obj.optInt("x", 500).coerceIn(0, 1000),
                        yNorm = obj.optInt("y", 500).coerceIn(0, 1000),
                        description = obj.optString("description", obj.optString("label", ""))
                    )
                } else null
            }

            "type_text", "type" -> obj.optString("text")
                .takeIf { it.isNotBlank() }?.let { AgentAction.TypeText(it) }

            "scroll" -> {
                val dir = when (obj.optString("direction", "down").lowercase()) {
                    "up" -> ScrollDirection.UP
                    "left" -> ScrollDirection.LEFT
                    "right" -> ScrollDirection.RIGHT
                    else -> ScrollDirection.DOWN
                }
                AgentAction.Scroll(dir)
            }

            "nav", "global_nav" -> {
                val nav = when (obj.optString("target", obj.optString("action", "")).lowercase()) {
                    "back" -> NavAction.BACK
                    "home" -> NavAction.HOME
                    "recents" -> NavAction.RECENTS
                    "notifications" -> NavAction.NOTIFICATIONS
                    "quick_settings" -> NavAction.QUICK_SETTINGS
                    "lock_screen" -> NavAction.LOCK_SCREEN
                    else -> return null
                }
                AgentAction.GlobalNav(nav)
            }

            "flashlight" -> AgentAction.SetFlashlight(obj.optBoolean("enabled", true))
            "dnd" -> AgentAction.SetDnd(obj.optBoolean("enabled", true))
            "brightness" -> AgentAction.SetBrightness(obj.optInt("percent", 50).coerceIn(1, 100))

            "volume" -> {
                val mode = when (obj.optString("mode", "set").lowercase()) {
                    "up" -> VolumeMode.UP
                    "down" -> VolumeMode.DOWN
                    "mute" -> VolumeMode.MUTE
                    "max" -> VolumeMode.MAX
                    else -> VolumeMode.SET
                }
                val pct = if (obj.has("percent")) obj.optInt("percent").coerceIn(0, 100) else null
                AgentAction.AdjustVolume(mode, pct)
            }

            "settings_panel" -> {
                val panel = when (obj.optString("panel", "general").lowercase()) {
                    "wifi" -> SettingsPanel.WIFI
                    "bluetooth" -> SettingsPanel.BLUETOOTH
                    "internet" -> SettingsPanel.INTERNET
                    "sound" -> SettingsPanel.SOUND
                    "display" -> SettingsPanel.DISPLAY
                    "battery" -> SettingsPanel.BATTERY
                    else -> SettingsPanel.GENERAL
                }
                AgentAction.OpenSettingsPanel(panel)
            }

            "media" -> {
                val cmd = when (obj.optString("command", "play_pause").lowercase()) {
                    "next" -> MediaCommand.NEXT
                    "previous", "prev" -> MediaCommand.PREVIOUS
                    else -> MediaCommand.PLAY_PAUSE
                }
                AgentAction.MediaControl(cmd)
            }

            "alarm" -> AgentAction.SetAlarm(
                hour = obj.optInt("hour", 7).coerceIn(0, 23),
                minute = obj.optInt("minute", 0).coerceIn(0, 59),
                label = obj.optString("label", "")
            )

            "timer" -> AgentAction.SetTimer(
                seconds = obj.optInt("seconds", 60).coerceAtLeast(1),
                label = obj.optString("label", "")
            )

            "dial", "call" -> obj.optString("target").takeIf { it.isNotBlank() }?.let {
                AgentAction.DialOrCall(it, directCall = obj.optBoolean("direct", false))
            }

            "delay" -> AgentAction.Delay(obj.optLong("millis", 500L).coerceIn(100L, 10_000L))
            "speak" -> obj.optString("text", obj.optString("message"))
                .takeIf { it.isNotBlank() }?.let { AgentAction.Speak(it) }

            "battery" -> AgentAction.ReportBattery
            "time" -> AgentAction.ReportTime
            "read_screen" -> AgentAction.ReadScreen
            else -> null
        }
    }
}
