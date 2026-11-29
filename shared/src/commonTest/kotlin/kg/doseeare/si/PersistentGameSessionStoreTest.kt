package kg.doseeare.si

import kg.doseeare.si.data.*
import kg.doseeare.si.game.*
import kotlin.test.*

class PersistentGameSessionStoreTest {
    private class Storage : KeyValueStore {
        val values = mutableMapOf<String, String>()
        override fun get(key: String) = values[key]
        override fun put(key: String, value: String) { values[key] = value }
        override fun remove(key: String) { values.remove(key) }
    }
    @Test fun pendingTurnAvatarAndAppliedScoreSurviveRestore() {
        val storage = Storage(); val store = PersistentGameSessionStore(storage)
        val state = chooseFixture(acceptFixture(freshCall()), "a")
        store.save(state)
        val restored = requireNotNull(PersistentGameSessionStore(storage).load().session)
        assertEquals(state, restored); assertEquals(4, restored.balance)
        assertEquals(AvatarSpec.fromSeed(741), restored.avatar)
        assertEquals(restored, chooseFixture(restored, "a"))
    }
    @Test fun displayedChoiceOrderDoesNotChangeAfterRestore() {
        val storage = Storage(); val store = PersistentGameSessionStore(storage)
        val state = acceptFixture(freshCall()).let { it.copy(choices = it.choices.reversed()) }
        store.save(state)
        assertEquals(state.choices, store.load().session?.choices)
    }
    @Test fun legacyCorruptAndUnknownVersionSavesNeedExplicitReplacement() {
        val storage = Storage(); val store = PersistentGameSessionStore(storage)
        storage.values["journal_v1"] = "old-event"
        assertTrue(store.load().incompatible); assertNull(store.load().session)
        store.save(freshCall()); assertFalse(store.load().incompatible)
        storage.values["ai_call_v2"] = storage.values.getValue("ai_call_v2").replace("\"version\":2", "\"version\":99")
        assertTrue(store.load().incompatible)
        storage.values["ai_call_v2"] = "broken"
        assertTrue(store.load().incompatible)
    }
    @Test fun resetPreservesUnrelatedPreferences() {
        val storage = Storage(); val store = PersistentGameSessionStore(storage)
        storage.values["other"] = "keep"; store.save(freshCall()); store.reset()
        assertEquals(mapOf("other" to "keep"), storage.values)
    }
}
