package com.example.learning.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

enum class Lang(val code: String, val maxLevel: Int) {
    ZH("zh", 7);

    fun levelLabel(level: Int): String = if (level >= 7) "HSK 7–9" else "HSK $level"

    fun shortLevelLabel(level: Int): String = if (level >= 7) "7–9" else "HSK$level"

    companion object {
        fun fromCode(code: String): Lang = ZH
    }
}

enum class StudyMode {
    FLASHCARD,
    CHOICE,
    REVERSE_CHOICE,
    TYPING,
    LISTENING,
    TONE_DRILL,
    MATCHING,
}

data class Word(
    val id: Long,
    val uid: String,
    val lang: Lang,
    val level: Int,
    val ord: Int,
    val headword: String,
    val reading: String,
    val roman: String,
    val pos: String,
    val meaning: String,
    val meaningEn: String,
    val topic: String,
    val detailJson: String,
    val quizSafe: Boolean,
    val freq: Int,
) {
    val levelLabel: String get() = lang.levelLabel(level)

    fun parseDetail(): WordDetail = WordDetail.parse(detailJson)

    fun secondaryQuizHint(maxLength: Int = 56): String {
        val senses = parseDetail().chineseSenses.firstOrNull()?.meaningsVi.orEmpty()
        if (senses.isEmpty()) return ""
        val primaryTokens = meaning.lowercase()
            .split(',', ';', '/')
            .map { it.replace(Regex("\\([^)]*\\)"), "").trim() }
            .filter { it.isNotEmpty() }
            .toSet()

        val picked = mutableListOf<String>()
        val seen = HashSet<String>(primaryTokens)
        for (raw in senses) {
            val cleaned = raw.replace(Regex("\\([^)]*\\)"), " ")
                .replace(Regex("\\s+"), " ")
                .trim(' ', ';', ',', '.')
            if (cleaned.isEmpty() || cleaned.length > 36) continue
            for (part in cleaned.split(';', ',')) {
                val p = part.trim()
                val key = p.lowercase()
                if (p.length < 2 || p.length > 28) continue
                if (key in seen) continue
                if (primaryTokens.any { it == key || (it.length >= 3 && key == it) }) continue
                val candidate = if (picked.isEmpty()) p else "${picked.joinToString(" · ")} · $p"
                if (picked.isNotEmpty() && candidate.length > maxLength) break
                picked.add(p)
                seen.add(key)
                if (picked.size == 3) break
            }
            if (picked.size == 3) break
        }
        return picked.joinToString(" · ")
    }
}

data class ChineseSense(
    val pinyin: String,
    val traditional: String,
    val meanings: List<String>,
    val meaningsVi: List<String> = emptyList(),
    val classifiers: List<String>,
    val kind: String = "",
)

data class WordDetail(
    val chineseSenses: List<ChineseSense> = emptyList(),
    val chineseOthers: List<ChineseSense> = emptyList(),
    val radical: String = "",
    val viSummary: String = "",
    val enSummary: String = "",
) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(raw: String): WordDetail {
            val obj = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull() ?: return WordDetail()
            fun parseSense(o: JsonObject) = ChineseSense(
                pinyin = o["p"]?.jsonPrimitive?.content.orEmpty(),
                traditional = o["t"]?.jsonPrimitive?.content.orEmpty(),
                meanings = o["m"]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty(),
                meaningsVi = o["mv"]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty(),
                classifiers = o["c"]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty(),
                kind = o["k"]?.jsonPrimitive?.content.orEmpty(),
            )
            val primary = obj["s"]?.jsonArray?.map { parseSense(it.jsonObject) }.orEmpty()
            val others = obj["o"]?.jsonArray?.map { parseSense(it.jsonObject) }.orEmpty()
            val rad = obj["r"]?.jsonPrimitive?.content.orEmpty()
            val vi = obj["vi"]?.jsonPrimitive?.content.orEmpty()
            val en = obj["en"]?.jsonPrimitive?.content.orEmpty()
            return WordDetail(
                chineseSenses = primary,
                chineseOthers = others,
                radical = rad,
                viSummary = vi,
                enSummary = en,
            )
        }
    }
}

@Serializable
data class HanziStrokeData(
    val character: String,
    val strokes: List<String>,
    val medians: List<List<List<Float>>>,
)

data class LevelSummary(
    val lang: Lang,
    val level: Int,
    val totalWords: Int,
    val learnedWords: Int,
    val masteredWords: Int,
    val dueWords: Int,
) {
    val masteredFraction: Float
        get() = if (totalWords == 0) 0f else masteredWords.toFloat() / totalWords.toFloat()
}
