package io.github.u0axuan.goofishlite.data.model

data class QualityFilter(
    val enabled: Boolean = true,
    val suspicious: Boolean = true,
    val missingImage: Boolean = false,
    val invalidPrice: Boolean = false,
    val keywords: List<String> = emptyList()
) {
    fun hides(item: GoofishItem): Boolean {
        if (!enabled) return false
        val text = (item.title + " " + item.sellerName).lowercase()
        if (item.title.isBlank()) return true
        if (suspicious && suspiciousPhrases.any { text.contains(it) }) return true
        if (missingImage && item.imageUrl.isBlank()) return true
        if (invalidPrice) {
            val price = item.price.replace("¥", "").replace("￥", "").replace(",", "").trim().toDoubleOrNull()
            if (price == null || !price.isFinite() || price <= 0) return true
        }
        return keywords.any { it.isNotBlank() && text.contains(it.trim().lowercase()) }
    }
    companion object {
        private val suspiciousPhrases = listOf("加微信交易", "微信私下交易", "仅展示不卖", "测试商品勿拍",
            "广告招租", "刷单兼职", "引流广告", "非卖品勿拍", "拍下不发货", "仅供展示勿拍")
    }
}
