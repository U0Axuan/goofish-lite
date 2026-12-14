package io.github.u0axuan.goofishlite.ui.screens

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
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        FilterChip(selected = filter.enabled, onClick = { open = true },
            label = { Text(if (filter.enabled) "内容过滤 · 开启" else "内容过滤 · 关闭") })
        if (hiddenCount > 0) Text("已隐藏 " + hiddenCount + " 件", modifier = Modifier.padding(start = 8.dp).weight(1f),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (open) {
        var draft by remember { mutableStateOf(filter) }
        var words by remember { mutableStateOf(filter.keywords.joinToString("\n")) }
        AlertDialog(onDismissRequest = { open = false }, title = { Text("低质量内容过滤") },
            text = {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("仅过滤本机首页与搜索，不影响账号收藏或闲鱼数据。规则可能误判，可随时关闭。",
                        style = MaterialTheme.typography.bodySmall)
                    FilterToggle("启用过滤", draft.enabled) { draft = draft.copy(enabled = it) }
                    FilterToggle("明显广告、引流和非交易内容", draft.suspicious) { draft = draft.copy(suspicious = it) }
                    FilterToggle("隐藏没有主图的商品", draft.missingImage) { draft = draft.copy(missingImage = it) }
                    FilterToggle("隐藏缺失或无效价格（含零元）", draft.invalidPrice) { draft = draft.copy(invalidPrice = it) }
                    OutlinedTextField(value = words, onValueChange = { words = it.take(1000) },
                        modifier = Modifier.fillMaxWidth(), label = { Text("屏蔽关键词（每行一个）") },
                        minLines = 2, maxLines = 4)
                    Text("匹配标题或卖家名称；默认不会过滤正常低价闲置。", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = {
                store.setQualityFilter(draft.copy(keywords = words.lineSequence().map { it.trim() }
                    .filter { it.isNotBlank() }.distinct().take(50).toList()))
                open = false
            }) { Text("保存") } },
            dismissButton = { TextButton(onClick = { open = false }) { Text("取消") } })
    }
}

@Composable
private fun FilterToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
