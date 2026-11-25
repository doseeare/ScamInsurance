package kg.doseeare.si.data

import kg.doseeare.si.game.*
import kotlinx.serialization.json.*

interface KeyValueStore {
    fun get(key: String): String?
    fun put(key: String, value: String)
    fun remove(key: String)
}

/** Same versioned journal and reply JSON as the existing Android installation. */
class PersistentGameSessionStore(private val storage: KeyValueStore) : GameSessionStore {
    override fun loadEvents(): List<String> {
        val events = storage.get("journal_v1")?.lineSequence()?.filter { it.isNotBlank() }?.toList() ?: emptyList()
        return events.takeIf { GameJournal.replay(it) != null } ?: emptyList()
    }
    override fun save(events: List<String>) = storage.put("journal_v1", events.joinToString("\n"))
    override fun loadLines(): Map<String, NpcLine> = runCatching {
        Json.parseToJsonElement(storage.get("lines_v1") ?: "{}").jsonObject.mapNotNull { (key, value) ->
            val line = value.jsonObject
            val text = line.getValue("text").jsonPrimitive.content
            if (text.isNotBlank() && text.length <= 700) key to NpcLine(text, line.getValue("source").jsonPrimitive.content) else null
        }.toMap()
    }.getOrDefault(emptyMap())
    override fun saveLines(lines: Map<String, NpcLine>) = storage.put("lines_v1", buildJsonObject {
        lines.forEach { (key, line) -> put(key, buildJsonObject { put("text", line.text); put("source", line.source) }) }
    }.toString())
    override fun reset() { storage.remove("journal_v1"); storage.remove("lines_v1") }
}
