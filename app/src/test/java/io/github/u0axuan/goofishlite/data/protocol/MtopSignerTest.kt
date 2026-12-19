package io.github.u0axuan.goofishlite.data.protocol

import org.junit.Assert.assertEquals
import org.junit.Test

class MtopSignerTest {
    @Test
    fun generatesStableMd5Signature() {
        assertEquals(
            "9073f48b316ca85e7e5c133d7cd1f238",
            MtopSigner.sign(
                token = "token123",
                timestamp = "1700000000000",
                appKey = "12574478",
                data = "{\"keyword\":\"iPhone\"}"
            )
        )
    }

    @Test
    fun supportsEmptyToken() {
        assertEquals(
            MtopSigner.sign(null, "1", "2", "{}"),
            MtopSigner.sign("", "1", "2", "{}")
        )
    }
}
