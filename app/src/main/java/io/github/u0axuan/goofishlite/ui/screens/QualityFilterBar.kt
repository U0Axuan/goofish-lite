package io.github.u0axuan.goofishlite.ui.screens
import io.github.u0axuan.goofishlite.ui.localized

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.u0axuan.goofishlite.data.model.QualityFilter
import io.github.u0axuan.goofishlite.data.storage.LocalDataStore

@Composable
fun QualityFilterBar(store: LocalDataStore, filter: QualityFilter, hiddenCount: Int = 0) {
    var open by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        FilterChip(shape = MaterialTheme.shapes.medium, selected = filter.enabled, onClick = { open = true },
            label = { Text(if (hiddenCount > 0 && filter.enabled) localized("过滤 · ","Hidden · ") + hiddenCount + localized(" 件"," items") else localized("内容过滤","Filters")) })
    }
    if (open) {
        var draft by remember { mutableStateOf(filter) }
        var words by remember { mutableStateOf(filter.keywords.joinToString("\n")) }
        AlertDialog(onDismissRequest = { open = false }, title = { Text(localized("低质量内容过滤","Content filters")) },
            text = {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(localized("仅过滤本机首页与搜索，不影响账号收藏或闲鱼数据。规则可能误判，可随时关闭。","Local feed and search only. Rules can make mistakes. Turn them off at any time."),
                        style = MaterialTheme.typography.bodySmall)
                    Row {
                        TextButton(onClick = { draft = QualityFilter(blocked = draft.blocked); words = "" }) { Text(localized("标准","Standard")) }
                        TextButton(onClick = { draft = draft.copy(enabled = true, suspicious = true, clean = true, hideOffers = true) }) { Text(localized("纯净","Clean")) }
                    }
                    FilterToggle(localized("折叠重复图文、疑似商家和配件","Fold duplicates, shops and accessories"), draft.clean) { draft = draft.copy(clean = it) }
                    draft.blocked.sorted().forEach { key ->
                        TextButton(onClick = { draft = draft.copy(blocked = draft.blocked - key) }) {
                            Text(localized("恢复","Restore ") + (if (key.startsWith("item:")) localized("商品 ","item ") else localized("卖家 ","seller ")) + key.substringAfter(":"))
                        }
                    }
                    FilterToggle(localized("启用过滤","Enable filtering"), draft.enabled) { draft = draft.copy(enabled = it) }
                    FilterToggle(localized("明显广告、引流和非交易内容","Ads, redirects and non-sale posts"), draft.suspicious) { draft = draft.copy(suspicious = it) }
                    FilterToggle(localized("隐藏求购及回收广告","Hide wanted and recycling ads"), draft.hideOffers) { draft = draft.copy(hideOffers = it) }
                    if (draft.blocked.isNotEmpty()) TextButton(onClick = { draft = draft.copy(blocked = emptySet()) }) {
                        Text(localized("恢复已隐藏的商品与卖家（","Restore blocked items and sellers (") + draft.blocked.size + "）")
                    }
                    FilterToggle(localized("隐藏没有主图的商品","Hide missing photos"), draft.missingImage) { draft = draft.copy(missingImage = it) }
                    FilterToggle(localized("隐藏缺失或无效价格（含零元）","Hide invalid or zero prices"), draft.invalidPrice) { draft = draft.copy(invalidPrice = it) }
                    FilterToggle(localized("隐藏有多规格线索的商品","Hide possible variants"), draft.hideMultiSku) { draft = draft.copy(hideMultiSku = it) }
                    Text(localized("仅依据列表明确线索过滤，未核实商品仍可能包含多规格。","Only explicit hints are checked. Some listings may still have variants."),style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(shape = MaterialTheme.shapes.medium, value = words, onValueChange = { words = it.take(1000) },
                        modifier = Modifier.fillMaxWidth(), label = { Text(localized("屏蔽关键词（每行一个）","Block words, one per line")) },
                        minLines = 2, maxLines = 4)
                    Text(localized("匹配标题或卖家名称；默认不会过滤正常低价闲置。","Matches titles and seller names. Low prices alone are allowed."), style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = {
                store.setQualityFilter(draft.copy(keywords = words.lineSequence().map { it.trim() }
                    .filter { it.isNotBlank() }.distinct().take(50).toList()))
                open = false
            }) { Text(localized("保存","Save")) } },
            dismissButton = { TextButton(onClick = { open = false }) { Text(localized("取消","Cancel")) } })
    }
}

@Composable
private fun FilterToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
