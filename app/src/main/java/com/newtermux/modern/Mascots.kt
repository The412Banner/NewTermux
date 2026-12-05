package com.newtermux.modern

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.newtermux.look.LookColors
import com.newtermux.look.LookSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** NewTermux's own pixel mascots (original 16x16 drawings). */
enum class Mascot(val key: String, val label: String, val rows: List<String>) {
    TERMY(
        "termy", "Termy", listOf(
            "................",
            "..AAAAAAAAAAAA..",
            ".AAAAAAAAAAAAAA.",
            ".AADDDDDDDDDDAA.",
            ".AADWDDDDDDDDAA.",
            ".AADDWDDDDDDDAA.",
            ".AADWDDGGGGDDAA.",
            ".AADDDDDDDDDDAA.",
            ".AADDDDDDDDDDAA.",
            ".AAAAAAAAAAAAAA.",
            "..AAAAAAAAAAAA..",
            ".....AAAAAA.....",
            "...AAAAAAAAAA...",
            "..AA........AA..",
            "..AA........AA..",
            "................",
        ),
    ),
    SHELLY(
        "shelly", "Shelly", listOf(
            "................",
            "......OOOOO.....",
            ".....OOWWWOO....",
            "....OOWOOOWOO...",
            "....OWOOWOOWO...",
            "....OWOWWOOWO...",
            "....OWOOOOWOO.P.",
            "....OOWWWWOO.PP.",
            ".....OOOOOO..PP.",
            ".PPPPPPPPPPPPPPP",
            "PPPPPPPPPPPPPPP.",
            "PPWPPPPPPPPPPP..",
            ".PPPPPPPPPPPP...",
            "................",
            "................",
            "................",
        ),
    ),
    BITBOT(
        "bitbot", "Bitbot", listOf(
            ".......G........",
            ".......G........",
            "......GGG.......",
            "...SSSSSSSSSS...",
            "..SSSSSSSSSSSS..",
            "..SSDDDDDDDDSS..",
            "..SSDWWDDWWDSS..",
            "..SSDWWDDWWDSS..",
            "..SSDDDDDDDDSS..",
            "..SSDDGGGGDDSS..",
            "..SSSSSSSSSSSS..",
            "...SSSSSSSSSS...",
            "....SS....SS....",
            "...SSS....SSS...",
            "................",
            "................",
        ),
    );

    companion object {
        fun of(key: String?): Mascot? = entries.firstOrNull { it.key == key }
    }
}

private fun paletteColor(c: Char): Color? = when (c) {
    'A' -> Color(0xFF2196F3)
    'D' -> Color(0xFF121212)
    'W' -> Color(0xFFECECEC)
    'G' -> Color(0xFF82D25A)
    'O' -> Color(0xFFF59E0B)
    'P' -> Color(0xFFF07896)
    'S' -> Color(0xFF787882)
    else -> null
}

/**
 * Draws a mascot. With [animate] it blinks now and then (Termy's cursor, Bitbot's eyes); with
 * [working] it also bobs, while Claude is busy.
 */
@Composable
fun PixelMascot(mascot: Mascot, size: Dp, modifier: Modifier = Modifier, animate: Boolean = true, working: Boolean = false) {
    var tick by remember { mutableIntStateOf(0) }
    if (animate) {
        LaunchedEffect(mascot, working) {
            while (true) {
                delay(if (working) 320L else 650L)
                tick++
            }
        }
    }
    Canvas(modifier.size(size)) {
        val px = this.size.minDimension / 16f
        val bob = if (working && tick % 2 == 1) -px else 0f
        val cursorOff = animate && mascot == Mascot.TERMY && tick % 2 == 1
        val eyesShut = animate && mascot == Mascot.BITBOT && tick % 6 == 5
        mascot.rows.forEachIndexed { y, row ->
            row.forEachIndexed { x, ch ->
                var c = ch
                if (cursorOff && c == 'G') c = 'D'
                if (eyesShut && c == 'W' && y == 6) c = 'D'
                val color = paletteColor(c) ?: return@forEachIndexed
                drawRect(color, topLeft = Offset(x * px, y * px + bob), size = Size(px + 0.6f, px + 0.6f))
            }
        }
    }
}

// ---------------------------------------------------------------------------------- avatars

/**
 * Picture next to Claude's replies: "claude" (the Claude mark), a mascot key, or "custom" (a picture
 * the user picked). One choice for all chats; a chat can override it (ChatSession.avatar).
 */
object ChatAvatars {
    const val CLAUDE = "claude"
    const val CUSTOM = "custom"

    /** Bumped when a picture changes so screens reload it. */
    var version by mutableIntStateOf(0)
        private set
    var global by mutableStateOf<String?>(null)
        private set

    fun globalChoice(ctx: Context): String = global ?: LookSettings.chatAvatar(ctx).also { global = it }

    fun setGlobal(ctx: Context, choice: String) {
        LookSettings.setString(ctx, LookSettings.KEY_CHAT_AVATAR, choice)
        global = choice
        version++
    }

    fun globalPictureFile(ctx: Context): File = File(ctx.getDir("newtermux", Context.MODE_PRIVATE), "avatar.png")

    fun bump() { version++ }

    /** Center-crops the picked image to a square and saves it as a 256 px PNG. Background thread. */
    fun savePicture(ctx: Context, uri: Uri, target: File): Boolean = runCatching {
        val cr = ctx.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0) return false
        var sample = 1
        while (minOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 256) sample *= 2
        val src = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
            ?: return false
        val side = minOf(src.width, src.height)
        val square = Bitmap.createBitmap(src, (src.width - side) / 2, (src.height - side) / 2, side, side)
        val out = Bitmap.createScaledBitmap(square, 256, 256, true)
        target.parentFile?.mkdirs()
        target.outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
        true
    }.getOrDefault(false)

    private val cache = HashMap<String, ImageBitmap>()

    fun load(file: File): ImageBitmap? {
        if (!file.isFile) return null
        val key = file.path + ":" + file.lastModified()
        cache[key]?.let { return it }
        return runCatching { BitmapFactory.decodeFile(file.path)?.asImageBitmap() }.getOrNull()?.also { cache[key] = it }
    }
}

/** The avatar for one choice ("claude", a mascot key, or "custom" with [pictureFile]). */
@Composable
fun AvatarView(choice: String, pictureFile: File?, size: Dp, colors: LookColors, modifier: Modifier = Modifier) {
    val mascot = Mascot.of(choice)
    when {
        mascot != null -> Box(
            modifier.size(size).clip(RoundedCornerShape(size * 0.3f)).background(c(colors.panel2)),
            contentAlignment = Alignment.Center,
        ) { PixelMascot(mascot, size * 0.82f, animate = false) }
        choice == ChatAvatars.CUSTOM && pictureFile != null -> {
            val v = ChatAvatars.version
            val bmp = remember(pictureFile.path, v) { ChatAvatars.load(pictureFile) }
            if (bmp != null) {
                Image(bmp, null, contentScale = ContentScale.Crop, modifier = modifier.size(size).clip(CircleShape))
            } else Box(modifier) { ClaudeAvatar(size) }
        }
        else -> Box(modifier) { ClaudeAvatar(size) }
    }
}

/**
 * Picker opened by tapping the avatar: All chats or This chat, then the Claude mark, a mascot,
 * or your own picture.
 */
@Composable
fun AvatarPicker(
    colors: LookColors,
    chatChoice: String,
    chatPicture: File,
    onChatChoice: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var thisChat by remember { mutableStateOf(chatChoice.isNotEmpty()) }
    val current = if (thisChat) chatChoice.ifEmpty { ChatAvatars.globalChoice(ctx) } else ChatAvatars.globalChoice(ctx)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val target = if (thisChat) chatPicture else ChatAvatars.globalPictureFile(ctx)
        val forChat = thisChat
        scope.launch {
            val ok = withContext(Dispatchers.IO) { ChatAvatars.savePicture(ctx, uri, target) }
            if (ok) {
                ChatAvatars.bump()
                if (forChat) onChatChoice(ChatAvatars.CUSTOM) else ChatAvatars.setGlobal(ctx, ChatAvatars.CUSTOM)
                onDismiss()
            } else {
                android.widget.Toast.makeText(ctx, "Could not use that picture", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }
    fun pick(choice: String) {
        if (thisChat) onChatChoice(choice) else ChatAvatars.setGlobal(ctx, choice)
        onDismiss()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Picture") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                SegToggle("All chats", "This chat", thisChat, colors) { thisChat = it }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val options = listOf(ChatAvatars.CLAUDE) + Mascot.entries.map { it.key }
                    options.forEach { key ->
                        val selected = key == current
                        Box(
                            Modifier.size(50.dp).clip(RoundedCornerShape(14.dp))
                                .border(2.dp, if (selected) c(colors.accent) else Color.Transparent, RoundedCornerShape(14.dp))
                                .clickable { pick(key) },
                            contentAlignment = Alignment.Center,
                        ) { AvatarView(key, null, 40.dp, colors) }
                    }
                }
                Row(
                    Modifier.clip(RoundedCornerShape(12.dp)).clickable { picker.launch("image/*") }.padding(vertical = 6.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val pic = if (thisChat) chatPicture else ChatAvatars.globalPictureFile(ctx)
                    if (current == ChatAvatars.CUSTOM) {
                        Box(Modifier.border(2.dp, c(colors.accent), CircleShape)) { AvatarView(ChatAvatars.CUSTOM, pic, 40.dp, colors) }
                    } else {
                        Box(Modifier.size(40.dp).clip(CircleShape).background(c(colors.panel2)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.AddPhotoAlternate, null, tint = c(colors.dim))
                        }
                    }
                    Spacer(Modifier.size(10.dp))
                    Text("Your picture…", fontSize = 15.sp)
                }
                if (thisChat && chatChoice.isNotEmpty()) {
                    Text(
                        "Use the all-chats picture", color = c(colors.accent), fontSize = 14.sp,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onChatChoice(""); onDismiss() }.padding(4.dp),
                    )
                }
                Spacer(Modifier.height(2.dp))
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}
