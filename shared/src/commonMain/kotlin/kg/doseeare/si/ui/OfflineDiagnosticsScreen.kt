package kg.doseeare.si.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import kg.doseeare.si.game.*
import kg.doseeare.si.presentation.OfflineDiagnosticsUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OfflineDiagnosticsScreen(state: OfflineDiagnosticsUiState, refresh: () -> Unit, downloadModel: (LocalModelVariant) -> Unit, testModel: (LocalModelVariant) -> Unit, cancel: () -> Unit, onClose: () -> Unit) {
    Scaffold(topBar = { TopAppBar(title = { Text("AI status") }, navigationIcon = { TextButton(onClick = onClose) { Text("Back") } }, actions = { TextButton(onClick = refresh, enabled = !state.busy) { Text("Refresh") } }) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("On-device intelligence", style = MaterialTheme.typography.headlineSmall)
            Text("Local tests use Firebase AI Logic with cloud inference disabled. A passing test must report ON_DEVICE.")
            state.models.forEach { model ->
                OutlinedCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(model.modelName ?: model.variant.name, style = MaterialTheme.typography.titleMedium)
                    Text(model.availability.name.replace('_', ' '), style = MaterialTheme.typography.labelLarge)
                    model.detail?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                    when (model.availability) {
                        LocalModelAvailability.AVAILABLE -> FilledTonalButton(onClick = { testModel(model.variant) }, enabled = !state.busy) { Text("Test ${model.variant.name} locally") }
                        LocalModelAvailability.DOWNLOADABLE, LocalModelAvailability.DOWNLOADING -> FilledTonalButton(onClick = { downloadModel(model.variant) }, enabled = !state.busy) { Text("Prepare ${model.variant.name}") }
                        else -> Unit
                    }
                } }
            }
            if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(state.progress, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            state.result?.let { result -> Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (result.successful) "Local test passed" else "Local test failed", style = MaterialTheme.typography.titleLarge)
                result.source?.let { Text("Source: $it") }
                result.modelName?.let { Text(it) }
                result.reply?.let { Text(it) }
                result.detail?.let { Text(it) }
                if (result.successful) Text("${result.elapsedMillis / 1000.0} s including warm-up")
            } } }
            if (state.busy) TextButton(onClick = cancel) { Text("Cancel operation") }
        }
    }
}
