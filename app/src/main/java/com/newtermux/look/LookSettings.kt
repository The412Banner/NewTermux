package com.newtermux.look

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Typeface
import com.termux.shared.termux.TermuxConstants
import com.termux.terminal.TerminalEmulator
import java.io.File

/** Settings for the new look: terminal look, shell cards and Claude chat. All off by default. */
object LookSettings {
    private const val PREFS = "newtermux_look"

    const val KEY_FONT = "font"
    const val KEY_LINE_SPACING = "line_spacing"
    const val KEY_EDGE_DP = "edge_dp"
    const val KEY_CURSOR = "cursor"
    const val KEY_SMOOTH = "smooth_lines"
    const val KEY_PANEL = "rounded_panel"
    const val KEY_KEYS = "rounded_keys"
    const val KEY_TABS = "tab_chips"
    const val KEY_CARDS = "shell_cards"
    const val KEY_CARDS_DEFAULT = "cards_default"
    const val KEY_SPLIT = "split_landscape"
    const val KEY_CLAUDE_CMD = "claude_command"
    const val KEY_CHAT_MODE = "chat_mode"
    const val KEY_CHAT_DIR = "chat_dir"
    const val KEY_CHAT_TEXT_SCALE = "chat_text_scale"
    const val KEY_CARDS_TEXT_SCALE = "cards_text_scale"
    const val KEY_CHAT_NOTIFY = "chat_notify"
    const val KEY_CHAT_MODEL = "chat_model"
    const val KEY_CHAT_EFFORT = "chat_effort"
    const val KEY_CHAT_BUTTON = "chat_button"
    const val KEY_CHAT_AVATAR = "chat_avatar"
    const val KEY_HEADER_MASCOT = "header_mascot"

    const val FONT_DEFAULT = "default"
    const val FONT_SYSTEM = "system"
    const val FONT_JETBRAINS = "jetbrains"
    const val FONT_FIRA = "fira"

    val FONTS = listOf(
        FONT_DEFAULT to "Your font (font.ttf)",
        FONT_SYSTEM to "System mono",
        FONT_JETBRAINS to "JetBrains Mono",
        FONT_FIRA to "Fira Code",
    )

    val CURSORS = listOf("default" to "Default", "block" to "Block", "bar" to "Bar", "underline" to "Underline")

    val CHAT_MODES = listOf(
        "default" to "Ask first",
        "acceptEdits" to "Accept edits",
        "plan" to "Plan",
        "bypassPermissions" to "Bypass",
    )

    @JvmStatic
    fun prefs(ctx: Context): SharedPreferences = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    @JvmStatic fun font(ctx: Context): String = prefs(ctx).getString(KEY_FONT, FONT_DEFAULT) ?: FONT_DEFAULT
    @JvmStatic fun lineSpacing(ctx: Context): Float = prefs(ctx).getFloat(KEY_LINE_SPACING, 1f)
    @JvmStatic fun edgeDp(ctx: Context): Int = prefs(ctx).getInt(KEY_EDGE_DP, 0)
    @JvmStatic fun cursor(ctx: Context): String = prefs(ctx).getString(KEY_CURSOR, "default") ?: "default"
    @JvmStatic fun smoothLines(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_SMOOTH, false)
    @JvmStatic fun roundedPanel(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_PANEL, false)
    @JvmStatic fun roundedKeys(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_KEYS, false)
    @JvmStatic fun tabChips(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_TABS, false)
    @JvmStatic fun shellCards(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_CARDS, false)
    @JvmStatic fun cardsByDefault(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_CARDS_DEFAULT, false)
    @JvmStatic fun splitLandscape(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_SPLIT, true)
    @JvmStatic fun claudeCommandSetting(ctx: Context): String = prefs(ctx).getString(KEY_CLAUDE_CMD, "") ?: ""
    @JvmStatic fun chatMode(ctx: Context): String = prefs(ctx).getString(KEY_CHAT_MODE, "bypassPermissions") ?: "bypassPermissions"
    @JvmStatic fun textScale(ctx: Context, key: String): Float = prefs(ctx).getFloat(key, 1f)
    @JvmStatic fun chatNotify(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_CHAT_NOTIFY, true)
    @JvmStatic fun chatModel(ctx: Context): String = prefs(ctx).getString(KEY_CHAT_MODEL, "") ?: ""
    @JvmStatic fun chatEffort(ctx: Context): String = prefs(ctx).getString(KEY_CHAT_EFFORT, "") ?: ""
    @JvmStatic fun chatButton(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_CHAT_BUTTON, true)
    @JvmStatic fun chatAvatar(ctx: Context): String = prefs(ctx).getString(KEY_CHAT_AVATAR, "claude") ?: "claude"
    @JvmStatic fun headerMascot(ctx: Context): String = prefs(ctx).getString(KEY_HEADER_MASCOT, "termy") ?: "termy"
    @JvmStatic fun chatDirSetting(ctx: Context): String = prefs(ctx).getString(KEY_CHAT_DIR, "") ?: ""

    @JvmStatic fun setString(ctx: Context, key: String, value: String) = prefs(ctx).edit().putString(key, value).apply()
    @JvmStatic fun setBool(ctx: Context, key: String, value: Boolean) = prefs(ctx).edit().putBoolean(key, value).apply()
    @JvmStatic fun setFloat(ctx: Context, key: String, value: Float) = prefs(ctx).edit().putFloat(key, value).apply()
    @JvmStatic fun setInt(ctx: Context, key: String, value: Int) = prefs(ctx).edit().putInt(key, value).apply()

    /** Turns the whole terminal look on (or back to today's look). Shell cards and chat are separate. */
    @JvmStatic
    fun applyLookPreset(ctx: Context, on: Boolean) {
        prefs(ctx).edit()
            .putFloat(KEY_LINE_SPACING, if (on) 1.2f else 1f)
            .putInt(KEY_EDGE_DP, if (on) 8 else 0)
            .putString(KEY_CURSOR, if (on) "bar" else "default")
            .putBoolean(KEY_SMOOTH, on)
            .putBoolean(KEY_PANEL, on)
            .putBoolean(KEY_KEYS, on)
            .putBoolean(KEY_TABS, on)
            .apply()
    }

    /** Cursor style chosen here, or null to keep the one from termux.properties. */
    @JvmStatic
    fun cursorStyleOverride(ctx: Context): Int? = when (cursor(ctx)) {
        "block" -> TerminalEmulator.TERMINAL_CURSOR_STYLE_BLOCK
        "bar" -> TerminalEmulator.TERMINAL_CURSOR_STYLE_BAR
        "underline" -> TerminalEmulator.TERMINAL_CURSOR_STYLE_UNDERLINE
        else -> null
    }

    /** Terminal typeface for the chosen font; "default" keeps ~/.termux/font.ttf when present. */
    @JvmStatic
    fun typeface(ctx: Context, userFont: File): Typeface {
        val asset = when (font(ctx)) {
            FONT_JETBRAINS -> "fonts/JetBrainsMono-Regular.ttf"
            FONT_FIRA -> "fonts/FiraCode-Regular.ttf"
            FONT_SYSTEM -> return Typeface.MONOSPACE
            else -> null
        }
        if (asset != null) {
            runCatching { return Typeface.createFromAsset(ctx.assets, asset) }
        }
        return if (userFont.exists() && userFont.length() > 0) {
            runCatching { Typeface.createFromFile(userFont) }.getOrDefault(Typeface.MONOSPACE)
        } else Typeface.MONOSPACE
    }

    // ------------------------------------------------------------------ Claude command

    private val prefix get() = TermuxConstants.TERMUX_PREFIX_DIR_PATH

    /** Finds Claude Code: in Termux itself, or in a proot-distro container (/root/.local/bin/claude). */
    /**
     * True if the path exists, also for a symlink whose target only resolves inside the container
     * (Claude's installer links ~/.local/bin/claude to /root/.local/share/..., which the host
     * can't follow).
     */
    private fun entryExists(f: File): Boolean =
        f.exists() || runCatching { android.system.Os.lstat(f.path); true }.getOrDefault(false)

    /** True when a Claude command is set or Claude Code is found in Termux or a proot-distro container. */
    @JvmStatic
    fun claudeInstalled(ctx: Context): Boolean =
        claudeCommandSetting(ctx).isNotBlank() || findClaudeCommand() != null

    @JvmStatic
    fun detectClaudeCommand(): String = findClaudeCommand() ?: "claude"

    private fun findClaudeCommand(): String? {
        if (entryExists(File("$prefix/bin/claude"))) return "claude"
        val base = File("$prefix/var/lib/proot-distro")
        val candidates = listOf("/root/.local/bin/claude", "/usr/local/bin/claude", "/usr/bin/claude")
        for (layout in listOf("containers", "installed-rootfs")) {
            val dirs = File(base, layout).listFiles() ?: continue
            for (d in dirs.sortedBy { it.name }) {
                val root = if (layout == "containers") File(d, "rootfs") else d
                for (c in candidates) {
                    if (entryExists(File(root, c.removePrefix("/")))) {
                        return "proot-distro login ${d.name} -- env IS_SANDBOX=1 $c"
                    }
                }
            }
        }
        return null
    }

    @JvmStatic
    fun claudeCommand(ctx: Context): String = claudeCommandSetting(ctx).trim().ifEmpty { detectClaudeCommand() }

    /** True when the command runs Claude inside a proot-distro container. */
    @JvmStatic
    fun isProotCommand(cmd: String): Boolean = cmd.contains("proot-distro") && cmd.contains(" -- ")

    @JvmStatic
    fun defaultChatDir(ctx: Context): String {
        val set = chatDirSetting(ctx).trim()
        if (set.isNotEmpty()) return set
        return if (isProotCommand(claudeCommand(ctx))) "/root" else TermuxConstants.TERMUX_HOME_DIR_PATH
    }
}
