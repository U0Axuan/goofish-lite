package io.github.u0axuan.goofishlite.data.model

data class GoofishItem(
    val id: String,
    val title: String,
    val price: String,
    val imageUrl: String = "",
    val sellerName: String = "",
    val sellerId: String = "",
    val location: String = "",
    val wantCount: String = "",
    val itemUrl: String = "",
    val itemStatus: Int? = null,
    val originalPrice: String = "",
    val sellerAvatar: String = "",
    val multiSkuHint: Boolean = false,
    val viewedAt: Long = 0L
)

data class ItemDetail(
    val item: GoofishItem,
    val description: String = "",
    val sellerAvatar: String = "",
    val sellerCity: String = "",
    val sellerSoldCount: String = "",
    val images: List<String> = emptyList(),
    val sku: SkuSummary = SkuSummary()
)

data class UserProfile(
    val userId: String = "",
    val nickname: String = "闲鱼用户",
    val avatarUrl: String = ""
)

data class QrLoginSession(
    val timestamp: String,
    val checkKey: String,
    val codeContent: String
)

enum class QrLoginStatus {
    NEW,
    SCANNED,
    CONFIRMED,
    CANCELED,
    EXPIRED,
    ERROR
}

data class SearchPage(
    val items: List<GoofishItem>,
    val hasMore: Boolean
)

data class HomeFeedPage(
    val items: List<GoofishItem>,
    val hasMore: Boolean
)

data class EditItemDraft(
    val itemId: String,
    val title: String,
    val description: String,
    val price: String,
    val originalPrice: String,
    val imageUrls: List<String>,
    val payloadJson: String
)

data class FavoritePage(
    val items: List<GoofishItem>,
    val hasMore: Boolean
)

data class ChatConversation(
    val id: String,
    val peerId: String,
    val peerName: String,
    val peerAvatar: String = "",
    val lastMessage: String = "",
    val updatedAt: Long = 0L,
    val unreadCount: Int = 0,
    val itemId: String = "",
    val itemTitle: String = "",
    val itemImage: String = "",
    val pairFirst: String,
    val pairSecond: String,
    val conversationType: Int = 1
)

data class ChatMessage(
    val id: String,
    val conversationId: String,
    val senderId: String,
    val text: String,
    val timestamp: Long,
    val isMine: Boolean,
    val pictures: List<String> = emptyList()
)

data class MyItemsPage(
    val items: List<GoofishItem>,
    val hasMore: Boolean
)

data class PublishImageInput(
    val bytes: ByteArray,
    val fileName: String,
    val contentType: String,
    val width: Int,
    val height: Int
)

data class PublishLocation(
    val longitude: Double,
    val latitude: Double
)

data class PublishAddress(
    val area: String,
    val city: String,
    val divisionId: String,
    val gps: String,
    val poiId: String,
    val poiName: String,
    val province: String
) {
    val displayName: String get() = listOf(province, city, area, poiName).filter { it.isNotBlank() }.joinToString(" ")
}

data class PublishResult(
    val itemId: String,
    val itemUrl: String
)

fun ChatMessage.stableKey() = id.ifBlank { "$conversationId:$senderId:$timestamp:$text" }

// History and live push can arrive in either order.
fun mergeChat(old: List<ChatMessage>, incoming: List<ChatMessage>): List<ChatMessage> {
    val rows = (old + incoming).distinctBy { it.stableKey() }.sortedBy { it.timestamp }
    val confirmed = rows.filter { it.isMine && !it.id.startsWith("local-") }.toMutableList()
    return rows.filter { row ->
        if (!row.id.startsWith("local-")) true else {
            val match = confirmed.indexOfFirst {
                it.conversationId == row.conversationId && it.text == row.text && it.pictures == row.pictures &&
                    kotlin.math.abs(it.timestamp - row.timestamp) < 15000
            }
            if (match < 0) true else { confirmed.removeAt(match); false }
        }
    }
}
