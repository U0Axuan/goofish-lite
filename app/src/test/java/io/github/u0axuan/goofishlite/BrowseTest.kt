package io.github.u0axuan.goofishlite

import io.github.u0axuan.goofishlite.data.model.*
import org.junit.Assert.*
import org.junit.Test

class BrowseTest {
    @Test fun localFiltersAreReversible() {
        val a = GoofishItem("a","求购耳机","¥1",sellerId = "s")
        assertFalse(QualityFilter().hides(a))
        assertTrue(QualityFilter(hideOffers = true).hides(a))
        assertTrue(QualityFilter(blocked = setOf("seller:s")).hides(a))
        assertFalse(QualityFilter(enabled = false, blocked = setOf("item:a")).hides(a))
        assertFalse(QualityFilter(hideOffers = true).hides(a.copy(title = "拒绝回收，正常出售")))
    }
    @Test fun historyAndEchoPreserveDistinctMessages() {
        val one = ChatMessage("1","room","me","ok",1000,true)
        val two = one.copy(id = "2",timestamp = 1400)
        val local = one.copy(id = "local-1")
        assertEquals(listOf(one,two),mergeChat(listOf(local,two),listOf(one,two)))
        assertEquals(2,mergeChat(listOf(one.copy(id="")),listOf(two.copy(id=""))).size)
        assertEquals(2,mergeChat(listOf(local),listOf(two.copy(conversationId="other"))).size)
    }

    @Test fun collapseWithEvidenceAndOptOut() {
        val a = GoofishItem("a","iPhone 15","¥100","https://example.org/a?size=100")
        val b = a.copy(id="b",imageUrl="https://example.org/a?size=500")
        val c = a.copy(id="c",title="iPhone 15 手机壳")
        val rows = listOf(a,b,c)
        val filter = QualityFilter(clean=true)
        assertEquals(listOf(a),discover(rows,filter,"iphone",Lens(),emptySet()).shown)
        assertEquals(3,discover(rows,QualityFilter(),"iphone",Lens(),emptySet()).shown.size)
        assertEquals(listOf(c),discover(rows,filter,"手机壳",Lens(must="手机壳"),emptySet()).shown)
    }
    @Test fun searchPlanRoundtripAndLocalSorting() {
        val w = Watch("耳机",Lens("耳机","维修","西安",true,true),"20","300","7",setOf("filterPersonal"),"create","desc")
        assertEquals(w,Watch.decode(w.encode()))
        val a=GoofishItem("a","耳机","¥12")
        val b=a.copy(id="b",location="西安")
        val c=a.copy(id="c",title="维修耳机")
        val d=a.copy(id="d")
        assertEquals(listOf(b,d,a),discover(listOf(a,c,d,b),QualityFilter(),w.query,w.lens,emptySet(), mapOf("d" to 900L)).shown)
        assertEquals(1250L,listingCents("¥12.50"))
        assertNull(listingCents("¥0.01起"))
        assertNull(listingCents("-5"))
    }
}
