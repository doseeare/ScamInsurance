package kg.doseeare.si

import androidx.compose.runtime.Composable
import kg.doseeare.si.ui.ScamInsuranceApp
import kg.doseeare.si.ui.theme.ScamInsuranceTheme

/** The same game UI and presentation layer on Android, iOS and Web. */
@Composable
fun App() {
    ScamInsuranceTheme { ScamInsuranceApp() }
}
