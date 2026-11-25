package kg.doseeare.si.game

enum class Approach { PLAY_ALONG, ASK, BE_HONEST }
enum class Phase { CALL, REVIEW, SHIFT_END }
data class Choice(val label: String, val approach: Approach)
data class Beat(val choices: List<Choice>, val replies: Map<Approach, String>)
data class Caller(
    val id: String, val name: String, val occupation: String, val initial: String,
    val mission: String, val bossNote: String, val biography: String, val traits: String,
    val opening: String, val beats: List<Beat>, val reflection: String, val warning: String,
    val quiz: String, val quizOptions: List<String>, val correctOption: Int, val explanation: String,
)
data class CallRecord(val callerIndex: Int, val choices: List<Approach>, val quizAnswer: Int? = null)
data class GameState(
    val callerIndex: Int = 0,
    val choices: List<Approach> = emptyList(),
    val phase: Phase = Phase.CALL,
    val records: List<CallRecord> = emptyList(),
) {
    val caller: Caller get() = FirstShift.callers[callerIndex]
    val turn: Int get() = choices.size
    val lineKey: String get() = "$callerIndex:$turn"
    val conversationFinished: Boolean get() = turn == caller.beats.size
    val honestChoices: Int get() = records.sumOf { r -> r.choices.count { it == Approach.BE_HONEST } }
    val checksPassed: Int get() = records.count { it.quizAnswer == FirstShift.callers[it.callerIndex].correctOption }
}

/** Owns progression and outcomes. Dialogue generation cannot award points or alter saves. */
object GameEngine {
    fun choose(state: GameState, approach: Approach): GameState {
        if (state.phase != Phase.CALL || state.conversationFinished) return state
        if (state.caller.beats[state.turn].choices.none { it.approach == approach }) return state
        return state.copy(choices = state.choices + approach)
    }
    fun hangUp(state: GameState): GameState {
        if (state.phase != Phase.CALL) return state
        return state.copy(phase = Phase.REVIEW, records = state.records + CallRecord(state.callerIndex, state.choices))
    }
    fun answerQuiz(state: GameState, option: Int): GameState {
        if (state.phase != Phase.REVIEW || option !in state.caller.quizOptions.indices) return state
        val last = state.records.lastOrNull() ?: return state
        if (last.quizAnswer != null) return state
        return state.copy(records = state.records.dropLast(1) + last.copy(quizAnswer = option))
    }
    fun nextCall(state: GameState): GameState {
        if (state.phase != Phase.REVIEW || state.records.lastOrNull()?.quizAnswer == null) return state
        return if (state.callerIndex == FirstShift.callers.lastIndex) state.copy(phase = Phase.SHIFT_END)
        else state.copy(callerIndex = state.callerIndex + 1, choices = emptyList(), phase = Phase.CALL)
    }
    fun mood(state: GameState): String = when (state.choices.lastOrNull()) {
        Approach.PLAY_ALONG -> "Amused"
        Approach.ASK -> "Curious"
        Approach.BE_HONEST -> "Listening"
        null -> "On the line"
    }
}

data class NpcLine(val text: String, val source: String)
interface NpcDialogueProvider {
    suspend fun generate(state: GameState, acceptedLines: Map<String, NpcLine>): NpcLine
}
object AuthoredDialogueProvider : NpcDialogueProvider {
    override suspend fun generate(state: GameState, acceptedLines: Map<String, NpcLine>) = line(state)
    fun line(state: GameState): NpcLine {
        val text = state.choices.lastOrNull()?.let { state.caller.beats[state.turn - 1].replies.getValue(it) }
            ?: state.caller.opening
        return NpcLine(text, "AUTHORED STORY")
    }
}

/** Versioned event journal. Restore by replaying validated actions, not trusting serialized state. */
object GameJournal {
    fun replay(events: List<String>): GameState? {
        var state = GameState()
        for (event in events) {
            val next = when {
                event.startsWith("choose:") -> {
                    val approach = Approach.entries.find { it.name == event.removePrefix("choose:") } ?: return null
                    GameEngine.choose(state, approach)
                }
                event == "hangup" -> GameEngine.hangUp(state)
                event.startsWith("quiz:") -> GameEngine.answerQuiz(state, event.removePrefix("quiz:").toIntOrNull() ?: return null)
                event == "next" -> GameEngine.nextCall(state)
                else -> return null
            }
            if (next == state) return null
            state = next
        }
        return state
    }
}
