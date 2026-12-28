package com.rootlocalghost.rook.ui.theme

import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rootlocalghost.rook.R
import com.rootlocalghost.rook.engine.AppFontFamily
import com.rootlocalghost.rook.engine.AppThemeMode

/**
 * Extended semantic tokens that complement Material 3 color roles.
 */
@Immutable
data class RookExtendedColors(
    val limeAccent: Color,
    val limeHover: Color,
    val limeText: Color,
    val limeSoft: Color,
    val onLime: Color,
    val border: Color,
    val success: Color,
    val warning: Color,
    val danger: Color
)

private val RookLightExtendedColors = RookExtendedColors(
    limeAccent = Color(0xFFB8F229),
    limeHover = Color(0xFFA3E018),
    limeText = Color(0xFF3B6300),
    limeSoft = Color(0xFFE9F9C6),
    onLime = Color(0xFF141F0D),
    border = Color(0xFFD8E2CA),
    success = Color(0xFF1E7E34),
    warning = Color(0xFFB45309),
    danger = Color(0xFFC62828)
)

private val RookDarkExtendedColors = RookExtendedColors(
    limeAccent = Color(0xFFC3FF38),
    limeHover = Color(0xFFD2FF66),
    limeText = Color(0xFFC3FF38),
    limeSoft = Color(0xFF253614),
    onLime = Color(0xFF0D110A),
    border = Color(0xFF2C3B22),
    success = Color(0xFF5CE07B),
    warning = Color(0xFFFBBF24),
    danger = Color(0xFFFF6B6B)
)

private val RookBlackExtendedColors = RookExtendedColors(
    limeAccent = Color(0xFFC3FF38),
    limeHover = Color(0xFFD2FF66),
    limeText = Color(0xFFC3FF38),
    limeSoft = Color(0xFF1A240E),
    onLime = Color(0xFF000000),
    border = Color(0xFF262626),
    success = Color(0xFF5CE07B),
    warning = Color(0xFFFBBF24),
    danger = Color(0xFFFF6B6B)
)

private val RookLightColorScheme = lightColorScheme(
    primary = Color(0xFFB8F229),
    onPrimary = Color(0xFF141F0D),
    primaryContainer = Color(0xFFE9F9C6),
    onPrimaryContainer = Color(0xFF141F0D),
    secondary = Color(0xFF4A5A3E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEFF4E8),
    onSecondaryContainer = Color(0xFF141F0D),
    tertiary = Color(0xFF3B6300),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFDFF4B2),
    onTertiaryContainer = Color(0xFF141F0D),
    error = Color(0xFFC62828),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFE5E5),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF7F9F4),
    onBackground = Color(0xFF141F0D),
    surface = Color(0xFFF7F9F4),
    onSurface = Color(0xFF141F0D),
    surfaceVariant = Color(0xFFEFF4E8),
    onSurfaceVariant = Color(0xFF4A5A3E),
    outline = Color(0xFF7B8C6B),
    outlineVariant = Color(0xFFD8E2CA),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFEFF4E8),
    surfaceContainerHigh = Color(0xFFE7EFE0),
    surfaceContainerHighest = Color(0xFFDFE8D5)
)

private val RookDarkColorScheme = darkColorScheme(
    primary = Color(0xFFC3FF38),
    onPrimary = Color(0xFF0D110A),
    primaryContainer = Color(0xFF253614),
    onPrimaryContainer = Color(0xFFF1F6EA),
    secondary = Color(0xFF9DB08E),
    onSecondary = Color(0xFF0D110A),
    secondaryContainer = Color(0xFF1F2918),
    onSecondaryContainer = Color(0xFFF1F6EA),
    tertiary = Color(0xFFD2FF66),
    onTertiary = Color(0xFF0D110A),
    tertiaryContainer = Color(0xFF2C3B22),
    onTertiaryContainer = Color(0xFFF1F6EA),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF2B0000),
    errorContainer = Color(0xFF5A1A1A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0D110A),
    onBackground = Color(0xFFF1F6EA),
    surface = Color(0xFF0D110A),
    onSurface = Color(0xFFF1F6EA),
    surfaceVariant = Color(0xFF1F2918),
    onSurfaceVariant = Color(0xFF9DB08E),
    outline = Color(0xFF5D704F),
    outlineVariant = Color(0xFF2C3B22),
    surfaceContainerLowest = Color(0xFF080B06),
    surfaceContainerLow = Color(0xFF151C10),
    surfaceContainer = Color(0xFF1F2918),
    surfaceContainerHigh = Color(0xFF26331E),
    surfaceContainerHighest = Color(0xFF2F3E26)
)

private val RookBlackColorScheme = darkColorScheme(
    primary = Color(0xFFC3FF38),
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF1A240E),
    onPrimaryContainer = Color(0xFFF5F5F5),
    secondary = Color(0xFFA3A3A3),
    onSecondary = Color(0xFF000000),
    secondaryContainer = Color(0xFF141414),
    onSecondaryContainer = Color(0xFFF5F5F5),
    tertiary = Color(0xFFD2FF66),
    onTertiary = Color(0xFF000000),
    tertiaryContainer = Color(0xFF262626),
    onTertiaryContainer = Color(0xFFF5F5F5),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF2B0000),
    errorContainer = Color(0xFF3E1212),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF5F5F5),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFF5F5F5),
    surfaceVariant = Color(0xFF141414),
    onSurfaceVariant = Color(0xFFA3A3A3),
    outline = Color(0xFF525252),
    outlineVariant = Color(0xFF262626),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0A0A0A),
    surfaceContainer = Color(0xFF141414),
    surfaceContainerHigh = Color(0xFF1C1C1C),
    surfaceContainerHighest = Color(0xFF262626)
)

// Material 3 Expressive corner scale (nested radii follow inner = outer - padding).
val RookShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@OptIn(ExperimentalTextApi::class)
private fun variableFontFamily(resId: Int): FontFamily = FontFamily(
    Font(
        resId = resId,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(FontWeight.Normal.weight))
    ),
    Font(
        resId = resId,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(FontWeight.Medium.weight))
    ),
    Font(
        resId = resId,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(FontWeight.SemiBold.weight))
    ),
    Font(
        resId = resId,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(FontWeight.Bold.weight))
    )
)

val GoogleSansRoundedFamily: FontFamily = variableFontFamily(R.font.google_sans_rounded)
val PlusJakartaSansFamily: FontFamily = variableFontFamily(R.font.plus_jakarta_sans)
val InterFamily: FontFamily = variableFontFamily(R.font.inter)
val JetBrainsMonoFamily: FontFamily = variableFontFamily(R.font.jetbrains_mono)

fun buildRookTypography(appFont: AppFontFamily): Typography {
    val headingFont = when (appFont) {
        AppFontFamily.GOOGLE_SANS_ROUNDED -> GoogleSansRoundedFamily
        AppFontFamily.EDITORIAL -> PlusJakartaSansFamily
        AppFontFamily.SYSTEM -> FontFamily.Default
    }
    val bodyFont = when (appFont) {
        AppFontFamily.GOOGLE_SANS_ROUNDED -> GoogleSansRoundedFamily
        AppFontFamily.EDITORIAL -> InterFamily
        AppFontFamily.SYSTEM -> FontFamily.Default
    }
    return Typography(
        displaySmall = TextStyle(
            fontFamily = headingFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 36.sp,
            lineHeight = 44.sp,
            letterSpacing = (-0.25).sp
        ),
        headlineSmall = TextStyle(
            fontFamily = headingFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 24.sp,
            lineHeight = 32.sp
        ),
        titleLarge = TextStyle(
            fontFamily = headingFont,
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
            lineHeight = 28.sp
        ),
        titleMedium = TextStyle(
            fontFamily = headingFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            letterSpacing = 0.1.sp
        ),
        titleSmall = TextStyle(
            fontFamily = headingFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.1.sp
        ),
        bodyLarge = TextStyle(
            fontFamily = bodyFont,
            fontWeight = FontWeight.Normal,
            fontSize = 16.sp,
            lineHeight = 24.sp
        ),
        bodyMedium = TextStyle(
            fontFamily = bodyFont,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 20.sp
        ),
        bodySmall = TextStyle(
            fontFamily = bodyFont,
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            lineHeight = 16.sp
        ),
        labelLarge = TextStyle(
            fontFamily = bodyFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.1.sp
        ),
        labelMedium = TextStyle(
            fontFamily = bodyFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.4.sp
        ),
        labelSmall = TextStyle(
            fontFamily = bodyFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.4.sp
        )
    )
}

val LocalReducedMotion = staticCompositionLocalOf { false }
val LocalRookColors = staticCompositionLocalOf { RookLightExtendedColors }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RookTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    fontFamily: AppFontFamily = AppFontFamily.GOOGLE_SANS_ROUNDED,
    dynamicColor: Boolean = false,
    reducedMotionOverride: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        AppThemeMode.SYSTEM -> systemDark
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK, AppThemeMode.BLACK -> true
    }
    val useBlack = themeMode == AppThemeMode.BLACK

    val systemAnimScale = try {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
    } catch (_: Exception) {
        1f
    }
    val reducedMotion = reducedMotionOverride || systemAnimScale == 0f

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (useBlack) {
                dynamicDarkColorScheme(context).copy(
                    background = Color(0xFF000000),
                    surface = Color(0xFF000000),
                    surfaceContainerLowest = Color(0xFF000000),
                    surfaceContainerLow = Color(0xFF0A0A0A),
                    surfaceContainer = Color(0xFF141414)
                )
            } else if (useDark) {
                dynamicDarkColorScheme(context)
            } else {
                dynamicLightColorScheme(context)
            }
        }
        useBlack -> RookBlackColorScheme
        useDark -> RookDarkColorScheme
        else -> RookLightColorScheme
    }

    val extendedColors = when {
        useBlack -> RookBlackExtendedColors
        useDark -> RookDarkExtendedColors
        else -> RookLightExtendedColors
    }

    val typography = remember(fontFamily) { buildRookTypography(fontFamily) }
    val motionScheme = if (reducedMotion) {
        MotionScheme.standard()
    } else {
        MotionScheme.expressive()
    }

    CompositionLocalProvider(
        LocalReducedMotion provides reducedMotion,
        LocalRookColors provides extendedColors
    ) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = motionScheme,
            shapes = RookShapes,
            typography = typography,
            content = content
        )
    }
}
