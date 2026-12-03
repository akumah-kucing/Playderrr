// Theme.kt

package com.playder.ui.theme

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.palette.graphics.Palette
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.rememberDynamicColorScheme
import com.materialkolor.score.Score
import com.playder.constants.DarkModeKey
import com.playder.ui.screens.DarkMode
import com.playder.utils.rememberEnumPreference

val DefaultThemeColor = Color(0xFF8E8E8E)

@Immutable
data class PlayderColors(
    val isDark: Boolean,
    val pureBlack: Boolean,
    val page: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val surfaceSubtle: Color,
    val surfaceElevated: Color,
    val surfaceControl: Color,
    val divider: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val chromeBg: Color,
    val chromeOutline: Color,
    val chromeHighlight: Color,
    val chromeContent: Color,
    val sheetSurface: Color,
    val sheetRow: Color,
    val toastCard: Color,
    val toastSquare: Color,
    val bone: Color,
    val actionContainer: Color,
    val actionContent: Color,
)

private val DarkPlayderColors = PlayderColors(
    isDark = true,
    pureBlack = false,
    page = Color.Black,
    surface = Color(0xFF141416),
    surfaceRaised = Color(0xFF1C1C1F),
    surfaceSubtle = Color(0xFF121214),
    surfaceElevated = Color(0xFF282830),
    surfaceControl = Color(0xFF2C2C2E),
    divider = Color(0xFF232326),
    textPrimary = Color.White,
    textSecondary = Color(0xFF9A9AA0),
    textTertiary = Color(0xFF77777D),
    chromeBg = Color(0xFF131313),
    chromeOutline = Color.White.copy(alpha = 0.05f),
    chromeHighlight = Color.White.copy(alpha = 0.10f),
    chromeContent = Color.White,
    sheetSurface = Color(0xFF0B0B0C),
    sheetRow = Color(0xFF161619),
    toastCard = Color(0xFF1E1E1E),
    toastSquare = Color(0xFFD9D9D9),
    bone = Color(0xFF1C1C1F),
    actionContainer = Color.White,
    actionContent = Color.Black,
)

private val PureBlackPlayderColors = DarkPlayderColors.copy(
    pureBlack = true,
    chromeBg = Color.Black,
    sheetSurface = Color.Black,
)

private val LightPlayderColors = PlayderColors(
    isDark = false,
    pureBlack = false,
    page = Color.White,
    surface = Color(0xFFF2F2F7),
    surfaceRaised = Color.White,
    surfaceSubtle = Color(0xFFF9F9FB),
    surfaceElevated = Color(0xFFE5E5EA),
    surfaceControl = Color(0xFFD1D1D6),
    divider = Color(0x4A3C3C43),
    textPrimary = Color(0xFF000000),
    textSecondary = Color(0x993C3C43),
    textTertiary = Color(0x4D3C3C43),
    chromeBg = Color(0xFFF2F2F7),
    chromeOutline = Color(0xFF3C3C43).copy(alpha = 0.12f),
    chromeHighlight = Color(0xFF3C3C43).copy(alpha = 0.08f),
    chromeContent = Color(0xFF000000),
    sheetSurface = Color(0xFFF2F2F7),
    sheetRow = Color.White,
    toastCard = Color(0xFFF9F9FB),
    toastSquare = Color(0xFFE5E5EA),
    bone = Color(0xFFF2F2F7),
    actionContainer = Color(0xFF007AFF),
    actionContent = Color.White,
)

val LocalPlayderColors = staticCompositionLocalOf { DarkPlayderColors }
val LocalIsDarkTheme = staticCompositionLocalOf { true }

object PlayderTheme {
    val colors: PlayderColors
        @Composable
        @ReadOnlyComposable
        get() = LocalPlayderColors.current

    val isDark: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalIsDarkTheme.current
}

@Composable
fun rememberIsDarkTheme(): Boolean {
    val darkMode by rememberEnumPreference(DarkModeKey, defaultValue = DarkMode.AUTO)
    val systemDark = isSystemInDarkTheme()
    return when (darkMode) {
        DarkMode.ON -> true
        DarkMode.OFF -> false
        DarkMode.AUTO -> systemDark
    }
}

@Composable
fun PlayderTheme(
    darkTheme: Boolean = rememberIsDarkTheme(),
    pureBlack: Boolean = false,
    content: @Composable () -> Unit,
) {
    // Dynamic (Material You) colour is deliberately not used - the app ships its own palette.
    // The branch is gone rather than dead-but-present: dynamic*ColorScheme is API 31.
    val baseColorScheme = remember(darkTheme) {
        if (darkTheme) {
            darkColorScheme(
                primary = Color(0xFFE0E0E0),
                onPrimary = Color.Black,
                primaryContainer = Color(0xFF333333),
                onPrimaryContainer = Color.White,
                secondary = Color(0xFFB0B0B0),
                onSecondary = Color.Black,
                secondaryContainer = Color(0xFF2C2C2C),
                onSecondaryContainer = Color.White,
                background = Color.Black,
                onBackground = Color.White,
                surface = Color.Black,
                onSurface = Color.White,
                surfaceVariant = Color(0xFF1A1A1A),
                onSurfaceVariant = Color(0xFF9A9AA0),
                surfaceContainer = Color(0xFF141416),
                surfaceContainerHigh = Color(0xFF1C1C1F),
                surfaceContainerHighest = Color(0xFF282830),
                surfaceContainerLow = Color(0xFF0E0E10),
                outline = Color(0xFF2C2C2E),
                outlineVariant = Color(0xFF232326),
                surfaceTint = Color.Black
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF007AFF),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFDCEBFF),
                onPrimaryContainer = Color(0xFF001D3D),
                secondary = Color(0xFF5856D6),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFE5E5EA),
                onSecondaryContainer = Color(0xFF1C1C1E),
                background = Color.White,
                onBackground = Color(0xFF000000),
                surface = Color.White,
                onSurface = Color(0xFF000000),
                surfaceVariant = Color(0xFFF2F2F7),
                onSurfaceVariant = Color(0xFF3C3C43),
                surfaceContainer = Color(0xFFF2F2F7),
                surfaceContainerHigh = Color(0xFFE5E5EA),
                surfaceContainerHighest = Color(0xFFD1D1D6),
                surfaceContainerLow = Color(0xFFF9F9FB),
                outline = Color(0x4A3C3C43),
                outlineVariant = Color(0xFFD1D1D6),
                surfaceTint = Color.White
            )
        }
    }

    val colorScheme = remember(baseColorScheme, pureBlack, darkTheme) {
        if (darkTheme && pureBlack) {
            baseColorScheme.pureBlack(true)
        } else {
            baseColorScheme
        }
    }

    val playderColors = remember(darkTheme, pureBlack) {
        when {
            !darkTheme -> LightPlayderColors
            pureBlack -> PureBlackPlayderColors
            else -> DarkPlayderColors
        }
    }

    CompositionLocalProvider(
        LocalPlayderColors provides playderColors,
        LocalIsDarkTheme provides darkTheme,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
        ) {
            ProvideTextStyle(
                value = AppTypography.bodyLarge,
                content = content
            )
        }
    }
}

fun Bitmap.extractThemeColor(): Color {
    val colorsToPopulation = Palette.from(this)
        .maximumColorCount(8)
        .generate()
        .swatches
        .associate { it.rgb to it.population }
    val rankedColors = Score.score(colorsToPopulation)
    return Color(rankedColors.first())
}

fun Bitmap.extractGradientColors(): List<Color> {
    val extractedColors = Palette.from(this)
        .maximumColorCount(64)
        .generate()
        .swatches
        .associate { it.rgb to it.population }

    val orderedColors = Score.score(extractedColors, 2, 0xff4285f4.toInt(), true)
        .sortedByDescending { Color(it).luminance() }

    return if (orderedColors.size >= 2)
        listOf(Color(orderedColors[0]), Color(orderedColors[1]))
    else
        listOf(Color(0xFF595959), Color(0xFF0D0D0D))
}

fun ColorScheme.pureBlack(apply: Boolean) =
    if (apply) copy(
        surface = Color.Black,
        background = Color.Black
    ) else this

val ColorSaver = object : Saver<Color, Int> {
    override fun restore(value: Int): Color = Color(value)
    override fun SaverScope.save(value: Color): Int = value.toArgb()
}
