package com.jarvis.assistant

import org.junit.Assert.assertEquals
import org.junit.Test

class StudyReviewPolicyTest {
    @Test fun rememberedCardsUseIncreasingReviewIntervals() {
        val now = 1_000_000L
        val day = 24L * 60L * 60L * 1000L
        assertEquals(now + day, StudyReviewPolicy.nextDueAt(now, 0, true))
        assertEquals(now + 3 * day, StudyReviewPolicy.nextDueAt(now, 1, true))
        assertEquals(now + 7 * day, StudyReviewPolicy.nextDueAt(now, 2, true))
        assertEquals(now + 60 * day, StudyReviewPolicy.nextDueAt(now, 99, true))
    }

    @Test fun cardsNeedingPracticeReturnSoon() {
        val now = 1_000_000L
        assertEquals(now + 10 * 60 * 1000L, StudyReviewPolicy.nextDueAt(now, 0, false))
    }

    @Test fun negativeReviewCountIsHandledSafely() {
        val now = 1_000_000L
        assertEquals(now + 24L * 60L * 60L * 1000L, StudyReviewPolicy.nextDueAt(now, -5, true))
    }
}
