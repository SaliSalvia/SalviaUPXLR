package com.zhenxiang.superimage.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.view.WindowCompat
import java.util.Locale

private val LightColors = lightColorScheme(
    primary = CosmicVioletDeep,
    onPrimary = PureWhite,
    primaryContainer = LightVioletSoft,
    onPrimaryContainer = LightInk,
    secondary = CosmicViolet,
    onSecondary = PureWhite,
    secondaryContainer = LightVioletSoft,
    onSecondaryContainer = LightInk,
    tertiary = LightEmber,
    onTertiary = PureWhite,
    tertiaryContainer = LightEmberSoft,
    onTertiaryContainer = LightEmber,
    error = LightEmber,
    onError = PureWhite,
    errorContainer = LightEmberSoft,
    onErrorContainer = LightEmber,
    background = AlabasterViolet,
    onBackground = LightInk,
    surface = LightSurface,
    onSurface = LightInk,
    surfaceVariant = LightElevated,
    onSurfaceVariant = LightMuted,
    outline = LightOutline,
    outlineVariant = LightOutline,
    inverseSurface = LightInk,
    inverseOnSurface = LightSurface,
    inversePrimary = CosmicVioletBright,
    scrim = CharcoalScrim,
)

private val DarkColors = darkColorScheme(
    primary = CosmicViolet,
    onPrimary = PureWhite,
    primaryContainer = CosmicVioletSoft,
    onPrimaryContainer = AshWhite,
    secondary = CosmicVioletBright,
    onSecondary = CharcoalDeep,
    secondaryContainer = CosmicVioletSoft,
    onSecondaryContainer = AshWhite,
    tertiary = EmberOrange,
    onTertiary = PureWhite,
    tertiaryContainer = EmberDeep,
    onTertiaryContainer = EmberOrangeBright,
    error = EmberOrangeBright,
    onError = CharcoalDeep,
    errorContainer = EmberDeep,
    onErrorContainer = EmberOrangeBright,
    background = CharcoalDeep,
    onBackground = AshWhite,
    surface = CharcoalSurface,
    onSurface = AshWhite,
    surfaceVariant = CharcoalElevated,
    onSurfaceVariant = AshMuted,
    outline = CharcoalOutline,
    outlineVariant = CharcoalOutline,
    inverseSurface = AshWhite,
    inverseOnSurface = CharcoalDeep,
    inversePrimary = CosmicVioletBright,
    scrim = CharcoalScrim,
)

@Composable
fun SalviaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    isPersian: Boolean = Locale.getDefault().language == "fa",
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) DarkColors else LightColors
    val view = LocalView.current
    val layoutDirection = if (isPersian) LayoutDirection.Rtl else LayoutDirection.Ltr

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

    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        MaterialTheme(
            colorScheme = colors,
            typography = salviaTypography(isPersian),
            shapes = Shapes,
            content = content
        )
    }
}
