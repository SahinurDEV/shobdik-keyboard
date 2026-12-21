package io.github.devsahinur.keyboard.settings

import android.content.Context
import io.github.devsahinur.keyboard.ime.suggest.Dictionaries
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * One JSON file holding everything you set up: settings, edited layouts, your themes,
 * learned words and phonetic choices. Used for backup files you save yourself,
 * and for profiles kept on the phone. Nothing here touches the network.
 */
object Backup {
    /** Kept from the app's first name so older backup files still load. */
    private const val FORMAT = "typenova-backup"
    private const val VERSION = 1

    fun export(context: Context, includeLearned: Boolean = true): JSONObject {
        val prefs = Prefs(context)
        val settings = JSONObject()
        prefs.sp.all.forEach { (k, v) ->
            when (v) {
                is Boolean -> settings.put(k, JSONObject().put("b", v))
                is Int -> settings.put(k, JSONObject().put("i", v))
                is Long -> settings.put(k, JSONObject().put("l", v))
                is Float -> settings.put(k, JSONObject().put("f", v.toDouble()))
                is String -> settings.put(k, JSONObject().put("s", v))
            }
        }
        val layouts = JSONObject()
        File(context.filesDir, "layouts").listFiles { f -> f.extension == "json" }?.forEach {
            runCatching { layouts.put(it.nameWithoutExtension, JSONObject(it.readText())) }
        }
        val themes = runCatching { JSONArray(File(context.filesDir, "themes.json").readText()) }.getOrDefault(JSONArray())
        val out = JSONObject()
            .put("format", FORMAT)
            .put("version", VERSION)
            .put("created", System.currentTimeMillis())
            .put("settings", settings)
            .put("layouts", layouts)
            .put("themes", themes)
        if (includeLearned) {
            val dicts = Dictionaries.get(context)
            dicts.saveBlocking()
            val words = JSONObject()
            context.filesDir.listFiles { f -> f.name.startsWith("user_words_") }?.forEach { f ->
                val lang = f.nameWithoutExtension.removePrefix("user_words_")
                words.put(lang, JSONObject(Dictionaries.readTsv(f) as Map<*, *>))
            }
            out.put("learnedWords", words)
            val next = JSONObject()
            context.filesDir.listFiles { f -> f.name.startsWith("next_words_") }?.forEach { f ->
                next.put(f.nameWithoutExtension.removePrefix("next_words_"), f.readText())
            }
            out.put("nextWords", next)
            out.put("phoneticChoices", JSONObject(HashMap(dicts.choices) as Map<*, *>))
        }
        return out
    }

    /** Replaces the current setup with [json]. Throws if the file is not a backup from this app. */
    fun import(context: Context, json: JSONObject) {
        require(json.optString("format") == FORMAT) { "Not a Shobdik backup" }
        val prefs = Prefs(context)
        val settings = json.optJSONObject("settings") ?: JSONObject()
        prefs.sp.edit().apply {
            clear()
            settings.keys().forEach { k ->
                val o = settings.getJSONObject(k)
                when {
                    o.has("b") -> putBoolean(k, o.getBoolean("b"))
                    o.has("i") -> putInt(k, o.getInt("i"))
                    o.has("l") -> putLong(k, o.getLong("l"))
                    o.has("f") -> putFloat(k, o.getDouble("f").toFloat())
                    o.has("s") -> putString(k, o.getString("s"))
                }
            }
        }.apply()

        val dir = File(context.filesDir, "layouts").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        json.optJSONObject("layouts")?.let { l ->
            l.keys().forEach { id -> File(dir, "${id.filter { it.isLetterOrDigit() || it == '_' }}.json").writeText(l.getJSONObject(id).toString(2)) }
        }
        File(context.filesDir, "themes.json").writeText((json.optJSONArray("themes") ?: JSONArray()).toString(2))

        json.optJSONObject("learnedWords")?.let { w ->
            w.keys().forEach { lang ->
                val o = w.getJSONObject(lang)
                Dictionaries.writeTsv(File(context.filesDir, "user_words_$lang.tsv"), o.keys().asSequence().associateWith { o.getString(it) })
            }
        }
        json.optJSONObject("nextWords")?.let { n ->
            n.keys().forEach { lang ->
                val safe = lang.filter { it.isLetterOrDigit() }
                if (safe.isNotEmpty()) Dictionaries.writeText(File(context.filesDir, "next_words_$safe.tsv"), n.getString(lang))
            }
        }
        json.optJSONObject("phoneticChoices")?.let { c ->
            Dictionaries.writeTsv(File(context.filesDir, "phonetic_choices.tsv"), c.keys().asSequence().associateWith { c.getString(it) })
        }
        Dictionaries.get(context).reload()
    }

    /** Back to a fresh install: settings, layouts, themes, learned words and profiles. */
    fun resetAll(context: Context) {
        Prefs(context).sp.edit().clear().putBoolean("onboarding_done", true).apply()
        File(context.filesDir, "layouts").listFiles()?.forEach { it.delete() }
        File(context.filesDir, "themes.json").delete()
        io.github.devsahinur.keyboard.ime.clip.ClipboardStore.get(context).clearAll()
        profileDir(context).listFiles()?.forEach { it.delete() }
        Dictionaries.get(context).clearLearned()
    }

    // ---- profiles: named setups kept on the phone ----

    private fun profileDir(context: Context) = File(context.filesDir, "profiles").apply { mkdirs() }

    fun profiles(context: Context): List<String> =
        profileDir(context).listFiles { f -> f.extension == "json" }?.map { it.nameWithoutExtension }?.sorted().orEmpty()

    fun saveProfile(context: Context, name: String) {
        val safe = name.trim().replace(Regex("[/\\\\:*?\"<>|]"), "_").take(40).ifEmpty { return }
        File(profileDir(context), "$safe.json").writeText(export(context, includeLearned = false).toString())
    }

    /** Applies a profile's settings, layouts and themes. Learned words are kept. */
    fun applyProfile(context: Context, name: String) {
        val json = JSONObject(File(profileDir(context), "$name.json").readText())
        val keepLearned = export(context, includeLearned = true)
        json.put("learnedWords", keepLearned.optJSONObject("learnedWords"))
        json.put("phoneticChoices", keepLearned.optJSONObject("phoneticChoices"))
        import(context, json)
    }

    fun deleteProfile(context: Context, name: String) {
        File(profileDir(context), "$name.json").delete()
    }
}
