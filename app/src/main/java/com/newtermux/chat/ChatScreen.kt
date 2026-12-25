package com.newtermux.chat

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.DataUsage
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.newtermux.look.LookColors
import com.newtermux.look.LookSettings
import com.newtermux.modern.ClaudeAvatar
import com.newtermux.modern.AvatarPicker
import com.newtermux.modern.AvatarView
import com.newtermux.modern.ChatAvatars
import com.newtermux.modern.Mascot
import com.newtermux.modern.PixelMascot
import com.newtermux.modern.ClaudeMark
import com.newtermux.modern.IconCircle
import com.newtermux.modern.Mono
import com.newtermux.modern.ModernHost
import com.newtermux.modern.Pill
import com.newtermux.modern.SegToggle
import com.newtermux.modern.SmallButton
import com.newtermux.modern.JumpToBottom
import com.newtermux.modern.MenuDivider
import com.newtermux.modern.NtMenu
import com.newtermux.modern.StickToBottom
import com.newtermux.modern.TextScale
import com.newtermux.modern.pinchZoom
import com.newtermux.modern.c
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

@Composable
fun ChatScreen(chat: ChatSession, colors: LookColors, host: ModernHost) {
    LaunchedEffect(chat) { chat.startReader() }
    var confirmTerminal by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var pickAvatar by remember { mutableStateOf(false) }

    // Landscape: model / effort / context / mode move from the composer into the header line
    val compact = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    Column(Modifier.fillMaxSize().background(c(colors.bg))) {
        // ---- top bar
        Row(
            Modifier.fillMaxWidth().height(54.dp).padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ChatAvatar(chat, 28.dp, colors, Modifier.clickable { pickAvatar = true })
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(chat.name, color = c(colors.fg), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (compact) {
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ModelChip(chat, colors, compact = true)
                        EffortChip(chat, colors, compact = true)
                        ContextChip(chat, colors, compact = true)
                        UsageChip(colors, compact = true)
                        ModeChip(chat, colors, compact = true)
                    }
                } else {
                    val sub = listOf(prettyModel(chat.model), chat.cwd).filter { it.isNotEmpty() }.joinToString(" · ")
                    Text(sub, color = c(colors.dim), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Mascot.of(LookSettings.headerMascot(LocalContext.current))?.let { m ->
                PixelMascot(m, 30.dp, Modifier.padding(end = 8.dp), working = chat.busy)
            }
            SegToggle("Chat", "Terminal", false, colors) { if (it) confirmTerminal = true }
            Box {
                Box(Modifier.size(40.dp).clickable { menu = true }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.MoreVert, null, tint = c(colors.dim))
                }
                NtMenu(menu, { menu = false }, c(colors.dim)) {
                    DropdownMenuItem(text = { Text("Rename") }, onClick = { menu = false; renaming = true })
                    MenuDivider(c(colors.dim))
                    DropdownMenuItem(text = { Text("Stop Claude") }, enabled = chat.running, onClick = { menu = false; chat.stopClaude() })
                    MenuDivider(c(colors.dim))
                    DropdownMenuItem(text = { Text("Delete chat") }, onClick = { menu = false; confirmDelete = true })
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(c(colors.line)))

        // ---- messages
        val mem = remember(chat.id) { com.newtermux.modern.ListMemories.get("chat:" + chat.id) }
        val listState = mem.state
        val jumpScope = rememberCoroutineScope()
        val lastLen = (chat.items.lastOrNull() as? TextItem)?.text?.length ?: 0
        // A permission question can appear inside an existing card (no new item): follow that too.
        val asks = chat.items.sumOf { (it as? ToolItem)?.ask?.let { a -> if (a.answer == null) 2 else 1 }?.toInt() ?: 0 }
        StickToBottom(listState, mem.stick, chat.items.size, lastLen, chat.busy, chat.loaded, asks)
        val scaleCtx = LocalContext.current
        var textScale by remember { mutableFloatStateOf(LookSettings.textScale(scaleCtx, LookSettings.KEY_CHAT_TEXT_SCALE)) }
        Box(
            Modifier.weight(1f).fillMaxWidth().pinchZoom(
                { z -> textScale = (textScale * z).coerceIn(0.7f, 2.2f) },
                { LookSettings.setFloat(scaleCtx, LookSettings.KEY_CHAT_TEXT_SCALE, textScale) },
            ),
        ) { TextScale(textScale) {
        LazyColumn(
            Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (chat.items.isEmpty() && !chat.loaded) {
                item(key = "loading") {
                    Box(Modifier.fillMaxWidth().padding(top = 48.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(28.dp), color = c(colors.accent), strokeWidth = 2.dp)
                    }
                }
            }
            if (chat.items.isEmpty() && chat.loaded) {
                item(key = "empty") {
                    Column(Modifier.fillMaxWidth().padding(top = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        ChatAvatar(chat, 44.dp, colors)
                        Spacer(Modifier.height(12.dp))
                        Text("Message Claude to start", color = c(colors.dim), fontSize = 14.sp)
                    }
                }
            }
            items(chat.items, key = { it.key }) { item ->
                when (item) {
                    is UserItem -> UserBubble(item, colors) { chat.cancelQueued(item) }
                    is TextItem -> AssistantText(item, colors, chat)
                    is ToolItem -> Box(Modifier.padding(start = 38.dp)) { ToolCard(item, colors, chat) }
                    is HeldItem -> HeldCard(item, chat, colors)
                    is AskItem -> AskCard(item, chat, colors)
                    is QuestionItem -> QuestionCard(item, chat, colors)
                    is NoteItem -> NoteRow(item, colors)
                }
            }
            if (chat.busy) item(key = "working") { WorkingRow(chat, colors) }
        }
        }
        if (!mem.stick.value) JumpToBottom(colors) {
            mem.stick.value = true
            jumpScope.launch { com.newtermux.modern.scrollToEnd(listState) }
        }
        }

        // ---- composer
        Composer(chat, colors, host.focusTick, host, compact)
    }

    if (pickAvatar) {
        AvatarPicker(
            colors, chat.avatar, chat.avatarFile,
            onChatChoice = { choice -> chat.avatar = choice; chat.saveMeta(); ChatAvatars.bump() },
            onDismiss = { pickAvatar = false },
        )
    }

    if (confirmTerminal) {
        AlertDialog(
            onDismissRequest = { confirmTerminal = false },
            title = { Text("Open in terminal?") },
            text = { Text("This chat continues in a terminal session. The chat view stops Claude first.") },
            confirmButton = { TextButton(onClick = { confirmTerminal = false; host.openChatInTerminal(chat) }) { Text("Open") } },
            dismissButton = { TextButton(onClick = { confirmTerminal = false }) { Text("Cancel") } },
        )
    }
    if (renaming) {
        var name by remember { mutableStateOf(chat.name) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text("Rename chat") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    renaming = false
                    host.renameChat(chat, name)
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text("Cancel") } },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this chat?") },
            text = { Text("The chat history in NewTermux is removed. Claude Code keeps its own copy of the conversation.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; host.deleteChat(chat) }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

/** This chat's picture: its own choice, else the all-chats one. */
@Composable
private fun ChatAvatar(chat: ChatSession, size: androidx.compose.ui.unit.Dp, colors: LookColors, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    ChatAvatars.version
    val own = chat.avatar
    val choice = own.ifEmpty { ChatAvatars.globalChoice(ctx) }
    val file = if (own.isNotEmpty()) chat.avatarFile else ChatAvatars.globalPictureFile(ctx)
    AvatarView(choice, file, size, colors, modifier)
}

private fun prettyModel(m: String): String {
    if (m.isEmpty()) return ""
    val r = Regex("claude-([a-z]+)-(\\d+)(?:-(\\d{1,2}))?(?:-\\d{8})?").find(m) ?: return m
    val (fam, a, b) = r.destructured
    return fam.replaceFirstChar { it.uppercase() } + " $a" + if (b.isNotEmpty()) ".$b" else ""
}

@Composable
private fun UserBubble(item: UserItem, colors: LookColors, onCancel: () -> Unit) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Box(
            Modifier.widthIn(max = 320.dp)
                .clip(RoundedCornerShape(18.dp, 18.dp, 5.dp, 18.dp))
                .background(c(colors.accent).copy(alpha = if (item.pending) 0.65f else 1f))
                .padding(horizontal = 13.dp, vertical = 9.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (item.thumbs.isNotEmpty() || item.videos.isNotEmpty()) {
                    var open by remember { mutableStateOf(-1) }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item.thumbs.take(4).forEachIndexed { i, bmp ->
                            Image(
                                bmp.asImageBitmap(), null, contentScale = ContentScale.Crop,
                                modifier = Modifier.size(96.dp).clip(RoundedCornerShape(10.dp))
                                    .clickable(enabled = item.fullImages.isNotEmpty()) { open = i },
                            )
                        }
                        item.videos.forEach { VideoTile(it, 96.dp) }
                    }
                    if (open >= 0 && item.fullImages.isNotEmpty()) {
                        FullScreenGallery(
                            item.fullImages.mapIndexed { i, d -> ViewerPicture(item.thumbs.getOrNull(i)?.asImageBitmap(), { ChatMedia.fileBytes(d) }, "photo.jpg") },
                            start = open,
                        ) { open = -1 }
                    }
                } else if (item.imageCount > 0) {
                    Text(
                        if (item.imageCount == 1) "1 image" else "${item.imageCount} images",
                        color = c(colors.onAccent).copy(alpha = 0.8f), fontSize = 13.sp,
                    )
                }
                if (item.text.isNotEmpty()) {
                    MessageActions(item.text, colors) { Text(item.text, color = c(colors.onAccent), fontSize = 14.5.sp, lineHeight = 21.sp) }
                }
            }
        }
    }
    if (item.queued) {
        Row(
            Modifier.padding(top = 4.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Filled.Schedule, null, tint = c(colors.dim), modifier = Modifier.size(13.dp))
            Text("Waiting for connection", color = c(colors.dim), fontSize = 12.sp)
            Text(
                "Cancel", color = c(colors.accent), fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onCancel).padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }
    }
    }
}

@Composable
private fun AssistantText(item: TextItem, colors: LookColors, chat: ChatSession) {
    if (item.text.isBlank()) return
    Row(Modifier.fillMaxWidth()) {
        ChatAvatar(chat, 28.dp, colors)
        Spacer(Modifier.width(10.dp))
        MessageActions(item.text, colors, Modifier.weight(1f), actions = true) { MarkdownText(item.text, colors) }
    }
}

/**
 * A message whose text selects in place: a long-press starts Android's own selection (handles, then Copy / Share /
 * Select all in the bar). With [actions], a small Copy and Share under it take the whole message in one tap.
 */
@Composable
private fun MessageActions(text: String, colors: LookColors, modifier: Modifier = Modifier, actions: Boolean = false, content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    Column(modifier) {
        SelectionContainer { content() }
        if (actions) {
            Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                MessageIcon(Icons.Filled.ContentCopy, "Copy", colors) {
                    clipboard.setText(AnnotatedString(text))
                    android.widget.Toast.makeText(ctx, "Copied", android.widget.Toast.LENGTH_SHORT).show()
                }
                MessageIcon(Icons.Filled.Share, "Share", colors) {
                    val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(android.content.Intent.EXTRA_TEXT, text)
                    runCatching {
                        ctx.startActivity(android.content.Intent.createChooser(send, null).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, colors: LookColors, onClick: () -> Unit) {
    Box(
        Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, tint = c(colors.dim), modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun HeldCard(item: HeldItem, chat: ChatSession, colors: LookColors) {
    val accent = c(colors.accent)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(accent.copy(alpha = 0.07f))
            .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Email, null, tint = accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Message from ${item.from}", color = c(colors.fg), fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (item.text.isNotBlank()) {
            Text(
                item.text, color = c(colors.fg), fontSize = 13.sp, lineHeight = 19.sp, maxLines = 10, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 7.dp).fillMaxWidth().clip(RoundedCornerShape(9.dp)).background(c(colors.bg)).padding(horizontal = 10.dp, vertical = 8.dp),
            )
        }
        Spacer(Modifier.height(9.dp))
        when (item.state) {
            "held" -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (item.canDeliver) SmallButton("Deliver", colors, primary = true) { chat.decideHeld(item, "deliver") }
                SmallButton("Drop", colors) { chat.decideHeld(item, "drop") }
            }
            else -> Text(
                when (item.state) {
                    "deciding" -> "…"
                    "waiting" -> "Delivered when Claude is free"
                    "delivered" -> "Delivered"
                    else -> "Not delivered"
                },
                color = c(colors.dim), fontSize = 12.5.sp,
            )
        }
    }
}

@Composable
private fun NoteRow(item: NoteItem, colors: LookColors) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Text(
            item.text,
            color = if (item.isError) c(colors.red) else c(colors.dim),
            fontSize = 12.5.sp,
            modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(c(colors.panel)).padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

// ------------------------------------------------------------------ tools

private fun toolIcon(name: String): ImageVector = when (name) {
    "Bash", "BashOutput", "KillShell" -> Icons.Filled.Terminal
    "Read", "Write", "NotebookEdit" -> Icons.Filled.Description
    "Edit", "MultiEdit" -> Icons.Filled.Edit
    "Grep", "Glob" -> Icons.Filled.Search
    "WebFetch", "WebSearch" -> Icons.Filled.Language
    "Task", "Agent" -> Icons.Filled.Group
    "TodoWrite" -> Icons.Filled.Checklist
    else -> Icons.Filled.AutoAwesome
}

private fun toolVerb(name: String): String = when (name) {
    "Bash" -> "Ran"
    "Read" -> "Read"
    "Write" -> "Wrote"
    "Edit", "MultiEdit", "NotebookEdit" -> "Edited"
    "Grep", "Glob" -> "Searched"
    "WebFetch" -> "Fetched"
    "WebSearch" -> "Web search"
    "Task", "Agent" -> "Agent"
    "TodoWrite" -> "To-dos"
    "ExitPlanMode" -> "Plan"
    else -> name
}

private fun toolSummary(name: String, input: JSONObject?): String {
    if (input == null) return ""
    fun s(k: String) = input.optString(k)
    return when (name) {
        "Bash" -> s("command").lineSequence().firstOrNull() ?: ""
        "Read", "Write", "Edit", "MultiEdit" -> File(s("file_path")).name
        "NotebookEdit" -> File(s("notebook_path")).name
        "Grep", "Glob" -> s("pattern")
        "WebFetch" -> s("url")
        "WebSearch" -> s("query")
        "Task", "Agent" -> s("description")
        "TodoWrite" -> "${input.optJSONArray("todos")?.length() ?: 0} items"
        else -> {
            val keys = input.keys()
            var first = ""
            while (keys.hasNext()) {
                val v = input.opt(keys.next())
                if (v is String && v.isNotBlank()) { first = v.lineSequence().first(); break }
            }
            first
        }
    }
}

private fun diffCounts(input: JSONObject?): Pair<Int, Int>? {
    if (input == null) return null
    val edits = input.optJSONArray("edits")
    var add = 0
    var del = 0
    fun count(o: JSONObject) {
        add += o.optString("new_string").lines().size
        del += o.optString("old_string").lines().size
    }
    if (edits != null) {
        for (i in 0 until edits.length()) edits.optJSONObject(i)?.let { count(it) }
    } else if (input.has("old_string") || input.has("new_string")) count(input) else return null
    return add to del
}

@Composable
private fun ToolCard(item: ToolItem, colors: LookColors, chat: ChatSession) {
    var open by remember(item.key) { mutableStateOf(item.name == "Edit" || item.name == "MultiEdit" || item.name == "TodoWrite") }
    val ask = item.ask
    val asking = ask != null && ask.answer == null
    // Show the full call while Claude waits for an answer about it.
    LaunchedEffect(asking) { if (asking) open = true }
    val yellow = c(colors.yellow)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c(colors.panel))
            .border(1.dp, if (asking) yellow.copy(alpha = 0.6f) else c(colors.line), RoundedCornerShape(12.dp)),
    ) {
        Row(
            Modifier.fillMaxWidth().clickable { open = !open }.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(toolIcon(item.name), null, tint = c(colors.dim), modifier = Modifier.size(15.dp))
            Text(toolVerb(item.name), color = c(colors.fg), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            val summary = toolSummary(item.name, item.input) + if (item.steps > 0) " · ${item.steps} steps" else ""
            Text(summary, color = c(colors.dim), fontFamily = Mono, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            diffCounts(item.input)?.let { (a, d) ->
                Text("+$a", color = c(colors.green), fontFamily = Mono, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text("−$d", color = c(colors.red), fontFamily = Mono, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            when {
                !item.done -> CircularProgressIndicator(Modifier.size(13.dp), color = c(colors.accent), strokeWidth = 2.dp)
                item.isError -> Icon(Icons.Filled.Close, null, tint = c(colors.red), modifier = Modifier.size(15.dp))
                else -> Icon(Icons.Filled.Check, null, tint = c(colors.green), modifier = Modifier.size(15.dp))
            }
            Icon(Icons.Filled.ExpandMore, null, tint = c(colors.dim), modifier = Modifier.size(16.dp).rotate(if (open) 0f else -90f))
        }
        if (open) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(c(colors.line)))
            Column(Modifier.fillMaxWidth().background(c(colors.bg)).padding(horizontal = 10.dp, vertical = 8.dp)) {
                ToolBody(item, colors)
            }
        }
        if (ask != null) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(if (asking) yellow.copy(alpha = 0.4f) else c(colors.line)))
            Column(
                Modifier.fillMaxWidth().background(if (asking) yellow.copy(alpha = 0.08f) else Color.Transparent)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                when (val a = ask.answer) {
                    null -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Shield, null, tint = yellow, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(askTitle(ask.toolName), color = c(colors.fg), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                        if (ask.description.isNotBlank()) {
                            Text(ask.description, color = c(colors.dim), fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
                        }
                        Spacer(Modifier.height(7.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SmallButton("Allow", colors, primary = true) { chat.answer(ask, "allow") }
                            if (ask.suggestions != null && ask.suggestions.length() > 0) {
                                SmallButton("Always", colors) { chat.answer(ask, "always") }
                            }
                            SmallButton("Deny", colors) { chat.answer(ask, "deny") }
                        }
                    }
                    else -> Text(
                        when (a) {
                            "allow", "answered" -> "Allowed"
                            "always" -> "Allowed from now on"
                            "deny" -> "Denied"
                            else -> "Expired"
                        },
                        color = c(colors.dim), fontSize = 12.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun ToolBody(item: ToolItem, colors: LookColors) {
    val input = item.input
    val mono = TextStyle(fontFamily = Mono, fontSize = 12.sp, lineHeight = 18.sp, color = c(colors.fg))
    when (item.name) {
        "Edit", "MultiEdit" -> {
            val edits = input?.optJSONArray("edits")
            val list = if (edits != null) (0 until edits.length()).mapNotNull { edits.optJSONObject(it) } else listOfNotNull(input)
            list.forEach { e -> DiffView(e.optString("old_string"), e.optString("new_string"), colors) }
            ResultText(item, colors, onlyErrors = true)
        }
        "Write" -> {
            val content = input?.optString("content") ?: ""
            Text(clip(content, 40), style = mono)
            ResultText(item, colors, onlyErrors = true)
        }
        "Bash" -> {
            Text("$ " + (input?.optString("command") ?: ""), style = mono.copy(fontWeight = FontWeight.SemiBold))
            ResultText(item, colors)
        }
        "TodoWrite" -> {
            val todos = input?.optJSONArray("todos") ?: JSONArray()
            for (i in 0 until todos.length()) {
                val t = todos.optJSONObject(i) ?: continue
                val st = t.optString("status")
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                    Text(
                        when (st) { "completed" -> "☑"; "in_progress" -> "◐"; else -> "☐" },
                        color = when (st) { "completed" -> c(colors.green); "in_progress" -> c(colors.accent); else -> c(colors.dim) },
                        fontSize = 14.sp,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(t.optString("content"), color = if (st == "completed") c(colors.dim) else c(colors.fg), fontSize = 13.sp)
                }
            }
        }
        "Task", "Agent" -> {
            Text(clip(input?.optString("prompt") ?: "", 12), style = mono.copy(color = c(colors.dim)))
            ResultText(item, colors)
        }
        else -> {
            if (item.result == null && input != null) Text(clip(input.toString(2), 30), style = mono.copy(color = c(colors.dim)))
            ResultText(item, colors)
        }
    }
}

private fun clip(s: String, maxLines: Int): String {
    val lines = s.lines()
    return if (lines.size <= maxLines) s.take(6000) else lines.take(maxLines).joinToString("\n").take(6000) + "\n… ${lines.size - maxLines} more lines"
}

@Composable
private fun ResultText(item: ToolItem, colors: LookColors, onlyErrors: Boolean = false) {
    if (item.images.isNotEmpty()) {
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item.images.forEach { ChatImageThumb(it, gallery = item.images) }
        }
    }
    val r = item.result ?: return
    if (r.isBlank() || (onlyErrors && !item.isError)) return
    Spacer(Modifier.height(4.dp))
    SelectionContainer {
        Text(
            clip(r, 60),
            fontFamily = Mono, fontSize = 12.sp, lineHeight = 18.sp,
            color = if (item.isError) c(colors.red) else c(colors.dim),
        )
    }
}

@Composable
private fun DiffView(old: String, new: String, colors: LookColors) {
    val red = c(colors.red)
    val green = c(colors.green)
    Column(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 2.dp)) {
        if (old.isNotEmpty()) old.lines().take(40).forEach {
            Text("- $it", fontFamily = Mono, fontSize = 12.sp, lineHeight = 18.sp, color = red, softWrap = false,
                modifier = Modifier.background(red.copy(alpha = 0.12f)).padding(horizontal = 4.dp))
        }
        new.lines().take(60).forEach {
            Text("+ $it", fontFamily = Mono, fontSize = 12.sp, lineHeight = 18.sp, color = green, softWrap = false,
                modifier = Modifier.background(green.copy(alpha = 0.12f)).padding(horizontal = 4.dp))
        }
    }
}

// ------------------------------------------------------------------ permission + question

@Composable
private fun AskCard(item: AskItem, chat: ChatSession, colors: LookColors) {
    val yellow = c(colors.yellow)
    val isPlan = item.toolName == "ExitPlanMode"
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(yellow.copy(alpha = 0.08f))
            .border(1.dp, yellow.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 11.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Shield, null, tint = yellow, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                if (isPlan) "Plan ready" else askTitle(item.toolName),
                color = c(colors.fg), fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(7.dp))
        if (isPlan) {
            MarkdownText(item.input.optString("plan"), colors)
        } else {
            val detail = when (item.toolName) {
                "Bash" -> item.input.optString("command")
                "Write", "Edit", "MultiEdit", "Read" -> item.input.optString("file_path")
                "WebFetch" -> item.input.optString("url")
                else -> toolSummary(item.toolName, item.input).ifEmpty { item.input.toString() }
            }
            Text(
                detail, fontFamily = Mono, fontSize = 12.5.sp, lineHeight = 18.sp, color = c(colors.fg),
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp)).background(c(colors.bg)).padding(horizontal = 10.dp, vertical = 8.dp),
            )
            if (item.toolName == "Edit" || item.toolName == "MultiEdit") {
                Spacer(Modifier.height(6.dp))
                DiffView(item.input.optString("old_string"), item.input.optString("new_string"), colors)
            }
            if (item.description.isNotBlank() && item.description != detail) {
                Text(item.description, color = c(colors.dim), fontSize = 12.5.sp, modifier = Modifier.padding(top = 6.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
        when (val a = item.answer) {
            null -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallButton(if (isPlan) "Approve" else "Allow", colors, primary = true) { chat.answer(item, "allow") }
                if (!isPlan && item.suggestions != null && item.suggestions.length() > 0) {
                    SmallButton("Always", colors) { chat.answer(item, "always") }
                }
                SmallButton(if (isPlan) "Keep planning" else "Deny", colors) { chat.answer(item, "deny") }
            }
            else -> Text(
                when (a) {
                    "allow", "answered" -> if (isPlan) "Approved" else "Allowed"
                    "always" -> "Allowed from now on"
                    "deny" -> if (isPlan) "Kept planning" else "Denied"
                    else -> "Expired"
                },
                color = c(colors.dim), fontSize = 12.5.sp,
            )
        }
    }
}

@Composable
private fun QuestionCard(item: QuestionItem, chat: ChatSession, colors: LookColors) {
    val questions = item.input.optJSONArray("questions") ?: JSONArray()
    val picks = remember(item.key) { mutableStateMapOf<String, Set<String>>() }
    val other = remember(item.key) { mutableStateMapOf<String, String>() }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c(colors.panel))
            .border(1.dp, c(colors.accent).copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        for (qi in 0 until questions.length()) {
            val q = questions.optJSONObject(qi) ?: continue
            val text = q.optString("question")
            val multi = q.optBoolean("multiSelect")
            val header = q.optString("header")
            if (header.isNotEmpty()) Pill(header, colors)
            Text(text, color = c(colors.fg), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            val opts = q.optJSONArray("options") ?: JSONArray()
            for (oi in 0 until opts.length()) {
                val o = opts.optJSONObject(oi) ?: continue
                val label = o.optString("label")
                val selected = picks[text]?.contains(label) == true
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                        .background(if (selected) c(colors.accent).copy(alpha = 0.18f) else c(colors.panel2))
                        .clickable(enabled = item.answer == null) {
                            val cur = picks[text] ?: emptySet()
                            picks[text] = if (multi) (if (label in cur) cur - label else cur + label) else setOf(label)
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Text(label, color = c(colors.fg), fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                    val d = o.optString("description")
                    if (d.isNotEmpty()) Text(d, color = c(colors.dim), fontSize = 12.5.sp)
                }
            }
            if (item.answer == null) {
                OutlinedTextField(
                    value = other[text] ?: "",
                    onValueChange = { other[text] = it },
                    placeholder = { Text("Other answer") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        when (val a = item.answer) {
            null -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallButton("Send", colors, primary = true) {
                    val answers = LinkedHashMap<String, String>()
                    for (qi in 0 until questions.length()) {
                        val q = questions.optJSONObject(qi) ?: continue
                        val t = q.optString("question")
                        val typed = other[t]?.trim().orEmpty()
                        val chosen = picks[t]?.joinToString(", ").orEmpty()
                        val value = if (typed.isNotEmpty()) typed else chosen
                        if (value.isNotEmpty()) answers[t] = value
                    }
                    if (answers.isNotEmpty()) chat.answerQuestion(item, answers)
                }
                SmallButton("Skip", colors) { chat.skipQuestion(item) }
            }
            else -> Text(if (a == "expired") "Expired" else a, color = c(colors.dim), fontSize = 12.5.sp)
        }
    }
}

// ------------------------------------------------------------------ working + composer

@Composable
private fun WorkingRow(chat: ChatSession, colors: LookColors) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    val spin = rememberInfiniteTransition(label = "spin")
    val angle by spin.animateFloat(0f, 360f, infiniteRepeatable(tween(3000, easing = LinearEasing), RepeatMode.Restart), label = "a")
    val secs = if (chat.turnStart > 0) ((now - chat.turnStart) / 1000).coerceAtLeast(0) else 0
    Row(
        Modifier.fillMaxWidth().padding(start = 38.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ClaudeMark(Color(LookColors.CLAUDE_ORANGE), Modifier.size(16.dp).rotate(angle))
        Text(if (chat.thinking) "Thinking…" else "Working…", color = c(colors.fg), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        val tk = if (chat.tokens > 0) " · ${formatTokens(chat.tokens)} tokens" else ""
        Text("$secs s$tk", color = c(colors.dim), fontSize = 13.sp, modifier = Modifier.weight(1f), maxLines = 1)
        SmallButton("Stop", colors, icon = Icons.Filled.Stop) { chat.interrupt() }
    }
}

private fun formatTokens(n: Int): String = if (n >= 1000) String.format("%.1fk", n / 1000f) else n.toString()

private fun askTitle(tool: String): String = when (tool) {
    "Bash" -> "Allow this command?"
    "Write" -> "Allow writing this file?"
    "Edit", "MultiEdit", "NotebookEdit" -> "Allow this edit?"
    "Read" -> "Allow reading this file?"
    "WebFetch" -> "Allow opening this link?"
    "WebSearch" -> "Allow this web search?"
    "Task", "Agent" -> "Allow this agent?"
    else -> "Allow $tool?"
}

@Composable
private fun Composer(chat: ChatSession, colors: LookColors, focusTick: Int, host: ModernHost, compact: Boolean = false) {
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
    var field by remember(chat.id) { mutableStateOf(TextFieldValue("")) }
    val text = field.text
    fun setText(t: String) { field = TextFieldValue(t, TextRange(t.length)) }
    val attachments = remember(chat.id) { mutableStateListOf<ChatImage>() }
    val videos = remember(chat.id) { mutableStateListOf<ChatVideo>() }
    var adding by remember(chat.id) { mutableStateOf(0) }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    // Photos and videos: a video is copied to Download/NewTermux/Videos and sent as its path plus a few frames.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(4)) { uris ->
        if (uris.isNullOrEmpty()) return@rememberLauncherForActivityResult
        adding += uris.size
        scope.launch {
            for (uri in uris.take(4)) {
                val isVideo = ctx.contentResolver.getType(uri)?.startsWith("video/") == true
                if (isVideo) withContext(Dispatchers.IO) { ChatVideos.load(ctx, uri) }?.let { videos.add(it) }
                    ?: android.widget.Toast.makeText(ctx, "Could not add the video", android.widget.Toast.LENGTH_SHORT).show()
                else withContext(Dispatchers.IO) { ChatImages.load(ctx, uri) }?.let { attachments.add(it) }
                adding -= 1
            }
            adding = 0
        }
    }
    val canSend = (text.isNotBlank() || attachments.isNotEmpty() || videos.isNotEmpty()) && adding == 0
    Column(Modifier.fillMaxWidth().background(c(colors.bg))) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(c(colors.line)))
        Column(Modifier.padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 10.dp)) {
            val agents = chat.items.count { it is ToolItem && (it.name == "Task" || it.name == "Agent") && !it.done }
            if (!compact || agents > 0) Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 8.dp),
            ) {
                if (!compact) {
                    ModeChip(chat, colors)
                    ModelChip(chat, colors)
                    EffortChip(chat, colors)
                    ContextChip(chat, colors)
                    UsageChip(colors)
                }
                if (agents > 0) Pill("$agents agent" + if (agents > 1) "s" else "", colors, icon = Icons.Filled.Group)
            }
            if (attachments.isNotEmpty() || videos.isNotEmpty() || adding > 0) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    videos.toList().forEach { v ->
                        Box {
                            VideoTile(v, 64.dp)
                            Box(
                                Modifier.align(Alignment.TopEnd).padding(3.dp).size(20.dp).clip(RoundedCornerShape(50))
                                    .background(Color.Black.copy(alpha = 0.6f)).clickable { videos.remove(v) },
                                contentAlignment = Alignment.Center,
                            ) { Icon(Icons.Filled.Close, null, tint = Color.White, modifier = Modifier.size(13.dp)) }
                        }
                    }
                    if (adding > 0) Text("Adding…", color = c(colors.dim), fontSize = 13.sp)
                    attachments.toList().forEach { img ->
                        Box {
                            Image(
                                img.thumb.asImageBitmap(), null, contentScale = ContentScale.Crop,
                                modifier = Modifier.size(64.dp).clip(RoundedCornerShape(10.dp)),
                            )
                            Box(
                                Modifier.align(Alignment.TopEnd).padding(3.dp).size(20.dp).clip(RoundedCornerShape(50))
                                    .background(Color.Black.copy(alpha = 0.6f)).clickable { attachments.remove(img) },
                                contentAlignment = Alignment.Center,
                            ) { Icon(Icons.Filled.Close, null, tint = Color.White, modifier = Modifier.size(13.dp)) }
                        }
                    }
                }
            }
            CommandSuggestions(text, colors) { setText("/$it ") }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c(colors.panel))
                    .border(1.dp, c(colors.line), RoundedCornerShape(22.dp)).padding(4.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                IconCircle(Icons.Filled.AddPhotoAlternate, bg = Color.Transparent, fg = c(colors.dim)) {
                    picker.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                }
                Box(
                    Modifier.size(36.dp).clip(RoundedCornerShape(50)).clickable {
                        if (!text.startsWith("/")) setText("/" + text)
                        runCatching { focus.requestFocus() }
                        keyboard?.show()
                    },
                    contentAlignment = Alignment.Center,
                ) { Text("/", color = c(colors.dim), fontSize = 19.sp, fontWeight = FontWeight.SemiBold, fontFamily = Mono) }
                Box(Modifier.weight(1f).padding(horizontal = 6.dp, vertical = 9.dp)) {
                    if (text.isEmpty()) Text(if (ChatNet.online) "Message Claude…" else "Offline · sends when back online", color = c(colors.dim), fontSize = 14.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    BasicTextField(
                        value = field,
                        onValueChange = { field = it },
                        textStyle = TextStyle(color = c(colors.fg), fontSize = 14.5.sp, lineHeight = 20.sp),
                        cursorBrush = SolidColor(c(colors.accent)),
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 20.dp).focusRequester(focus),
                    )
                }
                IconCircle(
                    Icons.Filled.ArrowUpward,
                    bg = if (!canSend) c(colors.panel2) else c(colors.accent),
                    fg = if (!canSend) c(colors.dim) else c(colors.onAccent),
                ) {
                    if (canSend) {
                        chat.send(text, attachments.toList(), videos.toList())
                        setText("")
                        attachments.clear()
                        videos.clear()
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ model / effort / context / commands

private val MAIN_MODELS = listOf("default", "opus", "fable", "sonnet", "haiku")

private fun modelList(): List<ModelInfo> =
    ChatManager.models.toList().ifEmpty {
        MAIN_MODELS.map { ModelInfo(it, it.replaceFirstChar { ch -> ch.uppercase() }, "", "", listOf("low", "medium", "high", "xhigh", "max")) }
    }

private fun currentModel(chat: ChatSession): ModelInfo? {
    val list = modelList()
    if (chat.modelChoice.isNotEmpty()) list.firstOrNull { it.value == chat.modelChoice }?.let { return it }
    return list.firstOrNull { it.value != "default" && it.resolved.isNotEmpty() && it.resolved == chat.model }
        ?: list.firstOrNull { it.value == "default" }
}

/** Composer pill, or in [compact] mode a small tappable word for the header line ("· " before all but the first). */
@Composable
private fun ChatChip(
    label: String, colors: LookColors, compact: Boolean, first: Boolean = false,
    icon: ImageVector? = null, tint: Color? = null, onClick: () -> Unit,
) {
    if (!compact) {
        Pill(label, colors, icon = icon, tint = tint, onClick = onClick)
        return
    }
    Text(
        (if (first) "" else " · ") + label,
        color = tint ?: c(colors.dim), fontSize = 12.sp, maxLines = 1,
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@Composable
private fun ModeChip(chat: ChatSession, colors: LookColors, compact: Boolean = false) {
    var open by remember { mutableStateOf(false) }
    Box {
        val label = LookSettings.CHAT_MODES.firstOrNull { it.first == chat.mode }?.second ?: chat.mode
        ChatChip(
            label, colors, compact, icon = Icons.Filled.Shield,
            tint = if (chat.mode == "bypassPermissions") c(colors.red) else null,
            onClick = { open = true },
        )
        NtMenu(open, { open = false }, c(colors.dim)) {
            LookSettings.CHAT_MODES.forEachIndexed { i, (key, name) ->
                if (i > 0) MenuDivider(c(colors.dim))
                DropdownMenuItem(
                    text = { Text(name, fontWeight = if (key == chat.mode) FontWeight.SemiBold else FontWeight.Normal) },
                    leadingIcon = { if (key == chat.mode) Icon(Icons.Filled.Check, null) else Spacer(Modifier.size(24.dp)) },
                    onClick = { open = false; chat.setPermissionMode(key) },
                )
            }
        }
    }
}

@Composable
private fun ModelChip(chat: ChatSession, colors: LookColors, compact: Boolean = false) {
    var open by remember { mutableStateOf(false) }
    var more by remember { mutableStateOf(false) }
    val label = prettyModel(chat.model).ifEmpty { currentModel(chat)?.display ?: "Model" }
    Box {
        ChatChip(label, colors, compact, first = true, icon = Icons.Filled.Psychology, onClick = { open = true; more = false })
        NtMenu(open, { open = false }, c(colors.dim)) {
            val list = modelList()
            val picked = chat.modelChoice.ifEmpty { "default" }
            val main = list.filter { it.value in MAIN_MODELS }
            val rest = list.filter { it.value !in MAIN_MODELS }
            (if (more) main + rest else main).forEachIndexed { i, m ->
                if (i > 0) MenuDivider(c(colors.dim))
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(m.display, fontWeight = if (m.value == picked) FontWeight.SemiBold else FontWeight.Normal)
                            if (m.description.isNotEmpty()) Text(m.description, fontSize = 11.5.sp, color = c(colors.dim), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    },
                    leadingIcon = { if (m.value == picked) Icon(Icons.Filled.Check, null) else Spacer(Modifier.size(24.dp)) },
                    onClick = { open = false; chat.chooseModel(m.value) },
                )
            }
            if (!more && rest.isNotEmpty()) {
                MenuDivider(c(colors.dim))
                DropdownMenuItem(text = { Text("More models", color = c(colors.dim)) }, leadingIcon = { Icon(Icons.Filled.ExpandMore, null) }, onClick = { more = true })
            }
        }
    }
}

@Composable
private fun EffortChip(chat: ChatSession, colors: LookColors, compact: Boolean = false) {
    val levels = currentModel(chat)?.efforts ?: emptyList()
    if (levels.isEmpty()) return
    var open by remember { mutableStateOf(false) }
    Box {
        ChatChip(chat.effort.ifEmpty { "Effort" }, colors, compact, icon = Icons.Filled.Speed, onClick = { open = true })
        NtMenu(open, { open = false }, c(colors.dim)) {
            levels.forEachIndexed { i, lv ->
                if (i > 0) MenuDivider(c(colors.dim))
                DropdownMenuItem(
                    text = { Text(lv, fontWeight = if (lv == chat.effort) FontWeight.SemiBold else FontWeight.Normal) },
                    leadingIcon = { if (lv == chat.effort) Icon(Icons.Filled.Check, null) else Spacer(Modifier.size(24.dp)) },
                    onClick = { open = false; chat.chooseEffort(lv) },
                )
            }
        }
    }
}

@Composable
private fun ContextChip(chat: ChatSession, colors: LookColors, compact: Boolean = false) {
    val ctxInfo = chat.context ?: return
    var open by remember { mutableStateOf(false) }
    val tint = when {
        ctxInfo.percent >= 90 -> c(colors.red)
        ctxInfo.percent >= 70 -> Color(LookColors.CLAUDE_ORANGE)
        else -> null
    }
    ChatChip("${ctxInfo.percent} %", colors, compact, icon = Icons.Filled.DataUsage, tint = tint, onClick = { open = true; chat.requestContext() })
    if (open) {
        val info = chat.context ?: ctxInfo
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text("Context") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${formatTokens(info.used)} of ${formatTokens(info.max)} used (${info.percent} %)")
                    Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(c(colors.panel2))) {
                        Box(
                            Modifier.fillMaxWidth((info.used.toFloat() / info.max.coerceAtLeast(1)).coerceIn(0f, 1f)).height(8.dp)
                                .clip(RoundedCornerShape(50)).background(tint ?: c(colors.accent)),
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    info.parts.sortedByDescending { it.second }.forEach { (n, t) ->
                        Row(Modifier.fillMaxWidth()) {
                            Text(n, fontSize = 13.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(formatTokens(t), fontSize = 13.sp, fontFamily = Mono, color = c(colors.dim))
                        }
                    }
                    if (info.autoAt > 0) Text("Compacts by itself at ${formatTokens(info.autoAt)}", fontSize = 12.sp, color = c(colors.dim))
                }
            },
            confirmButton = { TextButton(onClick = { open = false; chat.compact() }) { Text("Compact now") } },
            dismissButton = { TextButton(onClick = { open = false }) { Text("Close") } },
        )
    }
}

/**
 * The account's usage as a live pill: a ring and the percentage of the window nearest its limit (the week, as
 * Claude reports it with each reply), or, while Claude pays with API credits, the credit left (ChatApi). A tap shows
 * every window with its reset time (in the phone's time zone), whether extra usage is on, when Claude last reported
 * it, and the Plan / API credits switch with the API key's set-up.
 */
@Composable
private fun UsageChip(colors: LookColors, compact: Boolean = false) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { ChatApi.refresh(ctx) }
    val info = ChatUsage.info
    val api = ChatApi.apiMode
    if (info == null && !api) return
    var open by remember { mutableStateOf(false) }
    fun tintOf(p: Int): Color? = when {
        p >= 90 -> c(colors.red)
        p >= 75 -> Color(LookColors.CLAUDE_ORANGE)
        else -> null
    }
    val top = info?.windows?.maxByOrNull { it.used }
    val left = ChatApi.left()
    val frac: Float
    val tint: Color?
    val label: String
    if (api) {
        frac = if (ChatApi.leftAtStart > 0) (1.0 - left / ChatApi.leftAtStart).toFloat().coerceIn(0f, 1f) else 1f
        tint = when { left < 5 -> c(colors.red); left < 20 -> Color(LookColors.CLAUDE_ORANGE); else -> null }
        label = "API $${"%.0f".format(left)}"
    } else {
        val t = top ?: return
        val pct = (t.used * 100).toInt().coerceIn(0, 100)
        frac = t.used.coerceIn(0f, 1f)
        tint = tintOf(pct)
        label = "${ChatUsage.label(t.name)} $pct %"
    }
    if (compact) ChatChip(label, colors, true, tint = tint, onClick = { open = true })
    else {
        val fg = tint ?: c(colors.dim)
        Row(
            Modifier.clip(RoundedCornerShape(50)).background(if (tint != null) tint.copy(alpha = 0.14f) else c(colors.panel2))
                .clickable { open = true }.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            CircularProgressIndicator(
                progress = { frac }, modifier = Modifier.size(12.dp),
                color = fg, trackColor = fg.copy(alpha = 0.25f), strokeWidth = 2.dp,
            )
            Text(label, color = fg, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
    var keyDialog by remember { mutableStateOf(false) }
    var creditDialog by remember { mutableStateOf(false) }
    var help by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    if (open) {
        val zone = java.util.TimeZone.getDefault()
        val whenFmt = remember { java.text.SimpleDateFormat("EEE, MMM d 'at' h:mm a z", java.util.Locale.getDefault()).apply { timeZone = zone } }
        val timeFmt = remember { java.text.SimpleDateFormat("h:mm a", java.util.Locale.getDefault()).apply { timeZone = zone } }
        fun inTime(sec: Long): String {
            val left2 = sec * 1000 - System.currentTimeMillis()
            if (left2 <= 0) return "now"
            val h = left2 / 3_600_000
            return if (h >= 24) "in ${h / 24} d ${h % 24} h" else "in $h h ${left2 / 60_000 % 60} min"
        }
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text("Usage") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Plan or API credits
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Pay with", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Row(Modifier.clip(RoundedCornerShape(10.dp)).background(c(colors.panel2)).padding(2.dp)) {
                            listOf(false to "Plan", true to "API credits").forEach { (v, name) ->
                                val on = api == v
                                Text(name, color = if (on) Color.White else c(colors.dim), fontSize = 13.sp,
                                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(if (on) c(colors.accent) else Color.Transparent)
                                        .clickable {
                                            if (on) return@clickable
                                            if (v && !ChatApi.hasKey) { keyDialog = true; return@clickable }
                                            problem = ChatApi.setApiMode(ctx, v)
                                        }.padding(horizontal = 10.dp, vertical = 5.dp))
                            }
                        }
                    }
                    problem?.let { Text(it, fontSize = 13.sp, color = c(colors.red)) }
                    if (api) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth()) {
                                Text("API credits", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                Text("about $${"%.2f".format(left)} left", fontFamily = Mono, color = tint ?: c(colors.fg))
                            }
                            Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(c(colors.panel2))) {
                                Box(Modifier.fillMaxWidth(frac).height(8.dp).clip(RoundedCornerShape(50)).background(tint ?: c(colors.accent)))
                            }
                            Text("$${"%.2f".format(ChatApi.spent)} used since the count started · $${"%.0f".format(ChatApi.monthly)} a month, " +
                                "renews on day ${ChatApi.creditDay(ctx)}", fontSize = 13.sp, color = c(colors.dim))
                            Text("Estimate from Claude's own cost per reply. Exact balance: the billing page.", fontSize = 12.sp, color = c(colors.dim))
                            TextButton(onClick = { creditDialog = true }, contentPadding = PaddingValues(0.dp)) { Text("Correct the credit") }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (ChatApi.hasKey) "API key ${ChatApi.keyHint(ctx)}" else "No API key yet", fontSize = 13.sp,
                            color = c(colors.dim), modifier = Modifier.weight(1f))
                        TextButton(onClick = { keyDialog = true }) { Text(if (ChatApi.hasKey) "Change key" else "Set up API key") }
                        IconButton(onClick = { help = true }) { Icon(Icons.Filled.HelpOutline, contentDescription = "How to make an API key") }
                    }
                    HorizontalDivider(color = c(colors.line))
                    info?.windows?.forEach { w ->
                        val p = (w.used * 100).toInt().coerceIn(0, 100)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth()) {
                                Text(ChatUsage.label(w.name) + " limit", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                Text("$p % used", fontFamily = Mono, color = tintOf(p) ?: c(colors.fg))
                            }
                            Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(c(colors.panel2))) {
                                Box(
                                    Modifier.fillMaxWidth(w.used.coerceIn(0f, 1f)).height(8.dp)
                                        .clip(RoundedCornerShape(50)).background(tintOf(p) ?: c(colors.accent)),
                                )
                            }
                            if (w.resetsAt > 0) Text(
                                "Resets ${whenFmt.format(java.util.Date(w.resetsAt * 1000))} (${inTime(w.resetsAt)})",
                                fontSize = 13.sp, color = c(colors.dim),
                            )
                            when (w.status) {
                                "allowed_warning" -> Text("Getting close to the limit", fontSize = 13.sp, color = Color(LookColors.CLAUDE_ORANGE))
                                "rejected" -> Text("Limit reached: Claude waits for the reset", fontSize = 13.sp, color = c(colors.red))
                            }
                        }
                    }
                    if (info != null) {
                        Text(
                            when {
                                info.usingOverage -> "Extra usage: in use"
                                info.overageEnabled -> "Extra usage: on"
                                else -> "Extra usage: off" + if (info.overageOffReason == "org_level_disabled") " (turned off for the account)" else ""
                            },
                            fontSize = 13.sp, color = c(colors.dim),
                        )
                        val at = runCatching {
                            java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.US)
                                .apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }.parse(info.at.take(19))?.time
                        }.getOrNull()
                        if (at != null) Text("Plan updated ${timeFmt.format(java.util.Date(at))}, with Claude's last reply on the plan",
                            fontSize = 12.sp, color = c(colors.dim))
                    }
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text("Close") } },
        )
    }
    if (keyDialog) ApiKeyDialog(onDismiss = { keyDialog = false }, onHelp = { help = true }) { problem = null }
    if (creditDialog) CreditDialog { creditDialog = false }
    if (help) ApiKeyHelp { help = false }
}

/** Paste an Anthropic API key, check it with one tiny request, keep it (encrypted). */
@Composable
private fun ApiKeyDialog(onDismiss: () -> Unit, onHelp: () -> Unit, onSaved: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var key by remember { mutableStateOf("") }
    var state by remember { mutableStateOf<String?>(null) }
    var ok by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("API key") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = key, onValueChange = { key = it.trim(); ok = false; state = null },
                    label = { Text("Paste the key (sk-ant-…)") }, singleLine = true,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = {
                        runCatching {
                            ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(ChatApi.KEYS_URL))
                                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    }) { Text("Get a key") }
                    TextButton(onClick = onHelp) { Text("How?") }
                    Spacer(Modifier.weight(1f))
                    TextButton(enabled = key.startsWith("sk-") && !busy, onClick = {
                        busy = true; state = "Checking…"
                        scope.launch {
                            val r = withContext(Dispatchers.IO) { ChatApi.test(key) }
                            busy = false; ok = r == null; state = r ?: "The key works."
                        }
                    }) { Text("Test") }
                }
                state?.let { Text(it, fontSize = 13.sp) }
            }
        },
        confirmButton = {
            TextButton(enabled = key.startsWith("sk-") && !busy, onClick = {
                ChatApi.saveKey(ctx, key)
                onSaved()
                onDismiss()
            }) { Text(if (ok) "Save" else "Save anyway") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** The credit as the billing page shows it, the monthly amount and its renewal day. */
@Composable
private fun CreditDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var leftNow by remember { mutableStateOf("%.2f".format(ChatApi.left())) }
    var monthly by remember { mutableStateOf("%.0f".format(ChatApi.monthly)) }
    var day by remember { mutableStateOf(ChatApi.creditDay(ctx).toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("API credit") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = leftNow, onValueChange = { leftNow = it }, label = { Text("Left now ($)") }, singleLine = true)
                OutlinedTextField(value = monthly, onValueChange = { monthly = it }, label = { Text("Monthly credit ($)") }, singleLine = true)
                OutlinedTextField(value = day, onValueChange = { day = it }, label = { Text("Renews on day") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                ChatApi.setCredit(ctx, leftNow.toDoubleOrNull() ?: ChatApi.left(), monthly.toDoubleOrNull() ?: ChatApi.monthly,
                    day.toIntOrNull() ?: ChatApi.creditDay(ctx))
                onDismiss()
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** How to make an API key, in a few steps. */
@Composable
private fun ApiKeyHelp(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Make an API key") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("1. Tap Open below (Anthropic's API keys page).")
                Text("2. Sign in with the same account as your Claude plan.")
                Text("3. Tap Create key, give it a name (for example NewTermux).")
                Text("4. Copy the key. It is shown only once.")
                Text("5. Back here: Set up API key, paste, Test, Save.")
                Text("The credit comes from that account's API billing.", fontSize = 13.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                runCatching {
                    ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(ChatApi.KEYS_URL))
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }) { Text("Open") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

/** Slash commands matching what is typed after "/" (shown above the message box). */
@Composable
private fun CommandSuggestions(text: String, colors: LookColors, onPick: (String) -> Unit) {
    if (!text.startsWith("/") || text.any { it.isWhitespace() }) return
    val q = text.drop(1).lowercase()
    val all = ChatManager.commands.toList()
    val matches = (all.filter { it.name.lowercase().startsWith(q) } + all.filter { !it.name.lowercase().startsWith(q) && it.name.lowercase().contains(q) }).distinctBy { it.name }
    if (matches.isEmpty()) return
    LazyColumn(
        Modifier.fillMaxWidth().heightIn(max = 260.dp).padding(bottom = 8.dp).clip(RoundedCornerShape(14.dp))
            .background(c(colors.panel)).border(1.dp, c(colors.line), RoundedCornerShape(14.dp)),
    ) {
        items(matches, key = { it.name }) { cmd ->
            Column(Modifier.fillMaxWidth().clickable { onPick(cmd.name) }.padding(horizontal = 12.dp, vertical = 7.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("/" + cmd.name, color = c(colors.fg), fontFamily = Mono, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    if (cmd.hint.isNotEmpty()) Text(cmd.hint, color = c(colors.dim), fontFamily = Mono, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (cmd.description.isNotEmpty()) Text(cmd.description, color = c(colors.dim), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Dialog to start a new chat (name + folder). */
@Composable
fun NewChatDialog(defaultDir: String, onDismiss: () -> Unit, onStart: (String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var dir by remember { mutableStateOf(defaultDir) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Claude chat") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true)
                OutlinedTextField(value = dir, onValueChange = { dir = it }, label = { Text("Folder") }, singleLine = true)
            }
        },
        confirmButton = { TextButton(onClick = { onStart(name.trim(), dir.trim().ifEmpty { defaultDir }) }) { Text("Start") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Suppress("unused")
private val keepImports = listOf(Icons.Filled.Add)

/** A video in the chat: its first frame with a play mark and the length; a tap plays it in the phone's video player. */
@Composable
private fun VideoTile(v: ChatVideo, size: androidx.compose.ui.unit.Dp) {
    val ctx = LocalContext.current
    Box(
        Modifier.size(size).clip(RoundedCornerShape(10.dp)).clickable {
            val view = android.content.Intent(android.content.Intent.ACTION_VIEW).setDataAndType(v.uri, "video/*")
                .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { ctx.startActivity(view) }
                .onFailure { android.widget.Toast.makeText(ctx, "No app to play the video", android.widget.Toast.LENGTH_SHORT).show() }
        },
        contentAlignment = Alignment.Center,
    ) {
        Image(v.thumb.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        Box(Modifier.size(size / 3).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.55f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.PlayArrow, contentDescription = "Play video", tint = Color.White, modifier = Modifier.size(size / 5))
        }
        Text(
            v.lengthText(), color = Color.White, fontSize = 11.sp,
            modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp).clip(RoundedCornerShape(4.dp))
                .background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 4.dp, vertical = 1.dp),
        )
    }
}
