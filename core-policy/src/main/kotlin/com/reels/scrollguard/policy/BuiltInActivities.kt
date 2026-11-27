package com.reels.scrollguard.policy

enum class ActivityCategory {
    PHYSICAL,
    LEARNING,
    CHORES,
    MINDFULNESS,
    CREATIVE,
    SOCIAL,
}

data class ProductiveActivity(
    val id: String,
    val title: String,
    val description: String,
    val category: ActivityCategory,
    val estimatedMinutes: Int,
)

object BuiltInActivities {
    val ALL: List<ProductiveActivity> = listOf(
        ProductiveActivity(
            id = "stretch-break",
            title = "5-Minute Full-Body Stretch",
            description = "Stand up, roll your shoulders back, and stretch your neck, hamstrings, and lower back.",
            category = ActivityCategory.PHYSICAL,
            estimatedMinutes = 5,
        ),
        ProductiveActivity(
            id = "brisk-walk-outside",
            title = "Brisk Walk Outside",
            description = "Leave your phone in your pocket and take a brisk walk around the block for fresh air.",
            category = ActivityCategory.PHYSICAL,
            estimatedMinutes = 15,
        ),
        ProductiveActivity(
            id = "pushup-squat-set",
            title = "Quick Bodyweight Set",
            description = "Do 15 squats and 10 push-ups (or wall push-ups) to reset your energy.",
            category = ActivityCategory.PHYSICAL,
            estimatedMinutes = 5,
        ),
        ProductiveActivity(
            id = "read-book-pages",
            title = "Read 10 Pages of a Book",
            description = "Pick up a physical book or e-reader and read 10 focused pages without notifications.",
            category = ActivityCategory.LEARNING,
            estimatedMinutes = 15,
        ),
        ProductiveActivity(
            id = "flashcards-review",
            title = "Review Flashcards or Notes",
            description = "Spend 10 minutes reviewing vocabulary, study notes, or a topic you are learning.",
            category = ActivityCategory.LEARNING,
            estimatedMinutes = 10,
        ),
        ProductiveActivity(
            id = "journal-three-takeaways",
            title = "Write 3 Daily Takeaways",
            description = "Jot down three things you learned, noticed, or want to accomplish today on paper.",
            category = ActivityCategory.LEARNING,
            estimatedMinutes = 10,
        ),
        ProductiveActivity(
            id = "hydrate-tidy-desk",
            title = "Hydrate & Tidy Your Desk",
            description = "Drink a full glass of water and clear dishes, cables, and clutter from your workspace.",
            category = ActivityCategory.CHORES,
            estimatedMinutes = 5,
        ),
        ProductiveActivity(
            id = "clear-ten-emails",
            title = "Archive 10 Old Emails",
            description = "Open your inbox and archive, delete, or reply to 10 pending messages quickly.",
            category = ActivityCategory.CHORES,
            estimatedMinutes = 10,
        ),
        ProductiveActivity(
            id = "quick-kitchen-reset",
            title = "10-Minute Kitchen Reset",
            description = "Put away clean dishes, wipe down the counter, and prep your next snack or meal.",
            category = ActivityCategory.CHORES,
            estimatedMinutes = 10,
        ),
        ProductiveActivity(
            id = "box-breathing",
            title = "Box Breathing Reset",
            description = "Inhale 4 seconds, hold 4 seconds, exhale 4 seconds, hold 4 seconds for 6 calm cycles.",
            category = ActivityCategory.MINDFULNESS,
            estimatedMinutes = 3,
        ),
        ProductiveActivity(
            id = "screen-free-tea-break",
            title = "Screen-Free Tea or Coffee Break",
            description = "Brew tea or coffee and enjoy it looking out a window without looking at any screen.",
            category = ActivityCategory.MINDFULNESS,
            estimatedMinutes = 10,
        ),
        ProductiveActivity(
            id = "posture-eye-rest",
            title = "20-20-20 Eye & Posture Reset",
            description = "Look at something 20 feet away for 20 seconds, relax your jaw, and sit tall.",
            category = ActivityCategory.MINDFULNESS,
            estimatedMinutes = 2,
        ),
        ProductiveActivity(
            id = "sketch-quick-idea",
            title = "Sketch or Doodle on Paper",
            description = "Grab a pen and spend 10 minutes sketching an object nearby or brainstorming visually.",
            category = ActivityCategory.CREATIVE,
            estimatedMinutes = 10,
        ),
        ProductiveActivity(
            id = "write-short-note",
            title = "Draft a Creative Paragraph",
            description = "Write a short paragraph, poem, or project idea in a notebook with zero distractions.",
            category = ActivityCategory.CREATIVE,
            estimatedMinutes = 10,
        ),
        ProductiveActivity(
            id = "play-instrument-drill",
            title = "Practice a Skill or Instrument",
            description = "Spend 15 minutes practicing scales, typing drills, or a hands-on hobby.",
            category = ActivityCategory.CREATIVE,
            estimatedMinutes = 15,
        ),
        ProductiveActivity(
            id = "message-a-friend",
            title = "Send a Thoughtful Check-In",
            description = "Text a friend or family member you haven't talked to recently and ask how they're doing.",
            category = ActivityCategory.SOCIAL,
            estimatedMinutes = 5,
        ),
        ProductiveActivity(
            id = "call-family-member",
            title = "Quick Voice Call",
            description = "Call a close friend or relative for a real 10-minute catch-up instead of scrolling.",
            category = ActivityCategory.SOCIAL,
            estimatedMinutes = 10,
        ),
        ProductiveActivity(
            id = "plan-weekend-hangout",
            title = "Plan an In-Person Catch-Up",
            description = "Pick a day and suggest a coffee, walk, or dinner with someone you enjoy spending time with.",
            category = ActivityCategory.SOCIAL,
            estimatedMinutes = 10,
        ),
    )
}
