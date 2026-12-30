package com.sada.agent.agent

import com.sada.agent.core.ActionPlan
import com.sada.agent.core.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

class GeminiClient {
    suspend fun planAction(
        userCommand: String,
        screenSummary: String,
        screenshotJpegBase64: String?,
        settings: AppSettings
    ): Result<ActionPlan> = withContext(Dispatchers.IO) {
        val apiKey = settings.geminiApiKey.trim()
        if (apiKey.isEmpty()) {
            return@withContext Result.failure(
                IllegalStateException("مفتاح Gemini API غير موجود. أضفه من تبويب الإعدادات.")
            )
        }

        val usedVision = !screenshotJpegBase64.isNullOrBlank()
        val model = settings.geminiModel.trim().ifBlank { AppSettings.DEFAULT_GEMINI_MODEL }
        val endpoint =
            "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"

        try {
            val promptText = buildSystemPrompt(userCommand, screenSummary, usedVision)
            val parts = JSONArray().apply {
                put(JSONObject().put("text", promptText))
                if (usedVision) {
                    put(
                        JSONObject().put(
                            "inline_data",
                            JSONObject()
                                .put("mime_type", "image/jpeg")
                                .put("data", screenshotJpegBase64)
                        )
                    )
                }
            }

            val requestBody = JSONObject()
                .put(
                    "contents",
                    JSONArray().put(
                        JSONObject()
                            .put("role", "user")
                            .put("parts", parts)
                    )
                )
                .put(
                    "generationConfig",
                    JSONObject()
                        .put("temperature", 0.2)
                        .put("maxOutputTokens", 768)
                        .put("responseMimeType", "application/json")
                )

            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 30_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }

            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(requestBody.toString())
                writer.flush()
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.use { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).readText() } ?: ""
            conn.disconnect()

            if (code !in 200..299) {
                val errMsg = extractApiError(body).ifBlank { "خطأ من Gemini (HTTP $code)" }
                return@withContext Result.failure(IllegalStateException(errMsg))
            }

            val text = extractCandidateText(body)
            if (text.isBlank()) {
                return@withContext Result.failure(IllegalStateException("رد فارغ من Gemini"))
            }

            Result.success(GeminiResponseParser.parse(text, usedVision = usedVision))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun extractCandidateText(responseJson: String): String {
        val root = JSONObject(responseJson)
        val candidates = root.optJSONArray("candidates") ?: return ""
        if (candidates.length() == 0) return ""
        val content = candidates.optJSONObject(0)?.optJSONObject("content") ?: return ""
        val parts = content.optJSONArray("parts") ?: return ""
        return buildString {
            for (i in 0 until parts.length()) {
                val t = parts.optJSONObject(i)?.optString("text", "") ?: ""
                if (t.isNotEmpty()) append(t)
            }
        }
    }

    private fun extractApiError(errorJson: String): String {
        return try {
            JSONObject(errorJson).optJSONObject("error")?.optString("message", "") ?: ""
        } catch (_: Exception) {
            ""
        }
    }

    private fun buildSystemPrompt(
        userCommand: String,
        screenSummary: String,
        withVision: Boolean
    ): String {
        val visionGuide = if (withVision) {
            """
            You are ALSO given a real screenshot of the user's phone screen.
            When the target is an unlabeled icon or button without text, use {"type":"tap_xy","x":0..1000,"y":0..1000,"description":"..."} where (0,0) is top-left and (1000,1000) is bottom-right.
            If the user asks what is on the screen, answer clearly in Egyptian Arabic inside "reply".
            """.trimIndent()
        } else {
            "No screenshot attached; rely on the accessibility UI tree and device actions."
        }

        return """
            You are Sada (صدى), a fast, helpful Egyptian Arabic Android voice agent.
            Return ONLY valid JSON with this exact schema:
            {
              "reply": "Short natural Egyptian Arabic response",
              "actions": [ ... ]
            }

            Supported action objects:
            - {"type":"open_app","target":"app name or package"}
            - {"type":"tap_text","text":"visible label"}
            - {"type":"tap_xy","x":500,"y":500,"description":"icon name"} (normalized 0..1000)
            - {"type":"type_text","text":"text to type"}
            - {"type":"scroll","direction":"down|up|left|right"}
            - {"type":"nav","target":"back|home|recents|notifications|quick_settings|lock_screen"}
            - {"type":"flashlight","enabled":true|false}
            - {"type":"dnd","enabled":true|false}
            - {"type":"brightness","percent":1..100}
            - {"type":"volume","mode":"up|down|mute|max|set","percent":0..100}
            - {"type":"settings_panel","panel":"wifi|bluetooth|internet|sound|display|battery|general"}
            - {"type":"media","command":"play_pause|next|previous"}
            - {"type":"alarm","hour":0..23,"minute":0..59,"label":"..."}
            - {"type":"timer","seconds":60,"label":"..."}
            - {"type":"dial","target":"phone number","direct":false}
            - {"type":"battery"}
            - {"type":"time"}
            - {"type":"read_screen"}
            - {"type":"delay","millis":500}
            - {"type":"speak","text":"..."}

            $visionGuide

            User command: $userCommand

            Current screen UI tree:
            $screenSummary
        """.trimIndent()
    }
}
