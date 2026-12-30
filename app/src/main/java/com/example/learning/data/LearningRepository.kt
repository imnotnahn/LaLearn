package com.example.learning.data

import com.example.learning.domain.FsrsEngine
import com.example.learning.domain.StreakCalculator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class ReviewOutcome(
    val updatedCard: CardEntity,
    val xpEarned: Int,
    val newlyMastered: Boolean,
    val newlyUnlockedAchievements: List<String>,
)

class LearningRepository(
    val vocab: VocabDatabase,
    val dao: UserDao,
    val prefs: PreferencesRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val allCardsFlow: StateFlow<List<CardEntity>> =
        dao.observeAllCards().stateIn(scope, SharingStarted.Eagerly, emptyList())
    val allDailyStatsFlow: StateFlow<List<DailyStatEntity>> =
        dao.observeAllDailyStats().stateIn(scope, SharingStarted.Eagerly, emptyList())
    val achievementsFlow: StateFlow<List<AchievementEntity>> =
        dao.observeAchievements().stateIn(scope, SharingStarted.Eagerly, emptyList())
    val totalReviewsFlow: StateFlow<Int> =
        dao.observeTotalReviews().stateIn(scope, SharingStarted.Eagerly, 0)
    val starredCardsFlow: StateFlow<List<CardEntity>> =
        dao.observeStarredCards().stateIn(scope, SharingStarted.Eagerly, emptyList())

    @Volatile
    var cachedWordOfDay: Word? = null
        private set

    @Volatile
    private var cachedWordOfDaySeed: Long = -1L

    init {
        scope.launch {
            runCatching {
                vocab.getLevelCounts()
                getWordOfTheDay()
            }
        }
    }

    fun observeAllCards(): StateFlow<List<CardEntity>> = allCardsFlow
    fun observeAllDailyStats(): StateFlow<List<DailyStatEntity>> = allDailyStatsFlow
    fun observeAchievements(): StateFlow<List<AchievementEntity>> = achievementsFlow
    fun observeTotalReviews(): StateFlow<Int> = totalReviewsFlow
    fun observeStarredCards(): StateFlow<List<CardEntity>> = starredCardsFlow

    suspend fun getLevelCounts(): Map<Pair<Lang, Int>, Int> = vocab.getLevelCounts()

    fun observeLevelSummaries(levelCounts: Map<Pair<Lang, Int>, Int>): Flow<List<LevelSummary>> {
        return dao.observeAllCards().combine(prefs.settingsFlow) { cards, _ ->
            val now = System.currentTimeMillis()
            val byKey = cards.groupBy { Lang.fromCode(it.lang) to it.level }
            buildList {
                for (lang in Lang.entries) {
                    for (lvl in 1..lang.maxLevel) {
                        val key = lang to lvl
                        val total = levelCounts[key] ?: 0
                        val list = byKey[key].orEmpty()
                        add(
                            LevelSummary(
                                lang = lang,
                                level = lvl,
                                totalWords = total,
                                learnedWords = list.count { it.state != CardEntity.STATE_NEW },
                                masteredWords = list.count { it.isMastered },
                                dueWords = list.count { it.state != CardEntity.STATE_NEW && it.dueAt <= now },
                            ),
                        )
                    }
                }
            }
        }
    }

    suspend fun buildDueSession(limit: Int = 20, lang: Lang? = null, level: Int? = null): List<Pair<Word, CardEntity>> {
        val now = System.currentTimeMillis()
        val cards = if (lang != null && level != null) {
            dao.getDueCardsForLevel(lang.code, level, now, limit)
        } else {
            dao.getDueCards(now, limit)
        }
        val words = vocab.getWordsByIds(cards.map { it.wordId }).associateBy { it.id }
        return cards.mapNotNull { c -> words[c.wordId]?.let { it to c } }
    }

    suspend fun buildNewSession(lang: Lang, level: Int, limit: Int): List<Pair<Word, CardEntity>> {
        val existingIds = dao.getAllCards()
            .asSequence()
            .filter { it.lang == lang.code && it.level == level && it.state != CardEntity.STATE_NEW }
            .map { it.wordId }
            .toHashSet()
        val words = vocab.getNewWordsForLevel(lang, level, existingIds, limit)
        return words.map { w ->
            val card = dao.getCard(w.id) ?: CardEntity(wordId = w.id, lang = w.lang.code, level = w.level)
            w to card
        }
    }

    suspend fun buildMistakeSession(limit: Int = 15): List<Pair<Word, CardEntity>> {
        val cards = dao.getMistakeCards(limit)
        val words = vocab.getWordsByIds(cards.map { it.wordId }).associateBy { it.id }
        return cards.mapNotNull { c -> words[c.wordId]?.let { it to c } }
    }

    suspend fun recordReview(
        word: Word,
        existingCard: CardEntity,
        rating: Int,
        mode: StudyMode,
        elapsedMs: Int,
    ): ReviewOutcome {
        val now = System.currentTimeMillis()
        val wasNew = existingCard.state == CardEntity.STATE_NEW
        val result = FsrsEngine.review(existingCard, rating, now)
        dao.upsertCard(result.updatedCard)
        dao.insertReviewLog(
            wordId = word.id,
            lang = word.lang.code,
            rating = rating,
            mode = mode.name,
            reviewedAt = now,
            elapsedMs = elapsedMs,
        )

        val isCorrect = rating >= FsrsEngine.RATING_HARD
        val xp = when {
            !isCorrect -> 0
            wasNew -> 5
            else -> 2
        }
        val dateKey = StreakCalculator.studyDateKey()
        val currentStat = dao.getDailyStat(dateKey) ?: DailyStatEntity(dateKey = dateKey)
        dao.upsertDailyStat(
            currentStat.copy(
                xp = currentStat.xp + xp,
                newLearned = currentStat.newLearned + if (wasNew) 1 else 0,
                reviewed = currentStat.reviewed + 1,
                correct = currentStat.correct + if (isCorrect) 1 else 0,
                seconds = currentStat.seconds + (elapsedMs / 1000).coerceIn(1, 120),
            ),
        )

        return ReviewOutcome(
            updatedCard = result.updatedCard,
            xpEarned = xp,
            newlyMastered = result.newlyMastered,
            newlyUnlockedAchievements = emptyList(),
        )
    }

    suspend fun finishSessionAndCheckAchievements(
        cardsCount: Int,
        correctCount: Int,
        sessionXp: Int,
    ): Pair<Int, List<String>> {
        val isPerfect = cardsCount >= 10 && correctCount == cardsCount
        val bonusXp = if (isPerfect) (sessionXp * 0.2).toInt().coerceAtLeast(2) else 0
        if (bonusXp > 0) {
            val dateKey = StreakCalculator.studyDateKey()
            val st = dao.getDailyStat(dateKey) ?: DailyStatEntity(dateKey = dateKey)
            dao.upsertDailyStat(st.copy(xp = st.xp + bonusXp))
        }

        val now = System.currentTimeMillis()
        val existing = dao.getAchievements().map { it.id }.toHashSet()
        val toUnlock = mutableListOf<String>()
        fun check(id: String, condition: Boolean) {
            if (condition && id !in existing) toUnlock.add(id)
        }

        val allCards = dao.getAllCards()
        val mastered = allCards.count { it.isMastered }
        val stats = dao.getAllDailyStats()
        val settings = prefs.current()
        val streak = StreakCalculator.compute(stats, settings.dailyGoalXp)
        val totalReviews = stats.sumOf { it.reviewed }
        check("first_session", cardsCount > 0)
        check("words_50", mastered >= 50)
        check("words_200", mastered >= 200)
        check("words_500", mastered >= 500)
        check("words_1000", mastered >= 1000)
        check("words_3000", mastered >= 3000)
        check("streak_7", streak.longestStreak >= 7)
        check("streak_30", streak.longestStreak >= 30)
        check("streak_100", streak.longestStreak >= 100)
        check("streak_365", streak.longestStreak >= 365)

        val counts = vocab.getLevelCounts()
        val masteredByLevel = allCards.filter { it.isMastered }.groupingBy { Lang.ZH to it.level }.eachCount()
        val hsk1Total = counts[Lang.ZH to 1] ?: 0
        val hsk1Mastered = masteredByLevel[Lang.ZH to 1] ?: 0
        check("hsk1_done", hsk1Total > 0 && hsk1Mastered >= hsk1Total)
        check("perfect_session", isPerfect)
        check("reviews_500", totalReviews >= 500)
        check("reviews_2000", totalReviews >= 2000)

        val anySealed = counts.any { (k, total) -> total > 0 && (masteredByLevel[k] ?: 0) >= total }
        check("level_sealed", anySealed)

        if (toUnlock.isNotEmpty()) {
            dao.upsertAchievements(toUnlock.map { AchievementEntity(it, now) })
        }
        return bonusXp to toUnlock
    }

    suspend fun toggleStar(word: Word): Boolean {
        val current = dao.getCard(word.id) ?: CardEntity(wordId = word.id, lang = word.lang.code, level = word.level)
        val next = !current.starred
        dao.upsertCard(current.copy(starred = next))
        return next
    }

    suspend fun saveNote(wordId: Long, note: String, flaggedWrong: Boolean) {
        dao.upsertWordNote(
            WordNoteEntity(
                wordId = wordId,
                note = note.trim(),
                flaggedWrong = flaggedWrong,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun getWordOfTheDay(): Word? {
        val daySeed = LocalDate.now().toEpochDay()
        if (daySeed == cachedWordOfDaySeed && cachedWordOfDay != null) {
            return cachedWordOfDay
        }
        return vocab.getWordOfTheDay(daySeed).also {
            cachedWordOfDay = it
            cachedWordOfDaySeed = daySeed
        }
    }
}
