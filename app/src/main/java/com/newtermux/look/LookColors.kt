package com.newtermux.look

import android.content.Context
import androidx.core.graphics.ColorUtils
import com.newtermux.features.NewTermuxTheme
import com.termux.terminal.TerminalSession
import com.termux.terminal.TextStyle

/** Colors for the new look, derived from the terminal theme and the accent color. ARGB ints. */
data class LookColors(
    val bg: Int,
    val fg: Int,
    val accent: Int,
    val onAccent: Int,
    val dim: Int,
    val panel: Int,
    val panel2: Int,
    val line: Int,
    val keyBg: Int,
    val keyPressed: Int,
    val surround: Int,
    val bar: Int,
    val red: Int,
    val green: Int,
    val yellow: Int,
    val blue: Int,
    val isLight: Boolean,
    /** Terminal palette (for colored command output). */
    val palette: IntArray,
) {
    companion object {
        const val CLAUDE_ORANGE = 0xFFD97757.toInt()

        @JvmStatic
        fun mix(a: Int, b: Int, t: Float): Int = ColorUtils.blendARGB(a, b, t)

        @JvmStatic
        fun from(ctx: Context, session: TerminalSession?): LookColors {
            val palette = session?.emulator?.mColors?.mCurrentColors?.clone()
                ?: com.termux.terminal.TerminalColors.COLOR_SCHEME.mDefaultColors.clone()
            val bg = palette[TextStyle.COLOR_INDEX_BACKGROUND] or 0xFF000000.toInt()
            val fg = palette[TextStyle.COLOR_INDEX_FOREGROUND] or 0xFF000000.toInt()
            val accent = NewTermuxTheme.getAccentColor(ctx)
            val light = ColorUtils.calculateLuminance(bg) > 0.5
            val onAccent = if (ColorUtils.calculateLuminance(accent) > 0.55) 0xFF15151A.toInt() else 0xFFFFFFFF.toInt()
            val black = 0xFF000000.toInt()
            return LookColors(
                bg = bg,
                fg = fg,
                accent = accent,
                onAccent = onAccent,
                dim = mix(fg, bg, 0.45f),
                panel = mix(bg, fg, if (light) 0.035f else 0.05f),
                panel2 = mix(bg, fg, if (light) 0.07f else 0.11f),
                line = mix(bg, fg, if (light) 0.12f else 0.15f),
                keyBg = mix(bg, fg, if (light) 0.08f else 0.10f),
                keyPressed = mix(bg, accent, 0.45f),
                surround = if (light) mix(bg, black, 0.06f) else mix(bg, black, 0.35f),
                bar = if (light) mix(bg, black, 0.04f) else mix(bg, black, 0.25f),
                red = palette[1] or 0xFF000000.toInt(),
                green = palette[2] or 0xFF000000.toInt(),
                yellow = palette[3] or 0xFF000000.toInt(),
                blue = palette[4] or 0xFF000000.toInt(),
                isLight = light,
                palette = palette,
            )
        }
    }

    override fun equals(other: Any?): Boolean =
        other is LookColors && other.bg == bg && other.fg == fg && other.accent == accent && other.palette.contentEquals(palette)

    override fun hashCode(): Int = (bg * 31 + fg) * 31 + accent
}
