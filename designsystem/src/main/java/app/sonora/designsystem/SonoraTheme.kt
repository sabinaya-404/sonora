package app.sonora.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val SonoraLightColors = lightColorScheme(
    primary = Color(0xFFB42318),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF5B5B66),
    onSecondary = Color(0xFFFFFFFF),
    tertiary = Color(0xFF7A4E2D),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFFFF7F5),
    onBackground = Color(0xFF1C1B1F),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1C1B1F),
    surfaceVariant = Color(0xFFEFE9E7),
    onSurfaceVariant = Color(0xFF4B4743),
    outline = Color(0xFF7C7570),
    outlineVariant = Color(0xFFD3C9C5),
)

private val SonoraDarkColors = darkColorScheme(
    primary = Color(0xFFFF8A80),
    onPrimary = Color(0xFF2A0B09),
    secondary = Color(0xFFBBB8C4),
    onSecondary = Color(0xFF34333B),
    tertiary = Color(0xFFE0B08A),
    onTertiary = Color(0xFF3A2418),
    background = Color(0xFF0B0B0F),
    onBackground = Color(0xFFF3EDE8),
    surface = Color(0xFF141418),
    onSurface = Color(0xFFF3EDE8),
    surfaceVariant = Color(0xFF222228),
    onSurfaceVariant = Color(0xFFC9C2C6),
    outline = Color(0xFF9A939A),
    outlineVariant = Color(0xFF4A464D),
)

val SonoraShapes = Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
    small = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(32.dp),
)

@Composable
fun SonoraTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) SonoraDarkColors else SonoraLightColors,
        typography = Typography(),
        shapes = SonoraShapes,
        content = content,
    )
}
