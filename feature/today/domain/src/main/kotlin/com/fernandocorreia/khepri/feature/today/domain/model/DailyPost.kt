package com.fernandocorreia.khepri.feature.today.domain.model

import java.time.LocalDate

/** Today's post, when there is one, and up to 13 before it, newest first. */
data class DailyPosts(val today: DailyPost?, val earlier: List<DailyPost>)

/** One short read, the same for everyone and in English in every language. [date] is the UTC day it is for. */
data class DailyPost(
    val id: String,
    val date: LocalDate,
    val title: String,
    val body: String,
    val aiGenerated: Boolean,
    val kudos: Int,
    val kudoed: Boolean,
) {
    /** The server writes plain text with a blank line between paragraphs. */
    val paragraphs: List<String>
        get() = body.replace("\r\n", "\n").split("\n\n").map { it.trim() }.filter { it.isNotEmpty() }

    /** What "Ask the coach" puts in the composer. English, like the post. */
    val coachDraft: String
        get() = "About today's post, \"$title\": "

    /** The post with this person's kudos given or taken back; the same post if it already is. */
    fun withKudos(given: Boolean): DailyPost =
        if (given == kudoed) this else copy(kudoed = given, kudos = (kudos + if (given) 1 else -1).coerceAtLeast(0))
}
