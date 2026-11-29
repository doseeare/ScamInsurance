package kg.doseeare.si

import androidx.lifecycle.ViewModelStore
import kg.doseeare.si.game.*
import kg.doseeare.si.presentation.GameViewModel
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import kotlin.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class CustomMessageViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val owners = mutableListOf<ViewModelStore>()
    @BeforeTest fun prepare() { Dispatchers.setMain(dispatcher) }
    @AfterTest fun finish() { owners.forEach { it.clear() }; Dispatchers.resetMain() }
    private fun own(vm: GameViewModel) { owners += ViewModelStore().also { it.put("game", vm) } }
    private val dialogue = object : NpcDialogueProvider {
        override suspend fun generate(request: DialogueRequest) = GeneratedTurn(fixtureContent(), "ON_DEVICE", "npc")
    }
    @Test fun judgeRetryAndNpcRetryDoNotScoreOrSendTwice() = runTest(dispatcher) {
        val saves = MemorySessionStore(acceptFixture(freshCall()))
        var judgeFails = true; var npcFails = true; var evaluations = 0
        val vm = GameViewModel(saves, object : NpcDialogueProvider {
            override suspend fun generate(request: DialogueRequest): GeneratedTurn { if (npcFails) error("offline"); return dialogue.generate(request) }
        }, object : ReplyEvaluator {
            override suspend fun evaluate(state: GameState, text: String): EvaluatedReply {
                evaluations++; assertEquals(state, saves.saved)
                if (judgeFails) error("offline")
                return reviewed()
            }
        }); own(vm)
        vm.sendMessage("call-one:0", "Your garden deserves protection.")
        vm.sendMessage("call-one:0", "Duplicate tap"); advanceUntilIdle()
        assertEquals(0, saves.saved?.balance); assertEquals(1, evaluations)
        assertNotNull(saves.saved?.pendingEvaluation)
        judgeFails = false; vm.retry(); advanceUntilIdle()
        assertEquals(3, saves.saved?.balance); assertEquals(1, saves.saved?.turn)
        assertEquals(2, evaluations); assertNotNull(saves.saved?.pending); assertNull(saves.saved?.pendingEvaluation)
        npcFails = false; vm.retry(); advanceUntilIdle()
        assertEquals(2, evaluations); assertEquals(3, saves.saved?.balance)
        assertEquals(1, saves.saved?.history?.count { it.answer != null })
    }
    @Test fun savedPendingMessageResumesTheJudgeBeforeNpcGeneration() = runTest(dispatcher) {
        val ready = acceptFixture(freshCall())
        val waiting = GameEngine.submitCustom(ready, ready.choiceTurnId, "Your garden needs protection.", "j")
        val saves = MemorySessionStore(waiting)
        val vm = GameViewModel(saves, dialogue, object : ReplyEvaluator {
            override suspend fun evaluate(state: GameState, text: String): EvaluatedReply { assertEquals(waiting, state); return reviewed(-2) }
        }); own(vm)
        vm.resume(); advanceUntilIdle()
        assertEquals(-2, saves.saved?.balance); assertEquals(1, saves.saved?.turn)
        assertEquals("Your garden needs protection.", saves.saved?.history?.first()?.answer?.text)
    }
    @Test fun staleJudgementCannotScoreAReplacementCall() = runTest(dispatcher) {
        val gate = CompletableDeferred<EvaluatedReply>()
        val vm = GameViewModel(MemorySessionStore(acceptFixture(freshCall())), dialogue, object : ReplyEvaluator {
            override suspend fun evaluate(state: GameState, text: String) = withContext(NonCancellable) { gate.await() }
        }); own(vm)
        vm.sendMessage("call-one:0", "Your garden needs protection."); runCurrent()
        vm.newCall(); runCurrent(); val newId = vm.state.value.game?.callId
        gate.complete(reviewed(5)); advanceUntilIdle()
        assertEquals(newId, vm.state.value.game?.callId)
        assertEquals(0, vm.state.value.game?.balance); assertEquals(0, vm.state.value.game?.turn)
    }
    @Test fun saveFailurePreventsTheJudgeFromRunning() = runTest(dispatcher) {
        val saves = MemorySessionStore(acceptFixture(freshCall())).apply { failSave = true }
        var evaluations = 0
        val vm = GameViewModel(saves, dialogue, object : ReplyEvaluator {
            override suspend fun evaluate(state: GameState, text: String): EvaluatedReply { evaluations++; return reviewed() }
        }); own(vm)
        vm.sendMessage("call-one:0", "Your garden needs protection."); advanceUntilIdle()
        assertEquals(0, evaluations); assertNull(saves.saved?.pendingEvaluation); assertEquals(0, saves.saved?.balance)
    }
}
