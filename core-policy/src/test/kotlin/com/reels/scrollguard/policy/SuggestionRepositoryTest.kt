package com.reels.scrollguard.policy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SuggestionRepositoryTest {

    @Test
    fun `built-in activities satisfy count uniqueness duration and category diversity`() {
        val all = BuiltInActivities.ALL
        assertTrue("Expected at least 15 built-in activities", all.size >= 15)
        assertEquals(all.size, all.map { it.id }.toSet().size)
        assertTrue(all.all { it.id.isNotBlank() && it.title.isNotBlank() && it.description.isNotBlank() })
        assertTrue(all.all { it.estimatedMinutes > 0 })
        assertTrue(all.map { it.category }.toSet().size >= 4)
    }

    @Test
    fun `allActivities and containsActivity reflect repository items`() {
        val repo = SuggestionRepository(random = Random(42))
        val all = repo.allActivities()
        assertEquals(BuiltInActivities.ALL.size, all.size)
        assertTrue(repo.containsActivity(all.first().id))
        assertFalse(repo.containsActivity("non-existent-id"))
    }

    @Test
    fun `nextSuggestion returns all items per cycle with no consecutive duplicates across cycles`() {
        val repo = SuggestionRepository(random = Random(1234))
        val n = repo.allActivities().size

        val firstCycle = (1..n).map { repo.nextSuggestion() }
        assertEquals(n, firstCycle.map { it.id }.toSet().size)

        val fullRun = firstCycle + (1..(2 * n)).map { repo.nextSuggestion() }
        for (i in 1 until fullRun.size) {
            assertNotEquals(
                "Consecutive duplicate at index $i: ${fullRun[i].id}",
                fullRun[i - 1].id,
                fullRun[i].id,
            )
        }
    }

    @Test
    fun `two-item and single-item edge cases behave deterministically without crashing`() {
        val twoItems = BuiltInActivities.ALL.take(2)
        val twoRepo = SuggestionRepository(activities = twoItems, random = Random(99))
        val twoSeq = (1..20).map { twoRepo.nextSuggestion().id }
        for (i in 1 until twoSeq.size) {
            assertNotEquals(twoSeq[i - 1], twoSeq[i])
        }

        val oneItem = BuiltInActivities.ALL.take(1)
        val oneRepo = SuggestionRepository(activities = oneItem, random = Random(1))
        assertEquals(oneItem.first().id, oneRepo.nextSuggestion().id)
        assertEquals(oneItem.first().id, oneRepo.nextSuggestion().id)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `empty activity list throws IllegalArgumentException`() {
        SuggestionRepository(activities = emptyList())
    }
}
