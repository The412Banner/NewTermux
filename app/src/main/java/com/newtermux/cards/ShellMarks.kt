package com.newtermux.cards

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.termux.shared.termux.TermuxConstants
import com.termux.terminal.ShellIntegration
import com.termux.terminal.TextStyle
import java.io.File

/**
 * Installs the zsh hook that sends command marks (OSC 133) and the current folder (OSC 7), so
 * NewTermux can show each command and its output as a card. The hook lives in its own file and
 * ~/.zshrc gets one marked line that sources it; turning shell cards off removes that line.
 */
object ShellMarks {
    private const val MARKER = "# NewTermux shell cards"
    private val home get() = TermuxConstants.TERMUX_HOME_DIR_PATH
    private val hookFile get() = File(home, ".config/newtermux/shell-marks.zsh")
    private val zshrc get() = File(home, ".zshrc")

    private val HOOK = """
# NewTermux shell cards: marks where each command starts and ends (OSC 133) and the
# current folder (OSC 7). Sourced from ~/.zshrc; turn off in Settings > Shell cards & Claude chat.
[[ -o interactive ]] || return 0
[[ -n "${'$'}TMUX" || -n "${'$'}NT_SHELL_MARKS" || "${'$'}TERM" == dumb ]] && return 0
NT_SHELL_MARKS=1
autoload -Uz add-zsh-hook
_nt_urlencode() {
  emulate -L zsh
  local LC_ALL=C s="${'$'}1" out="" c hex
  local -i i
  for (( i = 1; i <= ${'$'}{#s}; i++ )); do
    c="${'$'}{s[i]}"
    case "${'$'}c" in
      [a-zA-Z0-9.~_/-]) out+="${'$'}c" ;;
      *) printf -v hex '%%%02X' "'${'$'}c"; out+="${'$'}hex" ;;
    esac
  done
  print -rn -- "${'$'}out"
}
_nt_precmd_first() {
  local ec=${'$'}?
  if [[ -n "${'$'}_nt_running" ]]; then
    print -rn -- ${'$'}'\e]133;D;'"${'$'}ec"${'$'}'\a'
    unset _nt_running
  fi
  print -rn -- ${'$'}'\e]7;file://'"${'$'}{HOST}${'$'}(_nt_urlencode "${'$'}PWD")"${'$'}'\a'
  print -rn -- ${'$'}'\e]133;A\a'
}
_nt_precmd_last() {
  [[ "${'$'}PS1" == *${'$'}'\e]133;B\a'* ]] || PS1="${'$'}PS1%{"${'$'}'\e]133;B\a'"%}"
}
_nt_preexec() {
  _nt_running=1
  print -rn -- ${'$'}'\e]133;C;cmdline_url='"${'$'}(_nt_urlencode "${'$'}{1[1,1500]}")"${'$'}'\a'
}
precmd_functions=(_nt_precmd_first ${'$'}{precmd_functions[@]:#_nt_precmd_first})
add-zsh-hook precmd _nt_precmd_last
add-zsh-hook preexec _nt_preexec
""".trimStart()

    private val SOURCE_LINE = "[ -f \"\$HOME/.config/newtermux/shell-marks.zsh\" ] && source \"\$HOME/.config/newtermux/shell-marks.zsh\""

    @JvmStatic
    fun isInstalled(): Boolean = zshrc.exists() && zshrc.readText().contains(MARKER)

    /** Writes the hook file and adds the source line to ~/.zshrc (once). */
    @JvmStatic
    fun install(): Boolean = runCatching {
        hookFile.parentFile?.mkdirs()
        hookFile.writeText(HOOK)
        val rc = if (zshrc.exists()) zshrc.readText() else ""
        if (!rc.contains(MARKER)) {
            val sep = if (rc.isEmpty() || rc.endsWith("\n")) "" else "\n"
            zshrc.writeText(rc + sep + "\n" + MARKER + " (added by the app; remove both lines to undo)\n" + SOURCE_LINE + "\n")
        }
        true
    }.getOrDefault(false)

    /** Removes the source line from ~/.zshrc; the hook file stays but is no longer loaded. */
    @JvmStatic
    fun uninstall(): Boolean = runCatching {
        if (!zshrc.exists()) return@runCatching true
        val lines = zshrc.readLines()
        val out = ArrayList<String>()
        var i = 0
        while (i < lines.size) {
            val l = lines[i]
            if (l.startsWith(MARKER)) {
                if (out.isNotEmpty() && out.last().isBlank()) out.removeAt(out.size - 1)
                i++
                if (i < lines.size && lines[i].contains("shell-marks.zsh")) i++
                continue
            }
            out.add(l)
            i++
        }
        zshrc.writeText(out.joinToString("\n") + "\n")
        true
    }.getOrDefault(false)

    /** Keeps the hook file up to date when cards are on (e.g. after an app update). */
    @JvmStatic
    fun refreshHookFile() {
        if (isInstalled()) runCatching {
            hookFile.parentFile?.mkdirs()
            if (!hookFile.exists() || hookFile.readText() != HOOK) hookFile.writeText(HOOK)
        }
    }
}

/** Converts a captured terminal line into colored text. */
fun lineToAnnotated(line: ShellIntegration.Line, palette: IntArray): AnnotatedString = buildAnnotatedString {
    append(line.text)
    val n = line.text.length
    for (r in line.runStarts.indices) {
        val start = line.runStarts[r]
        val end = if (r + 1 < line.runStarts.size) line.runStarts[r + 1] else n
        if (start >= end || start >= n) continue
        val style = line.runStyles[r]
        var fore = TextStyle.decodeForeColor(style)
        var back = TextStyle.decodeBackColor(style)
        val effect = TextStyle.decodeEffect(style)
        val bold = (effect and TextStyle.CHARACTER_ATTRIBUTE_BOLD) != 0
        if ((fore.toLong() and 0xff000000L) != 0xff000000L) {
            if (bold && fore in 0..7) fore += 8
            fore = if (fore in palette.indices) palette[fore] else palette[TextStyle.COLOR_INDEX_FOREGROUND]
        }
        if ((back.toLong() and 0xff000000L) != 0xff000000L) {
            back = if (back in palette.indices) palette[back] else palette[TextStyle.COLOR_INDEX_BACKGROUND]
        }
        if ((effect and TextStyle.CHARACTER_ATTRIBUTE_INVERSE) != 0) {
            val t = fore; fore = back; back = t
        }
        val defaultFore = fore == palette[TextStyle.COLOR_INDEX_FOREGROUND]
        val defaultBack = back == palette[TextStyle.COLOR_INDEX_BACKGROUND]
        val dim = (effect and TextStyle.CHARACTER_ATTRIBUTE_DIM) != 0
        if (defaultFore && defaultBack && !bold && !dim && effect == 0) continue
        addStyle(
            SpanStyle(
                color = if (defaultFore && !dim) Color.Unspecified else Color(fore or 0xFF000000.toInt()).copy(alpha = if (dim) 0.66f else 1f),
                background = if (defaultBack) Color.Unspecified else Color(back or 0xFF000000.toInt()),
                fontWeight = if (bold) FontWeight.Bold else null,
                fontStyle = if ((effect and TextStyle.CHARACTER_ATTRIBUTE_ITALIC) != 0) FontStyle.Italic else null,
                textDecoration = if ((effect and TextStyle.CHARACTER_ATTRIBUTE_UNDERLINE) != 0) TextDecoration.Underline else null,
            ),
            start, end,
        )
    }
}
