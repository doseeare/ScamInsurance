package kg.doseeare.si.game

import kotlinx.serialization.json.*

data class DialogueRequest(val state: GameState)
interface NpcDialogueProvider { suspend fun generate(request: DialogueRequest): GeneratedTurn }
enum class GenerationMode { HYBRID, CLOUD_ONLY, JUDGE }
data class AiTextResult(val text: String, val source: String, val modelName: String)
interface AiTextGenerator { suspend fun generate(prompt: String, mode: GenerationMode): AiTextResult }

object DialogueContract {
    const val MAX_NPC_LENGTH = 360
    const val MAX_CHOICE_LENGTH = 140
    val json = Json { ignoreUnknownKeys = false; encodeDefaults = true }
    private val sensitiveSolicitation = Regex("\\b(credit|debit)\\s*card\\b|\\b(card|bank|account|passport|phone)\\s+(number|details)\\b|\\b(password|passcode|otp|social security|bank account|wire transfer|send money|pay now|pay immediately)\\b", RegexOption.IGNORE_CASE)
    fun validateFictionalText(text: String) {
        require(!sensitiveSolicitation.containsMatchIn(text)) { "Use only fictional insurance. No real payment, payment-card details, passwords or personal-data requests." }
    }
    fun parse(text: String, terminal: Boolean): DialogueContent {
        require(text.length <= 6000) { "Response is too long" }
        val root = json.parseToJsonElement(text.trim()).jsonObject
        root.getValue("choices").jsonArray.forEach { choice ->
            val score = choice.jsonObject.getValue("score").jsonPrimitive
            require(!score.isString && score.intOrNull != null) { "Scores must be JSON integers, not strings or decimals" }
        }
        return json.decodeFromString<DialogueContent>(text.trim()).also { validate(it, terminal); DialogueRoles.validate(it) }
    }
    fun validate(content: DialogueContent, terminal: Boolean) {
        require(content.npcText.isNotBlank() && content.npcText.length <= MAX_NPC_LENGTH && '\n' !in content.npcText) { "npcText must be one short paragraph, 1–360 characters" }
        validateFictionalText(content.npcText)
        require(wordCount(content.npcText) <= 40) { "npcText must contain at most 40 words" }
        if (terminal) { require(content.choices.isEmpty()) { "Finished calls must have choices: []" }; return }
        require(content.choices.size == 3) { "Exactly three choices are required" }
        require(content.choices.all { it.review == null }) { "NPC choices must not contain a judge review" }
        require(content.choices.map { it.id }.toSet().size == 3 && content.choices.all { it.id.matches(Regex("[a-zA-Z0-9_-]{1,20}")) }) { "Use unique short choice IDs" }
        require(content.choices.all { it.text.isNotBlank() && it.text.length <= MAX_CHOICE_LENGTH && '\n' !in it.text }) { "Choice text must be 1–140 characters" }
        content.choices.forEach { validateFictionalText(it.text) }
        require(content.choices.all { wordCount(it.text) <= 18 }) { "Choice text must contain at most 18 words" }
        require(content.choices.none { it.text.contains(Regex("[+-]\\s*[1-5]\\b|\\b(score|points|positive|negative|neutral)\\s*[:=]", RegexOption.IGNORE_CASE)) }) { "Do not expose hidden scores or categories in choice text" }
        require(content.choices.map { it.text.trim().lowercase() }.toSet().size == 3) { "Choices must be distinct" }
        val scores = content.choices.map { it.score }
        require(scores.count { it in 1..5 } == 1 && scores.count { it in -5..-1 } == 1 && scores.count { it == 0 } == 1) { "Exactly one score in 1..5, one in -5..-1, and one zero are required" }
    }
    private fun wordCount(text: String) = text.trim().split(Regex("\\s+")).size
}
