package kg.doseeare.si.game

import kotlinx.serialization.Serializable
import kotlin.random.Random

@Serializable enum class CallStatus { ACTIVE, SOLD, EXPOSED, EXPIRED, ENDED }
enum class CallPhase { OPENING, CHOOSING, EVALUATING, RESPONDING, FINISHED }
@Serializable enum class Reaction { POSITIVE, NEUTRAL, NEGATIVE }
@Serializable data class Caller(val id: String, val name: String, val occupation: String, val traits: String, val insurance: String)
@Serializable data class AvatarSpec(val seed: Int, val skin: Int, val clothing: Int, val hair: Int, val hairstyle: Int, val backdrop: Int) {
    companion object {
        fun fromSeed(seed: Int): AvatarSpec = Random(seed).run { AvatarSpec(seed, nextInt(6), nextInt(6), nextInt(5), nextInt(5), nextInt(4)) }
    }
}
@Serializable data class ReplyReview(val feedback: String, val source: String, val modelName: String)
@Serializable data class PlayerChoice(val id: String, val text: String, val score: Int, val review: ReplyReview? = null)
@Serializable data class DialogueContent(val npcText: String, val choices: List<PlayerChoice>)
data class GeneratedTurn(val content: DialogueContent, val source: String, val modelName: String)
@Serializable data class Exchange(val npcText: String, val source: String, val modelName: String, val answer: PlayerChoice? = null)
@Serializable data class PendingReply(val id: String, val turn: Int)
@Serializable data class PendingEvaluation(val id: String, val turnId: String, val text: String)
@Serializable data class GameState(
    val callId: String, val caller: Caller, val avatar: AvatarSpec,
    val balance: Int = 0, val turn: Int = 0, val status: CallStatus = CallStatus.ACTIVE,
    val reaction: Reaction = Reaction.NEUTRAL, val history: List<Exchange> = emptyList(),
    val choices: List<PlayerChoice> = emptyList(), val pending: PendingReply? = null,
    val pendingEvaluation: PendingEvaluation? = null,
) {
    val choiceTurnId: String get() = "$callId:$turn"
    val phase: CallPhase get() = when {
        pendingEvaluation != null -> CallPhase.EVALUATING
        pending != null && history.isEmpty() -> CallPhase.OPENING
        pending != null -> CallPhase.RESPONDING
        status == CallStatus.ACTIVE -> CallPhase.CHOOSING
        else -> CallPhase.FINISHED
    }
}
fun newGameId(): String = Random.nextLong().toString(16) + Random.nextLong().toString(16)

/** Pure transitions: model output cannot determine an outcome or apply points. */
object GameEngine {
    const val TARGET = 15
    const val MAX_TURNS = 12
    fun newCall(caller: Caller, avatar: AvatarSpec, callId: String, requestId: String) =
        GameState(callId, caller, avatar, pending = PendingReply(requestId, 0))
    fun outcome(balance: Int, turn: Int): CallStatus = when {
        balance >= TARGET -> CallStatus.SOLD
        balance <= -TARGET -> CallStatus.EXPOSED
        turn >= MAX_TURNS -> CallStatus.EXPIRED
        else -> CallStatus.ACTIVE
    }
    fun choose(state: GameState, turnId: String, choiceId: String, requestId: String): GameState {
        if (state.phase != CallPhase.CHOOSING || turnId != state.choiceTurnId) return state
        val choice = state.choices.find { it.id == choiceId } ?: return state
        return applyAnswer(state, choice, requestId)
    }
    fun submitCustom(state: GameState, turnId: String, text: String, requestId: String): GameState {
        if (state.phase != CallPhase.CHOOSING || turnId != state.choiceTurnId) return state
        val message = text.trim()
        ReplyEvaluationContract.validateInput(message)
        return state.copy(pendingEvaluation = PendingEvaluation(requestId, turnId, message))
    }
    fun acceptEvaluation(state: GameState, evaluationId: String, evaluation: EvaluatedReply, requestId: String): GameState {
        val pending = state.pendingEvaluation ?: return state
        if (pending.id != evaluationId || pending.turnId != state.choiceTurnId) return state
        ReplyEvaluationContract.validate(evaluation)
        return applyAnswer(state.copy(pendingEvaluation = null), PlayerChoice(pending.id, pending.text, evaluation.score, evaluation.review), requestId)
    }
    private fun applyAnswer(state: GameState, choice: PlayerChoice, requestId: String): GameState {
        val last = state.history.lastOrNull() ?: return state
        if (last.answer != null) return state
        val balance = state.balance + choice.score
        val turn = state.turn + 1
        return state.copy(balance = balance, turn = turn, status = outcome(balance, turn), choices = emptyList(),
            reaction = when { choice.score > 0 -> Reaction.POSITIVE; choice.score < 0 -> Reaction.NEGATIVE; else -> Reaction.NEUTRAL },
            history = state.history.dropLast(1) + last.copy(answer = choice), pending = PendingReply(requestId, turn))
    }
    fun accept(state: GameState, requestId: String, reply: GeneratedTurn): GameState {
        val pending = state.pending ?: return state
        if (pending.id != requestId || pending.turn != state.turn) return state
        DialogueContract.validate(reply.content, state.status != CallStatus.ACTIVE)
        DialogueRoles.validate(reply.content)
        require(reply.source in setOf("ON_DEVICE", "IN_CLOUD"))
        return state.copy(pending = null, choices = reply.content.choices,
            history = state.history + Exchange(reply.content.npcText, reply.source, reply.modelName))
    }
    fun hangUp(state: GameState): GameState = if (state.status != CallStatus.ACTIVE) state else
        state.copy(status = CallStatus.ENDED, choices = emptyList(), pending = null, pendingEvaluation = null)
    /** Replace only the unanswered packet, preserving all accepted choices, points and the caller. */
    fun refreshCurrentDialogue(state: GameState, requestId: String): GameState =
        if (state.phase != CallPhase.CHOOSING || state.status != CallStatus.ACTIVE) state else
            state.copy(history = state.history.dropLast(1), choices = emptyList(), pending = PendingReply(requestId, state.turn))
    fun validateSaved(state: GameState) {
        require(state.callId.isNotBlank() && state.caller.id.isNotBlank())
        require(state.avatar == AvatarSpec.fromSeed(state.avatar.seed))
        val answers = state.history.mapNotNull { it.answer }
        require(state.turn in 0..MAX_TURNS && state.turn == answers.size)
        require(answers.all { it.score in -5..5 && it.text.isNotBlank() })
        require(state.balance == answers.sumOf { it.score })
        var replayedBalance = 0
        answers.forEachIndexed { index, answer ->
            require(outcome(replayedBalance, index) == CallStatus.ACTIVE)
            replayedBalance += answer.score
        }
        require(state.status == CallStatus.ENDED || state.status == outcome(state.balance, state.turn))
        if (state.status == CallStatus.ENDED) require(outcome(state.balance, state.turn) == CallStatus.ACTIVE)
        require(state.history.size <= state.turn + 1)
        state.history.forEach {
            require(it.npcText.isNotBlank() && it.npcText.length <= DialogueContract.MAX_NPC_LENGTH)
            DialogueContract.validateFictionalText(it.npcText)
            it.answer?.let { answer ->
                DialogueContract.validateFictionalText(answer.text)
                answer.review?.let { review ->
                    ReplyEvaluationContract.validateInput(answer.text)
                    ReplyEvaluationContract.validate(EvaluatedReply(answer.score, review))
                }
            }
            require(it.source in setOf("ON_DEVICE", "IN_CLOUD"))
        }
        require(state.pending == null || state.pendingEvaluation == null)
        state.pendingEvaluation?.let {
            require(state.status == CallStatus.ACTIVE && it.id.isNotBlank() && it.turnId == state.choiceTurnId)
            ReplyEvaluationContract.validateInput(it.text)
        }
        if (state.pending != null) {
            require(state.pending.id.isNotBlank() && state.pending.turn == state.turn)
            require(state.choices.isEmpty() && state.history.size == state.turn && state.status != CallStatus.ENDED)
        } else if (state.status == CallStatus.ACTIVE) {
            require(state.history.size == state.turn + 1 && state.history.last().answer == null)
            DialogueContract.validate(DialogueContent(state.history.last().npcText, state.choices), false)
        } else {
            require(state.choices.isEmpty())
            if (state.status != CallStatus.ENDED) require(state.history.size == state.turn + 1 && state.history.last().answer == null)
        }
    }
}
