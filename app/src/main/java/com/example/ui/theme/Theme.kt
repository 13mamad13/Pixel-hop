package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val ArcadeDarkScheme = darkColorScheme(
    primary = HeroGold,
    onPrimary = ArcadeNight,
    secondary = HeroRed,
    onSecondary = CreamWhite,
    tertiary = TurfGreenBright,
    onTertiary = ArcadeNight,
    background = ArcadeNight,
    onBackground = CreamWhite,
    surface = ArcadeSurface,
    onSurface = CreamWhite,
    surfaceVariant = ArcadeSurfaceVariant,
    onSurfaceVariant = MutedSlate
)

private val ArcadeLightScheme = lightColorScheme(
    primary = HeroRed,
    onPrimary = CreamWhite,
    secondary = HeroGold,
    onSecondary = ArcadeNight,
    tertiary = TurfGreen,
    onTertiary = CreamWhite,
    background = ArcadeNight,
    onBackground = CreamWhite,
    surface = ArcadeSurface,
    onSurface = CreamWhite,
    surfaceVariant = ArcadeSurfaceVariant,
    onSurfaceVariant = MutedSlate
)

@Composable
fun PixelHopTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> ArcadeDarkScheme
        else -> ArcadeLightScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = PixelHopTypography,
        content = content
    )
}
