package com.zhenxiang.superimage.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val LightColors = lightColorScheme(
    primary = Sage,
    onPrimary = PaperRaised,
    primaryContainer = SageSoft,
    onPrimaryContainer = Ink,
    secondary = Ink,
    onSecondary = PaperRaised,
    secondaryContainer = PaperRaised,
    onSecondaryContainer = Ink,
    tertiary = Clay,
    onTertiary = PaperRaised,
    tertiaryContainer = PaperRaised,
    onTertiaryContainer = Ink,
    error = Clay,
    onError = PaperRaised,
    errorContainer = PaperRaised,
    onErrorContainer = Clay,
    background = Paper,
    onBackground = Ink,
    surface = PaperRaised,
    onSurface = Ink,
    surfaceVariant = SageSoft,
    onSurfaceVariant = InkMuted,
    outline = Rule,
    outlineVariant = Rule,
    inverseSurface = Ink,
    inverseOnSurface = PaperRaised,
    inversePrimary = NightSage,
    scrim = Color.Black,
)

private val DarkColors = darkColorScheme(
    primary = NightSage,
    onPrimary = Night,
    primaryContainer = NightSageSoft,
    onPrimaryContainer = NightInk,
    secondary = NightInk,
    onSecondary = Night,
    secondaryContainer = NightRaised,
    onSecondaryContainer = NightInk,
    tertiary = NightClay,
    onTertiary = Night,
    tertiaryContainer = NightRaised,
    onTertiaryContainer = NightInk,
    error = NightClay,
    onError = Night,
    errorContainer = NightRaised,
    onErrorContainer = NightClay,
    background = Night,
    onBackground = NightInk,
    surface = NightRaised,
    onSurface = NightInk,
    surfaceVariant = NightSageSoft,
    onSurfaceVariant = NightMuted,
    outline = NightRule,
    outlineVariant = NightRule,
    inverseSurface = NightInk,
    inverseOnSurface = Night,
    inversePrimary = Sage,
    scrim = Color.Black,
)

@Composable
fun SalviaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) DarkColors else LightColors
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            (view.context as? Activity)?.window?.let { window ->
                window.statusBarColor = android.graphics.Color.TRANSPARENT
                window.navigationBarColor = android.graphics.Color.TRANSPARENT
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    MaterialTheme(
        colorScheme = colors,
        typography = SalviaTypography,
        shapes = Shapes,
        content = content
    )
}
