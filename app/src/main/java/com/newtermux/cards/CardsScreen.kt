package com.newtermux.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.newtermux.look.LookColors
import com.newtermux.modern.IconCircle
import com.newtermux.modern.Mono
import com.newtermux.modern.ModernHost
import com.newtermux.modern.SegToggle
import com.newtermux.modern.SmallButton
import com.newtermux.modern.JumpToBottom
import com.newtermux.modern.StickToBottom
import com.newtermux.modern.TextScale
import com.newtermux.modern.pinchZoom
import com.newtermux.look.LookSettings
import com.newtermux.modern.c
import com.termux.shared.termux.TermuxConstants
import com.termux.terminal.ShellIntegration
import com.termux.terminal.TerminalSession
import java.text.SimpleDateFormat
import kotlinx.coroutines.launch
import java.util.Date
import java.util.Locale

private fun shortPath(p: String?): String {
    if (p.isNullOrEmpty()) return "~"
    val home = TermuxConstants.TERMUX_HOME_DIR_PATH
    return when {
        p == home -> "~"
        p.startsWith("$home/") -> "~" + p.substring(home.length)
        else -> p
    }
}

private val timeFmt = SimpleDateFormat("h:mm a", Locale.getDefault())

private fun duration(ms: Long): String {
    val s = ms / 1000.0
    return when {
        s < 60 -> String.format(Locale.US, "%.1f s", s)
        s < 3600 -> "${(s / 60).toInt()} m ${(s % 60).toInt()} s"
        else -> "${(s / 3600).toInt()} h ${((s % 3600) / 60).toInt()} m"
    }
}

private fun joinLines(lines: List<AnnotatedString>): AnnotatedString = buildAnnotatedString {
    lines.forEachIndexed { i, l ->
        append(l)
        if (i < lines.size - 1) append('\n')
    }
}

fun plainOutput(block: ShellIntegration.Block): String = block.lines.joinToString("\n") { it.text }

@Composable
fun CardsScreen(session: TerminalSession, colors: LookColors, host: ModernHost, tick: Int) {
    val emulator = session.emulator ?: return
    val si = emulator.mShellIntegration
    @Suppress("UNUSED_VARIABLE") val t = tick
    val blocks = si.blocks.toList()
    val current = si.current
    val running = if (current != null) si.snapshotRunning(200) else emptyList()

    Column(Modifier.fillMaxSize().background(c(colors.bg))) {
        // ---- top bar
        Row(
            Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(28.dp).clip(RoundedCornerShape(9.dp)).background(c(colors.panel2)),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Terminal, null, tint = c(colors.fg), modifier = Modifier.size(16.dp)) }
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                val title = host.sessionLabel(session)
                val path = shortPath(si.cwd)
                Text(title, color = c(colors.fg), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(if (path == title) "zsh" else "zsh · $path", color = c(colors.dim), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            SegToggle("Cards", "Terminal", false, colors) { if (it) host.setCardsMode(session, false) }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(c(colors.line)))

        // ---- cards
        val mem = remember(session.mHandle) { com.newtermux.modern.ListMemories.get("cards:" + session.mHandle) }
        val listState = mem.state
        val jumpScope = androidx.compose.runtime.rememberCoroutineScope()
        StickToBottom(listState, mem.stick, si.version, running.size, session.mHandle)
        val scaleCtx = LocalContext.current
        var textScale by remember { mutableFloatStateOf(LookSettings.textScale(scaleCtx, LookSettings.KEY_CARDS_TEXT_SCALE)) }
        Box(
            Modifier.weight(1f).fillMaxWidth().pinchZoom(
                { z -> textScale = (textScale * z).coerceIn(0.7f, 2.2f) },
                { LookSettings.setFloat(scaleCtx, LookSettings.KEY_CARDS_TEXT_SCALE, textScale) },
            ),
        ) { TextScale(textScale) {
        LazyColumn(
            Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (blocks.isEmpty() && current == null) {
                item(key = "empty") {
                    Text(
                        "Type a command below. Each command and its output shows up here as a card.",
                        color = c(colors.dim), fontSize = 13.sp, modifier = Modifier.padding(top = 32.dp, start = 8.dp, end = 8.dp),
                    )
                }
            }
            items(blocks, key = { it.id }) { b -> BlockCard(b, colors, host, session) }
            if (current != null) {
                item(key = "run-${current.id}") {
                    if (emulator.isAlternateBufferActive) FullScreenCard(current, colors, host, session)
                    else RunningCard(current, running, colors, session)
                }
            }
        }
        }
        if (!mem.stick.value) JumpToBottom(colors) {
            mem.stick.value = true
            jumpScope.launch { com.newtermux.modern.scrollToEnd(listState) }
        }
        }

        Composer(session, si, blocks, current, colors, host.focusTick, host)
    }
}

@Composable
private fun CardHeader(block: ShellIntegration.Block, colors: LookColors, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Folder, null, tint = c(colors.dim), modifier = Modifier.size(12.dp))
            Spacer(Modifier.width(5.dp))
            Text(
                shortPath(block.cwd) + " · " + timeFmt.format(Date(block.startMs)),
                color = c(colors.dim), fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
            StatusPill(block, colors)
        }
        Text(
            buildAnnotatedString {
                pushStyle(androidx.compose.ui.text.SpanStyle(color = c(colors.dim), fontWeight = FontWeight.Normal))
                append("$ ")
                pop()
                append(block.command.ifEmpty { "(command)" })
            },
            color = c(colors.fg), fontFamily = Mono, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp),
        )
    }
}

@Composable
private fun StatusPill(block: ShellIntegration.Block, colors: LookColors) {
    val running = block.isRunning
    val code = block.exitCode
    val ok = !running && (code == null || code == 0)
    val tint = when {
        running -> c(colors.accent)
        ok -> c(colors.green)
        else -> c(colors.red)
    }
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(tint.copy(alpha = 0.15f)).padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        when {
            running -> CircularProgressIndicator(Modifier.size(10.dp), color = tint, strokeWidth = 1.5.dp)
            ok -> Icon(Icons.Filled.Check, null, tint = tint, modifier = Modifier.size(11.dp))
            else -> Icon(Icons.Filled.Close, null, tint = tint, modifier = Modifier.size(11.dp))
        }
        val label = when {
            running -> "running · " + duration(System.currentTimeMillis() - block.startMs)
            ok -> duration(block.endMs - block.startMs)
            else -> "exit $code · " + duration(block.endMs - block.startMs)
        }
        Text(label, color = tint, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun OutputText(lines: List<AnnotatedString>, colors: LookColors) {
    SelectionContainer {
        Text(
            joinLines(lines),
            color = c(colors.fg), fontFamily = Mono, fontSize = 12.sp, lineHeight = 18.sp,
        )
    }
}

@Composable
private fun BlockCard(block: ShellIntegration.Block, colors: LookColors, host: ModernHost, session: TerminalSession) {
    var hidden by remember(block.id) { mutableStateOf(false) }
    var showAll by remember(block.id) { mutableStateOf(false) }
    val annotated = remember(block.id, colors) { block.lines.map { lineToAnnotated(it, colors.palette) } }
    val failed = block.exitCode != null && block.exitCode != 0
    val clipboard = LocalClipboardManager.current
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(c(colors.panel))
            .border(1.dp, if (failed) c(colors.red).copy(alpha = 0.5f) else c(colors.line), RoundedCornerShape(13.dp)),
    ) {
        CardHeader(block, colors) { hidden = !hidden }
        if (!hidden) {
            if (annotated.isNotEmpty() || block.truncated) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(c(colors.line)))
                Column(Modifier.fillMaxWidth().background(c(colors.bg)).padding(horizontal = 10.dp, vertical = 8.dp)) {
                    val long = annotated.size > 14
                    if (long && !showAll) {
                        Text(
                            "Show all ${annotated.size} lines",
                            color = c(colors.accent), fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable { showAll = true }.padding(bottom = 6.dp),
                        )
                    } else if (block.truncated) {
                        Text("Older output is no longer kept", color = c(colors.dim), fontSize = 11.5.sp, modifier = Modifier.padding(bottom = 4.dp))
                    }
                    OutputText(if (long && !showAll) annotated.takeLast(12) else annotated, colors)
                }
            }
            Row(
                Modifier.fillMaxWidth().background(c(colors.bg)).padding(start = 10.dp, end = 10.dp, bottom = 10.dp, top = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ActionChip("Copy", Icons.Filled.ContentCopy, colors) {
                    clipboard.setText(AnnotatedString("$ ${block.command}\n${plainOutput(block)}"))
                }
                ActionChip("Run again", Icons.Filled.Replay, colors) { session.write(block.command + "\r") }
                if (failed) {
                    ActionChip("Ask Claude", Icons.Filled.AutoAwesome, colors, bg = Color(LookColors.CLAUDE_ORANGE)) { host.askClaude(block) }
                }
            }
        }
    }
}

@Composable
private fun ActionChip(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, colors: LookColors, bg: Color? = null, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(9.dp))
            .background(bg ?: c(colors.panel))
            .border(1.dp, bg ?: c(colors.line), RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        val fg = if (bg != null) Color.White else c(colors.fg)
        Icon(icon, null, tint = fg, modifier = Modifier.size(13.dp))
        Text(text, color = fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun RunningCard(block: ShellIntegration.Block, lines: List<ShellIntegration.Line>, colors: LookColors, session: TerminalSession) {
    val annotated = lines.takeLast(14).map { lineToAnnotated(it, colors.palette) }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(c(colors.panel))
            .border(1.dp, c(colors.accent).copy(alpha = 0.45f), RoundedCornerShape(13.dp)),
    ) {
        CardHeader(block, colors) {}
        if (annotated.isNotEmpty()) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(c(colors.line)))
            Column(Modifier.fillMaxWidth().background(c(colors.bg)).padding(horizontal = 10.dp, vertical = 8.dp)) {
                OutputText(annotated, colors)
            }
        }
        Row(Modifier.fillMaxWidth().background(c(colors.bg)).padding(start = 10.dp, end = 10.dp, bottom = 10.dp, top = 2.dp)) {
            ActionChip("Ctrl-C", Icons.Filled.Stop, colors) { session.write("\u0003") }
        }
    }
}

@Composable
private fun FullScreenCard(block: ShellIntegration.Block, colors: LookColors, host: ModernHost, session: TerminalSession) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(c(colors.panel))
            .border(1.dp, c(colors.line), RoundedCornerShape(13.dp)).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Fullscreen, null, tint = c(colors.dim), modifier = Modifier.size(20.dp))
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(block.command, color = c(colors.fg), fontFamily = Mono, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text("Full-screen program · terminal view", color = c(colors.dim), fontSize = 12.sp)
        }
        SmallButton("Open", colors) { host.setCardsMode(session, false) }
    }
}

@Composable
private fun Composer(
    session: TerminalSession,
    si: ShellIntegration,
    blocks: List<ShellIntegration.Block>,
    current: ShellIntegration.Block?,
    colors: LookColors,
    focusTick: Int,
    host: ModernHost,
) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    DisposableEffect(host) {
        val focuser: () -> Unit = {
            runCatching { focus.requestFocus() }
            keyboard?.show()
        }
        host.inputFocuser = focuser
        onDispose { if (host.inputFocuser === focuser) host.inputFocuser = null }
    }
    var input by remember(session.mHandle) { mutableStateOf("") }
    var histIdx by remember(session.mHandle) { mutableIntStateOf(-1) }
    val history = remember(blocks.size) {
        blocks.asReversed().map { it.command.trim() }.filter { it.isNotEmpty() }.distinct().take(12)
    }
    fun run() {
        session.write(input + "\r")
        input = ""
        histIdx = -1
    }
    fun histStep(up: Boolean) {
        if (history.isEmpty()) return
        histIdx = if (up) (histIdx + 1).coerceAtMost(history.size - 1) else (histIdx - 1).coerceAtLeast(-1)
        input = if (histIdx >= 0) history[histIdx] else ""
    }

    Column(Modifier.fillMaxWidth().background(c(colors.bg))) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(c(colors.line)))
        Column(Modifier.padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 6.dp)) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    Modifier.clip(RoundedCornerShape(50)).background(c(colors.panel2)).padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Folder, null, tint = c(colors.dim), modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(shortPath(si.cwd), color = c(colors.dim), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
                if (current == null) history.take(8).forEach { h ->
                    Text(
                        h, color = c(colors.fg), fontFamily = Mono, fontSize = 12.sp, maxLines = 1,
                        modifier = Modifier.clip(RoundedCornerShape(9.dp)).background(c(colors.panel2))
                            .clickable { input = h }.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c(colors.panel))
                    .border(1.dp, c(colors.line), RoundedCornerShape(22.dp)).padding(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 9.dp)) {
                    if (input.isEmpty()) {
                        Text(
                            if (current != null) "Send input to ${current.command.substringBefore(' ')}…" else "Type a command…",
                            color = c(colors.dim), fontFamily = Mono, fontSize = 13.5.sp, maxLines = 1,
                        )
                    }
                    BasicTextField(
                        value = input,
                        onValueChange = { input = it },
                        singleLine = true,
                        textStyle = TextStyle(color = c(colors.fg), fontFamily = Mono, fontSize = 13.5.sp),
                        cursorBrush = SolidColor(c(colors.accent)),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.None,
                            autoCorrectEnabled = false,
                            imeAction = ImeAction.Send,
                        ),
                        keyboardActions = KeyboardActions(onSend = { run() }),
                        modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    )
                }
                IconCircle(Icons.Filled.PlayArrow, bg = c(colors.accent), fg = c(colors.onAccent)) { run() }
            }
        }
        // mini keys
        Row(
            Modifier.fillMaxWidth().background(c(colors.bar)).horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            val running = current != null
            MiniKey("ESC", colors) { session.write("\u001b") }
            MiniKey("TAB", colors) { session.write("\t") }
            MiniKey("^C", colors) { session.write("\u0003") }
            MiniKey("^D", colors) { session.write("\u0004") }
            MiniKey("↑", colors) { if (running) session.write("\u001b[A") else histStep(true) }
            MiniKey("↓", colors) { if (running) session.write("\u001b[B") else histStep(false) }
            MiniKey("←", colors) { session.write("\u001b[D") }
            MiniKey("→", colors) { session.write("\u001b[C") }
        }
    }
}

@Composable
private fun MiniKey(label: String, colors: LookColors, onClick: () -> Unit) {
    Box(
        Modifier.height(30.dp).clip(RoundedCornerShape(9.dp)).background(c(colors.keyBg)).clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = c(colors.fg), fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
}
