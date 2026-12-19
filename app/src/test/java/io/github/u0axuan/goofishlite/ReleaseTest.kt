package io.github.u0axuan.goofishlite

import io.github.u0axuan.goofishlite.data.model.*
import org.junit.Test
import org.junit.Assert.*

class ReleaseTest {
    @Test fun images() {
        val cdn = "https://img.alicdn.com/sample.jpg"
        assertEquals(listOf(cdn),ChatImages.read(ChatImages.encode(cdn,300,200)))
        assertFalse(ChatImages.allowed("https://img.alicdn.com.invalid/foo"))
        assertFalse(ChatImages.allowed("file:///foo"))
        assertFalse(ChatImages.allowed("https://user@img.alicdn.com/"))
    }
    @Test fun sales() {
        val set = Receipts.parse("2025-01-02,X,500.00\n2025-02-02,X,701")
        assertEquals("¥600.5",Receipts.median(set))
        for (bad in listOf("2025-02-30,X,5","2025-01-02,X,-3","2025-01-02,X,NaN","2025-01-02,X,2,4"))
            assertTrue(runCatching { Receipts.parse(bad) }.isFailure)
    }
    @Test fun filterBenchmark() {
        val rows = List(1000){GoofishItem(it.toString(),"手机 "+it,"¥899","https://example.org/"+it)}
        val filter = QualityFilter(clean=true)
        repeat(3) { discover(rows,filter,"手机",Lens(),emptySet()) }
        val costs = List(9) {
            val start = System.nanoTime()
            assertEquals(1000,discover(rows,filter,"手机",Lens(),emptySet()).shown.size)
            (System.nanoTime()-start)/1000000
        }.sorted()
        println("FILTER_MEDIAN_MS="+costs[4])
        assertTrue(costs[4] < 100)
    }
}
