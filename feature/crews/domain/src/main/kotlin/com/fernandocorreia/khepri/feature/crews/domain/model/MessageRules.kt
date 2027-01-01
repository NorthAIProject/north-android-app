package com.fernandocorreia.khepri.feature.crews.domain.model

/** What can be done with a message, in the menu's order. */
enum class MessageAction {
    React,
    Reply,
    Copy,
    Edit,
    Pin,
    Unpin,
    Delete,
    Report,
    Block,
}

/**
 * The web's rules: the author edits and deletes; the owner and admins pin, and delete anybody's; everybody else's can
 * be reported and its author blocked. A deleted message, the crew's own and a kind this version does not know offer
 * nothing.
 */
fun CrewMessage.actions(meId: String, role: CrewRole): List<MessageAction> {
    if (kind != MessageKind.Text || isDeleted) return emptyList()
    val isMine = author?.id == meId
    return buildList {
        add(MessageAction.React)
        if (author != null) add(MessageAction.Reply)
        add(MessageAction.Copy)
        if (isMine) add(MessageAction.Edit)
        if (role.canManage) add(if (isPinned) MessageAction.Unpin else MessageAction.Pin)
        if (isMine || role.canManage) add(MessageAction.Delete)
        if (author != null && !isMine) {
            add(MessageAction.Report)
            add(MessageAction.Block)
        }
    }
}

/** What the pinned messages offer: every message on screen can be reported. */
fun CrewMessage.moderation(meId: String, role: CrewRole): List<MessageAction> =
    actions(meId, role).filter { it == MessageAction.Report || it == MessageAction.Block }

/** `@handle` as the server finds it: the `@` begins a word, so an address is none, and a handle is 3 to 20 long. */
object Mentions {
    private val pattern = Regex("(?<![A-Za-z0-9_@])@[A-Za-z0-9_]{3,20}\\b")

    fun runs(body: String): List<IntRange> = pattern.findAll(body).map { it.range }.toList()
}

/** A message's words as the server takes them: at most 4000 characters, whatever they are made of. */
object MessageBody {
    const val MAX: Int = 4000

    /** Never between the two halves of a character. */
    fun capped(typed: String): String =
        if (typed.codePointCount(0, typed.length) <= MAX) typed
        else typed.substring(0, typed.offsetByCodePoints(0, MAX))
}
