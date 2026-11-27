package com.reels.scrollguard.policy

import kotlin.random.Random

class SuggestionRepository(
    activities: List<ProductiveActivity> = BuiltInActivities.ALL,
    private val random: Random = Random.Default,
) {
    private val activities: List<ProductiveActivity> = activities.toList()
    private val lock = Any()
    private val cycleQueue = ArrayDeque<ProductiveActivity>()
    private var lastServedId: String? = null

    init {
        require(this.activities.isNotEmpty()) { "Activity list must not be empty" }
    }

    fun allActivities(): List<ProductiveActivity> = activities

    fun containsActivity(id: String): Boolean = activities.any { it.id == id }

    fun nextSuggestion(): ProductiveActivity = synchronized(lock) {
        if (cycleQueue.isEmpty()) {
            val shuffled = activities.shuffled(random).toMutableList()
            if (shuffled.size > 1 && shuffled.first().id == lastServedId) {
                val swapIdx = if (shuffled.size == 2) 1 else random.nextInt(1, shuffled.size)
                val tmp = shuffled[0]
                shuffled[0] = shuffled[swapIdx]
                shuffled[swapIdx] = tmp
            }
            cycleQueue.addAll(shuffled)
        }
        val next = cycleQueue.removeFirst()
        lastServedId = next.id
        next
    }
}
