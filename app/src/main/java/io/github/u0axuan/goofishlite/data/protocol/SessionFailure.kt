package io.github.u0axuan.goofishlite.data.protocol
enum class SessionFailure { OTHER, TOKEN, EXPIRED, VERIFICATION, RESTRICTED }
fun classifySessionFailure(ret: String): SessionFailure = when {
    ret.substringBefore("::").contains("RGV587", true) -> SessionFailure.RESTRICTED
    ret.substringBefore("::").contains("USER_VALIDATE", true) -> SessionFailure.VERIFICATION
    ret.contains("FAIL_SYS_SESSION_EXPIRED", true) -> SessionFailure.EXPIRED
    listOf("FAIL_SYS_TOKEN_EMPTY", "FAIL_SYS_TOKEN_ILLEGAL", "FAIL_SYS_TOKEN_EXPIRED",
        "FAIL_SYS_TOKEN_EXOIRED").any { ret.contains(it, true) } -> SessionFailure.TOKEN
    else -> SessionFailure.OTHER
}
