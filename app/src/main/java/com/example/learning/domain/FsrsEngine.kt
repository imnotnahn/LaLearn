package com.example.learning.domain

import com.example.learning.data.CardEntity
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToLong

object FsrsEngine {
    const val RATING_AGAIN = 1
    const val RATING_HARD = 2
    const val RATING_GOOD = 3
    const val RATING_EASY = 4

    private const val DAY_MS = 86_400_000L
    private const val MINUTE_MS = 60_000L
    private const val DECAY = -0.5
    private const val FACTOR = 19.0 / 81.0
    private const val REQUESTED_RETENTION = 0.9

    private val w = doubleArrayOf(
        0.40255, 1.18385, 3.173, 15.69105,
        7.1949, 0.5345, 1.4604, 0.0046,
        1.54575, 0.1192, 1.01925, 1.9395,
        0.11, 0.29605, 2.2698, 0.2315,
        2.9898, 0.51655, 0.6621,
    )

    data class ScheduleResult(
        val updatedCard: CardEntity,
        val intervalDays: Double,
        val newlyMastered: Boolean,
    )

    fun review(card: CardEntity, rating: Int, nowMs: Long): ScheduleResult {
        val g = rating.coerceIn(RATING_AGAIN, RATING_EASY)
        val wasMastered = card.isMastered
        val elapsedDays = if (card.lastReviewAt > 0L) {
            max(0.0, (nowMs - card.lastReviewAt).toDouble() / DAY_MS)
        } else {
            0.0
        }

        val newS: Double
        val newD: Double
        val newState: Int
        val nextDueAt: Long
        val intervalDays: Double
        var newLapses = card.lapses

        if (card.state == CardEntity.STATE_NEW || card.reps == 0 || card.stability <= 0.0) {
            newS = initialStability(g)
            newD = initialDifficulty(g)
            when (g) {
                RATING_AGAIN -> {
                    newState = CardEntity.STATE_LEARNING
                    intervalDays = 0.0
                    nextDueAt = nowMs + 5 * MINUTE_MS
                    newLapses += 1
                }
                RATING_HARD -> {
                    newState = CardEntity.STATE_LEARNING
                    intervalDays = 0.0
                    nextDueAt = nowMs + 10 * MINUTE_MS
                }
                else -> {
                    newState = CardEntity.STATE_REVIEW
                    intervalDays = nextInterval(newS)
                    nextDueAt = nowMs + (intervalDays * DAY_MS).roundToLong()
                }
            }
        } else {
            val r = retrievability(elapsedDays, card.stability)
            newD = nextDifficulty(card.difficulty, g)
            if (g == RATING_AGAIN) {
                newS = nextForgetStability(newD, card.stability, r)
                newState = CardEntity.STATE_RELEARNING
                intervalDays = 0.0
                nextDueAt = nowMs + 10 * MINUTE_MS
                newLapses += 1
            } else {
                newS = if (elapsedDays < 1.0) {
                    shortTermStability(card.stability, g)
                } else {
                    nextRecallStability(newD, card.stability, r, g)
                }
                newState = CardEntity.STATE_REVIEW
                intervalDays = nextInterval(newS)
                nextDueAt = nowMs + (intervalDays * DAY_MS).roundToLong()
            }
        }

        val updated = card.copy(
            state = newState,
            stability = newS.coerceIn(0.1, 36500.0),
            difficulty = newD.coerceIn(1.0, 10.0),
            dueAt = nextDueAt,
            lastReviewAt = nowMs,
            reps = card.reps + 1,
            lapses = newLapses,
        )
        return ScheduleResult(
            updatedCard = updated,
            intervalDays = intervalDays,
            newlyMastered = !wasMastered && updated.isMastered,
        )
    }

    fun previewIntervalLabel(card: CardEntity, rating: Int, nowMs: Long, isEnglish: Boolean): String {
        val result = review(card, rating, nowMs)
        val diffMin = max(1L, (result.updatedCard.dueAt - nowMs) / MINUTE_MS)
        val days = result.intervalDays
        return when {
            days < 1.0 -> if (isEnglish) "${diffMin}m" else "${diffMin}p"
            days < 30.0 -> {
                val d = days.roundToLong().coerceAtLeast(1)
                if (isEnglish) "${d}d" else "${d} ngày"
            }
            days < 365.0 -> {
                val m = (days / 30.0).roundToLong().coerceAtLeast(1)
                if (isEnglish) "${m}mo" else "${m} tháng"
            }
            else -> {
                val y = (days / 365.0)
                val formatted = String.format("%.1f", y)
                if (isEnglish) "${formatted}y" else "$formatted năm"
            }
        }
    }

    fun retrievability(elapsedDays: Double, stability: Double): Double {
        if (stability <= 0.0) return 0.0
        return (1.0 + FACTOR * elapsedDays / stability).pow(DECAY)
    }

    private fun initialStability(rating: Int): Double = max(0.1, w[rating - 1])

    private fun initialDifficulty(rating: Int): Double {
        val d = w[4] - exp(w[5] * (rating - 1)) + 1.0
        return d.coerceIn(1.0, 10.0)
    }

    private fun nextDifficulty(d: Double, rating: Int): Double {
        val delta = -w[6] * (rating - 3)
        val next = d + delta * ((10.0 - d) / 9.0)
        val d0Easy = initialDifficulty(RATING_EASY)
        return (w[7] * d0Easy + (1.0 - w[7]) * next).coerceIn(1.0, 10.0)
    }

    private fun shortTermStability(s: Double, rating: Int): Double {
        return max(0.1, s * exp(w[17] * (rating - 3 + w[18])))
    }

    private fun nextRecallStability(d: Double, s: Double, r: Double, rating: Int): Double {
        val hardPenalty = if (rating == RATING_HARD) w[15] else 1.0
        val easyBonus = if (rating == RATING_EASY) w[16] else 1.0
        val factor = exp(w[8]) * (11.0 - d) * s.pow(-w[9]) * (exp((1.0 - r) * w[10]) - 1.0) * hardPenalty * easyBonus
        return max(0.1, s * (1.0 + factor))
    }

    private fun nextForgetStability(d: Double, s: Double, r: Double): Double {
        val newS = w[11] * d.pow(-w[12]) * ((s + 1.0).pow(w[13]) - 1.0) * exp((1.0 - r) * w[14])
        return min(s, max(0.1, newS))
    }

    private fun nextInterval(s: Double): Double {
        val ivl = s / FACTOR * (REQUESTED_RETENTION.pow(1.0 / DECAY) - 1.0)
        return ivl.coerceIn(1.0, 3650.0)
    }
}
