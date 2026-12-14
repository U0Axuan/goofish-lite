package io.github.u0axuan.goofishlite.data.protocol
import io.github.u0axuan.goofishlite.data.model.GoofishItem
import io.github.u0axuan.goofishlite.data.model.QualityFilter
import org.junit.Assert.*
import org.junit.Test
class SessionAndFilterTest {
    @Test fun separatesTokenFromExpiredSession() {
        assertEquals(SessionFailure.TOKEN, classifySessionFailure("FAIL_SYS_TOKEN_EXOIRED"))
        assertEquals(SessionFailure.TOKEN, classifySessionFailure("FAIL_SYS_TOKEN_EMPTY"))
        assertEquals(SessionFailure.EXPIRED, classifySessionFailure("FAIL_SYS_SESSION_EXPIRED"))
        assertEquals(SessionFailure.VERIFICATION, classifySessionFailure("FAIL_SYS_USER_VALIDATE"))
        assertEquals(SessionFailure.OTHER, classifySessionFailure("HTTP 503"))
    }
    @Test fun filterIsConservativeAndReversible() {
        val cheap = GoofishItem("1", "正常闲置手机壳", "¥0.5", "https://example.org/a")
        val spam = cheap.copy(title = "测试商品勿拍")
        assertFalse(QualityFilter().hides(cheap))
        assertTrue(QualityFilter().hides(spam))
        assertFalse(QualityFilter(enabled = false).hides(spam))
        assertFalse(QualityFilter().hides(cheap.copy(imageUrl = "")))
        assertTrue(QualityFilter(missingImage = true).hides(cheap.copy(imageUrl = "")))
        assertTrue(QualityFilter(invalidPrice = true).hides(cheap.copy(price = "0")))
        assertTrue(QualityFilter(keywords = listOf("手机壳")).hides(cheap))
    }
}
