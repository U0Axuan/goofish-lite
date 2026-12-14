package io.github.u0axuan.goofishlite.data.model

import java.math.BigDecimal
import org.json.JSONObject

enum class SkuStatus { UNKNOWN, SINGLE, MULTIPLE }

data class ItemSku(val id: String, val label: String, val cents: Long?, val quantity: Int?) {
    val priceText: String get() = cents?.let { formatCents(it) } ?: "价格未返回"
}

fun formatCents(cents: Long): String = "¥" + BigDecimal.valueOf(cents, 2).stripTrailingZeros().toPlainString()

data class SkuSummary(val status: SkuStatus = SkuStatus.UNKNOWN, val rows: List<ItemSku> = emptyList(), val complete: Boolean = false) {
    val priceRange: String? get() {
        // Never use a sold-out row as the minimum price, or assert a complete range
        // when an eligible variant has an unknown price/stock or the response is partial.
        val available = rows.filter { it.quantity != 0 }
        if (!complete || available.isEmpty() || available.any { it.cents == null || it.quantity == null }) return null
        val values = available.mapNotNull { it.cents }
        val low = values.minOrNull() ?: return null
        val high = values.maxOrNull() ?: return null
        return if (low == high) formatCents(low) else formatCents(low) + "–" + formatCents(high)
    }
}

object SkuParser {
    private fun clean(o: JSONObject, key: String): String =
        if (o.isNull(key)) "" else o.optString(key).trim().takeUnless { it == "null" }.orEmpty()
    fun listHint(o: JSONObject, price: String): Boolean {
        val explicit = listOf("hasMultiSku", "multiSku", "isMultiSku").any { o.optBoolean(it, false) }
        return explicit || (o.optJSONArray("skuList")?.length() ?: 0) > 1 ||
            (o.optJSONArray("itemSkuList")?.length() ?: 0) > 1 || price.contains("起") ||
            listOf("多规格", "多型号", "多个型号").any { clean(o, "title").contains(it) }
    }
    fun parse(item: JSONObject, hinted: Boolean = false): SkuSummary {
        val list = item.optJSONArray("skuList") ?: item.optJSONArray("itemSkuList")
        val positive = hinted || listHint(item, clean(item, "soldPrice"))
        if (list == null) return SkuSummary(if (positive) SkuStatus.MULTIPLE else SkuStatus.UNKNOWN)
        if (list.length() == 0) {
            return SkuSummary(if (positive) SkuStatus.MULTIPLE else SkuStatus.UNKNOWN)
        }
        val rows = buildList {
            for (i in 0 until minOf(list.length(), 200)) {
                val row = list.optJSONObject(i) ?: continue
                val properties = row.optJSONArray("propertyList")
                val label = buildList {
                    if (properties != null) for (j in 0 until properties.length()) {
                        val prop = properties.optJSONObject(j) ?: continue
                        val name = clean(prop,"propertyText").ifBlank { clean(prop,"propertyName") }
                        val value = clean(prop,"actualValueText").ifBlank { clean(prop,"valueText") }.ifBlank { clean(prop,"valueName") }
                        if (value.isNotBlank()) add(if (name.isBlank()) value else "$name：$value")
                    }
                }.joinToString(" / ").ifBlank { clean(row,"skuTitle").ifBlank { "规格 " + (i+1) + "（名称未返回）" } }
                // Both priceInCent and the legacy skuList.price are documented in fen.
                // Do not use the top-level soldPrice as a SKU fallback.
                val raw = if (row.has("priceInCent")) clean(row,"priceInCent") else clean(row,"price")
                val cents = raw.toLongOrNull()?.takeIf { it >= 0 }
                val qty = clean(row,"quantity").toIntOrNull()?.takeIf { it >= 0 }
                add(ItemSku(clean(row,"skuId"), label, cents, qty))
            }
        }
        val status = if (positive || list.length() > 1) SkuStatus.MULTIPLE else SkuStatus.SINGLE
        return SkuSummary(status, rows, rows.size == list.length() && rows.all { it.id.isNotBlank() } && rows.map { it.id }.distinct().size == rows.size)
    }
}
