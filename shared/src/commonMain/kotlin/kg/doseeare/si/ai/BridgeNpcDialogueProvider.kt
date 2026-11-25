package kg.doseeare.si.ai

import kg.doseeare.si.game.*
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.*
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.time.TimeSource

/** Small callback bridge to the official Firebase JS/Swift SDK; no networking or game logic in the UI. */
interface AiBridge {
    fun request(requestJson: String, completion: (String) -> Unit): String
    fun cancel(requestId: String)
}

class BridgeNpcDialogueProvider(private val bridge: AiBridge) : NpcDialogueProvider, OfflineModelDiagnostics {
    private suspend fun request(operation: String, prompt: String? = null): JsonObject = withTimeout(120_000) {
        val input = buildJsonObject { put("operation", operation); prompt?.let { put("prompt", it) } }.toString()
        val raw = suspendCancellableCoroutine<JsonObject> { continuation ->
            val id = bridge.request(input) { response ->
                if (continuation.isActive) {
                    runCatching { Json.parseToJsonElement(response).jsonObject }
                        .onSuccess { continuation.resume(it) }
                        .onFailure { continuation.resumeWithException(it) }
                }
            }
            continuation.invokeOnCancellation { bridge.cancel(id) }
        }
        raw["error"]?.jsonPrimitive?.contentOrNull?.let { error(it) }
        raw
    }
    override suspend fun generate(state: GameState, acceptedLines: Map<String, NpcLine>): NpcLine {
        val result = request("generate", DialoguePrompt.build(state, acceptedLines))
        val text = result.getValue("text").jsonPrimitive.content.trim()
        require(text.isNotBlank() && text.length <= 700) { "Invalid NPC response" }
        return NpcLine(text, result.getValue("source").jsonPrimitive.content)
    }
    override suspend fun inspectModels(): List<LocalModelInfo> {
        val result = request("inspect")
        return listOf(LocalModelInfo(
            LocalModelVariant.STABLE,
            LocalModelAvailability.valueOf(result.getValue("availability").jsonPrimitive.content),
            result["modelName"]?.jsonPrimitive?.contentOrNull,
            result["detail"]?.jsonPrimitive?.contentOrNull,
        ))
    }
    override suspend fun downloadModel(variant: LocalModelVariant, progress: (String) -> Unit) {
        require(variant == LocalModelVariant.STABLE)
        progress("Preparing the device model…")
        request("download")
    }
    override suspend fun testLocalModel(variant: LocalModelVariant, progress: (String) -> Unit): LocalTestResult {
        require(variant == LocalModelVariant.STABLE)
        val started = TimeSource.Monotonic.markNow()
        progress("Running through Firebase AI Logic with cloud inference disabled…")
        val result = request("test", "Reply with one short English sentence: what colour is a clear daytime sky?")
        val source = result.getValue("source").jsonPrimitive.content
        val text = result.getValue("text").jsonPrimitive.content.trim()
        check(source == "ON_DEVICE" && text.isNotBlank() && text.length <= 700) { "Local execution was not confirmed by the SDK" }
        return LocalTestResult(variant, true, text, source, result["modelName"]?.jsonPrimitive?.contentOrNull, started.elapsedNow().inWholeMilliseconds)
    }
}
