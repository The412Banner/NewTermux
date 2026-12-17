package com.newtermux.look

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.newtermux.cards.ShellMarks
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewLookScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var version by remember { mutableIntStateOf(0) } // bumps after the preset buttons to re-read values

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("New look") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { LookSettings.applyLookPreset(ctx, true); version++ }) { Text("Use new look") }
                OutlinedButton(onClick = { LookSettings.applyLookPreset(ctx, false); version++ }) { Text("Today's look") }
            }
            androidx.compose.runtime.key(version) { LookSection() }
            HorizontalDivider()
            CardsSection()
            HorizontalDivider()
            ChatSection()
        }
    }
}

@Composable
private fun Header(text: String) {
    Text(
        text,
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun SwitchLine(title: String, summary: String?, initial: Boolean, onChange: (Boolean) -> Unit) {
    var checked by remember { mutableStateOf(initial) }
    Row(
        Modifier.fillMaxWidth().clickable { checked = !checked; onChange(checked) }.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            summary?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Switch(checked = checked, onCheckedChange = { checked = it; onChange(it) })
    }
}

@Composable
private fun ChoiceLine(title: String, options: List<Pair<String, String>>, initial: String, onChange: (String) -> Unit) {
    var value by remember { mutableStateOf(initial) }
    var open by remember { mutableStateOf(false) }
    Box {
        Column(Modifier.fillMaxWidth().clickable { open = true }.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(options.firstOrNull { it.first == value }?.second ?: value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        com.newtermux.modern.NtMenu(open, { open = false }, MaterialTheme.colorScheme.onSurfaceVariant) {
            options.forEachIndexed { i, (k, label) ->
                if (i > 0) com.newtermux.modern.MenuDivider(MaterialTheme.colorScheme.onSurfaceVariant)
                DropdownMenuItem(text = { Text(label) }, onClick = { open = false; value = k; onChange(k) })
            }
        }
    }
}

@Composable
private fun SliderLine(title: String, initial: Float, range: ClosedFloatingPointRange<Float>, steps: Int, format: (Float) -> String, onChange: (Float) -> Unit) {
    var value by remember { mutableFloatStateOf(initial) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text(format(value), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(value = value, onValueChange = { value = it }, valueRange = range, steps = steps, onValueChangeFinished = { onChange(value) })
    }
}

@Composable
private fun LookSection() {
    val ctx = LocalContext.current
    Header("Terminal look")
    ChoiceLine("Font", LookSettings.FONTS, LookSettings.font(ctx)) { LookSettings.setString(ctx, LookSettings.KEY_FONT, it) }
    SliderLine("Line spacing", LookSettings.lineSpacing(ctx), 1f..1.8f, 15, { String.format(Locale.US, "%.2f", it) }) {
        LookSettings.setFloat(ctx, LookSettings.KEY_LINE_SPACING, (Math.round(it * 20) / 20f))
    }
    SliderLine("Edge space", LookSettings.edgeDp(ctx).toFloat(), 0f..24f, 23, { "${it.toInt()} dp" }) {
        LookSettings.setInt(ctx, LookSettings.KEY_EDGE_DP, it.toInt())
    }
    ChoiceLine("Cursor", LookSettings.CURSORS, LookSettings.cursor(ctx)) { LookSettings.setString(ctx, LookSettings.KEY_CURSOR, it) }
    SwitchLine("Smooth box lines", null, LookSettings.smoothLines(ctx)) { LookSettings.setBool(ctx, LookSettings.KEY_SMOOTH, it) }
    SwitchLine("Rounded panel", null, LookSettings.roundedPanel(ctx)) { LookSettings.setBool(ctx, LookSettings.KEY_PANEL, it) }
    SwitchLine("Rounded extra keys", null, LookSettings.roundedKeys(ctx)) { LookSettings.setBool(ctx, LookSettings.KEY_KEYS, it) }
    SwitchLine("Session tab chips", null, LookSettings.tabChips(ctx)) { LookSettings.setBool(ctx, LookSettings.KEY_TABS, it) }
}

@Composable
private fun CardsSection() {
    val ctx = LocalContext.current
    Header("Shell cards")
    SwitchLine("Shell cards", "Adds one line to ~/.zshrc", LookSettings.shellCards(ctx) && ShellMarks.isInstalled()) { on ->
        val ok = if (on) ShellMarks.install() else ShellMarks.uninstall()
        LookSettings.setBool(ctx, LookSettings.KEY_CARDS, on && ok)
        Toast.makeText(ctx, if (on && ok) "Open a new session to use cards" else if (on) "Could not edit ~/.zshrc" else "Shell cards off", Toast.LENGTH_SHORT).show()
    }
    SwitchLine("Open sessions as cards", null, LookSettings.cardsByDefault(ctx)) { LookSettings.setBool(ctx, LookSettings.KEY_CARDS_DEFAULT, it) }
}

@Composable
private fun ChatSection() {
    val ctx = LocalContext.current
    Header("Claude chat")
    val detected = remember { LookSettings.detectClaudeCommand() }
    var cmd by remember { mutableStateOf(LookSettings.claudeCommandSetting(ctx)) }
    OutlinedTextField(
        value = cmd,
        onValueChange = { cmd = it; LookSettings.setString(ctx, LookSettings.KEY_CLAUDE_CMD, it) },
        label = { Text("Claude command") },
        placeholder = { Text(detected) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
    )
    var dir by remember { mutableStateOf(LookSettings.chatDirSetting(ctx)) }
    OutlinedTextField(
        value = dir,
        onValueChange = { dir = it; LookSettings.setString(ctx, LookSettings.KEY_CHAT_DIR, it) },
        label = { Text("Start folder") },
        placeholder = { Text(LookSettings.defaultChatDir(ctx)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
    )
    ChoiceLine("Start mode", LookSettings.CHAT_MODES, LookSettings.chatMode(ctx)) { LookSettings.setString(ctx, LookSettings.KEY_CHAT_MODE, it) }
    val models = remember {
        listOf("" to "Default") + com.newtermux.chat.ChatManager.savedModels(ctx)
            .filter { it.value in listOf("opus", "fable", "sonnet", "haiku") }.map { it.value to it.display }
            .ifEmpty { listOf("opus" to "Opus", "fable" to "Fable", "sonnet" to "Sonnet", "haiku" to "Haiku") }
    }
    ChoiceLine("Start model", models, LookSettings.chatModel(ctx)) { LookSettings.setString(ctx, LookSettings.KEY_CHAT_MODEL, it) }
    ChoiceLine(
        "Start effort",
        listOf("" to "Default", "low" to "low", "medium" to "medium", "high" to "high", "xhigh" to "xhigh", "max" to "max"),
        LookSettings.chatEffort(ctx),
    ) { LookSettings.setString(ctx, LookSettings.KEY_CHAT_EFFORT, it) }
    SwitchLine("Chat button in toolbar", null, LookSettings.chatButton(ctx)) { LookSettings.setBool(ctx, LookSettings.KEY_CHAT_BUTTON, it) }
    ChoiceLine(
        "Header mascot",
        listOf("termy" to "Termy", "shelly" to "Shelly", "bitbot" to "Bitbot", "off" to "Off"),
        LookSettings.headerMascot(ctx),
    ) { LookSettings.setString(ctx, LookSettings.KEY_HEADER_MASCOT, it) }
    SwitchLine("Chat beside the terminal when sideways", null, LookSettings.splitLandscape(ctx)) { LookSettings.setBool(ctx, LookSettings.KEY_SPLIT, it) }
    SwitchLine("Chat notifications", null, LookSettings.chatNotify(ctx)) { LookSettings.setBool(ctx, LookSettings.KEY_CHAT_NOTIFY, it) }

    AiProviderSection()

    Text(
        "New chat: chat button or long-press + in the toolbar",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
    )
    Box(Modifier.width(1.dp))
}

@Composable
private fun AiProviderSection() {
    val ctx = LocalContext.current
    Header("AI provider (fallback)")
    Text(
        "Claude stays the default. If Claude says you hit a limit, the chat can continue on FreeLLMAPI.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )

    val providerOptions = listOf(
        com.newtermux.chat.AiProvider.CLAUDE.key to "Claude Subscription",
        com.newtermux.chat.AiProvider.FREELLM_AUTO.key to "FreeLLMAPI Auto",
        com.newtermux.chat.AiProvider.FREELLM_MODEL.key to "FreeLLMAPI Model Selection",
    )
    ChoiceLine("Fallback provider", providerOptions, com.newtermux.chat.ChatProviders.provider(ctx).key) {
        com.newtermux.chat.ChatProviders.setProvider(ctx, com.newtermux.chat.AiProvider.from(it))
        com.newtermux.chat.ChatProviders.refreshState(ctx)
    }

    var url by remember { mutableStateOf(com.newtermux.chat.ChatProviders.baseUrl(ctx)) }
    OutlinedTextField(
        value = url,
        onValueChange = { url = it; com.newtermux.chat.ChatProviders.setBaseUrl(ctx, it) },
        label = { Text("FreeLLMAPI gateway URL") },
        placeholder = { Text(com.newtermux.chat.ChatProviders.DEFAULT_URL) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
    )

    var key by remember { mutableStateOf("") }
    val hasKey = com.newtermux.chat.ChatProviders.hasKey(ctx)
    OutlinedTextField(
        value = key,
        onValueChange = { key = it },
        label = { Text(if (hasKey) "API key (saved) — enter to replace" else "API key (optional)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
    )
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(onClick = {
            if (key.isNotBlank()) { com.newtermux.chat.ChatProviders.setApiKey(ctx, key.trim()); key = ""; Toast.makeText(ctx, "API key saved", Toast.LENGTH_SHORT).show() }
            else Toast.makeText(ctx, "Type a key first", Toast.LENGTH_SHORT).show()
        }) { Text("Save key") }
        OutlinedButton(onClick = { com.newtermux.chat.ChatProviders.clearKey(ctx); Toast.makeText(ctx, "API key removed", Toast.LENGTH_SHORT).show() }) { Text("Remove key") }
    }

    var status by remember { mutableStateOf(com.newtermux.chat.ChatProviders.statusText) }
    val state = com.newtermux.chat.ChatProviders.state
    val dot = when (state) {
        com.newtermux.chat.ProviderState.CONNECTED -> "● Connected"
        com.newtermux.chat.ProviderState.CONNECTING -> "● Connecting"
        com.newtermux.chat.ProviderState.DISCONNECTED -> "● Disconnected"
        com.newtermux.chat.ProviderState.NOT_CONFIGURED -> "● Not configured"
    }
    val dotColor = when (state) {
        com.newtermux.chat.ProviderState.CONNECTED -> androidx.compose.ui.graphics.Color(0xFF4CAF50)
        com.newtermux.chat.ProviderState.CONNECTING -> androidx.compose.ui.graphics.Color(0xFFFBC02D)
        com.newtermux.chat.ProviderState.DISCONNECTED -> androidx.compose.ui.graphics.Color(0xFFE53935)
        com.newtermux.chat.ProviderState.NOT_CONFIGURED -> androidx.compose.ui.graphics.Color(0xFF9E9E9E)
    }
    Text(dot, color = dotColor, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp), style = MaterialTheme.typography.bodyMedium)
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(onClick = {
            status = "Testing…"
            com.newtermux.chat.ChatProviders.testConnection(ctx) { ok, msg -> status = msg; Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show() }
        }) { Text("Test connection") }
        OutlinedButton(onClick = {
            status = "Loading models…"
            com.newtermux.chat.ChatProviders.loadModels(ctx) { ok, msg -> status = msg; Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show() }
        }) { Text("Refresh models") }
    }
    if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))

    val routeOptions = com.newtermux.chat.ChatProviders.AUTO_ROUTES.map { it to it }
    ChoiceLine("Automatic routing", routeOptions, com.newtermux.chat.ChatProviders.autoRoute(ctx)) { com.newtermux.chat.ChatProviders.setAutoRoute(ctx, it) }

    val loaded = com.newtermux.chat.ChatProviders.models
    val modelOptions = listOf("" to "None (use routing)") + loaded.map { it.id to it.label + if (!it.ready) " — unavailable" else "" }
    ChoiceLine("Selected FreeLLM model", modelOptions, com.newtermux.chat.ChatProviders.model(ctx)) { com.newtermux.chat.ChatProviders.setModel(ctx, it) }
    if (loaded.isEmpty()) {
        Text("No models loaded yet. Tap Refresh models.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
    } else {
        Text("Models: ${loaded.size}. Unavailable models are marked.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
    }

    SwitchLine("Claude Code FreeLLMAPI mode (advanced)", "Use only if your FreeLLMAPI supports the Anthropic-compatible endpoint.", com.newtermux.chat.ChatProviders.claudeCodeMode(ctx)) {
        com.newtermux.chat.ChatProviders.setClaudeCodeMode(ctx, it)
    }
}
