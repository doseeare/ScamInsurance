package kg.doseeare.si

import androidx.lifecycle.ViewModelStore
import kg.doseeare.si.game.*
import kg.doseeare.si.presentation.GameViewModel
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import kotlin.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val owners = mutableListOf<ViewModelStore>()
    @BeforeTest fun prepare() { Dispatchers.setMain(dispatcher) }
    @AfterTest fun finish() { owners.forEach { it.clear() }; Dispatchers.resetMain() }
    private fun own(vm: GameViewModel) = ViewModelStore().also { it.put("game", vm); owners += it }
    private val judge = object : ReplyEvaluator {
        override suspend fun evaluate(state: GameState, text: String) = EvaluatedReply(3, ReplyReview("Addresses the customer's concern.", "IN_CLOUD", "test-judge"))
    }
    private fun createVm(saves: GameSessionStore, dialogue: NpcDialogueProvider) = GameViewModel(saves, dialogue, judge)
    private val success = object : NpcDialogueProvider {
        override suspend fun generate(request: DialogueRequest) = GeneratedTurn(fixtureContent(request.state.status != CallStatus.ACTIVE), "ON_DEVICE", "test-model")
    }
    @Test fun failedRequestAndRetryDoNotApplyPointsTwice() = runTest(dispatcher) {
        val saves = MemorySessionStore(acceptFixture(freshCall())); var fail = true
        val vm = createVm(saves, object : NpcDialogueProvider {
            override suspend fun generate(request: DialogueRequest): GeneratedTurn { if (fail) error("no model"); return success.generate(request) }
        }); own(vm)
        vm.choose("call-one:0", "a"); advanceUntilIdle()
        assertEquals(4, saves.saved?.balance); assertEquals(1, saves.saved?.turn)
        assertNotNull(vm.state.value.error); assertNotNull(saves.saved?.pending)
        fail = false; vm.retry(); advanceUntilIdle()
        assertEquals(4, vm.state.value.game?.balance); assertNull(vm.state.value.game?.pending)
        assertEquals(2, vm.state.value.game?.history?.size)
    }
    @Test fun unfinishedRequestRestoresWithoutRepeatingTheChoice() = runTest(dispatcher) {
        val pending = chooseFixture(acceptFixture(freshCall()), "a")
        val vm = createVm(MemorySessionStore(pending), success); own(vm)
        vm.resume(); advanceUntilIdle()
        assertEquals(4, vm.state.value.game?.balance); assertEquals(1, vm.state.value.game?.turn)
        assertEquals(CallPhase.CHOOSING, vm.state.value.game?.phase)
    }
    @Test fun lateReplyFromReplacedCallIsIgnoredEvenIfTransportCannotCancel() = runTest(dispatcher) {
        val deferred = CompletableDeferred<GeneratedTurn>(); var requests = 0
        val vm = createVm(MemorySessionStore(freshCall()), object : NpcDialogueProvider {
            override suspend fun generate(request: DialogueRequest): GeneratedTurn {
                requests++
                return if (requests == 1) withContext(NonCancellable) { deferred.await() } else success.generate(request)
            }
        }); own(vm)
        vm.resume(); runCurrent(); vm.newCall(); runCurrent()
        val id = vm.state.value.game?.callId
        deferred.complete(GeneratedTurn(fixtureContent().copy(npcText = "Stale reply"), "ON_DEVICE", "test")); advanceUntilIdle()
        assertEquals(id, vm.state.value.game?.callId)
        assertFalse(vm.state.value.game!!.history.any { it.npcText == "Stale reply" })
    }
    @Test fun duplicateTapsAndFailedSaveDoNotChangeBalance() = runTest(dispatcher) {
        val saves = MemorySessionStore(acceptFixture(freshCall())); val gate = CompletableDeferred<GeneratedTurn>()
        val vm = createVm(saves, object : NpcDialogueProvider { override suspend fun generate(request: DialogueRequest) = gate.await() }); own(vm)
        saves.failSave = true; vm.choose("call-one:0", "a")
        assertEquals(0, vm.state.value.game?.balance)
        saves.failSave = false; vm.choose("call-one:0", "a"); vm.choose("call-one:0", "b"); runCurrent()
        assertEquals(4, saves.saved?.balance)
        gate.complete(success.generate(DialogueRequest(saves.saved!!))); advanceUntilIdle()
        assertEquals(4, vm.state.value.game?.balance)
    }
    @Test fun clearingOwnerCancelsRequestWithoutPersistingInventedReply() = runTest(dispatcher) {
        var cancelled = false
        val saves = MemorySessionStore(freshCall())
        val vm = createVm(saves, object : NpcDialogueProvider {
            override suspend fun generate(request: DialogueRequest): GeneratedTurn = try { awaitCancellation() } finally { cancelled = true }
        }); val owner = own(vm)
        vm.resume(); runCurrent(); owner.clear(); advanceUntilIdle()
        assertTrue(cancelled); assertTrue(saves.saved!!.history.isEmpty()); assertNotNull(saves.saved?.pending)
    }
    @Test fun savedRoleReversalRegeneratesOnlyTheUnansweredPacket() = runTest(dispatcher) {
        val original = acceptFixture(chooseFixture(acceptFixture(freshCall()), "a"))
        val mistaken = original.copy(history = original.history.dropLast(1) + original.history.last().copy(npcText = "I'm ready to discuss your unique needs."))
        val saves = MemorySessionStore(mistaken)
        val vm = createVm(saves, object : NpcDialogueProvider {
            override suspend fun generate(request: DialogueRequest): GeneratedTurn {
                assertEquals(original.callId, request.state.callId)
                assertEquals(original.avatar, request.state.avatar)
                assertEquals(4, request.state.balance)
                assertEquals(1, request.state.turn)
                assertEquals(original.history.dropLast(1), request.state.history)
                assertEquals(request.state, saves.saved)
                return success.generate(request)
            }
        }); own(vm)
        vm.resume(); advanceUntilIdle()
        assertEquals(4, saves.saved?.balance)
        assertEquals(1, saves.saved?.turn)
        assertEquals(original.caller, saves.saved?.caller)
        assertEquals(fixtureContent().npcText, saves.saved?.history?.last()?.npcText)
        assertEquals(CallPhase.CHOOSING, saves.saved?.phase)
    }
}
