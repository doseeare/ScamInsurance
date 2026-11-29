package kg.doseeare.si

import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import kg.doseeare.si.ai.FirebaseNpcDialogueProvider
import kg.doseeare.si.game.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Opt-in live check: requires network and this installation's App Check registration. */
class LiveFirebaseAiTest {
    @Test fun cloudReturnsAValidatedGameTurn(): Unit = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("liveFirebase") == "true")
        val call = GameEngine.newCall(CallerProfiles.all.first(), AvatarSpec.fromSeed(42), newGameId(), newGameId())
        val raw = FirebaseNpcDialogueProvider().generate(DialoguePrompt.build(DialogueRequest(call)), GenerationMode.CLOUD_ONLY)
        assertEquals("IN_CLOUD", raw.source)
        val content = DialogueContract.parse(raw.text, terminal = false)
        assertEquals(3, content.choices.size)
        Log.i("ScamLiveAI", "Cloud game contract PASS: source=${raw.source}, model=${raw.modelName}, choices=${content.choices.size}")
    }
}
