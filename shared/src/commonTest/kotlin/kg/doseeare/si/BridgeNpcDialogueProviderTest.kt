package kg.doseeare.si

import kg.doseeare.si.ai.*
import kg.doseeare.si.game.*
import kotlinx.coroutines.async
import kotlinx.coroutines.test.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import kotlin.test.*

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class BridgeNpcDialogueProviderTest {
    private class Bridge : AiBridge {
        var input = ""
        lateinit var completion: (String) -> Unit
        val cancelled = mutableListOf<String>()
        override fun request(requestJson: String, completion: (String) -> Unit): String {
            input = requestJson; this.completion = completion; return "request-id"
        }
        override fun cancel(requestId: String) { cancelled += requestId }
        fun answer(text: String, source: String) = completion(buildJsonObject {
            put("text", text); put("source", source); put("modelName", "test-model")
        }.toString())
    }
    @Test fun generatedJsonCrossesBridgeAndIsValidated() = runTest {
        val bridge = Bridge(); val provider = BridgeNpcDialogueProvider(bridge)
        val response = async { provider.generate(DialogueRequest(freshCall())) }; runCurrent()
        assertEquals("HYBRID", Json.parseToJsonElement(bridge.input).jsonObject.getValue("mode").jsonPrimitive.content)
        bridge.answer(DialogueContract.json.encodeToString(fixtureContent()), "ON_DEVICE")
        assertEquals(fixtureContent(), response.await().content)
    }
    @Test fun transportFailureRequestsCloudExplicitly() = runTest {
        val bridge = Bridge(); val provider = BridgeNpcDialogueProvider(bridge)
        val response = async { provider.generate(DialogueRequest(freshCall())) }; runCurrent()
        bridge.completion("{\"error\":\"unavailable\"}"); runCurrent()
        assertEquals("CLOUD_ONLY", Json.parseToJsonElement(bridge.input).jsonObject.getValue("mode").jsonPrimitive.content)
        bridge.answer(DialogueContract.json.encodeToString(fixtureContent()), "IN_CLOUD")
        assertEquals("IN_CLOUD", response.await().source)
    }
    @Test fun cancellationReachesPlatformAndLateCallbackIsIgnored() = runTest {
        val bridge = Bridge(); val provider = BridgeNpcDialogueProvider(bridge)
        val response = async { provider.testLocalModel(LocalModelVariant.STABLE) {} }; runCurrent()
        response.cancel(); runCurrent()
        assertEquals(listOf("request-id"), bridge.cancelled)
        bridge.answer("Late reply", "ON_DEVICE"); runCurrent()
        assertTrue(response.isCancelled)
    }
    @Test fun strictLocalDiagnosticRejectsCloud() = runTest {
        val bridge = Bridge(); val provider = BridgeNpcDialogueProvider(bridge)
        val result = async { runCatching { provider.testLocalModel(LocalModelVariant.STABLE) {} } }; runCurrent()
        bridge.answer("The sky is blue.", "IN_CLOUD")
        assertTrue(result.await().isFailure)
    }
    @Test fun customReplyUsesTheIndependentJudgeBridgeMode() = runTest {
        val bridge = Bridge(); val provider = BridgeNpcDialogueProvider(bridge)
        val response = async { provider.evaluate(acceptFixture(freshCall()), "Your garden deserves protection.") }; runCurrent()
        assertEquals("JUDGE", Json.parseToJsonElement(bridge.input).jsonObject.getValue("mode").jsonPrimitive.content)
        bridge.answer("""{"score":3,"feedback":"Your reply addresses the concern."}""", "IN_CLOUD")
        assertEquals(3, response.await().score)
    }
}
