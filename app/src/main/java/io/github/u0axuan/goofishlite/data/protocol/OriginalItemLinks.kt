package io.github.u0axuan.goofishlite.data.protocol
object OriginalItemLinks {
    private val validId = Regex("[0-9]{1,24}")
    fun web(id: String): String? = id.takeIf { validId.matches(it) }?.let { "https://www.goofish.com/item?id=$it" }
    fun app(id: String): String? = id.takeIf { validId.matches(it) }?.let { "fleamarket://awesome_detail?id=$it" }
}
