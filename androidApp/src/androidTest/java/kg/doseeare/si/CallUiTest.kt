package kg.doseeare.si

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import kg.doseeare.si.game.*
import kg.doseeare.si.ui.ScamInsuranceApp
import kg.doseeare.si.ui.theme.ScamInsuranceTheme
import kg.doseeare.si.presentation.*
import org.junit.*
import org.koin.compose.KoinIsolatedContext
import org.koin.core.KoinApplication
import org.koin.dsl.*
import org.koin.core.module.dsl.viewModel

class CallUiTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var container: KoinApplication
    @Volatile private var saved: GameState? = null
    @After fun close() { container.close() }
    @Before fun setup() {
        val saves = object : GameSessionStore {
            var value: GameState? = null
            override fun load() = SessionLoad(value)
            override fun save(session: GameState) { value = session; saved = session }
            override fun reset() { value = null }
        }
        container = koinApplication { modules(module {
            single<GameSessionStore> { saves }
            single<NpcDialogueProvider> { object : NpcDialogueProvider {
                override suspend fun generate(request: DialogueRequest) = GeneratedTurn(DialogueContent("Generated test reply", if (request.state.status == CallStatus.ACTIVE) listOf(
                    PlayerChoice("one", "A considered answer for you", 5), PlayerChoice("two", "An impatient answer for you", -5), PlayerChoice("three", "A neutral question for you", 0),
                ) else emptyList()), "ON_DEVICE", "fixture")
            } }
            single<ReplyEvaluator> { object : ReplyEvaluator {
                override suspend fun evaluate(state: GameState, text: String) = EvaluatedReply(3, ReplyReview("Your reply addresses the customer's concern.", "IN_CLOUD", "test-judge"))
            } }
            viewModel { GameViewModel(get(), get(), get()) }
            single<OfflineModelDiagnostics> { object : OfflineModelDiagnostics {
                override suspend fun inspectModels() = emptyList<LocalModelInfo>()
                override suspend fun downloadModel(variant: LocalModelVariant, progress: (String) -> Unit) = Unit
                override suspend fun testLocalModel(variant: LocalModelVariant, progress: (String) -> Unit) = LocalTestResult(variant, false)
            } }
            viewModel { OfflineDiagnosticsViewModel(get()) }
        }) }
        compose.setContent { KoinIsolatedContext(container) { ScamInsuranceTheme { ScamInsuranceApp() } } }
    }
    @Test fun materialCallHidesScoresAndCanReachSale() {
        compose.onNodeWithText("Start video call").performScrollTo().performClick()
        repeat(3) { turn ->
            compose.onNodeWithText("+5").assertDoesNotExist()
            compose.onNode(hasTestTag("Suggested reply") and hasText("A considered answer for you")).performScrollTo().performClick()
            compose.waitUntil { saved?.turn == turn + 1 && saved?.pending == null }
        }
        compose.onNodeWithText("Insurance sold!").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Final trust: 15   ·   Replies: 3").assertExists()
    }

    @Test fun scrollingDocksCallerAndReturnsItToItsOriginalPlace() {
        compose.onNodeWithText("Start video call").performScrollTo().performClick()
        compose.onNodeWithTag("Inline caller").performScrollTo()
        compose.onNodeWithTag("Inline caller").assertIsDisplayed()
        compose.onNodeWithTag("Floating caller").assertDoesNotExist()
        compose.onAllNodesWithTag("Suggested reply").onFirst().performClick()
        compose.waitUntil { saved?.turn == 1 && saved?.pending == null }
        compose.onNodeWithTag("Chat history").performScrollTo()
        compose.onNodeWithTag("Floating caller").assertIsDisplayed()

        compose.onNodeWithTag("Inline caller").performScrollTo()
        compose.onNodeWithTag("Floating caller").assertDoesNotExist()
        compose.onNodeWithTag("Inline caller").assertIsDisplayed()

        compose.onNodeWithTag("Chat history").performScrollTo()
        compose.onNodeWithTag("Floating caller").performClick()
        compose.onNodeWithTag("Floating caller").assertDoesNotExist()
        compose.onNodeWithTag("Inline caller").assertIsDisplayed()
    }
    @Test fun customMessageIsJudgedAndKeptInTheChat() {
        compose.onNodeWithText("Start video call").performScrollTo().performClick()
        compose.onNodeWithTag("Message input").performTextInput("Your imaginary policy could protect the garden.")
        compose.onNodeWithTag("Send message").performClick()
        compose.onNodeWithText("Your imaginary policy could protect the garden.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("AI judge · +3").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Your reply addresses the customer's concern.").assertExists()
        compose.onAllNodesWithText("Generated test reply").assertCountEquals(2)
        compose.onNodeWithTag("Message input").assertIsEnabled()
    }
}
