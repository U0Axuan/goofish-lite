package io.github.u0axuan.goofishlite.data.model

enum class ConversationFilter { ALL, UNREAD, DRAFTS, PINNED }

fun filterConversations(
    rows: List<ChatConversation>, query: String, filter: ConversationFilter,
    pinned: Set<String>, drafts: Map<String, String>
): List<ChatConversation> {
    val term = query.trim()
    return rows.filter { row ->
        val draft = drafts[row.id].orEmpty()
        val included = when (filter) {
            ConversationFilter.ALL -> true
            ConversationFilter.UNREAD -> row.unreadCount > 0
            ConversationFilter.DRAFTS -> draft.isNotBlank()
            ConversationFilter.PINNED -> row.id in pinned
        }
        included && (term.isEmpty() || row.peerName.contains(term, true) ||
            row.itemTitle.contains(term, true) || row.lastMessage.contains(term, true) ||
            draft.contains(term, true))
    }.sortedByDescending { it.id in pinned }
}
