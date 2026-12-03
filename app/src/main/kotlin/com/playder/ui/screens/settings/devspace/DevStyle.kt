// colours, type and small helpers shared by the dev spaces page

package com.playder.ui.screens.settings.devspace

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.playder.ui.theme.InterFontFamily
import com.playder.ui.theme.PlayderTheme

// the mock's measures: 34dp page sides, 24dp cards
internal val DevSideInset = 34.dp
internal val DevCardCorner = 24.dp
internal val DevCardPad = 20.dp

internal val DevCard: Color @Composable @ReadOnlyComposable get() = PlayderTheme.colors.surface
internal val DevRow: Color @Composable @ReadOnlyComposable get() = PlayderTheme.colors.surfaceControl
internal val DevMuted: Color @Composable @ReadOnlyComposable get() = PlayderTheme.colors.textSecondary
internal val DevPill: Color @Composable @ReadOnlyComposable get() = PlayderTheme.colors.surfaceElevated
internal val DevRule: Color @Composable @ReadOnlyComposable get() = PlayderTheme.colors.divider
internal val DevLinkText: Color @Composable @ReadOnlyComposable get() = PlayderTheme.colors.textSecondary

@Composable
internal fun devText(
    size: Float,
    weight: FontWeight = FontWeight.Bold,
    color: Color = PlayderTheme.colors.textPrimary,
    tracking: Float = -0.4f,
) = TextStyle(fontFamily = InterFontFamily, fontWeight = weight, fontSize = size.sp, letterSpacing = tracking.sp, color = color)

/** a big figure's size in dp, so it follows the card's width rather than the font-size setting */
@Composable
internal fun devFigureSp(dp: Float): TextUnit = with(LocalDensity.current) { dp.dp.toSp() }

internal fun Context.openDevUrl(url: String) {
    runCatching {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
