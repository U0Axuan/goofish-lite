package io.github.u0axuan.goofishlite.data.protocol
import org.junit.Assert.*
import org.junit.Test
class OriginalItemLinksTest {
    @Test fun canonicalLinks() {
        assertEquals("https://www.goofish.com/item?id=123456789", OriginalItemLinks.web("123456789"))
        assertEquals("fleamarket://awesome_detail?id=123456789", OriginalItemLinks.app("123456789"))
        assertNull(OriginalItemLinks.web("123&redirect=evil"))
        assertNull(OriginalItemLinks.app(""))
    }
    @Test fun distinguishesRestrictionFromExpiry() {
        assertEquals(SessionFailure.RESTRICTED, classifySessionFailure("FAIL_SYS_RGV587::请求被拦截"))
        assertEquals(SessionFailure.VERIFICATION, classifySessionFailure("FAIL_SYS_USER_VALIDATE"))
        assertEquals(SessionFailure.EXPIRED, classifySessionFailure("FAIL_SYS_SESSION_EXPIRED"))
    }
}
