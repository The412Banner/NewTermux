package com.newtermux.chat

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.newtermux.look.LookSettings
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import java.util.concurrent.Executors
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec

/** Which AI runs a chat. */
enum class AiProvider(val key: String, val label: String) {
    CLAUDE("claude", "Claude Subscription"),
    CLAUDE_GATEWAY("claude_gateway", "Claude Code via FreeLLMAPI"),
    FREELLM_AUTO("freellm_auto", "FreeLLMAPI Auto"),
    FREELLM_MODEL("freellm_model", "FreeLLMAPI Model Selection");

    /** True when the chat runs through the Claude Code runner (with its tools), not plain chat. */
    val runner: Boolean get() = this == CLAUDE || this == CLAUDE_GATEWAY

    companion object {
        fun from(key: String?): AiProvider = entries.firstOrNull { it.key == key } ?: CLAUDE
    }
}

enum class ProviderState { CONNECTED, CONNECTING, DISCONNECTED, NOT_CONFIGURED }

data class FreeLlmModel(val id: String, val name: String, val provider: String, val status: String) {
    val ready: Boolean get() = status.equals("ready", true) || status.isBlank()
    val label: String get() = if (provider.isNotBlank() && !name.contains(provider, true)) "$name ($provider)" else name
}

/** Settings and network calls for non-Claude providers. Claude stays on the existing runner. */
object ChatProviders {
    const val KEY_PROVIDER = "chat_provider"
    const val KEY_FREELLM_URL = "freellm_url"
    const val KEY_FREELLM_KEY = "freellm_key_enc"
    const val KEY_FREELLM_MODEL = "freellm_model"
    const val KEY_FREELLM_AUTO = "freellm_auto_route"

    /** FreeLLMAPI server default (npm/Docker/Termux install). The desktop app uses 31415. */
    const val DEFAULT_URL = "http://127.0.0.1:3001"
    val AUTO_ROUTES = listOf("auto", "auto:smart", "auto:fast", "auto:reliable", "auto:balanced", "auto:codin")

    var models by mutableStateOf<List<FreeLlmModel>>(emptyList())
        private set
    var state by mutableStateOf(ProviderState.NOT_CONFIGURED)
        private set
    var statusText by mutableStateOf("Not configured")
        private set
    var lastError by mutableStateOf("")
        private set

    private val io = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    fun provider(ctx: Context): AiProvider = AiProvider.from(LookSettings.prefs(ctx).getString(KEY_PROVIDER, AiProvider.CLAUDE.key))
    fun setProvider(ctx: Context, p: AiProvider) = LookSettings.prefs(ctx).edit().putString(KEY_PROVIDER, p.key).apply()

    /** Gateway origin without a trailing /v1 (Claude Code and our calls add the path themselves). */
    fun baseUrl(ctx: Context): String = (LookSettings.prefs(ctx).getString(KEY_FREELLM_URL, DEFAULT_URL) ?: DEFAULT_URL)
        .trim().trimEnd('/').removeSuffix("/v1").trimEnd('/').ifEmpty { DEFAULT_URL }
    fun setBaseUrl(ctx: Context, v: String) = LookSettings.prefs(ctx).edit().putString(KEY_FREELLM_URL, v.trim().trimEnd('/')).apply()

    fun model(ctx: Context): String = LookSettings.prefs(ctx).getString(KEY_FREELLM_MODEL, "") ?: ""
    fun setModel(ctx: Context, v: String) = LookSettings.prefs(ctx).edit().putString(KEY_FREELLM_MODEL, v).apply()

    fun autoRoute(ctx: Context): String = (LookSettings.prefs(ctx).getString(KEY_FREELLM_AUTO, "auto") ?: "auto").ifBlank { "auto" }
    fun setAutoRoute(ctx: Context, v: String) = LookSettings.prefs(ctx).edit().putString(KEY_FREELLM_AUTO, v).apply()

    fun hasKey(ctx: Context): Boolean = !LookSettings.prefs(ctx).getString(KEY_FREELLM_KEY, "").isNullOrBlank()
    fun clearKey(ctx: Context) = LookSettings.prefs(ctx).edit().remove(KEY_FREELLM_KEY).apply()

    fun setApiKey(ctx: Context, plain: String) {
        val enc = encrypt(plain) ?: plain
        LookSettings.prefs(ctx).edit().putString(KEY_FREELLM_KEY, enc).apply()
    }

    fun apiKey(ctx: Context): String {
        val stored = LookSettings.prefs(ctx).getString(KEY_FREELLM_KEY, "") ?: ""
        if (stored.isBlank()) return ""
        return decrypt(stored) ?: stored
    }

    fun effectiveModel(ctx: Context, provider: AiProvider, sessionModel: String): String = when (provider) {
        AiProvider.CLAUDE, AiProvider.CLAUDE_GATEWAY -> ""
        AiProvider.FREELLM_AUTO -> autoRoute(ctx)
        AiProvider.FREELLM_MODEL -> sessionModel.ifBlank { model(ctx) }.ifBlank { autoRoute(ctx) }
    }

    fun refreshState(ctx: Context) {
        val p = provider(ctx)
        if (p == AiProvider.CLAUDE) { state = ProviderState.CONNECTED; statusText = "Claude"; return }
        if (baseUrl(ctx).isBlank()) { state = ProviderState.NOT_CONFIGURED; statusText = "Not configured"; return }
        state = ProviderState.DISCONNECTED; statusText = "Not checked"
    }

    fun testConnection(ctx: Context, onDone: (Boolean, String) -> Unit = { _, _ -> }) {
        val url = baseUrl(ctx)
        if (url.isBlank()) { state = ProviderState.NOT_CONFIGURED; statusText = "Not configured"; onMain { onDone(false, "Missing gateway URL") }; return }
        state = ProviderState.CONNECTING; statusText = "Connecting"
        io.execute {
            val result = runCatching {
                val conn = open(ctx, "$url/v1/models?execution_status=ready", "GET")
                val code = conn.responseCode
                val body = readBody(conn)
                if (code in 200..299) { parseModels(body); true to "Connected (${models.size} models)" }
                else true to "Connected (HTTP $code)"
            }.getOrElse {
                runCatching {
                    val h = open(ctx, "$url/health", "GET")
                    val code = h.responseCode; readBody(h)
                    if (code in 200..499) true to "Connected (HTTP $code)" else false to "HTTP $code"
                }.getOrElse { e -> false to (e.message ?: "Cannot connect") }
            }
            main.post {
                if (result.first) { state = ProviderState.CONNECTED; statusText = "Connected"; lastError = "" }
                else { state = ProviderState.DISCONNECTED; statusText = "Disconnected"; lastError = result.second }
                onDone(result.first, result.second)
            }
        }
    }

    fun loadModels(ctx: Context, onDone: (Boolean, String) -> Unit = { _, _ -> }) {
        val url = baseUrl(ctx)
        if (url.isBlank()) { onMain { onDone(false, "Missing gateway URL") }; return }
        io.execute {
            val result = runCatching {
                var conn = open(ctx, "$url/v1/models?execution_status=ready", "GET")
                var code = conn.responseCode
                var body = readBody(conn)
                if (code !in 200..299) { conn = open(ctx, "$url/v1/models", "GET"); code = conn.responseCode; body = readBody(conn) }
                if (code !in 200..299) return@runCatching false to "HTTP $code"
                parseModels(body)
                true to "${models.size} models"
            }.getOrElse { e -> false to (e.message ?: "Cannot load models") }
            main.post {
                if (result.first) { if (state != ProviderState.CONNECTED) { state = ProviderState.CONNECTED; statusText = "Connected" }; lastError = "" }
                else { lastError = result.second; if (state == ProviderState.CONNECTING) state = ProviderState.DISCONNECTED }
                onDone(result.first, result.second)
            }
        }
    }

    private fun parseModels(body: String) {
        val out = ArrayList<FreeLlmModel>()
        runCatching {
            val root = JSONObject(body)
            val arr = root.optJSONArray("data") ?: root.optJSONArray("models") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id", o.optString("name"))
                if (id.isBlank()) continue
                val status = o.optString("execution_status", o.optString("status", ""))
                val provider = o.optString("owned_by", o.optString("provider", ""))
                val name = o.optString("name", id)
                out.add(FreeLlmModel(id, name, provider, status))
            }
        }
        if (out.isNotEmpty() || body.trim().startsWith("{")) models = out
    }

    fun sendChat(
        ctx: Context,
        provider: AiProvider,
        sessionModel: String,
        messages: List<Pair<String, String>>,
        onDelta: (String) -> Unit,
        onDone: (String?) -> Unit,
    ) {
        val url = baseUrl(ctx)
        val model = effectiveModel(ctx, provider, sessionModel)
        if (url.isBlank()) { onMain { onDone("Missing FreeLLMAPI URL") }; return }
        if (model.isBlank()) { onMain { onDone("No model selected") }; return }
        io.execute {
            val err = runCatching {
                val body = JSONObject().apply {
                    put("model", model)
                    put("stream", true)
                    val arr = JSONArray()
                    messages.forEach { (role, text) -> arr.put(JSONObject().put("role", role).put("content", text)) }
                    put("messages", arr)
                }.toString()
                val conn = open(ctx, "$url/v1/chat/completions", "POST")
                conn.setRequestProperty("Content-Type", "application/json")
                conn.doOutput = true
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                if (code !in 200..299) {
                    val errBody = readBody(conn)
                    return@runCatching "HTTP $code: ${extractApiError(errBody).take(300)}"
                }
                val ctype = (conn.contentType ?: "").lowercase()
                if (ctype.contains("text/event-stream") || ctype.contains("stream")) streamSse(conn, onDelta)
                else {
                    val text = readBody(conn)
                    val content = extractCompletion(text)
                    if (content.isNotEmpty()) main.post { onDelta(content) }
                }
                null
            }.getOrElse { e -> e.message ?: "Request failed" }
            main.post { onDone(err) }
        }
    }

    private fun streamSse(conn: HttpURLConnection, onDelta: (String) -> Unit) {
        BufferedReader(conn.inputStream.reader(Charsets.UTF_8)).use { br ->
            var line: String?
            while (br.readLine().also { line = it } != null) {
                val l = line ?: break
                if (!l.startsWith("data:")) continue
                val data = l.removePrefix("data:").trim()
                if (data.isEmpty() || data == "[DONE]") continue
                val delta = runCatching {
                    val o = JSONObject(data)
                    val c0 = o.optJSONArray("choices")?.optJSONObject(0)
                    val deltaObj = c0?.optJSONObject("delta")
                    deltaObj?.optString("content", "")?.ifEmpty { c0?.optJSONObject("message")?.optString("content", "") ?: "" } ?: ""
                }.getOrDefault("")
                if (delta.isNotEmpty()) main.post { onDelta(delta) }
            }
        }
    }

    private fun extractCompletion(body: String): String = runCatching {
        val o = JSONObject(body)
        val c0 = o.optJSONArray("choices")?.optJSONObject(0)
        c0?.optJSONObject("message")?.optString("content") ?: c0?.optString("text") ?: ""
    }.getOrDefault("")

    private fun extractApiError(body: String): String = runCatching {
        val o = JSONObject(body)
        o.optJSONObject("error")?.optString("message") ?: body
    }.getOrDefault(body)

    private fun open(ctx: Context, url: String, method: String): HttpURLConnection {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.requestMethod = method
        conn.connectTimeout = 15000
        conn.readTimeout = 120000
        conn.setRequestProperty("Accept", "application/json")
        val key = apiKey(ctx)
        if (key.isNotBlank()) conn.setRequestProperty("Authorization", "Bearer $key")
        return conn
    }

    private fun readBody(conn: HttpURLConnection): String = runCatching {
        val stream = if (conn.responseCode in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
        stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    }.getOrDefault("")

    private fun onMain(block: () -> Unit) { if (Looper.myLooper() == Looper.getMainLooper()) block() else main.post(block) }

    private const val KS_ALIAS = "newtermux_freellm_key"

    private fun encrypt(plain: String): String? = runCatching {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        val ct = Base64.encodeToString(cipher.doFinal(plain.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
        "v1:$iv:$ct"
    }.getOrNull()

    private fun decrypt(value: String): String? {
        if (!value.startsWith("v1:")) return null
        return runCatching {
            val parts = value.split(":", limit = 3)
            if (parts.size != 3) return null
            val iv = Base64.decode(parts[1], Base64.NO_WRAP)
            val ct = Base64.decode(parts[2], Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getSecretKey() ?: return null, GCMParameterSpec(128, iv))
            String(cipher.doFinal(ct), Charsets.UTF_8)
        }.getOrNull()
    }

    private fun getSecretKey(): javax.crypto.SecretKey? = runCatching {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(KS_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
    }.getOrNull()

    private fun getOrCreateSecretKey(): javax.crypto.SecretKey {
        getSecretKey()?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(KeyGenParameterSpec.Builder(KS_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build())
        return gen.generateKey()
    }

    private fun q(s: String) = "'" + s.replace("'", "'\\''") + "'"

    /**
     * Shell prefix that points Claude Code at the FreeLLMAPI gateway (its Anthropic Messages API).
     * Claude Code keeps its tools and the chat's history (--resume); only the model behind it changes.
     */
    fun gatewayEnvPrefix(ctx: Context): String {
        val token = apiKey(ctx).ifBlank { "freellmapi" }
        return "env -u ANTHROPIC_API_KEY ANTHROPIC_BASE_URL=" + q(baseUrl(ctx)) +
            " ANTHROPIC_AUTH_TOKEN=" + q(token) +
            " CLAUDE_CODE_AUTO_MODE_SERVER=0 CLAUDE_CODE_DISABLE_NONESSENTIAL_TRAFFIC=1 "
    }

    /** True when Claude's result clearly means a subscription/rate/usage limit. */
    fun isClaudeLimitMessage(msg: String): Boolean {
        val m = msg.lowercase()
        if (m.isBlank()) return false
        val hit = listOf("hit your limit", "usage limit", "rate limit", "rate_limit", "quota", "out of credits", "insufficient quota")
        val plan = listOf("subscription", "plan limit", "messages limit", "message limit", "capacity")
        return hit.any { m.contains(it) } || (m.contains("limit") && (m.contains("claude") || m.contains("subscription") || m.contains("plan") || plan.any { p -> m.contains(p) }))
    }

    fun notReadyReason(ctx: Context, provider: AiProvider): String? {
        if (provider == AiProvider.CLAUDE) return "No fallback provider selected"
        if (baseUrl(ctx).isBlank()) return "FreeLLMAPI URL is not set"
        if (provider == AiProvider.CLAUDE_GATEWAY) return null
        val model = effectiveModel(ctx, provider, if (provider == AiProvider.FREELLM_AUTO) "" else model(ctx))
        if (model.isBlank()) return "No FreeLLMAPI model selected"
        return null
    }
}
