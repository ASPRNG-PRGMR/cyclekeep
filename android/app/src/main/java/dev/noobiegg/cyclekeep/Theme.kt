package dev.noobiegg.cyclekeep

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
fun CyclekeepTheme(choice: String, content: @Composable () -> Unit) {
    val dark = choice == "Dark" || (choice == "System" && isSystemInDarkTheme())
    val light = lightColorScheme(
        primary = Color(0xFF44634C), onPrimary = Color(0xFFFFFEFA),
        secondary = Color(0xFF52654D), onSecondary = Color(0xFFFFFEFA),
        secondaryContainer = Color(0xFFE3EADB), onSecondaryContainer = Color(0xFF293D2D),
        primaryContainer = Color(0xFFE3EADB), onPrimaryContainer = Color(0xFF293D2D),
        background = Color(0xFFF5F4EF), onBackground = Color(0xFF29352D),
        surface = Color(0xFFFFFEFA), onSurface = Color(0xFF29352D),
        surfaceContainerLow = Color(0xFFEEF1E7), surfaceContainer = Color(0xFFE9EDE1),
        surfaceContainerHigh = Color(0xFFE3E8DA), onSurfaceVariant = Color(0xFF626C60),
        outlineVariant = Color(0xFFD8DFD0), error = Color(0xFF914F49),
    )
    val night = darkColorScheme(
        primary = Color(0xFFBDD4AF), onPrimary = Color(0xFF233220),
        secondary = Color(0xFFBDD4AF), onSecondary = Color(0xFF233220),
        secondaryContainer = Color(0xFF354A35), onSecondaryContainer = Color(0xFFE2EBD7),
        primaryContainer = Color(0xFF354A35), onPrimaryContainer = Color(0xFFE2EBD7),
        background = Color(0xFF141D17), onBackground = Color(0xFFE9EBE1),
        surface = Color(0xFF1B261E), onSurface = Color(0xFFE9EBE1),
        surfaceContainerLow = Color(0xFF233025), surfaceContainer = Color(0xFF29382A),
        surfaceContainerHigh = Color(0xFF324332), onSurfaceVariant = Color(0xFFB8C5B2),
        outlineVariant = Color(0xFF45523F), error = Color(0xFFF1B3A9),
    )
    val typography = Typography(
        bodyLarge = TextStyle(fontSize = 18.sp, lineHeight = 26.sp),
        bodyMedium = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
        bodySmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
        labelLarge = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
        labelMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
        labelSmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
    )
    MaterialTheme(colorScheme = if (dark) night else light, typography = typography, content = content)
}
