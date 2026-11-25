package kg.doseeare.si

import kg.doseeare.si.game.*
import org.junit.Assert.*
import org.junit.Test

class LocalModelSelectionTest {
    @Test fun `unavailable previews do not hide a ready stable model`() {
        assertEquals(LocalModelVariant.STABLE, LocalModelSelection.readyVariant(listOf(
            LocalModelInfo(LocalModelVariant.PREVIEW_FAST, LocalModelAvailability.UNAVAILABLE),
            LocalModelInfo(LocalModelVariant.PREVIEW, LocalModelAvailability.ERROR),
            LocalModelInfo(LocalModelVariant.STABLE, LocalModelAvailability.AVAILABLE),
        )))
    }

    @Test fun `downloadable and missing SDK are never treated as ready`() {
        assertNull(LocalModelSelection.readyVariant(listOf(
            LocalModelInfo(LocalModelVariant.PREVIEW_FAST, LocalModelAvailability.DOWNLOADABLE),
            LocalModelInfo(LocalModelVariant.PREVIEW, LocalModelAvailability.DOWNLOADING),
            LocalModelInfo(LocalModelVariant.STABLE, LocalModelAvailability.SDK_UNAVAILABLE),
        )))
    }

    @Test fun `available fast variant is preferred independent of scan order`() {
        assertEquals(LocalModelVariant.PREVIEW_FAST, LocalModelSelection.readyVariant(
            LocalModelVariant.entries.map { LocalModelInfo(it, LocalModelAvailability.AVAILABLE) },
        ))
    }
}
