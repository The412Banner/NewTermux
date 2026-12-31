package com.newtermux.features

import android.content.Context
import com.termux.shared.settings.properties.SharedProperties
import com.termux.shared.termux.TermuxConstants
import com.termux.shared.termux.extrakeys.ExtraKeysConstants
import com.termux.shared.termux.extrakeys.ExtraKeysInfo
import com.termux.shared.termux.extrakeys.ExtraKeysView
import com.termux.shared.termux.settings.properties.TermuxPropertyConstants
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File

/**
 * Reads, validates and writes the extra-keys settings in termux.properties for the
 * in-app extra keys editor.
 *
 * The properties file stays the single source of truth: only the `extra-keys`,
 * `extra-keys-style`, `extra-keys-text-all-caps` and `terminal-toolbar-height` entries are
 * replaced, and every other line (comments included) is kept as it is.
 */
object ExtraKeysConfig {

    const val KEY_EXTRA_KEYS = TermuxPropertyConstants.KEY_EXTRA_KEYS
    const val KEY_STYLE = TermuxPropertyConstants.KEY_EXTRA_KEYS_STYLE
    const val KEY_ALL_CAPS = TermuxPropertyConstants.KEY_EXTRA_KEYS_TEXT_ALL_CAPS
    const val KEY_TOOLBAR_HEIGHT = TermuxPropertyConstants.KEY_TERMINAL_TOOLBAR_HEIGHT_SCALE_FACTOR

    const val TOOLBAR_HEIGHT_MIN = TermuxPropertyConstants.IVALUE_TERMINAL_TOOLBAR_HEIGHT_SCALE_FACTOR_MIN
    const val TOOLBAR_HEIGHT_MAX = TermuxPropertyConstants.IVALUE_TERMINAL_TOOLBAR_HEIGHT_SCALE_FACTOR_MAX
    const val TOOLBAR_HEIGHT_DEFAULT = TermuxPropertyConstants.DEFAULT_IVALUE_TERMINAL_TOOLBAR_HEIGHT_SCALE_FACTOR

    val DEFAULT_EXTRA_KEYS: String = TermuxPropertyConstants.DEFAULT_IVALUE_EXTRA_KEYS
    const val DEFAULT_STYLE = "default"

    /** Values accepted by [ExtraKeysInfo.getCharDisplayMapForStyle]. */
    val STYLES = listOf("default", "arrows-only", "arrows-all", "all", "none")

    /** Name shown in the editor for each value of [STYLES]. The file keeps the value itself. */
    val STYLE_NAMES = mapOf(
        "default" to "Default",
        "arrows-only" to "Arrows only",
        "arrows-all" to "All arrows",
        "all" to "All symbols",
        "none" to "None",
    )

    /** Keys whose labels show what a style changes, for the style picker's sample line. */
    private val STYLE_SAMPLE_KEYS = listOf("UP", "LEFT", "ENTER", "TAB", "HOME", "PGUP", "CTRL", "ESC")

    /** Labels of [STYLE_SAMPLE_KEYS] in [style], for example "↑ ← ↲ ↹ HOME PGUP CTRL ESC". */
    fun styleSample(style: String): String {
        @Suppress("UNCHECKED_CAST")
        val map = ExtraKeysInfo.getCharDisplayMapForStyle(style) as Map<String, String>
        return STYLE_SAMPLE_KEYS.joinToString(" ") { map[it] ?: it }
    }

    /** Modifier keys that stay pressed until the next key. */
    val MODIFIER_KEYS = listOf("CTRL", "ALT", "SHIFT", "FN")

    /** Keys handled by the app instead of being sent to the terminal. */
    val ACTION_KEYS = listOf("KEYBOARD", "PASTE", "DRAWER", "SCROLL")

    /** A section of the key picker. */
    data class KeyGroup(val title: String, val keys: List<String>)

    /** The key picker's sections, in order. */
    val KEY_GROUPS = listOf(
        KeyGroup("Navigation", listOf("UP", "DOWN", "LEFT", "RIGHT", "HOME", "END", "PGUP", "PGDN")),
        KeyGroup("Editing", listOf("ESC", "TAB", "ENTER", "SPACE", "BKSP", "DEL", "INS")),
        KeyGroup("Modifiers", MODIFIER_KEYS),
        KeyGroup("App actions", ACTION_KEYS),
        KeyGroup("Function keys", (1..12).map { "F$it" }),
    )

    /** Every named key, in the order shown in the key picker. */
    val NAMED_KEYS: List<String> = KEY_GROUPS.flatMap { it.keys }

    /** Aliases the terminal accepts for key names, for example `ESCAPE` for `ESC`. */
    @Suppress("UNCHECKED_CAST")
    private val ALIASES = ExtraKeysConstants.CONTROL_CHARS_ALIASES as Map<String, String>

    /** The key name [s] stands for (itself or through an alias), or null if it is not a key name. */
    fun keyName(s: String): String? = when {
        s in NAMED_KEYS -> s
        else -> ALIASES[s]?.takeIf { it in NAMED_KEYS }
    }

    /**
     * The key name or alias [s] matches when case is ignored, spelled as the terminal expects
     * (`Bksp` gives `BKSP`). Null when [s] already is a key name or matches none.
     */
    fun keyNameIgnoringCase(s: String): String? {
        if (s.isEmpty() || keyName(s) != null) return null
        return (NAMED_KEYS.asSequence() + ALIASES.keys.asSequence())
            .firstOrNull { it.equals(s, ignoreCase = true) && keyName(it) != null }
    }

    // ---------------------------------------------------------------- what a key does

    enum class PartKind { KEY, MODIFIER, ACTION, TEXT }

    /** One step of what a key does when pressed. [text] is the key name or the literal text. */
    data class Part(val kind: PartKind, val text: String)

    /**
     * What pressing a key with [value] does, following the terminal's rules
     * (TerminalExtraKeys): a key name (or alias) acts as that key, anything else is typed as
     * text. A macro is split on spaces; CTRL/ALT/SHIFT/FN apply to the next part, and text
     * parts are typed with nothing between them, so adjacent text parts are joined here.
     */
    fun describe(value: String, isMacro: Boolean): List<Part> {
        val tokens = if (isMacro) value.split(" ").filter { it.isNotEmpty() } else listOf(value).filter { it.isNotEmpty() }
        val parts = mutableListOf<Part>()
        for (t in tokens) {
            val name = keyName(t)
            val part = when {
                name == null -> Part(PartKind.TEXT, t)
                name in MODIFIER_KEYS -> Part(PartKind.MODIFIER, name)
                name in ACTION_KEYS -> Part(PartKind.ACTION, name)
                else -> Part(PartKind.KEY, name)
            }
            val last = parts.lastOrNull()
            if (part.kind == PartKind.TEXT && last?.kind == PartKind.TEXT) {
                parts[parts.lastIndex] = Part(PartKind.TEXT, last.text + part.text)
            } else {
                parts += part
            }
        }
        return parts
    }

    // ---------------------------------------------------------------- key names typed as text

    /**
     * Macro that types [word] as text, one character per part (`E N T E R`). Single characters
     * are never key names, unlike two-letter splits such as `DN`, which is an alias for DOWN.
     * A space in the word becomes the SPACE key, because a macro can't type a space as text.
     */
    fun textMacro(word: String): String = word.map { if (it == ' ') "SPACE" else it.toString() }.joinToString(" ")

    /** The word a macro made by [textMacro] types, if that word is a key name; otherwise null. */
    fun wordFromTextMacro(macro: String): String? {
        val parts = macro.split(" ").filter { it.isNotEmpty() }
        if (parts.size < 2 || parts.any { it != "SPACE" && it.length != 1 }) return null
        val word = parts.joinToString("") { if (it == "SPACE") " " else it }
        return word.takeIf { keyName(it) != null && textMacro(it) == normalizeMacro(macro) }
    }

    /**
     * Macro with leading and trailing spaces removed and runs of spaces collapsed into one.
     * An empty part does nothing, so this never changes what the macro does. Only spaces are
     * touched: a macro may end with a newline on purpose (`:wq\n`).
     */
    fun normalizeMacro(macro: String): String = macro.split(" ").filter { it.isNotEmpty() }.joinToString(" ")

    /** One key of the layout. Exactly one of [key] and [macro] is set. */
    data class KeySpec(
        val key: String? = null,
        val macro: String? = null,
        val display: String? = null,
        val popup: KeySpec? = null,
        /** Repeat while held; null uses the key's default (see [repeatsByDefault]). */
        val repeat: Boolean? = null,
        /** Milliseconds between repeats; null uses the default, [REPEAT_DELAY_DEFAULT]. */
        val repeatDelay: Int? = null,
    ) {
        /** Text shown on the key chip in the editor. */
        fun label(): String = display ?: key ?: macro ?: "?"

        /** Whether the key repeats while held, with [repeat] unset. */
        fun repeatsByDefault(): Boolean =
            macro == null && key != null &&
                ExtraKeysConstants.PRIMARY_REPETITIVE_KEYS.contains(canonicalKey(key))

        /** Whether the key repeats while held. Modifier keys (CTRL, ALT, ...) never do. */
        fun repeats(): Boolean = if (isModifier()) false else repeat ?: repeatsByDefault()

        /** CTRL, ALT, SHIFT and FN: holding one locks it instead of repeating. */
        fun isModifier(): Boolean = macro == null && key != null && canonicalKey(key) in MODIFIER_KEYS
    }

    /** Default and allowed range of [KeySpec.repeatDelay], in milliseconds, as the terminal uses. */
    const val REPEAT_DELAY_DEFAULT = ExtraKeysView.DEFAULT_LONG_PRESS_REPEAT_DELAY
    val REPEAT_DELAY_RANGE = ExtraKeysView.MIN_LONG_PRESS__REPEAT_DELAY..ExtraKeysView.MAX_LONG_PRESS__REPEAT_DELAY

    /** [key] with an alias (ESCAPE, LT, PAGEUP, ...) replaced by its key name, as the terminal does. */
    private fun canonicalKey(key: String): String = ExtraKeysConstants.CONTROL_CHARS_ALIASES[key] ?: key

    data class Settings(
        val extraKeys: String,
        val style: String,
        val allCaps: Boolean,
        /** `terminal-toolbar-height`, the extra keys toolbar height factor. */
        val toolbarHeight: Float,
        /** True when termux.properties has no `extra-keys` entry and the built-in default is used. */
        val usingDefault: Boolean,
    )

    /** The termux.properties file in use, or the primary path if none exists yet. */
    fun propertiesFile(): File =
        SharedProperties.getPropertiesFileFromList(TermuxConstants.TERMUX_PROPERTIES_FILE_PATHS_LIST, "ExtraKeysConfig")
            ?: TermuxConstants.TERMUX_PROPERTIES_PRIMARY_FILE

    fun load(context: Context): Settings {
        val props = SharedProperties.getPropertiesFromFile(context, propertiesFile(), null)
        val raw = props?.getProperty(KEY_EXTRA_KEYS)?.takeIf { it.isNotBlank() }
        val style = props?.getProperty(KEY_STYLE)?.trim()?.takeIf { it in STYLES } ?: DEFAULT_STYLE
        val allCaps = props?.getProperty(KEY_ALL_CAPS)?.trim()?.lowercase() != "false"
        val height = props?.getProperty(KEY_TOOLBAR_HEIGHT)?.trim()?.toFloatOrNull()
            ?.takeIf { it in TOOLBAR_HEIGHT_MIN..TOOLBAR_HEIGHT_MAX } ?: TOOLBAR_HEIGHT_DEFAULT
        return Settings(raw?.trim() ?: DEFAULT_EXTRA_KEYS, style, allCaps, height, raw == null)
    }

    /**
     * Validates [value] with the same parser the terminal uses.
     * Returns null when valid, otherwise the error message.
     */
    fun validate(value: String, style: String): String? = try {
        val info = ExtraKeysInfo(value, style, ExtraKeysConstants.CONTROL_CHARS_ALIASES)
        if (info.matrix.isEmpty() || info.matrix.all { it.isEmpty() }) "The layout has no keys" else null
    } catch (e: JSONException) {
        e.message ?: "Invalid layout"
    } catch (e: Exception) {
        e.message ?: e.javaClass.simpleName
    }

    /**
     * Checks a single key (with its popup) the way [validate] checks a layout, plus checks the
     * parser does not catch. Returns null when valid, otherwise the error message.
     */
    fun validateKey(spec: KeySpec): String? {
        checkKeyFields(spec, "Key")?.let { return it }
        spec.popup?.let { p -> checkKeyFields(p, "Popup")?.let { return it } }
        return validate(serialize(listOf(listOf(spec))), DEFAULT_STYLE)
    }

    private fun checkKeyFields(spec: KeySpec, what: String): String? = when {
        spec.macro != null && spec.macro.isBlank() -> "$what: the macro is empty"
        spec.macro == null && spec.key.isNullOrEmpty() -> "$what: enter a key name or a character"
        spec.macro == null && spec.key!!.length > 1 && spec.key.contains(' ') ->
            "$what: a key can't contain spaces; use Macro for several keys"
        else -> null
    }

    // ---------------------------------------------------------------- templates

    /**
     * A layout to load into the editor. A built-in template keeps its original name in [origin],
     * so it can be renamed or deleted (see [BuiltInChanges]) and later restored.
     */
    data class Template(val name: String, val value: String, val builtIn: Boolean, val origin: String? = null)

    /** Layouts from the examples in the default termux.properties, plus the NewTermux default. */
    val BUILT_IN_TEMPLATES: List<Template> = listOf(
        Template("NewTermux default", DEFAULT_EXTRA_KEYS, true),
        Template("Single row", "[[ESC, TAB, CTRL, ALT, {key: '-', popup: '|'}, DOWN, UP]]", true),
        Template(
            "Two rows",
            "[['ESC','/','-','HOME','UP','END','PGUP'], ['TAB','CTRL','ALT','LEFT','DOWN','RIGHT','PGDN']]",
            true,
        ),
        Template(
            "tmux popups",
            """[[
              {key: ESC, popup: {macro: "CTRL f d", display: "tmux exit"}},
              {key: CTRL, popup: {macro: "CTRL f BKSP", display: "tmux ←"}},
              {key: ALT, popup: {macro: "CTRL f TAB", display: "tmux →"}},
              {key: TAB, popup: {macro: "ALT a", display: A-a}},
              {key: LEFT, popup: HOME},
              {key: DOWN, popup: PGDN},
              {key: UP, popup: PGUP},
              {key: RIGHT, popup: END},
              {macro: "ALT j", display: A-j, popup: {macro: "ALT g", display: A-g}},
              {key: KEYBOARD, popup: {macro: "CTRL d", display: exit}}
            ]]""".trimIndent(),
            true,
        ),
        Template(
            "Vim navigation",
            """[
              [
                {key: ESC, popup: {macro: ":q\n", display: "QuickExit"}},
                {key: '/', popup: '\\'},
                {key: '-', popup: '_'},
                {key: HOME, popup: {macro: "CTRL HOME", display: "Top"}},
                {key: UP, popup: {macro: "CTRL UP", display: "UP"}},
                {key: END, popup: {macro: "CTRL END", display: "End"}},
                {key: ":", popup: ";"},
                {key: "(", popup: "{"}
              ],
              [
                {key: TAB, popup: {macro: ":wq\n", display: "Write And Exit"}},
                {key: CTRL, popup: {macro: ":w\n", display: "Write"}},
                ALT,
                {key: LEFT, popup: {macro: "CTRL LEFT", display: "Left"}},
                {key: DOWN, popup: {macro: "CTRL DOWN", display: "Bottom"}},
                {key: RIGHT, popup: {macro: "CTRL RIGHT", display: "Right"}},
                {key: "#", popup: "$"},
                {key: ")", popup: "}"}
              ]
            ]""".trimIndent(),
            true,
        ),
    )

    /**
     * `~/.termux/extra-keys-templates.json`: `{"templates": [{name, value}], "builtIn": {renamed, hidden}}`.
     * It is in the home folder, so the app's Backup (a tar of home) includes it.
     */
    val TEMPLATES_FILE = File(TermuxConstants.TERMUX_DATA_HOME_DIR, "extra-keys-templates.json")

    /** The user's renames ([renamed], original name to new name) and deletions of built-in templates. */
    data class BuiltInChanges(val renamed: Map<String, String> = emptyMap(), val hidden: Set<String> = emptySet()) {
        val isEmpty: Boolean get() = renamed.isEmpty() && hidden.isEmpty()
    }

    /** The built-in templates with [changes] applied: renamed ones get their new name, deleted ones are left out. */
    fun builtInTemplates(changes: BuiltInChanges): List<Template> =
        BUILT_IN_TEMPLATES.filter { it.name !in changes.hidden }.map {
            it.copy(name = changes.renamed[it.name] ?: it.name, origin = it.name)
        }

    /** [damaged] is true when the file could not be read in full; it is then backed up before the next write. */
    private data class TemplateStore(val templates: List<Template>, val builtIn: BuiltInChanges, val damaged: Boolean = false)

    /** Reads the entries one by one: an entry without a name or value is skipped, a repeated name keeps the first one.
     * The second value is true when anything was skipped. */
    private fun parseTemplates(arr: JSONArray?): Pair<List<Template>, Boolean> {
        if (arr == null) return emptyList<Template>() to false
        val seen = HashSet<String>()
        val out = ArrayList<Template>()
        var skipped = false
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i)
            val name = o?.optString("name", "").orEmpty()
            val value = o?.optString("value", "").orEmpty()
            if (name.isBlank() || value.isBlank() || !seen.add(name)) { skipped = true; continue }
            out += Template(name, value, false)
        }
        return out to skipped
    }

    private fun parseBuiltInChanges(o: JSONObject?): BuiltInChanges {
        if (o == null) return BuiltInChanges()
        val renamed = o.optJSONObject("renamed")?.let { r ->
            r.keys().asSequence().mapNotNull { k -> r.optString(k, "").takeIf { it.isNotBlank() }?.let { k to it } }.toMap()
        } ?: emptyMap()
        val hidden = o.optJSONArray("hidden")?.let { h ->
            (0 until h.length()).mapNotNull { h.optString(it, "").takeIf { s -> s.isNotBlank() } }.toSet()
        } ?: emptySet()
        return BuiltInChanges(renamed, hidden)
    }

    /** The templates file with any symlink resolved, so saving keeps the link. */
    private fun templatesFile(): File = try { TEMPLATES_FILE.canonicalFile } catch (e: Exception) { TEMPLATES_FILE }

    /** Reads the templates file; a missing file means no custom templates and no changes. */
    private fun readStore(): TemplateStore {
        val file = templatesFile()
        if (!file.isFile) return TemplateStore(emptyList(), BuiltInChanges())
        return try {
            val o = JSONObject(file.readText())
            val (templates, skipped) = parseTemplates(o.optJSONArray("templates"))
            TemplateStore(templates, parseBuiltInChanges(o.optJSONObject("builtIn")), damaged = skipped)
        } catch (e: Exception) {
            TemplateStore(emptyList(), BuiltInChanges(), damaged = true)
        }
    }

    /**
     * Writes the file through a temporary file, so a failed write never leaves half a file. The old file
     * is first copied to `.bak`; when it was [TemplateStore.damaged], to `.damaged` as well, which later
     * saves do not overwrite, so the entries that could not be read are never lost.
     */
    private fun writeStore(store: TemplateStore): Boolean = try {
        val arr = JSONArray()
        store.templates.filter { !it.builtIn }.forEach { arr.put(JSONObject().put("name", it.name).put("value", it.value)) }
        val o = JSONObject()
            .put("templates", arr)
            .put("builtIn", JSONObject().put("renamed", JSONObject(store.builtIn.renamed)).put("hidden", JSONArray(store.builtIn.hidden.toList())))
        val file = templatesFile()
        file.parentFile?.mkdirs()
        if (file.isFile) {
            file.copyTo(File(file.path + ".bak"), overwrite = true)
            val damagedCopy = File(file.path + ".damaged")
            if (store.damaged && !damagedCopy.exists()) file.copyTo(damagedCopy)
        }
        val tmp = File(file.path + ".tmp")
        tmp.writeText(o.toString(2) + "\n")
        tmp.renameTo(file)
    } catch (e: Exception) {
        false
    }

    fun loadBuiltInChanges(): BuiltInChanges = readStore().builtIn

    fun saveBuiltInChanges(changes: BuiltInChanges) {
        writeStore(readStore().copy(builtIn = changes))
    }

    /** Templates the user saved, oldest first. */
    fun loadUserTemplates(): List<Template> = readStore().templates

    fun saveUserTemplates(templates: List<Template>) {
        writeStore(readStore().copy(templates = templates))
    }

    // ---------------------------------------------------------------- parse / serialize

    /** Parses an `extra-keys` value into rows of keys. Throws [JSONException] if invalid. */
    fun parse(value: String): List<List<KeySpec>> {
        val rows = JSONArray(value)
        return (0 until rows.length()).map { r ->
            val row = rows.getJSONArray(r)
            (0 until row.length()).map { c -> parseKey(row.get(c)) }
        }
    }

    private fun parseKey(obj: Any): KeySpec = when (obj) {
        is String -> KeySpec(key = obj)
        is JSONObject -> KeySpec(
            key = obj.optStringOrNull("key"),
            macro = obj.optStringOrNull("macro"),
            display = obj.optStringOrNull("display"),
            popup = if (obj.has("popup")) parseKey(obj.get("popup")) else null,
            repeat = when (obj.opt("repeat")?.toString()) { "true" -> true; "false" -> false; else -> null },
            repeatDelay = obj.opt("repeatDelay")?.toString()?.trim()?.toIntOrNull(),
        )
        else -> throw JSONException("A key must be a string or an object, got: $obj")
    }

    private fun JSONObject.optStringOrNull(name: String): String? =
        if (has(name) && !isNull(name)) get(name).toString() else null

    /**
     * [value] with every macro cleaned by [normalizeMacro]. It is returned unchanged when no
     * macro needed cleaning, so the Raw tab's own formatting is kept; otherwise it is
     * re-serialized. A value that does not parse is returned unchanged for validation to report.
     */
    fun normalizeLayout(value: String): String {
        val rows = try { parse(value) } catch (e: JSONException) { return value }
        val cleaned = rows.map { row -> row.map { normalizeKey(it) } }
        return if (cleaned == rows) value else serialize(cleaned)
    }

    private fun normalizeKey(k: KeySpec): KeySpec =
        k.copy(macro = k.macro?.let { normalizeMacro(it) }, popup = k.popup?.let { normalizeKey(it) })

    /** Serializes rows of keys to an `extra-keys` value, one row per line. */
    fun serialize(rows: List<List<KeySpec>>): String =
        rows.joinToString(",\n", prefix = "[\n", postfix = "\n]") { row ->
            "  [" + row.joinToString(", ") { serializeKey(it) } + "]"
        }

    private fun serializeKey(k: KeySpec): String {
        if (k.key != null && k.macro == null && k.display == null && k.popup == null && k.repeat == null && k.repeatDelay == null) return quote(k.key)
        val parts = mutableListOf<String>()
        if (k.macro != null) parts += "macro: " + quote(k.macro) else parts += "key: " + quote(k.key ?: "")
        if (k.display != null) parts += "display: " + quote(k.display)
        if (k.popup != null) parts += "popup: " + serializeKey(k.popup)
        if (k.repeat != null) parts += "repeat: " + k.repeat
        if (k.repeatDelay != null) parts += "repeatDelay: " + k.repeatDelay
        return parts.joinToString(", ", prefix = "{", postfix = "}")
    }

    /** JSON string quoting. Only `"`, `\` and control characters are escaped. */
    private fun quote(s: String): String {
        val sb = StringBuilder("\"")
        for (ch in s) {
            when {
                ch == '"' -> sb.append("\\\"")
                ch == '\\' -> sb.append("\\\\")
                ch == '\n' -> sb.append("\\n")
                ch == '\t' -> sb.append("\\t")
                ch == '\r' -> sb.append("\\r")
                ch < ' ' -> sb.append(String.format("\\u%04x", ch.code))
                else -> sb.append(ch)
            }
        }
        return sb.append('"').toString()
    }

    // ---------------------------------------------------------------- write

    /**
     * Saves the settings to termux.properties. [extraKeys] null removes the entry so the
     * built-in default is used. A copy of the previous file is kept as termux.properties.bak.
     */
    fun save(extraKeys: String?, style: String, allCaps: Boolean, toolbarHeight: Float) {
        // Resolving the path keeps a symlinked termux.properties (dotfiles setups) a link.
        val file = propertiesFile().let { f -> try { f.canonicalFile } catch (e: Exception) { f } }
        val lines = if (file.exists()) file.readText(Charsets.UTF_8).split("\n").toMutableList() else mutableListOf()

        replaceEntry(lines, KEY_EXTRA_KEYS, extraKeys?.let { formatMultiLine(KEY_EXTRA_KEYS, it) })
        replaceEntry(lines, KEY_STYLE, if (style == DEFAULT_STYLE) null else listOf("$KEY_STYLE = $style"))
        replaceEntry(lines, KEY_ALL_CAPS, if (allCaps) null else listOf("$KEY_ALL_CAPS = false"))
        replaceEntry(
            lines,
            KEY_TOOLBAR_HEIGHT,
            if (isDefaultToolbarHeight(toolbarHeight)) null
            else listOf("$KEY_TOOLBAR_HEIGHT = " + formatToolbarHeight(toolbarHeight)),
        )

        file.parentFile?.mkdirs()
        if (file.exists()) file.copyTo(File(file.path + ".bak"), overwrite = true)
        val tmp = File(file.path + ".tmp")
        tmp.writeText(lines.joinToString("\n"), Charsets.UTF_8)
        if (!tmp.renameTo(file)) {
            file.writeText(lines.joinToString("\n"), Charsets.UTF_8)
            tmp.delete()
        }
    }

    fun isDefaultToolbarHeight(h: Float): Boolean = kotlin.math.abs(h - TOOLBAR_HEIGHT_DEFAULT) < 0.05f

    /** One decimal, with a dot whatever the locale (for example `1.2`). */
    fun formatToolbarHeight(h: Float): String = String.format(java.util.Locale.ROOT, "%.1f", h)

    /**
     * Formats `key = value` for a properties file: backslashes are escaped and each line of the
     * value after the first is a continuation line.
     */
    private fun formatMultiLine(key: String, value: String): List<String> {
        val valueLines = value.trim().split("\n").map { escapeProperty(it.trimEnd()) }
        return valueLines.mapIndexed { i, line ->
            val text = if (i == 0) "$key = $line" else line
            if (i < valueLines.lastIndex) "$text \\" else text
        }
    }

    private fun escapeProperty(s: String): String = s.replace("\\", "\\\\")

    /**
     * Replaces every logical entry for [key] in [lines] with [newLines] at the position of the
     * first one, or appends [newLines] if there was none. [newLines] null removes the entry.
     */
    private fun replaceEntry(lines: MutableList<String>, key: String, newLines: List<String>?) {
        val entryStart = Regex("^\\s*" + Regex.escape(key) + "(\\s*[=:]|\\s+|$)")
        var insertAt = -1
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trimStart()
            if (trimmed.startsWith("#") || trimmed.startsWith("!") || !entryStart.containsMatchIn(line)) {
                i = if (isComment(line)) i + 1 else skipLogicalLine(lines, i)
                continue
            }
            val end = skipLogicalLine(lines, i)
            repeat(end - i) { lines.removeAt(i) }
            if (insertAt == -1) insertAt = i
        }
        if (newLines == null) return
        if (insertAt == -1) {
            if (lines.isNotEmpty() && lines.last().isNotBlank()) lines.add("")
            lines.addAll(newLines)
            lines.add("")
        } else {
            lines.addAll(insertAt, newLines)
        }
    }

    private fun isComment(line: String): Boolean {
        val t = line.trimStart()
        return t.startsWith("#") || t.startsWith("!")
    }

    /** Returns the index after the logical line starting at [start] (following `\` continuations). */
    private fun skipLogicalLine(lines: List<String>, start: Int): Int {
        var i = start
        while (i < lines.size && endsWithContinuation(lines[i])) i++
        return minOf(i + 1, lines.size)
    }

    private fun endsWithContinuation(line: String): Boolean {
        var count = 0
        var j = line.length - 1
        while (j >= 0 && line[j] == '\\') { count++; j-- }
        return count % 2 == 1
    }
}
