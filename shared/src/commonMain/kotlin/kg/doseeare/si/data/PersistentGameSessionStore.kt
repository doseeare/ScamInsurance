package kg.doseeare.si.data

import kg.doseeare.si.game.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

interface KeyValueStore {
    fun get(key: String): String?
    fun put(key: String, value: String)
    fun remove(key: String)
}
@Serializable private data class SavedCall(val version: Int = 2, val session: GameState)
class PersistentGameSessionStore(private val storage: KeyValueStore) : GameSessionStore {
    override fun load(): SessionLoad {
        val raw = storage.get(KEY) ?: return SessionLoad(incompatible = storage.get("journal_v1") != null || storage.get("lines_v1") != null)
        return runCatching {
            val saved = DialogueContract.json.decodeFromString<SavedCall>(raw)
            require(saved.version == 2)
            GameEngine.validateSaved(saved.session)
            SessionLoad(saved.session)
        }.getOrElse { SessionLoad(incompatible = true) }
    }
    override fun save(session: GameState) {
        GameEngine.validateSaved(session)
        storage.put(KEY, DialogueContract.json.encodeToString(SavedCall(session = session)))
        storage.remove("journal_v1"); storage.remove("lines_v1")
    }
    override fun reset() { storage.remove(KEY); storage.remove("journal_v1"); storage.remove("lines_v1") }
    private companion object { const val KEY = "ai_call_v2" }
}
