package com.newtermux.chat

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [30])
class ChatLogTest {
    @get:Rule val folder = TemporaryFolder()

    private fun read(f: File): List<JSONObject> = ArrayList<JSONObject>().also { l ->
        ChatLog.lines(f) { b, n -> l.add(JSONObject(String(b, 0, n, Charsets.UTF_8))) }
    }

    @Test
    fun slimKeepsMessagesAndMovesPicturesToFiles() {
        val pics = File(folder.root, "pics")
        val log = ChatLog(pics)
        val src = folder.newFile("out.jsonl")
        val long = "x".repeat(50_000)
        src.writeText(
            listOf(
                """{"type":"nt_start","gen":1}""",
                """{"type":"stream_event","event":{"type":"content_block_delta"}}""",
                """{"type":"system","subtype":"task_progress","x":1}""",
                """{"type":"control_response","response":{"subtype":"success","request_id":"nt-get_context_usage-1","response":{"maxTokens":1}}}""",
                """{"type":"user","message":{"role":"user","content":"Größe ☃"},"parent_tool_use_id":null}""",
                """{"type":"assistant","message":{"id":"m1","role":"assistant","content":[{"type":"thinking","thinking":"$long"},{"type":"text","text":"$long"}]},"parent_tool_use_id":null}""",
                """{"type":"assistant","message":{"id":"m2","content":[{"type":"tool_use","id":"t1","name":"Read","input":{"file_path":"/a.png"}}]},"parent_tool_use_id":null}""",
                """{"type":"user","message":{"content":[{"type":"tool_result","tool_use_id":"t1","content":[{"type":"image","source":{"type":"base64","data":"aGVsbG8="}},{"type":"text","text":"$long"}]}]},"parent_tool_use_id":null,"tool_use_result":"$long"}""",
                """{"type":"user","message":{"content":"inside"},"parent_tool_use_id":"t9"}""",
                """{"type":"control_response","response":{"subtype":"success","request_id":"nt-get_context_usage-2","response":{"maxTokens":2}}}""",
            ).joinToString("\n") + "\n",
        )
        val dst = File(folder.root, "slim")
        log.slim(src, dst)
        val out = read(dst)
        assertEquals(listOf("nt_start", "user", "assistant", "assistant", "user", "control_response"), out.map { it.getString("type") })
        assertEquals("Größe ☃", out[1].getJSONObject("message").getString("content"))
        // Claude's own words are never cut.
        assertEquals(long, out[2].getJSONObject("message").getJSONArray("content").getJSONObject(0).getString("text"))
        val result = out[4].getJSONObject("message").getJSONArray("content").getJSONObject(0).getJSONArray("content")
        assertEquals("hello", File(pics, result.getJSONObject(0).getString("file")).readText())
        assertTrue(result.getJSONObject(1).getString("text").length < 9000)
        assertFalse(out[4].has("tool_use_result"))
        assertEquals("nt-get_context_usage-2", out[5].getJSONObject("response").getString("request_id"))
        // A second time changes nothing.
        val again = File(folder.root, "again")
        log.slim(dst, again)
        assertEquals(dst.readText(), again.readText())
    }

    @Test
    fun linesJoinPartsAndSkipEmptyOnes() {
        val line = ChatLog.Line()
        val got = ArrayList<String>()
        for (part in listOf("a", "b\n\nc", "d\ne")) {
            val b = part.toByteArray()
            line.feed(b, b.size) { buf, n -> got.add(String(buf, 0, n)) }
        }
        assertEquals(listOf("ab", "cd"), got)
    }
}
