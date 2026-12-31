package com.termux.app.activities

import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Delete as OutlinedDelete
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import com.google.android.material.button.MaterialButton
import com.newtermux.compose.NewTermuxComposeTheme
import com.newtermux.compose.ntSwitchColors
import com.newtermux.features.ExtraKeysConfig
import com.newtermux.features.ExtraKeysConfig.KeySpec
import com.newtermux.features.ExtraKeysConfig.Part
import com.newtermux.features.ExtraKeysConfig.PartKind
import com.newtermux.features.ExtraKeysConfig.Template
import com.termux.app.TermuxActivity
import com.termux.shared.termux.extrakeys.ExtraKeyButton
import com.termux.shared.termux.extrakeys.ExtraKeysConstants
import com.termux.shared.termux.extrakeys.ExtraKeysInfo
import com.termux.shared.termux.extrakeys.ExtraKeysView

/**
 * Editor for the extra keys row (Settings > Appearance > Extra Keys).
 *
 * Visual tab: rows of key tiles. Tap a tile to edit or delete it. Long-press a tile and drag it
 * to move it, also into another row. Drag a row by its handle to reorder the rows. Raw tab: the
 * `extra-keys` value as text. Both edit the same layout. Templates load a built-in or
 * user-saved layout into the editor; saving a template never changes the built-in ones.
 * Saving cleans up macro spacing ([ExtraKeysConfig.normalizeLayout]), validates the layout
 * with the terminal's own parser, writes termux.properties ([ExtraKeysConfig.save]) and asks
 * [TermuxActivity] to rebuild its extra keys when it is shown again.
 */
class ExtraKeysEditorActivity : AppCompatActivity() {

    private val state = EditorState()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // After Android closed the app to free memory, the unsaved draft comes back from the bundle.
        if (savedInstanceState != null) state.restore(savedInstanceState) else state.load(ExtraKeysConfig.load(this))
        state.userTemplates = ExtraKeysConfig.loadUserTemplates()
        state.builtInChanges = ExtraKeysConfig.loadBuiltInChanges()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (state.dirty) state.confirmDiscard = true else finish()
            }
        })

        setContent {
            NewTermuxComposeTheme(this) {
                ExtraKeysEditorScreen(
                    state = state,
                    onBack = { onBackPressedDispatcher.onBackPressed() },
                    onSave = ::save,
                    onDiscard = { finish() },
                )
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        state.save(outState)
    }

    /** Saves the layout and options, then shows [message]. */
    private fun save(message: String) {
        val current = state.currentValue()
        // Double spaces in macros do nothing, so they are fixed here instead of being reported.
        val value = ExtraKeysConfig.normalizeLayout(current)
        val error = ExtraKeysConfig.validate(value, state.style)
        if (error != null) {
            state.error = error
            return
        }
        if (value != current) {
            if (state.rawTab) state.rawText = value else state.rows = ExtraKeysConfig.parse(value)
        }
        try {
            ExtraKeysConfig.save(if (state.usingDefault) null else value, state.style, state.allCaps, state.toolbarHeight)
        } catch (e: Exception) {
            Toast.makeText(this, "Could not save: ${e.message}", Toast.LENGTH_LONG).show()
            return
        }
        TermuxActivity.requestExtraKeysReload()
        state.dirty = false
        state.baseline = state.currentValue()
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}

/** Position of a key in the layout. */
private data class KeyPos(val row: Int, val index: Int)

private class EditorState {
    var rows by mutableStateOf<List<List<KeySpec>>>(emptyList())
    var rawText by mutableStateOf("")
    var rawTab by mutableStateOf(false)
    var style by mutableStateOf(ExtraKeysConfig.DEFAULT_STYLE)
    var allCaps by mutableStateOf(true)
    var toolbarHeight by mutableStateOf(ExtraKeysConfig.TOOLBAR_HEIGHT_DEFAULT)
    /** True while the layout is the built-in default (no `extra-keys` entry is written). */
    var usingDefault by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var dirty by mutableStateOf(false)
    /** The layout as it was after the editor opened, the last Save or the last template load.
     * Loading a template only warns when the layout was edited since then. */
    var baseline by mutableStateOf("")
    /** Tile open in the edit dialog. An index one past the end of the row adds a new key there. */
    var editing by mutableStateOf<KeyPos?>(null)
    /** Row waiting for the delete confirmation. */
    var deletingRow by mutableStateOf<Int?>(null)
    var confirmDiscard by mutableStateOf(false)
    var userTemplates by mutableStateOf<List<Template>>(emptyList())
    var builtInChanges by mutableStateOf(ExtraKeysConfig.BuiltInChanges())
    /** Template waiting for confirmation because applying it would drop unsaved edits. */
    var pendingTemplate by mutableStateOf<Template?>(null)

    fun load(s: ExtraKeysConfig.Settings) {
        style = s.style
        allCaps = s.allCaps
        toolbarHeight = s.toolbarHeight
        usingDefault = s.usingDefault
        rawText = s.extraKeys
        try {
            rows = ExtraKeysConfig.parse(s.extraKeys)
            rawTab = false
            error = null
        } catch (e: Exception) {
            rawTab = true
            error = "Current layout is invalid: ${e.message}"
        }
        baseline = currentValue()
    }

    /** Writes the unsaved draft and the open dialog to [b]. */
    fun save(b: Bundle) {
        b.putString("value", if (rawTab) rawText else ExtraKeysConfig.serialize(rows))
        b.putBoolean("rawTab", rawTab)
        b.putString("style", style)
        b.putBoolean("allCaps", allCaps)
        b.putFloat("toolbarHeight", toolbarHeight)
        b.putBoolean("usingDefault", usingDefault)
        b.putBoolean("dirty", dirty)
        b.putString("baseline", baseline)
        b.putString("error", error)
        editing?.let { b.putIntArray("editing", intArrayOf(it.row, it.index)) }
        deletingRow?.let { b.putInt("deletingRow", it) }
        b.putBoolean("confirmDiscard", confirmDiscard)
        pendingTemplate?.let { b.putStringArray("pendingTemplate", arrayOf(it.name, it.value, it.builtIn.toString(), it.origin ?: "")) }
    }

    /** Reads what [save] wrote. */
    fun restore(b: Bundle) {
        val value = b.getString("value") ?: ""
        rawText = value
        rawTab = b.getBoolean("rawTab")
        rows = try { ExtraKeysConfig.parse(value) } catch (e: Exception) { rawTab = true; emptyList() }
        style = b.getString("style") ?: ExtraKeysConfig.DEFAULT_STYLE
        allCaps = b.getBoolean("allCaps", true)
        toolbarHeight = b.getFloat("toolbarHeight", ExtraKeysConfig.TOOLBAR_HEIGHT_DEFAULT)
        usingDefault = b.getBoolean("usingDefault")
        dirty = b.getBoolean("dirty")
        baseline = b.getString("baseline") ?: ""
        error = b.getString("error")
        editing = b.getIntArray("editing")?.let { KeyPos(it[0], it[1]) }
        deletingRow = if (b.containsKey("deletingRow")) b.getInt("deletingRow") else null
        confirmDiscard = b.getBoolean("confirmDiscard")
        pendingTemplate = b.getStringArray("pendingTemplate")?.let {
            Template(it[0], it[1], it[2].toBoolean(), it[3].ifEmpty { null })
        }
    }

    fun currentValue(): String = if (rawTab) rawText.trim() else ExtraKeysConfig.serialize(rows)

    /** True when the layout was edited since it was opened, saved or loaded from a template. */
    fun layoutEdited(): Boolean = currentValue() != baseline

    fun updateRows(newRows: List<List<KeySpec>>) {
        rows = newRows
        usingDefault = false
        dirty = true
        error = null
    }

    fun updateRaw(text: String) {
        rawText = text
        usingDefault = false
        dirty = true
        error = ExtraKeysConfig.validate(text, style)
    }

    fun switchTab(toRaw: Boolean) {
        if (toRaw == rawTab) return
        if (toRaw) {
            rawText = ExtraKeysConfig.serialize(rows)
            rawTab = true
            error = null
        } else {
            val err = ExtraKeysConfig.validate(rawText, style)
            if (err != null) {
                error = "Fix the layout before switching: $err"
                return
            }
            rows = ExtraKeysConfig.parse(rawText)
            rawTab = false
            error = null
        }
    }

    /** Loads [template] into the editor. Nothing is written until Save. */
    fun applyTemplate(template: Template) {
        val parsed = try { ExtraKeysConfig.parse(template.value) } catch (e: Exception) { null }
        if (parsed == null) {
            error = "Template \"${template.name}\" is invalid"
            return
        }
        rows = parsed
        rawText = ExtraKeysConfig.serialize(parsed)
        usingDefault = template.builtIn && template.value == ExtraKeysConfig.DEFAULT_EXTRA_KEYS
        dirty = true
        error = null
        baseline = currentValue()
    }

    fun resetToDefault() {
        applyTemplate(ExtraKeysConfig.BUILT_IN_TEMPLATES.first())
        style = ExtraKeysConfig.DEFAULT_STYLE
        allCaps = true
        toolbarHeight = ExtraKeysConfig.TOOLBAR_HEIGHT_DEFAULT
    }

    // ---------------------------------------------------------------- visual edits

    fun setKey(pos: KeyPos, key: KeySpec) =
        updateRows(rows.mapIndexed { r, row -> if (r == pos.row) row.mapIndexed { i, k -> if (i == pos.index) key else k } else row })

    /** Adds [key] at the end of [row]. */
    fun addKey(row: Int, key: KeySpec) =
        updateRows(rows.mapIndexed { r, keys -> if (r == row) keys + key else keys })

    fun deleteKey(pos: KeyPos) =
        updateRows(rows.mapIndexed { r, row -> if (r == pos.row) row.filterIndexed { i, _ -> i != pos.index } else row })

    /**
     * Moves the key at [from] to [to] and returns where it ended up. In the same row, [to] is
     * the key's final index; in another row it is the index to insert at (up to the row size).
     */
    fun moveKeyTo(from: KeyPos, to: KeyPos): KeyPos {
        val newRows = rows.map { it.toMutableList() }
        val key = newRows[from.row].removeAt(from.index)
        val index = to.index.coerceIn(0, newRows[to.row].size)
        newRows[to.row].add(index, key)
        updateRows(newRows)
        return KeyPos(to.row, index)
    }

    fun addRow() = updateRows(rows + listOf(listOf(KeySpec(key = "ESC"))))

    fun deleteRow(row: Int) = updateRows(rows.filterIndexed { r, _ -> r != row })

    fun moveRow(row: Int, delta: Int) {
        val to = row + delta
        if (to !in rows.indices) return
        val list = rows.toMutableList()
        list.add(to, list.removeAt(row))
        updateRows(list)
    }
}

// ---------------------------------------------------------------- drag and drop

/**
 * Drag-and-drop state of the Visual tab. One gesture handler on the rows container does all
 * the dragging, so a drag survives the key or row moving to another place in the layout.
 * Positions are in the container's coordinates, read live from each tile's and card's
 * [LayoutCoordinates].
 */
private class DragState {
    var container: LayoutCoordinates? = null
    val tiles = HashMap<KeyPos, LayoutCoordinates>()
    val cards = HashMap<Int, LayoutCoordinates>()
    val handles = HashMap<Int, LayoutCoordinates>()

    /** Key being dragged, at its current place in the layout. */
    var key by mutableStateOf<KeyPos?>(null)
    /** Row being dragged, at its current index. */
    var row by mutableStateOf<Int?>(null)
    /** Pointer position while dragging. */
    var pointer by mutableStateOf(Offset.Zero)
    /** Pointer position relative to the dragged item's top-left corner when the drag started. */
    var grab = Offset.Zero
    var size = Size.Zero
    private var endedAt = 0L

    private fun rect(c: LayoutCoordinates?): Rect? {
        val box = container
        if (c == null || box == null || !c.isAttached || !box.isAttached) return null
        return box.localBoundingBoxOf(c, clipBounds = false)
    }

    fun tileRect(p: KeyPos) = rect(tiles[p])
    fun cardRect(r: Int) = rect(cards[r])

    fun handleAt(p: Offset, rowCount: Int): Int? =
        (0 until rowCount).firstOrNull { rect(handles[it])?.inflate(12f)?.contains(p) == true }

    fun keyAt(p: Offset, rows: List<List<KeySpec>>): KeyPos? {
        rows.forEachIndexed { r, keys ->
            for (i in keys.indices) if (tileRect(KeyPos(r, i))?.contains(p) == true) return KeyPos(r, i)
        }
        return null
    }

    fun startKey(pos: KeyPos, p: Offset): Boolean {
        val b = tileRect(pos) ?: return false
        grab = p - b.topLeft
        size = b.size
        pointer = p
        key = pos
        return true
    }

    fun startRow(r: Int, p: Offset): Boolean {
        val b = cardRect(r) ?: return false
        grab = p - b.topLeft
        size = b.size
        pointer = p
        row = r
        return true
    }

    fun end() {
        key = null
        row = null
        endedAt = SystemClock.uptimeMillis()
    }

    /** A tap that ends a drag (a long-press released without moving) must not open the editor. */
    fun clickSuppressed() = key != null || row != null || SystemClock.uptimeMillis() - endedAt < 400

    fun moveKey(state: EditorState, p: Offset) {
        pointer = p
        val from = key ?: return
        val to = keyTarget(state.rows, from, p) ?: return
        key = state.moveKeyTo(from, to)
    }

    /**
     * Where the dragged key at [from] should go for pointer [p], or null to stay. In its own
     * row a key moves once the pointer passes the middle of a neighbour, which keeps keys of
     * different widths from swapping back and forth. In another row it goes before or after
     * the key under the pointer, or to the end when the pointer is past the last key.
     */
    private fun keyTarget(rows: List<List<KeySpec>>, from: KeyPos, p: Offset): KeyPos? {
        val r = rows.indices.minByOrNull { i ->
            val b = cardRect(i) ?: return@minByOrNull Float.MAX_VALUE
            when {
                p.y < b.top -> b.top - p.y
                p.y > b.bottom -> p.y - b.bottom
                else -> 0f
            }
        } ?: return null
        val keys = rows[r]
        for (i in keys.indices) {
            val b = tileRect(KeyPos(r, i)) ?: continue
            if (!b.contains(p)) continue
            if (r == from.row) {
                if (i == from.index) return null
                val past = if (i > from.index) p.x > b.center.x else p.x < b.center.x
                return if (past) KeyPos(r, i) else null
            }
            return KeyPos(r, if (p.x < b.center.x) i else i + 1)
        }
        val lastIndex = keys.lastIndex
        val last = if (lastIndex >= 0) tileRect(KeyPos(r, lastIndex)) else null
        val pastEnd = last == null || p.y > last.bottom || (p.y >= last.top && p.x > last.right)
        if (!pastEnd) return null
        return if (r == from.row) {
            if (from.index == lastIndex) null else KeyPos(r, lastIndex)
        } else {
            KeyPos(r, keys.size)
        }
    }

    /** Swaps the dragged row with a neighbour once the dragged card's middle passes the neighbour's middle. */
    fun moveRow(state: EditorState, p: Offset) {
        pointer = p
        val r = row ?: return
        val middle = p.y - grab.y + size.height / 2
        val above = if (r > 0) cardRect(r - 1) else null
        val below = if (r < state.rows.lastIndex) cardRect(r + 1) else null
        if (above != null && middle < above.center.y) {
            state.moveRow(r, -1)
            row = r - 1
        } else if (below != null && middle > below.center.y) {
            state.moveRow(r, 1)
            row = r + 1
        }
    }
}

/** Row handles drag at once; keys drag after a long-press, so a normal swipe still scrolls. */
private suspend fun PointerInputScope.dragGestures(state: EditorState, dnd: DragState, haptic: HapticFeedback) =
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val handleRow = dnd.handleAt(down.position, state.rows.size)
        if (handleRow != null) {
            val start = awaitTouchSlopOrCancellation(down.id) { change, _ -> change.consume() } ?: return@awaitEachGesture
            if (!dnd.startRow(handleRow, start.position)) return@awaitEachGesture
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            try {
                drag(start.id) { change ->
                    dnd.moveRow(state, change.position)
                    change.consume()
                }
            } finally {
                dnd.end()
            }
            return@awaitEachGesture
        }
        val pos = dnd.keyAt(down.position, state.rows) ?: return@awaitEachGesture
        val press = awaitStillLongPress(down) ?: return@awaitEachGesture
        if (!dnd.startKey(pos, press.position)) return@awaitEachGesture
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        try {
            drag(press.id) { change ->
                dnd.moveKey(state, change.position)
                change.consume()
            }
        } finally {
            dnd.end()
        }
    }

/**
 * Waits for a long-press that stays in place. Returns null if the pointer is lifted, its
 * events are consumed, or it moves more than the touch slop first, so a slow scroll that
 * starts on a key never turns into a drag.
 */
private suspend fun AwaitPointerEventScope.awaitStillLongPress(down: PointerInputChange): PointerInputChange? {
    val slop = viewConfiguration.touchSlop
    var last = down
    return try {
        withTimeout(viewConfiguration.longPressTimeoutMillis) {
            var cancelled = false
            while (!cancelled) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                cancelled = change == null || !change.pressed || change.isConsumed ||
                    (change.position - down.position).getDistance() > slop
                if (change != null) last = change
            }
            null
        }
    } catch (e: PointerEventTimeoutCancellationException) {
        last
    }
}

// ---------------------------------------------------------------- screen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExtraKeysEditorScreen(
    state: EditorState,
    onBack: () -> Unit,
    onSave: (message: String) -> Unit,
    onDiscard: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    var confirmResetAll by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Extra Keys") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                actions = {
                    TextButton(onClick = { onSave("Extra keys saved") }, enabled = state.dirty) { Text("Save") }
                    IconButton(onClick = { menuOpen = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "More") }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Reset all to default") },
                            onClick = { menuOpen = false; confirmResetAll = true },
                        )
                    }
                },
            )
        },
    ) { padding ->
        val scroll = rememberScrollState()
        // Preview height seen in the previous layout pass. A plain holder, not state: it is only
        // read and written while measuring.
        val lastPreviewHeight = remember { IntArray(1) { -1 } }
        Layout(
            modifier = Modifier.fillMaxSize().padding(padding),
            content = {
                KeysPreview(state)
                Column(
                    Modifier.fillMaxWidth().verticalScroll(scroll).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TemplatesSection(state)
                    // Title, Visual | Raw toggle and error line, then the tab's editor.
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LayoutTitle(state)
                        state.error?.let {
                            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (state.rawTab) RawEditor(state) else VisualEditor(state)
                    OptionsSection(state)
                }
            },
        ) { measurables, constraints ->
            val loose = constraints.copy(minHeight = 0)
            val preview = measurables[0].measure(loose)
            val rest = (constraints.maxHeight - preview.height).coerceAtLeast(0)
            // When the preview grows (toolbar height slider, added row), the scroll area shrinks
            // from the top. Scroll by the same amount, in this same pass, so the content stays
            // where it is on screen and the preview grows over it instead of pushing it down.
            // Reads without observation, so scrolling does not remeasure this whole layout.
            val before = Snapshot.withoutReadObservation { scroll.value }
            val list = measurables[1].measure(loose.copy(minHeight = rest, maxHeight = rest))
            val delta = if (lastPreviewHeight[0] >= 0) preview.height - lastPreviewHeight[0] else 0
            lastPreviewHeight[0] = preview.height
            if (delta != 0) {
                // Measuring may already have clamped the scroll position to the new maximum.
                val now = Snapshot.withoutReadObservation { scroll.value }
                scroll.dispatchRawDelta((before + delta - now).toFloat())
            }
            layout(constraints.maxWidth, constraints.maxHeight) {
                preview.place(0, 0)
                list.place(0, preview.height)
            }
        }
    }

    state.editing?.let { pos ->
        // index == row size: adding a new key at the end of the row.
        if (pos.row in state.rows.indices && pos.index in 0..state.rows[pos.row].size) {
            KeyEditDialog(state, pos, onDismiss = { state.editing = null })
        } else {
            state.editing = null
        }
    }

    state.deletingRow?.let { r ->
        if (r !in state.rows.indices) {
            state.deletingRow = null
        } else {
            val count = state.rows[r].size
            AlertDialog(
                onDismissRequest = { state.deletingRow = null },
                title = { Text("Delete row ${r + 1}?") },
                text = { Text(if (count == 0) "Row ${r + 1} is empty." else "Row ${r + 1} and its $count key${if (count == 1) "" else "s"} will be removed.") },
                confirmButton = { DangerButton("Delete") { state.deleteRow(r); state.deletingRow = null } },
                dismissButton = { TextButton(onClick = { state.deletingRow = null }) { Text("Cancel") } },
            )
        }
    }

    state.pendingTemplate?.let { t ->
        AlertDialog(
            onDismissRequest = { state.pendingTemplate = null },
            title = { Text("Load \"${t.name}\"?") },
            text = { Text("This replaces the layout you are editing. Your unsaved changes will be lost.") },
            confirmButton = { Button(onClick = { state.applyTemplate(t); state.pendingTemplate = null }) { Text("Load") } },
            dismissButton = { TextButton(onClick = { state.pendingTemplate = null }) { Text("Cancel") } },
        )
    }

    if (confirmResetAll) {
        AlertDialog(
            onDismissRequest = { confirmResetAll = false },
            title = { Text("Reset all to default?") },
            text = {
                Text(
                    "The layout, label style, all caps and toolbar height go back to their defaults, and built-in " +
                        "templates are restored. Your custom templates are not affected.",
                )
            },
            confirmButton = {
                Button(onClick = {
                    confirmResetAll = false
                    state.resetToDefault()
                    state.builtInChanges = ExtraKeysConfig.BuiltInChanges()
                    ExtraKeysConfig.saveBuiltInChanges(state.builtInChanges)
                    // Confirmed already, so it is saved straight away.
                    onSave("Extra keys reset to default")
                }) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { confirmResetAll = false }) { Text("Cancel") } },
        )
    }

    if (state.confirmDiscard) {
        AlertDialog(
            onDismissRequest = { state.confirmDiscard = false },
            title = { Text("Discard changes?") },
            text = { Text("Your changes to the extra keys haven't been saved.") },
            confirmButton = { DangerButton("Discard", onClick = onDiscard) },
            dismissButton = { TextButton(onClick = { state.confirmDiscard = false }) { Text("Keep editing") } },
        )
    }
}

/** The real extra keys view, rebuilt from the layout being edited. Buttons do nothing here. */
@Composable
private fun KeysPreview(state: EditorState) {
    val value = state.currentValue()
    val info = remember(value, state.style) {
        try { ExtraKeysInfo(value, state.style, ExtraKeysConstants.CONTROL_CHARS_ALIASES) } catch (e: Exception) { null }
    }
    // Same row height as the terminal's toolbar: its default height times terminal-toolbar-height.
    val rowHeight = 37.5.dp * state.toolbarHeight
    val rowHeightPx = with(LocalDensity.current) { rowHeight.toPx() }
    val allCaps = state.allCaps
    val rowCount = info?.matrix?.size?.coerceAtLeast(1) ?: 1
    Box(
        Modifier.fillMaxWidth().background(Color.Black).height(rowHeight * rowCount),
        contentAlignment = Alignment.Center,
    ) {
        if (info == null) {
            Text("Invalid layout", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        } else {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx -> ExtraKeysView(ctx, null).apply { setExtraKeysViewClient(NoOpExtraKeysClient) } },
                update = { view ->
                    view.setButtonTextAllCaps(allCaps)
                    view.reload(info, rowHeightPx)
                },
            )
        }
    }
}

private object NoOpExtraKeysClient : ExtraKeysView.IExtraKeysView {
    override fun onExtraKeyButtonClick(view: View?, buttonInfo: ExtraKeyButton?, button: MaterialButton?) {}
    override fun performExtraKeyButtonHapticFeedback(view: View?, buttonInfo: ExtraKeyButton?, button: MaterialButton?) = false
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
}

/**
 * Section title with an ⓘ button that opens a help dialog. [trailing] goes at the right end,
 * for example a Reset button; the row is always 40 dp tall, so it doesn't jump when that appears.
 */
@Composable
private fun SectionTitleWithHelp(
    text: String,
    helpTitle: String,
    trailing: @Composable () -> Unit = {},
    help: @Composable () -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
        SectionTitle(text)
        InfoButton { open = true }
        Spacer(Modifier.weight(1f))
        trailing()
    }
    if (open) HelpDialog(helpTitle, onDismiss = { open = false }, content = help)
}

@Composable
private fun InfoButton(onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(32.dp)) {
        Icon(
            Icons.Outlined.Info,
            contentDescription = "Help",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun HelpDialog(title: String, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CompositionLocalProvider(LocalTextStyle provides MaterialTheme.typography.bodyMedium) { content() }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
private fun HelpHeading(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
private fun HelpBullet(text: String) {
    Row {
        Text("•", modifier = Modifier.width(14.dp))
        Text(codeText(text), modifier = Modifier.weight(1f))
    }
}

/** A help paragraph. Text in `backticks` is shown as code. */
@Composable
private fun HelpParagraph(text: String) {
    Text(codeText(text))
}

/** [text] with each `backtick` part in monospace on a darker background, and the backticks removed. */
@Composable
private fun codeText(text: String): AnnotatedString {
    val code = SpanStyle(fontFamily = FontFamily.Monospace, background = MaterialTheme.colorScheme.surfaceContainerHighest)
    return remember(text, code) {
        buildAnnotatedString {
            text.split('`').forEachIndexed { i, part ->
                // Odd parts are inside backticks. A thin space on each side pads the background.
                if (i % 2 == 1) withStyle(code) { append("\u2009$part\u2009") } else append(part)
            }
        }
    }
}

/** Filled red button for a dialog action that deletes or discards something. */
@Composable
private fun DangerButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
        ),
    ) { Text(text) }
}

/**
 * A 32 dp text button, for Reset next to a title. A normal text button is at least 48 dp tall
 * (its touch area), which would make a 40 dp row grow when it appears.
 */
@Composable
private fun SmallTextButton(text: String, onClick: () -> Unit) {
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
        TextButton(onClick = onClick, modifier = Modifier.height(32.dp), contentPadding = PaddingValues(horizontal = 12.dp)) {
            Text(text)
        }
    }
}

/** A 32 dp two-or-more part toggle with 8 dp corners, like the Key / Macro one but smaller. */
@Composable
private fun SmallSegmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    // Every segment is as wide as the widest label, so the halves match.
    Layout(
        modifier = Modifier.height(32.dp).clip(BUTTON_SHAPE).border(1.dp, colors.outline, BUTTON_SHAPE),
        content = {
            options.forEachIndexed { i, label ->
                Box(
                    Modifier
                        .background(if (i == selected) colors.secondaryContainer else Color.Transparent)
                        .drawBehind {
                            if (i > 0) drawLine(colors.outline, Offset(0f, 0f), Offset(0f, size.height), 1.dp.toPx())
                        }
                        .clickable { if (i != selected) onSelect(i) }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (i == selected) colors.onSecondaryContainer else colors.onSurfaceVariant,
                    )
                }
            }
        },
    ) { measurables, constraints ->
        val h = constraints.maxHeight
        val w = measurables.maxOf { it.maxIntrinsicWidth(h) }
        val placeables = measurables.map { it.measure(Constraints.fixed(w, h)) }
        layout(w * placeables.size, h) {
            placeables.forEachIndexed { i, p -> p.place(i * w, 0) }
        }
    }
}

/** Dialog buttons with [start] at the left (Delete) and [end] at the right (Cancel, OK). */
@Composable
private fun SplitButtons(start: @Composable () -> Unit, end: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        start()
        Spacer(Modifier.weight(1f))
        end()
    }
}

/** Dialogs where something is typed or chosen: a tap outside (also the start of a swipe on the
 * navigation pill) doesn't close them. Back and Cancel still do. */
private val KEEP_OPEN = DialogProperties(dismissOnClickOutside = false)

/** "3 rows · 21 keys", or null if [value] isn't a valid layout. */
private fun layoutSummary(value: String): String? = try {
    val rows = ExtraKeysConfig.parse(value)
    val keys = rows.sumOf { it.size }
    "${rows.size} row${if (rows.size == 1) "" else "s"} · $keys key${if (keys == 1) "" else "s"}"
} catch (e: Exception) {
    null
}

/** Unselected chips get a fill, so they stand out from the dialog background. */
@Composable
private fun pickerChipColors() = FilterChipDefaults.filterChipColors(
    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
)

private val BUTTON_SHAPE = RoundedCornerShape(8.dp)

/**
 * The page's bordered button. [primary] is for buttons that add something (accent border and
 * text); the others pick something (grey border, normal text).
 */
@Composable
private fun BorderedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    endPadding: androidx.compose.ui.unit.Dp = 12.dp,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier
            .heightIn(min = 40.dp)
            .clip(BUTTON_SHAPE)
            .border(1.dp, if (primary) colors.primary else colors.outline, BUTTON_SHAPE)
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = endPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        CompositionLocalProvider(
            LocalContentColor provides if (primary) colors.primary else colors.onSurface,
            LocalTextStyle provides MaterialTheme.typography.labelLarge,
        ) { content() }
    }
}

@Composable
private fun HelpText(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Button that opens a picker dialog. */
@Composable
private fun DropdownButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    BorderedButton(onClick = onClick, modifier = modifier, primary = false, endPadding = 6.dp) {
        Text(text)
        Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
    }
}

/** "+ text" button. */
@Composable
private fun AddButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    BorderedButton(onClick = onClick, modifier = modifier) {
        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(text)
    }
}

// ---------------------------------------------------------------- templates

/** The filter chips above the template cards. */
private enum class TemplateFilter(val label: String) { ALL("All"), BUILT_IN("Built-in"), CUSTOM("Custom") }

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TemplatesSection(state: EditorState) {
    var naming by rememberSaveable { mutableStateOf(false) }
    var managing by remember { mutableStateOf<Template?>(null) }
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    var overwriting by remember { mutableStateOf<Template?>(null) }
    // Survives rotation, but a fresh visit to the screen always starts on All.
    var filter by rememberSaveable { mutableStateOf(TemplateFilter.ALL) }

    fun persist(list: List<Template>) {
        state.userTemplates = list
        ExtraKeysConfig.saveUserTemplates(list)
    }

    fun persistBuiltIn(changes: ExtraKeysConfig.BuiltInChanges) {
        state.builtInChanges = changes
        ExtraKeysConfig.saveBuiltInChanges(changes)
    }

    val userNames = state.userTemplates.map { it.name }.toSet()
    // A built-in template that has the name of one of the user's (possible after Reset) is told apart.
    val builtIns = ExtraKeysConfig.builtInTemplates(state.builtInChanges).map {
        if (it.name in userNames) it.copy(name = "${it.name} (built-in)") else it
    }
    val all = builtIns + state.userTemplates
    val names = all.map { it.name }

    // The chips sit closer to the title than the page's usual gap.
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SectionTitleWithHelp(
            "Templates",
            "Templates",
            trailing = {
                // Like the Reset of the toolbar height: only there when there is something to restore.
                if (!state.builtInChanges.isEmpty) SmallTextButton("Reset") { confirmReset = true }
            },
        ) {
            HelpHeading("Using templates")
            HelpBullet(
                "Templates are ready-made layouts. Tapping one loads it into the editor in place of the " +
                    "current layout. Nothing is saved until you tap `Save`, so you can try a few.",
            )
            HelpBullet("The terminal only uses the layout you save.")
            HelpBullet("`All`, `Built-in` and `Custom` above the cards show only those templates.")
            HelpHeading("Built-in templates")
            HelpBullet("Long-press a built-in template to rename or delete it.")
            HelpBullet(
                "After that, `Reset` appears next to this title. Tapping it restores the built-in templates. " +
                    "Your custom templates are not affected.",
            )
            HelpHeading("Custom templates")
            HelpBullet("To make one, load a template or build a layout from scratch, then tap `+ Save current` and give it a name.")
            HelpBullet("Long-press a custom template to overwrite it with the layout you are editing, rename it or delete it.")
            HelpBullet("They are stored in `~/.termux/extra-keys-templates.json`, so the Backup feature includes them.")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TemplateFilter.entries.forEach { f ->
                val selected = f == filter
                FilterChip(
                    selected = selected,
                    onClick = { filter = f },
                    label = { Text(f.label) },
                    leadingIcon = if (selected) {
                        { Icon(Icons.Filled.Check, contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) }
                    } else null,
                    colors = pickerChipColors(),
                )
            }
        }
    }
    val shown = when (filter) {
        TemplateFilter.ALL -> all
        TemplateFilter.BUILT_IN -> builtIns
        TemplateFilter.CUSTOM -> state.userTemplates
    }
    if (filter == TemplateFilter.BUILT_IN && shown.isEmpty()) {
        Text(
            "No built-in templates present. Tap Reset to bring them back.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    // The extra bottom padding sets the Layout title a little further apart from the cards.
    LazyRow(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(shown, key = { if (it.builtIn) "b:" + it.origin else "u:" + it.name }) { t ->
            TemplateCard(
                template = t,
                onClick = { if (state.layoutEdited()) state.pendingTemplate = t else state.applyTemplate(t) },
                onLongClick = { managing = t },
            )
        }
        // Saving makes a custom template, so the button is not offered under Built-in.
        if (filter != TemplateFilter.BUILT_IN) item {
            // As tall as the template cards next to it.
            AddButton("Save current", onClick = { naming = true }, modifier = Modifier.height(56.dp))
        }
    }

    // Why the layout being edited can't be saved as a template, or null if it can.
    fun invalidReason(): String? = ExtraKeysConfig.validate(state.currentValue(), state.style)?.let {
        "The layout you are editing has an error, so it can't be saved: $it"
    }

    if (naming) {
        val value = state.currentValue()
        NameDialog(
            title = "Save as template",
            initial = "",
            existing = names,
            onDismiss = { naming = false },
            message = layoutSummary(value)?.let { "Saves the layout you are editing: $it." },
            blockReason = invalidReason(),
            onConfirm = { name ->
                persist(state.userTemplates + Template(name, value, false))
                naming = false
            },
        )
    }

    overwriting?.let { t ->
        val reason = invalidReason()
        AlertDialog(
            onDismissRequest = { overwriting = null },
            title = { Text("Overwrite \"${t.name}\"?") },
            text = {
                Text(
                    reason ?: ("The template is replaced with the layout you are editing" +
                        (layoutSummary(state.currentValue())?.let { " ($it)" } ?: "") + ". It keeps its name."),
                    color = if (reason != null) MaterialTheme.colorScheme.error else Color.Unspecified,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        persist(state.userTemplates.map { if (it == t) it.copy(value = state.currentValue()) else it })
                        overwriting = null
                    },
                    enabled = reason == null,
                ) { Text("Overwrite") }
            },
            dismissButton = { TextButton(onClick = { overwriting = null }) { Text("Cancel") } },
        )
    }

    managing?.let { t ->
        var renaming by remember(t) { mutableStateOf(false) }
        val origin = t.origin
        if (renaming) {
            NameDialog(
                title = "Rename template",
                initial = t.name,
                existing = names.filter { it != t.name },
                onDismiss = { managing = null },
                onConfirm = { name ->
                    if (t.builtIn && origin != null) {
                        val c = state.builtInChanges
                        persistBuiltIn(c.copy(renamed = if (name == origin) c.renamed - origin else c.renamed + (origin to name)))
                    } else {
                        persist(state.userTemplates.map { if (it == t) it.copy(name = name) else it })
                    }
                    managing = null
                },
            )
        } else {
            AlertDialog(
                onDismissRequest = { managing = null },
                title = { Text(t.name) },
                text = {
                    Text(
                        if (t.builtIn) "Rename or delete this built-in template. Reset in the Templates title brings it back."
                        else "Overwrite it with the layout you are editing, rename it or delete it.",
                    )
                },
                confirmButton = {
                    SplitButtons(
                        start = {
                            TextButton(
                                onClick = {
                                    if (t.builtIn && origin != null) {
                                        val c = state.builtInChanges
                                        persistBuiltIn(c.copy(renamed = c.renamed - origin, hidden = c.hidden + origin))
                                    } else {
                                        persist(state.userTemplates.filter { it != t })
                                    }
                                    managing = null
                                },
                            ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                        },
                    ) {
                        if (!t.builtIn) TextButton(onClick = { overwriting = t; managing = null }) { Text("Overwrite") }
                        TextButton(onClick = { renaming = true }) { Text("Rename") }
                    }
                },
            )
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset built-in templates?") },
            text = { Text("Deleted and renamed built-in templates will be restored. Your custom templates are not affected.") },
            confirmButton = {
                Button(onClick = { persistBuiltIn(ExtraKeysConfig.BuiltInChanges()); confirmReset = false }) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TemplateCard(template: Template, onClick: () -> Unit, onLongClick: () -> Unit) {
    val summary = remember(template.value) { layoutSummary(template.value) ?: "invalid" }
    // Same look as the row cards: page background with a grey border.
    Column(
        Modifier
            .height(56.dp)
            .clip(BUTTON_SHAPE)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, BUTTON_SHAPE)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(template.name, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        Text(
            if (template.builtIn) "Built-in · $summary" else summary,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

/**
 * Asks for a template name. [message] says what is saved; [blockReason], when set, says why it
 * can't be saved and keeps Save greyed out. The field gets the keyboard when the dialog opens.
 */
@Composable
private fun NameDialog(
    title: String,
    initial: String,
    existing: List<String>,
    onDismiss: () -> Unit,
    message: String? = null,
    blockReason: String? = null,
    onConfirm: (String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initial) }
    val trimmed = name.trim()
    val error = when {
        trimmed.isEmpty() -> "Enter a name"
        trimmed in existing -> "A template with this name exists"
        else -> null
    }
    val canSave = error == null && blockReason == null
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        focus.requestFocus()
        keyboard?.show()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = KEEP_OPEN,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (blockReason != null) {
                    Text(blockReason, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                } else if (message != null) {
                    Text(message, style = MaterialTheme.typography.bodyMedium)
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    CompactField(
                        name,
                        { name = it },
                        "Template name",
                        modifier = Modifier.fillMaxWidth().focusRequester(focus),
                        onDone = { if (canSave) onConfirm(trimmed) },
                    )
                    // The line keeps its space while empty, so the dialog doesn't jump as you type.
                    Text(
                        if (error != null && name.isNotEmpty()) error else "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        minLines = 1,
                    )
                }
            }
        },
        confirmButton = { Button(onClick = { onConfirm(trimmed) }, enabled = canSave) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

// ---------------------------------------------------------------- visual tab

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VisualEditor(state: EditorState) {
    val dnd = remember { DragState() }
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    Box(
        Modifier
            .fillMaxWidth()
            .onGloballyPositioned { dnd.container = it }
            .pointerInput(Unit) { dragGestures(state, dnd, haptic) },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            state.rows.forEachIndexed { r, row ->
                val lifted = dnd.row == r
                // The outer box reports the card's place in the layout; the card inside is
                // shifted to follow the finger, so the shift never feeds back into the layout.
                Box(Modifier.onGloballyPositioned { dnd.cards[r] = it }.zIndex(if (lifted) 1f else 0f)) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                if (dnd.row == r) {
                                    val top = dnd.cardRect(r)?.top
                                    translationY = if (top != null) dnd.pointer.y - dnd.grab.y - top else 0f
                                } else {
                                    translationY = 0f
                                }
                            }
                            .then(if (lifted) Modifier.shadow(8.dp, RoundedCornerShape(8.dp)) else Modifier)
                            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp))
                            .border(
                                1.dp,
                                if (lifted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                RoundedCornerShape(8.dp),
                            )
                            .padding(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        // Title on the left, drag handle in the middle, bin on the right.
                        Box(Modifier.fillMaxWidth()) {
                            Text(
                                "Row ${r + 1}",
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.align(Alignment.CenterStart),
                            )
                            Box(
                                Modifier
                                    .align(Alignment.Center)
                                    .size(width = 64.dp, height = 40.dp)
                                    .onGloballyPositioned { dnd.handles[r] = it },
                                contentAlignment = Alignment.Center,
                            ) {
                                DragDots(MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Box(Modifier.align(Alignment.CenterEnd)) {
                                BinButton("Delete row", enabled = state.rows.size > 1) { state.deletingRow = r }
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            row.forEachIndexed { i, key ->
                                val pos = KeyPos(r, i)
                                KeyTile(
                                    label = key.label(),
                                    popupLabel = key.popup?.label(),
                                    placeholder = dnd.key == pos,
                                    modifier = Modifier.onGloballyPositioned { dnd.tiles[pos] = it },
                                    onClick = { if (!dnd.clickSuppressed()) state.editing = pos },
                                )
                            }
                            // Opens an empty Add key dialog; the key is only added on OK.
                            AddTile { state.editing = KeyPos(r, row.size) }
                        }
                    }
                }
            }
        }

        // The dragged key follows the finger above everything; its place in the layout shows a placeholder.
        dnd.key?.let { pos ->
            state.rows.getOrNull(pos.row)?.getOrNull(pos.index)?.let { key ->
                val w = with(density) { dnd.size.width.toDp() }
                val h = with(density) { dnd.size.height.toDp() }
                KeyTile(
                    label = key.label(),
                    popupLabel = key.popup?.label(),
                    lifted = true,
                    modifier = Modifier
                        .zIndex(2f)
                        .offset { (dnd.pointer - dnd.grab).round() }
                        .size(w, h),
                    onClick = {},
                )
            }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        AddButton("Add row", onClick = { state.addRow() })
    }
}

/** "Layout" title with help that covers both tabs. */
@Composable
private fun LayoutTitle(state: EditorState) {
    SectionTitleWithHelp(
        "Layout",
        "Layout",
        trailing = {
            SmallSegmented(listOf("Visual", "Raw"), selected = if (state.rawTab) 1 else 0) { state.switchTab(it == 1) }
        },
    ) {
        HelpParagraph("The `Visual | Raw` toggle next to the title switches between the two modes. Both modes edit the same layout.")
        HelpParagraph("You can switch from `Raw` back to `Visual` only when the text is a valid layout. Otherwise an error shows what to fix.")
        HelpHeading("Visual mode")
        HelpBullet("Each card is one row of keys, top to bottom as on the toolbar.")
        HelpBullet(
            "The small colored text above a key's label is its swipe-up popup, i.e., its secondary action. " +
                "It is sent by swiping up on the key.",
        )
        HelpBullet("Tap a key to edit it: change its label or the action it performs, add a swipe-up popup, or delete it.")
        HelpBullet("To move a key, long-press it and drag it. Keys can also be moved between rows.")
        HelpBullet("Drag a row by its handle (at the top middle) to change the row order. The bin icon deletes the row.")
        HelpBullet("`+` adds a key at the end of a row. `+ Add row` adds a new row.")
        HelpHeading("Raw mode")
        HelpBullet("The same layout as text, in the form it is saved: the `extra-keys` value in `~/.termux/termux.properties`.")
        HelpBullet("Each pair of square brackets `[ … ]` represents a row, and the keys are separated by commas.")
        HelpBullet(
            "A key is a key name such as `ESC` or `UP`, a character such as `'/'`, a simple object such as " +
                "`{key: '-', popup: '|'}` or `{macro: 'CTRL c', display: '^C'}`, or a nested object such as " +
                "`{key: 'ESC', display: 'Esc', popup: {macro: 'CTRL f d', display: 'tmux exit'}}`.",
        )
        HelpBullet("Add `repeat: true` to a key to repeat it while held, e.g. `{macro: 'CTRL w', display: DELW, repeat: true}`, or `repeat: false` to stop a key such as `BKSP` from repeating. Add `repeatDelay: 250` to set the time between repeats in milliseconds (default 80).")
        HelpBullet("Type backslashes only once; they are escaped when saving.")
    }
}

/** Row drag handle: 2 rows of 5 small dots, wider than the 3-dot icon. */
@Composable
private fun DragDots(color: Color) {
    // 3 dp dots, 6 dp apart centre to centre: 27 × 9 dp.
    Canvas(Modifier.size(width = 27.dp, height = 9.dp)) {
        val r = 1.5.dp.toPx()
        val step = 6.dp.toPx()
        for (row in 0..1) for (col in 0..4) {
            drawCircle(color, r, Offset(r + col * step, r + row * step))
        }
    }
}

/**
 * Delete button: a thin bin with no border, like the ⓘ next to it in the key dialog. [tint]
 * defaults to grey; the key dialog passes red.
 */
@Composable
private fun BinButton(
    description: String,
    enabled: Boolean = true,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(32.dp)) {
        Icon(
            Icons.Outlined.OutlinedDelete,
            contentDescription = description,
            modifier = Modifier.size(20.dp),
            tint = if (enabled) tint else tint.copy(alpha = 0.38f),
        )
    }
}

@Composable
private fun KeyTile(
    label: String,
    popupLabel: String?,
    modifier: Modifier = Modifier,
    placeholder: Boolean = false,
    lifted: Boolean = false,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier
            .then(if (lifted) Modifier.shadow(6.dp, shape) else Modifier)
            .alpha(if (placeholder) 0.3f else 1f)
            .defaultMinSize(minWidth = 48.dp, minHeight = 44.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant, shape)
            .border(
                if (lifted) 2.dp else 1.dp,
                if (lifted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        // The popup is a small line above the label, like the second symbol on a keyboard key.
        // Every tile keeps that line, so tiles with and without a popup are the same height.
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                popupLabel ?: "",
                fontSize = 10.sp,
                lineHeight = 13.sp,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                // A long popup is cut short instead of making the tile wider.
                modifier = Modifier.widthIn(max = 64.dp),
            )
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1)
        }
    }
}

@Composable
private fun AddTile(onClick: () -> Unit) {
    // As tall as the key tiles.
    BorderedButton(onClick = onClick, modifier = Modifier.width(48.dp).height(44.dp)) {
        Icon(Icons.Filled.Add, contentDescription = "Add key", modifier = Modifier.size(20.dp))
    }
}

// ---------------------------------------------------------------- raw tab and options

@Composable
private fun RawEditor(state: EditorState) {
    OutlinedTextField(
        value = state.rawText,
        onValueChange = { state.updateRaw(it) },
        modifier = Modifier.fillMaxWidth(),
        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
        minLines = 6,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false),
        supportingText = {
            if (state.error == null) Text("✓ Valid") else Text("✗ Invalid", color = MaterialTheme.colorScheme.error)
        },
    )
}

@Composable
private fun OptionsSection(state: EditorState) {
    var styleMenu by rememberSaveable { mutableStateOf(false) }
    SectionTitle("Options")
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Label style")
            HelpText("Symbols the toolbar shows for named keys")
        }
        DropdownButton(ExtraKeysConfig.STYLE_NAMES[state.style] ?: state.style, onClick = { styleMenu = true })
    }
    if (styleMenu) {
        LabelStyleDialog(
            current = state.style,
            onPick = { s ->
                styleMenu = false
                if (s != state.style) {
                    state.style = s
                    state.dirty = true
                }
            },
            onDismiss = { styleMenu = false },
        )
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("All caps labels")
            HelpText("Only changes how labels look. A key with the value Bksp still types the letters.")
        }
        Switch(checked = state.allCaps, onCheckedChange = { state.allCaps = it; state.dirty = true }, colors = ntSwitchColors())
    }
    Column {
        // 40 dp; the 32 dp Reset fits inside, so the row doesn't grow when Reset appears.
        Row(Modifier.height(40.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Toolbar height")
                HelpText("Multiplier for the height of each row")
            }
            if (!ExtraKeysConfig.isDefaultToolbarHeight(state.toolbarHeight)) {
                SmallTextButton("Reset") { state.toolbarHeight = ExtraKeysConfig.TOOLBAR_HEIGHT_DEFAULT; state.dirty = true }
            }
            Text(
                ExtraKeysConfig.formatToolbarHeight(state.toolbarHeight) + "×",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
        Slider(
            value = state.toolbarHeight,
            onValueChange = { state.toolbarHeight = Math.round(it * 10) / 10f; state.dirty = true },
            valueRange = ExtraKeysConfig.TOOLBAR_HEIGHT_MIN..ExtraKeysConfig.TOOLBAR_HEIGHT_MAX,
            // 0.4 to 3.0 in steps of 0.1: 26 intervals, so 25 stops between the ends.
            steps = 25,
        )
    }
}

/** The label styles as a radio list. Each row shows that style's own sample, so they can be compared. */
@Composable
private fun LabelStyleDialog(current: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    var chosen by rememberSaveable { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = KEEP_OPEN,
        title = { Text("Label style") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                HelpText("How named keys such as UP or BKSP are drawn. Keys with a label keep their label.")
                Spacer(Modifier.height(6.dp))
                ExtraKeysConfig.STYLES.forEach { s ->
                    val sample = remember(s) { ExtraKeysConfig.styleSample(s) }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(BUTTON_SHAPE)
                            .clickable { chosen = s }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = s == chosen, onClick = { chosen = s })
                        Column(Modifier.weight(1f)) {
                            Text(ExtraKeysConfig.STYLE_NAMES[s] ?: s, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                sample,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { Button(onClick = { onPick(chosen) }) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

// ---------------------------------------------------------------- key dialog

/** Editable copy of a key or popup: a named key / character, or a macro. */
private class KeyDraft(spec: KeySpec?) {
    /** Key name this key types as text (a macro like `E N T E R`), if it is one. */
    private val word = spec?.macro?.let { ExtraKeysConfig.wordFromTextMacro(it) }

    var isMacro by mutableStateOf(spec?.macro != null && word == null)
    var value by mutableStateOf(word ?: spec?.macro ?: spec?.key ?: "")
    var typeAsText by mutableStateOf(word != null)
    var label by mutableStateOf(spec?.display?.takeIf { it != word } ?: "")

    /** A key whose value is a key name can type that name as text instead of pressing the key. */
    val canTypeAsText: Boolean get() = !isMacro && ExtraKeysConfig.keyName(value) != null

    private val asText: Boolean get() = canTypeAsText && typeAsText

    fun toSpec(popup: KeySpec?): KeySpec = KeySpec(
        key = if (isMacro || asText) null else value,
        macro = when {
            asText -> ExtraKeysConfig.textMacro(value)
            isMacro -> value
            else -> null
        },
        // Without a label the key would show the split macro ("E N T E R").
        display = label.ifEmpty { if (asText) value else null },
        popup = popup,
    )

    /** What pressing the key does. */
    fun parts(): List<Part> = if (asText) listOf(Part(PartKind.TEXT, value)) else ExtraKeysConfig.describe(value, isMacro)

    companion object {
        /** Keeps a draft when Android closes the app to free memory. */
        val Saver = listSaver<KeyDraft, Any>(
            save = { listOf(it.isMacro, it.value, it.typeAsText, it.label) },
            restore = {
                KeyDraft(null).apply {
                    isMacro = it[0] as Boolean
                    value = it[1] as String
                    typeAsText = it[2] as Boolean
                    label = it[3] as String
                }
            },
        )
    }
}

@Composable
private fun KeyEditDialog(state: EditorState, pos: KeyPos, onDismiss: () -> Unit) {
    // One past the end of the row: a new key, added only on OK.
    val adding = pos.index == state.rows[pos.row].size
    val original = remember { state.rows[pos.row].getOrNull(pos.index) ?: KeySpec() }
    val main = rememberSaveable(saver = KeyDraft.Saver) { KeyDraft(original) }
    var hasPopup by rememberSaveable { mutableStateOf(original.popup != null) }
    val popup = rememberSaveable(saver = KeyDraft.Saver) { KeyDraft(original.popup) }
    // null: the key's own default, which follows the value as it is edited.
    var repeatSetting by rememberSaveable { mutableStateOf(original.repeat) }
    var delayText by rememberSaveable { mutableStateOf(original.repeatDelay?.toString() ?: "") }
    val delay = delayText.trim().toIntOrNull()
    val delayError = if (delayText.isNotBlank() && (delay == null || delay !in ExtraKeysConfig.REPEAT_DELAY_RANGE))
        "Repeat every: enter a whole number from ${ExtraKeysConfig.REPEAT_DELAY_RANGE.first} to ${ExtraKeysConfig.REPEAT_DELAY_RANGE.last}"
    else null
    val context = LocalContext.current

    val base = main.toSpec(if (hasPopup) popup.toSpec(null) else null)
    val repeatDefault = base.repeatsByDefault()
    // Written only when it differs from the default, so plain keys stay plain in termux.properties.
    val repeatSpec = base.copy(repeat = repeatSetting?.takeIf { it != repeatDefault && !base.isModifier() })
    // The delay is kept only while the key repeats.
    val spec = repeatSpec.copy(repeatDelay = if (repeatSpec.repeats()) delay else null)
    val error = (if (repeatSpec.repeats()) delayError else null) ?: ExtraKeysConfig.validateKey(spec)
    // A new key starts empty; OK stays disabled, but "enter a key name" only shows once you type.
    val showError = error != null && !(adding && main.value.isEmpty())
    var helpOpen by rememberSaveable { mutableStateOf(false) }
    if (helpOpen) HelpDialog("Editing a key", onDismiss = { helpOpen = false }) { KeyHelp() }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = KEEP_OPEN,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (adding) "Add key" else "Edit key", modifier = Modifier.weight(1f))
                InfoButton { helpOpen = true }
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                KeyDraftFields(main, state.style)

                // The ⓘ help explains repeat; modifiers lock when held, so it is off for them.
                SwitchRow(
                    "Repeat while held",
                    spec.repeats(),
                    onChange = { repeatSetting = it },
                    enabled = !base.isModifier(),
                    style = MaterialTheme.typography.bodyLarge,
                    onDisabledTap = {
                        Toast.makeText(context, "CTRL, ALT, SHIFT and FN lock when held, so they can't repeat.", Toast.LENGTH_SHORT).show()
                    },
                )
                if (repeatSpec.repeats()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Repeat every", style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.width(8.dp))
                        CompactField(
                            value = delayText,
                            onValueChange = { v -> delayText = v.filter { it.isDigit() }.take(4) },
                            placeholder = "${ExtraKeysConfig.REPEAT_DELAY_DEFAULT} (default)",
                            modifier = Modifier.weight(1f),
                            keyboardType = KeyboardType.Number,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("ms", style = MaterialTheme.typography.bodyMedium)
                    }
                }

                // The ⓘ help explains popups.
                SwitchRow("Popup", hasPopup, onChange = { hasPopup = it }, style = MaterialTheme.typography.bodyLarge)
                if (hasPopup) KeyDraftFields(popup, state.style)

                if (showError && error != null) {
                    Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        // Delete at the bottom left, away from OK; not there when adding.
        confirmButton = {
            SplitButtons(
                start = {
                    if (!adding) {
                        TextButton(onClick = { state.deleteKey(pos); onDismiss() }) {
                            Text("Delete", color = MaterialTheme.colorScheme.error)
                        }
                    }
                },
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = { if (adding) state.addKey(pos.row, spec) else state.setKey(pos, spec); onDismiss() },
                    enabled = error == null,
                ) { Text(if (adding) "Add" else "OK") }
            }
        },
    )
}

/**
 * A text and a switch where the whole row is the tap area. Greyed out when not [enabled]; a tap
 * then calls [onDisabledTap] (to explain why), or does nothing when it is null.
 */
@Composable
private fun SwitchRow(
    text: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodyMedium,
    onDisabledTap: (() -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(BUTTON_SHAPE)
            .then(
                if (!enabled && onDisabledTap != null) Modifier.clickable(onClick = onDisabledTap)
                else Modifier.toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange),
            )
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            style = style,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.38f),
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        // The row handles taps; the switch only shows the state.
        Switch(checked = checked, onCheckedChange = null, enabled = enabled, colors = ntSwitchColors())
    }
}

@Composable
private fun KeyHelp() {
    HelpHeading("Key mode")
    HelpBullet(
        "Key sends one key. Enter a key name such as `ESC`, `UP` or `F5`, or choose one with `Pick`. " +
            "You can also enter a character such as `/`.",
    )
    HelpBullet("Anything that is not a key name is typed as it is.")
    HelpBullet("Key names are case-sensitive: `up` types the letters `u` and `p`.")
    HelpBullet("If the value matches a key name in a different case, a hint asks \"Did you mean `BKSP`?\". Tap it to fix the value.")
    HelpHeading("Macro mode")
    HelpBullet(
        "Macro sends several parts in order, separated by spaces. Each part is a key name, a modifier such as " +
            "`CTRL`, `ALT`, `SHIFT` or `FN` that applies to the next part, or text that is typed.",
    )
    HelpBullet(
        "The parts of a macro are typed with nothing between them. Use `SPACE` for a space. Extra spaces " +
            "between parts are removed when you save.",
    )
    HelpBullet("In Macro mode, `Pick` adds the key at the end of the macro.")
    HelpBullet("Examples: `CTRL c` sends Ctrl+C. `\\ ENTER` types \\ and then presses Enter.")
    HelpHeading("Type the word instead of pressing the key")
    HelpBullet("Works when the value is a key name.")
    HelpBullet("When turned on, the key name is typed as a word.")
    HelpBullet("Example: using it with `ENTER` types the letters `E N T E R` instead of pressing Enter.")
    HelpBullet("It is greyed out for other values.")
    HelpHeading("Live preview")
    HelpBullet("The line below the field shows what the Key or Macro would do, updating live.")
    HelpBullet("Key: presses a key. Modifier: `CTRL`, `ALT`, `SHIFT` or `FN`. App: an app action such as `KEYBOARD`, `PASTE` or `DRAWER`. Types: text typed as it is.")
    HelpHeading("Label")
    HelpBullet("Optional text shown on the key in place of its value or symbol, for example `^C` for a `CTRL c` macro.")
    HelpBullet("Leave it empty to use the symbol from Label style. The placeholder shows which one, for example \"shows ↑\".")
    HelpBullet("A label stays the same when you change Label style. All caps still applies to it.")
    HelpHeading("Repeat while held")
    HelpBullet("When on, holding the key sends it in a loop until you let go, like holding Backspace.")
    HelpBullet("It works for macros too. Example: a `CTRL w` macro deletes word after word.")
    HelpBullet("It is on by default for `UP`, `DOWN`, `LEFT`, `RIGHT`, `BKSP`, `DEL`, `PGUP` and `PGDN`, and off for other keys.")
    HelpBullet("It is greyed out for `CTRL`, `ALT`, `SHIFT` and `FN`: holding one of those locks it on instead.")
    HelpBullet("It is not available for popups, since a popup is sent only when you let go.")
    HelpHeading("Repeat every … ms")
    HelpBullet("Shown only when Repeat while held is on.")
    HelpBullet("Sets the time between two repeats, in milliseconds. Smaller is faster.")
    HelpBullet("Leave it empty for the default, 80 ms. It accepts 5 to 2000. For a key that deletes a word, try 200 to 300.")
    HelpBullet("The first repeat always waits for the long-press delay set in Android's accessibility settings.")
    HelpHeading("Popup")
    HelpBullet("A secondary action, sent when you swipe up on the key. It has the same fields as the key.")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KeyDraftFields(draft: KeyDraft, style: String) {
    @Suppress("UNCHECKED_CAST")
    val symbols = remember(style) { ExtraKeysInfo.getCharDisplayMapForStyle(style) as Map<String, String> }
    var picking by remember { mutableStateOf(false) }
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        SegmentedButton(
            selected = !draft.isMacro,
            onClick = { draft.isMacro = false },
            shape = SegmentedButtonDefaults.itemShape(0, 2, baseShape = BUTTON_SHAPE),
        ) { Text("Key") }
        SegmentedButton(
            selected = draft.isMacro,
            onClick = { draft.isMacro = true },
            shape = SegmentedButtonDefaults.itemShape(1, 2, baseShape = BUTTON_SHAPE),
        ) { Text("Macro") }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        CompactField(
            value = draft.value,
            onValueChange = { draft.value = it },
            placeholder = if (draft.isMacro) "e.g. CTRL c" else "e.g. ESC or /",
            modifier = Modifier.weight(1f),
            monospace = true,
        )
        Spacer(Modifier.width(8.dp))
        DropdownButton("Pick", onClick = { picking = true })
    }
    // Key names are case-sensitive: "Bksp" types letters. Offer the key name it was probably meant to be.
    val fixed = remember(draft.value, draft.isMacro) { caseFixed(draft.value, draft.isMacro) }
    if (fixed != null) {
        Text(
            codeText("Did you mean `$fixed`? Key names are case-sensitive. Tap to fix."),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clip(BUTTON_SHAPE).clickable { draft.value = fixed }.padding(vertical = 2.dp),
        )
    }
    KeyStatus(draft.parts(), draft.isMacro)
    if (!draft.isMacro) {
        // Always shown in Key mode, so the fields below never jump; disabled when the value is
        // not a key name.
        val enabled = draft.canTypeAsText
        val context = LocalContext.current
        SwitchRow(
            "Type the word instead of pressing the key",
            checked = enabled && draft.typeAsText,
            onChange = { draft.typeAsText = it },
            enabled = enabled,
            onDisabledTap = { Toast.makeText(context, "Only works when the value is a key name.", Toast.LENGTH_SHORT).show() },
        )
    }
    // Shows the symbol Label style draws for this key, without saving it as a label.
    val symbol = if (draft.isMacro || draft.typeAsText) null else ExtraKeysConfig.keyName(draft.value)?.let { symbols[it] }
    CompactField(
        value = draft.label,
        onValueChange = { draft.label = it },
        placeholder = if (symbol != null) "Label (optional) · shows $symbol" else "Label (optional)",
        modifier = Modifier.fillMaxWidth(),
    )

    if (picking) {
        KeyPickerDialog(
            title = if (draft.isMacro) "Add to macro" else "Pick a key",
            current = if (draft.isMacro) "" else draft.value,
            onPick = { k ->
                if (draft.isMacro) {
                    // Added at the end of the macro, after a space.
                    val v = draft.value.trimEnd()
                    draft.value = if (v.isEmpty()) k else "$v $k"
                } else {
                    draft.value = k
                    draft.typeAsText = false
                }
                picking = false
            },
            onDismiss = { picking = false },
        )
    }
}

/**
 * [value] with each part that is a key name in the wrong case spelled right (`Bksp` → `BKSP`,
 * `Ctrl c` → `CTRL c`), or null if nothing changes.
 */
private fun caseFixed(value: String, isMacro: Boolean): String? {
    if (!isMacro) return ExtraKeysConfig.keyNameIgnoringCase(value)
    val parts = value.split(" ")
    val out = parts.map { ExtraKeysConfig.keyNameIgnoringCase(it) ?: it }
    return if (out != parts) out.joinToString(" ") else null
}

/**
 * What pressing the key does, as one chip per step, for example `Types "\"` then `Key ENTER`.
 * Updates as the user types.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KeyStatus(parts: List<Part>, isMacro: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (parts.isEmpty()) {
                // Keeps the line's height while the field is empty, so the fields below don't jump.
                Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(" ", style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace))
                    Text(
                        "Type to see what it does",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            parts.forEachIndexed { i, part ->
                val colors = MaterialTheme.colorScheme
                // App and Types get a border: their greys are close to the dialog's own grey.
                val (kind, container, border) = when (part.kind) {
                    PartKind.KEY -> Triple("Key", colors.primaryContainer, null)
                    PartKind.MODIFIER -> Triple("Modifier", colors.tertiaryContainer, null)
                    PartKind.ACTION -> Triple("App", Color(0xFF3D3D3D), Color(0xFF5A5A5A))
                    PartKind.TEXT -> Triple("Types", Color.Transparent, Color(0xFF6A6A6A))
                }
                val text = when (part.kind) {
                    PartKind.TEXT -> "\"" + part.text.replace("\n", "⏎").replace("\t", "⇥") + "\""
                    // In a macro a modifier applies to the next part.
                    PartKind.MODIFIER -> if (isMacro && i < parts.lastIndex) part.text + " +" else part.text
                    else -> part.text
                }
                val shape = RoundedCornerShape(4.dp)
                // Chip and its "›" are one item, so a wrapped line still ends with the arrow.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier
                            .background(container, shape)
                            .then(if (border != null) Modifier.border(1.dp, border, shape) else Modifier)
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(kind, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                        Spacer(Modifier.width(4.dp))
                        Text(text, style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace), color = colors.onSurface)
                    }
                    // Order of a macro's parts. A modifier already ends with "+".
                    if (isMacro && i < parts.lastIndex && part.kind != PartKind.MODIFIER) {
                        Text(" ›", style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

/** The named keys as chips in sections, so the whole list fits on one screen. */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun KeyPickerDialog(title: String, current: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    @Suppress("UNCHECKED_CAST")
    val symbols = remember {
        // Upstream has no symbol for SHIFT or SPACE in any style; the picker adds its own.
        ExtraKeysInfo.getCharDisplayMapForStyle("all") as Map<String, String> + mapOf("SHIFT" to "⇧", "SPACE" to "␣")
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ExtraKeysConfig.KEY_GROUPS.forEach { group ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(group.title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            group.keys.forEach { k ->
                                FilterChip(
                                    selected = k == current,
                                    onClick = { onPick(k) },
                                    label = { Text(symbols[k]?.let { "$k  $it" } ?: k) },
                                    colors = pickerChipColors(),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Outlined single-line text field with less internal padding than [OutlinedTextField]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CompactField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    monospace: Boolean = false,
    /** When set, the keyboard shows Done, and Done calls it. */
    onDone: (() -> Unit)? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    val interaction = remember { MutableInteractionSource() }
    // Monospace looks bigger than the normal font at the same size, so it is 14 sp instead of 16.
    // The line height stays 24 sp, so the field is still 40 dp tall.
    val textStyle = MaterialTheme.typography.bodyLarge.copy(
        color = MaterialTheme.colorScheme.onSurface,
        fontFamily = if (monospace) FontFamily.Monospace else null,
        fontSize = if (monospace) 14.sp else MaterialTheme.typography.bodyLarge.fontSize,
    )
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.heightIn(min = 40.dp),
        singleLine = true,
        textStyle = textStyle,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        interactionSource = interaction,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            keyboardType = keyboardType,
            imeAction = if (onDone != null) ImeAction.Done else ImeAction.Default,
        ),
        keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
    ) { inner ->
        OutlinedTextFieldDefaults.DecorationBox(
            value = value,
            innerTextField = inner,
            enabled = true,
            singleLine = true,
            visualTransformation = VisualTransformation.None,
            interactionSource = interaction,
            placeholder = {
                Text(
                    placeholder,
                    style = textStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            // 24 dp line + 2 × 8 dp: 40 dp, the height of the Pick button.
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        )
    }
}
