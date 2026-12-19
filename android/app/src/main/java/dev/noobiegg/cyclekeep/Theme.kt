package dev.noobiegg.cyclekeep

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.Dp

@Composable
internal fun CyclekeepLogo(size: Dp) {
    val resources = LocalResources.current
    val pixels = with(LocalDensity.current) { size.roundToPx().coerceAtLeast(1) }
    val logo = remember(resources, pixels) {
        // Average adjacent pixels in stages so fine ring strokes survive the reduction.
        var bitmap = BitmapFactory.decodeResource(resources, R.drawable.cyclekeep_logo)
        var side = pixels
        while (side * 2 < bitmap.width) side *= 2
        while (side >= pixels) {
            bitmap = Bitmap.createScaledBitmap(bitmap, side, side, true)
            side /= 2
        }
        bitmap.asImageBitmap()
    }
    Image(
        bitmap = logo,
        contentDescription = null,
        modifier = Modifier.size(size).clip(RoundedCornerShape(28)),
    )
}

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
        primary = Color(0xFFF2B5C5), onPrimary = Color(0xFF41202C),
        primaryContainer = Color(0xFF52303E), onPrimaryContainer = Color(0xFFFFDAE4),
        secondary = Color(0xFFD6BFDE), onSecondary = Color(0xFF39263F),
        secondaryContainer = Color(0xFF49384F), onSecondaryContainer = Color(0xFFF3DDF9),
        background = Color(0xFF181519), onBackground = Color(0xFFF5ECEF),
        surface = Color(0xFF221E23), onSurface = Color(0xFFF5ECEF),
        surfaceContainerLowest = Color(0xFF120F13), surfaceContainerLow = Color(0xFF2A252B),
        surfaceContainer = Color(0xFF302A31), surfaceContainerHigh = Color(0xFF383139),
        surfaceContainerHighest = Color(0xFF413941), surfaceVariant = Color(0xFF4B414B),
        onSurfaceVariant = Color(0xFFD2C3CB), outline = Color(0xFFA4959E),
        outlineVariant = Color(0xFF564952), error = Color(0xFFFFB4A9),
    )
    val typography = Typography(
        headlineMedium = TextStyle(fontFamily = FontFamily.Serif, fontSize = 28.sp, lineHeight = 35.sp, letterSpacing = (-0.4).sp),
        titleLarge = TextStyle(fontFamily = FontFamily.Serif, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Medium),
        titleMedium = TextStyle(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
        titleSmall = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
        bodyLarge = TextStyle(fontSize = 17.sp, lineHeight = 25.sp),
        bodyMedium = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
        bodySmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
        labelLarge = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
        labelMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
        labelSmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
    )
    MaterialTheme(colorScheme = if (dark) night else light, typography = typography, content = content)
}
