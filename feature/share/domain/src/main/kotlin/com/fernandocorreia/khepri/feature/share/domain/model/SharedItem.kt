package com.fernandocorreia.khepri.feature.share.domain.model

/**
 * What another app shared (iOS `SharedItem`): a link, some text, or both. [title] is what that app called it, and can
 * be empty.
 */
data class SharedItem(val link: String?, val title: String, val text: String) {
    val isEmpty: Boolean
        get() = link == null && text.isEmpty()

    /** Short enough to be a thing that happened ("ran 5k, slept badly"), so worth offering to log. */
    val isLoggable: Boolean
        get() = link == null && text.isNotEmpty() && text.length <= LOGGABLE

    /** The site of the [link], to call it by when nothing else does. */
    val host: String?
        get() = link?.let(::hostOf)

    companion object {
        private const val LOGGABLE = 280

        /**
         * Android's apps put "headline, then link" in one [text], where iOS hands over the two apart: a single link is
         * taken out of it. With several, none of them is what was shared, and the text stays as it is.
         */
        fun of(text: String?, subject: String?): SharedItem {
            val all = text.orEmpty().trim()
            val title = subject.orEmpty().trim()
            val link = LINK.findAll(all).map { it.value.withoutEnding() }.filter { hostOf(it) != null }.singleOrNull()
            val rest = if (link == null) all else all.replaceFirst(link, "").trim()
            return SharedItem(link, title, rest.takeUnless { link != null && it == title }.orEmpty())
        }
    }
}

private val LINK = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)

/** Without the end of the sentence the link stands in. A bracket belongs to it only if it was opened in it. */
private fun String.withoutEnding(): String {
    var unopened = count { it == ')' } - count { it == '(' }
    var end = length
    while (end > 0) {
        val last = this[end - 1]
        if (last == ')' && unopened > 0) unopened-- else if (last !in ".,;:!?\"'»”’") break
        end--
    }
    return substring(0, end)
}

/**
 * Read by hand: `java.net.URI` turns down links that browsers open, such as one with a `|` in its query or a `_` in its
 * host.
 */
private fun hostOf(link: String): String? =
    HOST.find(link)?.groupValues?.get(1)?.takeIf { host -> host.any { it.isLetterOrDigit() } }

private val HOST = Regex("""^https?://(?:[^/?#@]*@)?([^/?#:@]+)""", RegexOption.IGNORE_CASE)
