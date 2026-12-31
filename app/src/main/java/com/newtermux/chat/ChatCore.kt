package com.newtermux.chat

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.newtermux.look.LookSettings
import com.termux.shared.logger.Logger
import com.termux.shared.shell.command.environment.ShellEnvironmentUtils
import com.termux.shared.termux.TermuxConstants
import com.termux.shared.termux.shell.command.environment.TermuxShellEnvironment
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.Semaphore

/** Only one chat reads its history at a time. */
private val loading = Semaphore(1, true)

/** Logs bigger than this are swapped for a light copy when the chat is opened (bytes). */
private const val SLIM_FROM = 8L * 1024 * 1024

private const val LOG_TAG = "NT_CHAT"

// ---------------------------------------------------------------------------------- items

sealed class ChatItem {
    abstract val key: String
}

class UserItem(
    override val key: String,
    val text: String,
    val imageCount: Int = 0,
    /** Small previews of attached images (only for messages sent in this app run). */
    val thumbs: List<android.graphics.Bitmap> = emptyList(),
    /** Files with the attached images themselves, for the full-screen viewer; same run only. */
    val fullImages: List<String> = emptyList(),
    /** Attached videos (same run only); their still frames are in the image count. */
    val videos: List<ChatVideo> = emptyList(),
) : ChatItem() {
    var pending by mutableStateOf(true)
    /** Typed while offline; waits in the chat until a network is back. */
    var queued by mutableStateOf(false)
}

/** An image attached to a chat message: JPEG/PNG bytes as base64 plus a small preview. */
class ChatImage(val base64: String, val mediaType: String, val thumb: android.graphics.Bitmap)

/**
 * A video attached to a chat message: copied to Download/NewTermux/Videos ([path], what Claude is told to open, and
 * [uri], what the player opens), a preview and a few still frames sent along as images so Claude sees it at once.
 */
class ChatVideo(
    val path: String,
    val uri: android.net.Uri,
    val thumb: android.graphics.Bitmap,
    val frames: List<ChatImage>,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val bytes: Long,
) {
    /** The line added to the message so Claude knows where the video is. */
    fun line(): String {
        val sec = durationMs / 1000
        val len = if (sec >= 3600) "%d:%02d:%02d".format(sec / 3600, sec / 60 % 60, sec % 60) else "%d:%02d".format(sec / 60, sec % 60)
        val mb = bytes / (1024.0 * 1024.0)
        return "[Video: $path · $len · ${width}x$height · ${"%.1f".format(mb)} MB · ${frames.size} still frames attached]"
    }

    fun lengthText(): String { val sec = durationMs / 1000; return "%d:%02d".format(sec / 60, sec % 60) }
}

/**
 * The account's usage limits as Claude reports them: a `rate_limit_event` arrives with replies (weekly window, and
 * any other window Claude names). Shared by every chat; the newest report wins (old chats replay older ones).
 */
object ChatUsage {
    class Window(val name: String, val used: Float, val resetsAt: Long, val status: String)
    class Info(
        val windows: List<Window>,
        val status: String,
        val overageEnabled: Boolean,
        val usingOverage: Boolean,
        val overageOffReason: String,
        /** When Claude wrote the report (ISO time), "" when not given. */
        val at: String,
    )

    var info by mutableStateOf<Info?>(null)
        private set

    @Synchronized
    fun update(o: JSONObject) {
        val r = o.optJSONObject("rate_limit_info") ?: return
        val at = o.optString("written_at")
        val cur = info
        if (cur != null && at.isNotEmpty() && cur.at.isNotEmpty() && at < cur.at) return
        val wins = ArrayList<Window>()
        r.optJSONObject("unifiedWindows")?.let { u ->
            u.keys().forEach { k ->
                u.optJSONObject(k)?.let { w -> wins += Window(k, w.optDouble("utilization", 0.0).toFloat(), w.optLong("resetsAt", 0L), w.optString("status")) }
            }
        }
        if (wins.isEmpty() && r.has("utilization")) {
            wins += Window(r.optString("rateLimitType", "limit"), r.optDouble("utilization", 0.0).toFloat(), r.optLong("resetsAt", 0L), r.optString("status"))
        }
        if (wins.isEmpty()) return
        val order = listOf("five_hour", "seven_day")
        info = Info(
            wins.sortedBy { order.indexOf(it.name).let { i -> if (i < 0) 99 else i } },
            r.optString("status"), r.optBoolean("overageEnabled"), r.optBoolean("isUsingOverage"),
            r.optString("overageDisabledReason"), at,
        )
    }

    fun label(name: String): String = when (name) {
        "seven_day" -> "Week"
        "five_hour" -> "5 h"
        "seven_day_opus" -> "Week (Opus)"
        "seven_day_sonnet" -> "Week (Sonnet)"
        else -> name.replace('_', ' ')
    }
}

object ChatVideos {
    private const val FRAME_EDGE = 1024

    /**
     * Copies the video at [uri] into Download/NewTermux/Videos and takes up to 4 still frames spread over it. Blocks:
     * IO thread only. Null when it cannot be read or copied.
     */
    fun load(ctx: Context, uri: android.net.Uri): ChatVideo? = runCatching {
        val cr = ctx.contentResolver
        val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US).format(java.util.Date())
        val mime = cr.getType(uri)?.takeIf { it.startsWith("video/") } ?: "video/mp4"
        val ext = android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: "mp4"
        val name = "NewTermux-$stamp-${(System.nanoTime() % 1000).toString().padStart(3, '0')}.$ext"
        val (outUri, path) = copyToDownloads(ctx, uri, name, mime) ?: return null
        val mmr = android.media.MediaMetadataRetriever()
        try {
            mmr.setDataSource(ctx, uri)
            val dur = mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            var w = mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            var h = mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rot = mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (rot == 90 || rot == 270) { val t = w; w = h; h = t }
            val count = when { dur >= 8000 -> 4; dur >= 3000 -> 2; else -> 1 }
            val frames = (0 until count).mapNotNull { i ->
                val atUs = if (count == 1) 0L else dur * 1000L * (2 * i + 1) / (2 * count)
                mmr.getFrameAtTime(atUs, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC)?.let { frame(it) }
            }
            val first = frames.firstOrNull()?.thumb ?: mmr.frameAtTime?.let { thumbOf(it) } ?: return null
            val size = runCatching { cr.openAssetFileDescriptor(outUri, "r")?.use { it.length } }.getOrNull() ?: 0L
            ChatVideo(path, outUri, first, frames, dur, w, h, size)
        } finally {
            runCatching { mmr.release() }
        }
    }.getOrNull()

    private fun frame(b: android.graphics.Bitmap): ChatImage {
        val edge = maxOf(b.width, b.height)
        val bmp = if (edge > FRAME_EDGE) {
            val f = FRAME_EDGE.toFloat() / edge
            android.graphics.Bitmap.createScaledBitmap(b, (b.width * f).toInt().coerceAtLeast(1), (b.height * f).toInt().coerceAtLeast(1), true)
        } else b
        val out = java.io.ByteArrayOutputStream()
        bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 80, out)
        return ChatImage(android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP), "image/jpeg", thumbOf(bmp))
    }

    private fun thumbOf(b: android.graphics.Bitmap): android.graphics.Bitmap {
        val tf = 240f / maxOf(b.width, b.height)
        return if (tf < 1f) android.graphics.Bitmap.createScaledBitmap(b, (b.width * tf).toInt().coerceAtLeast(1), (b.height * tf).toInt().coerceAtLeast(1), true) else b
    }

    /** The copy in Download/NewTermux/Videos: its content URI and the path Claude opens (/sdcard/...). */
    private fun copyToDownloads(ctx: Context, src: android.net.Uri, name: String, mime: String): Pair<android.net.Uri, String>? {
        val cr = ctx.contentResolver
        val rel = android.os.Environment.DIRECTORY_DOWNLOADS + "/NewTermux/Videos"
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            val values = android.content.ContentValues().apply {
                put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(android.provider.MediaStore.MediaColumns.MIME_TYPE, mime)
                put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, rel)
            }
            val out = cr.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
            val ok = cr.openInputStream(src)?.use { input -> cr.openOutputStream(out)?.use { input.copyTo(it, 1 shl 16); true } } == true
            if (!ok) { runCatching { cr.delete(out, null, null) }; return null }
            // The name the media store kept (it renames on a clash).
            val kept = cr.query(out, arrayOf(android.provider.MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)
                ?.use { c -> if (c.moveToFirst()) c.getString(0) else null } ?: name
            return out to "/sdcard/$rel/$kept"
        }
        val dir = java.io.File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS), "NewTermux/Videos")
        if (!dir.isDirectory && !dir.mkdirs()) return null
        val f = java.io.File(dir, name)
        cr.openInputStream(src)?.use { input -> f.outputStream().use { input.copyTo(it, 1 shl 16) } } ?: return null
        return android.net.Uri.fromFile(f) to "/sdcard/$rel/$name"
    }
}

object ChatImages {
    private const val MAX_EDGE = 1568

    /** Loads an image from a content URI, scaled down so its long edge is at most 1568 px. */
    fun load(ctx: Context, uri: android.net.Uri): ChatImage? = runCatching {
        val cr = ctx.contentResolver
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, bounds) }
        val longEdge = maxOf(bounds.outWidth, bounds.outHeight)
        if (longEdge <= 0) return null
        var sample = 1
        while (longEdge / (sample * 2) >= MAX_EDGE) sample *= 2
        val opts = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
        var bmp = cr.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, opts) } ?: return null
        val edge = maxOf(bmp.width, bmp.height)
        if (edge > MAX_EDGE) {
            val f = MAX_EDGE.toFloat() / edge
            bmp = android.graphics.Bitmap.createScaledBitmap(bmp, (bmp.width * f).toInt(), (bmp.height * f).toInt(), true)
        }
        val out = java.io.ByteArrayOutputStream()
        bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, out)
        val tf = 240f / maxOf(bmp.width, bmp.height)
        val thumb = if (tf < 1f) android.graphics.Bitmap.createScaledBitmap(bmp, (bmp.width * tf).toInt().coerceAtLeast(1), (bmp.height * tf).toInt().coerceAtLeast(1), true) else bmp
        ChatImage(android.util.Base64.encodeToString(out.toByteArray(), android.util.Base64.NO_WRAP), "image/jpeg", thumb)
    }.getOrNull()

    /** Rebuilds an attached image (with preview) from saved base64, e.g. for a waiting message. */
    fun fromBase64(data: String, mediaType: String): ChatImage? = runCatching {
        val bytes = android.util.Base64.decode(data, android.util.Base64.DEFAULT)
        val b = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, b)
        var sample = 1
        while (maxOf(b.outWidth, b.outHeight) / (sample * 2) >= 240) sample *= 2
        val thumb = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size,
            android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        ChatImage(data, mediaType, thumb)
    }.getOrNull()
}

class TextItem(override val key: String, val msgId: String) : ChatItem() {
    var text by mutableStateOf("")
    var final by mutableStateOf(false)
}

class ToolItem(override val key: String, name: String) : ChatItem() {
    var name by mutableStateOf(name)
    var input by mutableStateOf<JSONObject?>(null)
    var result by mutableStateOf<String?>(null)
    var isError by mutableStateOf(false)
    var done by mutableStateOf(false)
    var steps by mutableIntStateOf(0)
    /** Files with the images in the tool result (e.g. a screenshot Claude read), shown as previews. */
    var images by mutableStateOf<List<String>>(emptyList())
    /** Permission question for exactly this call, shown inside the card. */
    var ask by mutableStateOf<AskItem?>(null)
}

class AskItem(
    override val key: String,
    val toolName: String,
    val input: JSONObject,
    val description: String,
    val suggestions: JSONArray?,
    val gen: Int,
) : ChatItem() {
    /** null = waiting; "allow", "always", "deny" or "expired". */
    var answer by mutableStateOf<String?>(null)
}

class QuestionItem(override val key: String, val input: JSONObject, val gen: Int) : ChatItem() {
    var answer by mutableStateOf<String?>(null)
}

class NoteItem(override val key: String, val text: String, val isError: Boolean) : ChatItem()

/** A message from another Claude session that Claude Code held back until the user decides. */
class HeldItem(override val key: String, val holdId: String) : ChatItem() {
    var from by mutableStateOf("another session")
    var text by mutableStateOf("")
    var canDeliver by mutableStateOf(false)
    /** held, deciding, waiting, delivered or dropped. */
    var state by mutableStateOf("held")
    var notified = false
}

/** A model Claude Code offers (from its initialize reply). */
class ModelInfo(val value: String, val display: String, val description: String, val resolved: String, val efforts: List<String>)

/** A slash command Claude Code accepts in chats. */
class CommandInfo(val name: String, val description: String, val hint: String)

/** How full the conversation is (from get_context_usage). */
class ContextInfo(val used: Int, val max: Int, val percent: Int, val parts: List<Pair<String, Int>>, val autoAt: Int)

// ---------------------------------------------------------------------------------- session

/**
 * One Claude chat. Claude Code runs in its data mode (stream-json) through runner.sh, which reads
 * in.jsonl and appends Claude's events to out.jsonl. This class appends input lines and tails
 * out.jsonl, so a chat survives app restarts (and keeps running in the protected tmux server).
 */
class ChatSession(val id: String, val dir: File, private val app: Context) {
    var name by mutableStateOf("Claude")
    var cwd by mutableStateOf("/root")
    var mode by mutableStateOf("default")
    /** Model in use, as Claude reports it (e.g. claude-opus-5-5). */
    var model by mutableStateOf("")
    /** Model picked in the app ("" = Claude's default); passed with --model and set live. */
    var modelChoice by mutableStateOf("")
    /** Effort in use, as Claude reports it. */
    var effort by mutableStateOf("")
    /** Effort picked in the app ("" = Claude's default); passed with --effort and set live. */
    var effortChoice = ""
    var context by mutableStateOf<ContextInfo?>(null)
    /** This chat's picture ("" = the all-chats choice); see com.newtermux.modern.ChatAvatars. */
    var avatar by mutableStateOf("")
    val avatarFile get() = File(dir, "avatar.png")
    var created = System.currentTimeMillis()
    var claudeSessionId: String? = null
        private set

    val items = mutableStateListOf<ChatItem>()
    var busy by mutableStateOf(false)
    var thinking by mutableStateOf(false)
    var running by mutableStateOf(false)
    var loaded by mutableStateOf(false)
    var turnStart by mutableLongStateOf(0L)
    var tokens by mutableIntStateOf(0)
    var preview by mutableStateOf("")
    var lastActivity by mutableLongStateOf(0L)

    private class Queued(val item: UserItem, val images: List<ChatImage>)
    private val queue = ArrayList<Queued>()
    private val queueFile = File(dir, "queue.json")
    @Volatile private var runnerStartedAt = 0L

    private val outFile = File(dir, "out.jsonl")
    private val inFile = File(dir, "in.jsonl")
    private val metaFile = File(dir, "meta.json")
    private val picsDir = File(dir, "pics")
    private val log = ChatLog(picsDir)
    /** Held while Claude is being started and while out.jsonl is swapped for a light copy: never both. */
    private val startLock = Any()
    private val main = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()
    @Volatile private var stopped = false
    private var reader: Thread? = null

    private val answered = HashSet<String>()
    private val liveText = HashMap<String, TextItem>()
    private val toolsById = HashMap<String, ToolItem>()
    private val pendingUsers = ArrayDeque<UserItem>()
    private var currentGen = 0
    /** How this chat's Claude process pays ("apiKeyHelper" = API credits, "none" = the subscription), from its start. */
    private var keySource = ""
    /** The process's cost so far at the last reply (it restarts at 0 with every process). */
    private var lastCost = 0.0
    private var msgTokens = 0
    private var doneTokens = 0
    private var counter = 0
    private val afterLoad = ArrayList<() -> Unit>()
    private var interruptRequested = false

    fun loadMeta() {
        runCatching {
            val o = JSONObject(metaFile.readText())
            name = o.optString("name", name)
            cwd = o.optString("cwd", cwd)
            mode = o.optString("mode", mode)
            modelChoice = o.optString("model", "")
            effortChoice = o.optString("effort", "")
            avatar = o.optString("avatar", "")
            if (effortChoice.isNotEmpty()) effort = effortChoice
            created = o.optLong("created", created)
            claudeSessionId = o.optString("sessionId").ifEmpty { null }
        }
        lastActivity = outFile.lastModified()
    }

    fun saveMeta() {
        val o = JSONObject()
            .put("name", name).put("cwd", cwd).put("mode", mode).put("created", created)
            .put("sessionId", claudeSessionId ?: "")
            .put("model", modelChoice).put("effort", effortChoice).put("avatar", avatar)
        io.execute { runCatching { metaFile.writeText(o.toString()) } }
    }

    // ------------------------------------------------------------------ input

    fun send(text: String, images: List<ChatImage> = emptyList(), videos: List<ChatVideo> = emptyList()) {
        val t = text.trim()
        if (t.isEmpty() && images.isEmpty() && videos.isEmpty()) return
        if (!loaded) {
            // Its history comes first; the message follows as soon as that is in.
            afterLoad.add { send(text, images, videos) }
            startReader()
            return
        }
        val first = items.none { it is UserItem }
        // A video goes to Claude as a line with its path plus its still frames as images.
        val full = (listOf(t) + videos.map { it.line() }).filter { it.isNotEmpty() }.joinToString("\n")
        val sent = images + videos.flatMap { it.frames }
        val names = images.indices.map { "sent-${System.nanoTime()}-$it.img" }
        if (images.isNotEmpty()) io.execute {
            picsDir.mkdirs()
            images.forEachIndexed { i, img ->
                runCatching { File(picsDir, names[i]).writeBytes(android.util.Base64.decode(img.base64, android.util.Base64.DEFAULT)) }
            }
        }
        val item = UserItem("u${System.nanoTime()}", full, sent.size, images.map { it.thumb }, names.map { File(picsDir, it).path }, videos)
        items.add(item)
        if (first && isDefaultName(name)) {
            titleFrom(t)?.let {
                name = it
                saveMeta()
                ChatManager.onChatsChanged?.invoke()
            }
        }
        if (!ChatNet.isOnline()) {
            item.queued = true
            queue.add(Queued(item, sent))
            saveQueue()
            return
        }
        deliver(item, sent)
    }

    private fun isDefaultName(n: String) = n == "Claude" || Regex("Claude \\d+").matches(n)

    /** Short chat name from the first message: first line, plain words, up to ~32 characters. */
    private fun titleFrom(text: String): String? {
        if (text.startsWith("/")) return null
        val line = text.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() } ?: return null
        val plain = line.replace(Regex("[`*_#>\\[\\]()]"), "").replace(Regex("\\s+"), " ").trim()
        if (plain.isEmpty()) return null
        var out = ""
        for (w in plain.split(' ')) {
            val next = if (out.isEmpty()) w else "$out $w"
            if (next.length > 32) break
            out = next
        }
        if (out.isEmpty()) out = plain.take(32)
        return out.replaceFirstChar { it.uppercase() }
    }

    private fun deliver(item: UserItem, images: List<ChatImage>) {
        val t = item.text
        pendingUsers.addLast(item)
        busy = true
        thinking = false
        turnStart = System.currentTimeMillis()
        doneTokens = 0
        msgTokens = 0
        tokens = 0
        lastActivity = turnStart
        val content: Any = if (images.isEmpty()) t else JSONArray().apply {
            images.forEach { img ->
                put(JSONObject().put("type", "image").put("source",
                    JSONObject().put("type", "base64").put("media_type", img.mediaType).put("data", img.base64)))
            }
            if (t.isNotEmpty()) put(JSONObject().put("type", "text").put("text", t))
        }
        val line = JSONObject()
            .put("type", "user")
            .put("message", JSONObject().put("role", "user").put("content", content))
            .put("parent_tool_use_id", JSONObject.NULL)
            .put("session_id", "")
            .toString()
        io.execute {
            // A runner started a moment ago may not have written runner.pid yet; it reads in.jsonl
            // from where it started, so later lines just get appended.
            val starting = System.currentTimeMillis() - runnerStartedAt < 4000
            if (!isRunnerAlive() && !starting) {
                runnerStartedAt = System.currentTimeMillis()
                startRunner(listOf(initializeLine(), peerDeliveryLine(), control("get_settings", JSONObject()), control("get_context_usage", JSONObject()), line))
            } else append(line)
        }
    }

    /** Sends messages that waited for a connection, oldest first. */
    fun flushQueue() {
        if (queue.isEmpty() || !ChatNet.isOnline()) return
        val list = queue.toList()
        queue.clear()
        saveQueue()
        list.forEach {
            it.item.queued = false
            deliver(it.item, it.images)
        }
    }

    fun cancelQueued(item: UserItem) {
        if (queue.removeAll { it.item === item }) {
            items.remove(item)
            saveQueue()
        }
    }

    private fun saveQueue() {
        val arr = JSONArray()
        queue.forEach { q ->
            val imgs = JSONArray()
            q.images.forEach { imgs.put(JSONObject().put("t", it.mediaType).put("d", it.base64)) }
            arr.put(JSONObject().put("text", q.item.text).put("images", imgs))
        }
        val data = arr.toString()
        val empty = queue.isEmpty()
        io.execute { runCatching { if (empty) queueFile.delete() else queueFile.writeText(data) } }
    }

    /** Reads waiting messages saved by an earlier app run (reader thread). */
    private fun readQueueFile(): List<Pair<String, List<ChatImage>>> = runCatching {
        if (!queueFile.exists()) return emptyList()
        val arr = JSONArray(queueFile.readText())
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val imgs = o.optJSONArray("images")
            val list = if (imgs == null) emptyList() else (0 until imgs.length()).mapNotNull { j ->
                imgs.optJSONObject(j)?.let { ChatImages.fromBase64(it.optString("d"), it.optString("t", "image/jpeg")) }
            }
            o.optString("text") to list
        }
    }.getOrDefault(emptyList())

    private fun restoreQueue(saved: List<Pair<String, List<ChatImage>>>) {
        if (saved.isEmpty() || queue.isNotEmpty()) return
        saved.forEach { (text, imgs) ->
            val item = UserItem("q${counter++}", text, imgs.size, imgs.map { it.thumb }).also { it.queued = true }
            items.add(item)
            queue.add(Queued(item, imgs))
        }
        flushQueue()
    }

    fun interrupt() {
        if (!running) {
            busy = false
            return
        }
        interruptRequested = true
        appendAsync(control("interrupt", JSONObject()))
    }

    fun setPermissionMode(m: String) {
        mode = m
        saveMeta()
        if (running) appendAsync(control("set_permission_mode", JSONObject().put("mode", m)))
    }

    /** Switches the model; live when Claude runs, else used at the next start. */
    fun chooseModel(value: String) {
        modelChoice = if (value == "default") "" else value
        saveMeta()
        if (running) {
            appendAsync(control("set_model", JSONObject().put("model", value)))
        } else {
            ChatManager.models.firstOrNull { it.value == value }?.resolved?.takeIf { it.isNotEmpty() }?.let { model = it }
        }
    }

    fun chooseEffort(level: String) {
        effortChoice = level
        effort = level
        saveMeta()
        if (running) appendAsync(control("apply_flag_settings", JSONObject().put("settings", JSONObject().put("effortLevel", level))))
    }

    /** Asks Claude how full the conversation is (answer updates [context]). */
    fun requestContext() {
        if (running) appendAsync(control("get_context_usage", JSONObject()))
    }

    private fun requestSettings() {
        if (running) appendAsync(control("get_settings", JSONObject()))
    }

    fun compact() = send("/compact")

    fun answer(ask: AskItem, choice: String) {
        if (ask.answer != null) return
        val resp = JSONObject()
        if (choice == "deny") {
            resp.put("behavior", "deny").put("message", "The user said no.")
        } else {
            resp.put("behavior", "allow").put("updatedInput", ask.input)
            if (choice == "always" && ask.suggestions != null) resp.put("updatedPermissions", ask.suggestions)
        }
        ask.answer = choice
        answered.add(ask.key)
        appendAsync(controlResponse(ask.key, resp))
    }

    /** Answers an AskUserQuestion: map of question text to the chosen label(s). */
    fun answerQuestion(q: QuestionItem, answers: Map<String, String>) {
        if (q.answer != null) return
        val updated = JSONObject(q.input.toString())
        val a = JSONObject()
        answers.forEach { (k, v) -> a.put(k, v) }
        updated.put("answers", a)
        q.answer = answers.values.joinToString(" · ")
        answered.add(q.key)
        appendAsync(controlResponse(q.key, JSONObject().put("behavior", "allow").put("updatedInput", updated)))
    }

    fun skipQuestion(q: QuestionItem) {
        if (q.answer != null) return
        q.answer = "skipped"
        answered.add(q.key)
        appendAsync(controlResponse(q.key, JSONObject().put("behavior", "deny").put("message", "The user skipped the question.")))
    }

    /** Ends the Claude process (the chat history stays; the next message starts it again with --resume). */
    fun stopClaude() {
        io.execute {
            val pid = runnerPid()
            if (pid > 0) runCatching { android.os.Process.sendSignal(pid, 15) }
            ChatRunner.killTmuxSession(app, this)
        }
    }

    private fun initializeLine(): String = control("initialize", JSONObject().put("hooks", JSONObject.NULL))

    /** Lets the user answer messages held back from other sessions (they show as HeldItem cards). */
    private fun peerDeliveryLine(): String = control("set_peer_delivery", JSONObject().put("shows_held_messages", true))

    fun decideHeld(item: HeldItem, decision: String) {
        if (item.state != "held") return
        item.state = "deciding"
        appendAsync(control("decide_held_peer_message", JSONObject().put("hold_id", item.holdId).put("decision", decision)))
    }

    private fun control(subtype: String, extra: JSONObject): String {
        val req = JSONObject(extra.toString()).put("subtype", subtype)
        return JSONObject().put("type", "control_request").put("request_id", "nt-${subtype}-${System.nanoTime()}")
            .put("request", req).toString()
    }

    private fun controlResponse(requestId: String, response: JSONObject): String =
        JSONObject().put("type", "control_response").put(
            "response",
            JSONObject().put("subtype", "success").put("request_id", requestId).put("response", response),
        ).toString()

    private fun appendAsync(line: String) = io.execute { append(line) }

    private fun append(line: String) {
        runCatching {
            FileOutputStream(inFile, true).use { it.write((line + "\n").toByteArray()) }
        }.onFailure { Logger.logStackTraceWithMessage(LOG_TAG, "append failed", it) }
    }

    private fun startRunner(lines: List<String>) {
        val ok = synchronized(startLock) {
            val offset = if (inFile.exists()) inFile.length() else 0L
            lines.forEach { append(it) }
            runCatching { ChatRunner.launch(app, this, offset) }
                .onFailure { Logger.logStackTraceWithMessage(LOG_TAG, "runner start failed", it) }.isSuccess
        }
        main.post {
            if (ok) running = true
            else {
                busy = false
                items.add(NoteItem("n${counter++}", "Could not start Claude. Check the Claude command in Settings › Shell cards & Claude chat.", true))
            }
        }
    }

    fun runnerPid(): Int = runCatching { File(dir, "runner.pid").readText().trim().toInt() }.getOrDefault(-1)

    fun isRunnerAlive(): Boolean {
        val pid = runnerPid()
        if (pid <= 0) return false
        if (!File("/proc/$pid").exists()) return false
        // When /proc of the runner can't be read (it may run in another SELinux domain), trust the pid file.
        val cmdline = runCatching { File("/proc/$pid/cmdline").readText() }.getOrNull() ?: return true
        return cmdline.contains("runner.sh")
    }

    fun claudeArgsResume(): String? = claudeSessionId

    // ------------------------------------------------------------------ output

    /** Chats with a running Claude or waiting messages load at once, the others when they are opened. */
    fun loadIfNeeded() {
        if (queueFile.exists() || isRunnerAlive()) startReader()
    }

    fun startReader() {
        if (reader != null) return
        stopped = false
        reader = Thread({ readerLoop() }, "nt-chat-$id").apply { isDaemon = true; start() }
    }

    fun close() {
        stopped = true
        reader?.interrupt()
        reader = null
    }

    private fun readAnswered() {
        if (!inFile.exists()) return
        runCatching {
            inFile.forEachLine { l ->
                if (l.contains("\"control_response\"")) {
                    runCatching { answered.add(JSONObject(l).getJSONObject("response").getString("request_id")) }
                }
            }
        }
    }

    private fun readerLoop() {
        // One chat's history at a time, so several long chats never load together.
        try {
            loading.acquire()
        } catch (e: InterruptedException) {
            return
        }
        var bulk = true
        try {
            slimIfBig()
            readAnswered()
            var offset = 0L
            val lines = ChatLog.Line()
            val buf = ByteArray(64 * 1024)
            var batch = ArrayList<JSONObject>()
            var batchBytes = 0
            fun hand() {
                if (batch.isEmpty()) return
                val part = batch
                batch = ArrayList()
                batchBytes = 0
                val live = !bulk
                onMain { part.forEach { runCatching { handle(it, live) }.onFailure { e -> Logger.logStackTraceWithMessage(LOG_TAG, "event", e) } } }
            }
            while (!stopped) {
                try {
                    val len = outFile.length()
                    if (len < offset) {
                        // The file was replaced: start over instead of adding everything a second time.
                        offset = 0
                        lines.reset()
                        if (!bulk) {
                            loading.acquire()
                            bulk = true
                        }
                        onMain { forget() }
                    }
                    if (len > offset) {
                        RandomAccessFile(outFile, "r").use { raf ->
                            raf.seek(offset)
                            while (!stopped) {
                                val n = raf.read(buf)
                                if (n <= 0) break
                                offset += n
                                lines.feed(buf, n) { line, size ->
                                    if (bulk && ChatLog.skip(line, size)) return@feed
                                    val text = String(line, 0, size, Charsets.UTF_8)
                                    runCatching { JSONObject(text) }.getOrNull()?.let { log.light(it) }?.let { batch.add(it) }
                                    batchBytes += size
                                    // Hand over in small parts and wait, so the whole history is never in memory at once.
                                    if (batch.size >= 200 || batchBytes > 1024 * 1024) hand()
                                }
                                lines.shrink()
                            }
                        }
                        hand()
                    } else if (bulk) {
                        bulk = false
                        loading.release()
                        val alive = isRunnerAlive()
                        val saved = readQueueFile()
                        onMain {
                            finishLoad(alive)
                            restoreQueue(saved)
                            val waiting = afterLoad.toList()
                            afterLoad.clear()
                            waiting.forEach { it() }
                        }
                    }
                    Thread.sleep(if (running || bulk) 90 else 400)
                } catch (e: InterruptedException) {
                    return
                } catch (e: Exception) {
                    Logger.logStackTraceWithMessage(LOG_TAG, "reader", e)
                    try { Thread.sleep(1000) } catch (ie: InterruptedException) { return }
                } catch (e: OutOfMemoryError) {
                    // Give up what was just read, not the app; reading goes on behind it.
                    batch = ArrayList()
                    batchBytes = 0
                    lines.reset()
                    main.post { items.add(NoteItem("n${counter++}", "A part of this chat is too big to show.", true)) }
                    try { Thread.sleep(1000) } catch (ie: InterruptedException) { return }
                }
            }
        } finally {
            if (bulk) loading.release()
        }
    }

    /** Runs [block] on the main thread and waits until it is done. */
    private fun onMain(block: () -> Unit) {
        val done = CountDownLatch(1)
        main.post { try { block() } finally { done.countDown() } }
        done.await()
    }

    /**
     * Swaps a big log for a light copy with the same messages. Only while no Claude writes to it: a running one keeps
     * writing to the old file.
     */
    private fun slimIfBig() {
        if (outFile.length() < SLIM_FROM) return
        synchronized(startLock) {
            val before = outFile.length()
            if (isRunnerAlive() || System.currentTimeMillis() - runnerStartedAt < 10_000 ||
                System.currentTimeMillis() - outFile.lastModified() < 10_000) return
            val tmp = File(dir, "out.jsonl.slim")
            try {
                log.slim(outFile, tmp)
                // Not worth a swap, or something wrote to the log meanwhile.
                if (tmp.length() in 1 until before * 3 / 4 && outFile.length() == before && !isRunnerAlive()) {
                    val time = outFile.lastModified()
                    if (tmp.renameTo(outFile)) outFile.setLastModified(time)
                }
            } catch (e: Exception) {
                Logger.logStackTraceWithMessage(LOG_TAG, "slim", e)
            } catch (e: OutOfMemoryError) {
                Logger.logErrorExtended(LOG_TAG, "slim: out of memory")
            } finally {
                tmp.delete()
            }
        }
    }

    /** Back to an empty chat, before its log is read again. */
    private fun forget() {
        items.clear()
        liveText.clear()
        toolsById.clear()
        pendingUsers.clear()
        currentGen = 0
        lastCost = 0.0
        loaded = false
    }

    private fun finishLoad(alive: Boolean) {
        running = alive
        if (!alive) {
            busy = false
            thinking = false
        }
        items.forEach {
            if (it is AskItem && it.answer == null && (!alive || it.gen < currentGen)) it.answer = "expired"
            if (it is QuestionItem && it.answer == null && (!alive || it.gen < currentGen)) it.answer = "expired"
            if (it is ToolItem) it.ask?.let { a -> if (a.answer == null && (!alive || a.gen < currentGen)) a.answer = "expired" }
            if (it is ToolItem && !it.done && !alive) it.done = true
            if (it is HeldItem && !alive && (it.state == "held" || it.state == "deciding")) it.state = "dropped"
        }
        loaded = true
        if (alive) {
            appendAsync(peerDeliveryLine())
            requestSettings()
            requestContext()
        }
    }

    private fun handle(o: JSONObject, live: Boolean) {
        if (live) lastActivity = System.currentTimeMillis()
        when (o.optString("type")) {
            "rate_limit_event" -> ChatUsage.update(o)
            "nt_start" -> {
                currentGen = o.optInt("gen", currentGen + 1)
                running = true
                lastCost = 0.0
                keySource = ""
            }
            "nt_exit" -> {
                running = false
                busy = false
                thinking = false
                items.forEach {
                    if (it is AskItem && it.answer == null) it.answer = "expired"
                    if (it is QuestionItem && it.answer == null) it.answer = "expired"
                    if (it is ToolItem) it.ask?.let { a -> if (a.answer == null) a.answer = "expired" }
                    if (it is ToolItem && !it.done) it.done = true
                    if (it is HeldItem && (it.state == "held" || it.state == "deciding")) it.state = "dropped"
                }
                val code = o.optInt("code", 0)
                if (code != 0 && code != 143 && live) {
                    val err = runCatching { File(dir, "err.log").readLines().takeLast(6).joinToString("\n") }.getOrDefault("")
                    items.add(NoteItem("n${counter++}", "Claude stopped (exit $code).\n$err".trim(), true))
                }
            }
            "system" -> when (o.optString("subtype")) {
                "init" -> {
                    keySource = o.optString("apiKeySource")
                    val sid = o.optString("session_id")
                    if (sid.isNotEmpty() && sid != claudeSessionId) {
                        claudeSessionId = sid
                        saveMeta()
                    }
                    model = o.optString("model", model)
                    val pm = o.optString("permissionMode")
                    if (pm.isNotEmpty() && pm != mode) {
                        mode = pm
                        saveMeta()
                    }
                }
                "thinking_tokens" -> if (live) thinking = true
                // Mode changes Claude makes itself (plan approved, "Always" with a mode rule).
                "status" -> {
                    val pm = o.optString("permissionMode")
                    if (pm.isNotEmpty() && pm != "null" && pm != mode) {
                        mode = pm
                        saveMeta()
                    }
                }
                "peer_message_hold" -> handleHeld(o, live)
                "compact_boundary" -> {
                    items.add(NoteItem("n${counter++}", "Conversation compacted", false))
                    if (live) requestContext()
                }
            }
            "stream_event" -> if (live) handleStream(o.optJSONObject("event") ?: return)
            "assistant" -> handleAssistant(o)
            "user" -> handleUser(o)
            "result" -> {
                busy = false
                thinking = false
                // API credits: the increase of the process's cost (replayed results only move the mark).
                val cost = o.optDouble("total_cost_usd", -1.0)
                if (cost >= 0.0) {
                    val delta = if (cost >= lastCost) cost - lastCost else cost
                    lastCost = cost
                    if (live && (keySource == "apiKeyHelper" || keySource == "ANTHROPIC_API_KEY")) ChatApi.addSpend(app, delta)
                }
                // Slash commands are not echoed back; their result means they arrived.
                pendingUsers.filter { it.text.startsWith("/") }.forEach { it.pending = false; pendingUsers.remove(it) }
                val sub = o.optString("subtype")
                if (interruptRequested) {
                    interruptRequested = false
                    if (live) items.add(NoteItem("n${counter++}", "Stopped", false))
                } else if (o.optBoolean("is_error") || (sub.isNotEmpty() && sub != "success")) {
                    val msg = o.optString("result").ifEmpty { sub }
                    items.add(NoteItem("n${counter++}", msg, true))
                    if (live) ChatAlerts.notify(app, this, "$name stopped", msg)
                } else if (live) {
                    ChatAlerts.notify(app, this, "$name is done", preview.ifEmpty { "Claude finished" })
                }
                if (live) requestContext()
            }
            "control_response" -> handleControlResponse(o, live)
            "control_request" -> {
                val req = o.optJSONObject("request") ?: return
                if (req.optString("subtype") != "can_use_tool") return
                val rid = o.optString("request_id")
                if (rid.isEmpty() || items.any { it.key == rid }) return
                val tool = req.optString("tool_name")
                val input = req.optJSONObject("input") ?: JSONObject()
                val item: ChatItem = if (tool == "AskUserQuestion") {
                    QuestionItem(rid, input, currentGen)
                } else {
                    AskItem(rid, tool, input, req.optString("description"), req.optJSONArray("permission_suggestions"), currentGen)
                }
                if (rid in answered) {
                    if (item is AskItem) item.answer = "answered"
                    if (item is QuestionItem) item.answer = "answered"
                } else if (live) {
                    val what = if (item is QuestionItem) "has a question" else "needs your OK"
                    ChatAlerts.notify(app, this, "$name $what", req.optString("description").ifEmpty { tool })
                }
                // Show the question inside the card of the call it is about (same tool, same input).
                val owner = if (item is AskItem && tool != "ExitPlanMode") {
                    val wanted = input.toString()
                    items.asReversed().firstOrNull { it is ToolItem && it.name == tool && it.ask == null && !it.done && it.input?.toString() == wanted } as ToolItem?
                } else null
                // An answered question no longer needs the whole call.
                if (rid in answered) ChatLog.shorten(input)
                if (owner != null) {
                    owner.ask = item as AskItem
                } else {
                    items.add(item)
                }
            }
        }
    }

    private fun handleHeld(o: JSONObject, live: Boolean) {
        val hid = o.optString("hold_id")
        if (hid.isEmpty()) return
        val item = items.firstOrNull { it is HeldItem && it.holdId == hid } as HeldItem?
            ?: HeldItem("h$hid", hid).also { items.add(it) }
        when (o.optString("state")) {
            "held" -> {
                item.from = o.optString("from_name").ifEmpty { o.optString("from") }.ifEmpty { "another session" }
                o.optJSONObject("preview")?.let { p ->
                    item.text = p.optString("text") + if (!p.optBoolean("is_whole", true)) " …" else ""
                }
                item.canDeliver = o.optBoolean("can_deliver")
                if (item.state != "delivered" && item.state != "dropped") {
                    if (item.state != "deciding") item.state = "held"
                    if (live && !item.notified) {
                        item.notified = true
                        ChatAlerts.notify(app, this, "$name: message from ${item.from}", item.text.ifEmpty { "Waiting for your OK" })
                    }
                }
            }
            "released" -> item.state = "delivered"
            "dropped" -> item.state = "dropped"
        }
    }

    private fun handleControlResponse(o: JSONObject, live: Boolean) {
        val r = o.optJSONObject("response") ?: return
        val kind = r.optString("request_id").removePrefix("nt-").substringBeforeLast('-')
        if (r.optString("subtype") == "error") {
            if (live && (kind == "set_model" || kind == "apply_flag_settings")) {
                items.add(NoteItem("n${counter++}", r.optString("error").ifEmpty { "Could not change that" }, true))
            }
            return
        }
        val body = r.optJSONObject("response") ?: return
        // Reply to set_permission_mode carries the new mode.
        val pm = body.optString("mode")
        if (pm.isNotEmpty() && pm != mode) {
            mode = pm
            saveMeta()
        }
        when (kind) {
            "initialize" -> if (live || ChatManager.models.isEmpty()) ChatManager.updateCatalog(body)
            "decide_held_peer_message" -> {
                val outcome = body.optString("outcome")
                items.lastOrNull { it is HeldItem && it.state == "deciding" }?.let { h ->
                    h as HeldItem
                    h.state = when (outcome) {
                        "delivered" -> "delivered"
                        "waiting" -> "waiting"
                        "not-decidable" -> "held"
                        else -> "dropped"
                    }
                }
            }
            "set_model" -> {
                body.optString("model").takeIf { it.isNotEmpty() }?.let { model = it }
                if (live) requestSettings()
            }
            "get_settings" -> body.optJSONObject("applied")?.let { a ->
                a.optString("effort").takeIf { it.isNotEmpty() && it != "null" }?.let { effort = it }
                a.optString("model").takeIf { it.isNotEmpty() && it != "null" }?.let { model = it }
            }
            "get_context_usage" -> {
                val parts = ArrayList<Pair<String, Int>>()
                body.optJSONArray("categories")?.let { cats ->
                    for (i in 0 until cats.length()) {
                        val cat = cats.optJSONObject(i) ?: continue
                        if (cat.optString("kind") == "used" && cat.optInt("tokens") > 0) parts.add(cat.optString("name") to cat.optInt("tokens"))
                    }
                }
                val max = body.optInt("maxTokens")
                if (max > 0) {
                    context = ContextInfo(body.optInt("totalTokens"), max, body.optInt("percentage"), parts, body.optInt("autoCompactThreshold"))
                }
            }
        }
    }

    private fun handleStream(e: JSONObject) {
        when (e.optString("type")) {
            "message_start" -> {
                streamMsgId = e.optJSONObject("message")?.optString("id") ?: ""
                doneTokens += msgTokens
                msgTokens = 0
            }
            "content_block_start" -> {
                val block = e.optJSONObject("content_block") ?: return
                val idx = e.optInt("index")
                when (block.optString("type")) {
                    "text" -> {
                        thinking = false
                        val item = TextItem("t$streamMsgId:$idx", streamMsgId)
                        liveText["$streamMsgId:$idx"] = item
                        items.add(item)
                    }
                    "thinking" -> thinking = true
                    "tool_use" -> {
                        thinking = false
                        val tid = block.optString("id")
                        if (tid.isNotEmpty() && !toolsById.containsKey(tid)) {
                            val t = ToolItem(tid, block.optString("name"))
                            toolsById[tid] = t
                            items.add(t)
                        }
                    }
                }
            }
            "content_block_delta" -> {
                val d = e.optJSONObject("delta") ?: return
                if (d.optString("type") == "text_delta") {
                    liveText["$streamMsgId:${e.optInt("index")}"]?.let { it.text += d.optString("text") }
                }
            }
            "message_delta" -> {
                msgTokens = e.optJSONObject("usage")?.optInt("output_tokens", msgTokens) ?: msgTokens
                tokens = doneTokens + msgTokens
            }
        }
    }

    private var streamMsgId = ""

    private fun handleAssistant(o: JSONObject) {
        val msg = o.optJSONObject("message") ?: return
        val msgId = msg.optString("id")
        val parent = o.optString("parent_tool_use_id").takeIf { it.isNotEmpty() && it != "null" }
        val content = msg.optJSONArray("content") ?: return
        for (i in 0 until content.length()) {
            val block = content.optJSONObject(i) ?: continue
            when (block.optString("type")) {
                "text" -> {
                    if (parent != null) continue
                    val text = block.optString("text")
                    val existing = items.lastOrNull { it is TextItem && it.msgId == msgId && !it.final } as TextItem?
                    if (existing != null) {
                        existing.text = text
                        existing.final = true
                    } else {
                        items.add(TextItem("t$msgId:f$i:${counter++}", msgId).also { it.text = text; it.final = true })
                    }
                    text.lineSequence().lastOrNull { it.isNotBlank() }?.let { preview = it.take(80) }
                }
                "tool_use" -> {
                    val tid = block.optString("id")
                    if (parent != null) {
                        toolsById[parent]?.let { it.steps += 1 }
                        continue
                    }
                    val t = toolsById[tid] ?: ToolItem(tid, block.optString("name")).also {
                        toolsById[tid] = it
                        items.add(it)
                    }
                    t.name = block.optString("name", t.name)
                    t.input = block.optJSONObject("input")
                }
            }
        }
    }

    private fun handleUser(o: JSONObject) {
        val msg = o.optJSONObject("message") ?: return
        val parent = o.optString("parent_tool_use_id").takeIf { it.isNotEmpty() && it != "null" }
        val content = msg.opt("content")
        if (content is String) {
            if (parent == null) confirmUser(content, 0)
            return
        }
        val arr = content as? JSONArray ?: return
        var userText: String? = null
        var images = 0
        for (i in 0 until arr.length()) {
            val b = arr.optJSONObject(i) ?: continue
            when (b.optString("type")) {
                "tool_result" -> {
                    if (parent != null) continue
                    val t = toolsById[b.optString("tool_use_id")] ?: continue
                    t.result = resultText(b.opt("content"))
                    t.images = resultImages(b.opt("content"))
                    t.isError = b.optBoolean("is_error")
                    ChatLog.shorten(t.input)
                    t.done = true
                }
                "text" -> if (parent == null) userText = (userText ?: "") + b.optString("text")
                "image" -> if (parent == null) images++
            }
        }
        if (userText != null || images > 0) confirmUser(userText ?: "", images)
    }

    private fun confirmUser(text: String, images: Int) {
        val t = text.trim()
        if (t.isEmpty() && images == 0) return
        if (t.startsWith("[Request interrupted")) return
        // A message from another Claude session arrives wrapped in an envelope: show it compactly.
        Regex("<cross-session-message([^>]*)>([\\s\\S]*?)</cross-session-message>").find(t)?.let { m ->
            val from = Regex("from-name=\"([^\"]*)\"").find(m.groupValues[1])?.groupValues?.get(1)
                ?: Regex("from=\"([^\"]*)\"").find(m.groupValues[1])?.groupValues?.get(1) ?: "another session"
            val body = m.groupValues[2].trim()
            val shown = items.any { it is HeldItem && it.text.isNotEmpty() && body.startsWith(it.text.removeSuffix(" …").trim()) }
            if (!shown) {
                items.add(HeldItem("p${counter++}", "").also { h -> h.from = from; h.text = body; h.state = "delivered" })
            }
            busy = true
            return
        }
        val pending = pendingUsers.firstOrNull { it.text == t && it.imageCount == images }
        if (pending != null) {
            pending.pending = false
            pendingUsers.remove(pending)
        } else if (!t.startsWith("<")) {
            items.add(UserItem("u${counter++}", t, images).also { it.pending = false })
        }
        busy = true
    }

    private fun resultImages(c: Any?): List<String> {
        val arr = c as? JSONArray ?: return emptyList()
        val out = ArrayList<String>()
        for (i in 0 until arr.length()) {
            val b = arr.optJSONObject(i) ?: continue
            if (b.optString("type") == "image") {
                b.optString("file").takeIf { it.isNotEmpty() }?.let { out.add(File(picsDir, it).path) }
            }
            if (out.size >= 4) break
        }
        return out
    }

    private fun resultText(c: Any?): String = when (c) {
        is String -> c
        is JSONArray -> buildString {
            for (i in 0 until c.length()) {
                val b = c.optJSONObject(i) ?: continue
                if (b.optString("type") == "text") {
                    if (isNotEmpty()) append('\n')
                    append(b.optString("text"))
                } else if (b.optString("type") == "image") {
                    if (isNotEmpty()) append('\n')
                    append("[image]")
                }
            }
        }
        null, JSONObject.NULL -> ""
        else -> c.toString()
    }
}

// ---------------------------------------------------------------------------------- runner

object ChatRunner {
    private val prefix get() = TermuxConstants.TERMUX_PREFIX_DIR_PATH

    private const val RUNNER = """#!/data/data/com.termux/files/usr/bin/sh
# NewTermux chat runner: feeds in.jsonl to Claude Code and appends its events to out.jsonl.
D="${'$'}1"
OFF="${'$'}{2:-0}"
cd "${'$'}D" || exit 1
echo ${'$'}${'$'} > runner.pid
GEN=${'$'}(( ${'$'}(cat gen 2>/dev/null || echo 0) + 1 ))
echo "${'$'}GEN" > gen
printf '{"type":"nt_start","gen":%s}\n' "${'$'}GEN" >> out.jsonl
rm -f in.fifo
mkfifo in.fifo
tail -c +"${'$'}((OFF + 1))" -F in.jsonl > in.fifo 2>/dev/null &
TP=${'$'}!
sh ./claude-cmd.sh < in.fifo >> out.jsonl 2>> err.log &
CP=${'$'}!
trap 'kill ${'$'}TP 2>/dev/null; kill -TERM ${'$'}CP 2>/dev/null' TERM INT HUP
wait ${'$'}CP
RC=${'$'}?
kill ${'$'}TP 2>/dev/null
wait ${'$'}CP 2>/dev/null
rm -f in.fifo runner.pid
printf '{"type":"nt_exit","code":%s}\n' "${'$'}RC" >> out.jsonl
"""

    /** Tells Claude what the chat screen can show. */
    private const val CHAT_HINT = "You are running inside the NewTermux chat screen on an Android phone. " +
        "It renders Markdown, including tables. To show the user an image, save it as a PNG or JPEG file " +
        "(for example under /sdcard/Download/) and put ![short description](/full/path/to/file.png) on its own line " +
        "in your reply; the chat displays it inline and the user can tap it to view it full screen."

    private fun q(s: String) = "'" + s.replace("'", "'\\''") + "'"

    /** Full shell line that starts Claude Code in data mode in the chat's folder. */
    fun buildCommand(base: String, cwd: String, mode: String, resume: String?, model: String = "", effort: String = ""): String {
        val flags = buildString {
            append("-p --input-format stream-json --output-format stream-json --verbose")
            if (model.isNotEmpty()) append(" --model ").append(q(model))
            if (effort.isNotEmpty()) append(" --effort ").append(q(effort))
            append(" --include-partial-messages --replay-user-messages --permission-prompt-tool stdio")
            append(" --allow-dangerously-skip-permissions --permission-mode ").append(q(mode))
            append(" --append-system-prompt ").append(q(CHAT_HINT))
            if (!resume.isNullOrEmpty()) append(" --resume ").append(q(resume))
        }
        return if (LookSettings.isProotCommand(base)) {
            val i = base.indexOf(" -- ")
            val pre = base.substring(0, i)
            val inner = base.substring(i + 4)
            "exec $pre -- sh -c 'cd \"\$0\" 2>/dev/null; exec \"\$@\"' ${q(cwd)} $inner $flags"
        } else {
            "cd ${q(cwd)} 2>/dev/null; exec $base $flags"
        }
    }

    /** Command for the classic terminal view of the same conversation. */
    fun buildTerminalCommand(base: String, cwd: String, mode: String, resume: String?, model: String = "", effort: String = ""): String {
        val flags = buildString {
            if (mode == "bypassPermissions") append("--dangerously-skip-permissions") else append("--permission-mode ").append(q(mode))
            if (model.isNotEmpty()) append(" --model ").append(q(model))
            if (effort.isNotEmpty()) append(" --effort ").append(q(effort))
            if (!resume.isNullOrEmpty()) append(" --resume ").append(q(resume))
        }
        return if (LookSettings.isProotCommand(base)) {
            val i = base.indexOf(" -- ")
            "${base.substring(0, i)} -- sh -c 'cd \"\$0\" 2>/dev/null; exec \"\$@\"' ${q(cwd)} ${base.substring(i + 4)} $flags"
        } else {
            "(cd ${q(cwd)} 2>/dev/null; $base $flags)"
        }
    }

    private fun env(ctx: Context): Map<String, String> =
        HashMap(TermuxShellEnvironment().getEnvironment(ctx, false))

    private fun envArray(ctx: Context): Array<String> =
        ShellEnvironmentUtils.convertEnvironmentToEnviron(HashMap(env(ctx))).toTypedArray()

    private fun tmuxName(chat: ChatSession) = "nt-chat-" + chat.id.take(8)

    /** The protected tmux server used by `cc` (outside the app's cgroup), if it is running. */
    private fun protectedTmux(ctx: Context): Boolean {
        val tmux = File("$prefix/bin/tmux")
        if (!tmux.exists()) return false
        return runCatching {
            val p = Runtime.getRuntime().exec(arrayOf(tmux.path, "-L", "cc", "has-session"), envArray(ctx))
            p.waitFor() == 0
        }.getOrDefault(false)
    }

    fun launch(ctx: Context, chat: ChatSession, offset: Long) {
        val dir = chat.dir
        File(dir, "runner.sh").writeText(RUNNER)
        val base = LookSettings.claudeCommand(ctx)
        File(dir, "claude-cmd.sh").writeText(buildCommand(base, chat.cwd, chat.mode, chat.claudeArgsResume(), chat.modelChoice, chat.effortChoice) + "\n")
        val sh = "$prefix/bin/sh"
        if (protectedTmux(ctx)) {
            val cmd = "$sh ${dir.path}/runner.sh ${dir.path} $offset"
            val p = Runtime.getRuntime().exec(
                arrayOf("$prefix/bin/tmux", "-L", "cc", "new-session", "-d", "-s", tmuxName(chat), cmd), envArray(ctx), dir,
            )
            if (p.waitFor() == 0) return
        }
        val pb = ProcessBuilder(sh, "${dir.path}/runner.sh", dir.path, offset.toString())
        pb.environment().clear()
        pb.environment().putAll(env(ctx))
        pb.directory(dir)
        pb.redirectOutput(File("/dev/null"))
        pb.redirectError(File(dir, "runner.log"))
        pb.start()
    }

    fun killTmuxSession(ctx: Context, chat: ChatSession) {
        val tmux = File("$prefix/bin/tmux")
        if (!tmux.exists()) return
        runCatching {
            Runtime.getRuntime().exec(arrayOf(tmux.path, "-L", "cc", "kill-session", "-t", "=" + tmuxName(chat)), envArray(ctx)).waitFor()
        }
    }
}

// ---------------------------------------------------------------------------------- manager

object ChatManager {
    val chats = mutableStateListOf<ChatSession>()
    /** Models and slash commands from the last Claude start (kept so idle chats can show them). */
    val models = mutableStateListOf<ModelInfo>()
    val commands = mutableStateListOf<CommandInfo>()
    /** Set by ModernHost: refreshes the session tabs after a chat got a new name. */
    var onChatsChanged: (() -> Unit)? = null
    private const val KEY_MODELS = "chat_models_json"
    private const val KEY_COMMANDS = "chat_commands_json"
    private var root: File? = null
    private lateinit var appContext: Context

    private fun rootDir(): File = root ?: File(TermuxConstants.TERMUX_HOME_DIR_PATH, ".newtermux/chats").also { root = it }

    @JvmStatic
    fun init(ctx: Context) {
        if (::appContext.isInitialized) return
        appContext = ctx.applicationContext
        ChatNet.start(appContext)
        val p = LookSettings.prefs(appContext)
        runCatching { parseCatalog(JSONArray(p.getString(KEY_MODELS, "[]")), JSONArray(p.getString(KEY_COMMANDS, "[]"))) }
        val dirs = rootDir().listFiles()?.filter { File(it, "meta.json").exists() } ?: emptyList()
        dirs.map { d -> ChatSession(d.name, d, appContext).also { it.loadMeta() } }
            .sortedBy { it.created }
            .forEach {
                chats.add(it)
                it.loadIfNeeded()
            }
    }

    @JvmStatic
    fun get(id: String?): ChatSession? = if (id == null) null else chats.firstOrNull { it.id == id }

    @JvmStatic
    fun all(): List<ChatSession> = chats.toList()

    @JvmStatic
    fun create(ctx: Context, name: String, cwd: String): ChatSession {
        init(ctx)
        val id = UUID.randomUUID().toString().replace("-", "").take(16)
        val dir = File(rootDir(), id).apply { mkdirs() }
        val chat = ChatSession(id, dir, appContext)
        chat.name = name.ifBlank { "Claude ${chats.size + 1}" }
        chat.cwd = cwd
        chat.mode = LookSettings.chatMode(ctx)
        chat.modelChoice = LookSettings.chatModel(ctx)
        chat.effortChoice = LookSettings.chatEffort(ctx)
        if (chat.effortChoice.isNotEmpty()) chat.effort = chat.effortChoice
        if (chat.modelChoice.isNotEmpty()) models.firstOrNull { it.value == chat.modelChoice }?.resolved?.let { chat.model = it }
        chat.saveMeta()
        File(dir, "out.jsonl").createNewFile()
        chats.add(chat)
        chat.startReader()
        return chat
    }

    @JvmStatic
    fun delete(chat: ChatSession) {
        chat.stopClaude()
        chat.close()
        chats.remove(chat)
        Thread { Thread.sleep(1500); chat.dir.deleteRecursively() }.start()
    }

    /** Models from the last Claude start, read from settings without starting the chats (Settings screen). */
    fun savedModels(ctx: Context): List<ModelInfo> {
        if (models.isNotEmpty()) return models.toList()
        return runCatching {
            val m = JSONArray(LookSettings.prefs(ctx).getString(KEY_MODELS, "[]"))
            (0 until m.length()).mapNotNull { i -> m.optJSONObject(i)?.let { ModelInfo(it.optString("value"), it.optString("displayName", it.optString("value")), it.optString("description"), it.optString("resolvedModel"), emptyList()) } }
        }.getOrDefault(emptyList())
    }

    /** Sends every chat's waiting messages (network back, app back in front). */
    @JvmStatic
    fun flushQueues() = chats.forEach { it.flushQueue() }

    /** Stores the models + commands from an initialize reply. */
    fun updateCatalog(body: JSONObject) {
        val m = body.optJSONArray("models") ?: return
        val c = body.optJSONArray("commands") ?: JSONArray()
        if (m.length() == 0) return
        parseCatalog(m, c)
        if (::appContext.isInitialized) {
            LookSettings.prefs(appContext).edit().putString(KEY_MODELS, m.toString()).putString(KEY_COMMANDS, c.toString()).apply()
        }
    }

    private fun parseCatalog(m: JSONArray, c: JSONArray) {
        val ms = ArrayList<ModelInfo>()
        for (i in 0 until m.length()) {
            val o = m.optJSONObject(i) ?: continue
            val ef = o.optJSONArray("supportedEffortLevels")
            val levels = if (o.optBoolean("supportsEffort", ef != null) && ef != null) (0 until ef.length()).map { ef.optString(it) } else emptyList()
            ms.add(ModelInfo(o.optString("value"), o.optString("displayName", o.optString("value")), o.optString("description"), o.optString("resolvedModel"), levels))
        }
        val cs = ArrayList<CommandInfo>()
        for (i in 0 until c.length()) {
            val o = c.optJSONObject(i) ?: continue
            val n = o.optString("name")
            if (n.isEmpty() || n.startsWith("_")) continue
            cs.add(CommandInfo(n, o.optString("description"), o.optString("argumentHint")))
        }
        if (ms.isNotEmpty()) { models.clear(); models.addAll(ms) }
        if (cs.isNotEmpty()) { commands.clear(); commands.addAll(cs) }
    }

    @JvmStatic
    fun mostRecent(): ChatSession? = chats.maxByOrNull { maxOf(it.lastActivity, it.created) }
}
