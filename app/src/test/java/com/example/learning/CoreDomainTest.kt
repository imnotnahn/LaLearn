package com.example.learning

import com.example.learning.data.CardEntity
import com.example.learning.data.DailyStatEntity
import com.example.learning.domain.FsrsEngine
import com.example.learning.domain.InputConverters
import com.example.learning.domain.StreakCalculator
import com.example.learning.update.OtaUpdater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class CoreDomainTest {

    @Test
    fun fsrsNewCardRatingsProduceOrderedIntervals() {
        val now = 1_700_000_000_000L
        val card = CardEntity(wordId = 1, lang = "zh", level = 1)
        val again = FsrsEngine.review(card, FsrsEngine.RATING_AGAIN, now)
        val hard = FsrsEngine.review(card, FsrsEngine.RATING_HARD, now)
        val good = FsrsEngine.review(card, FsrsEngine.RATING_GOOD, now)
        val easy = FsrsEngine.review(card, FsrsEngine.RATING_EASY, now)

        assertEquals(CardEntity.STATE_LEARNING, again.updatedCard.state)
        assertEquals(1, again.updatedCard.lapses)
        assertTrue(good.intervalDays >= 1.0)
        assertTrue(easy.intervalDays > good.intervalDays)
        assertTrue(hard.updatedCard.dueAt > again.updatedCard.dueAt)
    }

    @Test
    fun fsrsStabilityCrossesMasteryAfterGoodReviews() {
        var now = 1_700_000_000_000L
        var card = CardEntity(wordId = 2, lang = "en", level = 1)
        var mastered = false
        repeat(6) {
            val res = FsrsEngine.review(card, FsrsEngine.RATING_GOOD, now)
            card = res.updatedCard
            if (res.newlyMastered) mastered = true
            now = card.dueAt
        }
        assertTrue("Expected card to reach mastery after 6 timely Good reviews", mastered || card.isMastered)
    }

    @Test
    fun streak4AmRolloverCountsLateNightAsPreviousDay() {
        val zone = ZoneId.of("Asia/Ho_Chi_Minh")
        val at2am = ZonedDateTime.of(2026, 12, 6, 2, 30, 0, 0, zone)
        val at5am = ZonedDateTime.of(2026, 12, 6, 5, 0, 0, 0, zone)
        assertEquals(LocalDate.of(2026, 12, 5), StreakCalculator.studyDate(at2am))
        assertEquals(LocalDate.of(2026, 12, 6), StreakCalculator.studyDate(at5am))
    }

    @Test
    fun streakFreezeEarnsAfter7DaysAndSavesOneMissedDay() {
        val start = LocalDate.of(2026, 11, 1)
        // 7 consecutive days -> earns 1 freeze; skip day 8; study day 9
        val stats = (0L..6L).map {
            DailyStatEntity(dateKey = start.plusDays(it).toString(), xp = 50)
        } + DailyStatEntity(dateKey = start.plusDays(8).toString(), xp = 50)

        val snap = StreakCalculator.compute(stats, dailyGoalXp = 50, today = start.plusDays(8))
        assertEquals(8, snap.currentStreak)
        assertEquals(0, snap.freezesAvailable)
        assertTrue(snap.todayGoalMet)
    }

    @Test
    fun streakBreaksAfterTwoConsecutiveMissedDays() {
        val start = LocalDate.of(2026, 11, 1)
        val stats = (0L..6L).map {
            DailyStatEntity(dateKey = start.plusDays(it).toString(), xp = 50)
        }
        val snap = StreakCalculator.compute(stats, dailyGoalXp = 50, today = start.plusDays(9))
        assertEquals(0, snap.currentStreak)
        assertFalse(snap.todayGoalMet)
    }

    @Test
    fun numericPinyinConvertsCorrectly() {
        assertEquals("nǐ hǎo", InputConverters.numericPinyinToMarked("ni3 hao3"))
        assertEquals("lǜ", InputConverters.numericPinyinToMarked("lv4"))
        assertEquals("zhuōzi", InputConverters.numericPinyinToMarked("zhuo1zi5"))
    }

    @Test
    fun pinyinToneExtractionWorks() {
        val tones = InputConverters.extractPinyinTones("hǎo wán r")
        assertEquals(listOf("hao" to 3, "wan" to 2), tones)
    }

    @Test
    fun romajiToHiraganaConvertsCommonWords() {
        assertEquals("ありがとう", InputConverters.romajiToHiragana("arigatou"))
        assertEquals("がっこう", InputConverters.romajiToHiragana("gakkou"))
        assertEquals("にほん", InputConverters.romajiToHiragana("nihonn"))
        assertEquals("しゃしん", InputConverters.romajiToHiragana("shashinn"))
    }

    @Test
    fun otaVersionComparisonHandlesSemver() {
        assertTrue(OtaUpdater.isNewerVersion("1.2", "1.1"))
        assertTrue(OtaUpdater.isNewerVersion("v1.10", "1.2"))
        assertTrue(OtaUpdater.isNewerVersion("2.0.0", "1.9.9"))
        assertFalse(OtaUpdater.isNewerVersion("1.1", "1.1"))
        assertFalse(OtaUpdater.isNewerVersion("1.0", "1.1"))
    }
}
