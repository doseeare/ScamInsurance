package kg.doseeare.si

import kg.doseeare.si.game.*
import org.junit.Assert.*
import org.junit.Test

class DialoguePromptTest {
    @Test fun `next turn uses accepted speech and never a hypothetical previous reply`() {
        var state = GameEngine.choose(GameState(), Approach.ASK)
        val accepted = mapOf(state.lineKey to NpcLine("I remember the red velvet curtain.", "ON DEVICE"))
        state = GameEngine.choose(state, Approach.BE_HONEST)
        val prompt = DialoguePrompt.build(state, accepted)
        assertTrue(prompt.contains("I remember the red velvet curtain."))
        assertFalse(prompt.contains("Now my audience is a kettle"))
        assertTrue(prompt.contains("Say the policy sounds made up"))
        assertFalse(prompt.contains("Wish him well and drop the pitch"))
    }

    @Test fun `another callers speech never enters current prompt`() {
        val state = GameEngine.choose(GameState(callerIndex = 1), Approach.ASK)
        val prompt = DialoguePrompt.build(state, mapOf("0:1" to NpcLine("A private conversation with Boris.", "IN CLOUD")))
        assertTrue(prompt.contains("Inga Volkova"))
        assertFalse(prompt.contains("A private conversation with Boris"))
        assertTrue(prompt.length < 6000)
    }
}
