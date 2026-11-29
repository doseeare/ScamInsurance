package kg.doseeare.si.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.DownloadStatus
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.InferenceMode
import com.google.firebase.ai.InferenceSource
import com.google.firebase.ai.OnDeviceConfig
import com.google.firebase.ai.OnDeviceModelOption
import com.google.firebase.ai.OnDeviceModelStatus
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.Schema
import kg.doseeare.si.game.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout

@OptIn(PublicPreviewAPI::class)
class FirebaseNpcDialogueProvider : AiTextGenerator, OfflineModelDiagnostics {
    private val operation = Mutex()
    private val warmed = mutableSetOf<LocalModelVariant>()
    private val hybridModels by lazy { LocalModelVariant.entries.associateWith { createModel(it, InferenceMode.PREFER_ON_DEVICE) } }
    private val localModels by lazy { LocalModelVariant.entries.associateWith { createModel(it, InferenceMode.ONLY_ON_DEVICE) } }
    private var inspected: List<LocalModelInfo>? = null
    private val judgeModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                maxOutputTokens = 768
                responseMimeType = "application/json"
                responseSchema = Schema.obj(mapOf("score" to Schema.integer(), "feedback" to Schema.string()))
            },
        )
    }
    private val cloudModel by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                maxOutputTokens = 768
                responseMimeType = "application/json"
                responseSchema = Schema.obj(mapOf(
                    "npcText" to Schema.string(),
                    "choices" to Schema.array(Schema.obj(mapOf("id" to Schema.string(), "text" to Schema.string(), "score" to Schema.integer()))),
                ))
            },
        )
    }

    private fun createModel(variant: LocalModelVariant, mode: InferenceMode): GenerativeModel =
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig { maxOutputTokens = 768 },
            onDeviceConfig = OnDeviceConfig(
                mode = mode,
                modelOption = when (variant) {
                    LocalModelVariant.STABLE -> OnDeviceModelOption.STABLE
                    LocalModelVariant.PREVIEW -> OnDeviceModelOption.PREVIEW
                    LocalModelVariant.PREVIEW_FAST -> OnDeviceModelOption.PREVIEW_FAST
                },
                maxOutputTokens = 768,
            ),
        )

    private suspend fun inspect(variant: LocalModelVariant): LocalModelInfo = try {
        withTimeout(15_000) {
            val local = localModels.getValue(variant).onDeviceExtension
            if (local == null) LocalModelInfo(variant, LocalModelAvailability.SDK_UNAVAILABLE, detail = "Firebase on-device extension is missing.")
            else {
                val status = local.checkStatus()
                val availability = when (status) {
                    OnDeviceModelStatus.AVAILABLE -> LocalModelAvailability.AVAILABLE
                    OnDeviceModelStatus.DOWNLOADABLE -> LocalModelAvailability.DOWNLOADABLE
                    OnDeviceModelStatus.DOWNLOADING -> LocalModelAvailability.DOWNLOADING
                    OnDeviceModelStatus.UNAVAILABLE -> LocalModelAvailability.UNAVAILABLE
                    else -> LocalModelAvailability.ERROR
                }
                val name = if (availability == LocalModelAvailability.AVAILABLE) {
                    try { local.getModelName() } catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { null }
                } else null
                LocalModelInfo(variant, availability, name,
                    if (availability == LocalModelAvailability.UNAVAILABLE) "This variant is not available in the current AICore configuration. Other variants may work." else null)
            }
        }
    } catch (_: TimeoutCancellationException) {
        LocalModelInfo(variant, LocalModelAvailability.ERROR, detail = "AICore status check timed out. Try Refresh.")
    } catch (cancelled: CancellationException) { throw cancelled }
    catch (error: Exception) { LocalModelInfo(variant, LocalModelAvailability.ERROR, detail = safeError(error)) }

    private suspend fun inspectAll(): List<LocalModelInfo> = LocalModelVariant.entries.map { inspect(it) }.also { models ->
        inspected = models
        models.forEach { Log.i(TAG, "${it.variant}: ${it.availability}, model=${it.modelName ?: "unknown"}, detail=${it.detail.orEmpty()}") }
    }

    override suspend fun inspectModels(): List<LocalModelInfo> = operation.withLock { inspectAll() }

    override suspend fun generate(prompt: String, mode: GenerationMode): AiTextResult = operation.withLock {
        if (mode == GenerationMode.JUDGE) {
            val response = withTimeout(55_000) { judgeModel.generateContent(prompt) }
            return@withLock AiTextResult(response.text.orEmpty(), firebaseInferenceSource(response.inferenceSource), "gemini-3.5-flash-lite")
        }
        if (mode == GenerationMode.CLOUD_ONLY) {
            val response = withTimeout(55_000) { cloudModel.generateContent(prompt) }
            return@withLock AiTextResult(response.text.orEmpty(), firebaseInferenceSource(response.inferenceSource), "gemini-3.5-flash-lite")
        }
        val models = inspected ?: inspectAll()
        val variant = LocalModelSelection.readyVariant(models)
        if (variant != null && variant !in warmed) {
            try {
                withTimeout(65_000) { localModels.getValue(variant).onDeviceExtension?.warmUp() }
                warmed += variant
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { /* The hybrid request still gets a chance to execute. */ }
        }
        val model = hybridModels.getValue(variant ?: LocalModelVariant.PREVIEW_FAST)
        val response = withTimeout(55_000) { model.generateContent(prompt) }
        AiTextResult(response.text.orEmpty(), firebaseInferenceSource(response.inferenceSource),
            if (response.inferenceSource == InferenceSource.ON_DEVICE) models.find { it.variant == variant }?.modelName ?: "Gemini Nano" else "gemini-3.5-flash-lite")
    }

    override suspend fun downloadModel(variant: LocalModelVariant, progress: (String) -> Unit) = operation.withLock {
        val local = localModels.getValue(variant).onDeviceExtension ?: error("Firebase on-device extension is missing")
        when (local.checkStatus()) {
            OnDeviceModelStatus.AVAILABLE -> Unit
            OnDeviceModelStatus.DOWNLOADABLE, OnDeviceModelStatus.DOWNLOADING -> {
                var total = 0L
                withTimeout(15 * 60_000L) {
                    local.download().collect { status ->
                        when (status) {
                            is DownloadStatus.DownloadStarted -> {
                                total = status.bytesToDownload
                                progress("Downloading ${variant.name}: ${total / 1_048_576} MB")
                            }
                            is DownloadStatus.DownloadInProgress -> progress(
                                "Downloading ${variant.name}: ${status.totalBytesDownloaded / 1_048_576} MB" +
                                    if (total > 0) " / ${total / 1_048_576} MB" else "",
                            )
                            is DownloadStatus.DownloadFailed -> throw status.exception
                            DownloadStatus.DownloadCompleted -> progress("Download complete. Checking availability…")
                        }
                    }
                }
            }
            else -> error("${variant.name} is unavailable. Check AICore settings; try another variant.")
        }
        inspected = null
        check(local.checkStatus() == OnDeviceModelStatus.AVAILABLE) { "AICore has not marked this variant ready yet. Try Refresh." }
    }

    override suspend fun testLocalModel(variant: LocalModelVariant, progress: (String) -> Unit): LocalTestResult = operation.withLock {
        val started = System.nanoTime()
        try {
            val model = localModels.getValue(variant)
            val local = model.onDeviceExtension ?: error("Firebase on-device extension is missing")
            check(local.checkStatus() == OnDeviceModelStatus.AVAILABLE) { "${variant.name} is not downloaded and available. Refresh its status first." }
            val response = withTimeout(120_000) {
                progress("Warming up ${variant.name}… First initialization can take a minute.")
                local.warmUp()
                warmed += variant
                progress("Running a short request through Firebase AI Logic · ONLY_ON_DEVICE…")
                model.generateContent("Reply with one short English sentence: what colour is a clear daytime sky?")
            }
            check(response.inferenceSource == InferenceSource.ON_DEVICE) { "SDK did not report ON_DEVICE. The local test did not pass." }
            val text = response.text?.trim().orEmpty()
            check(text.isNotBlank() && text.length <= 700) { "Local model returned an empty or invalid reply." }
            val name = local.getModelName()
            val elapsed = (System.nanoTime() - started) / 1_000_000
            Log.i(TAG, "Local test PASS: variant=$variant, model=$name, source=${response.inferenceSource}, elapsedMs=$elapsed")
            LocalTestResult(variant, true, text, "ON_DEVICE", name, elapsed)
        } catch (_: TimeoutCancellationException) {
            LocalTestResult(variant, false, detail = "Local test timed out after 120 seconds. Cloud inference was disabled.")
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (error: Exception) {
            val detail = safeError(error)
            Log.w(TAG, "Local test FAIL: variant=$variant, detail=$detail")
            LocalTestResult(variant, false, detail = detail)
        }
    }

    companion object {
        private const val TAG = "ScamOfflineAI"
        private fun safeError(error: Exception): String =
            "${error.javaClass.simpleName}: ${error.message.orEmpty()}"
                .replace(Regex("AIza[\\w-]+"), "[redacted]")
                .replace(Regex("https?://\\S+"), "[service URL]")
                .take(400)
    }
}

/** SDK toString() returns display labels ("On Device" / "In Cloud"), not wire values. */
@OptIn(PublicPreviewAPI::class)
internal fun firebaseInferenceSource(source: InferenceSource): String = when (source) {
    InferenceSource.ON_DEVICE -> "ON_DEVICE"
    InferenceSource.IN_CLOUD -> "IN_CLOUD"
    else -> error("Firebase returned an unrecognised inference source")
}
