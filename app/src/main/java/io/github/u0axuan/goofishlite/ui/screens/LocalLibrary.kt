package io.github.u0axuan.goofishlite.ui.screens
import io.github.u0axuan.goofishlite.ui.localized

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.u0axuan.goofishlite.data.model.GoofishItem
import io.github.u0axuan.goofishlite.data.repository.GoofishRepository
import io.github.u0axuan.goofishlite.data.storage.LocalDataStore
import java.time.Instant
import java.time.ZoneId

@Composable
fun HideListing(item: GoofishItem, local: LocalDataStore, close: () -> Unit) {
    fun hide(key: String) {
        val current = local.qualityFilter.value
        local.setQualityFilter(current.copy(enabled = true, blocked = current.blocked + key))
        close()
    }
    AlertDialog(onDismissRequest = close, title = { Text(localized("不感兴趣","Not interested")) },
        text = { Column {
            Text(localized("仅在本机推荐和搜索中隐藏，可在内容过滤中恢复。隐藏时会启用过滤。","This hides items locally and enables filtering. Restore them in Filters."))
            if (item.sellerId.isNotBlank()) TextButton(onClick = { hide("seller:" + item.sellerId) }) { Text(localized("隐藏这位卖家","Hide seller")) }
        } },
        confirmButton = { TextButton(onClick = { hide("item:" + item.id) }) { Text(localized("隐藏商品","Hide item")) } },
        dismissButton = { TextButton(onClick = close) { Text(localized("取消","Cancel")) } })
}

@Composable
fun LocalLibrary(repo: GoofishRepository, history: Boolean, logged: Boolean,
                 contact: (GoofishItem) -> Unit, close: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var ids by remember { mutableStateOf(emptySet<String>()) }
    var confirm by remember { mutableStateOf(false) }
    var version by remember { mutableIntStateOf(0) }
    var detail by remember { mutableStateOf<GoofishItem?>(null) }
    val saved = remember(version) { repo.local.favorites() }
    val favorites = remember(saved) { saved.map { it.id }.toSet() }
    val rows = remember(version, query) {
        (if (history) repo.local.viewedItems() else saved).filter {
            (it.title + " " + it.sellerName).contains(query.trim(), true)
        }.groupBy {
            if (!history) localized("本机收藏","Local") else if (it.viewedAt == 0L) localized("更早","Earlier") else
                Instant.ofEpochMilli(it.viewedAt).atZone(ZoneId.systemDefault()).toLocalDate().toString()
        }
    }
    var comparing by remember { mutableStateOf(false) }
    if (comparing) CompareItems(rows.values.flatten().filter { it.id in ids }, repo, logged, contact) {
        comparing = false
        if (!history) ids = ids.intersect(repo.local.favorites().map { it.id }.toSet())
        version++
    }
    BackHandler { close() }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth()) {
            TextButton(onClick = close) { Text(localized("返回","Back")) }
            TextButton(onClick = { ids = rows.values.flatten().map { it.id }.toSet() }) { Text(localized("全选","Select all")) }
            TextButton(onClick = { confirm = true }, enabled = ids.isNotEmpty()) { Text(localized("删除 (","Delete (") + ids.size + ")") }
        }
        TextButton(enabled = ids.size in 2..4, onClick = { comparing = true }) { Text(localized("对比所选商品（2–4 件）","Compare 2–4 items")) }
        OutlinedTextField(query, { query = it; ids = emptySet() }, singleLine = true,
            label = { Text(if (history) localized("搜索浏览历史","Search history") else localized("搜索本机收藏","Search local saves")) },
            modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium)
        if (rows.isEmpty()) EmptyState(message = localized("没有匹配的本机记录","No matching records"))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.forEach { (day, entries) ->
                item { Text(day, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp)) }
                items(entries, key = { it.id }) { entry ->
                    Column {
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Checkbox(entry.id in ids, { checked -> ids = if (checked) ids + entry.id else ids - entry.id })
                            Text(localized("选择此项","Select item"), style = MaterialTheme.typography.labelMedium)
                        }
                        ProductCard(item = entry, isFavorite = entry.id in favorites, onClick = { detail = entry },
                            onFavoriteClick = { repo.local.toggleFavorite(entry); ids = ids - entry.id; version++ })
                    }
                }
            }
        }
    }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false },
        title = { Text(localized("删除所选的 ","Delete ") + ids.size + localized(" 条本机记录？"," local records?")) }, text = { Text(localized("不会修改闲鱼账号中的收藏。","Your account saves will not change.")) },
        confirmButton = { TextButton(onClick = {
            repo.local.removeLocal(ids, history)
            ids = emptySet()
            version++
            confirm = false
        }) { Text(localized("确认删除","Delete")) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text(localized("取消","Cancel")) } })
    detail?.let { entry ->
        ItemDetailSheet(entry, repo, { detail = null; version++ }, { ids = ids - entry.id; version++ }, logged, contact)
    }
}
