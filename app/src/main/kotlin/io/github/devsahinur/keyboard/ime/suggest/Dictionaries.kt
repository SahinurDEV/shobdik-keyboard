package io.github.devsahinur.keyboard.ime.suggest

import android.content.Context
import io.github.devsahinur.keyboard.bangla.WordList
import java.io.File
import java.util.concurrent.Executors

/**
 * Word lists for suggestions, and what the keyboard learns from you.
 *
 * Everything learned lives in two plain files in the app's private storage:
 * `user_words_<lang>.tsv` (word, times used) and `phonetic_choices.tsv`
 * (what you typed, what you picked). Nothing is sent anywhere. Backup and
 * "clear learned words" in the app read and delete exactly these files.
 */
class Dictionaries private constructor(private val context: Context) {

    private val lists = HashMap<String, WordList>()
    val choices = HashMap<String, String>()
    private val io = Executors.newSingleThreadExecutor()
    @Volatile private var dirty = false

    init { loadChoices() }

    fun words(lang: String): WordList = lists.getOrPut(lang) {
        val builtIn = runCatching {
            context.assets.open("dict/$lang.txt").bufferedReader().use { WordList.parse(it.readText()) }
        }.getOrDefault(emptyList())
        WordList(builtIn).also { it.setUserWords(readTsv(userFile(lang)).mapValues { (_, v) -> v.toIntOrNull() ?: 1 }) }
    }

    fun learnWord(lang: String, word: String) {
        if (word.length < 2 || word.length > 40) return
        words(lang).learn(word)
        dirty = true
    }

    fun rememberChoice(raw: String, chosen: String) {
        if (raw.isBlank()) return
        choices[raw] = chosen
        dirty = true
    }

    /** Writes learned data to disk off the main thread, if anything changed. */
    fun save() {
        if (!dirty) return
        dirty = false
        val snapshot = lists.mapValues { it.value.userWords() }
        val choiceSnapshot = HashMap(choices)
        io.execute {
            snapshot.forEach { (lang, words) -> writeTsv(userFile(lang), words.mapValues { it.value.toString() }) }
            writeTsv(choicesFile(), choiceSnapshot)
        }
    }

    /** Writes learned data now, on this thread (for backups). */
    fun saveBlocking() {
        lists.forEach { (lang, list) -> writeTsv(userFile(lang), list.userWords().mapValues { it.value.toString() }) }
        writeTsv(choicesFile(), HashMap(choices))
        dirty = false
    }

    /** Forget everything learned. Built-in word lists stay. */
    fun clearLearned() {
        lists.values.forEach { it.setUserWords(emptyMap()) }
        choices.clear()
        io.execute {
            context.filesDir.listFiles { f -> f.name.startsWith("user_words_") }?.forEach { it.delete() }
            choicesFile().delete()
        }
    }

    fun reload() {
        lists.clear()
        choices.clear()
        loadChoices()
    }

    private fun loadChoices() { choices.putAll(readTsv(choicesFile())) }

    private fun userFile(lang: String) = File(context.filesDir, "user_words_$lang.tsv")
    private fun choicesFile() = File(context.filesDir, "phonetic_choices.tsv")

    companion object {
        @Volatile private var instance: Dictionaries? = null
        fun get(context: Context): Dictionaries =
            instance ?: synchronized(this) { instance ?: Dictionaries(context.applicationContext).also { instance = it } }

        fun readTsv(f: File): Map<String, String> {
            if (!f.exists()) return emptyMap()
            return runCatching {
                f.readLines().mapNotNull { line ->
                    val tab = line.indexOf('\t')
                    if (tab <= 0) null else line.substring(0, tab) to line.substring(tab + 1)
                }.toMap()
            }.getOrDefault(emptyMap())
        }

        fun writeTsv(f: File, map: Map<String, String>) {
            val tmp = File(f.parentFile, f.name + ".tmp")
            tmp.writeText(map.entries.joinToString("\n") { "${it.key}\t${it.value}" })
            tmp.renameTo(f)
        }
    }
}
