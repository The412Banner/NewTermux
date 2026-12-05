package com.newtermux.features

import android.content.Context
import android.graphics.Color
import androidx.core.graphics.ColorUtils
import com.termux.shared.termux.TermuxConstants
import com.termux.shared.termux.extrakeys.ExtraKeysView
import com.termux.shared.theme.ThemeUtils
import java.util.Properties

/**
 * Colors of the extra keys. When "Use terminal colors for extra keys" is on (the default), keys
 * take the terminal theme's text color, active CTRL / ALT / SHIFT / FN the app accent, and a
 * pressed key a faint tint of the text color; the keys sit flat on the theme's background.
 * Turned off, the app style's fixed colors are used on black.
 */
object ExtraKeysThemeColors {
    private const val PREFS = "newtermux_settings"
    const val KEY = "extra_keys_terminal_colors"

    /** Pressed key: the text colour at about 15 %. */
    private const val PRESSED_ALPHA = 0x26

    @JvmStatic
    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY, true)

    @JvmStatic
    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, enabled).apply()
    }

    /** True when [apply] uses the terminal colors for these colors, so the bar behind should too. */
    @JvmStatic
    fun usesTerminalColors(context: Context, terminalForeground: Int?): Boolean =
        isEnabled(context) && terminalForeground != null

    /** Recolors [view]. The colors are null when no terminal colors are known yet. The view's own
     * background becomes [terminalBackground], or transparent (the bar's black) when turned off. */
    @JvmStatic
    fun apply(view: ExtraKeysView, terminalForeground: Int?, terminalBackground: Int?) {
        val ctx = view.context
        view.setBackgroundColor(
            if (usesTerminalColors(ctx, terminalForeground) && terminalBackground != null) terminalBackground or (0xFF shl 24)
            else Color.TRANSPARENT,
        )
        if (usesTerminalColors(ctx, terminalForeground)) {
            val fg = terminalForeground!! or (0xFF shl 24)
            view.applyButtonColors(
                fg,
                NewTermuxTheme.getAccentColor(ctx),
                Color.TRANSPARENT,
                ColorUtils.setAlphaComponent(fg, PRESSED_ALPHA),
            )
        } else {
            view.applyButtonColors(
                ThemeUtils.getSystemAttrColor(ctx, ExtraKeysView.ATTR_BUTTON_TEXT_COLOR, ExtraKeysView.DEFAULT_BUTTON_TEXT_COLOR),
                ThemeUtils.getSystemAttrColor(ctx, ExtraKeysView.ATTR_BUTTON_ACTIVE_TEXT_COLOR, ExtraKeysView.DEFAULT_BUTTON_ACTIVE_TEXT_COLOR),
                ThemeUtils.getSystemAttrColor(ctx, ExtraKeysView.ATTR_BUTTON_BACKGROUND_COLOR, ExtraKeysView.DEFAULT_BUTTON_BACKGROUND_COLOR),
                ThemeUtils.getSystemAttrColor(ctx, ExtraKeysView.ATTR_BUTTON_ACTIVE_BACKGROUND_COLOR, ExtraKeysView.DEFAULT_BUTTON_ACTIVE_BACKGROUND_COLOR),
            )
        }
    }

    /**
     * Text and background color of the terminal theme, read from `~/.termux/colors.properties`
     * (the file the terminal reads), for screens without a terminal session such as the editor
     * preview. Missing entries use the terminal's defaults: white on black.
     */
    @JvmStatic
    fun themeColors(): Pair<Int, Int> {
        val props = Properties()
        try {
            TermuxConstants.TERMUX_COLOR_PROPERTIES_FILE.takeIf { it.isFile }?.inputStream()?.use { props.load(it) }
        } catch (_: Exception) {
        }
        fun color(key: String, default: Int): Int =
            try { props.getProperty(key)?.trim()?.let { Color.parseColor(it) } ?: default } catch (_: Exception) { default }
        return color("foreground", Color.WHITE) to color("background", Color.BLACK)
    }
}
