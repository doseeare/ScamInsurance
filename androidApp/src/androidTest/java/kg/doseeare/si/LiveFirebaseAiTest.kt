package kg.doseeare.si

import android.util.Log
import androidx.activity.ComponentActivity
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.platform.app.InstrumentationRegistry
import kg.doseeare.si.ai.FirebaseNpcDialogueProvider
import kg.doseeare.si.ai.ValidatedDialogueProvider
import kg.doseeare.si.ai.ValidatedReplyEvaluator
import kg.doseeare.si.game.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.Rule

/** Opt-in live check: requires network and this installation's App Check registration. */
class LiveFirebaseAiTest {
    // AICore rejects inference from background-only instrumentation processes.
    @get:Rule val foreground = ActivityScenarioRule(ComponentActivity::class.java)
    @Test fun cloudReturnsAValidatedGameTurn(): Unit = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("liveFirebase") == "true")
        val call = GameEngine.newCall(CallerProfiles.all.first(), AvatarSpec.fromSeed(42), newGameId(), newGameId())
        val generator = FirebaseNpcDialogueProvider()
        val provider = ValidatedDialogueProvider(object : AiTextGenerator {
            override suspend fun generate(prompt: String, mode: GenerationMode) = generator.generate(prompt, GenerationMode.CLOUD_ONLY)
        })
        val reply = provider.generate(DialogueRequest(call))
        assertEquals("IN_CLOUD", reply.source)
        assertEquals(3, reply.content.choices.size)
        Log.i("ScamLiveAI", "Cloud game contract PASS: source=${reply.source}, model=${reply.modelName}, choices=${reply.content.choices.size}")
    }

    @Test fun hybridKeepsRolesAcrossOpeningAndFollowUp(): Unit = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("liveFirebase") == "true")
        val generator = FirebaseNpcDialogueProvider()
        assumeTrue("On-device role check needs an available Nano model",
            generator.inspectModels().any { it.availability == LocalModelAvailability.AVAILABLE })
        val sources = mutableListOf<String>()
        val provider = ValidatedDialogueProvider(object : AiTextGenerator {
            override suspend fun generate(prompt: String, mode: GenerationMode): AiTextResult {
                val raw = generator.generate(prompt, mode)
                Log.i("ScamLiveAI", "Role check raw: mode=$mode, source=${raw.source}, text=${raw.text.take(1800)}")
                return raw
            }
        })
        for (caller in CallerProfiles.all) {
            var call = GameEngine.newCall(caller, AvatarSpec.fromSeed(42), newGameId(), newGameId())
            repeat(2) { turn ->
                val reply = provider.generate(DialogueRequest(call))
                sources += reply.source
                DialogueRoles.validate(reply.content)
                call = GameEngine.accept(call, requireNotNull(call.pending).id, reply)
                Log.i("ScamLiveAI", "Roles PASS: caller=${caller.name}, turn=$turn, source=${reply.source}, npc=${reply.content.npcText}")
                if (turn == 0) call = GameEngine.choose(call, call.choiceTurnId, call.choices.first { it.score > 0 }.id, newGameId())
            }
        }
        assertTrue("Expected this eligible device to exercise the on-device path", sources.contains("ON_DEVICE"))
    }
    @Test fun customMessageReceivesIndependentJudgementThenNpcReply(): Unit = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("liveFirebase") == "true")
        val generator = FirebaseNpcDialogueProvider()
        val dialogue = ValidatedDialogueProvider(generator)
        var call = GameEngine.newCall(CallerProfiles.all.first(), AvatarSpec.fromSeed(42), newGameId(), newGameId())
        val opening = dialogue.generate(DialogueRequest(call))
        Log.i("ScamLiveAI", "Custom test: opening received, requesting Gemini 3.5 Flash-Lite judge")
        call = GameEngine.accept(call, requireNotNull(call.pending).id, opening)
        val message = "Your stage memories deserve protection; this policy covers lunar damage to your home."
        call = GameEngine.submitCustom(call, call.choiceTurnId, message, "live-judge")
        val evaluation = ValidatedReplyEvaluator(generator).evaluate(call, message)
        Log.i("ScamLiveAI", "Custom test: judge received score=${evaluation.score}, requesting NPC reaction")
        assertEquals("gemini-3.5-flash-lite", evaluation.review.modelName)
        assertEquals("IN_CLOUD", evaluation.review.source)
        call = GameEngine.acceptEvaluation(call, "live-judge", evaluation, "live-reaction")
        assertEquals(evaluation.score, call.balance)
        assertEquals(1, call.turn)
        val reaction = dialogue.generate(DialogueRequest(call))
        call = GameEngine.accept(call, "live-reaction", reaction)
        GameEngine.validateSaved(call)
        Log.i("ScamLiveAI", "Custom message PASS: judge=${evaluation.review.modelName}, score=${evaluation.score}, feedback=${evaluation.review.feedback}, npcSource=${reaction.source}, npc=${reaction.content.npcText}")
    }
}
