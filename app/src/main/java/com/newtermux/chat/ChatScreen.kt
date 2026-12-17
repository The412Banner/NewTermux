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
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TextFields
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
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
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
    var confirmTerminal by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var pickAvatar by remember { mutableStateOf(false) }

    var pickProvider by remember { mutableStateOf(false) }
    // Landscape: model / effort / context / mode move from the composer into the header line
    val compact = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val ctx = LocalContext.current
    val providerLabel = when (chat.provider) {
        AiProvider.CLAUDE -> "Claude"
        AiProvider.CLAUDE_GATEWAY -> "Claude Code · FreeLLMAPI"
        AiProvider.FREELLM_AUTO -> "FreeLLM: " + ChatProviders.autoRoute(ctx)
        AiProvider.FREELLM_MODEL -> "FreeLLM: " + chat.freeModel.ifBlank { ChatProviders.model(ctx).ifBlank { "pick model" } }
    }
    val providerState = if (chat.provider == AiProvider.CLAUDE) ProviderState.CONNECTED else { ChatProviders.refreshState(ctx); ChatProviders.state }
    val dotColor = when (providerState) {
        ProviderState.CONNECTED -> Color(0xFF4CAF50)
        ProviderState.CONNECTING -> Color(0xFFFBC02D)
        ProviderState.DISCONNECTED -> Color(0xFFE53935)
        ProviderState.NOT_CONFIGURED -> Color(0xFF9E9E9E)
    }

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
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { pickProvider = true }) {
                            Box(Modifier.size(7.dp).clip(RoundedCornerShape(4.dp)).background(dotColor))
                            Text(" " + providerLabel, color = c(colors.dim), fontSize = 12.sp, maxLines = 1)
                            Text(" · ", color = c(colors.dim), fontSize = 12.sp)
                        }
                        ModelChip(chat, colors, compact = true)
                        EffortChip(chat, colors, compact = true)
                        ContextChip(chat, colors, compact = true)
                        ModeChip(chat, colors, compact = true)
                    }
                } else {
                    val sub = listOf(prettyModel(chat.model), chat.cwd).filter { it.isNotEmpty() }.joinToString(" · ")
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { pickProvider = true }) {
                        Box(Modifier.size(7.dp).clip(RoundedCornerShape(4.dp)).background(dotColor))
                        Text(" " + providerLabel + " · " + sub, color = c(colors.dim), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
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
                    DropdownMenuItem(text = { Text("Provider / model") }, onClick = { menu = false; pickProvider = true })
                    MenuDivider(c(colors.dim))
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
            if (chat.items.isEmpty() && chat.loaded) {
                item(key = "empty") {
                    Column(Modifier.fillMaxWidth().padding(top = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        ChatAvatar(chat, 44.dp, colors)
                        Spacer(Modifier.height(12.dp))
                        Text(if (chat.provider.runner) "Message Claude to start" else "Message " + chat.provider.label + " to start", color = c(colors.dim), fontSize = 14.sp)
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

    if (pickProvider) {
        ProviderPickerDialog(
            chat = chat,
            onDismiss = { pickProvider = false },
            onPick = { provider, freeModel ->
                chat.switchRunnerTo(provider)
                chat.freeModel = freeModel
                chat.saveMeta()
                pickProvider = false
            },
        )
    }
}

@Composable
private fun ProviderPickerDialog(chat: ChatSession, onDismiss: () -> Unit, onPick: (AiProvider, String) -> Unit) {
    val ctx = LocalContext.current
    var provider by remember { mutableStateOf(chat.provider) }
    var selectedModel by remember { mutableStateOf(chat.freeModel.ifBlank { ChatProviders.model(ctx) }) }
    var status by remember { mutableStateOf("") }
    val models = ChatProviders.models
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Provider and model") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                listOf(AiProvider.CLAUDE, AiProvider.CLAUDE_GATEWAY, AiProvider.FREELLM_AUTO, AiProvider.FREELLM_MODEL).forEach { p ->
                    Row(
                        Modifier.fillMaxWidth().clickable { provider = p }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val on = provider == p
                        Box(Modifier.size(18.dp).border(2.dp, if (on) Color(0xFF4CAF50) else Color.Gray, RoundedCornerShape(9.dp)), contentAlignment = Alignment.Center) {
                            if (on) Box(Modifier.size(10.dp).background(Color(0xFF4CAF50), RoundedCornerShape(5.dp)))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(p.label, fontSize = 14.sp)
                            val hint = when (p) {
                                AiProvider.CLAUDE -> "Uses your Claude subscription"
                                AiProvider.CLAUDE_GATEWAY -> "Same chat and tools, free models"
                                AiProvider.FREELLM_AUTO -> "Route: " + ChatProviders.autoRoute(ctx)
                                AiProvider.FREELLM_MODEL -> "Pick a model below"
                            }
                            Text(hint, fontSize = 12.sp, color = Color.Gray)
                        }
                    }
                }
                if (provider == AiProvider.FREELLM_MODEL) {
                    Spacer(Modifier.height(8.dp))
                    Text("Models", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    if (models.isEmpty()) {
                        Text("No models loaded. Use Refresh.", fontSize = 12.sp, color = Color.Gray)
                    } else {
                        models.take(40).forEach { m ->
                            val picked = selectedModel == m.id
                            Row(
                                Modifier.fillMaxWidth().clickable { if (m.ready) selectedModel = m.id }.padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(if (picked) "●" else "○", color = if (m.ready) Color(0xFF4CAF50) else Color.Gray)
                                Spacer(Modifier.width(8.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(m.label, fontSize = 13.sp, color = if (m.ready) Color.Unspecified else Color.Gray)
                                    if (!m.ready) Text("unavailable", fontSize = 11.sp, color = Color(0xFFE53935))
                                }
                            }
                        }
                    }
                    TextButton(onClick = {
                        status = "Loading…"
                        ChatProviders.loadModels(ctx) { _, msg -> status = msg }
                    }) { Text("Refresh models") }
                    if (status.isNotBlank()) Text(status, fontSize = 11.sp, color = Color.Gray)
                }
                if (provider != AiProvider.CLAUDE) {
                    Spacer(Modifier.height(8.dp))
                    val reason = ChatProviders.notReadyReason(ctx, provider)
                    if (reason != null) Text(reason, fontSize = 12.sp, color = Color(0xFFE53935))
                    else Text("Gateway: " + ChatProviders.baseUrl(ctx), fontSize = 12.sp, color = Color.Gray)
                }
            }
        },
        confirmButton = { TextButton(onClick = { onPick(provider, selectedModel) }) { Text("Use") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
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
                if (item.thumbs.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item.thumbs.take(4).forEach { bmp ->
                            Image(
                                bmp.asImageBitmap(), null, contentScale = ContentScale.Crop,
                                modifier = Modifier.size(96.dp).clip(RoundedCornerShape(10.dp)),
                            )
                        }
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
        MessageActions(item.text, colors, Modifier.weight(1f)) { MarkdownText(item.text, colors) }
    }
}

/** Long-press a message: Copy, Share or Select text. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun MessageActions(text: String, colors: LookColors, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    var select by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    Box(
        modifier.combinedClickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = {},
            onLongClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                menu = true
            },
        ),
    ) {
        content()
        NtMenu(menu, { menu = false }, c(colors.dim)) {
            DropdownMenuItem(
                text = { Text("Copy") }, leadingIcon = { Icon(Icons.Filled.ContentCopy, null) },
                onClick = {
                    menu = false
                    clipboard.setText(AnnotatedString(text))
                    android.widget.Toast.makeText(ctx, "Copied", android.widget.Toast.LENGTH_SHORT).show()
                },
            )
            MenuDivider(c(colors.dim))
            DropdownMenuItem(
                text = { Text("Share") }, leadingIcon = { Icon(Icons.Filled.Share, null) },
                onClick = {
                    menu = false
                    val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(android.content.Intent.EXTRA_TEXT, text)
                    runCatching {
                        ctx.startActivity(android.content.Intent.createChooser(send, null).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                },
            )
            MenuDivider(c(colors.dim))
            DropdownMenuItem(
                text = { Text("Select text") }, leadingIcon = { Icon(Icons.Filled.TextFields, null) },
                onClick = { menu = false; select = true },
            )
        }
    }
    if (select) {
        AlertDialog(
            onDismissRequest = { select = false },
            text = {
                Box(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                    SelectionContainer { Text(text, fontSize = 14.sp, lineHeight = 20.sp) }
                }
            },
            confirmButton = { TextButton(onClick = { select = false }) { Text("Close") } },
        )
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
            item.images.forEach { ChatImageThumb(it) }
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
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNullOrEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            val loaded = withContext(Dispatchers.IO) { uris.take(4).mapNotNull { ChatImages.load(ctx, it) } }
            attachments.addAll(loaded)
        }
    }
    val canSend = text.isNotBlank() || attachments.isNotEmpty()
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
                }
                if (agents > 0) Pill("$agents agent" + if (agents > 1) "s" else "", colors, icon = Icons.Filled.Group)
            }
            if (attachments.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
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
                    picker.launch("image/*")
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
                    if (text.isEmpty()) Text(
                        if (!ChatNet.online) "Offline · sends when back online"
                        else if (chat.provider.runner) "Message Claude…"
                        else "Message " + chat.provider.label + "…",
                        color = c(colors.dim), fontSize = 14.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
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
                        chat.send(text, attachments.toList())
                        setText("")
                        attachments.clear()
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
    if (!chat.provider.runner) return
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
    val ctx = LocalContext.current
    var open by remember { mutableStateOf(false) }
    var more by remember { mutableStateOf(false) }
    val label = if (!chat.provider.runner) {
        when (chat.provider) {
            AiProvider.FREELLM_AUTO -> "Route: " + ChatProviders.autoRoute(ctx)
            AiProvider.FREELLM_MODEL -> chat.freeModel.ifBlank { ChatProviders.model(ctx) }.ifBlank { "Pick model" }
            else -> "Model"
        }
    } else {
        prettyModel(chat.model).ifEmpty { currentModel(chat)?.display ?: "Model" }
    }
    Box {
        ChatChip(label, colors, compact, first = true, icon = Icons.Filled.Psychology, onClick = { open = true; more = false })
        NtMenu(open, { open = false }, c(colors.dim)) {
            if (!chat.provider.runner) {
                val models = ChatProviders.models
                val picked = if (chat.provider == AiProvider.FREELLM_AUTO) ChatProviders.autoRoute(ctx) else chat.freeModel.ifBlank { ChatProviders.model(ctx) }
                DropdownMenuItem(text = { Text("Provider: " + chat.provider.label, color = c(colors.dim), fontSize = 12.sp) }, onClick = { open = false }, enabled = false)
                MenuDivider(c(colors.dim))
                if (chat.provider == AiProvider.FREELLM_AUTO) {
                    ChatProviders.AUTO_ROUTES.forEachIndexed { i, r ->
                        if (i > 0) MenuDivider(c(colors.dim))
                        DropdownMenuItem(
                            text = { Text(r, fontWeight = if (r == picked) FontWeight.SemiBold else FontWeight.Normal) },
                            leadingIcon = { if (r == picked) Icon(Icons.Filled.Check, null) else Spacer(Modifier.size(24.dp)) },
                            onClick = { open = false; ChatProviders.setAutoRoute(ctx, r); chat.saveMeta() },
                        )
                    }
                } else {
                    if (models.isEmpty()) {
                        DropdownMenuItem(text = { Text("No models loaded", color = c(colors.dim)) }, onClick = {
                            open = false; ChatProviders.loadModels(ctx) { _, msg -> android.widget.Toast.makeText(ctx, msg, android.widget.Toast.LENGTH_SHORT).show() }
                        })
                    } else {
                        models.take(30).forEachIndexed { i, m ->
                            if (i > 0) MenuDivider(c(colors.dim))
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(m.label, fontWeight = if (m.id == picked) FontWeight.SemiBold else FontWeight.Normal, color = if (m.ready) Color.Unspecified else c(colors.dim))
                                        if (!m.ready) Text("unavailable", fontSize = 11.5.sp, color = c(colors.red))
                                    }
                                },
                                leadingIcon = { if (m.id == picked) Icon(Icons.Filled.Check, null) else Spacer(Modifier.size(24.dp)) },
                                onClick = { if (m.ready) { open = false; chat.freeModel = m.id; ChatProviders.setModel(ctx, m.id); chat.saveMeta() } },
                            )
                        }
                    }
                    MenuDivider(c(colors.dim))
                    DropdownMenuItem(text = { Text("Refresh models", color = c(colors.dim)) }, onClick = {
                        ChatProviders.loadModels(ctx) { _, msg -> android.widget.Toast.makeText(ctx, msg, android.widget.Toast.LENGTH_SHORT).show() }
                    })
                }
            } else {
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
}

@Composable
private fun EffortChip(chat: ChatSession, colors: LookColors, compact: Boolean = false) {
    if (!chat.provider.runner) return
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
    if (!chat.provider.runner) return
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
