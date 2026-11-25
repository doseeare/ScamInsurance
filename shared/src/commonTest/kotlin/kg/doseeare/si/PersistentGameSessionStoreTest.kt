package kg.doseeare.si

import kg.doseeare.si.data.KeyValueStore
import kg.doseeare.si.data.PersistentGameSessionStore
import kg.doseeare.si.game.NpcLine
import kotlin.test.*

class PersistentGameSessionStoreTest {
    private class Storage : KeyValueStore {
        val values = mutableMapOf<String, String>()
        override fun get(key: String) = values[key]
        override fun put(key: String, value: String) { values[key] = value }
        override fun remove(key: String) { values.remove(key) }
    }
    @Test fun restoresExistingAndroidSaveFormat() {
        val storage = Storage().apply {
            values["journal_v1"] = "choose:ASK\nhangup\nquiz:1\nnext"
            values["lines_v1"] = """{"0:1":{"text":"A \"theatre\" story.\nПривет!","source":"ON_DEVICE"}}"""
        }
        val store = PersistentGameSessionStore(storage)
        assertEquals(listOf("choose:ASK", "hangup", "quiz:1", "next"), store.loadEvents())
        assertEquals(NpcLine("A \"theatre\" story.\nПривет!", "ON_DEVICE"), store.loadLines()["0:1"])
        val accepted = store.loadLines(); store.saveLines(accepted)
        assertEquals(accepted, PersistentGameSessionStore(storage).loadLines())
    }
    @Test fun corruptSavesDoNotRestoreImpossibleProgress() {
        val storage = Storage().apply { values["journal_v1"] = "next"; values["lines_v1"] = "not JSON" }
        val store = PersistentGameSessionStore(storage)
        assertTrue(store.loadEvents().isEmpty()); assertTrue(store.loadLines().isEmpty())
    }
    @Test fun resetOnlyRemovesTheGameKeys() {
        val storage = Storage().apply { values["other"] = "keep" }
        val store = PersistentGameSessionStore(storage)
        store.save(listOf("choose:ASK")); store.saveLines(mapOf("0:1" to NpcLine("Hello", "ON_DEVICE")))
        store.reset()
        assertEquals(mapOf("other" to "keep"), storage.values)
    }
}
