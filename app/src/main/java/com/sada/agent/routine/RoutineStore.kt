package com.sada.agent.routine

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

object RoutineJsonCodec {
    fun encode(routines: List<Routine>): String {
        val arr = JSONArray()
        for (r in routines) {
            val stepsArr = JSONArray()
            for (s in r.steps) {
                stepsArr.put(
                    JSONObject()
                        .put("type", s.type.name)
                        .put("value", s.value)
                )
            }
            val triggersArr = JSONArray()
            for (t in r.triggerPhrases) {
                triggersArr.put(t)
            }
            arr.put(
                JSONObject()
                    .put("id", r.id)
                    .put("name", r.name)
                    .put("iconEmoji", r.iconEmoji)
                    .put("description", r.description)
                    .put("triggerPhrases", triggersArr)
                    .put("steps", stepsArr)
                    .put("enabled", r.enabled)
                    .put("isBuiltIn", r.isBuiltIn)
            )
        }
        return arr.toString()
    }

    fun decode(json: String): List<Routine> {
        val arr = JSONArray(json)
        val result = mutableListOf<Routine>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val triggersArr = obj.optJSONArray("triggerPhrases") ?: JSONArray()
            val triggers = buildList {
                for (j in 0 until triggersArr.length()) {
                    val t = triggersArr.optString(j).trim()
                    if (t.isNotEmpty()) add(t)
                }
            }
            val stepsArr = obj.optJSONArray("steps") ?: JSONArray()
            val steps = buildList {
                for (j in 0 until stepsArr.length()) {
                    val s = stepsArr.optJSONObject(j) ?: continue
                    val typeName = s.optString("type")
                    val type = RoutineStepType.entries.find { it.name == typeName } ?: continue
                    add(RoutineStep(type = type, value = s.optString("value")))
                }
            }
            result.add(
                Routine(
                    id = obj.optString("id").ifBlank { "r_${System.nanoTime()}" },
                    name = obj.optString("name", "روتين مخصص"),
                    iconEmoji = obj.optString("iconEmoji", "⚡"),
                    description = obj.optString("description", ""),
                    triggerPhrases = triggers,
                    steps = steps,
                    enabled = obj.optBoolean("enabled", true),
                    isBuiltIn = obj.optBoolean("isBuiltIn", false)
                )
            )
        }
        return result
    }
}

class RoutineStore(context: Context) {
    private val prefs = context.getSharedPreferences("sada_routines", Context.MODE_PRIVATE)
    private val _routines = MutableStateFlow(load())
    val routines: StateFlow<List<Routine>> = _routines.asStateFlow()

    private fun load(): List<Routine> {
        val raw = prefs.getString(KEY_ROUTINES_JSON, null)
        if (raw.isNullOrBlank()) return DefaultRoutines.all()
        return try {
            val decoded = RoutineJsonCodec.decode(raw)
            if (decoded.isEmpty()) DefaultRoutines.all() else decoded
        } catch (_: Exception) {
            DefaultRoutines.all()
        }
    }

    private fun persist(list: List<Routine>) {
        _routines.value = list
        prefs.edit().putString(KEY_ROUTINES_JSON, RoutineJsonCodec.encode(list)).apply()
    }

    fun findById(id: String): Routine? = _routines.value.find { it.id == id }

    fun upsert(routine: Routine) {
        val current = _routines.value.toMutableList()
        val idx = current.indexOfFirst { it.id == routine.id }
        if (idx >= 0) current[idx] = routine else current.add(0, routine)
        persist(current)
    }

    fun toggleEnabled(id: String) {
        persist(_routines.value.map { if (it.id == id) it.copy(enabled = !it.enabled) else it })
    }

    fun delete(id: String) {
        persist(_routines.value.filterNot { it.id == id })
    }

    fun resetDefaults() {
        persist(DefaultRoutines.all())
    }

    companion object {
        private const val KEY_ROUTINES_JSON = "routines_json"
    }
}
