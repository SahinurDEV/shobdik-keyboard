package io.github.devsahinur.keyboard.ime.suggest

import android.content.Context
import io.github.devsahinur.keyboard.bangla.NextWordModel
import io.github.devsahinur.keyboard.bangla.WordList
import java.io.File
import java.util.concurrent.Executors

/**
 * Word lists for suggestions, and what the keyboard learns from you.
 *
 * Everything learned lives in plain files in the app's private storage:
 * `user_words_<lang>.tsv` (word, times used), `next_words_<lang>.tsv` (word, the word
 * that followed it, times) and `phonetic_choices.tsv` (what you typed, what you picked). Nothing is sent anywhere. Backup and
 * "clear learned words" in the app read and delete exactly these files.
 */
class Dictionaries private constructor(private val context: Context) {

    private val lists = HashMap<String, WordList>()
    val choices = HashMap<String, String>()
    private val io = Executors.newSingleThreadExecutor()
    @Volatile private var dirty = false

    /** word -> (next word -> times), learned from what the user typed. */
    private val nextWords = HashMap<String, HashMap<String, HashMap<String, Int>>>()

    private val blocked: Set<String>
    private val blockedPrefixes: List<String>

    init {
        loadChoices()
        val lines = runCatching {
            context.assets.open("dict/blocked.txt").bufferedReader().use { WordList.parse(it.readText()) }
        }.getOrDefault(emptyList())
        blocked = lines.filter { !it.endsWith("*") }.map { it.lowercase() }.toHashSet()
        blockedPrefixes = lines.filter { it.endsWith("*") }.map { it.dropLast(1).lowercase() }
    }

    /** True for words that "Hide offensive words" keeps out of suggestions. */
    fun isBlocked(word: String): Boolean {
        val w = word.lowercase()
        return w in blocked || blockedPrefixes.any { w.startsWith(it) }
    }

    /** Loads the word lists in the background so the first key press does not wait for them. */
    fun preload(vararg langs: String) {
        io.execute { langs.forEach { words(it); nextMap(it); model(it) } }
    }

    private val models = HashMap<String, NextWordModel?>()

    /**
     * The built-in next-word model for [lang] (`dict/<lang>.ngram`), or null if there is none.
     * It is read once into native memory, outside the Java heap.
     */
    @Synchronized
    fun model(lang: String): NextWordModel? = models.getOrPut(lang) {
        runCatching {
            val bytes = context.assets.open("dict/$lang.ngram").use { it.readBytes() }
            val buf = java.nio.ByteBuffer.allocateDirect(bytes.size).put(bytes)
            buf.flip()
            NextWordModel(buf)
        }.getOrNull()
    }

    @Synchronized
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

    @Synchronized
    private fun nextMap(lang: String): HashMap<String, HashMap<String, Int>> = nextWords.getOrPut(lang) {
        val m = HashMap<String, HashMap<String, Int>>()
        val f = nextFile(lang)
        if (f.exists()) runCatching {
            f.forEachLine { line ->
                val p = line.split('\t')
                if (p.size == 3) m.getOrPut(p[0]) { HashMap() }[p[1]] = p[2].toIntOrNull() ?: 1
            }
        }
        m
    }

    /** Remembers that [next] followed [prev]. */
    fun learnNext(lang: String, prev: String, next: String) {
        if (prev.isEmpty() || next.isEmpty() || prev.length > 40 || next.length > 40) return
        val key = if (lang == "en") prev.lowercase() else prev
        val m = nextMap(lang).getOrPut(key) { HashMap() }
        m[next] = (m[next] ?: 0) + 1
        // Keep each word's list short: drop the least used.
        if (m.size > 12) m.minByOrNull { it.value }?.let { m.remove(it.key) }
        dirty = true
    }

    /**
     * What may come next: words the user typed after [previous]'s last word first, then the
     * built-in model's guesses. [fromStart]: the words begin a sentence.
     */
    fun predict(lang: String, previous: List<String>, fromStart: Boolean, limit: Int = 16): List<String> {
        val mine = previous.lastOrNull()?.let { nextFor(lang, it, limit = 3) }.orEmpty()
        val model = model(lang)?.predict(previous, fromStart, limit).orEmpty()
        return (mine + model).distinctBy { NextWordModel.key(it) }.take(limit)
    }

    /** Words the user has typed after [prev], most used first. */
    fun nextFor(lang: String, prev: String, limit: Int = 3): List<String> {
        val key = if (lang == "en") prev.lowercase() else prev
        return nextMap(lang)[key]?.entries?.sortedByDescending { it.value }?.take(limit)?.map { it.key }.orEmpty()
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
        val nextSnapshot = nextWords.mapValues { (_, m) -> nextLines(m) }
        io.execute {
            snapshot.forEach { (lang, words) -> writeTsv(userFile(lang), words.mapValues { it.value.toString() }) }
            writeTsv(choicesFile(), choiceSnapshot)
            nextSnapshot.forEach { (lang, text) -> writeText(nextFile(lang), text) }
        }
    }

    /** Writes learned data now, on this thread (for backups). */
    fun saveBlocking() {
        lists.forEach { (lang, list) -> writeTsv(userFile(lang), list.userWords().mapValues { it.value.toString() }) }
        writeTsv(choicesFile(), HashMap(choices))
        nextWords.forEach { (lang, m) -> writeText(nextFile(lang), nextLines(m)) }
        dirty = false
    }

    private fun nextLines(m: Map<String, Map<String, Int>>): String =
        m.entries.joinToString("\n") { (a, nexts) -> nexts.entries.joinToString("\n") { "$a\t${it.key}\t${it.value}" } }

    /** Forget everything learned. Built-in word lists stay. */
    fun clearLearned() {
        lists.values.forEach { it.setUserWords(emptyMap()) }
        choices.clear()
        nextWords.clear()
        io.execute {
            context.filesDir.listFiles { f -> f.name.startsWith("user_words_") || f.name.startsWith("next_words_") }?.forEach { it.delete() }
            choicesFile().delete()
        }
    }

    fun reload() {
        lists.clear()
        nextWords.clear()
        choices.clear()
        loadChoices()
    }

    private fun loadChoices() { choices.putAll(readTsv(choicesFile())) }

    private fun userFile(lang: String) = File(context.filesDir, "user_words_$lang.tsv")
    private fun choicesFile() = File(context.filesDir, "phonetic_choices.tsv")
    private fun nextFile(lang: String) = File(context.filesDir, "next_words_$lang.tsv")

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

        fun writeTsv(f: File, map: Map<String, String>) =
            writeText(f, map.entries.joinToString("\n") { "${it.key}\t${it.value}" })

        fun writeText(f: File, text: String) {
            val tmp = File(f.parentFile, f.name + ".tmp")
            tmp.writeText(text)
            tmp.renameTo(f)
        }
    }
}
