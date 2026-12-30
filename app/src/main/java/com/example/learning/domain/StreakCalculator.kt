package com.example.learning.domain

import com.example.learning.data.CardEntity
import com.example.learning.data.DailyStatEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.min

data class WeekDayStatus(
    val date: LocalDate,
    val xp: Int,
    val goalMet: Boolean,
    val freezeUsed: Boolean,
    val isToday: Boolean,
)

data class StreakSnapshot(
    val currentStreak: Int,
    val longestStreak: Int,
    val freezesAvailable: Int,
    val todayXp: Int,
    val todayGoalMet: Boolean,
    val last7Days: List<WeekDayStatus>,
)

data class ForecastDay(
    val date: LocalDate,
    val dueCount: Int,
)

object StreakCalculator {
    const val DAY_ROLLOVER_HOUR = 4
    const val MAX_FREEZES = 2

    fun studyDate(now: ZonedDateTime = ZonedDateTime.now()): LocalDate {
        return if (now.hour < DAY_ROLLOVER_HOUR) now.toLocalDate().minusDays(1) else now.toLocalDate()
    }

    fun studyDateKey(now: ZonedDateTime = ZonedDateTime.now()): String = studyDate(now).toString()

    fun compute(
        stats: List<DailyStatEntity>,
        dailyGoalXp: Int,
        today: LocalDate = studyDate(),
    ): StreakSnapshot {
        val byDate = stats.associateBy { runCatching { LocalDate.parse(it.dateKey) }.getOrNull() }
        val sortedDates = byDate.keys.filterNotNull().sorted()

        var longest = 0
        var run = 0
        var freezes = 0
        var prevDate: LocalDate? = null
        val autoFrozen = mutableSetOf<LocalDate>()

        for (d in sortedDates) {
            val st = byDate[d] ?: continue
            val met = st.xp >= dailyGoalXp
            if (prevDate != null) {
                val gap = java.time.temporal.ChronoUnit.DAYS.between(prevDate, d).toInt()
                if (gap == 2) {
                    val missedDay = prevDate.plusDays(1)
                    val missedStat = byDate[missedDay]
                    if (missedStat?.freezeUsed == true) {
                        autoFrozen.add(missedDay)
                    } else if (freezes > 0 && run > 0) {
                        freezes -= 1
                        autoFrozen.add(missedDay)
                    } else {
                        run = 0
                    }
                } else if (gap > 2) {
                    run = 0
                }
            }
            if (met) {
                run += 1
                if (run % 7 == 0 && freezes < MAX_FREEZES) {
                    freezes = min(MAX_FREEZES, freezes + 1)
                }
                if (run > longest) longest = run
                prevDate = d
            } else if (st.freezeUsed) {
                autoFrozen.add(d)
                prevDate = d
            }
        }

        val todayStat = byDate[today]
        val todayXp = todayStat?.xp ?: 0
        val todayMet = todayXp >= dailyGoalXp

        val currentStreak = if (prevDate == null) {
            0
        } else {
            val gapToToday = java.time.temporal.ChronoUnit.DAYS.between(prevDate, today).toInt()
            when {
                gapToToday == 0 -> run
                gapToToday == 1 -> run
                gapToToday == 2 && freezes > 0 && run > 0 -> {
                    autoFrozen.add(today.minusDays(1))
                    freezes -= 1
                    run
                }
                else -> 0
            }
        }

        val last7 = (6 downTo 0).map { offset ->
            val d = today.minusDays(offset.toLong())
            val st = byDate[d]
            val xp = st?.xp ?: 0
            WeekDayStatus(
                date = d,
                xp = xp,
                goalMet = xp >= dailyGoalXp,
                freezeUsed = (st?.freezeUsed == true) || d in autoFrozen,
                isToday = d == today,
            )
        }

        return StreakSnapshot(
            currentStreak = currentStreak,
            longestStreak = maxOf(longest, currentStreak),
            freezesAvailable = freezes,
            todayXp = todayXp,
            todayGoalMet = todayMet,
            last7Days = last7,
        )
    }

    fun forecastNext7Days(
        cards: List<CardEntity>,
        nowMs: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<ForecastDay> {
        val today = studyDate(ZonedDateTime.ofInstant(Instant.ofEpochMilli(nowMs), zone))
        val counts = IntArray(7)
        for (c in cards) {
            if (c.state == CardEntity.STATE_NEW || c.dueAt <= 0L) continue
            val dueDate = studyDate(ZonedDateTime.ofInstant(Instant.ofEpochMilli(c.dueAt), zone))
            val diff = java.time.temporal.ChronoUnit.DAYS.between(today, dueDate).toInt()
            when {
                diff <= 0 -> counts[0]++
                diff in 1..6 -> counts[diff]++
            }
        }
        return (0..6).map { i -> ForecastDay(today.plusDays(i.toLong()), counts[i]) }
    }
}
