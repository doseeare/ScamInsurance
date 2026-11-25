package kg.doseeare.si.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kg.doseeare.si.game.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

data class GameUiState(
    val game: GameState = GameState(),
    val lines: Map<String, NpcLine> = emptyMap(),
    val generating: Boolean = false,
    val confirmRestart: Boolean = false,
)

class GameViewModel(
    private val saves: GameSessionStore,
    private val dialogue: NpcDialogueProvider,
) : ViewModel() {
    private var events = saves.loadEvents()
    private val initialGame = GameJournal.replay(events) ?: GameState().also { events = emptyList() }
    private val mutableState = MutableStateFlow(GameUiState(initialGame, if (events.isEmpty()) emptyMap() else saves.loadLines()))
    val state = mutableState.asStateFlow()
    private var generation: Job? = null
    private var session = 0

    init { generateMissingReply() }

    fun send(event: String) {
        if (mutableState.value.generating) return
        val updated = events + event
        val game = GameJournal.replay(updated) ?: return
        saves.save(updated)
        events = updated
        mutableState.update { it.copy(game = game) }
        generateMissingReply()
    }

    fun requestRestart() { mutableState.update { it.copy(confirmRestart = true) } }
    fun dismissRestart() { mutableState.update { it.copy(confirmRestart = false) } }

    fun restart() {
        session++
        generation?.cancel()
        generation = null
        saves.reset()
        events = emptyList()
        mutableState.value = GameUiState()
    }

    private fun generateMissingReply() {
        val snapshot = mutableState.value
        val game = snapshot.game
        if (game.phase != Phase.CALL || game.turn == 0 || game.lineKey in snapshot.lines) return
        val currentSession = session
        mutableState.update { it.copy(generating = true) }
        generation = viewModelScope.launch {
            val line = try {
                withTimeout(150_000) { dialogue.generate(game, snapshot.lines) }
            } catch (_: TimeoutCancellationException) {
                AuthoredDialogueProvider.line(game).copy(source = "STORY FALLBACK · AI TIMED OUT")
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) {
                AuthoredDialogueProvider.line(game).copy(source = "STORY FALLBACK · AI UNAVAILABLE")
            }
            if (session == currentSession) {
                val accepted = mutableState.value.lines + (game.lineKey to line)
                saves.saveLines(accepted)
                mutableState.update { it.copy(lines = accepted, generating = false) }
            }
        }
    }
}
