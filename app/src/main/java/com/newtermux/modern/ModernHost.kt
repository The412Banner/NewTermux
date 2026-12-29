package com.newtermux.modern

import android.app.AlertDialog
import android.content.res.Configuration
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.TextView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import com.newtermux.cards.CardsScreen
import com.newtermux.cards.ShellMarks
import com.newtermux.cards.plainOutput
import com.newtermux.chat.ChatManager
import com.newtermux.chat.ChatRunner
import com.newtermux.chat.ChatScreen
import com.newtermux.chat.ChatSession
import com.newtermux.compose.NewTermuxComposeTheme
import com.newtermux.features.NewTermuxSettings
import com.newtermux.look.LookColors
import com.newtermux.look.LookSettings
import com.termux.R
import com.termux.app.TermuxActivity
import com.termux.shared.termux.TermuxConstants
import com.termux.terminal.ShellIntegration
import com.termux.terminal.TerminalSession

/**
 * Hosts the new-look surfaces inside TermuxActivity: the Claude chat screen, the shell cards
 * screen (both drawn over the terminal) and the landscape split pane. Also applies the terminal
 * look settings (line spacing, smooth lines, rounded panel, rounded keys, cursor).
 */
class ModernHost(private val activity: TermuxActivity) {

    private val splitPane: FrameLayout = activity.findViewById(R.id.nt_split_pane)
    private val terminalContainer: FrameLayout = activity.findViewById(R.id.nt_terminal_container)
    private val overlay: FrameLayout = activity.findViewById(R.id.nt_overlay)
    private val cardsChip: TextView = activity.findViewById(R.id.nt_cards_chip)
    private val handler = Handler(Looper.getMainLooper())
    private var refreshPosted = false
    private val cardsMode = HashMap<String, Boolean>()
    private var lastKeysStyle: String? = null

    var shownChatId by mutableStateOf<String?>(null)
        private set
    private var tick by mutableIntStateOf(0)
    private var colors by mutableStateOf(LookColors.from(activity, null))
    /** 0 nothing, 1 chat, 2 shell cards. */
    private var overlayMode by mutableIntStateOf(0)

    /** Bumped to ask the visible chat/cards screen to focus its input box (and open the keyboard). */
    var focusTick by mutableIntStateOf(0)
        private set

    /** True while a chat or cards screen covers the terminal (in the overlay or the split pane). */
    fun isOverlayShown(): Boolean = overlayMode != 0 || splitPane.visibility == View.VISIBLE

    private var handledFocusTick = 0

    /** True once per focusInput() call, for the screen that handles it. */
    fun takeFocusRequest(tick: Int): Boolean {
        if (tick <= handledFocusTick) return false
        handledFocusTick = tick
        return true
    }

    /** Set by the visible chat/cards input box: puts the cursor there and opens the keyboard. */
    var inputFocuser: (() -> Unit)? = null
    private var focusOnWindowFocus = false

    /** Called when the app returns to the front instead of focusing the hidden terminal. */
    fun focusInput() {
        activity.terminalView?.clearFocus()
        focusTick++
        handler.postDelayed({ inputFocuser?.invoke() }, 150)
    }

    /** onResume: remember to focus the input box once the window really has focus. */
    fun onActivityResumed() {
        ChatManager.flushQueues()
        focusOnWindowFocus = isOverlayShown()
    }

    fun onWindowFocusChanged(hasFocus: Boolean) {
        if (hasFocus && focusOnWindowFocus) {
            focusOnWindowFocus = false
            if (isOverlayShown()) focusInput()
        }
    }

    companion object {
        /** Installs Claude Code inside proot-distro Ubuntu. NT_DISTRO / NT_NO_LOGIN are for testing. */
        private val SETUP_SCRIPT = """#!/data/data/com.termux/files/usr/bin/bash
# NewTermux: install Claude Code inside proot-distro Ubuntu, then sign in.
D="${'$'}{NT_DISTRO:-ubuntu}"
P=/data/data/com.termux/files/usr
set -e
echo "== Claude setup (Ubuntu container: ${'$'}D) =="
if ! command -v proot-distro >/dev/null 2>&1; then
  echo "-- installing proot-distro"
  pkg install -y proot-distro
fi
if [ ! -d "${'$'}P/var/lib/proot-distro/containers/${'$'}D" ] && [ ! -d "${'$'}P/var/lib/proot-distro/installed-rootfs/${'$'}D" ]; then
  echo "-- installing Ubuntu"
  if [ "${'$'}D" = ubuntu ]; then proot-distro install ubuntu; else proot-distro install --override-alias "${'$'}D" ubuntu; fi
fi
echo "-- installing Claude Code"
proot-distro login "${'$'}D" -- bash -c 'set -e; if ! command -v curl >/dev/null 2>&1; then apt-get update && apt-get install -y curl ca-certificates; fi; curl -fsSL https://claude.ai/install.sh | bash'
if [ -n "${'$'}NT_NO_LOGIN" ]; then echo "== Claude Code installed (sign-in skipped) =="; exit 0; fi
echo
echo "== Sign in to Claude below. When it is ready, type /exit, then tap the chat button. =="
exec proot-distro login "${'$'}D" -- env IS_SANDBOX=1 /root/.local/bin/claude
"""
        private const val KEY_CRASH_OFF = "crash_turned_off"
        @Volatile private var guardInstalled = false
        @Volatile private var current: ModernHost? = null
    }

    init {
        current = this
        installCrashGuard()
        if (LookSettings.prefs(activity).getBoolean(KEY_CRASH_OFF, false)) {
            LookSettings.prefs(activity).edit().putBoolean(KEY_CRASH_OFF, false).apply()
            android.widget.Toast.makeText(activity, "Shell cards were turned off after a crash", android.widget.Toast.LENGTH_LONG).show()
        }
        ChatManager.init(activity)
        ChatManager.onChatsChanged = { activity.updateSessionTabs() }
        val overlayCompose = ComposeView(activity).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent { NewTermuxComposeTheme(activity) { OverlayContent() } }
        }
        overlay.addView(overlayCompose, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        val splitCompose = ComposeView(activity).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent { NewTermuxComposeTheme(activity) { SplitContent() } }
        }
        splitPane.addView(splitCompose, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        cardsChip.setOnClickListener { activity.currentSession?.let { setCardsMode(it, true) } }
        if (LookSettings.shellCards(activity)) ShellMarks.refreshHookFile()
    }

    /**
     * If the app crashes while chat/cards are shown (or in their code), turn shell cards off before
     * the process dies, so the next start opens the plain terminal instead of crashing again.
     */
    private fun installCrashGuard() {
        if (guardInstalled) return
        guardInstalled = true
        val prefs = LookSettings.prefs(activity.applicationContext)
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                val host = current
                val overlayShown = host != null && (host.overlayMode != 0 || host.splitPane.visibility == View.VISIBLE)
                if (overlayShown || fromNewLook(error)) {
                    prefs.edit().putBoolean(LookSettings.KEY_CARDS, false).putBoolean(KEY_CRASH_OFF, true).commit()
                }
            } catch (_: Throwable) {
            }
            previous?.uncaughtException(thread, error)
        }
    }

    private fun fromNewLook(error: Throwable): Boolean {
        var e: Throwable? = error
        var depth = 0
        while (e != null && depth++ < 8) {
            if (e.stackTrace.any {
                    val c = it.className
                    c.startsWith("com.newtermux.cards") || c.startsWith("com.newtermux.chat") ||
                        c.startsWith("com.newtermux.modern") || c.startsWith("androidx.compose")
                }) return true
            e = e.cause
        }
        return false
    }

    @Composable
    private fun OverlayContent() {
        val t = tick
        val col = colors
        when (overlayMode) {
            1 -> ChatManager.get(shownChatId)?.let { ChatScreen(it, col, this) }
            2 -> activity.currentSession?.let { CardsScreen(it, col, this, t) }
        }
    }

    @Composable
    private fun SplitContent() {
        val col = colors
        @Suppress("UNUSED_VARIABLE") val t = tick
        ChatManager.get(shownChatId)?.let { ChatScreen(it, col, this) }
    }

    // ------------------------------------------------------------------ state

    fun isChatShown(): Boolean = shownChatId != null

    /** True when the chat sits in the overlay (not in the landscape split pane). */
    fun isChatCoveringTerminal(): Boolean = overlayMode == 1

    /** Opens the chat named in a notification tap (see ChatAlerts). */
    fun openChatFromIntent(intent: android.content.Intent?) {
        val id = intent?.getStringExtra(com.newtermux.chat.ChatAlerts.EXTRA_CHAT) ?: return
        intent.removeExtra(com.newtermux.chat.ChatAlerts.EXTRA_CHAT)
        handler.post { if (ChatManager.get(id) != null) showChat(id) }
    }

    fun showChat(id: String) {
        com.newtermux.chat.ChatAlerts.cancel(activity, id)
        shownChatId = id
        refresh()
        activity.updateSessionTabs()
    }

    fun showTerminal() {
        if (shownChatId == null) return
        shownChatId = null
        refresh()
    }

    fun cardsAvailable(s: TerminalSession): Boolean {
        if (!LookSettings.shellCards(activity)) return false
        val e = s.emulator ?: return false
        return e.mShellIntegration.hasMarks() && !e.isAlternateBufferActive
    }

    fun isCardsMode(s: TerminalSession): Boolean = cardsMode[s.mHandle] ?: LookSettings.cardsByDefault(activity)

    fun setCardsMode(s: TerminalSession, on: Boolean) {
        cardsMode[s.mHandle] = on
        refresh()
        if (!on) activity.terminalView?.requestFocus()
    }

    /**
     * Tab label: the user's session name, else what runs in front (claude, htop, vim…), else the
     * title the program set, else the current folder.
     */
    fun sessionLabel(s: TerminalSession): String {
        val name = s.mSessionName
        if (!name.isNullOrEmpty()) return name
        val title = s.title?.trim().orEmpty()
        if (title.contains("claude", true) || title.startsWith("✳")) return "claude"
        val shellPid = s.pid
        val fg = foregroundCommand(shellPid)
        if (fg != null) {
            if (fg.second.contains("claude")) return "claude"
            if (fg.first != shellPid) {
                val argv0 = fg.second.substringBefore('\u0000').substringAfterLast('/')
                if (argv0.isNotEmpty()) return argv0.take(18)
            }
        }
        if (title.isNotEmpty()) return title.take(18)
        val cwd = runCatching { s.cwd }.getOrNull()
        return when {
            cwd.isNullOrEmpty() -> "Shell"
            cwd == TermuxConstants.TERMUX_HOME_DIR_PATH -> "~"
            else -> cwd.substringAfterLast('/').ifEmpty { "/" }.take(18)
        }
    }

    /** (pid, cmdline) of the foreground process group leader on the session's terminal. */
    private fun foregroundCommand(shellPid: Int): Pair<Int, String>? {
        if (shellPid <= 0) return null
        return runCatching {
            val stat = java.io.File("/proc/$shellPid/stat").readText()
            val rest = stat.substring(stat.lastIndexOf(')') + 2).split(' ')
            val tpgid = rest[5].toInt()
            if (tpgid <= 0) return null
            tpgid to java.io.File("/proc/$tpgid/cmdline").readText()
        }.getOrNull()
    }

    private var lastLabel: String? = null

    /** Called on every screen update of a session; refreshes at most every ~120 ms. */
    fun onScreenUpdated(s: TerminalSession) {
        if (s !== activity.currentSession) return
        if (overlayMode == 0 && !LookSettings.shellCards(activity) && !LookSettings.tabChips(activity)) return
        requestRefresh()
    }

    fun requestRefresh() {
        if (refreshPosted) return
        refreshPosted = true
        handler.postDelayed({
            refreshPosted = false
            refresh()
        }, 120)
    }

    fun refresh() {
        val session = activity.currentSession
        val newColors = LookColors.from(activity, session)
        if (newColors != colors) colors = newColors
        var chat = ChatManager.get(shownChatId)
        if (shownChatId != null && chat == null) {
            shownChatId = null
            chat = null
        }
        val landscape = activity.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val split = chat != null && landscape && LookSettings.splitLandscape(activity)
        splitPane.visibility = if (split) View.VISIBLE else View.GONE
        val cards = session != null && cardsAvailable(session) && isCardsMode(session)
        val old = overlayMode
        overlayMode = when {
            chat != null && !split -> 1
            cards -> 2
            else -> 0
        }
        overlay.visibility = if (overlayMode == 0) View.GONE else View.VISIBLE
        cardsChip.visibility = if (overlayMode != 1 && overlayMode != 2 && session != null &&
            cardsAvailable(session) && !isCardsMode(session)) View.VISIBLE else View.GONE
        val col = colors
        cardsChip.background = GradientDrawable().apply {
            cornerRadius = 999f
            setColor(col.panel2)
            setStroke((1 * activity.resources.displayMetrics.density).toInt(), col.line)
        }
        cardsChip.setTextColor(colors.fg)

        // The extra keys row belongs to the terminal; chat and cards have their own controls.
        val vp = activity.terminalToolbarViewPager
        if (vp != null && !NewTermuxSettings.isExtraKeysInDrawer(activity)) {
            val want = overlayMode == 0 && NewTermuxSettings.isExtraKeysVisible(activity)
            vp.visibility = if (want) View.VISIBLE else View.GONE
        }
        if (session != null && LookSettings.tabChips(activity)) {
            val label = sessionLabel(session)
            if (label != lastLabel) {
                lastLabel = label
                activity.updateSessionTabs()
            }
        }
        // While chat/cards cover the terminal it must not take keys: typing would go to the hidden shell.
        val tv = activity.terminalView
        if (tv != null) {
            val covered = overlayMode != 0
            if (covered && tv.isFocusable) {
                tv.clearFocus()
                tv.isFocusableInTouchMode = false
                tv.isFocusable = false
            } else if (!covered && !tv.isFocusable) {
                tv.isFocusable = true
                tv.isFocusableInTouchMode = true
            }
        }
        if (old != 0 && overlayMode == 0) activity.terminalView?.requestFocus()
        tick++
    }

    // ------------------------------------------------------------------ look

    /** Applies the terminal look settings. Called from onResume and after Settings changes. */
    fun applyLook() {
        val ctx = activity
        val tv = activity.terminalView ?: return
        tv.setLookOptions(LookSettings.lineSpacing(ctx), LookSettings.smoothLines(ctx))

        // cursor style: the session client returns the override, emulators re-read it
        activity.termuxService?.termuxSessions?.forEach { it.terminalSession?.emulator?.setCursorStyle() }

        colors = LookColors.from(ctx, activity.currentSession)
        activity.findViewById<View>(com.termux.R.id.btn_new_chat)?.visibility =
            if (LookSettings.chatButton(ctx)) View.VISIBLE else View.GONE
        applyPanel()
        applyKeys()
        refresh()
        tv.invalidate()
    }

    private fun dp(v: Float) = (v * activity.resources.displayMetrics.density).toInt()

    /** Edge space + rounded panel around the terminal. */
    fun applyPanel() {
        val ctx = activity
        val panel = LookSettings.roundedPanel(ctx)
        val edge = LookSettings.edgeDp(ctx)
        val lp = terminalContainer.layoutParams as LinearLayout.LayoutParams
        val m = if (panel) dp(maxOf(edge, 6).toFloat()) else dp(edge.toFloat())
        lp.setMargins(m, if (panel) dp(4f) else 0, m, if (panel) dp(4f) else 0)
        terminalContainer.layoutParams = lp
        if (panel) {
            val col = colors
            terminalContainer.background = GradientDrawable().apply {
                cornerRadius = dp(16f).toFloat()
                setColor(col.bg)
                setStroke(dp(1f), col.line)
            }
            terminalContainer.outlineProvider = ViewOutlineProvider.BACKGROUND
            terminalContainer.clipToOutline = true
            setTerminalInset(dp(6f))
        } else {
            terminalContainer.background = null
            terminalContainer.clipToOutline = false
            setTerminalInset(0)
        }
        applyWindowBackground()
    }

    private fun setTerminalInset(px: Int) {
        val tv = activity.terminalView ?: return
        val lp = tv.layoutParams as? FrameLayout.LayoutParams ?: return
        if (lp.leftMargin == px && lp.topMargin == px) return
        lp.setMargins(px, px, px, px)
        tv.layoutParams = lp
    }

    /** Window background behind the terminal: the terminal color, or a darker frame for the rounded panel. */
    fun applyWindowBackground() {
        val session = activity.currentSession ?: return
        val bg = session.emulator?.mColors?.mCurrentColors?.get(com.termux.terminal.TextStyle.COLOR_INDEX_BACKGROUND) ?: return
        val c = LookColors.from(activity, session)
        if (LookSettings.roundedPanel(activity)) {
            activity.window.decorView.setBackgroundColor(c.surround)
            (terminalContainer.background as? GradientDrawable)?.setColor(bg)
        } else {
            activity.window.decorView.setBackgroundColor(bg)
        }
    }

    /** The toolbar pager creates its extra keys view after the first onResume, so it still needs the rounded style. */
    fun onExtraKeysViewCreated() {
        lastKeysStyle = null
        applyKeys()
    }

    private fun applyKeys() {
        val ctx = activity
        val on = LookSettings.roundedKeys(ctx)
        val style = "$on/${colors.keyBg}/${colors.keyPressed}"
        val vp = activity.terminalToolbarViewPager
        vp?.setBackgroundColor(if (on) colors.bar else 0xFF000000.toInt())
        val ekv = activity.extraKeysView ?: return
        if (style != lastKeysStyle) {
            lastKeysStyle = style
            ekv.setModernStyle(on, colors.keyBg, colors.keyPressed, dp(9f).toFloat(), dp(5f))
            activity.termuxTerminalExtraKeys?.let { ekv.reload(it.extraKeysInfo, activity.terminalToolbarDefaultHeight) }
        }
        // After the bar colour above, so the "terminal colors for extra keys" option (Themes & Colors) always has the last word.
        activity.applyExtraKeysColors()
    }

    // ------------------------------------------------------------------ chats

    /** Chat button: new chat when Claude Code is set up, else offers the setup. */
    fun startChat() {
        if (LookSettings.claudeInstalled(activity)) newChatDialog() else setupDialog()
    }

    private fun setupDialog() {
        AlertDialog.Builder(activity)
            .setTitle("Set up Claude")
            .setMessage("Claude Code is not installed. Install it inside Ubuntu now? You sign in at the end.")
            .setPositiveButton("Set up") { _, _ -> runSetup() }
            .setNegativeButton("Cancel", null)
            .show()
    }

    /** Opens a terminal session that installs Ubuntu (if needed) and Claude Code, then starts the sign-in. */
    private fun runSetup() {
        val script = java.io.File(TermuxConstants.TERMUX_HOME_DIR_PATH, ".newtermux/setup-claude.sh")
        runCatching {
            script.parentFile?.mkdirs()
            script.writeText(SETUP_SCRIPT)
            script.setExecutable(true)
        }.onFailure {
            android.widget.Toast.makeText(activity, "Could not write the setup script", android.widget.Toast.LENGTH_LONG).show()
            return
        }
        shownChatId = null
        refresh()
        activity.termuxTerminalSessionClient?.addNewSession(false, "Claude setup")
        val session = activity.currentSession ?: return
        cardsMode[session.mHandle] = false
        handler.postDelayed({ session.write("bash ${script.path}\r") }, 1200)
        activity.updateSessionTabs()
    }

    fun newChatDialog() {
        val ctx = activity
        val pad = dp(20f)
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, dp(8f), pad, 0)
        }
        val name = EditText(ctx).apply { hint = "Name"; inputType = InputType.TYPE_CLASS_TEXT; isSingleLine = true }
        val dir = EditText(ctx).apply {
            hint = "Folder"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            isSingleLine = true
            setText(LookSettings.defaultChatDir(ctx))
        }
        box.addView(name)
        box.addView(dir)
        AlertDialog.Builder(ctx)
            .setTitle("New Claude chat")
            .setView(box)
            .setPositiveButton("Start") { _, _ ->
                val chat = ChatManager.create(ctx, name.text.toString().trim(), dir.text.toString().trim().ifEmpty { LookSettings.defaultChatDir(ctx) })
                showChat(chat.id)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    fun showChatMenu(anchor: View, chat: ChatSession) {
        val menu = PopupMenu(activity, anchor)
        menu.menu.add(0, 1, 0, "Rename")
        menu.menu.add(0, 2, 1, "Open in terminal")
        menu.menu.add(0, 3, 2, "Stop Claude").isEnabled = chat.running
        menu.menu.add(0, 4, 3, "Delete chat")
        menu.setOnMenuItemClickListener {
            when (it.itemId) {
                1 -> renameDialog(chat)
                2 -> openChatInTerminal(chat)
                3 -> chat.stopClaude()
                4 -> AlertDialog.Builder(activity)
                    .setTitle("Delete this chat?")
                    .setMessage("The chat history in NewTermux is removed. Claude Code keeps its own copy of the conversation.")
                    .setPositiveButton("Delete") { _, _ -> deleteChat(chat) }
                    .setNegativeButton("Cancel", null)
                    .show()
            }
            true
        }
        menu.show()
    }

    private fun renameDialog(chat: ChatSession) {
        val input = EditText(activity).apply { setText(chat.name); isSingleLine = true }
        AlertDialog.Builder(activity)
            .setTitle("Rename chat")
            .setView(input)
            .setPositiveButton("Save") { _, _ -> renameChat(chat, input.text.toString()) }
            .setNegativeButton("Cancel", null)
            .show()
    }

    fun renameChat(chat: ChatSession, name: String) {
        if (name.isBlank()) return
        chat.name = name.trim()
        chat.saveMeta()
        activity.updateSessionTabs()
    }

    fun deleteChat(chat: ChatSession) {
        if (shownChatId == chat.id) shownChatId = null
        ChatManager.delete(chat)
        refresh()
        activity.updateSessionTabs()
    }

    /** Continues the chat's conversation in a normal terminal session (Claude Code's own screen). */
    fun openChatInTerminal(chat: ChatSession) {
        chat.stopClaude()
        val cmd = ChatRunner.buildTerminalCommand(LookSettings.claudeCommand(activity), chat.cwd, chat.mode, chat.claudeSessionId, chat.modelChoice, chat.effortChoice)
        shownChatId = null
        refresh()
        activity.termuxTerminalSessionClient?.addNewSession(false, chat.name)
        val session = activity.currentSession ?: return
        cardsMode[session.mHandle] = false
        handler.postDelayed({ session.write(cmd + "\r") }, 1200)
        activity.updateSessionTabs()
    }

    /** Sends a failed command card to Claude. */
    fun askClaude(block: ShellIntegration.Block) {
        val out = plainOutput(block).lines().takeLast(60).joinToString("\n")
        val msg = buildString {
            append("This command failed")
            block.cwd?.let { append(" in ").append(it) }
            append(" (exit ").append(block.exitCode ?: "?").append("):\n\n```\n$ ").append(block.command).append('\n')
            append(out).append("\n```\n\nWhat went wrong and how do I fix it?")
        }
        val chat = ChatManager.mostRecent() ?: ChatManager.create(activity, "", LookSettings.defaultChatDir(activity))
        showChat(chat.id)
        chat.send(msg)
    }

    fun homePath(): String = TermuxConstants.TERMUX_HOME_DIR_PATH
}
