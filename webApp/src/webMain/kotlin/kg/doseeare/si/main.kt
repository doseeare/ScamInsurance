package kg.doseeare.si

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    kg.doseeare.si.platform.initWebApp()
    ComposeViewport {
        App()
    }
}