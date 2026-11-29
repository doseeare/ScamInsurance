package kg.doseeare.si.ai

import kg.doseeare.si.game.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout

/** Two hybrid attempts (one format repair), then explicit cloud. No authored fallback. */
class ValidatedDialogueProvider(private val generator: AiTextGenerator) : NpcDialogueProvider {
    override suspend fun generate(request: DialogueRequest): GeneratedTurn = withTimeout(180_000) {
        var repair: String? = null
        var failure: Exception? = null
        for (attempt in 0..2) {
            if (attempt == 1 && repair == null) continue
            try {
                val raw = generator.generate(DialoguePrompt.build(request, repair), if (attempt == 2) GenerationMode.CLOUD_ONLY else GenerationMode.HYBRID)
                require(raw.source in setOf("ON_DEVICE", "IN_CLOUD")) { "SDK inference source was not confirmed" }
                val content = try { DialogueContract.parse(raw.text, request.state.status != CallStatus.ACTIVE) }
                catch (invalid: Exception) { repair = invalid.message ?: "Invalid JSON contract"; throw invalid }
                return@withTimeout GeneratedTurn(content, raw.source, raw.modelName)
            } catch (timeout: TimeoutCancellationException) { failure = timeout; repair = null }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) { failure = error }
        }
        throw IllegalStateException("AI could not provide a valid turn. Retry the request.", failure)
    }
}
