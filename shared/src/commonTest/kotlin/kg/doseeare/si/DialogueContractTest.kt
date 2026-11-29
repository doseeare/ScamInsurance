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
        assertTrue(prompt.contains("Let's discuss your imaginary policy."))
        assertTrue(prompt.contains("PLAYER is the salesperson OFFERING"))
        assertTrue(prompt.contains("NPC is the potential BUYER"))
        assertTrue(prompt.contains("CUSTOMER (Boris Semyonovich)"))
        assertTrue(prompt.contains("SALESPERSON (PLAYER)"))
        assertFalse(prompt.contains("How is your afternoon going?"))
        assertTrue(DialoguePrompt.build(DialogueRequest(next.copy(status = CallStatus.EXPOSED))).contains("choices MUST be []"))
    }
    @Test fun knownSellerNpcRepliesAndBuyerChoicesAreRejected() {
        val content = fixtureContent()
        listOf(
            "Hello. I'm ready to discuss your unique needs. Tell me about your baking endeavors.",
            "What kind of coverage are you looking for?",
            "Our premium coverage includes atmospheric moisture mitigation.",
            "I can offer you insurance against falling moons.",
        ).forEach { text ->
            assertFailsWith<IllegalArgumentException>(text) {
                DialogueContract.parse(DialogueContract.json.encodeToString(content.copy(npcText = text)), false)
            }
        }
        listOf("I want to buy this policy.", "Can you insure my tomatoes?", "I'm looking for insurance.", "I need coverage.",
            "Can you explain what exactly this policy entails?", "What exactly does this coverage entail for someone like me?",
            "Tell me more about the coverage details for such an unusual event.",
            "Tell me more about how this specifically helps an urban gardener manage cloud-related setbacks.",
            "I prefer to handle my own weather risks, not insurance.", "I don't want this policy.",
            "I'm not interested in theoretical models; I need something practical for my outdoor observations.",
            "That sounds vague. Can you tell me exactly what protection you offer?",
        ).forEach { text ->
            assertFailsWith<IllegalArgumentException>(text) {
                DialogueContract.parse(DialogueContract.json.encodeToString(content.copy(choices = content.choices.mapIndexed { i, choice -> if (i == 0) choice.copy(text = text) else choice })), false)
            }
        }
        DialogueRoles.validate(content.copy(npcText = "What kind of coverage are you offering? My tomatoes need sunlight.", choices = content.choices.mapIndexed { i, c ->
            if (i == 0) c.copy(text = "What kind of coverage are you looking for?") else c
        }))
        DialogueRoles.validate(content.copy(npcText = "I want to buy this imaginary policy.", choices = emptyList()))
    }
    @Test fun reversedLocalRolesTriggerARepairInsteadOfBeingShown() = runTest {
        val prompts = mutableListOf<String>()
        val provider = ValidatedDialogueProvider(object : AiTextGenerator {
            override suspend fun generate(prompt: String, mode: GenerationMode): AiTextResult {
                assertEquals(GenerationMode.HYBRID, mode)
                prompts += prompt
                val content = if (prompts.size == 1) fixtureContent().copy(npcText = "I'm ready to discuss your unique needs.") else fixtureContent()
                return AiTextResult(DialogueContract.json.encodeToString(content), "ON_DEVICE", "local")
            }
        })
        assertEquals(fixtureContent(), provider.generate(DialogueRequest(freshCall())).content)
        assertEquals(2, prompts.size)
        assertTrue(prompts[1].contains("Role reversal"))
    }
    @Test fun oldRoleMistakesAreNotReintroducedAsModelHistory() {
        val accepted = acceptFixture(freshCall())
        val mistaken = accepted.copy(history = accepted.history.map { it.copy(npcText = "I'm ready to discuss your unique needs.") })
        val prompt = DialoguePrompt.build(DialogueRequest(chooseFixture(mistaken, "a")))
        assertFalse(prompt.contains("I'm ready to discuss your unique needs."))
        assertTrue(prompt.contains("SALESPERSON (PLAYER)"))
        val chosen = chooseFixture(mistaken, "a")
        val badAnswer = "Can you insure my garden?"
        val contaminated = chosen.copy(history = chosen.history.map { it.copy(answer = it.answer?.copy(text = badAnswer)) })
        assertFalse(DialoguePrompt.build(DialogueRequest(contaminated)).contains(badAnswer))
    }
}
