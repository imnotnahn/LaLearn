package com.example.learning.data

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.text.Normalizer
import java.util.concurrent.ConcurrentHashMap

class VocabDatabase(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }
    private val strokeCache = ConcurrentHashMap<Char, HanziStrokeData>()
    private val levelWordsCache = ConcurrentHashMap<Int, List<Word>>()

    @Volatile
    private var cachedLevelCounts: Map<Pair<Lang, Int>, Int>? = null

    @Volatile
    private var db: SQLiteDatabase? = null

    private fun open(): SQLiteDatabase {
        db?.let { if (it.isOpen) return it }
        synchronized(this) {
            db?.let { if (it.isOpen) return it }
            val target = context.getDatabasePath(DB_NAME)
            val versionFile = File(target.parentFile, "$DB_NAME.ver")
            val installedVersion = runCatching { versionFile.readText().trim().toInt() }.getOrDefault(0)
            if (!target.exists() || installedVersion != DB_VERSION) {
                target.parentFile?.mkdirs()
                val tmp = File(target.parentFile, "$DB_NAME.tmp")
                context.assets.open(DB_NAME).use { input ->
                    FileOutputStream(tmp).use { output -> input.copyTo(output) }
                }
                if (target.exists()) target.delete()
                tmp.renameTo(target)
                versionFile.writeText(DB_VERSION.toString())
            }
            val opened = SQLiteDatabase.openDatabase(
                target.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY,
            )
            db = opened
            return opened
        }
    }

    suspend fun getWordById(id: Long): Word? = withContext(Dispatchers.IO) {
        open().rawQuery("SELECT $WORD_COLS FROM word WHERE id = ? LIMIT 1", arrayOf(id.toString())).use { c ->
            if (c.moveToFirst()) c.toWord() else null
        }
    }

    suspend fun getWordsByIds(ids: List<Long>): List<Word> = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext emptyList()
        val result = ArrayList<Word>(ids.size)
        ids.chunked(400).forEach { chunk ->
            val placeholders = chunk.joinToString(",") { "?" }
            val args = chunk.map { it.toString() }.toTypedArray()
            open().rawQuery("SELECT $WORD_COLS FROM word WHERE id IN ($placeholders)", args).use { c ->
                while (c.moveToNext()) result.add(c.toWord())
            }
        }
        val byId = result.associateBy { it.id }
        ids.mapNotNull { byId[it] }
    }

    fun peekWordsForLevel(level: Int): List<Word>? = levelWordsCache[level]

    fun peekLevelCounts(): Map<Pair<Lang, Int>, Int>? = cachedLevelCounts

    fun peekHanziStrokes(chars: List<Char>): Map<Char, HanziStrokeData> {
        if (chars.isEmpty()) return emptyMap()
        val out = LinkedHashMap<Char, HanziStrokeData>(chars.size)
        for (ch in chars) {
            strokeCache[ch]?.let { out[ch] = it }
        }
        return out
    }

    suspend fun getWordsForLevel(lang: Lang, level: Int, limit: Int = 6000, offset: Int = 0): List<Word> =
        withContext(Dispatchers.IO) {
            if (offset == 0 && limit >= 6000) {
                levelWordsCache[level]?.let { return@withContext it }
            }
            val out = mutableListOf<Word>()
            open().rawQuery(
                "SELECT $WORD_COLS FROM word WHERE lang = ? AND level = ? ORDER BY ord ASC LIMIT ? OFFSET ?",
                arrayOf(lang.code, level.toString(), limit.toString(), offset.toString()),
            ).use { c ->
                while (c.moveToNext()) out.add(c.toWord())
            }
            if (offset == 0 && limit >= 6000) {
                levelWordsCache[level] = out
            }
            out
        }

    suspend fun getLevelCounts(): Map<Pair<Lang, Int>, Int> = withContext(Dispatchers.IO) {
        cachedLevelCounts?.let { return@withContext it }
        val out = mutableMapOf<Pair<Lang, Int>, Int>()
        open().rawQuery("SELECT lang, level, COUNT(*) FROM word GROUP BY lang, level", null).use { c ->
            while (c.moveToNext()) {
                out[Lang.fromCode(c.getString(0)) to c.getInt(1)] = c.getInt(2)
            }
        }
        cachedLevelCounts = out
        out
    }

    suspend fun getNewWordsForLevel(lang: Lang, level: Int, excludeIds: Set<Long>, limit: Int): List<Word> =
        withContext(Dispatchers.IO) {
            val out = mutableListOf<Word>()
            open().rawQuery(
                "SELECT $WORD_COLS FROM word WHERE lang = ? AND level = ? AND quiz = 1 ORDER BY ord ASC",
                arrayOf(lang.code, level.toString()),
            ).use { c ->
                while (c.moveToNext() && out.size < limit) {
                    val id = c.getLong(0)
                    if (id !in excludeIds) out.add(c.toWord())
                }
            }
            out
        }

    suspend fun getDistractors(
        target: Word,
        count: Int = 3,
        avoidSameReading: Boolean = false,
    ): List<Word> = withContext(Dispatchers.IO) {
        val out = mutableListOf<Word>()
        val usedMeanings = mutableSetOf(target.meaning.trim().lowercase())
        val targetReading = target.reading.trim().lowercase()
        val mainPos = target.pos.substringBefore(',')
        val sql = if (mainPos.isNotEmpty()) {
            "SELECT $WORD_COLS FROM word WHERE level = ? AND id != ? AND quiz = 1 AND pos LIKE ? ORDER BY RANDOM() LIMIT ?"
        } else {
            "SELECT $WORD_COLS FROM word WHERE level = ? AND id != ? AND quiz = 1 ORDER BY RANDOM() LIMIT ?"
        }
        val fetchLimit = count * 4
        val args = if (mainPos.isNotEmpty()) {
            arrayOf(target.level.toString(), target.id.toString(), "$mainPos%", fetchLimit.toString())
        } else {
            arrayOf(target.level.toString(), target.id.toString(), fetchLimit.toString())
        }
        fun accepts(w: Word): Boolean {
            if (out.any { it.id == w.id }) return false
            if (avoidSameReading && w.reading.trim().lowercase() == targetReading) return false
            return usedMeanings.add(w.meaning.trim().lowercase())
        }
        open().rawQuery(sql, args).use { c ->
            while (c.moveToNext() && out.size < count) {
                val w = c.toWord()
                if (accepts(w)) out.add(w)
            }
        }
        if (out.size < count) {
            open().rawQuery(
                "SELECT $WORD_COLS FROM word WHERE level = ? AND id != ? AND quiz = 1 ORDER BY RANDOM() LIMIT ?",
                arrayOf(target.level.toString(), target.id.toString(), (count * 5).toString()),
            ).use { c ->
                while (c.moveToNext() && out.size < count) {
                    val w = c.toWord()
                    if (accepts(w)) out.add(w)
                }
            }
        }
        out
    }

    suspend fun search(query: String, levelFilter: Int? = null, limit: Int = 80): List<Word> =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) return@withContext emptyList()
            val folded = foldQuery(trimmed)
            val out = LinkedHashMap<Long, Word>()
            val levelClause = if (levelFilter != null) "AND level = ?" else ""

            val likeArgs = buildList {
                add("$trimmed%")
                add("$folded%")
                if (levelFilter != null) add(levelFilter.toString())
                add(limit.toString())
            }.toTypedArray()
            open().rawQuery(
                "SELECT $WORD_COLS FROM word WHERE (headword LIKE ? OR s_read LIKE ?) $levelClause ORDER BY level ASC, ord ASC LIMIT ?",
                likeArgs,
            ).use { c ->
                while (c.moveToNext()) {
                    val w = c.toWord()
                    out[w.id] = w
                }
            }

            val tokens = folded.split(' ').filter { it.isNotBlank() }.map { t ->
                t.replace(Regex("[^\\p{L}\\p{N}]"), "")
            }.filter { it.isNotEmpty() }

            if (tokens.isNotEmpty() && out.size < limit) {
                val ftsQuery = tokens.joinToString(" ") { "$it*" }
                val ftsArgs = buildList {
                    add(ftsQuery)
                    if (levelFilter != null) add(levelFilter.toString())
                    add(limit.toString())
                }.toTypedArray()
                runCatching {
                    open().rawQuery(
                        """
                        SELECT $WORD_COLS_ALIASED FROM word_fts f
                        JOIN word w ON w.id = f.docid
                        WHERE word_fts MATCH ? ${if (levelFilter != null) "AND w.level = ?" else ""}
                        ORDER BY w.level ASC, w.ord ASC
                        LIMIT ?
                        """.trimIndent(),
                        ftsArgs,
                    ).use { c ->
                        while (c.moveToNext() && out.size < limit) {
                            val w = c.toWord()
                            out.putIfAbsent(w.id, w)
                        }
                    }
                }
            }

            if (out.size < 15) {
                val subArgs = buildList {
                    add("%$trimmed%")
                    if (levelFilter != null) add(levelFilter.toString())
                    add((limit - out.size).toString())
                }.toTypedArray()
                open().rawQuery(
                    "SELECT $WORD_COLS FROM word WHERE headword LIKE ? $levelClause ORDER BY level ASC, ord ASC LIMIT ?",
                    subArgs,
                ).use { c ->
                    while (c.moveToNext() && out.size < limit) {
                        val w = c.toWord()
                        out.putIfAbsent(w.id, w)
                    }
                }
            }
            out.values.toList()
        }

    suspend fun getWordOfTheDay(daySeed: Long): Word? = withContext(Dispatchers.IO) {
        val count = open().rawQuery(
            "SELECT COUNT(*) FROM word WHERE quiz = 1 AND level <= 3",
            null,
        ).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }
        if (count == 0) return@withContext null
        val offset = ((daySeed % count) + count) % count
        open().rawQuery(
            "SELECT $WORD_COLS FROM word WHERE quiz = 1 AND level <= 3 LIMIT 1 OFFSET ?",
            arrayOf(offset.toString()),
        ).use { c -> if (c.moveToFirst()) c.toWord() else null }
    }

    suspend fun getHanziStrokes(ch: Char): HanziStrokeData? = withContext(Dispatchers.IO) {
        strokeCache[ch]?.let { return@withContext it }
        open().rawQuery(
            "SELECT ch, strokes, medians FROM hanzi WHERE ch = ? LIMIT 1",
            arrayOf(ch.toString()),
        ).use { c ->
            if (!c.moveToFirst()) return@withContext null
            val strokes = json.decodeFromString<List<String>>(c.getString(1))
            val medians = json.decodeFromString<List<List<List<Float>>>>(c.getString(2))
            HanziStrokeData(c.getString(0), strokes, medians).also { strokeCache[ch] = it }
        }
    }

    suspend fun getHanziStrokesBatch(chars: List<Char>): Map<Char, HanziStrokeData> = withContext(Dispatchers.IO) {
        if (chars.isEmpty()) return@withContext emptyMap()
        val distinct = chars.distinct()
        val missing = distinct.filter { !strokeCache.containsKey(it) }
        if (missing.isNotEmpty()) {
            val placeholders = missing.joinToString(",") { "?" }
            val args = missing.map { it.toString() }.toTypedArray()
            open().rawQuery(
                "SELECT ch, strokes, medians FROM hanzi WHERE ch IN ($placeholders)",
                args,
            ).use { c ->
                while (c.moveToNext()) {
                    val chStr = c.getString(0)
                    val ch = chStr.firstOrNull() ?: continue
                    val strokes = json.decodeFromString<List<String>>(c.getString(1))
                    val medians = json.decodeFromString<List<List<List<Float>>>>(c.getString(2))
                    strokeCache[ch] = HanziStrokeData(chStr, strokes, medians)
                }
            }
        }
        val out = LinkedHashMap<Char, HanziStrokeData>(distinct.size)
        for (ch in distinct) {
            strokeCache[ch]?.let { out[ch] = it }
        }
        out
    }

    private fun Cursor.toWord() = Word(
        id = getLong(0),
        uid = getString(1),
        lang = Lang.fromCode(getString(2)),
        level = getInt(3),
        ord = getInt(4),
        headword = getString(5),
        reading = getString(6),
        roman = getString(7),
        pos = getString(8),
        meaning = getString(9),
        meaningEn = getString(10),
        topic = getString(11),
        detailJson = getString(12),
        quizSafe = getInt(13) == 1,
        freq = getInt(14),
    )

    companion object {
        const val DB_NAME = "vocab.db"
        const val DB_VERSION = 5

        private const val WORD_COLS =
            "id, uid, lang, level, ord, headword, reading, roman, pos, meaning, meaning_en, topic, detail, quiz, freq"
        private const val WORD_COLS_ALIASED =
            "w.id, w.uid, w.lang, w.level, w.ord, w.headword, w.reading, w.roman, w.pos, w.meaning, w.meaning_en, w.topic, w.detail, w.quiz, w.freq"

        fun foldQuery(input: String): String {
            val replaced = input.replace('đ', 'd').replace('Đ', 'd')
            val nfd = Normalizer.normalize(replaced, Normalizer.Form.NFD)
            return nfd.replace(Regex("\\p{Mn}+"), "").lowercase().replace(Regex("\\s+"), " ").trim()
        }
    }
}
