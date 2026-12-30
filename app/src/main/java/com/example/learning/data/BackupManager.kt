package com.example.learning.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class BackupPayload(
    val schemaVersion: Int = 1,
    val exportedAt: Long,
    val cards: List<CardEntity>,
    val dailyStats: List<DailyStatEntity>,
    val notes: List<WordNoteEntity>,
    val achievements: List<AchievementEntity>,
)

class BackupManager(
    private val context: Context,
    private val dao: UserDao,
    private val vocab: VocabDatabase,
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    suspend fun exportBackup(uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = BackupPayload(
                exportedAt = System.currentTimeMillis(),
                cards = dao.getAllCards(),
                dailyStats = dao.getAllDailyStats(),
                notes = dao.getAllWordNotes(),
                achievements = dao.getAchievements(),
            )
            val text = json.encodeToString(payload)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(text.toByteArray(Charsets.UTF_8))
            } ?: error("Cannot open destination")
        }
    }

    suspend fun importBackup(uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val text = context.contentResolver.openInputStream(uri)?.use { input ->
                input.bufferedReader(Charsets.UTF_8).readText()
            } ?: error("Cannot open file")
            val payload = json.decodeFromString<BackupPayload>(text)
            dao.upsertCards(payload.cards)
            dao.upsertDailyStats(payload.dailyStats)
            dao.upsertWordNotes(payload.notes)
            dao.upsertAchievements(payload.achievements)
        }
    }

    suspend fun exportFlaggedMeanings(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val flagged = dao.getFlaggedNotes()
            val words = vocab.getWordsByIds(flagged.map { it.wordId }).associateBy { it.id }
            val sb = StringBuilder()
            sb.appendLine("lang,level,headword,reading,current_meaning,user_note")
            for (n in flagged) {
                val w = words[n.wordId] ?: continue
                fun esc(s: String) = "\"${s.replace("\"", "\"\"")}\""
                sb.appendLine(
                    listOf(
                        w.lang.code,
                        w.levelLabel,
                        w.headword,
                        w.reading,
                        w.meaning,
                        n.note,
                    ).joinToString(",") { esc(it) },
                )
            }
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(sb.toString().toByteArray(Charsets.UTF_8))
            } ?: error("Cannot open destination")
            flagged.size
        }
    }
}
