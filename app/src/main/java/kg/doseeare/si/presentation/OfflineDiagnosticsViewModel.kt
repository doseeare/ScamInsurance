package kg.doseeare.si.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kg.doseeare.si.game.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OfflineDiagnosticsUiState(
    val models: List<LocalModelInfo> = emptyList(),
    val progress: String = "Checking model variants…",
    val busy: Boolean = false,
    val result: LocalTestResult? = null,
)

class OfflineDiagnosticsViewModel(private val diagnostics: OfflineModelDiagnostics) : ViewModel() {
    private val mutableState = MutableStateFlow(OfflineDiagnosticsUiState())
    val state = mutableState.asStateFlow()
    private var operation: Job? = null

    init { refresh() }

    fun refresh() = runOperation {
        progress("Checking STABLE, PREVIEW and PREVIEW_FAST…")
        val models = diagnostics.inspectModels()
        mutableState.update { it.copy(models = models, progress = "Each status applies to that variant, not to the whole device.") }
    }

    fun download(variant: LocalModelVariant) = runOperation {
        progress("Preparing ${variant.name}… Keep this screen open.")
        diagnostics.downloadModel(variant, ::progress)
        val models = diagnostics.inspectModels()
        mutableState.update { it.copy(models = models, progress = "Download complete. Run a local test when the status is AVAILABLE.") }
    }

    fun test(variant: LocalModelVariant) = runOperation {
        mutableState.update { it.copy(result = null) }
        val result = diagnostics.testLocalModel(variant, ::progress)
        mutableState.update { it.copy(result = result, progress = if (result.successful) "Confirmed by the SDK: ON_DEVICE." else "Local test failed. No cloud or story fallback was used.") }
        val models = diagnostics.inspectModels()
        mutableState.update { it.copy(models = models) }
    }

    fun cancel() { operation?.cancel() }
    private fun progress(value: String) { mutableState.update { it.copy(progress = value) } }

    private fun runOperation(block: suspend () -> Unit) {
        if (mutableState.value.busy) return
        mutableState.update { it.copy(busy = true) }
        operation = viewModelScope.launch {
            try { block() }
            catch (cancelled: CancellationException) { progress("Operation cancelled."); throw cancelled }
            catch (_: Exception) { progress("The operation failed. Refresh to check the current model status.") }
            finally { mutableState.update { it.copy(busy = false) } }
        }
    }
}
