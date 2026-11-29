package kg.doseeare.si.ui

import androidx.compose.runtime.*
import androidx.compose.material3.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.uniqueScreenKey
import cafe.adriel.voyager.navigator.*
import kg.doseeare.si.presentation.*
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ScamInsuranceApp() { Navigator(remember { CallScreen() }) { CurrentScreen() } }

private class CallScreen : Screen {
    override val key = uniqueScreenKey
    @Composable override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val vm = koinViewModel<GameViewModel>(viewModelStoreOwner = rememberViewModelStore())
        val ui by vm.state.collectAsStateWithLifecycle()
        LaunchedEffect(vm) { vm.resume() }
        CallContent(ui, vm::newCall, vm::choose, vm::retry, vm::cancelGeneration, vm::hangUp, vm::requestRestart,
            openDiagnostics = { navigator.push(OfflineScreen()) }, sendMessage = vm::sendMessage)
        if (ui.confirmRestart || ui.incompatibleSave) AlertDialog(
            onDismissRequest = { if (!ui.incompatibleSave) vm.dismissRestart() },
            title = { Text(if (ui.incompatibleSave) "Start a new AI call?" else "Start a new call?") },
            text = { Text(if (ui.incompatibleSave) "This save belongs to an older or incompatible version. Start a new call to use AI-generated conversations." else "Your current call will be replaced. Its saved progress will be lost.") },
            confirmButton = { TextButton(onClick = { if (ui.incompatibleSave) vm.replaceIncompatibleSave() else vm.newCall() }) { Text("Start new call") } },
            dismissButton = { if (!ui.incompatibleSave) TextButton(onClick = vm::dismissRestart) { Text("Keep playing") } },
        )
    }
}
private class OfflineScreen : Screen {
    override val key = uniqueScreenKey
    @Composable override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val vm = koinViewModel<OfflineDiagnosticsViewModel>(viewModelStoreOwner = rememberViewModelStore())
        val state by vm.state.collectAsStateWithLifecycle()
        OfflineDiagnosticsScreen(state, vm::refresh, vm::download, vm::test, vm::cancel) { navigator.pop() }
    }
}
