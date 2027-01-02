package io.github.u0axuan.goofishlite

import io.github.u0axuan.goofishlite.data.model.*
import org.junit.Assert.*
import org.junit.Test

class SellingTest {
    @Test fun exactCents() {
        assertEquals(29L, saleCents("0.29"))
        assertEquals(1999L, saleCents("19.99"))
        assertEquals(100L, saleCents("1"))
        assertEquals(120L, saleCents("1.2"))
        for (value in listOf("", "0", "-1", "1.234", "1..1", "1e3", "9999999999", "1,23")) {
            assertNull(saleCents(value))
        }
    }

    @Test fun sellerFilters() {
        val rows = listOf(GoofishItem("111", "Phone", "9", itemStatus = 0),
            GoofishItem("222","Phone case","2", itemStatus = 1), GoofishItem("333","Book","5"))
        assertEquals(rows.take(1), sellerListings(rows, " PHONE ", SellerFilter.ACTIVE))
        assertEquals(rows.takeLast(1), sellerListings(rows, "33", SellerFilter.OTHER))
        assertEquals(emptyList<GoofishItem>(), sellerListings(rows, "Book", SellerFilter.SOLD))
    }
}
