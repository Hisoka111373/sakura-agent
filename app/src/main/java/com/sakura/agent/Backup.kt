package com.sakura.agent

import org.json.JSONArray
import org.json.JSONObject

/** Export/import of notes and non-secret preferences. API keys, tokens and the autopilot flag are never included. */
object Backup {
    val boolKeys = listOf("humor", "kawaii", "mascot_motion", "auto_voice", "chat_auto_tools", "fast_actions", "auto_learn")
    const val MAX_BYTES = 512 * 1024

    fun encode(memories: List<Memory>, prefs: Map<String, String>): String = JSONObject().apply {
        put("app", "sakura-agent"); put("version", 1)
        put("memories", JSONArray().also { array -> memories.take(100).forEach { array.put(JSONObject().put("kind", it.kind).put("text", it.text)) } })
        put("prefs", JSONObject().also { o -> prefs.forEach { (k, v) -> if (k in boolKeys || k == "level") o.put(k, v) } })
    }.toString(2)

    class Data(val notes: List<Pair<String, String>>, val prefs: Map<String, String>)

    /** Strict: unknown keys ignored, values bounded and validated. */
    fun decode(json: String): Data {
        require(json.length <= MAX_BYTES) { "La copia es demasiado grande." }
        val root = JSONObject(json)
        require(root.optString("app") == "sakura-agent") { "Este archivo no es una copia de Sakura." }
        val notes = root.optJSONArray("memories")?.let { array ->
            (0 until minOf(array.length(), 100)).mapNotNull { i ->
                val o = array.optJSONObject(i) ?: return@mapNotNull null
                val text = o.optString("text").trim()
                val kind = o.optString("kind").ifBlank { "Preferencia" }.take(20)
                if (text.isBlank() || text.length > 500) null else kind to text
            }
        }.orEmpty()
        val prefsJson = root.optJSONObject("prefs")
        val prefs = buildMap {
            boolKeys.forEach { k -> prefsJson?.optString(k)?.takeIf { it == "true" || it == "false" }?.let { put(k, it) } }
            prefsJson?.optString("level")?.takeIf { it in AgentPolicy.levels }?.let { put("level", it) }
        }
        return Data(notes, prefs)
    }
}
