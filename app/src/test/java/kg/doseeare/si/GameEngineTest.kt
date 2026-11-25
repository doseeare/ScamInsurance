package kg.doseeare.si

import kg.doseeare.si.game.*
import org.junit.Assert.*
import org.junit.Test

class GameEngineTest {
    @Test fun `a closed call cannot be scored or filed twice`() {
        val review = GameEngine.hangUp(GameEngine.choose(GameState(), Approach.BE_HONEST))
        assertEquals(review, GameEngine.hangUp(review))
        assertEquals(review, GameEngine.choose(review, Approach.BE_HONEST))
        assertEquals(1, review.records.size)
        assertEquals(1, review.honestChoices)
    }

    @Test fun `quiz answer is final and cannot be farmed for points`() {
        val review = GameEngine.hangUp(GameState())
        val answered = GameEngine.answerQuiz(review, 0)
        assertEquals(answered, GameEngine.answerQuiz(answered, review.caller.correctOption))
        assertEquals(0, answered.checksPassed)
        assertEquals(review, GameEngine.answerQuiz(review, -1))
        assertEquals(review, GameEngine.nextCall(review))
    }

    @Test fun `last NPC reply remains visible until player files the call`() {
        var state = GameState()
        repeat(3) { state = GameEngine.choose(state, Approach.ASK) }
        assertTrue(state.conversationFinished)
        assertEquals(Phase.CALL, state.phase)
        assertTrue(AuthoredDialogueProvider.line(state).text.contains("theatre"))
        assertEquals(state, GameEngine.choose(state, Approach.ASK))
    }

    @Test fun `a complete shift ends with three distinct records and bounded score`() {
        var state = GameState()
        repeat(3) {
            repeat(3) { state = GameEngine.choose(state, Approach.BE_HONEST) }
            state = GameEngine.hangUp(state)
            state = GameEngine.answerQuiz(state, state.caller.correctOption)
            state = GameEngine.nextCall(state)
        }
        assertEquals(Phase.SHIFT_END, state.phase)
        assertEquals(listOf(0, 1, 2), state.records.map { it.callerIndex })
        assertEquals(3, state.checksPassed)
        assertEquals(9, state.honestChoices)
        assertEquals(state, GameEngine.nextCall(state))
        assertEquals(state, GameEngine.hangUp(state))
    }

    @Test fun `restoring a mid-shift journal preserves conversation and review`() {
        val events = listOf("choose:ASK", "hangup", "quiz:1", "next", "choose:BE_HONEST")
        val restored = requireNotNull(GameJournal.replay(events))
        assertEquals(1, restored.callerIndex)
        assertEquals(listOf(Approach.BE_HONEST), restored.choices)
        assertEquals(1, restored.checksPassed)
        assertEquals("Inga Volkova", restored.caller.name)
        assertTrue(AuthoredDialogueProvider.line(restored).text.contains("Reality"))
    }

    @Test fun `corrupt or impossible saved events cannot create impossible state`() {
        assertNull(GameJournal.replay(listOf("next")))
        assertNull(GameJournal.replay(listOf("choose:UNKNOWN")))
        assertNull(GameJournal.replay(listOf("hangup", "hangup")))
        assertNull(GameJournal.replay(listOf("hangup", "quiz:900")))
        assertNull(GameJournal.replay(List(4) { "choose:ASK" }))
    }

    @Test fun `all authored paths produce a reply at every valid turn`() {
        for (caller in FirstShift.callers) {
            assertTrue(caller.correctOption in caller.quizOptions.indices)
            for (beat in caller.beats) {
                assertEquals(Approach.entries.toSet(), beat.choices.map { it.approach }.toSet())
                assertTrue(beat.choices.all { !beat.replies[it.approach].isNullOrBlank() })
            }
        }
    }
}
