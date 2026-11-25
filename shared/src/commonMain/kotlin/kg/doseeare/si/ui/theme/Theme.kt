package kg.doseeare.si.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val TerminalColors = darkColorScheme(
    primary = Amber, onPrimary = Ink, secondary = Sage, onSecondary = Ink,
    background = Ink, onBackground = Paper, surface = Panel, onSurface = Paper,
    surfaceVariant = PanelRaised, onSurfaceVariant = Muted, outline = Rule, error = Rust,
)

@Composable
fun ScamInsuranceTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = TerminalColors, typography = Typography, content = content)
}
