package io.github.u0axuan.goofishlite

import io.github.u0axuan.goofishlite.data.model.*
import org.junit.Assert.assertEquals
import org.junit.Test

class SavedPricesTest {
    private val items = listOf(
        GoofishItem("a", "Phone", "面议"),
        GoofishItem("b", "Case", "¥80", sellerName = "Bob"),
        GoofishItem("c", "Dock", "¥10", location = "上海")
    )
    private val quotes = mapOf("b" to SavedPrice(1200, 900, 1), "c" to SavedPrice(800, 1000, 2))
    @Test fun searchAndSort() {
        assertEquals(listOf("b","c","a"), filterSaved(items, quotes, "", false, SavedOrder.CHEAPEST).map { it.id })
        assertEquals(listOf(items[1]), filterSaved(items, quotes, " bob ", true, SavedOrder.RECENT))
        assertEquals(listOf(items[2]), filterSaved(items, quotes, "上海", false, SavedOrder.RECENT))
        assertEquals(listOf(items[0]), filterSaved(items, quotes, "phone", false, SavedOrder.RECENT))
        assertEquals(listOf(items[1],items[0],items[2]), filterSaved(items, quotes, "", false, SavedOrder.LARGEST_DROP))
        assertEquals(0L, SavedPrice(100, 0, 1).drop)
    }
}
