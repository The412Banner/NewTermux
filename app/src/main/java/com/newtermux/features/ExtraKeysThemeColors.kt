package com.newtermux.features

import android.content.Context
import android.graphics.Color
import androidx.core.graphics.ColorUtils
import com.termux.shared.termux.extrakeys.ExtraKeysView
import com.termux.shared.theme.ThemeUtils

/**
 * Colors of the extra keys. When "Use terminal colors for extra keys" is on (off by default), keys
 * take the terminal theme's text color, active CTRL / ALT / SHIFT / FN the app accent, and a
 * pressed key a faint tint of the text color; the keys sit flat on the theme's background. With
 * the new look's rounded keys, only the labels change: the key and bar colors stay the new look's.
 * Turned off, the app style's fixed colors are used on black.
 */
object ExtraKeysThemeColors {
    private const val PREFS = "newtermux_settings"
    const val KEY = "extra_keys_terminal_colors"

    /** Pressed key: the text colour at about 15 %. */
    private const val PRESSED_ALPHA = 0x26

    @JvmStatic
    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY, false)

    @JvmStatic
    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, enabled).apply()
    }

    /** True when [apply] uses the terminal colors for these colors, so the bar behind should too. */
    @JvmStatic
    fun usesTerminalColors(context: Context, terminalForeground: Int?): Boolean =
        isEnabled(context) && terminalForeground != null

    /** Recolors [view]. The colors are null when no terminal colors are known yet. The view's own
     * background becomes [terminalBackground], or transparent (the bar's color) when turned off or
     * when the view has the new look's rounded keys. */
    @JvmStatic
    fun apply(view: ExtraKeysView, terminalForeground: Int?, terminalBackground: Int?) {
        val ctx = view.context
        val bg = terminalBackground?.let { it or (0xFF shl 24) }
        view.setBackgroundColor(
            if (usesTerminalColors(ctx, terminalForeground) && bg != null && !view.isModernStyle) bg
            else Color.TRANSPARENT,
        )
        if (usesTerminalColors(ctx, terminalForeground)) {
            val fg = terminalForeground!! or (0xFF shl 24)
            val pressed = ColorUtils.setAlphaComponent(fg, PRESSED_ALPHA)
            view.applyButtonColors(fg, NewTermuxTheme.getAccentColor(ctx), Color.TRANSPARENT, pressed)
            // The popup bubble floats over the terminal, so it gets the pressed tint made opaque.
            view.setPopupBackgroundColor(ColorUtils.compositeColors(pressed, bg ?: Color.BLACK))
        } else {
            view.setPopupBackgroundColor(null)
            view.applyButtonColors(
                ThemeUtils.getSystemAttrColor(ctx, ExtraKeysView.ATTR_BUTTON_TEXT_COLOR, ExtraKeysView.DEFAULT_BUTTON_TEXT_COLOR),
                ThemeUtils.getSystemAttrColor(ctx, ExtraKeysView.ATTR_BUTTON_ACTIVE_TEXT_COLOR, ExtraKeysView.DEFAULT_BUTTON_ACTIVE_TEXT_COLOR),
                ThemeUtils.getSystemAttrColor(ctx, ExtraKeysView.ATTR_BUTTON_BACKGROUND_COLOR, ExtraKeysView.DEFAULT_BUTTON_BACKGROUND_COLOR),
                ThemeUtils.getSystemAttrColor(ctx, ExtraKeysView.ATTR_BUTTON_ACTIVE_BACKGROUND_COLOR, ExtraKeysView.DEFAULT_BUTTON_ACTIVE_BACKGROUND_COLOR),
            )
        }
    }
}
