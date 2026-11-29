package kg.doseeare.si

import kg.doseeare.si.game.*
import kotlin.test.*

class GameEngineTest {
    @Test fun positiveThresholdIncludesOvershoot() {
        var state = freshCall()
        repeat(4) { state = chooseFixture(acceptFixture(state), "a") }
        assertEquals(16, state.balance); assertEquals(CallStatus.SOLD, state.status)
        assertEquals(state, chooseFixture(state, "a"))
        state = acceptFixture(state)
        assertEquals(CallPhase.FINISHED, state.phase); assertTrue(state.choices.isEmpty())
        GameEngine.validateSaved(state)
    }
    @Test fun negativeThresholdIncludesOvershoot() {
        var state = freshCall()
        repeat(4) { state = chooseFixture(acceptFixture(state), "b") }
        assertEquals(-16, state.balance); assertEquals(CallStatus.EXPOSED, state.status)
    }
    @Test fun exactThresholdsAndPriorityOverTurnLimit() {
        assertEquals(CallStatus.SOLD, GameEngine.outcome(15, 12))
        assertEquals(CallStatus.EXPOSED, GameEngine.outcome(-15, 12))
        assertEquals(CallStatus.ACTIVE, GameEngine.outcome(14, 11))
    }
    @Test fun twelveNeutralAnswersExpireWithoutExposure() {
        var state = freshCall()
        repeat(12) { state = chooseFixture(acceptFixture(state), "c") }
        assertEquals(0, state.balance); assertEquals(12, state.turn); assertEquals(CallStatus.EXPIRED, state.status)
    }
    @Test fun duplicateAndOldTurnClicksDoNotApplyPoints() {
        val opening = acceptFixture(freshCall())
        val pending = chooseFixture(opening, "a")
        assertEquals(pending, GameEngine.choose(pending, opening.choiceTurnId, "a", "duplicate"))
        val next = acceptFixture(pending)
        assertEquals(next, GameEngine.choose(next, opening.choiceTurnId, "b", "late-click"))
        assertEquals(4, next.balance)
    }
    @Test fun staleRequestAndInvalidChoiceAreIgnored() {
        val opening = freshCall()
        assertEquals(opening, GameEngine.accept(opening, "old", GeneratedTurn(fixtureContent(), "ON_DEVICE", "model")))
        val ready = acceptFixture(opening)
        assertEquals(ready, chooseFixture(ready, "missing"))
    }
    @Test fun hangingUpDuringGenerationHasItsOwnOutcome() {
        val ended = GameEngine.hangUp(freshCall())
        assertEquals(CallStatus.ENDED, ended.status); assertNull(ended.pending)
        GameEngine.validateSaved(ended)
    }
    @Test fun corruptBalanceCannotBeRestored() {
        assertFails { GameEngine.validateSaved(acceptFixture(freshCall()).copy(balance = 15)) }
    }
    @Test fun completedSaveRequiresAnAcceptedClosingReply() {
        var state = freshCall()
        repeat(4) { state = chooseFixture(acceptFixture(state), "a") }
        GameEngine.validateSaved(state)
        assertFails { GameEngine.validateSaved(state.copy(pending = null)) }
        GameEngine.validateSaved(acceptFixture(state))
    }
}
