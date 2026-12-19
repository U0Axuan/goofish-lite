package io.github.u0axuan.goofishlite.data.protocol

import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/** Small, side-effect-free cookie parser. Never log the returned values. */
object CookieParser {
    fun parse(cookieHeader: String?): Map<String, String> {
        if (cookieHeader.isNullOrBlank()) return emptyMap()

        return cookieHeader.split(';')
            .mapNotNull { part ->
                val trimmed = part.trim()
                val separator = trimmed.indexOf('=')
                if (separator <= 0) return@mapNotNull null

                val name = trimmed.substring(0, separator).trim()
                val rawValue = trimmed.substring(separator + 1).trim()
                if (name.isEmpty()) return@mapNotNull null

                val decoded = runCatching {
                    URLDecoder.decode(
                        rawValue.replace("+", "%2B"),
                        StandardCharsets.UTF_8.name()
                    )
                }.getOrDefault(rawValue)

                name to decoded
            }
            .toMap()
    }

    fun mtopToken(cookieHeader: String?): String {
        val value = parse(cookieHeader)["_m_h5_tk"] ?: return ""
        val separator = value.indexOf('_')
        return if (separator > 0) value.substring(0, separator) else value
    }
}
