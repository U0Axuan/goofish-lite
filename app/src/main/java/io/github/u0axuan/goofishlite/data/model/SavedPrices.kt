package io.github.u0axuan.goofishlite.data.model

data class SavedPrice(val previous: Long, val latest: Long, val observedAt: Long) {
    val drop get() = if (latest > 0 && previous > latest) previous - latest else 0L
}

enum class SavedOrder { RECENT, CHEAPEST, LARGEST_DROP }

fun filterSaved(
    items: List<GoofishItem>, prices: Map<String, SavedPrice>, query: String,
    dropsOnly: Boolean, order: SavedOrder
): List<GoofishItem> {
    val term = query.trim()
    val matches = items.filter { item ->
        (!dropsOnly || (prices[item.id]?.drop ?: 0L) > 0) &&
            (term.isEmpty() || item.title.contains(term, true) ||
                item.sellerName.contains(term, true) || item.location.contains(term, true))
    }
    return when (order) {
        SavedOrder.RECENT -> matches
        SavedOrder.CHEAPEST -> matches.sortedBy {
            prices[it.id]?.latest?.takeIf { value -> value > 0 } ?: listingCents(it.price) ?: Long.MAX_VALUE
        }
        SavedOrder.LARGEST_DROP -> matches.sortedByDescending { prices[it.id]?.drop ?: 0L }
    }
}
