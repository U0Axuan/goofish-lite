package io.github.u0axuan.goofishlite.data.model

private val amountPattern = Regex("[0-9]+(?:[.][0-9]{1,2})?")

fun saleCents(value: String): Long? {
    val trimmed = value.trim()
    if (trimmed.length > 9 || !amountPattern.matches(trimmed)) return null
    return trimmed.toBigDecimal().movePointRight(2).longValueExact().takeIf { it > 0 }
}

enum class SellerFilter { ALL, ACTIVE, SOLD, OTHER }

fun sellerListings(items: List<GoofishItem>, query: String, filter: SellerFilter): List<GoofishItem> {
    val term = query.trim()
    return items.filter { item ->
        val matches = when (filter) {
            SellerFilter.ALL -> true
            SellerFilter.ACTIVE -> item.itemStatus == 0
            SellerFilter.SOLD -> item.itemStatus == 1
            SellerFilter.OTHER -> item.itemStatus != 0 && item.itemStatus != 1
        }
        matches && (item.title.contains(term, true) || item.id.contains(term, true))
    }
}
