package kg.doseeare.si

import kg.doseeare.si.game.*

internal fun freshCall() = GameEngine.newCall(CallerProfiles.all.first(), AvatarSpec.fromSeed(741), "call-one", "opening")
internal fun fixtureContent(terminal: Boolean = false) = DialogueContent("Is this an imaginary insurance call?", if (terminal) emptyList() else listOf(
    PlayerChoice("a", "Let's discuss your imaginary policy.", 4),
    PlayerChoice("b", "There is no time for your questions.", -4),
    PlayerChoice("c", "How is your afternoon going?", 0),
))
internal fun acceptFixture(state: GameState) = GameEngine.accept(state, requireNotNull(state.pending).id, GeneratedTurn(fixtureContent(state.status != CallStatus.ACTIVE), "ON_DEVICE", "test-model"))
internal fun chooseFixture(state: GameState, id: String) = GameEngine.choose(state, state.choiceTurnId, id, "request-${state.turn + 1}")
internal class MemorySessionStore(initial: GameState? = null) : GameSessionStore {
    var saved = initial
    var failSave = false
    override fun load() = SessionLoad(saved)
    override fun save(session: GameState) { if (failSave) error("disk unavailable"); GameEngine.validateSaved(session); saved = session }
    override fun reset() { saved = null }
}
