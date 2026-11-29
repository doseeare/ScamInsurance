package kg.doseeare.si.ai

import kg.doseeare.si.game.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeout

class ValidatedReplyEvaluator(private val generator: AiTextGenerator) : ReplyEvaluator {
    override suspend fun evaluate(state: GameState, text: String): EvaluatedReply = withTimeout(115_000) {
        ReplyEvaluationContract.validateInput(text)
        var failure: Exception? = null
        repeat(2) {
            try {
                val raw = generator.generate(ReplyEvaluationContract.prompt(state, text, failure?.message), GenerationMode.JUDGE)
                return@withTimeout ReplyEvaluationContract.parse(raw)
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) { failure = error }
        }
        throw IllegalStateException("The AI judge could not evaluate this message. Retry without changing points.", failure)
    }
}
