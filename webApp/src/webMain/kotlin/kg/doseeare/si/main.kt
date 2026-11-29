package kg.doseeare.si

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    kg.doseeare.si.platform.initWebApp()
    // Keep SDK-owned DOM (including App Check's reCAPTCHA host) outside Compose.
    ComposeViewport(viewportContainerId = "composeApp") {
        App()
    }
}
