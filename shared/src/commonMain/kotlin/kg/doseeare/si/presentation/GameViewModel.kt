package kg.doseeare.si.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kg.doseeare.si.game.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.random.Random

data class GameUiState(val game: GameState? = null, val generating: Boolean = false, val confirmRestart: Boolean = false, val incompatibleSave: Boolean = false, val error: String? = null)
class GameViewModel(private val saves: GameSessionStore, private val dialogue: NpcDialogueProvider, private val evaluator: ReplyEvaluator) : ViewModel() {
    private val restored = runCatching { saves.load() }.getOrElse { SessionLoad(incompatible = true) }
    private val mutableState = MutableStateFlow(GameUiState(restored.session, incompatibleSave = restored.incompatible))
    val state = mutableState.asStateFlow()
    private var generation: Job? = null
    private var revision = 0
    fun resume() {
        val ui = mutableState.value
        if (ui.generating) return
        val game = ui.game
        if (game?.pendingEvaluation != null) { evaluatePending(); return }
        if (game?.phase == CallPhase.CHOOSING && runCatching {
            DialogueRoles.validate(DialogueContent(game.history.last().npcText, game.choices))
        }.isFailure) {
            if (!persist(GameEngine.refreshCurrentDialogue(game, newGameId()))) return
        }
        generatePending()
    }
    fun retry() = resume()
    fun requestRestart() { mutableState.update { it.copy(confirmRestart = true) } }
    fun dismissRestart() { mutableState.update { it.copy(confirmRestart = false) } }
    fun newCall() {
        revision++; generation?.cancel()
        val game = GameEngine.newCall(CallerProfiles.all.random(), AvatarSpec.fromSeed(Random.nextInt()), newGameId(), newGameId())
        if (persist(game)) { mutableState.update { it.copy(confirmRestart = false, incompatibleSave = false) }; generatePending() }
    }
    fun replaceIncompatibleSave() = newCall()
    fun choose(turnId: String, choiceId: String) {
        val ui = mutableState.value
        val game = ui.game ?: return
        if (ui.generating) return
        val updated = GameEngine.choose(game, turnId, choiceId, newGameId())
        if (updated != game && persist(updated)) generatePending()
    }
    fun sendMessage(turnId: String, text: String) {
        val ui = mutableState.value
        val game = ui.game ?: return
        if (ui.generating) return
        val updated = try { GameEngine.submitCustom(game, turnId, text, newGameId()) }
        catch (invalid: IllegalArgumentException) {
            mutableState.update { it.copy(error = invalid.message ?: "Check your message and try again.") }; return
        }
        if (updated != game && persist(updated)) evaluatePending()
    }
    fun hangUp() {
        val game = mutableState.value.game ?: return
        if (game.status != CallStatus.ACTIVE) return
        revision++; generation?.cancel(); persist(GameEngine.hangUp(game))
    }
    fun cancelGeneration() {
        revision++; generation?.cancel()
        mutableState.update { it.copy(generating = false, error = "Request cancelled. Your call is saved; retry when ready.") }
    }
    private fun persist(game: GameState): Boolean = try {
        saves.save(game)
        mutableState.update { it.copy(game = game, generating = false, error = null) }
        true
    } catch (_: Exception) {
        mutableState.update { it.copy(error = "Could not save the turn. No new action was applied.", generating = false) }; false
    }
    private fun generatePending() {
        val ui = mutableState.value
        val snapshot = ui.game ?: return
        val pending = snapshot.pending ?: return
        if (ui.generating) return
        val ticket = ++revision
        mutableState.update { it.copy(generating = true, error = null) }
        generation = viewModelScope.launch {
            try {
                val generated = dialogue.generate(DialogueRequest(snapshot))
                if (ticket != revision || mutableState.value.game?.callId != snapshot.callId) return@launch
                val current = mutableState.value.game ?: return@launch
                val shuffled = generated.copy(content = generated.content.copy(choices = generated.content.choices.shuffled()))
                persist(GameEngine.accept(current, pending.id, shuffled))
            } catch (cancelled: CancellationException) {
                if (ticket == revision && cancelled is TimeoutCancellationException)
                    mutableState.update { it.copy(generating = false, error = "AI timed out. Your call is saved; try again.") }
                else throw cancelled
            } catch (_: Exception) {
                if (ticket == revision) mutableState.update { it.copy(generating = false, error = "Could not get a valid AI response. Check your connection or model availability, then retry.") }
            }
        }
    }
    private fun evaluatePending() {
        val ui = mutableState.value
        val snapshot = ui.game ?: return
        val pending = snapshot.pendingEvaluation ?: return
        if (ui.generating) return
        val ticket = ++revision
        mutableState.update { it.copy(generating = true, error = null) }
        generation = viewModelScope.launch {
            try {
                val evaluated = evaluator.evaluate(snapshot, pending.text)
                if (ticket != revision || mutableState.value.game?.pendingEvaluation?.id != pending.id) return@launch
                val current = mutableState.value.game ?: return@launch
                if (persist(GameEngine.acceptEvaluation(current, pending.id, evaluated, newGameId()))) generatePending()
            } catch (cancelled: CancellationException) {
                if (ticket == revision && cancelled is TimeoutCancellationException)
                    mutableState.update { it.copy(generating = false, error = "The AI judge timed out. Your message is saved; retry when ready.") }
                else throw cancelled
            } catch (_: Exception) {
                if (ticket == revision) mutableState.update { it.copy(generating = false, error = "The AI judge could not evaluate your message. No points were applied. Retry when ready.") }
            }
        }
    }
}
