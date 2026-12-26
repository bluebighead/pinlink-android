package com.example.pinlink.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.pinlink.data.PinType

val WireColors: List<Color> = listOf(
    Color(0xFF0EA5E9),
    Color(0xFFF97316),
    Color(0xFF8B5CF6),
    Color(0xFF10B981),
    Color(0xFFE11D48),
    Color(0xFFD97706),
    Color(0xFF3B82F6),
    Color(0xFFDB2777),
)

val SelectedPinColor = Color(0xFFFFC857)
val CoreCardStart = Color(0xFF182C4C)
val CoreCardEnd = Color(0xFF0E1B31)
val CoreTextPrimary = Color(0xFFF1F6FB)
val CoreTextSecondary = Color(0xFF9FB3C8)

fun wireColor(index: Int): Color = WireColors[Math.floorMod(index, WireColors.size)]

fun pinTypeColor(type: PinType, onDark: Boolean = false): Color = when (type) {
    PinType.POWER -> if (onDark) Color(0xFFFF858A) else Color(0xFFE5484D)
    PinType.GROUND -> if (onDark) Color(0xFFA9B7C6) else Color(0xFF6B7A8A)
    PinType.SIGNAL -> if (onDark) Color(0xFF5DD0FF) else Color(0xFF0B8FD6)
}

private val LightColors = lightColorScheme(
    primary = Color(0xFF0B6B74),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC9F1F3),
    onPrimaryContainer = Color(0xFF04383D),
    secondary = Color(0xFFAD5E19),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFE2C6),
    onSecondaryContainer = Color(0xFF3E2200),
    tertiary = Color(0xFF3B5CCC),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFDDE3FF),
    onTertiaryContainer = Color(0xFF0D2570),
    background = Color(0xFFF3F6F8),
    onBackground = Color(0xFF15222C),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF15222C),
    surfaceVariant = Color(0xFFE5ECF0),
    onSurfaceVariant = Color(0xFF50616D),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFD8E0E6),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F9FB),
    surfaceContainer = Color(0xFFEFF3F6),
    surfaceContainerHigh = Color(0xFFE8EEF2),
    surfaceContainerHighest = Color(0xFFE1E9EE),
    outline = Color(0xFF7A8C98),
    outlineVariant = Color(0xFFD2DDE4),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF5ED4DC),
    onPrimary = Color(0xFF00363B),
    primaryContainer = Color(0xFF0B4C53),
    onPrimaryContainer = Color(0xFFB6F0F3),
    secondary = Color(0xFFFFB77A),
    onSecondary = Color(0xFF4A2800),
    secondaryContainer = Color(0xFF6A3C0B),
    onSecondaryContainer = Color(0xFFFFDCC0),
    tertiary = Color(0xFFB3C3FF),
    onTertiary = Color(0xFF05287A),
    tertiaryContainer = Color(0xFF29479A),
    onTertiaryContainer = Color(0xFFDBE1FF),
    background = Color(0xFF0B1219),
    onBackground = Color(0xFFDCE4EA),
    surface = Color(0xFF101820),
    onSurface = Color(0xFFDCE4EA),
    surfaceVariant = Color(0xFF26343F),
    onSurfaceVariant = Color(0xFFA9BAC6),
    surfaceBright = Color(0xFF2A3945),
    surfaceDim = Color(0xFF0B1219),
    surfaceContainerLowest = Color(0xFF070C11),
    surfaceContainerLow = Color(0xFF121B24),
    surfaceContainer = Color(0xFF17222C),
    surfaceContainerHigh = Color(0xFF1F2C37),
    surfaceContainerHighest = Color(0xFF293844),
    outline = Color(0xFF7D909D),
    outlineVariant = Color(0xFF3A4A56),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

@Composable
fun PinLinkTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography(),
        content = content,
    )
}
