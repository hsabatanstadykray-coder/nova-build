package com.novabuild.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import com.novabuild.app.model.ThemeMode
import com.novabuild.app.model.ThemeSettings

data class NovaPalette(
    val isDark: Boolean,
    val backgroundDeep: Color,
    val backgroundMid: Color,
    val cardSurface: Color,
    val cardSurfaceElevated: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val accentSoft: Color,
    val success: Color,
    val error: Color,
    val warning: Color,
    val info: Color,
    val settings: ThemeSettings
)

val LocalNovaPalette = staticCompositionLocalOf {
    NovaPalette(
        isDark = true,
        backgroundDeep = Color(0xFF050812),
        backgroundMid = Color(0xFF0A1022),
        cardSurface = Color(0xFF0E162B),
        cardSurfaceElevated = Color(0xFF15203B),
        textPrimary = Color(0xFFF8FAFC),
        textSecondary = Color(0xFF94A3B8),
        accent = Color(0xFFF59E0B),
        accentSoft = Color(0x33F59E0B),
        success = Color(0xFF22C55E),
        error = Color(0xFFEF4444),
        warning = Color(0xFFF59E0B),
        info = Color(0xFF38BDF8),
        settings = ThemeSettings()
    )
}

@Composable
fun NovaBuildTheme(
    themeSettings: ThemeSettings,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeSettings.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }

    val accent = themeSettings.activeAccentColor
    val palette = if (isDark) {
        NovaPalette(
            isDark = true,
            backgroundDeep = Color(0xFF050812),
            backgroundMid = Color(0xFF0A1022),
            cardSurface = Color(0xFF0E162B),
            cardSurfaceElevated = Color(0xFF162240),
            textPrimary = Color(0xFFF8FAFC),
            textSecondary = Color(0xFF94A3B8),
            accent = accent,
            accentSoft = accent.copy(alpha = 0.18f),
            success = Color(0xFF22C55E),
            error = Color(0xFFEF4444),
            warning = Color(0xFFF59E0B),
            info = Color(0xFF38BDF8),
            settings = themeSettings
        )
    } else {
        NovaPalette(
            isDark = false,
            backgroundDeep = Color(0xFFF1F5F9),
            backgroundMid = Color(0xFFE2E8F0),
            cardSurface = Color(0xFFFFFFFF),
            cardSurfaceElevated = Color(0xFFF8FAFC),
            textPrimary = Color(0xFF0F172A),
            textSecondary = Color(0xFF475569),
            accent = accent,
            accentSoft = accent.copy(alpha = 0.16f),
            success = Color(0xFF16A34A),
            error = Color(0xFFDC2626),
            warning = Color(0xFFD97706),
            info = Color(0xFF0284C7),
            settings = themeSettings
        )
    }

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = accent,
            onPrimary = Color(0xFF050812),
            secondary = accent.copy(alpha = 0.85f),
            background = palette.backgroundDeep,
            onBackground = palette.textPrimary,
            surface = palette.cardSurface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.cardSurfaceElevated,
            onSurfaceVariant = palette.textSecondary,
            error = palette.error
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = Color.White,
            secondary = accent,
            background = palette.backgroundDeep,
            onBackground = palette.textPrimary,
            surface = palette.cardSurface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.cardSurfaceElevated,
            onSurfaceVariant = palette.textSecondary,
            error = palette.error
        )
    }

    val typography = Typography(
        headlineMedium = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold),
        titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold),
        titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
        bodyLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal),
        bodyMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Normal),
        labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium)
    )

    val currentDensity = LocalDensity.current
    val customDensity = Density(
        density = currentDensity.density,
        fontScale = currentDensity.fontScale * themeSettings.fontScale.coerceIn(0.85f, 1.25f)
    )

    CompositionLocalProvider(
        LocalNovaPalette provides palette,
        LocalDensity provides customDensity
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content
        )
    }
}
