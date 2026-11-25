package kg.doseeare.si.game

enum class LocalModelVariant { STABLE, PREVIEW, PREVIEW_FAST }
enum class LocalModelAvailability { AVAILABLE, DOWNLOADABLE, DOWNLOADING, UNAVAILABLE, SDK_UNAVAILABLE, ERROR }

data class LocalModelInfo(
    val variant: LocalModelVariant,
    val availability: LocalModelAvailability,
    val modelName: String? = null,
    val detail: String? = null,
)

data class LocalTestResult(
    val variant: LocalModelVariant,
    val successful: Boolean,
    val reply: String? = null,
    val source: String? = null,
    val modelName: String? = null,
    val elapsedMillis: Long = 0,
    val detail: String? = null,
)

interface OfflineModelDiagnostics {
    suspend fun inspectModels(): List<LocalModelInfo>
    suspend fun downloadModel(variant: LocalModelVariant, progress: (String) -> Unit)
    suspend fun testLocalModel(variant: LocalModelVariant, progress: (String) -> Unit): LocalTestResult
}

object LocalModelSelection {
    fun readyVariant(models: List<LocalModelInfo>): LocalModelVariant? =
        listOf(LocalModelVariant.PREVIEW_FAST, LocalModelVariant.PREVIEW, LocalModelVariant.STABLE)
            .firstOrNull { variant -> models.any { it.variant == variant && it.availability == LocalModelAvailability.AVAILABLE } }
}
