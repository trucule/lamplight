package com.etducky.lamplight.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme as PhoneTheme
import androidx.compose.material3.darkColorScheme as phoneDarkColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Typography
import androidx.tv.material3.darkColorScheme
import com.etducky.lamplight.R

// The artwork is the color in this app. The interface around it stays in five quiet tones.
val Ink = Color(0xFF10131A)
val Slate = Color(0xFF1B2029)
val Mist = Color(0xFFAEB6C2)
val Paper = Color(0xFFF2EEE6)
val Lamp = Color(0xFFF2B45C)

/** A switched-on chip. Dimmer than focus, so "selected" and "where the remote is" never look alike. */
private val LampDim = Color(0xFF5A4A2C)

val SCREEN_PADDING = 48.dp
val CARD_SHAPE = RoundedCornerShape(10.dp)
private const val FOCUS_SCALE = 1.06f

/** Barlow for reading, and its condensed cut for titles, the way a film poster sets a name. */
private val Body = FontFamily(
    Font(R.font.barlow_regular, FontWeight.Normal),
    Font(R.font.barlow_medium, FontWeight.Medium),
)
private val Display = FontFamily(Font(R.font.barlow_condensed_semibold, FontWeight.SemiBold))

private fun TextStyle.body(weight: FontWeight = FontWeight.Normal) = copy(fontFamily = Body, fontWeight = weight)

private fun TextStyle.display() = copy(fontFamily = Display, fontWeight = FontWeight.SemiBold)

private fun appTypography(): Typography {
    val base = Typography()
    return Typography(
        displayMedium = base.displayMedium.display(),
        displaySmall = base.displaySmall.display(),
        headlineLarge = base.headlineLarge.display(),
        headlineMedium = base.headlineMedium.display(),
        headlineSmall = base.headlineSmall.display(),
        titleLarge = base.titleLarge.body(FontWeight.Medium),
        titleMedium = base.titleMedium.body(FontWeight.Medium),
        titleSmall = base.titleSmall.body(FontWeight.Medium),
        bodyLarge = base.bodyLarge.body(),
        bodyMedium = base.bodyMedium.body(),
        bodySmall = base.bodySmall.body(),
        labelLarge = base.labelLarge.body(FontWeight.Medium),
        labelMedium = base.labelMedium.body(FontWeight.Medium),
        labelSmall = base.labelSmall.body(FontWeight.Medium),
    )
}

private val AppColors = darkColorScheme(
    primary = Lamp,
    onPrimary = Ink,
    background = Ink,
    onBackground = Paper,
    surface = Ink,
    onSurface = Paper,
    surfaceVariant = Slate,
    onSurfaceVariant = Mist,
    secondaryContainer = LampDim,
    onSecondaryContainer = Paper,
)

/** The TV theme styles the app. The phone theme only exists so text fields render dark. */
@Composable
fun AppTheme(videoShowing: Boolean = false, content: @Composable () -> Unit) {
    PhoneTheme(colorScheme = phoneDarkColors(surface = Ink, onSurface = Paper, primary = Lamp)) {
        MaterialTheme(colorScheme = AppColors, typography = appTypography()) {
            // The video sits underneath the interface, so the backdrop steps aside while it plays.
            val backdrop = if (videoShowing) Color.Transparent else MaterialTheme.colorScheme.surface
            Box(Modifier.fillMaxSize().background(backdrop)) {
                CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) { content() }
            }
        }
    }
}

/**
 * Every button in the app. Resting buttons are quiet, the focused one turns paper white,
 * and the single main action on a screen is lamp yellow.
 */
@Composable
fun PillButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val click = rememberClick(onClick)
    Button(
        onClick = click,
        modifier = modifier.tap(click, onLongClick),
        onLongClick = onLongClick,
        colors = ButtonDefaults.colors(
            containerColor = if (primary) Lamp else Slate,
            contentColor = if (primary) Ink else Paper,
            focusedContainerColor = Paper,
            focusedContentColor = Ink,
        ),
        content = content,
    )
}

/** Every card in the app. Focus lifts the card slightly and draws a paper-white edge around it. */
@Composable
fun AppCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val click = rememberClick(onClick)
    Card(
        onClick = click,
        modifier = modifier.tap(click, onLongClick),
        onLongClick = onLongClick,
        shape = CardDefaults.shape(CARD_SHAPE),
        colors = CardDefaults.colors(containerColor = Slate, contentColor = Paper),
        scale = CardDefaults.scale(focusedScale = FOCUS_SCALE),
        border = CardDefaults.border(focusedBorder = Border(BorderStroke(2.dp, Paper), shape = CARD_SHAPE)),
        content = content,
    )
}
