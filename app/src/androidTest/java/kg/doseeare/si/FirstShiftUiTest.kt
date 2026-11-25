package kg.doseeare.si

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import kg.doseeare.si.game.*
import kg.doseeare.si.presentation.GameViewModel
import kg.doseeare.si.presentation.OfflineDiagnosticsViewModel
import org.koin.compose.KoinIsolatedContext
import org.koin.core.KoinApplication
import org.koin.dsl.koinApplication
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import kg.doseeare.si.ui.ScamInsuranceApp
import kg.doseeare.si.ui.theme.ScamInsuranceTheme
import org.junit.Before
import org.junit.After
import org.junit.Rule
import org.junit.Test

class FirstShiftUiTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var testKoin: KoinApplication

    @After fun closeTestContainer() { testKoin.close() }

    @Before fun startNewShift() {
        val saves = object : GameSessionStore {
            private var events = emptyList<String>()
            private var lines = emptyMap<String, NpcLine>()
            override fun loadEvents() = events
            override fun save(events: List<String>) { this.events = events }
            override fun loadLines() = lines
            override fun saveLines(lines: Map<String, NpcLine>) { this.lines = lines }
            override fun reset() { events = emptyList(); lines = emptyMap() }
        }
        val testModule = module {
            single<GameSessionStore> { saves }
            single<NpcDialogueProvider> { AuthoredDialogueProvider }
            viewModel { GameViewModel(get(), get()) }
            single<OfflineModelDiagnostics> {
                object : OfflineModelDiagnostics {
                    override suspend fun inspectModels() = listOf(LocalModelInfo(LocalModelVariant.STABLE, LocalModelAvailability.AVAILABLE, "test-local-model"))
                    override suspend fun downloadModel(variant: LocalModelVariant, progress: (String) -> Unit) = Unit
                    override suspend fun testLocalModel(variant: LocalModelVariant, progress: (String) -> Unit) = LocalTestResult(variant, true, "Test reply", "ON_DEVICE", "test-local-model")
                }
            }
            viewModel { OfflineDiagnosticsViewModel(get()) }
        }
        testKoin = koinApplication { modules(testModule) }
        compose.setContent {
            KoinIsolatedContext(testKoin) {
                ScamInsuranceTheme { ScamInsuranceApp() }
            }
        }
    }

    @Test fun playFirstCallAndAdvanceToDifferentCaller() {
        tap("Ask about the theatre")
        compose.onNodeWithText("Forty years on stage. Now my audience is a kettle. Tough crowd. Never applauds.").assertIsDisplayed()
        tap("02  DOSSIER")
        compose.onNodeWithText("You have spoken 1 time. Your words are recorded below.").performScrollTo().assertIsDisplayed()
        tap("01  LINE")
        tap("Say the policy sounds made up")
        tap("Wish him well and drop the pitch")
        tap("File the call report  →")
        tap("Look up the organisation himself")
        tap("Next caller  →")
        compose.onNodeWithText("Inga Volkova").assertIsDisplayed()
        compose.onNodeWithText("Sell a subscription to guaranteed sunshine.").assertIsDisplayed()
    }

    private fun tap(text: String) {
        val node = compose.onNodeWithText(text)
        if (text.startsWith("01 ") || text.startsWith("02 ")) node.performClick()
        else node.performScrollTo().performClick()
    }

    @Test fun voyagerReturnsToSelectedTabAndPreservesConversation() {
        tap("Ask about the theatre")
        tap("02  DOSSIER")
        compose.onNodeWithText("OFFLINE ↗").performClick()
        compose.onNodeWithText("Test STABLE locally").performScrollTo().performClick()
        compose.onNodeWithText("LOCAL TEST PASSED").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("← Back to game").performClick()
        compose.onNodeWithText("PERSONALITY").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("You have spoken 1 time. Your words are recorded below.").performScrollTo().assertIsDisplayed()
        tap("01  LINE")
        compose.onNodeWithText("Forty years on stage. Now my audience is a kettle. Tough crowd. Never applauds.").assertIsDisplayed()
    }
}
