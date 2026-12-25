package com.newtermux.chat

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest

/**
 * What a chat keeps of the events in out.jsonl. Claude's log repeats itself (word-by-word events, every tool result
 * twice, pictures as text), so a long chat is hundreds of MB while its messages are a few. Events are made light
 * before the chat sees them: pictures go to files in [pics], what the screen never shows is left out.
 */
class ChatLog(
    private val pics: File,
    private val decode: (String) -> ByteArray = { android.util.Base64.decode(it, android.util.Base64.DEFAULT) },
) {

    /** The event as the chat needs it, or null when nothing in it is shown or used. Changes [o]. */
    fun light(o: JSONObject): JSONObject? {
        when (o.optString("type")) {
            "user" -> {
                // Text and results inside a sub-agent are never shown.
                if (parent(o) != null) return null
                o.remove("tool_use_result")
                val content = o.optJSONObject("message")?.optJSONArray("content") ?: return o
                for (i in 0 until content.length()) {
                    val b = content.optJSONObject(i) ?: continue
                    when (b.optString("type")) {
                        "tool_result" -> when (val c = b.opt("content")) {
                            is String -> b.put("content", cut(c, RESULT))
                            is JSONArray -> lightResult(c)
                        }
                        // The chat only counts pictures the user sent.
                        "image" -> b.remove("source")
                    }
                }
            }
            "assistant" -> {
                val msg = o.optJSONObject("message") ?: return null
                val content = msg.optJSONArray("content") ?: return null
                val inner = parent(o) != null
                val kept = JSONArray()
                for (i in 0 until content.length()) {
                    val b = content.optJSONObject(i) ?: continue
                    when (b.optString("type")) {
                        "text" -> if (!inner) kept.put(b)
                        // Of a sub-agent's calls only the number is shown.
                        "tool_use" -> kept.put(if (inner) JSONObject().put("type", "tool_use").put("id", b.optString("id")) else b)
                    }
                }
                if (kept.length() == 0) return null
                msg.put("content", kept)
            }
            "system" -> if (o.optString("subtype") !in SYSTEM) return null
            "result" -> if (!o.optBoolean("is_error") && o.optString("subtype") == "success") o.remove("result")
            "stream_event", "control_response", "control_request", "rate_limit_event", "nt_start", "nt_exit" -> {}
            else -> return null
        }
        return o
    }

    private fun lightResult(c: JSONArray) {
        for (i in 0 until c.length()) {
            val b = c.optJSONObject(i) ?: continue
            when (b.optString("type")) {
                "text" -> b.put("text", cut(b.optString("text"), RESULT))
                "image" -> {
                    val data = b.optJSONObject("source")?.optString("data").orEmpty()
                    if (data.isEmpty()) continue
                    b.remove("source")
                    save(data)?.let { b.put("file", it) }
                }
            }
        }
    }

    /** Writes a picture (base64) to its own file, once, and returns the file's name. */
    fun save(data: String): String? = runCatching {
        val bytes = decode(data)
        val name = MessageDigest.getInstance("SHA-256").digest(bytes).take(12).joinToString("") { "%02x".format(it) } + ".img"
        val file = File(pics, name)
        if (file.length() != bytes.size.toLong()) {
            pics.mkdirs()
            val tmp = File(pics, "$name.tmp")
            tmp.writeBytes(bytes)
            if (!tmp.renameTo(file)) return null
        }
        name
    }.getOrNull()

    /**
     * Writes a light copy of [src] to [dst]; the chat looks the same loaded from either. Only for a chat whose Claude
     * is not running. The caller swaps the files.
     */
    fun slim(src: File, dst: File) {
        // Answers that replace each other: only the last one of each kind counts.
        val last = LinkedHashMap<String, ByteArray>()
        FileOutputStream(dst).use { raw ->
            val out = BufferedOutputStream(raw, 256 * 1024)
            fun write(line: ByteArray) { out.write(line); out.write('\n'.code) }
            lines(src) { buf, n ->
                if (skip(buf, n)) return@lines
                val text = String(buf, 0, n, Charsets.UTF_8)
                val o = runCatching { JSONObject(text) }.getOrNull()?.let { light(it) } ?: return@lines
                val kind = latest(o)
                if (kind != null) {
                    last.remove(kind)
                    last[kind] = o.toString().toByteArray()
                    return@lines
                }
                write(bare(o).toString().toByteArray())
            }
            last.values.forEach { write(it) }
            out.flush()
            raw.fd.sync()
        }
    }

    /** Only the parts of a finished event that the chat reads. */
    private fun bare(o: JSONObject): JSONObject {
        val type = o.optString("type")
        if (type == "assistant" || type == "user") {
            val msg = o.optJSONObject("message") ?: return o
            if (type == "assistant") msg.optJSONArray("content")?.let { c ->
                for (i in 0 until c.length()) c.optJSONObject(i)?.takeIf { it.has("input") }?.let { shorten(it.opt("input")) }
            }
            return only(o, "type", "parent_tool_use_id").put("message", only(msg, "id", "role", "content"))
        }
        if (type == "control_request") o.optJSONObject("request")?.let { shorten(it.opt("input")) }
        if (type == "result") return only(o, "type", "subtype", "is_error", "result", "total_cost_usd")
        if (type == "system") when (o.optString("subtype")) {
            "init" -> return only(o, "type", "subtype", "apiKeySource", "session_id", "model", "permissionMode")
            "status" -> return only(o, "type", "subtype", "permissionMode")
            "compact_boundary" -> return only(o, "type", "subtype")
        }
        return o
    }

    private fun only(o: JSONObject, vararg keys: String) = JSONObject().also { n -> keys.forEach { k -> o.opt(k)?.let { n.put(k, it) } } }

    private fun latest(o: JSONObject): String? = when (o.optString("type")) {
        "rate_limit_event" -> "rate"
        "control_response" -> o.optJSONObject("response")?.optString("request_id").orEmpty().removePrefix("nt-").substringBeforeLast('-')
            .takeIf { it == "initialize" || it == "get_settings" || it == "get_context_usage" }
        else -> null
    }

    companion object {
        /** The screen shows at most 6000 characters of a result. */
        const val RESULT = 8000
        const val INPUT = 20000
        private const val CUT = "\n… shortened"
        private val SYSTEM = setOf("init", "thinking_tokens", "status", "peer_message_hold", "compact_boundary")
        private val SKIP = listOf(
            "stream_event\"", "tool_progress\"", "keep_alive\"", "command_lifecycle\"",
            "system\",\"subtype\":\"thinking_tokens\"", "system\",\"subtype\":\"task_", "system\",\"subtype\":\"hook_",
        ).map { "{\"type\":\"$it".toByteArray() }

        /** True for a line of the history that needs no reading at all, told from its first bytes. */
        fun skip(line: ByteArray, n: Int): Boolean = SKIP.any { p ->
            if (n < p.size) return@any false
            for (i in p.indices) if (line[i] != p[i]) return@any false
            true
        }

        fun cut(s: String, max: Int): String = if (s.length <= max + CUT.length) s else s.substring(0, max) + CUT

        /** Cuts long texts anywhere inside a tool call. */
        fun shorten(v: Any?) {
            when (v) {
                is JSONObject -> v.keys().asSequence().toList().forEach { k ->
                    val x = v.opt(k)
                    if (x is String) { if (x.length > INPUT) v.put(k, cut(x, INPUT)) } else shorten(x)
                }
                is JSONArray -> for (i in 0 until v.length()) {
                    val x = v.opt(i)
                    if (x is String) { if (x.length > INPUT) v.put(i, cut(x, INPUT)) } else shorten(x)
                }
            }
        }

        private fun parent(o: JSONObject): String? = o.optString("parent_tool_use_id").takeIf { it.isNotEmpty() && it != "null" }

        /** Calls [each] with the bytes of every line that is not empty. */
        fun lines(file: File, each: (ByteArray, Int) -> Unit) {
            val line = Line()
            val buf = ByteArray(256 * 1024)
            FileInputStream(file).use { s ->
                while (true) {
                    val n = s.read(buf)
                    if (n <= 0) break
                    line.feed(buf, n, each)
                }
            }
        }
    }

    /** Collects bytes into lines. */
    class Line : ByteArrayOutputStream(64 * 1024) {
        fun feed(from: ByteArray, n: Int, each: (ByteArray, Int) -> Unit) {
            var start = 0
            for (i in 0 until n) if (from[i] == '\n'.code.toByte()) {
                write(from, start, i - start)
                val len = count
                reset()
                start = i + 1
                if (len > 0) each(buf, len)
            }
            if (start < n) write(from, start, n - start)
        }

        /** Gives back the room a very long line took. */
        fun shrink() { if (count == 0 && buf.size > 1024 * 1024) buf = ByteArray(64 * 1024) }
    }
}
