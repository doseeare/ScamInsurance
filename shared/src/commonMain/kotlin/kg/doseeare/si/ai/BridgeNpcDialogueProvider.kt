package kg.doseeare.si.ai

import kg.doseeare.si.game.*
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.*
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.time.TimeSource

interface AiBridge {
    fun request(requestJson: String, completion: (String) -> Unit): String
    fun cancel(requestId: String)
}
class BridgeNpcDialogueProvider(private val bridge: AiBridge) : NpcDialogueProvider, OfflineModelDiagnostics, ReplyEvaluator {
    private val generator = object : AiTextGenerator {
        override suspend fun generate(prompt: String, mode: GenerationMode): AiTextResult {
            val result = request("generate", prompt, mode.name)
            return AiTextResult(result.getValue("text").jsonPrimitive.content,
                result.getValue("source").jsonPrimitive.content, result["modelName"]?.jsonPrimitive?.contentOrNull.orEmpty())
        }
    }
    private val dialogue = ValidatedDialogueProvider(generator)
    private val judge = ValidatedReplyEvaluator(generator)
    private suspend fun request(operation: String, prompt: String? = null, mode: String = "HYBRID"): JsonObject = withTimeout(if (operation == "generate") 55_000 else 120_000) {
        val input = buildJsonObject { put("operation", operation); put("mode", mode); prompt?.let { put("prompt", it) } }.toString()
        val raw = suspendCancellableCoroutine<JsonObject> { continuation ->
            val id = bridge.request(input) { response ->
                if (continuation.isActive) runCatching { Json.parseToJsonElement(response).jsonObject }
                    .onSuccess { continuation.resume(it) }.onFailure { continuation.resumeWithException(it) }
            }
            continuation.invokeOnCancellation { bridge.cancel(id) }
        }
        raw["error"]?.jsonPrimitive?.contentOrNull?.let { error(it) }
        raw
    }
    override suspend fun generate(request: DialogueRequest) = dialogue.generate(request)
    override suspend fun evaluate(state: GameState, text: String) = judge.evaluate(state, text)
    override suspend fun inspectModels(): List<LocalModelInfo> {
        val result = request("inspect")
        return listOf(LocalModelInfo(LocalModelVariant.STABLE,
            LocalModelAvailability.valueOf(result.getValue("availability").jsonPrimitive.content),
            result["modelName"]?.jsonPrimitive?.contentOrNull, result["detail"]?.jsonPrimitive?.contentOrNull))
    }
    override suspend fun downloadModel(variant: LocalModelVariant, progress: (String) -> Unit) {
        require(variant == LocalModelVariant.STABLE); progress("Preparing the device model…"); request("download")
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
