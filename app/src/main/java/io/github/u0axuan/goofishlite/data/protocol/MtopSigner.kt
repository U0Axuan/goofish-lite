package io.github.u0axuan.goofishlite.data.protocol

import java.nio.charset.StandardCharsets
import java.security.MessageDigest

/**
 * MTop request-signature primitive, isolated so it can be tested independently.
 * The app must not persist or log the token or source string used for signing.
 */
object MtopSigner {
    fun sign(token: String?, timestamp: String, appKey: String, data: String): String {
        val source = "${token.orEmpty()}&$timestamp&$appKey&$data"
        val digest = MessageDigest.getInstance("MD5")
            .digest(source.toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString(separator = "") { byte -> "%02x".format(byte) }
    }
}
