package com.yoshin.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Placeholder colours until the Stitch design (prompt 9); kept high-contrast for readability. */
val Teal = Color(0xFF0F766E)
val EmergencyRed = Color(0xFFB91C1C)
val SuccessGreen = Color(0xFF166534)
val WarningAmber = Color(0xFF92400E)

private val colors = lightColorScheme(
    primary = Teal,
    onPrimary = Color.White,
    error = EmergencyRed,
    onError = Color.White,
    background = Color(0xFFF8FAFC),
    surface = Color.White,
)

/** Larger than Material defaults: many patients are older and not used to apps. */
private val typography = Typography(
    headlineLarge = TextStyle(fontSize = 32.sp, lineHeight = 40.sp, fontWeight = FontWeight.SemiBold),
    headlineMedium = TextStyle(fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = TextStyle(fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 20.sp, lineHeight = 28.sp),
    bodyMedium = TextStyle(fontSize = 18.sp, lineHeight = 26.sp),
    labelLarge = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
)

@Composable
fun YoshinTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = typography, content = content)
}
