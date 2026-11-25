package kg.doseeare.si

import kg.doseeare.si.ai.AiBridge
import kg.doseeare.si.ai.BridgeNpcDialogueProvider
import kg.doseeare.si.game.*
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.serialization.json.*
import kotlin.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class BridgeNpcDialogueProviderTest {
    private class Bridge : AiBridge {
        var input = ""
        var completion: ((String) -> Unit)? = null
        var cancelled = false
        override fun request(requestJson: String, completion: (String) -> Unit): String {
            input = requestJson; this.completion = completion; return "request-1"
        }
        override fun cancel(requestId: String) { cancelled = requestId == "request-1" }
    }
    @Test fun gameUsesSharedPromptAndPreservesSdkSource() = runTest {
        val bridge = Bridge(); val provider = BridgeNpcDialogueProvider(bridge)
        val state = GameEngine.choose(GameState(), Approach.ASK)
        val request = async { provider.generate(state, emptyMap()) }; runCurrent()
        val input = Json.parseToJsonElement(bridge.input).jsonObject
        assertEquals("generate", input.getValue("operation").jsonPrimitive.content)
        assertEquals(DialoguePrompt.build(state, emptyMap()), input.getValue("prompt").jsonPrimitive.content)
        bridge.completion!!("""{"text":"An answer","source":"ON_DEVICE"}""")
        assertEquals(NpcLine("An answer", "ON_DEVICE"), request.await())
    }
    @Test fun localTestCannotPassWithCloudResponse() = runTest {
        val bridge = Bridge(); val provider = BridgeNpcDialogueProvider(bridge)
        val request = async {
            assertFailsWith<IllegalStateException> { provider.testLocalModel(LocalModelVariant.STABLE) {} }
        }; runCurrent()
        bridge.completion!!("""{"text":"Blue","source":"IN_CLOUD"}""")
        request.await()
    }
    @Test fun cancellationReachesPlatformAndLateCallbacksAreIgnored() = runTest {
        val bridge = Bridge(); val provider = BridgeNpcDialogueProvider(bridge)
        val request = async { provider.inspectModels() }; runCurrent()
        request.cancel(); runCurrent()
        assertTrue(bridge.cancelled)
        bridge.completion!!("""{"availability":"AVAILABLE"}""")
        assertTrue(request.isCancelled)
    }
}
