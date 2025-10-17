package com.example.my_raz.model

/**
 * Represents a word in the user's review list (mistake book).
 * This class tracks the learning progress for each word based on the Ebbinghaus forgetting curve.
 */
data class ReviewWord(
    // The text of the word, used as a unique identifier to link with the main Word object.
    val text: String,

    // The timestamp (in milliseconds) when the word was last reviewed.
    val lastReviewedDate: Long,

    // The timestamp (in milliseconds) for the next scheduled review.
    val nextReviewDate: Long,

    // The current mastery level of the word. Higher levels mean longer review intervals.
    // Level 0: New mistake. Review in 1 day.
    // Level 1: Correct once. Review in 2 days.
    // Level 2: Correct twice. Review in 4 days, etc.
    val masteryLevel: Int,

    // A counter for how many times the user has gotten this word wrong.
    val wrongCount: Int
)
