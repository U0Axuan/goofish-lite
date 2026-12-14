package io.github.u0axuan.goofishlite.data.protocol
import io.github.u0axuan.goofishlite.data.model.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class SkuParserTest {
    @Test fun priceInFenAndPropertyNames() {
        val result = SkuParser.parse(JSONObject("""{"skuList":[{"skuId":1,"priceInCent":990,"quantity":1,"propertyList":[{"propertyText":"型号","valueText":"手机壳"}]},{"skuId":2,"priceInCent":239900,"quantity":2,"propertyList":[{"propertyText":"型号","actualValueText":"手机整机"}]},{"skuId":3,"price":1,"quantity":0}]}"""))
        assertEquals(SkuStatus.MULTIPLE, result.status)
        assertEquals("¥9.9–¥2399", result.priceRange)
        assertEquals("型号：手机整机", result.rows[1].label)
        assertEquals("¥2399", result.rows[1].priceText)
    }
    @Test fun missingDataNeverBecomesConfirmedPrice() {
        assertEquals(SkuStatus.UNKNOWN, SkuParser.parse(JSONObject("""{"soldPrice":"9.9"}""")).status)
        assertNull(SkuParser.parse(JSONObject("""{"skuList":[{"skuId":1,"priceInCent":99,"quantity":1},{"skuId":2,"quantity":1}]}""")).priceRange)
        assertNull(SkuParser.parse(JSONObject("""{"skuList":[{"skuId":1,"price":99,"quantity":0}]}""")).priceRange)
        assertNull(SkuParser.parse(JSONObject("""{"skuList":[{"skuId":1,"price":99}]}""")).priceRange)
        assertEquals(SkuStatus.MULTIPLE, SkuParser.parse(JSONObject(),true).status)
    }
    @Test fun filterIsOptInAndDoesNotHideUnverifiedSingles() {
        val item = GoofishItem("1","手机壳","¥9.9")
        assertFalse(QualityFilter(hideMultiSku = true).hides(item))
        assertTrue(QualityFilter(hideMultiSku = true).hides(item.copy(multiSkuHint=true)))
        assertFalse(QualityFilter().hides(item.copy(multiSkuHint=true)))
    }
}
