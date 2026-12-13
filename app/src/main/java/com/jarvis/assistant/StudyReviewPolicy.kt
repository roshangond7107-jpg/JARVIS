package com.jarvis.assistant

/** Small, deterministic spaced-review schedule used by the offline flashcard store. */
object StudyReviewPolicy {
    private val recalledIntervalsDays = longArrayOf(1, 3, 7, 14, 30, 60)

    fun nextDueAt(nowMillis: Long, reviewCount: Int, recalled: Boolean): Long {
        val delayMillis = if (!recalled) {
            10L * 60L * 1000L
        } else {
            val index = reviewCount.coerceAtLeast(0).coerceAtMost(recalledIntervalsDays.lastIndex)
            recalledIntervalsDays[index] * 24L * 60L * 60L * 1000L
        }
        return nowMillis + delayMillis
    }
}
