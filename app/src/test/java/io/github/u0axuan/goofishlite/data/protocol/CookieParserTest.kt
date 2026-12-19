package io.github.u0axuan.goofishlite.data.protocol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CookieParserTest {
    @Test
    fun parsesCookieValuesContainingEquals() {
        val parsed = CookieParser.parse("a=1; token=abc==; b=hello%20world")
        assertEquals("1", parsed["a"])
        assertEquals("abc==", parsed["token"])
        assertEquals("hello world", parsed["b"])
    }

    @Test
    fun extractsMtopTokenBeforeUnderscore() {
        assertEquals("abc123", CookieParser.mtopToken("_m_h5_tk=abc123_1700000000000; cna=x"))
    }

    @Test
    fun handlesMissingCookie() {
        assertTrue(CookieParser.parse(null).isEmpty())
        assertEquals("", CookieParser.mtopToken("other=value"))
    }
}
