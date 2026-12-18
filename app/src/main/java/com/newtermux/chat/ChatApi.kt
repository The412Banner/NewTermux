package com.newtermux.chat

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.newtermux.look.LookSettings
import com.termux.shared.termux.TermuxConstants
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.util.Calendar
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Paying for Claude with Anthropic API credits instead of the subscription.
 *
 * Claude Code takes an API key from an `apiKeyHelper` in its managed settings (/etc/claude-code/managed-settings.json
 * in the Ubuntu set-up, the same place a manual set-up uses). API mode writes that setting and the key file next to
 * it; Plan mode takes both away, so Claude uses the subscription login again. The key itself is kept encrypted with
 * the Android keystore; the plain file exists only while API mode is on.
 *
 * Spending: every reply's result carries Claude's own cost of the session so far (`total_cost_usd`); the increase of
 * a reply made with the API key counts against the monthly credit the user entered (an estimate: the real balance
 * is on Anthropic's billing page).
 */
object ChatApi {
    const val KEYS_URL = "https://platform.claude.com/settings/keys"
    private const val PREFS = "newtermux_api"
    private const val KEY_ALIAS = "newtermux_api_key"
    private const val P_KEY = "key_enc"
    private const val P_MONTHLY = "monthly_credit"
    private const val P_DAY = "credit_day"
    private const val P_LEFT = "left_at_start"
    private const val P_START = "start_ms"
    private const val P_SPENT = "spent"

    /** True while Claude is set to pay with the API key (read from the settings file; refreshed by [refresh]). */
    var apiMode by mutableStateOf(false)
        private set
    /** Spent since [P_START] and the credit then: what the Usage window shows. */
    var spent by mutableStateOf(0.0)
        private set
    var leftAtStart by mutableStateOf(200.0)
        private set
    var monthly by mutableStateOf(200.0)
        private set
    var hasKey by mutableStateOf(false)
        private set

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** The Ubuntu set-up's root folder, when Claude runs there (proot-distro login <name>); null otherwise. */
    fun rootfs(ctx: Context): File? {
        val cmd = LookSettings.claudeCommand(ctx)
        if (!LookSettings.isProotCommand(cmd)) return null
        val name = Regex("""proot-distro\s+login\s+(\S+)""").find(cmd)?.groupValues?.get(1) ?: "ubuntu"
        val base = File(TermuxConstants.TERMUX_PREFIX_DIR_PATH, "var/lib/proot-distro")
        return listOf(File(base, "containers/$name/rootfs"), File(base, "installed-rootfs/$name")).firstOrNull { it.isDirectory }
    }

    private fun settingsFile(root: File) = File(root, "etc/claude-code/managed-settings.json")
    private fun keyFile(root: File) = File(root, "root/.config/anthropic/apikey")
    private const val HELPER = "cat /root/.config/anthropic/apikey"

    fun refresh(ctx: Context) {
        val root = rootfs(ctx)
        apiMode = root != null && runCatching {
            JSONObject(settingsFile(root).readText()).optString("apiKeyHelper").isNotEmpty()
        }.getOrDefault(false)
        val p = prefs(ctx)
        // A key a manual set-up left (API mode on, the file there): taken over, so Plan / API can switch it.
        if (!p.contains(P_KEY) && root != null && apiMode) {
            runCatching { keyFile(root).readText().trim() }.getOrNull()?.takeIf { it.startsWith("sk-") }?.let { saveKey(ctx, it) }
        }
        hasKey = p.contains(P_KEY)
        monthly = p.getFloat(P_MONTHLY, 200f).toDouble()
        rollMonth(ctx)
    }

    // ---------------------------------------------------------------- the key

    private fun secret(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        return gen.generateKey()
    }

    fun saveKey(ctx: Context, key: String) {
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, secret()) }
        val enc = c.iv + c.doFinal(key.trim().toByteArray())
        prefs(ctx).edit().putString(P_KEY, Base64.encodeToString(enc, Base64.NO_WRAP)).apply()
        hasKey = true
        // In API mode the file follows the new key at once.
        if (apiMode) rootfs(ctx)?.let { writeKeyFile(it, key.trim()) }
    }

    private fun loadKey(ctx: Context): String? = runCatching {
        val raw = Base64.decode(prefs(ctx).getString(P_KEY, null) ?: return null, Base64.NO_WRAP)
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, secret(), GCMParameterSpec(128, raw, 0, 12)) }
        String(c.doFinal(raw, 12, raw.size - 12))
    }.getOrNull()

    /** "…a1b2": the key's last characters, to tell keys apart without showing one. */
    fun keyHint(ctx: Context): String = loadKey(ctx)?.takeLast(4)?.let { "…$it" } ?: ""

    fun removeKey(ctx: Context) {
        if (apiMode) setApiMode(ctx, false)
        prefs(ctx).edit().remove(P_KEY).apply()
        hasKey = false
    }

    private fun writeKeyFile(root: File, key: String) {
        val f = keyFile(root)
        f.parentFile?.mkdirs()
        f.writeText(key + "\n")
        f.setReadable(false, false); f.setReadable(true, true)
        f.setWritable(false, false); f.setWritable(true, true)
    }

    /**
     * Plan or API credits. Writes or removes the managed setting (keeping any other managed settings) and the key file,
     * then ends the chats' Claude processes so the next message starts them on the new choice. Null on success, else why not.
     */
    fun setApiMode(ctx: Context, api: Boolean): String? {
        val root = rootfs(ctx) ?: return "API credits work with Claude in the Ubuntu set-up (proot-distro)."
        val sf = settingsFile(root)
        val json = runCatching { JSONObject(sf.readText()) }.getOrDefault(JSONObject())
        if (api) {
            val key = loadKey(ctx) ?: return "Set up an API key first."
            writeKeyFile(root, key)
            json.put("apiKeyHelper", HELPER)
            sf.parentFile?.mkdirs()
            sf.writeText(json.toString(2) + "\n")
        } else {
            json.remove("apiKeyHelper")
            if (json.length() == 0) sf.delete() else sf.writeText(json.toString(2) + "\n")
            keyFile(root).delete()
        }
        apiMode = api
        ChatManager.chats.forEach { if (it.isRunnerAlive()) it.stopClaude() }
        return null
    }

    // ---------------------------------------------------------------- spending

    /** A reply's cost increase made with the API key ([ChatSession] passes it on). */
    fun addSpend(ctx: Context, usd: Double) {
        if (usd <= 0.0) return
        rollMonth(ctx)
        val p = prefs(ctx)
        val now = p.getFloat(P_SPENT, 0f) + usd.toFloat()
        p.edit().putFloat(P_SPENT, now).apply()
        spent = now.toDouble()
    }

    /** What is left: the credit at the start of the count, less what was spent since. */
    fun left(): Double = (leftAtStart - spent).coerceAtLeast(0.0)

    /** The credit the user sees on the billing page now ([left]) and the monthly amount with the day it renews. */
    fun setCredit(ctx: Context, leftNow: Double, monthlyCredit: Double, day: Int) {
        prefs(ctx).edit().putFloat(P_LEFT, leftNow.toFloat()).putLong(P_START, System.currentTimeMillis())
            .putFloat(P_SPENT, 0f).putFloat(P_MONTHLY, monthlyCredit.toFloat()).putInt(P_DAY, day.coerceIn(1, 28)).apply()
        leftAtStart = leftNow; spent = 0.0; monthly = monthlyCredit
    }

    fun creditDay(ctx: Context): Int = prefs(ctx).getInt(P_DAY, Calendar.getInstance().get(Calendar.DAY_OF_MONTH).coerceAtMost(28))

    /** On the credit's renewal day the count starts again from the monthly amount. */
    private fun rollMonth(ctx: Context) {
        val p = prefs(ctx)
        if (!p.contains(P_START)) {
            p.edit().putLong(P_START, System.currentTimeMillis()).putFloat(P_LEFT, p.getFloat(P_MONTHLY, 200f)).apply()
        }
        val start = p.getLong(P_START, System.currentTimeMillis())
        val renew = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, creditDay(ctx)); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            if (timeInMillis > System.currentTimeMillis()) add(Calendar.MONTH, -1)
        }.timeInMillis
        if (start < renew) {
            p.edit().putLong(P_START, renew).putFloat(P_LEFT, p.getFloat(P_MONTHLY, 200f)).putFloat(P_SPENT, 0f).apply()
        }
        leftAtStart = p.getFloat(P_LEFT, 200f).toDouble()
        spent = p.getFloat(P_SPENT, 0f).toDouble()
    }

    // ---------------------------------------------------------------- checking a key

    /** One tiny request with [key]: null when it works, else what went wrong. Blocking (network). */
    fun test(key: String): String? {
        fun call(bearer: Boolean): Pair<Int, String> {
            val c = java.net.URL("https://api.anthropic.com/v1/messages").openConnection() as java.net.HttpURLConnection
            c.requestMethod = "POST"
            c.connectTimeout = 15000; c.readTimeout = 30000
            c.doOutput = true
            c.setRequestProperty("content-type", "application/json")
            c.setRequestProperty("anthropic-version", "2023-06-01")
            if (bearer) c.setRequestProperty("authorization", "Bearer ${key.trim()}") else c.setRequestProperty("x-api-key", key.trim())
            c.outputStream.use {
                it.write("""{"model":"claude-haiku-5-5","max_tokens":1,"messages":[{"role":"user","content":"hi"}]}""".toByteArray())
            }
            val code = c.responseCode
            val body = runCatching { (if (code < 400) c.inputStream else c.errorStream)?.bufferedReader()?.readText() }.getOrNull() ?: ""
            return code to body
        }
        return runCatching {
            var (code, body) = call(false)
            if (code == 401) call(true).let { code = it.first; body = it.second }
            when {
                code in 200..299 -> null
                code == 401 -> "The key was not accepted."
                code == 400 && body.contains("credit", true) -> "The key works, but the account has no API credit left."
                else -> runCatching { JSONObject(body).getJSONObject("error").getString("message") }.getOrNull() ?: "Error $code"
            }
        }.getOrElse { "No connection: ${it.message}" }
    }
}
