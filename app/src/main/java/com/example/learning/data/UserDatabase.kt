package com.example.learning.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "card")
data class CardEntity(
    @PrimaryKey val wordId: Long,
    val lang: String,
    val level: Int,
    val state: Int = STATE_NEW,
    val stability: Double = 0.0,
    val difficulty: Double = 5.0,
    val dueAt: Long = 0L,
    val lastReviewAt: Long = 0L,
    val reps: Int = 0,
    val lapses: Int = 0,
    val starred: Boolean = false,
) {
    val isMastered: Boolean get() = state == STATE_REVIEW && stability >= 21.0

    companion object {
        const val STATE_NEW = 0
        const val STATE_LEARNING = 1
        const val STATE_REVIEW = 2
        const val STATE_RELEARNING = 3
    }
}

@Serializable
@Entity(tableName = "review_log")
data class ReviewLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val wordId: Long,
    val lang: String,
    val rating: Int,
    val mode: String,
    val reviewedAt: Long,
    val elapsedMs: Int,
)

@Serializable
@Entity(tableName = "daily_stat")
data class DailyStatEntity(
    @PrimaryKey val dateKey: String,
    val xp: Int = 0,
    val newLearned: Int = 0,
    val reviewed: Int = 0,
    val correct: Int = 0,
    val seconds: Int = 0,
    val freezeUsed: Boolean = false,
)

@Serializable
@Entity(tableName = "word_note")
data class WordNoteEntity(
    @PrimaryKey val wordId: Long,
    val note: String = "",
    val flaggedWrong: Boolean = false,
    val updatedAt: Long = 0L,
)

@Serializable
@Entity(tableName = "achievement")
data class AchievementEntity(
    @PrimaryKey val id: String,
    val unlockedAt: Long,
)

@Dao
interface UserDao {
    @Query("SELECT * FROM card")
    fun observeAllCards(): Flow<List<CardEntity>>

    @Query("SELECT * FROM card")
    suspend fun getAllCards(): List<CardEntity>

    @Query("SELECT * FROM card WHERE wordId = :wordId LIMIT 1")
    suspend fun getCard(wordId: Long): CardEntity?

    @Query("SELECT * FROM card WHERE state != 0 AND dueAt <= :now ORDER BY dueAt ASC LIMIT :limit")
    suspend fun getDueCards(now: Long, limit: Int = 50): List<CardEntity>

    @Query("SELECT * FROM card WHERE lang = :lang AND level = :level AND state != 0 AND dueAt <= :now ORDER BY dueAt ASC LIMIT :limit")
    suspend fun getDueCardsForLevel(lang: String, level: Int, now: Long, limit: Int = 50): List<CardEntity>

    @Query("SELECT * FROM card WHERE lapses >= 2 ORDER BY lapses DESC, lastReviewAt ASC LIMIT :limit")
    suspend fun getMistakeCards(limit: Int = 50): List<CardEntity>

    @Query("SELECT * FROM card WHERE starred = 1 ORDER BY lastReviewAt DESC")
    fun observeStarredCards(): Flow<List<CardEntity>>

    @Upsert
    suspend fun upsertCard(card: CardEntity)

    @Upsert
    suspend fun upsertCards(cards: List<CardEntity>)

    @Query("INSERT INTO review_log (wordId, lang, rating, mode, reviewedAt, elapsedMs) VALUES (:wordId, :lang, :rating, :mode, :reviewedAt, :elapsedMs)")
    suspend fun insertReviewLog(
        wordId: Long,
        lang: String,
        rating: Int,
        mode: String,
        reviewedAt: Long,
        elapsedMs: Int,
    )

    @Query("SELECT * FROM review_log WHERE reviewedAt >= :since ORDER BY reviewedAt DESC")
    suspend fun getReviewLogsSince(since: Long): List<ReviewLogEntity>

    @Query("SELECT COUNT(*) FROM review_log")
    fun observeTotalReviews(): Flow<Int>

    @Query("SELECT * FROM daily_stat ORDER BY dateKey ASC")
    fun observeAllDailyStats(): Flow<List<DailyStatEntity>>

    @Query("SELECT * FROM daily_stat ORDER BY dateKey ASC")
    suspend fun getAllDailyStats(): List<DailyStatEntity>

    @Query("SELECT * FROM daily_stat WHERE dateKey = :dateKey LIMIT 1")
    suspend fun getDailyStat(dateKey: String): DailyStatEntity?

    @Upsert
    suspend fun upsertDailyStat(stat: DailyStatEntity)

    @Upsert
    suspend fun upsertDailyStats(stats: List<DailyStatEntity>)

    @Query("SELECT * FROM word_note WHERE wordId = :wordId LIMIT 1")
    suspend fun getWordNote(wordId: Long): WordNoteEntity?

    @Query("SELECT * FROM word_note")
    suspend fun getAllWordNotes(): List<WordNoteEntity>

    @Query("SELECT * FROM word_note WHERE flaggedWrong = 1")
    suspend fun getFlaggedNotes(): List<WordNoteEntity>

    @Upsert
    suspend fun upsertWordNote(note: WordNoteEntity)

    @Upsert
    suspend fun upsertWordNotes(notes: List<WordNoteEntity>)

    @Query("SELECT * FROM achievement ORDER BY unlockedAt DESC")
    fun observeAchievements(): Flow<List<AchievementEntity>>

    @Query("SELECT * FROM achievement")
    suspend fun getAchievements(): List<AchievementEntity>

    @Upsert
    suspend fun upsertAchievements(items: List<AchievementEntity>)
}

@Database(
    entities = [
        CardEntity::class,
        ReviewLogEntity::class,
        DailyStatEntity::class,
        WordNoteEntity::class,
        AchievementEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class UserDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao

    companion object {
        fun create(context: Context): UserDatabase =
            Room.databaseBuilder(context, UserDatabase::class.java, "user_progress.db")
                .fallbackToDestructiveMigration(false)
                .build()
    }
}
