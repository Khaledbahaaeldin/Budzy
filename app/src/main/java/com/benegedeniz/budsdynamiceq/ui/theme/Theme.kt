package com.benegedeniz.budsdynamiceq.ui.theme

import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/** True when the system animator scale is off. Springs already honour it; free-running motion has to ask. */
val LocalReduceMotion = staticCompositionLocalOf { false }

// "Lagoon": the fallback palette for devices without wallpaper colours (before Android 12).
internal val LagoonLight = lightColorScheme(
    primary = Color(0xFF006972), onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF8FF2FF), onPrimaryContainer = Color(0xFF004F56),
    secondary = Color(0xFF3D6473), onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFC1E9FB), onSecondaryContainer = Color(0xFF244C5A),
    tertiary = Color(0xFF346384), onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFCAE6FF), onTertiaryContainer = Color(0xFF174B6B),
    surface = Color(0xFFEEFCFE), onSurface = Color(0xFF111E1F),
    surfaceVariant = Color(0xFFD7E5E7), onSurfaceVariant = Color(0xFF394A4C),
    surfaceContainerLowest = Color(0xFFFBFFFF), surfaceContainerLow = Color(0xFFE8F6F8),
    surfaceContainer = Color(0xFFE3F0F2), surfaceContainerHigh = Color(0xFFDDEBED),
    surfaceContainerHighest = Color(0xFFD7E5E7),
    outline = Color(0xFF697A7D), outlineVariant = Color(0xFFB8CACC),
    error = Color(0xFFBA1A1A), onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF93000A),
)

internal val LagoonDark = darkColorScheme(
    primary = Color(0xFF7CD3DF), onPrimary = Color(0xFF00363C),
    primaryContainer = Color(0xFF004F56), onPrimaryContainer = Color(0xFF8FF2FF),
    secondary = Color(0xFFA5CCDE), onSecondary = Color(0xFF073543),
    secondaryContainer = Color(0xFF244C5A), onSecondaryContainer = Color(0xFFC1E9FB),
    tertiary = Color(0xFF9ECCF1), onTertiary = Color(0xFF00344F),
    tertiaryContainer = Color(0xFF174B6B), onTertiaryContainer = Color(0xFFCAE6FF),
    surface = Color(0xFF091517), onSurface = Color(0xFFD7E5E7),
    surfaceVariant = Color(0xFF2A3739), onSurfaceVariant = Color(0xFFB8CACC),
    surfaceContainerLowest = Color(0xFF051012), surfaceContainerLow = Color(0xFF111E1F),
    surfaceContainer = Color(0xFF152223), surfaceContainerHigh = Color(0xFF202C2E),
    surfaceContainerHighest = Color(0xFF2A3739),
    outline = Color(0xFF839496), outlineVariant = Color(0xFF394A4C),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6),
)

/**
 * The screens draw cards in `surface` on top of `background`. Material 3 gives both roles the same tone, so
 * the pair is moved apart here; everything else keeps its Material role.
 */
private fun ColorScheme.withCardContrast(dark: Boolean): ColorScheme =
    if (dark) {
        copy(background = surface, onBackground = onSurface, surface = surfaceContainer, surfaceVariant = surfaceContainerHigh)
    } else {
        copy(background = surfaceContainer, onBackground = onSurface, surface = surfaceContainerLowest, surfaceVariant = surfaceContainerHigh)
    }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BudsDynamicEQTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val base = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> LagoonDark
        else -> LagoonLight
    }
    val reduceMotion = remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }

    CompositionLocalProvider(LocalReduceMotion provides reduceMotion) {
        MaterialExpressiveTheme(
            colorScheme = base.withCardContrast(darkTheme),
            motionScheme = MotionScheme.expressive(),
            typography = Typography,
            content = content
        )
    }
}
