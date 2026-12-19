package com.newtermux.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.LinkInteractionListener
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.newtermux.look.LookColors
import com.newtermux.modern.Mono
import com.newtermux.modern.c

/** Small markdown renderer for Claude's replies: headings, lists, quotes, code, tables, inline styles. */
private sealed class MdBlock {
    data class Para(val text: String) : MdBlock()
    data class Heading(val level: Int, val text: String) : MdBlock()
    data class Bullet(val indent: Int, val marker: String, val text: String) : MdBlock()
    data class Quote(val text: String) : MdBlock()
    data class Code(val text: String) : MdBlock()
    data class Table(val rows: List<List<String>>, val header: Boolean) : MdBlock()
    data class Image(val alt: String, val path: String) : MdBlock()
    object Rule : MdBlock()
}

private fun parseBlocks(src: String): List<MdBlock> {
    val out = ArrayList<MdBlock>()
    val lines = src.replace("\r", "").split("\n")
    var i = 0
    val para = StringBuilder()
    fun flush() {
        if (para.isNotBlank()) out.add(MdBlock.Para(para.toString().trim()))
        para.setLength(0)
    }
    while (i < lines.size) {
        val line = lines[i]
        val t = line.trimStart()
        when {
            t.startsWith("```") -> {
                flush()
                val code = StringBuilder()
                i++
                while (i < lines.size && !lines[i].trimStart().startsWith("```")) {
                    if (code.isNotEmpty()) code.append('\n')
                    code.append(lines[i])
                    i++
                }
                out.add(MdBlock.Code(code.toString()))
            }
            t.startsWith("|") && t.count { it == '|' } >= 2 -> {
                flush()
                val rows = ArrayList<List<String>>()
                var header = false
                while (i < lines.size && lines[i].trimStart().startsWith("|")) {
                    val row = lines[i].trim()
                    val isSeparator = row.contains("-") && row.replace("|", "").replace("-", "").replace(":", "").isBlank()
                    if (isSeparator) {
                        if (rows.size == 1) header = true
                    } else {
                        rows.add(row.trim('|').split("|").map { it.trim() })
                    }
                    i++
                }
                if (rows.isNotEmpty()) out.add(MdBlock.Table(rows, header))
                continue
            }
            t.isEmpty() -> flush()
            Regex("^!\\[([^\\]]*)]\\(([^)\\s]+)\\)$").matches(t) -> {
                flush()
                val m = Regex("^!\\[([^\\]]*)]\\(([^)\\s]+)\\)$").find(t)!!
                out.add(MdBlock.Image(m.groupValues[1], m.groupValues[2]))
            }
            t.startsWith("#") -> {
                flush()
                val level = t.takeWhile { it == '#' }.length.coerceAtMost(6)
                out.add(MdBlock.Heading(level, t.drop(level).trim()))
            }
            t == "---" || t == "***" || t == "___" -> {
                flush()
                out.add(MdBlock.Rule)
            }
            t.startsWith("> ") || t == ">" -> {
                flush()
                out.add(MdBlock.Quote(t.removePrefix(">").trim()))
            }
            Regex("^([-*+]|\\d+[.)])\\s+.*").matches(t) -> {
                flush()
                val indent = (line.length - t.length) / 2
                val m = Regex("^([-*+]|\\d+[.)])\\s+(.*)").find(t)!!
                val marker = m.groupValues[1].let { if (it in listOf("-", "*", "+")) "•" else it }
                out.add(MdBlock.Bullet(indent, marker, m.groupValues[2]))
            }
            else -> {
                if (para.isNotEmpty()) para.append('\n')
                para.append(t)
            }
        }
        i++
    }
    flush()
    return out
}

private fun formatTable(src: String): String {
    val rows = src.lines().map { r -> r.trim().trim('|').split("|").map { it.trim() } }
    val cols = rows.maxOfOrNull { it.size } ?: 0
    val widths = IntArray(cols)
    rows.forEach { r -> r.forEachIndexed { i, cell -> widths[i] = maxOf(widths[i], cell.length) } }
    return rows.joinToString("\n") { r ->
        (0 until cols).joinToString("  ") { i -> (r.getOrNull(i) ?: "").padEnd(widths[i]) }.trimEnd()
    }
}

/** End (exclusive) of a bare web address starting at [start], without trailing punctuation; -1 if none starts there. */
internal fun bareUrlEnd(text: String, start: Int): Int {
    if (!text.startsWith("http://", start) && !text.startsWith("https://", start)) return -1
    if (start > 0 && (text[start - 1].isLetterOrDigit() || text[start - 1] == '/')) return -1
    var end = start
    while (end < text.length && !text[end].isWhitespace() && text[end] !in "<>\"'`") end++
    while (end > start) {
        val last = text[end - 1]
        val open = when (last) { ')' -> '('; ']' -> '['; else -> null }
        val unbalanced = open != null && text.substring(start, end).count { it == open } < text.substring(start, end).count { it == last }
        if (last in ".,;:!?*_~" || unbalanced) end-- else break
    }
    return if (text.indexOf("://", start) + 3 < end) end else -1
}

private fun AnnotatedString.Builder.appendLink(label: String, url: String, colors: LookColors, onLink: LinkInteractionListener?) {
    val style = TextLinkStyles(SpanStyle(color = c(colors.accent), textDecoration = TextDecoration.Underline))
    withLink(LinkAnnotation.Url(url, style, onLink)) { append(label) }
}

/** Opens a tapped link in the browser (or the app for its scheme); shows a short note when nothing can open it. */
internal fun openChatLink(ctx: android.content.Context, url: String) {
    val target = if (url.startsWith("www.")) "https://$url" else url
    val view = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(target))
        .addCategory(android.content.Intent.CATEGORY_BROWSABLE)
        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { ctx.startActivity(view) }.onFailure {
        android.widget.Toast.makeText(ctx, "Can't open this link", android.widget.Toast.LENGTH_SHORT).show()
    }
}

/** Inline markdown: `code`, **bold**, *italic* / _italic_, ~~strike~~, [text](url), <url> and bare web addresses (tappable). */
fun inlineMarkdown(text: String, colors: LookColors, onLink: LinkInteractionListener? = null): AnnotatedString = buildAnnotatedString {
    var i = 0
    val n = text.length
    while (i < n) {
        val ch = text[i]
        when {
            ch == 'h' && bareUrlEnd(text, i) > i -> {
                val end = bareUrlEnd(text, i)
                val url = text.substring(i, end)
                appendLink(url, url, colors, onLink)
                i = end
                continue
            }
            ch == '<' && bareUrlEnd(text, i + 1) > i + 1 && text.getOrNull(bareUrlEnd(text, i + 1)) == '>' -> {
                val end = bareUrlEnd(text, i + 1)
                val url = text.substring(i + 1, end)
                appendLink(url, url, colors, onLink)
                i = end + 1
                continue
            }
            ch == '`' -> {
                val end = text.indexOf('`', i + 1)
                if (end > i) {
                    pushStyle(SpanStyle(fontFamily = Mono, background = c(colors.panel2), fontSize = 13.sp))
                    append(text.substring(i + 1, end))
                    pop()
                    i = end + 1
                    continue
                }
            }
            text.startsWith("**", i) || text.startsWith("__", i) -> {
                val mark = text.substring(i, i + 2)
                val end = text.indexOf(mark, i + 2)
                if (end > i + 2) {
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                    append(inlineMarkdown(text.substring(i + 2, end), colors, onLink))
                    pop()
                    i = end + 2
                    continue
                }
            }
            text.startsWith("~~", i) -> {
                val end = text.indexOf("~~", i + 2)
                if (end > i + 2) {
                    pushStyle(SpanStyle(textDecoration = TextDecoration.LineThrough))
                    append(text.substring(i + 2, end))
                    pop()
                    i = end + 2
                    continue
                }
            }
            (ch == '*' || ch == '_') && i + 1 < n && text[i + 1] != ' ' && (i == 0 || !text[i - 1].isLetterOrDigit()) -> {
                val end = text.indexOf(ch, i + 1)
                if (end > i + 1 && (end + 1 >= n || !text[end + 1].isLetterOrDigit())) {
                    pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                    append(text.substring(i + 1, end))
                    pop()
                    i = end + 1
                    continue
                }
            }
            ch == '[' -> {
                val close = text.indexOf("](", i)
                val endUrl = if (close > i) text.indexOf(')', close) else -1
                if (close > i && endUrl > close) {
                    val url = text.substring(close + 2, endUrl).trim()
                    val label = text.substring(i + 1, close)
                    if (url.isNotEmpty()) appendLink(label, url, colors, onLink) else append(label)
                    i = endUrl + 1
                    continue
                }
            }
        }
        append(ch)
        i++
    }
}

/**
 * Table that fits the available width: columns start at a width from their longest cell and,
 * when the table is too wide, shrink (long cells wrap) but not below MIN_COL_DP. Only a table
 * whose columns still don't fit at that size scrolls sideways.
 */
@Composable
private fun TableView(t: MdBlock.Table, colors: LookColors, onLink: LinkInteractionListener?) {
    val cols = t.rows.maxOf { it.size }
    val natural = (0 until cols).map { ci ->
        val len = t.rows.maxOf { r -> r.getOrNull(ci)?.replace("**", "")?.replace("`", "")?.length ?: 0 }
        (len.coerceIn(4, 30) * 8 + 20).toFloat()
    }
    val line = c(colors.line)
    BoxWithConstraints {
        // room for the cells: the width minus the 1dp lines between columns (and 1dp slack for rounding)
        val room = if (constraints.hasBoundedWidth) maxWidth.value - (cols - 1) - 1f else Float.MAX_VALUE
        val widths = fitColumns(natural, room)
        val scroll = widths.sum() > room + 0.5f
        Box(
            Modifier.clip(RoundedCornerShape(9.dp)).border(1.dp, line, RoundedCornerShape(9.dp))
                .then(if (scroll) Modifier.horizontalScroll(rememberScrollState()) else Modifier),
        ) {
            Column {
                t.rows.forEachIndexed { ri, row ->
                    val isHead = t.header && ri == 0
                    Row(
                        Modifier.height(IntrinsicSize.Min)
                            .background(if (isHead) c(colors.panel2) else if (ri % 2 == 0) c(colors.panel) else Color.Transparent),
                    ) {
                        for (ci in 0 until cols) {
                            Text(
                                inlineMarkdown(row.getOrNull(ci).orEmpty(), colors, onLink),
                                color = c(colors.fg), fontSize = 13.5.sp, lineHeight = 19.sp,
                                fontWeight = if (isHead) FontWeight.Bold else null,
                                modifier = Modifier.width(widths[ci].dp).fillMaxHeight().padding(horizontal = 8.dp, vertical = 6.dp),
                            )
                            if (ci < cols - 1) Box(Modifier.width(1.dp).fillMaxHeight().background(line))
                        }
                    }
                    if (ri < t.rows.size - 1) Box(Modifier.width((widths.sum() + cols - 1).dp).height(1.dp).background(line))
                }
            }
        }
    }
}

private const val MIN_COL_DP = 64f

/** Shrinks columns to [room]: each keeps min(own width, MIN_COL_DP) and shares the rest by how much wider it wanted to be. */
internal fun fitColumns(natural: List<Float>, room: Float): List<Float> {
    if (natural.sum() <= room) return natural
    val mins = natural.map { minOf(it, MIN_COL_DP) }
    val extra = room - mins.sum()
    if (extra <= 0f) return mins
    val flex = natural.indices.map { natural[it] - mins[it] }
    val flexSum = flex.sum()
    if (flexSum <= 0f) return mins
    return natural.indices.map { mins[it] + extra * flex[it] / flexSum }
}

@Composable
fun MarkdownText(text: String, colors: LookColors, modifier: Modifier = Modifier) {
    val blocks = remember(text) { parseBlocks(text) }
    // Every picture of this reply, so the viewer can swipe between them.
    val pictures = remember(blocks) { blocks.filterIsInstance<MdBlock.Image>().map { it.path } }
    val fg = c(colors.fg)
    val ctx = LocalContext.current
    val onLink = remember(ctx) { LinkInteractionListener { link -> (link as? LinkAnnotation.Url)?.let { openChatLink(ctx, it.url) } } }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        blocks.forEach { b ->
            when (b) {
                is MdBlock.Para -> Text(inlineMarkdown(b.text, colors, onLink), color = fg, fontSize = 14.5.sp, lineHeight = 21.sp)
                is MdBlock.Heading -> Text(
                    inlineMarkdown(b.text, colors, onLink), color = fg, fontWeight = FontWeight.Bold,
                    fontSize = when (b.level) { 1 -> 18.sp; 2 -> 16.5.sp; else -> 15.sp },
                )
                is MdBlock.Bullet -> Row(Modifier.padding(start = (b.indent * 14).dp)) {
                    Text(b.marker, color = c(colors.dim), fontSize = 14.5.sp, modifier = Modifier.width(if (b.marker == "•") 14.dp else 22.dp))
                    Text(inlineMarkdown(b.text, colors, onLink), color = fg, fontSize = 14.5.sp, lineHeight = 21.sp)
                }
                is MdBlock.Quote -> Row(Modifier.height(IntrinsicSize.Min)) {
                    Box(Modifier.width(3.dp).fillMaxHeight().background(c(colors.line)))
                    Text(inlineMarkdown(b.text, colors, onLink), color = c(colors.dim), fontSize = 14.5.sp, modifier = Modifier.padding(start = 8.dp))
                }
                is MdBlock.Code -> Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp)).background(c(colors.panel2))
                        .horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 8.dp),
                ) { Text(b.text, color = fg, fontFamily = Mono, fontSize = 12.5.sp, lineHeight = 18.sp, softWrap = false) }
                MdBlock.Rule -> Box(Modifier.fillMaxWidth().padding(vertical = 4.dp).background(c(colors.line)).padding(top = 1.dp))
                is MdBlock.Image -> ChatImageFromPath(b.path, b.alt, colors, pictures)
                is MdBlock.Table -> TableView(b, colors, onLink)
            }
        }
    }
}

