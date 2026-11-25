package kg.doseeare.si.data

import android.content.Context
import androidx.core.content.edit
import kg.doseeare.si.game.GameJournal
import kg.doseeare.si.game.GameSessionStore
import kg.doseeare.si.game.NpcLine
import org.json.JSONObject

class GameSaveStore(context: Context) : GameSessionStore {
    private val preferences = context.getSharedPreferences("first_shift", Context.MODE_PRIVATE)
    override fun loadEvents(): List<String> {
        val saved = preferences.getString("journal_v1", null) ?: return emptyList()
        val events = saved.lineSequence().filter { it.isNotBlank() }.toList()
        return if (GameJournal.replay(events) != null) events else emptyList()
    }
    override fun save(events: List<String>) {
        preferences.edit { putString("journal_v1", events.joinToString("\n")) }
    }

    override fun loadLines(): Map<String, NpcLine> = runCatching {
        val json = JSONObject(preferences.getString("lines_v1", "{}") ?: "{}")
        buildMap {
            json.keys().forEach { key ->
                val line = json.getJSONObject(key)
                val text = line.getString("text")
                if (text.isNotBlank() && text.length <= 700) put(key, NpcLine(text, line.getString("source")))
            }
        }
    }.getOrDefault(emptyMap())

    override fun saveLines(lines: Map<String, NpcLine>) {
        val json = JSONObject()
        lines.forEach { (key, line) ->
            json.put(key, JSONObject().put("text", line.text).put("source", line.source))
        }
        preferences.edit { putString("lines_v1", json.toString()) }
    }

    override fun reset() { preferences.edit { remove("journal_v1"); remove("lines_v1") } }
}
