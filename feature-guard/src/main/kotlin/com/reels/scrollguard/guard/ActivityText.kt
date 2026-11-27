package com.reels.scrollguard.guard

import android.content.Context
import com.reels.scrollguard.policy.ActivityCategory
import com.reels.scrollguard.policy.ProductiveActivity

/** Localized text for the built-in activities, falling back to the core-policy English text. */
object ActivityText {

    private val RESOURCES: Map<String, Pair<Int, Int>> = mapOf(
        "stretch-break" to (R.string.activity_stretch_break_title to R.string.activity_stretch_break_desc),
        "brisk-walk-outside" to (R.string.activity_brisk_walk_outside_title to R.string.activity_brisk_walk_outside_desc),
        "pushup-squat-set" to (R.string.activity_pushup_squat_set_title to R.string.activity_pushup_squat_set_desc),
        "read-book-pages" to (R.string.activity_read_book_pages_title to R.string.activity_read_book_pages_desc),
        "flashcards-review" to (R.string.activity_flashcards_review_title to R.string.activity_flashcards_review_desc),
        "journal-three-takeaways" to
            (R.string.activity_journal_three_takeaways_title to R.string.activity_journal_three_takeaways_desc),
        "hydrate-tidy-desk" to (R.string.activity_hydrate_tidy_desk_title to R.string.activity_hydrate_tidy_desk_desc),
        "clear-ten-emails" to (R.string.activity_clear_ten_emails_title to R.string.activity_clear_ten_emails_desc),
        "quick-kitchen-reset" to (R.string.activity_quick_kitchen_reset_title to R.string.activity_quick_kitchen_reset_desc),
        "box-breathing" to (R.string.activity_box_breathing_title to R.string.activity_box_breathing_desc),
        "screen-free-tea-break" to
            (R.string.activity_screen_free_tea_break_title to R.string.activity_screen_free_tea_break_desc),
        "posture-eye-rest" to (R.string.activity_posture_eye_rest_title to R.string.activity_posture_eye_rest_desc),
        "sketch-quick-idea" to (R.string.activity_sketch_quick_idea_title to R.string.activity_sketch_quick_idea_desc),
        "write-short-note" to (R.string.activity_write_short_note_title to R.string.activity_write_short_note_desc),
        "play-instrument-drill" to
            (R.string.activity_play_instrument_drill_title to R.string.activity_play_instrument_drill_desc),
        "message-a-friend" to (R.string.activity_message_a_friend_title to R.string.activity_message_a_friend_desc),
        "call-family-member" to (R.string.activity_call_family_member_title to R.string.activity_call_family_member_desc),
        "plan-weekend-hangout" to
            (R.string.activity_plan_weekend_hangout_title to R.string.activity_plan_weekend_hangout_desc),
    )

    internal fun resourcesFor(id: String): Pair<Int, Int>? = RESOURCES[id]

    fun title(context: Context, activity: ProductiveActivity): String =
        resourcesFor(activity.id)?.let { context.getString(it.first) } ?: activity.title

    fun description(context: Context, activity: ProductiveActivity): String =
        resourcesFor(activity.id)?.let { context.getString(it.second) } ?: activity.description

    fun category(context: Context, category: ActivityCategory): String = context.getString(
        when (category) {
            ActivityCategory.PHYSICAL -> R.string.category_physical
            ActivityCategory.LEARNING -> R.string.category_learning
            ActivityCategory.CHORES -> R.string.category_chores
            ActivityCategory.MINDFULNESS -> R.string.category_mindfulness
            ActivityCategory.CREATIVE -> R.string.category_creative
            ActivityCategory.SOCIAL -> R.string.category_social
        },
    )
}
