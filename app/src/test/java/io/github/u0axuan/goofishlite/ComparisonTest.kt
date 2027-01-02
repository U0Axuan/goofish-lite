package io.github.u0axuan.goofishlite

import io.github.u0axuan.goofishlite.data.model.GoofishItem
import io.github.u0axuan.goofishlite.ui.screens.BrowseState
import io.github.u0axuan.goofishlite.ui.screens.comparisonPrices
import org.junit.Assert.*
import org.junit.Test

class ComparisonTest {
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
