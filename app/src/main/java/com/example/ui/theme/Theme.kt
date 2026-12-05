package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val PrompterDarkColorScheme = darkColorScheme(
    primary = PrompterPrimary,
    onPrimary = TextPrimaryDark,
    primaryContainer = PrompterPrimaryVariant,
    onPrimaryContainer = TextPrimaryDark,
    secondary = PrompterSecondary,
    onSecondary = BackgroundDark,
    secondaryContainer = SurfaceVariantDark,
    onSecondaryContainer = TextPrimaryDark,
    tertiary = PrompterAccent,
    background = BackgroundDark,
    onBackground = TextPrimaryDark,
    surface = SurfaceDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = TextSecondaryDark,
    outline = BorderDark,
    error = PrompterError,
    onError = TextPrimaryDark
)

private val PrompterLightColorScheme = lightColorScheme(
    primary = PrompterPrimary,
    onPrimary = TextPrimaryDark,
    primaryContainer = PrompterSecondary,
    secondary = PrompterSecondary,
    background = Color(0xFFF8F9FE),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFEDEFF7),
    onBackground = Color(0xFF101116),
    onSurface = Color(0xFF101116),
    outline = Color(0xFFD6D9E6)
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = true, // Default to sleek studio dark for teleprompter camera usage
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) PrompterDarkColorScheme else PrompterLightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.statusBarColor = BackgroundDark.toArgb()
                window.navigationBarColor = BackgroundDark.toArgb()
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
