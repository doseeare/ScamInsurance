package kg.doseeare.si.ui

import kg.doseeare.si.platform.PlatformBackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.uniqueScreenKey
import cafe.adriel.voyager.navigator.CurrentScreen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.CurrentTab
import cafe.adriel.voyager.navigator.tab.Tab
import cafe.adriel.voyager.navigator.tab.TabNavigator
import cafe.adriel.voyager.navigator.tab.TabOptions
import kg.doseeare.si.game.Phase
import kg.doseeare.si.presentation.GameUiState
import kg.doseeare.si.presentation.GameViewModel
import kg.doseeare.si.presentation.OfflineDiagnosticsViewModel
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ScamInsuranceApp() {
    Navigator(remember { DeskScreen() }) { CurrentScreen() }
}

private class DeskScreen : Screen {
    override val key = uniqueScreenKey
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = koinViewModel<GameViewModel>(viewModelStoreOwner = rememberViewModelStore())
        val ui by viewModel.state.collectAsStateWithLifecycle()
        TabNavigator(if (ui.game.phase == Phase.CALL) LineTab else ReportTab) { tabs ->
            var previousPhase by rememberSaveable { mutableStateOf(ui.game.phase) }
            var previousCaller by rememberSaveable { mutableStateOf(ui.game.callerIndex) }
            LaunchedEffect(ui.game.phase, ui.game.callerIndex) {
                if (previousPhase != ui.game.phase || previousCaller != ui.game.callerIndex) {
                    tabs.current = if (ui.game.phase == Phase.CALL) LineTab else ReportTab
                }
                previousPhase = ui.game.phase
                previousCaller = ui.game.callerIndex
            }
            val select: (DeskTab) -> Unit = { tabs.current = it.asVoyagerTab() }
            PlatformBackHandler(enabled = tabs.current != LineTab && ui.game.phase == Phase.CALL) { tabs.current = LineTab }
            val presentation = GamePresentation(ui, viewModel::send, viewModel::requestRestart, select)
            CompositionLocalProvider(LocalGamePresentation provides presentation) {
                GameDesk(
                    state = ui.game,
                    tab = tabs.current.asDeskTab(),
                    onTab = select,
                    send = viewModel::send,
                    restart = viewModel::requestRestart,
                    lines = ui.lines,
                    generating = ui.generating,
                    openOffline = if (ui.generating) null else ({ navigator.push(OfflineScreen()) }),
                    content = { CurrentTab() },
                )
            }
        }
        if (ui.confirmRestart) {
            AlertDialog(
                onDismissRequest = viewModel::dismissRestart,
                title = { Text("Start a new shift?") },
                text = { Text("This replaces your current shift and its saved progress.") },
                confirmButton = { TextButton(onClick = viewModel::restart) { Text("Start new shift") } },
                dismissButton = { TextButton(onClick = viewModel::dismissRestart) { Text("Keep playing") } },
            )
        }
    }
}

private class OfflineScreen : Screen {
    override val key = uniqueScreenKey
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = koinViewModel<OfflineDiagnosticsViewModel>(viewModelStoreOwner = rememberViewModelStore())
        val state by viewModel.state.collectAsStateWithLifecycle()
        OfflineDiagnosticsScreen(state, viewModel::refresh, viewModel::download, viewModel::test, viewModel::cancel) { navigator.pop() }
    }
}

private data class GamePresentation(
    val state: GameUiState,
    val send: (String) -> Unit,
    val restart: () -> Unit,
    val selectTab: (DeskTab) -> Unit,
)
private val LocalGamePresentation = staticCompositionLocalOf<GamePresentation> { error("Game presentation is missing") }

@Composable
private fun TabContent(section: DeskTab) {
    val presentation = LocalGamePresentation.current
    val ui = presentation.state
    GameSectionContent(ui.game, section, presentation.selectTab, presentation.send, presentation.restart, ui.lines, ui.generating)
}

private object LineTab : Tab {
    override val options: TabOptions @Composable get() = remember { TabOptions(0u, "Line") }
    @Composable override fun Content() = TabContent(DeskTab.LINE)
}
private object DossierTab : Tab {
    override val options: TabOptions @Composable get() = remember { TabOptions(1u, "Dossier") }
    @Composable override fun Content() = TabContent(DeskTab.DOSSIER)
}
private object ReportTab : Tab {
    override val options: TabOptions @Composable get() = remember { TabOptions(2u, "Report") }
    @Composable override fun Content() = TabContent(DeskTab.REPORT)
}
private fun DeskTab.asVoyagerTab(): Tab = when (this) {
    DeskTab.LINE -> LineTab
    DeskTab.DOSSIER -> DossierTab
    DeskTab.REPORT -> ReportTab
}
private fun Tab.asDeskTab(): DeskTab = when (this) {
    DossierTab -> DeskTab.DOSSIER
    ReportTab -> DeskTab.REPORT
    else -> DeskTab.LINE
}
