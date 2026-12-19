package io.github.u0axuan.goofishlite.data.model

data class QualityFilter(
    val enabled: Boolean = true,
    val suspicious: Boolean = true,
    val missingImage: Boolean = false,
    val invalidPrice: Boolean = false,
    val keywords: List<String> = emptyList(),
    val hideMultiSku: Boolean = false,
    val hideOffers: Boolean = false,
    val clean: Boolean = false,
    val blocked: Set<String> = emptySet()
) {
    fun hides(item: GoofishItem): Boolean {
        if (!enabled) return false
        if ("item:" + item.id in blocked || (item.sellerId.isNotBlank() && "seller:" + item.sellerId in blocked)) return true
        if (hideOffers && listOf("求购", "高价回收", "上门回收", "长期收购").any { item.title.trim().startsWith(it) }) return true
        if (hideMultiSku && (item.multiSkuHint || item.price.contains("起") || listOf("多规格","多型号","多个型号").any { item.title.contains(it) })) return true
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
            "广告招租", "刷单兼职", "引流广告", "非卖品勿拍", "拍下不发货", "仅供展示勿拍", "标价为配件", "标价是定金", "标价非实际价格", "标价是配件", "标价为订金", "标价为定金", "标价仅供参考请私聊")
    }
}
