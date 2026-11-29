package kg.doseeare.si.ai

import com.google.firebase.ai.InferenceSource
import com.google.firebase.ai.type.PublicPreviewAPI
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(PublicPreviewAPI::class)
class FirebaseInferenceSourceTest {
    @Test fun sdkSourcesUseStableContractValues() {
        assertEquals("ON_DEVICE", firebaseInferenceSource(InferenceSource.ON_DEVICE))
        assertEquals("IN_CLOUD", firebaseInferenceSource(InferenceSource.IN_CLOUD))
    }
}
