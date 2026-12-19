@file:OptIn(ExperimentalFoundationApi::class)

package com.newtermux.deck

import android.app.Presentation
import android.os.Bundle
import android.view.Display
import android.view.WindowManager
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.newtermux.compose.NewTermuxComposeTheme
import com.termux.R
import com.termux.app.TermuxActivity
import com.termux.app.terminal.MiniTerminalPipView
import com.termux.shared.termux.extrakeys.ExtraKeysView
import com.termux.terminal.TerminalSession

/**
 * Control deck for the "Dual screen" layout, shown on the second display (Retroid Pocket Duo's
 * bottom screen) while the top screen shows only the terminal.
 *
 * A Presentation (a window of TermuxActivity placed on the other display), not an Activity: an
 * activity there became the focused app on that display, so with its window not focusable any
 * key sent to that screen (its Back/hide-keyboard button) ended in an ANR ("Application does not
 * have a focused window"), and the screen's launcher, which runs the soft keyboard there, was
 * hidden. As a non-focusable window the deck leaves focus, keys and the keyboard where they were.
 */
class ControlDeckPresentation(private val owner: TermuxActivity, display: Display) :
    Presentation(owner, display, R.style.Theme_NewTermux) {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Never take focus (keys and the soft keyboard stay with the terminal); ALT_FOCUSABLE_IM
        // keeps the keyboard, which this device shows on the second screen, above the deck.
        window?.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM)
        setContentView(ComposeView(context).apply {
            setContent { NewTermuxComposeTheme(context) { DeckScreen() } }
        })
        // A dialog window has no lifecycle owners of its own; Compose needs them from the activity.
        window?.decorView?.let { decor ->
            decor.setViewTreeLifecycleOwner(owner)
            decor.setViewTreeSavedStateRegistryOwner(owner)
            decor.setViewTreeViewModelStoreOwner(owner)
        }
    }
}

private val DeckBg = Color(0xFF121016)
private val TileBg = Color(0xFF1E1A26)
private val TileBorder = Color(0xFF444444)

// One grid for the whole deck: session tiles, the new-session tile and command buttons all take
// one column, with the same gap everywhere, so they line up with each other.
private const val GRID_COLS = 4
private val Gap = 8.dp
private val LabelHeight = 18.dp
private val PreviewHeight = 72.dp
private val CommandHeight = 36.dp
private val HeaderButton = 36.dp
private val ScrollPadWidth = 104.dp

@Composable
private fun DeckScreen() {
    // Reading the version makes the deck recompose when sessions or drawer commands change.
    DeckBridge.version.intValue
    val act = DeckBridge.activity()
    // Long-pressed session tile: its Rename / Close menu, drawn over the deck (not a popup window,
    // which would take focus away from the terminal).
    var menu by remember { mutableStateOf<Pair<TerminalSession, String>?>(null) }
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().background(DeckBg).systemBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(Gap),
        ) {
            Header(act)
            if (act == null) {
                Text("NewTermux is not running on the main screen.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                return@Column
            }
            // Sessions + commands on the left (scrolls if there are many), scroll pad on the right,
            // keys across the full width below.
            Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(Gap)) {
                BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    val colW = (maxWidth - Gap * (GRID_COLS - 1)) / GRID_COLS
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SectionLabel("SESSIONS")
                        Sessions(act, colW) { session, label -> menu = session to label }
                        Spacer(Modifier.height(2.dp))
                        SectionLabel("COMMANDS")
                        Commands(act, colW)
                    }
                }
                ScrollPad(act, Modifier.width(ScrollPadWidth).fillMaxHeight())
            }
            Keys(act)
        }
        val m = menu
        if (m != null && act != null) {
            SessionMenu(
                label = m.second,
                onRename = { menu = null; act.renameSession(m.first) },
                onClose = { menu = null; act.closeSession(m.first) },
                onDismiss = { menu = null },
            )
        }
    }
}

@Composable
private fun SessionMenu(label: String, onRename: () -> Unit, onClose: () -> Unit, onDismiss: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0x99000000)).combinedClickable(onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.width(280.dp).clip(RoundedCornerShape(12.dp)).background(TileBg)
                .border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                .combinedClickable(onClick = {}) // taps inside the card don't close it
                .padding(vertical = 6.dp),
        ) {
            Text(
                label, color = MaterialTheme.colorScheme.primary, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            MenuRow("Rename", Color(0xFFE6E1EE), onRename)
            MenuRow("Close session", MaterialTheme.colorScheme.error, onClose)
            MenuRow("Cancel", Color(0xFFB6B6B6), onDismiss)
        }
    }
}

@Composable
private fun MenuRow(text: String, color: Color, onClick: () -> Unit) {
    Text(
        text, color = color, fontSize = 15.sp,
        modifier = Modifier.fillMaxWidth().combinedClickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
    )
}

@Composable
private fun Header(act: TermuxActivity?) {
    DeckBridge.version.intValue // re-read when settings change which toolbar buttons show
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Gap),
        modifier = Modifier.fillMaxWidth().height(40.dp),
    ) {
        Text("NewTermux", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color.White)
        Spacer(Modifier.weight(1f))
        if (act != null) {
            if (act.isToolbarButtonShown(R.id.btn_autocorrect_toggle)) {
                HeaderAction({ act.performToolbarAction(R.id.btn_autocorrect_toggle) }) {
                    Text("AC", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
            if (act.isToolbarButtonShown(R.id.btn_stt)) HeaderIcon(Icons.Filled.Mic) { act.performToolbarAction(R.id.btn_stt) }
            if (act.isToolbarButtonShown(R.id.btn_root_toggle)) HeaderIcon(Icons.Filled.Shield) { act.performToolbarAction(R.id.btn_root_toggle) }
            HeaderIcon(Icons.Filled.Settings) { act.performToolbarAction(R.id.btn_settings) }
            HeaderIcon(Icons.Filled.Add) { act.performToolbarAction(R.id.btn_new_session) }
        }
        HeaderIcon(Icons.Filled.Close) { DeckBridge.hideByUser() }
    }
}

@Composable
private fun HeaderAction(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier.size(HeaderButton).clip(CircleShape).background(TileBg).combinedClickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun HeaderIcon(icon: ImageVector, onClick: () -> Unit) {
    HeaderAction(onClick) { Icon(icon, null, tint = Color(0xFFDDDDDD), modifier = Modifier.size(20.dp)) }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, color = MaterialTheme.colorScheme.primary, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
}

/** Name above a fixed-size box: shared by the session tiles and the new-session tile. */
@Composable
private fun Tile(
    width: Dp, label: String, labelColor: Color, bold: Boolean, onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null, box: @Composable () -> Unit,
) {
    Column(modifier = Modifier.width(width).combinedClickable(onClick = onClick, onLongClick = onLongClick)) {
        Text(
            label, modifier = Modifier.height(LabelHeight), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = labelColor, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        )
        Box(modifier = Modifier.fillMaxWidth().height(PreviewHeight)) { box() }
    }
}

// Each composable that reads data from the activity also reads DeckBridge.version itself: with
// strong skipping (Kotlin 2.x Compose compiler) a call with the same activity instance is skipped,
// so a read only in the parent never refreshed the session list.
@Composable
private fun Sessions(act: TermuxActivity, colW: Dp, onLongPress: (TerminalSession, String) -> Unit) {
    DeckBridge.version.intValue
    val sessions = act.termuxService?.termuxSessions ?: emptyList()
    val current = act.currentSession
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(Gap),
    ) {
        sessions.forEachIndexed { i, ts ->
            val s = ts.terminalSession
            val active = s === current
            val name = s.mSessionName?.takeIf { it.isNotEmpty() } ?: "#${i + 1}"
            Tile(
                width = colW, label = "${i + 1}:$name",
                labelColor = if (active) MaterialTheme.colorScheme.primary else Color(0xFFBBBBBB), bold = active,
                onClick = { act.switchToSession(s) },
                onLongClick = { onLongPress(s, "${i + 1}:$name") },
            ) {
                AndroidView(
                    factory = { ctx -> MiniTerminalPipView(ctx).also { DeckBridge.addPip(it) } },
                    modifier = Modifier.fillMaxSize(),
                    onRelease = { DeckBridge.removePip(it) },
                    update = { v ->
                        v.setSession(s)
                        v.setActive(active)
                    },
                )
            }
        }
        // Same size as a session preview
        Tile(width = colW, label = "New", labelColor = Color(0xFF8E8799), bold = false,
            onClick = { act.performToolbarAction(R.id.btn_new_session) }) {
            Box(
                modifier = Modifier.fillMaxSize().border(1.5.dp, TileBorder),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Add, null, tint = Color(0xFFAAAAAA), modifier = Modifier.size(28.dp)) }
        }
    }
}

@Composable
private fun Commands(act: TermuxActivity, colW: Dp) {
    DeckBridge.version.intValue
    val labels = act.drawerCommandLabels
    if (labels.isEmpty()) {
        Text("No drawer commands.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(Gap)) {
        labels.withIndex().chunked(GRID_COLS).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Gap)) {
                row.forEach { (i, label) ->
                    Box(
                        modifier = Modifier.width(colW).height(CommandHeight).clip(RoundedCornerShape(8.dp))
                            .border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp))
                            .combinedClickable(
                                onClick = { act.clickDrawerCommand(i) },
                                onLongClick = { act.longClickDrawerCommand(i) },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            label, color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.Medium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Keys(act: TermuxActivity) {
    val keys = act.termuxTerminalExtraKeys ?: return
    val info = keys.extraKeysInfo ?: return
    val rows = info.matrix.size.coerceAtLeast(1)
    val rowHeight = 44.dp
    val rowHeightPx = with(LocalDensity.current) { rowHeight.toPx() }
    AndroidView(
        factory = { ctx ->
            ExtraKeysView(ctx, null).also { v ->
                v.setExtraKeysViewClient(keys)
                v.setButtonTextAllCaps(act.properties.shouldExtraKeysTextBeAllCaps())
                v.reload(info, rowHeightPx)
                DeckBridge.deckKeys = v
                act.applyExtraKeysColors(v)
            }
        },
        modifier = Modifier.fillMaxWidth().height(rowHeight * rows),
        onRelease = { v -> if (DeckBridge.deckKeys === v) DeckBridge.deckKeys = null },
    )
}

/** Drag up/down to scroll the terminal on the main screen (one row per 24 dp). */
@Composable
private fun ScrollPad(act: TermuxActivity, modifier: Modifier) {
    val stepPx = with(LocalDensity.current) { 24.dp.toPx() }
    val acc = remember { floatArrayOf(0f) }
    Box(
        modifier = modifier.clip(RoundedCornerShape(8.dp)).background(TileBg)
            .border(1.dp, Color(0xFF2D2838), RoundedCornerShape(8.dp))
            .pointerInput(Unit) {
                detectVerticalDragGestures(onDragEnd = { acc[0] = 0f }) { change, dy ->
                    change.consume()
                    acc[0] += dy
                    while (acc[0] >= stepPx) { act.terminalView?.scrollByRows(-1); acc[0] -= stepPx }
                    while (acc[0] <= -stepPx) { act.terminalView?.scrollByRows(1); acc[0] += stepPx }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text("▲\n\nScroll\npad\n\n▼", color = Color(0xFF8E8799), fontSize = 13.sp, textAlign = TextAlign.Center)
    }
}
