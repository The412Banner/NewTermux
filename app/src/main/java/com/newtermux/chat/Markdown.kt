package com.newtermux.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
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
                val table = StringBuilder()
                while (i < lines.size && lines[i].trimStart().startsWith("|")) {
                    val row = lines[i].trim()
                    if (!row.replace("|", "").replace("-", "").replace(":", "").isBlank() || !row.contains("-")) {
                        if (table.isNotEmpty()) table.append('\n')
                        table.append(row)
                    }
                    i++
                }
                out.add(MdBlock.Code(formatTable(table.toString())))
                continue
            }
            t.isEmpty() -> flush()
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

/** Inline markdown: `code`, **bold**, *italic* / _italic_, ~~strike~~, [text](url). */
fun inlineMarkdown(text: String, colors: LookColors): AnnotatedString = buildAnnotatedString {
    var i = 0
    val n = text.length
    while (i < n) {
        val ch = text[i]
        when {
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
                    append(inlineMarkdown(text.substring(i + 2, end), colors))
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
                    pushStyle(SpanStyle(color = c(colors.accent), textDecoration = TextDecoration.Underline))
                    append(text.substring(i + 1, close))
                    pop()
                    i = endUrl + 1
                    continue
                }
            }
        }
        append(ch)
        i++
    }
}

@Composable
fun MarkdownText(text: String, colors: LookColors, modifier: Modifier = Modifier) {
    val blocks = remember(text) { parseBlocks(text) }
    val fg = c(colors.fg)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        blocks.forEach { b ->
            when (b) {
                is MdBlock.Para -> Text(inlineMarkdown(b.text, colors), color = fg, fontSize = 14.5.sp, lineHeight = 21.sp)
                is MdBlock.Heading -> Text(
                    inlineMarkdown(b.text, colors), color = fg, fontWeight = FontWeight.Bold,
                    fontSize = when (b.level) { 1 -> 18.sp; 2 -> 16.5.sp; else -> 15.sp },
                )
                is MdBlock.Bullet -> Row(Modifier.padding(start = (b.indent * 14).dp)) {
                    Text(b.marker, color = c(colors.dim), fontSize = 14.5.sp, modifier = Modifier.width(if (b.marker == "•") 14.dp else 22.dp))
                    Text(inlineMarkdown(b.text, colors), color = fg, fontSize = 14.5.sp, lineHeight = 21.sp)
                }
                is MdBlock.Quote -> Row(Modifier.height(IntrinsicSize.Min)) {
                    Box(Modifier.width(3.dp).fillMaxHeight().background(c(colors.line)))
                    Text(inlineMarkdown(b.text, colors), color = c(colors.dim), fontSize = 14.5.sp, modifier = Modifier.padding(start = 8.dp))
                }
                is MdBlock.Code -> Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp)).background(c(colors.panel2))
                        .horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 8.dp),
                ) { Text(b.text, color = fg, fontFamily = Mono, fontSize = 12.5.sp, lineHeight = 18.sp, softWrap = false) }
                MdBlock.Rule -> Box(Modifier.fillMaxWidth().padding(vertical = 4.dp).background(c(colors.line)).padding(top = 1.dp))
            }
        }
    }
}

