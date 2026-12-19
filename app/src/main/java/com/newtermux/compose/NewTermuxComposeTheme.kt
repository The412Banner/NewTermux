package com.newtermux.compose

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.newtermux.features.NewTermuxTheme

/**
 * Shared Jetpack Compose theme for the migrated NewTermux screens.
 *
 * The app is a dark, terminal-first experience, so this is a fixed dark
 * Material 3 scheme whose primary/secondary accent is pulled live from the
 * user's chosen accent color ([NewTermuxTheme.getAccentColor]) — keeping the
 * Compose screens visually consistent with the rest of the (View-based) UI.
 */
@Composable
fun NewTermuxComposeTheme(
    context: Context,
    content: @Composable () -> Unit,
) {
    val accent = Color(NewTermuxTheme.getAccentColor(context))
    val colorScheme = darkColorScheme(
        primary = accent,
        onPrimary = Color.Black,
        primaryContainer = accent.copy(alpha = 0.24f),
        onPrimaryContainer = Color(0xFFECECEC),
        secondary = accent,
        onSecondary = Color.Black,
        // Selected segmented buttons and other "secondary" fills. Unset, Material's violet shows.
        secondaryContainer = accent.copy(alpha = 0.24f),
        onSecondaryContainer = Color(0xFFECECEC),
        tertiaryContainer = accent.copy(alpha = 0.12f),
        onTertiaryContainer = Color(0xFFECECEC),
        background = Color(0xFF121212),
        onBackground = Color(0xFFECECEC),
        surface = Color(0xFF1E1E1E),
        onSurface = Color(0xFFECECEC),
        surfaceVariant = Color(0xFF2A2A2A),
        // Neutral greys for dialogs (surfaceContainerHigh), menus and chips. Without these,
        // Material's purple-tinted defaults (#2B2930 and so on) are used.
        surfaceContainerLowest = Color(0xFF0F0F0F),
        surfaceContainerLow = Color(0xFF1A1A1A),
        surfaceContainer = Color(0xFF212121),
        surfaceContainerHigh = Color(0xFF242424),
        surfaceContainerHighest = Color(0xFF333333),
        onSurfaceVariant = Color(0xFFB6B6B6),
        outline = Color(0xFF444444),
        error = Color(0xFFCF6679),
        onError = Color.Black,
    )
    MaterialTheme(
        colorScheme = colorScheme,
        content = content,
    )
}

/**
 * Switch colors that read on the dark greys: when off, a light thumb and a visible border;
 * when disabled, the same shape at 38 %, and disabled-on keeps a hint of the accent.
 */
@Composable
fun ntSwitchColors(): SwitchColors {
    val accent = MaterialTheme.colorScheme.primary
    return SwitchDefaults.colors(
        checkedThumbColor = Color.Black,
        checkedTrackColor = accent,
        checkedBorderColor = accent,
        uncheckedThumbColor = Color(0xFFB6B6B6),
        uncheckedTrackColor = Color(0xFF2A2A2A),
        uncheckedBorderColor = Color(0xFF6A6A6A),
        disabledCheckedThumbColor = Color(0xFF1E1E1E),
        disabledCheckedTrackColor = accent.copy(alpha = 0.38f),
        disabledCheckedBorderColor = accent.copy(alpha = 0.38f),
        disabledUncheckedThumbColor = Color(0xFFB6B6B6).copy(alpha = 0.38f),
        disabledUncheckedTrackColor = Color(0xFF2A2A2A),
        disabledUncheckedBorderColor = Color(0xFF6A6A6A).copy(alpha = 0.38f),
    )
}
