package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = PureWhite,
    primaryContainer = RoyalIndigo,
    onPrimaryContainer = PureWhite,
    secondary = SoftViolet,
    onSecondary = PureWhite,
    secondaryContainer = SlateElevated,
    onSecondaryContainer = SoftVioletBright,
    tertiary = EmeraldSuccess,
    onTertiary = PureWhite,
    background = MidnightBg,
    onBackground = PureWhite,
    surface = ObsidianSurface,
    onSurface = PureWhite,
    surfaceVariant = SlateCard,
    onSurfaceVariant = SoftGray,
    outline = HairlineBorder,
    outlineVariant = HairlineSoft,
    error = RoseAlert,
    onError = PureWhite
)

private val LightColorScheme = lightColorScheme(
    primary = ElectricBlue,
    onPrimary = Color.White,
    primaryContainer = FbBlueContainer,
    onPrimaryContainer = RoyalIndigo,
    secondary = SoftViolet,
    tertiary = EmeraldSuccess,
    background = FbBackgroundLight,
    surface = FbSurfaceLight,
    onBackground = FbTextPrimaryLight,
    onSurface = FbTextPrimaryLight,
    surfaceVariant = Color(0xFFE4E6EB),
    onSurfaceVariant = FbTextSecondaryLight
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
