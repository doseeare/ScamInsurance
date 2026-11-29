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
    @After fun close() { container.close() }
    @Before fun setup() {
        val saves = object : GameSessionStore {
            var value: GameState? = null
            override fun load() = SessionLoad(value)
            override fun save(session: GameState) { value = session }
            override fun reset() { value = null }
        }
        container = koinApplication { modules(module {
            single<GameSessionStore> { saves }
            single<NpcDialogueProvider> { object : NpcDialogueProvider {
                override suspend fun generate(request: DialogueRequest) = GeneratedTurn(DialogueContent("Generated test reply", if (request.state.status == CallStatus.ACTIVE) listOf(
                    PlayerChoice("one", "A considered answer", 5), PlayerChoice("two", "An impatient answer", -5), PlayerChoice("three", "A neutral question", 0),
                ) else emptyList()), "ON_DEVICE", "fixture")
            } }
            viewModel { GameViewModel(get(), get()) }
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
        repeat(3) {
            compose.onNodeWithText("Generated test reply").assertExists()
            compose.onNodeWithText("+5").assertDoesNotExist()
            compose.onNodeWithText("A considered answer").performScrollTo().performClick()
        }
        compose.onNodeWithText("Insurance sold!").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Final trust: 15   ·   Replies: 3").assertExists()
    }
}
