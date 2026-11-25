package kg.doseeare.si.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kg.doseeare.si.game.*
import kg.doseeare.si.ui.theme.*
import kg.doseeare.si.presentation.OfflineDiagnosticsUiState

@Composable
internal fun OfflineDiagnosticsScreen(
    state: OfflineDiagnosticsUiState,
    refresh: () -> Unit,
    downloadModel: (LocalModelVariant) -> Unit,
    testModel: (LocalModelVariant) -> Unit,
    cancel: () -> Unit,
    onClose: () -> Unit,
) {
    Surface(color = Ink, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 24.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = onClose) { Text("← Back to game") }
                TextButton(onClick = refresh, enabled = !state.busy) { Text("Refresh") }
            }
            Text("Offline AI", style = MaterialTheme.typography.headlineMedium)
            Text("Firebase AI Logic · model diagnostics", style = MaterialTheme.typography.bodySmall, color = Muted)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                state.models.forEach { model ->
                    Column(
                        Modifier.fillMaxWidth().background(PanelRaised, RoundedCornerShape(6.dp)).padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(model.variant.name, style = MaterialTheme.typography.labelLarge, color = Amber)
                        Text(model.availability.name, style = MaterialTheme.typography.labelLarge, color = if (model.availability == LocalModelAvailability.AVAILABLE) Sage else Paper)
                        model.modelName?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        model.detail?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Muted) }
                        when (model.availability) {
                            LocalModelAvailability.AVAILABLE -> TextButton(
                                enabled = !state.busy,
                                onClick = {
                                    testModel(model.variant)
                                },
                            ) { Text("Test ${model.variant.name} locally") }
                            LocalModelAvailability.DOWNLOADABLE, LocalModelAvailability.DOWNLOADING -> TextButton(
                                enabled = !state.busy,
                                onClick = {
                                    downloadModel(model.variant)
                                },
                            ) { Text("Download ${model.variant.name}") }
                            else -> Unit
                        }
                    }
                }
                Text(state.progress, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodySmall)
                state.result?.let { test ->
                    HorizontalDivider(color = Rule)
                    Text(if (test.successful) "LOCAL TEST PASSED" else "LOCAL TEST FAILED", color = if (test.successful) Sage else Rust, style = MaterialTheme.typography.labelLarge)
                    Text("Variant: ${test.variant.name}", style = MaterialTheme.typography.bodySmall)
                    test.source?.let { Text("Source: $it", style = MaterialTheme.typography.bodySmall) }
                    test.modelName?.let { Text("Model: $it", style = MaterialTheme.typography.bodySmall) }
                    if (test.successful) Text("Warm-up + generation: ${test.elapsedMillis / 1000.0} s", style = MaterialTheme.typography.bodySmall)
                    test.reply?.let { Text(it, color = Paper) }
                    test.detail?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Rust) }
                }
                Text("Tests use ONLY_ON_DEVICE. A cloud response or an authored line cannot pass this test.", style = MaterialTheme.typography.bodySmall, color = Muted)
                if (state.models.size > 1) Text("Unavailable preview? Check AICore Developer Preview in your phone's Developer options. A stable model may still work.", style = MaterialTheme.typography.bodySmall, color = Muted)
            }
            if (state.busy) TextButton(onClick = cancel, modifier = Modifier.fillMaxWidth()) { Text("Cancel operation") }
        }
    }
}
