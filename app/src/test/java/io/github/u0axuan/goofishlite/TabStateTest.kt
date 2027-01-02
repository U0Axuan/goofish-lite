package io.github.u0axuan.goofishlite

import io.github.u0axuan.goofishlite.ui.screens.*
import io.github.u0axuan.goofishlite.data.model.GoofishItem
import org.junit.Assert.*
import org.junit.Test

class TabStateTest {
    @Test fun ignoreExtraHeadersAndPreviewCards() {
        val positions = listingPositions((1..8).map { GoofishItem("$it", "demo", "1") })
        assertEquals(-1, lastListing(positions, listOf("home-header","preview-5","home-local")))
        assertEquals(3, lastListing(positions, listOf("preview-8","4","3","home-more")))
    }

    @Test fun cacheExpiresAndStaysInAccount() {
        val state = FavoritesState(true)
        assertFalse(state.fresh(0))
        state.fetchedAt = 100L
        assertTrue(state.fresh(60099))
        assertFalse(state.fresh(60100))
        assertFalse(FavoritesState(true).fresh(101))
    }
}
