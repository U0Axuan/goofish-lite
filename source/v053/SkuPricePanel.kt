package io.github.u0axuan.goofishlite.ui.screens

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
        Text(if (item.multiSkuHint) "可能多规格 · 展示价" else "展示价 · 规格待核实",
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(item.price.ifBlank { "价格暂无" }, style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
fun SkuPricePanel(item: GoofishItem, summary: SkuSummary?, modifier: Modifier = Modifier) {
    var selected by remember(item.id, summary) { mutableStateOf<Int?>(null) }
    Column(modifier.fillMaxWidth().testTag("sku-panel"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val selectedRow = selected?.let { summary?.rows?.getOrNull(it) }
        val range = summary?.priceRange
        Text(when {
            selectedRow != null -> "已选规格价格"
            range != null -> "可售规格价格"
            summary?.status == SkuStatus.MULTIPLE -> "多规格 · 价格待核实"
            summary?.status == SkuStatus.SINGLE -> "规格价格待核实"
            else -> "展示价 · 规格未核实"
        }, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(selectedRow?.priceText ?: range ?: item.price.ifBlank { "价格暂无" },
            style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.testTag("detail-price"))
        if (summary?.rows?.isNotEmpty() == true) {
            Text("选择实际规格（" + summary.rows.size + " 项）", style = MaterialTheme.typography.titleMedium)
            if (range == null) Text("部分规格价格或库存未返回，无法确认完整价格区间。",
                style = MaterialTheme.typography.bodySmall)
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
                                null -> "库存未知"
                                0 -> "无库存"
                                else -> "库存 " + sku.quantity
                            }, style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        } else Text("当前接口未返回可核对的规格明细，展示价可能仅对应最便宜的型号或配件。请打开原商品核对。",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("规格及价格由卖家设置，不代表最终成交价；实际型号、运费和交易条件以闲鱼原商品为准。",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun productGridMinWidth(): androidx.compose.ui.unit.Dp {
    return if (LocalDensity.current.fontScale >= 1.3f) 260.dp else 152.dp
}
