package com.newtermux.modern

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.newtermux.look.LookColors
import kotlin.math.cos
import kotlin.math.sin

fun c(argb: Int) = Color(argb)

/**
 * Keeps a list pinned to its end while the user is at the bottom: follows new content and size
 * changes (the soft keyboard opening shrinks the list). Scrolling up releases it.
 */
@Composable
fun StickToBottom(listState: LazyListState, stickState: MutableState<Boolean>, vararg keys: Any?) {
    // Pinned = follow the newest item. Kept outside the screen (ListMemories), so a chat that was
    // at the bottom comes back at the bottom and one that was scrolled up keeps its place.
    var stick by stickState
    LaunchedEffect(listState) {
        // Only a real scroll (in progress -> stopped) decides; the first "not scrolling" value
        // arrives while a freshly built list still sits at the top and must not unpin it.
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .drop(1)
            .collect { scrolling -> if (!scrolling) stick = !listState.canScrollForward }
    }
    LaunchedEffect(*keys) { if (stick) scrollToEnd(listState) }
    LaunchedEffect(listState) {
        // Follows the first layout (items appear), later item count changes and the keyboard.
        snapshotFlow { listState.layoutInfo.viewportSize.height to listState.layoutInfo.totalItemsCount }
            .distinctUntilChanged()
            .collect { if (stick) scrollToEnd(listState) }
    }
}

/**
 * Two-finger pinch reports zoom steps; one-finger touches pass through untouched, so lists still
 * scroll. Events are looked at before the children see them and are consumed only while pinching.
 */
fun Modifier.pinchZoom(onZoom: (Float) -> Unit, onEnd: () -> Unit): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        var zoomed = false
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.changes.count { it.pressed } >= 2) {
                val z = event.calculateZoom()
                if (z != 1f) {
                    onZoom(z)
                    zoomed = true
                }
                event.changes.forEach { it.consume() }
            }
            if (event.changes.none { it.pressed }) break
        }
        if (zoomed) onEnd()
    }
}

/** Scales all sp text inside by [scale] (layout sizes in dp stay the same). */
@Composable
fun TextScale(scale: Float, content: @Composable () -> Unit) {
    val d = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(d.density, d.fontScale * scale)) { content() }
}

/** Scroll position and "pinned to the bottom" flag of one chat / shell session, kept while away. */
class ListMemory {
    val state = LazyListState()
    val stick = mutableStateOf(true)
}

object ListMemories {
    private val map = HashMap<String, ListMemory>()
    fun get(key: String): ListMemory = map.getOrPut(key) { ListMemory() }
}

/** Round "jump to the newest" button shown while the list is scrolled up. */
@Composable
fun BoxScope.JumpToBottom(colors: LookColors, onClick: () -> Unit) {
    Box(
        Modifier.align(Alignment.BottomEnd).padding(end = 14.dp, bottom = 14.dp).size(44.dp)
            .clip(CircleShape).background(c(colors.panel2)).border(1.dp, c(colors.line), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.Filled.KeyboardArrowDown, "Jump to newest", tint = c(colors.fg), modifier = Modifier.size(26.dp)) }
}

suspend fun scrollToEnd(state: LazyListState) {
    val n = state.layoutInfo.totalItemsCount
    if (n > 0) {
        state.scrollToItem(n - 1)
        state.scrollBy(1_000_000f)
    }
}

val Mono = FontFamily.Monospace

/** Eight-armed mark used for Claude chats. */
@Composable
fun ClaudeMark(color: Color, modifier: Modifier = Modifier.size(16.dp)) {
    Canvas(modifier) {
        val r = size.minDimension / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        val w = size.minDimension * 0.14f
        for (i in 0 until 4) {
            val a = Math.PI * i / 4.0
            val dx = (cos(a) * r * 0.92).toFloat()
            val dy = (sin(a) * r * 0.92).toFloat()
            drawLine(color, Offset(center.x - dx, center.y - dy), Offset(center.x + dx, center.y + dy), strokeWidth = w, cap = StrokeCap.Round)
        }
    }
}

@Composable
fun ClaudeAvatar(size: Dp = 28.dp) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(9.dp)).background(Color(LookColors.CLAUDE_ORANGE)),
        contentAlignment = Alignment.Center,
    ) { ClaudeMark(Color.White, Modifier.size(size * 0.56f)) }
}

@Composable
fun Pill(
    text: String,
    colors: LookColors,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    tint: Color? = null,
    onClick: (() -> Unit)? = null,
) {
    val fg = tint ?: c(colors.dim)
    val bg = if (tint != null) tint.copy(alpha = 0.14f) else c(colors.panel2)
    Row(
        modifier.clip(RoundedCornerShape(50)).background(bg)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (icon != null) Icon(icon, null, tint = fg, modifier = Modifier.size(13.dp))
        Text(text, color = fg, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** Two-way switch like "Chat | Terminal". */
@Composable
fun SegToggle(left: String, right: String, rightSelected: Boolean, colors: LookColors, onSelect: (Boolean) -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(10.dp)).background(c(colors.panel2)).padding(3.dp),
    ) {
        listOf(false to left, true to right).forEach { (isRight, label) ->
            val on = isRight == rightSelected
            Box(
                Modifier.clip(RoundedCornerShape(8.dp))
                    .background(if (on) c(colors.bg) else Color.Transparent)
                    .clickable { onSelect(isRight) }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Text(label, color = if (on) c(colors.fg) else c(colors.dim), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun SmallButton(
    text: String,
    colors: LookColors,
    primary: Boolean = false,
    icon: ImageVector? = null,
    bg: Color? = null,
    onClick: () -> Unit,
) {
    val back = bg ?: if (primary) c(colors.accent) else c(colors.panel2)
    val fore = if (bg != null || primary) (if (primary && bg == null) c(colors.onAccent) else Color.White) else c(colors.fg)
    Row(
        Modifier.clip(RoundedCornerShape(10.dp)).background(back).clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (icon != null) Icon(icon, null, tint = fore, modifier = Modifier.size(14.dp))
        Text(text, color = fore, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun IconCircle(icon: ImageVector, bg: Color, fg: Color, size: Dp = 38.dp, onClick: () -> Unit) {
    Box(
        Modifier.size(size).clip(CircleShape).background(bg).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = fg, modifier = Modifier.size(size * 0.5f)) }
}

/** Dropdown with rounded corners and a thin outline (used by all New look menus). */
@Composable
fun NtMenu(expanded: Boolean, onDismiss: () -> Unit, line: Color, content: @Composable ColumnScope.() -> Unit) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, line.copy(alpha = 0.45f)),
        content = content,
    )
}

/** Hairline between two menu options. */
@Composable
fun MenuDivider(line: Color) {
    HorizontalDivider(Modifier.padding(horizontal = 12.dp), thickness = 0.5.dp, color = line.copy(alpha = 0.25f))
}
