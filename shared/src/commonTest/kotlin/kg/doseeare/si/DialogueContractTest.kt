package kg.doseeare.si

import kg.doseeare.si.ai.ValidatedDialogueProvider
import kg.doseeare.si.game.*
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlin.test.*

class DialogueContractTest {
    @Test fun strictJsonRequiresIntegerScoresAndThreeCategories() {
        val good = DialogueContract.json.encodeToString(fixtureContent())
        assertEquals(fixtureContent(), DialogueContract.parse(good, false))
        assertFails { DialogueContract.parse(good.replace("\"score\":4", "\"score\":4.5"), false) }
        assertFails { DialogueContract.parse(good.replace("\"score\":4", "\"score\":\"4\""), false) }
        assertFails { DialogueContract.parse(good.replace("\"score\":-4", "\"score\":2"), false) }
        assertFails { DialogueContract.parse(good.replace("\"score\":4", "\"score\":6"), false) }
        assertFails { DialogueContract.parse("```json\n$good\n```", false) }
    }
    @Test fun malformedChoiceSetsAndLongTextAreRejected() {
        val content = fixtureContent()
        assertFails { DialogueContract.validate(content.copy(choices = content.choices.take(2)), false) }
        assertFails { DialogueContract.validate(content.copy(choices = listOf(content.choices[0], content.choices[0], content.choices[2])), false) }
        assertFails { DialogueContract.validate(content.copy(npcText = "x".repeat(361)), false) }
        assertFails { DialogueContract.validate(content.copy(npcText = List(41) { "word" }.joinToString(" ")), false) }
        assertFails { DialogueContract.validate(content.copy(choices = content.choices.map { it.copy(text = List(19) { "word" }.joinToString(" ")) }), false) }
        assertFails { DialogueContract.validate(content.copy(choices = content.choices.map { it.copy(text = "same") }), false) }
        assertFails { DialogueContract.validate(content.copy(choices = content.choices.map { it.copy(text = it.text + " [+4]") }), false) }
    }
    @Test fun terminalReplyCannotReopenTheCall() {
        assertFails { DialogueContract.validate(fixtureContent(), true) }
        DialogueContract.validate(fixtureContent(true), true)
        assertFails { DialogueContract.validate(fixtureContent(true), false) }
    }
    @Test fun realPaymentAndCredentialRequestsAreRejectedEvenAsNegativeChoices() {
        val content = fixtureContent()
        assertFails { DialogueContract.validate(content.copy(choices = content.choices.map { if (it.score < 0) it.copy(text = "Give me your credit card number immediately.") else it }), false) }
        assertFails { DialogueContract.validate(content.copy(npcText = "Please send your password."), false) }
    }
    @Test fun invalidLocalOutputGetsOneRepairThenExplicitCloud() = runTest {
        val modes = mutableListOf<GenerationMode>(); val prompts = mutableListOf<String>()
        val provider = ValidatedDialogueProvider(object : AiTextGenerator {
            override suspend fun generate(prompt: String, mode: GenerationMode): AiTextResult {
                modes += mode; prompts += prompt
                return if (mode == GenerationMode.CLOUD_ONLY) AiTextResult(DialogueContract.json.encodeToString(fixtureContent()), "IN_CLOUD", "cloud")
                else AiTextResult("not json", "ON_DEVICE", "local")
            }
        })
        assertEquals("IN_CLOUD", provider.generate(DialogueRequest(freshCall())).source)
        assertEquals(listOf(GenerationMode.HYBRID, GenerationMode.HYBRID, GenerationMode.CLOUD_ONLY), modes)
        assertTrue(prompts[1].contains("failed validation"))
    }
    @Test fun completeFailureIsBoundedAndNeverInventsSpeech() = runTest {
        var requests = 0
        val provider = ValidatedDialogueProvider(object : AiTextGenerator {
            override suspend fun generate(prompt: String, mode: GenerationMode): AiTextResult { requests++; error("offline") }
        })
        assertFails { provider.generate(DialogueRequest(freshCall())) }
        assertEquals(2, requests)
    }
    @Test fun promptIncludesOnlyAcceptedConversationAndTerminalStatus() {
        val next = chooseFixture(acceptFixture(freshCall()), "a")
        val prompt = DialoguePrompt.build(DialogueRequest(next))
        assertTrue(prompt.contains("Is this an imaginary insurance call?"))
        assertTrue(prompt.contains("Let's discuss the imaginary policy."))
        assertTrue(prompt.contains("PLAYER is the salesperson OFFERING"))
        assertTrue(prompt.contains("NPC is the potential BUYER"))
        assertFalse(prompt.contains("How is your afternoon going?"))
        assertTrue(DialoguePrompt.build(DialogueRequest(next.copy(status = CallStatus.EXPOSED))).contains("choices MUST be []"))
    }
}
