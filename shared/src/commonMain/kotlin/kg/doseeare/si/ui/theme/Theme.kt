package kg.doseeare.si.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF4755A8), onPrimary = Color.White,
    primaryContainer = Color(0xFFE1E4FF), onPrimaryContainer = Color(0xFF10194F),
    secondary = Color(0xFF37685D), secondaryContainer = Color(0xFFBAEDE0), onSecondaryContainer = Color(0xFF00251D),
    tertiary = Color(0xFF77546D), background = Color(0xFFFAF8FF), surface = Color(0xFFFAF8FF),
)
private val DarkColors = darkColorScheme(
    primary = Color(0xFFBBC3FF), onPrimary = Color(0xFF182574),
    primaryContainer = Color(0xFF303D8D), onPrimaryContainer = Color(0xFFE1E4FF),
    secondary = Color(0xFF9FD1C5), secondaryContainer = Color(0xFF1F5045), onSecondaryContainer = Color(0xFFBAEDE0),
    tertiary = Color(0xFFE7B9D5), background = Color(0xFF121318), surface = Color(0xFF121318),
)
@Composable
fun ScamInsuranceTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors, typography = Typography(), content = content)
}
