package io.github.u0axuan.goofishlite

import io.github.u0axuan.goofishlite.data.model.*
import org.junit.Assert.assertEquals
import org.junit.Test

class ConversationFilterTest {
    @Test fun combineQueryAndFilter() {
        val rows = listOf(ChatConversation("a","1","Anna", lastMessage="包邮", unreadCount=2,
            itemTitle="耳机",pairFirst="me",pairSecond="1"),
            ChatConversation("b","2","Ben",pairFirst="me",pairSecond="2"))
        fun matches(term: String, filter: ConversationFilter = ConversationFilter.ALL) =
            filterConversations(rows, term, filter, setOf("b"), mapOf("b" to "自提")).map { it.id }
        assertEquals(listOf("b","a"), matches(""))
        assertEquals(listOf("b"), matches("自提",ConversationFilter.DRAFTS))
        assertEquals(listOf("a"), matches(" anna ",ConversationFilter.UNREAD))
        assertEquals(listOf("a"), matches("包邮"))
        assertEquals(listOf("a"), matches("耳机"))
        assertEquals(emptyList<String>(), matches("耳机",ConversationFilter.PINNED))
    }
}
