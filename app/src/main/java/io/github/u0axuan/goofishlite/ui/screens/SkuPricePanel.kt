package io.github.u0axuan.goofishlite.ui.screens
import io.github.u0axuan.goofishlite.ui.localized
import androidx.compose.ui.unit.sp

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.u0axuan.goofishlite.data.model.*

@Composable
fun ListingPrice(item: GoofishItem, modifier: Modifier = Modifier) {
    Column(modifier.testTag("listing-price"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(if (item.multiSkuHint) localized("可能多规格 · 展示价","Variants · asking price") else localized("展示价 · 规格待核实","Unverified asking price"),
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(item.price.ifBlank { localized("价格暂无","Unknown price") }, style = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
fun SkuPricePanel(item: GoofishItem, summary: SkuSummary?, modifier: Modifier = Modifier, useOption: ((ItemSku) -> Unit)? = null) {
    var selected by remember(item.id, summary) { mutableStateOf<Int?>(null) }
    Column(modifier.fillMaxWidth().testTag("sku-panel"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val selectedRow = selected?.let { summary?.rows?.getOrNull(it) }
        val range = summary?.priceRange
        Text(when {
            selectedRow != null -> localized("已选规格价格","Selected option")
            range != null -> localized("可售规格价格","Available options")
            summary?.status == SkuStatus.MULTIPLE -> localized("多规格 · 价格待核实","Multiple options · unknown price")
            summary?.status == SkuStatus.SINGLE -> localized("规格价格待核实","Unknown option price")
            else -> localized("展示价 · 规格未核实","Unverified listing price")
        }, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(selectedRow?.priceText ?: range ?: item.price.ifBlank { localized("价格暂无","Unknown price") },
            style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.testTag("detail-price"))
        val cheapest = summary?.rows?.filter { (it.quantity ?: 0) > 0 && it.cents != null }?.minByOrNull { it.cents!! }
        if (range != null && cheapest != null && listOf("定金","订金","包装盒","保护壳","配件","手机壳").any { it in cheapest.label }) {
            Text(localized("最低价对应「","Lowest price: ") + cheapest.label + localized("」，请核对是否为所需商品。",". Check the option before buying."), color = MaterialTheme.colorScheme.error)
        }
        if (summary?.rows?.isNotEmpty() == true) {
            Text(localized("选择实际规格（","Choose option (") + summary.rows.size + localized(" 项）"," items)"), style = MaterialTheme.typography.titleMedium)
            if (range == null) Text(localized("部分规格价格或库存未返回，无法确认完整价格区间。","Details incomplete. The full range is unknown."),
                style = MaterialTheme.typography.bodySmall)
            if (useOption != null && selectedRow != null) {
                if (selectedRow.canCompare()) {
                    Button(onClick = { useOption(selectedRow) }, modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium) {
                        Text(localized("按此规格对比","Compare this option") + " · " + selectedRow.priceText)
                    }
                } else Text(localized("价格或库存不明确，暂不能用于对比。","Price or stock unavailable for comparison."))
            }
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                summary.rows.forEachIndexed { i, sku ->
                    val available = sku.quantity != 0
                    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).selectable(
                        selected = selected == i, enabled = available,
                        onClick = { selected = i }, role = Role.RadioButton)
                        .padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = selected == i, onClick = null, enabled = available)
                        Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                            Text(sku.label, style = MaterialTheme.typography.bodyLarge)
                            Text(sku.priceText + " · " + when (sku.quantity) {
                                null -> localized("库存未知","Unknown stock")
                                0 -> localized("无库存","Sold out")
                                else -> localized("库存 ","Stock: ") + sku.quantity
                            }, style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        } else Text(localized("当前接口未返回可核对的规格明细，展示价可能仅对应最便宜的型号或配件。请打开原商品核对。","No verified options. Listing price may differ."),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(localized("规格及价格由卖家设置，不代表最终成交价；实际型号、运费和交易条件以闲鱼原商品为准。","Prices are set by sellers. Check the final price in the official app."),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun productGridMinWidth(): androidx.compose.ui.unit.Dp {
    return if (LocalDensity.current.fontScale >= 1.3f) 260.dp else 152.dp
}
