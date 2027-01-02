package io.github.u0axuan.goofishlite

import io.github.u0axuan.goofishlite.data.model.GoofishItem
import io.github.u0axuan.goofishlite.ui.screens.BrowseState
import io.github.u0axuan.goofishlite.ui.screens.comparisonPrices
import org.junit.Assert.*
import org.junit.Test

class ComparisonTest {
    @Test fun onlyPositiveInStockOptionsOverrideListingPrice() {
        val item = GoofishItem("a", "Phone", "¥9", multiSkuHint = true)
        val option = io.github.u0axuan.goofishlite.data.model.ItemSku("1", "Phone", 239900L, 1)
        fun prices(row: io.github.u0axuan.goofishlite.data.model.ItemSku) =
            comparisonPrices(listOf(item), mapOf("a" to row))
        assertEquals(239900L, prices(option)["a"])
        for (stock in listOf(null, 0, -1)) assertTrue(prices(option.copy(quantity = stock)).isEmpty())
        for (price in listOf(null, 0L, -1L)) assertTrue(prices(option.copy(cents = price)).isEmpty())
    }

    @Test fun selectionAndPriceRules() {
        val state = BrowseState()
        val rows = (1..5).map { GoofishItem(it.toString(), "Test", "¥9.90") }
        rows.forEach(state::togglePick)
        assertEquals(rows.take(4), state.picks.value)
        state.togglePick(rows.first().copy(price = "¥22"))
        state.togglePick(rows.last())
        assertEquals(rows.drop(1), state.picks.value)
        assertEquals(mapOf("1" to 990L), comparisonPrices(listOf(rows.first(),
            rows[1].copy(multiSkuHint = true), rows[2].copy(price = "面议"), rows[3].copy(price = "0"))))
    }
}
