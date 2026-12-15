package com.newtermux.chat

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.LruCache
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Icon
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.newtermux.look.LookColors
import com.newtermux.modern.c
import com.termux.shared.termux.TermuxConstants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Loads pictures for the chat: files Claude points to in replies and images inside tool results. */
object ChatMedia {
    private val cache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    /**
     * Finds a file the app can read for a path Claude wrote. Claude may run inside a proot-distro
     * container, so "/root/x.png" is looked up inside the container's rootfs as well.
     */
    fun resolve(raw: String): File? {
        var p = raw.trim().removePrefix("file://")
        if (p.startsWith("~/")) p = TermuxConstants.TERMUX_HOME_DIR_PATH + p.substring(1)
        if (!p.startsWith("/")) return null
        File(p).let { if (it.isFile) return it }
        if (p.startsWith("/sdcard/") || p.startsWith("/storage/")) return null
        val base = File(TermuxConstants.TERMUX_PREFIX_DIR_PATH, "var/lib/proot-distro")
        for (layout in listOf("containers", "installed-rootfs")) {
            val dirs = File(base, layout).listFiles() ?: continue
            for (d in dirs.sortedBy { it.name }) {
                val root = if (layout == "containers") File(d, "rootfs") else d
                val f = File(root, p.removePrefix("/"))
                if (f.isFile) return f
            }
        }
        return null
    }

    private fun sampled(width: Int, height: Int, maxEdge: Int): Int {
        var s = 1
        while (maxOf(width, height) / (s * 2) >= maxEdge) s *= 2
        return s
    }

    fun loadFile(path: String, maxEdge: Int): Bitmap? {
        val key = "f:$path:$maxEdge"
        cache.get(key)?.let { return it }
        val f = resolve(path) ?: return null
        return runCatching {
            val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.path, b)
            if (b.outWidth <= 0) return null
            val o = BitmapFactory.Options().apply { inSampleSize = sampled(b.outWidth, b.outHeight, maxEdge) }
            BitmapFactory.decodeFile(f.path, o)
        }.getOrNull()?.also { cache.put(key, it) }
    }

    private fun mimeOf(name: String, head: ByteArray?): String {
        if (head != null && head.size >= 4) {
            if (head[0] == 0x89.toByte() && head[1] == 'P'.code.toByte()) return "image/png"
            if (head[0] == 0xFF.toByte() && head[1] == 0xD8.toByte()) return "image/jpeg"
            if (head[0] == 'G'.code.toByte() && head[1] == 'I'.code.toByte()) return "image/gif"
            if (head[0] == 'R'.code.toByte() && head[1] == 'I'.code.toByte()) return "image/webp"
        }
        return when (name.substringAfterLast('.', "").lowercase()) {
            "jpg", "jpeg" -> "image/jpeg"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            else -> "image/png"
        }
    }

    /**
     * Saves the original image bytes to Pictures/NewTermux (shows up in the gallery).
     * Returns where it went, or null on failure. Runs on a background thread.
     */
    fun saveToPictures(ctx: android.content.Context, bytes: ByteArray, nameHint: String): String? = runCatching {
        val mime = mimeOf(nameHint, bytes.copyOfRange(0, minOf(8, bytes.size)))
        val ext = when (mime) { "image/jpeg" -> "jpg"; "image/webp" -> "webp"; "image/gif" -> "gif"; else -> "png" }
        val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US).format(java.util.Date())
        val name = "NewTermux-$stamp.$ext"
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            val values = android.content.ContentValues().apply {
                put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, name)
                put(android.provider.MediaStore.Images.Media.MIME_TYPE, mime)
                put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, android.os.Environment.DIRECTORY_PICTURES + "/NewTermux")
            }
            val uri = ctx.contentResolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            ctx.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } ?: return null
            recordSaved(ctx, bytes, name, uri.toString())
        } else {
            val dir = File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_PICTURES), "NewTermux")
            dir.mkdirs()
            val f = File(dir, name)
            f.writeBytes(bytes)
            android.media.MediaScannerConnection.scanFile(ctx, arrayOf(f.path), arrayOf(mime), null)
            recordSaved(ctx, bytes, name, null)
        }
        "Pictures/NewTermux/$name"
    }.getOrNull()

    private fun picturesDir() =
        File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_PICTURES), "NewTermux")

    private fun savedPrefs(ctx: android.content.Context) =
        ctx.getSharedPreferences("newtermux_saved_images", android.content.Context.MODE_PRIVATE)

    private fun digest(bytes: ByteArray): String =
        java.security.MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    /** Records "this picture is saved as NAME" so the viewer can show Saved next time. */
    private fun recordSaved(ctx: android.content.Context, bytes: ByteArray, name: String, uri: String?) {
        savedPrefs(ctx).edit().putString(digest(bytes), name + "\n" + (uri ?: "")).apply()
    }

    /** True when the MediaStore entry we created still exists (works without storage permission). */
    private fun uriAlive(ctx: android.content.Context, uri: String): Boolean = runCatching {
        ctx.contentResolver.query(android.net.Uri.parse(uri), arrayOf(android.provider.BaseColumns._ID), null, null, null)
            ?.use { it.moveToFirst() } ?: false
    }.getOrDefault(false)

    /**
     * Where this exact picture is saved in Pictures/NewTermux, or null when it is not there (any more).
     * Matches by content, so it also finds copies saved before this check existed. Background thread only.
     */
    fun savedPlace(ctx: android.content.Context, bytes: ByteArray): String? {
        val key = digest(bytes)
        val prefs = savedPrefs(ctx)
        val dir = picturesDir()
        val dirReadable = runCatching { dir.isDirectory && dir.canRead() }.getOrDefault(false)
        prefs.getString(key, null)?.let { entry ->
            val name = entry.substringBefore('\n')
            val uri = entry.substringAfter('\n', "")
            val alive = when {
                dirReadable -> File(dir, name).isFile
                uri.isNotEmpty() -> uriAlive(ctx, uri)
                else -> File(dir, name).isFile
            }
            if (alive) return "Pictures/NewTermux/$name"
            prefs.edit().remove(key).apply()
        }
        if (!dirReadable) return null
        val match = runCatching {
            dir.listFiles()?.firstOrNull { f ->
                f.isFile && f.length() == bytes.size.toLong() && runCatching { digest(f.readBytes()) == key }.getOrDefault(false)
            }
        }.getOrNull() ?: return null
        recordSaved(ctx, bytes, match.name, null)
        return "Pictures/NewTermux/${match.name}"
    }

    fun fileBytes(path: String): ByteArray? = resolve(path)?.let { f -> runCatching { f.readBytes() }.getOrNull() }

    fun base64Bytes(data: String): ByteArray? = runCatching { Base64.decode(data, Base64.DEFAULT) }.getOrNull()

    /** The picture in [bytes] at up to [maxEdge] px on its long edge, for zooming in the viewer. */
    fun decodeBytes(bytes: ByteArray, maxEdge: Int): Bitmap? = runCatching {
        val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, b)
        if (b.outWidth <= 0) return null
        val o = BitmapFactory.Options().apply { inSampleSize = sampled(b.outWidth, b.outHeight, maxEdge) }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
    }.getOrNull()

    fun loadBase64(data: String, maxEdge: Int): Bitmap? {
        val key = "b:${data.length}:${data.hashCode()}:$maxEdge"
        cache.get(key)?.let { return it }
        return runCatching {
            val bytes = Base64.decode(data, Base64.DEFAULT)
            val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, b)
            if (b.outWidth <= 0) return null
            val o = BitmapFactory.Options().apply { inSampleSize = sampled(b.outWidth, b.outHeight, maxEdge) }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
        }.getOrNull()?.also { cache.put(key, it) }
    }
}

/**
 * A picture Claude put in a reply with ![alt](path). Tap to view full screen; [gallery] = every picture of the same
 * reply, so the viewer swipes between them.
 */
@Composable
fun ChatImageFromPath(path: String, alt: String, colors: LookColors, gallery: List<String> = listOf(path)) {
    val bmp by produceState<ImageBitmap?>(null, path) {
        value = withContext(Dispatchers.IO) { ChatMedia.loadFile(path, 1600)?.asImageBitmap() }
    }
    var full by remember { mutableStateOf(false) }
    val b = bmp
    if (b == null) {
        Text(
            if (alt.isNotBlank()) "🖼 $alt" else "🖼 $path",
            color = c(colors.dim), fontSize = 13.sp,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(c(colors.panel2)).padding(horizontal = 10.dp, vertical = 6.dp),
        )
        return
    }
    Image(
        b, alt.ifBlank { null }, contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp)
            .aspectRatio(b.width.toFloat() / b.height.coerceAtLeast(1), matchHeightConstraintsFirst = true)
            .clip(RoundedCornerShape(12.dp)).clickable { full = true },
    )
    if (full) {
        val pics = gallery.ifEmpty { listOf(path) }
        FullScreenGallery(
            pics.map { p -> ViewerPicture(if (p == path) b else null, { ChatMedia.fileBytes(p) }, p) },
            start = pics.indexOf(path).coerceAtLeast(0),
        ) { full = false }
    }
}

/** Small preview of a base64 image (from a tool result or a sent message). Tap to view; [gallery] = its siblings. */
@Composable
fun ChatImageThumb(base64: String, size: Dp = 96.dp, gallery: List<String> = listOf(base64)) {
    val bmp by produceState<ImageBitmap?>(null, base64.length, base64.hashCode()) {
        value = withContext(Dispatchers.IO) { ChatMedia.loadBase64(base64, 1600)?.asImageBitmap() }
    }
    var full by remember { mutableStateOf(false) }
    val b = bmp ?: return
    Image(
        b, null, contentScale = ContentScale.Crop,
        modifier = Modifier.size(size).clip(RoundedCornerShape(10.dp)).clickable { full = true },
    )
    if (full) {
        val pics = gallery.ifEmpty { listOf(base64) }
        FullScreenGallery(
            pics.map { d -> ViewerPicture(if (d === base64 || d == base64) b else null, { ChatMedia.base64Bytes(d) }, "image.jpg") },
            start = pics.indexOf(base64).coerceAtLeast(0),
        ) { full = false }
    }
}

/** One picture in the viewer: a preview to show at once (or null) and the original bytes (for zoom and Save). */
class ViewerPicture(val preview: ImageBitmap?, private val bytes: (() -> ByteArray?)?, val nameHint: String) {
    private var cached: ByteArray? = null
    val canSave: Boolean get() = bytes != null

    /** The original bytes, read once. Blocks: IO thread only. */
    @Synchronized
    fun data(): ByteArray? = cached ?: bytes?.invoke()?.also { cached = it }
}

/** The single-picture viewer (kept for callers with one picture). */
@Composable
fun FullScreenImage(
    bitmap: ImageBitmap,
    bytes: (() -> ByteArray?)? = null,
    nameHint: String = "image.png",
    onClose: () -> Unit,
) = FullScreenGallery(listOf(ViewerPicture(bitmap, bytes, nameHint)), 0, onClose)

/**
 * Full-screen viewer for one or more pictures: swipe left/right between them (when not zoomed in), pinch or
 * double-tap to zoom, drag to move a zoomed picture, tap (not zoomed) or the close button to leave. The full-size
 * picture is decoded so a zoom stays sharp. Save puts the original into Pictures/NewTermux; it reads Saved while
 * that copy is still in the folder.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun FullScreenGallery(pictures: List<ViewerPicture>, start: Int, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val pager = rememberPagerState(initialPage = start.coerceIn(0, (pictures.size - 1).coerceAtLeast(0))) { pictures.size }
        var zoomed by remember { mutableStateOf(false) }
        LaunchedEffect(pager.currentPage) { zoomed = false }
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            HorizontalPager(state = pager, userScrollEnabled = !zoomed, beyondViewportPageCount = 1, modifier = Modifier.fillMaxSize()) { i ->
                ZoomablePicture(pictures[i], onZoomed = { z -> if (i == pager.currentPage) zoomed = z }, onTap = onClose)
            }
            Box(
                Modifier.align(Alignment.TopStart).padding(16.dp).size(40.dp).clip(RoundedCornerShape(50))
                    .background(Color(0xCC222222)).clickable(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(20.dp)) }
            val current = pictures.getOrNull(pager.currentPage)
            if (current != null && current.canSave) {
                androidx.compose.runtime.key(pager.currentPage) {
                    SaveButton(current, Modifier.align(Alignment.TopEnd).padding(16.dp))
                }
            }
            if (pictures.size > 1) {
                Text(
                    "${pager.currentPage + 1} / ${pictures.size}", color = Color.White, fontSize = 14.sp,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp).clip(RoundedCornerShape(50))
                        .background(Color(0xCC222222)).padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
        }
    }
}

/**
 * One picture that zooms: two fingers (or one, once zoomed in) zoom and move it; a single finger at normal size is
 * left to the gallery so it can swipe to the next picture.
 */
@Composable
private fun ZoomablePicture(pic: ViewerPicture, onZoomed: (Boolean) -> Unit, onTap: () -> Unit) {
    var hi by remember(pic) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(pic) {
        hi = withContext(Dispatchers.IO) { pic.data()?.let { ChatMedia.decodeBytes(it, 3072)?.asImageBitmap() } }
    }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var box by remember { mutableStateOf(IntSize.Zero) }
    fun clamp(o: Offset, s: Float): Offset {
        val mx = box.width * (s - 1f) / 2f
        val my = box.height * (s - 1f) / 2f
        return Offset(o.x.coerceIn(-mx, mx), o.y.coerceIn(-my, my))
    }
    fun set(s: Float, o: Offset) {
        scale = s
        offset = if (s <= 1.001f) Offset.Zero else clamp(o, s)
        onZoomed(s > 1.01f)
    }
    Box(
        Modifier.fillMaxSize()
            .onSizeChanged { box = it }
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { p ->
                        if (scale > 1.05f) set(1f, Offset.Zero)
                        else {
                            val s = 2.5f
                            val center = Offset(box.width / 2f, box.height / 2f)
                            set(s, (center - p) * (s - 1f))
                        }
                    },
                    onTap = { if (scale <= 1.05f) onTap() },
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val fingers = event.changes.count { it.pressed }
                        if (fingers >= 2 || scale > 1.01f) {
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            if (zoom != 1f || pan != Offset.Zero) {
                                val centroid = event.calculateCentroid(useCurrent = false)
                                val ns = (scale * zoom).coerceIn(1f, 6f)
                                val center = Offset(box.width / 2f, box.height / 2f)
                                // Keep the point under the fingers where it is while the zoom changes.
                                set(ns, centroid - center - (centroid - center - offset) * (ns / scale) + pan)
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val img = hi ?: pic.preview
        if (img != null) {
            Image(
                img, null, contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y
                },
            )
        } else Text("Loading…", color = Color.White, fontSize = 14.sp)
    }
}

@Composable
private fun SaveButton(pic: ViewerPicture, modifier: Modifier) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    var savedAt by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(pic) {
        savedAt = withContext(Dispatchers.IO) { pic.data()?.let { ChatMedia.savedPlace(ctx, it) } }
    }
    val saved = savedAt != null
    Row(
        modifier.clip(RoundedCornerShape(50))
            .background(if (saved) Color(0xCC1E5E3A) else Color(0xCC222222))
            .clickable(enabled = !saving) {
                val already = savedAt
                if (already != null) {
                    android.widget.Toast.makeText(ctx, "Already in $already", android.widget.Toast.LENGTH_SHORT).show()
                    return@clickable
                }
                saving = true
                scope.launch {
                    val where = withContext(Dispatchers.IO) { pic.data()?.let { ChatMedia.saveToPictures(ctx, it, pic.nameHint) } }
                    saving = false
                    savedAt = where
                    android.widget.Toast.makeText(
                        ctx, if (where != null) "Saved to $where" else "Could not save the image",
                        android.widget.Toast.LENGTH_SHORT,
                    ).show()
                }
            }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (saved) Icons.Filled.Check else Icons.Filled.Download, null, tint = Color.White, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            when { saving -> "Saving…"; saved -> "Saved"; else -> "Save" },
            color = Color.White, fontSize = 15.sp,
        )
    }
}
