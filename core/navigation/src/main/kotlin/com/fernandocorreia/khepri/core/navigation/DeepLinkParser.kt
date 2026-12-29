package com.fernandocorreia.khepri.core.navigation

import java.io.UnsupportedEncodingException
import java.net.URI
import java.net.URISyntaxException
import java.net.URLDecoder

/**
 * Maps `khepri://…` links, web URLs (`https://rumosol.com/app/…`, on any of [webHosts]) and bare server paths onto a
 * destination, line by line after iOS `AppRouter.destination(for:)`. Returns null for links this build does not
 * understand, so the caller can open the browser instead.
 */
public object DeepLinkParser {
    /** More's sections, by the path the web uses for them. */
    public val sections: Set<String> =
        setOf(
            "goals",
            "check-ins",
            "progress-check",
            "reports",
            "memories",
            "knowledge",
            "nutrition",
            "care",
            "mind",
            "decisions",
            "friends",
            "crews",
            "inbox",
            "daily",
            "awards",
        )

    /** The web app's hosts, each named in the manifest's link filter too. Links already sent out keep the first one. */
    public val webHosts: Set<String> = setOf("kheprios.com", "rumosol.com")

    private const val SCHEME = "khepri"
    private const val PROGRESS_CHECK = "progress-check"
    private val moods = 1..5
    private val strava = listOf("fitness", "strava")
    private val workout = listOf("workout")

    public fun parse(link: String): AppDestination? {
        val uri = link.takeIf { it.isNotBlank() }?.let { uriOf(it) ?: uriOf(encodeIllegal(it)) }
        val parts = uri?.let(::parts)
        val mood = uri?.let { query(it, "mood") }?.swiftInt()?.takeIf { it in moods }
        return when {
            uri == null || parts == null -> null
            uri.scheme != SCHEME && parts.firstOrNull() == "progress" -> AppDestination.Section(PROGRESS_CHECK)
            // Only the app's own scheme: that is where the server sends the browser after Strava's sign-in.
            uri.scheme == SCHEME && parts == strava -> AppDestination.StravaReturn(query(uri, "result"))
            // The ongoing notification's own link; the web has no such page.
            uri.scheme == SCHEME && parts == workout -> AppDestination.Workout
            parts == listOf("check-ins") && mood != null -> AppDestination.CheckIn(mood)
            else -> PathRules.forPath(parts)
        }
    }

    /**
     * The path as segments. For `khepri://` the host is the first segment; for a web URL or a bare path, leading `app`
     * segments are dropped. Anything else (another host, `mailto:`) is not ours.
     */
    private fun parts(uri: URI): List<String>? {
        val segments = uri.path?.split('/')?.filter { it.isNotEmpty() }
        return when {
            uri.isOpaque || segments == null -> null
            uri.scheme == SCHEME -> listOfNotNull(uri.authority) + segments
            uri.scheme == null || uri.host in webHosts -> segments.dropWhile { it == "app" }
            else -> null
        }
    }

    /** The first [name] in the raw query, each item decoded on its own as `URLComponents.queryItems` does. */
    private fun query(uri: URI, name: String): String? =
        uri.rawQuery
            ?.split('&')
            ?.map { it.substringBefore('=').decoded() to it.substringAfter('=', missingDelimiterValue = "").decoded() }
            ?.firstOrNull { (key, _) -> key == name }
            ?.second

    private fun uriOf(text: String): URI? =
        try {
            URI(text)
        } catch (expected: URISyntaxException) {
            null
        }

    /** Percent-encodes what `java.net.URI` rejects (spaces, non-ASCII), as Foundation does before parsing. */
    private fun encodeIllegal(text: String): String = buildString {
        text.forEach { c ->
            if (c in allowed) append(c) else c.toString().toByteArray().forEach { append("%%%02X".format(it)) }
        }
    }

    private val allowed: Set<Char> = (('a'..'z') + ('A'..'Z') + ('0'..'9') + "-._~:/?#[]@!$&'()*+,;=%".toList()).toSet()

    private fun String.decoded(): String =
        try {
            URLDecoder.decode(replace("+", "%2B"), "UTF-8")
        } catch (expected: IllegalArgumentException) {
            this
        } catch (expected: UnsupportedEncodingException) {
            this
        }
}

/** Swift `Int(_:)`: an optional sign and ASCII digits only; Kotlin's parser also takes other scripts' digits. */
internal fun String.swiftInt(): Int? = takeIf { swiftDigits.matches(it) }?.toIntOrNull()

private val swiftDigits = Regex("[+-]?[0-9]+")

/** The path rules of iOS `destination(forPath:)`, in its order. Indices name path segments. */
private object PathRules {
    private const val THIRD = 2
    private const val FOURTH = 3
    private const val CODE_LENGTH = 10
    private val uuid = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")

    fun forPath(parts: List<String>): AppDestination? =
        training(parts)
            ?: record(parts)
            ?: crew(parts)
            ?: invite(parts)
            ?: firstWeek(parts)
            ?: exercise(parts)
            ?: byFirst(parts.firstOrNull())

    private fun training(parts: List<String>): AppDestination? {
        val day = parts.getOrNull(THIRD)?.swiftInt()
        return when {
            parts.firstOrNull() != "training" || parts.size < 2 -> null
            parts[1] == "next" ->
                AppDestination.NextWorkout(start = parts.lastIndex == THIRD && parts[THIRD] == "start")
            day == null -> null
            parts.lastIndex == FOURTH && parts[FOURTH] == "start" -> AppDestination.StartWorkout(day)
            parts.lastIndex == THIRD -> AppDestination.TrainingDay(day)
            else -> null
        }
    }

    private fun record(parts: List<String>): AppDestination? {
        val id = parts.getOrNull(1)?.takeIf { parts.size == 2 && isUuid(it) }
        return when {
            id == null -> null
            parts[0] == "decisions" -> AppDestination.Decision(id)
            parts[0] == "goals" -> AppDestination.Goal(id)
            parts[0] == "reports" -> AppDestination.Report(id)
            else -> null
        }
    }

    /** `crews/<crew>` or `crews/<crew>/c/<channel>` with real ids. Anything else under `crews` is the Crews list. */
    private fun crew(parts: List<String>): AppDestination? {
        val crewId = parts.getOrNull(1)?.takeIf { parts[0] == "crews" && isUuid(it) }?.lowercase()
        val channelId = parts.getOrNull(FOURTH)?.takeIf { parts[THIRD] == "c" && isUuid(it) }?.lowercase()
        return when {
            crewId == null -> null
            parts.size == 2 -> AppDestination.CrewChannel(crewId, null)
            parts.lastIndex == FOURTH -> channelId?.let { AppDestination.CrewChannel(crewId, it) }
            else -> null
        }
    }

    private fun invite(parts: List<String>): AppDestination? =
        when {
            parts.firstOrNull() != "i" -> null
            parts.lastIndex == THIRD && parts[1] == "c" -> code(parts[THIRD])?.let(AppDestination::CrewJoin)
            parts.size == 2 -> code(parts[1])?.let(AppDestination::Invite)
            else -> null
        }

    /** `/app/first-week/review` is where the day-7 coach message leads; `/app/first-week` alone is a card on Today. */
    private fun firstWeek(parts: List<String>): AppDestination? =
        if (parts.firstOrNull() != "first-week") {
            null
        } else if (parts.size == 2 && parts[1] == "review") {
            AppDestination.FirstWeekReview
        } else {
            AppDestination.Tab(AppTab.Today)
        }

    private fun exercise(parts: List<String>): AppDestination? =
        parts.getOrNull(1)?.takeIf { parts.size == 2 && parts[0] == "exercises" }?.let(AppDestination::Exercise)

    private fun byFirst(first: String?): AppDestination? =
        when (first) {
            null,
            "today" -> AppDestination.Tab(AppTab.Today)
            "chat",
            "coach" -> AppDestination.Tab(AppTab.Coach)
            "training",
            "workouts",
            "exercises",
            "activity" -> AppDestination.Tab(AppTab.Training)
            "insights",
            "fitness",
            "progress" -> AppDestination.Tab(AppTab.Progress)
            "settings" -> AppDestination.Settings
            "weekly" -> AppDestination.WeeklyReview
            "horizon" -> AppDestination.Horizon
            "more" -> AppDestination.Tab(AppTab.More)
            else -> first?.takeIf(DeepLinkParser.sections::contains)?.let(AppDestination::Section)
        }

    private fun code(raw: String): String? =
        raw.takeIf { it.length == CODE_LENGTH && it.all(Char::isLetterOrDigit) }?.lowercase()

    /** Strict 8-4-4-4-12 hex, as Foundation's `UUID(uuidString:)`; `java.util.UUID.fromString` accepts `1-1-1-1-1`. */
    private fun isUuid(text: String): Boolean = uuid.matches(text)
}
