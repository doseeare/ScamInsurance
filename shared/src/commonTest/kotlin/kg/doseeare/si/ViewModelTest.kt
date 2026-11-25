package kg.doseeare.si

import androidx.lifecycle.ViewModelStore
import kg.doseeare.si.game.*
import kg.doseeare.si.presentation.GameViewModel
import kg.doseeare.si.presentation.OfflineDiagnosticsViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.*
import kotlin.test.AfterTest
import kotlin.test.*
import kotlin.test.BeforeTest
import kotlin.test.Test

private class MemorySessionStore : GameSessionStore {
    var events = emptyList<String>()
    var lines = emptyMap<String, NpcLine>()
    override fun loadEvents() = events
    override fun save(events: List<String>) { this.events = events }
    override fun loadLines() = lines
    override fun saveLines(lines: Map<String, NpcLine>) { this.lines = lines }
    override fun reset() { events = emptyList(); lines = emptyMap() }
}

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val owners = mutableListOf<ViewModelStore>()
    @BeforeTest fun mainDispatcher() { Dispatchers.setMain(dispatcher) }
    @AfterTest fun cleanup() { owners.forEach { it.clear() }; Dispatchers.resetMain() }
    private fun own(vm: androidx.lifecycle.ViewModel) = ViewModelStore().also { it.put("test", vm); owners += it }

    @Test fun `busy game rejects duplicate input and saves a completed reply only once`() = runTest(dispatcher) {
        val saves = MemorySessionStore()
        val response = CompletableDeferred<NpcLine>()
        var calls = 0
        val provider = object : NpcDialogueProvider {
            override suspend fun generate(state: GameState, acceptedLines: Map<String, NpcLine>): NpcLine { calls++; return response.await() }
        }
        val vm = GameViewModel(saves, provider); own(vm)
        vm.send("choose:ASK"); vm.send("choose:BE_HONEST")
        runCurrent()
        assertEquals(1, calls)
        assertEquals(1, saves.events.size)
        assertTrue(vm.state.value.generating)
        response.complete(NpcLine("A real reply", "ON DEVICE")); advanceUntilIdle()
        assertEquals("A real reply", saves.lines["0:1"]?.text)
        assertFalse(vm.state.value.generating)
    }

    @Test fun `restored accepted dialogue is not generated again`() = runTest(dispatcher) {
        val saves = MemorySessionStore().apply {
            events = listOf("choose:ASK")
            lines = mapOf("0:1" to NpcLine("The original words", "ON DEVICE"))
        }
        val provider = object : NpcDialogueProvider {
            override suspend fun generate(state: GameState, acceptedLines: Map<String, NpcLine>): NpcLine = error("Must not regenerate")
        }
        val vm = GameViewModel(saves, provider); own(vm); advanceUntilIdle()
        assertEquals("The original words", vm.state.value.lines["0:1"]?.text)
        assertFalse(vm.state.value.generating)
    }

    @Test fun `reset cancels a pending request and cannot restore the old shift`() = runTest(dispatcher) {
        val saves = MemorySessionStore()
        val response = CompletableDeferred<NpcLine>()
        val provider = object : NpcDialogueProvider {
            override suspend fun generate(state: GameState, acceptedLines: Map<String, NpcLine>) = response.await()
        }
        val vm = GameViewModel(saves, provider); own(vm)
        vm.send("choose:ASK"); runCurrent(); vm.restart()
        response.complete(NpcLine("Old shift", "ON DEVICE")); advanceUntilIdle()
        assertEquals(GameState(), vm.state.value.game)
        assertTrue(saves.events.isEmpty()); assertTrue(saves.lines.isEmpty())
        assertFalse(vm.state.value.generating)
    }

    @Test fun `clearing game owner cancels work without persisting a fake fallback`() = runTest(dispatcher) {
        val saves = MemorySessionStore()
        val provider = object : NpcDialogueProvider {
            override suspend fun generate(state: GameState, acceptedLines: Map<String, NpcLine>): NpcLine { CompletableDeferred<Unit>().await(); error("unreachable") }
        }
        val vm = GameViewModel(saves, provider); val owner = own(vm)
        vm.send("choose:ASK"); runCurrent(); owner.clear(); advanceUntilIdle()
        assertTrue(saves.lines.isEmpty())
        assertEquals(listOf("choose:ASK"), saves.events)
    }

    @Test fun `failed AI request preserves playable authored fallback`() = runTest(dispatcher) {
        val saves = MemorySessionStore()
        val provider = object : NpcDialogueProvider {
            override suspend fun generate(state: GameState, acceptedLines: Map<String, NpcLine>): NpcLine = error("No service")
        }
        val vm = GameViewModel(saves, provider); own(vm)
        vm.send("choose:ASK"); advanceUntilIdle()
        assertEquals("STORY FALLBACK · AI UNAVAILABLE", saves.lines["0:1"]?.source)
        assertFalse(vm.state.value.generating)
    }

    @Test fun `leaving offline screen cancels diagnostics and releases the operation`() = runTest(dispatcher) {
        var cancelled = false
        val diagnostics = object : OfflineModelDiagnostics {
            override suspend fun inspectModels(): List<LocalModelInfo> = try { CompletableDeferred<List<LocalModelInfo>>().await() } finally { cancelled = true }
            override suspend fun downloadModel(variant: LocalModelVariant, progress: (String) -> Unit) = Unit
            override suspend fun testLocalModel(variant: LocalModelVariant, progress: (String) -> Unit) = LocalTestResult(variant, false)
        }
        val vm = OfflineDiagnosticsViewModel(diagnostics); val owner = own(vm)
        runCurrent(); assertTrue(vm.state.value.busy)
        owner.clear(); advanceUntilIdle()
        assertTrue(cancelled)
    }

    @Test fun `offline operation ignores duplicate taps and keeps verified result after refresh`() = runTest(dispatcher) {
        var tests = 0
        val reply = CompletableDeferred<LocalTestResult>()
        val diagnostics = object : OfflineModelDiagnostics {
            override suspend fun inspectModels() = listOf(LocalModelInfo(LocalModelVariant.STABLE, LocalModelAvailability.AVAILABLE, "nano-v4-fast"))
            override suspend fun downloadModel(variant: LocalModelVariant, progress: (String) -> Unit) = Unit
            override suspend fun testLocalModel(variant: LocalModelVariant, progress: (String) -> Unit): LocalTestResult { tests++; return reply.await() }
        }
        val vm = OfflineDiagnosticsViewModel(diagnostics); own(vm); advanceUntilIdle()
        vm.test(LocalModelVariant.STABLE); vm.test(LocalModelVariant.STABLE); runCurrent()
        assertEquals(1, tests)
        reply.complete(LocalTestResult(LocalModelVariant.STABLE, true, "Blue", "ON_DEVICE", "nano-v4-fast")); advanceUntilIdle()
        vm.refresh(); advanceUntilIdle()
        assertEquals("ON_DEVICE", vm.state.value.result?.source)
        assertFalse(vm.state.value.busy)
    }
}
