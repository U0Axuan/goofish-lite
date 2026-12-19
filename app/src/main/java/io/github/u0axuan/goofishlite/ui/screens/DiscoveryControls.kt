package io.github.u0axuan.goofishlite.ui.screens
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
fun CompareItems(items:List<GoofishItem>, local:LocalDataStore, close:()->Unit) {
    AlertDialog(onDismissRequest=close,title={Text(localized("商品对比 · ","Compare · ")+items.size+localized(" 件"," items"))},text={
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text(localized("左右滑动查看，挂牌价不代表成交价。","Swipe sideways. Asking prices are not sale prices."), style=MaterialTheme.typography.bodySmall)
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                items.forEach { item ->
                    Column(Modifier.width(144.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                        Text(item.title,maxLines=3,minLines=3,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        Text(localized("挂牌 ","Listed ")+item.price,style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.primary)
                        Text(item.location.ifBlank{localized("地区未知","Unknown location")},maxLines=1)
                        Text(item.sellerName.ifBlank{localized("卖家未知","Unknown seller")},maxLines=1)
                        Text(local.quote(item.id).ifBlank{localized("无核实记录","No records")},style=MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    },confirmButton={TextButton(onClick=close){Text(localized("完成","Done"))}})
}
