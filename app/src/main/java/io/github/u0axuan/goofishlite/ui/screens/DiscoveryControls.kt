package io.github.u0axuan.goofishlite.ui.screens
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import io.github.u0axuan.goofishlite.ui.localized

import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.u0axuan.goofishlite.data.model.*
import io.github.u0axuan.goofishlite.data.storage.LocalDataStore

@Composable
fun Folded(results:Results, expanded:Boolean, toggle:()->Unit) {
    if (results.folded.isEmpty()) return
    var open by remember { mutableStateOf(false) }
    TextButton(onClick = { open = true }) { Text(if (expanded) localized("恢复过滤","Restore filters") else localized("查看原因","Why hidden?")) }
    if (open) AlertDialog(onDismissRequest = { open=false }, title = { Text(localized("本页过滤详情","Hidden items")) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) {
            results.folded.values.groupingBy { it }.eachCount().forEach { (k,v) -> Text(localized("$k · $v 件","${io.github.u0axuan.goofishlite.ui.statusLabel(k)} · $v items")) }
            Text(localized("临时显示会包含手动屏蔽的内容。","This also reveals manually blocked items."),style=MaterialTheme.typography.bodySmall)
        } }, confirmButton = { TextButton(onClick = { toggle(); open=false }) { Text(if(expanded) localized("恢复过滤","Restore filters") else localized("临时显示全部","Show all temporarily")) } })
}

@Composable
fun SearchPlans(b:BrowseState, local:LocalDataStore, busy:Boolean, run:()->Unit) {
    var open by remember { mutableStateOf(false) }
    TextButton(enabled = !busy, onClick = { open=true }) { Text(if(b.fresh.value.isEmpty()) localized("筛选与订阅","Filters & alerts") else localized("订阅新增 ","New: ")+b.fresh.value.size) }
    if (!open) return
    var draft by remember { mutableStateOf(b.lens.value) }
    var plans by remember { mutableStateOf(local.plans()) }
    var note by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = { open=false }, title = { Text(localized("筛选与订阅","Filters & alerts")) }, text = {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(localized("仅筛选已加载商品。多个词用空格隔开，地区优先于价格。","Filters apply to loaded items. Separate terms with spaces. Location takes priority over price."),style=MaterialTheme.typography.bodySmall)
            OutlinedTextField(draft.must,{draft=draft.copy(must=it.take(100))},label={Text(localized("标题必须包含","All required words"))},singleLine=true)
            OutlinedTextField(draft.exclude,{draft=draft.copy(exclude=it.take(100))},label={Text(localized("排除词","Exclude words"))},singleLine=true)
            OutlinedTextField(draft.city,{draft=draft.copy(city=it.take(24))},label={Text(localized("优先地区","Preferred area"))},singleLine=true)
            FilterChip(selected=draft.unread,onClick={draft=draft.copy(unread=!draft.unread)},label={Text(localized("仅看未浏览","Unseen only"))})
            FilterChip(selected=draft.verified,onClick={draft=draft.copy(verified=!draft.verified)},label={Text(localized("按已核实规格最低价排序","Lowest verified option first"))})
            Text(localized("只采用近 24 小时查看详情时取得的完整规格，未知排后。","Uses complete options checked within 24 hours. Unknown prices appear last."),style=MaterialTheme.typography.bodySmall)
            HorizontalDivider()
            Text(localized("本机订阅","Saved searches"),style=MaterialTheme.typography.titleMedium)
            Text(localized("先搜索再保存。点订阅手动刷新，对比首屏返回的商品 ID，最多记住 500 条。","Search first, then save. Tap a saved search to compare the first page against up to 500 previous IDs."),style=MaterialTheme.typography.bodySmall)
            TextButton(enabled = b.submitted.value.isNotBlank() && b.page.intValue > 0 && b.error.value.isBlank(),
                onClick = {
                    b.lens.value=draft
                    val plan=b.plan()
                    val set=discover(b.items.value,local.qualityFilter.value,plan.query,draft,local.viewedItems().map{it.id}.toSet())
                    local.savePlan(plan,set.shown.map { it.id }.toSet())
                    plans=local.plans()
                    note=localized("已保存当前条件","Saved")
                }) { Text(localized("保存当前搜索","Save this search")) }
            if(note.isNotBlank()) Text(note)
            plans.forEach { w ->
                Row(Modifier.fillMaxWidth()) {
                    TextButton(modifier=Modifier.weight(1f),onClick={b.restore(w);open=false;run()}) {
                        Text(listOf(w.query,w.lens.must,w.lens.city,w.lens.exclude.takeIf{it.isNotBlank()}?.let{localized("排除 ","Exclude ")+it}.orEmpty(),
                            if(w.low+w.high!="") "¥"+w.low+"–"+w.high else "").filter{it.isNotBlank()}.joinToString(" · "))
                    }
                    TextButton(onClick={local.removePlan(w);plans=local.plans()}) { Text(localized("删除","Delete")) }
                }
            }
        }
    },confirmButton={TextButton(onClick={b.lens.value=draft;b.toTop.intValue++;open=false}){Text(localized("应用","Apply"))}},
        dismissButton={TextButton(onClick={draft=Lens()}){Text(localized("重置条件","Reset"))}})
}

@Composable
fun ComparisonTray(picks: List<GoofishItem>, remove: (GoofishItem) -> Unit, exit: () -> Unit, compare: () -> Unit) {
    Surface(tonalElevation = 3.dp) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
            if (picks.isNotEmpty()) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    picks.forEachIndexed { i, item ->
                        InputChip(selected = true, onClick = { remove(item) }, shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.semantics { contentDescription = localized("移除","Remove ") + item.title },
                            label = {
                                Text("${i + 1} · " + item.title, Modifier.widthIn(max = 104.dp),
                                    maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            }, trailingIcon = { Text("×") })
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                TextButton(onClick = exit) { Text(localized("退出","Exit")) }
                Text(if (picks.isEmpty()) localized("点选 2–4 件","Pick 2–4") else "${picks.size} / 4",
                    Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                Button(onClick = compare, enabled = picks.size >= 2, shape = MaterialTheme.shapes.medium) {
                    Text(localized("查看对比","Compare"))
                }
            }
        }
    }
}

fun comparisonPrices(items: List<GoofishItem>): Map<String, Long> =
    items.filterNot { it.multiSkuHint }.mapNotNull { item ->
        listingCents(item.price)?.let { item.id to it }
    }.toMap()

@Composable
fun CompareItems(items: List<GoofishItem>, local: LocalDataStore, close: () -> Unit) {
    val prices = remember(items) { comparisonPrices(items) }
    val minimum = prices.values.minOrNull()?.takeIf { prices.size >= 2 }
    AlertDialog(onDismissRequest = close,
        title = { Text(localized("商品对比 · ","Compare · ") + items.size) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(localized("按选取时的挂牌价比较，不含运费。多规格及价格不明的商品不计算价差。",
                    "Listed prices when selected, excluding shipping. Variant and unknown prices are excluded."),
                    style = MaterialTheme.typography.bodySmall)
                items.forEachIndexed { i, item ->
                    HorizontalDivider()
                    Text("${i + 1} · " + item.title, style = MaterialTheme.typography.titleSmall)
                    val price = prices[item.id]
                    val hint = when {
                        item.multiSkuHint -> localized("请核对规格","Check variants")
                        price == null -> localized("价格待确认","Unconfirmed")
                        minimum == null -> ""
                        price == minimum -> localized("最低挂牌价","Lowest listed")
                        else -> "+" + formatCents(price - minimum)
                    }
                    Text(listOf(item.price, hint).filter { it.isNotBlank() }.joinToString("  ·  "),
                        style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    val meta = listOf(item.location, item.sellerName).filter { it.isNotBlank() }.joinToString(" · ")
                    if (meta.isNotEmpty()) Text(meta)
                    val record = remember(item.id) { local.quote(item.id) }
                    if (record.isNotBlank()) Text(record, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = { TextButton(onClick = close) { Text(localized("完成","Done")) } })
}
