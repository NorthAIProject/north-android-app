package com.fernandocorreia.khepri.feature.share.domain.model

/**
 * A [SharedItem] as it is kept. [title] is the one on screen, and [why] the person's own words about it, as the line to
 * write ("Why it matters: …"), or null without any.
 */
data class SharedNote(val item: SharedItem, val title: String, val why: String?) {
    /** The link first, so the coach can cite it, then what was quoted, then the person's own words. */
    val body: String
        get() = paragraphs(item.link, item.text, why)

    /** One text, because the inbox has no titles. A title that is only the link again is left out. */
    val inboxText: String
        get() = paragraphs(title.trim().takeUnless { it == item.link }, body)
}

private fun paragraphs(vararg parts: String?): String =
    parts.mapNotNull { part -> part?.trim()?.takeIf { it.isNotEmpty() } }.joinToString("\n\n")
