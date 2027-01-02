package io.github.u0axuan.goofishlite.ui.screens
import io.github.u0axuan.goofishlite.ui.localized

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import io.github.u0axuan.goofishlite.data.model.SellerFilter
import io.github.u0axuan.goofishlite.data.model.sellerListings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.u0axuan.goofishlite.data.model.EditItemDraft
import io.github.u0axuan.goofishlite.data.model.GoofishItem
import io.github.u0axuan.goofishlite.data.repository.GoofishRepository
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyItemsSheet(repository: GoofishRepository,
                 load: suspend (Int) -> io.github.u0axuan.goofishlite.data.model.MyItemsPage = { repository.api.getMyItems(it) },
                 onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(SellerFilter.ALL) }
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(query, filter) { list.scrollToItem(0) }
    var items by remember { mutableStateOf(emptyList<GoofishItem>()) }
    var selected by remember { mutableStateOf<GoofishItem?>(null) }
    var editDraft by remember { mutableStateOf<EditItemDraft?>(null) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var editLoadingId by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var refresh by remember { mutableIntStateOf(0) }
    var page by remember { mutableIntStateOf(1) }
    var hasMore by remember { mutableStateOf(false) }
    var downShelfTarget by remember { mutableStateOf<GoofishItem?>(null) }
    var downShelving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(refresh) {
        loading = true
        error = ""
        runCatching { load(1) }
            .onSuccess {
                items = it.items.distinctBy { item -> item.id }
                page = 1
                hasMore = it.hasMore
            }
            .onFailure { error = it.message ?: localized("无法读取我的商品。","Cannot load listings.") }
        loading = false
    }

    val visible = remember(items, query, filter) { sellerListings(items, query, filter) }
    ModalBottomSheet(onDismissRequest = { if (!downShelving) onDismiss() },
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(localized("我的商品","My listings"), style = MaterialTheme.typography.titleLarge)
                    Text(localized("匹配 ${visible.size} / 已加载 ${items.size}","Showing ${visible.size} of ${items.size} loaded"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = { refresh++ }, enabled = !loading && !loadingMore && !downShelving && editLoadingId.isBlank()) { Text(localized("刷新","Refresh")) }
            }
            if (items.isNotEmpty()) {
                OutlinedTextField(value = query, onValueChange = { query = it }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
                    label = { Text(localized("搜索已加载的标题或商品编号","Search loaded titles or IDs")) },
                    trailingIcon = if (query.isBlank()) null else {
                        { TextButton(onClick = { query = "" }) { Text(localized("清空","Clear")) } }
                    })
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SellerFilter.entries.forEach { option ->
                        FilterChip(selected = filter == option, shape = MaterialTheme.shapes.medium,
                            onClick = { focus.clearFocus(); filter = option },
                            label = { Text(when (option) {
                                SellerFilter.ALL -> localized("全部","All")
                                SellerFilter.ACTIVE -> localized("在售","Active")
                                SellerFilter.SOLD -> localized("已售出","Sold")
                                SellerFilter.OTHER -> localized("其他","Other")
                            }) })
                    }
                }
            }
            if (error.isNotBlank()) {
                Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            if (loading && items.isEmpty()) {
                CircularProgressIndicator()
            } else if (items.isEmpty()) {
                EmptyState(message = localized("暂时没有获取到在售商品。可在官方闲鱼 App 核对商品状态。","No active listings returned. Check the official app."))
            } else {
                LazyColumn(state = list,
                    modifier = Modifier.heightIn(max = 560.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (visible.isEmpty()) item {
                        TextButton(onClick = { query = ""; filter = SellerFilter.ALL; focus.clearFocus() }) {
                            Text(localized("没有匹配商品，重置筛选","No matches. Reset filters"))
                        }
                    }
                    items(visible, key = { it.id }) { item ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            ProductCard(
                                item = item,
                                isFavorite = false,
                                onClick = { selected = item },
                                onFavoriteClick = { },
                                showFavorite = false
                            )
                            val status = when (item.itemStatus) {
                                0 -> localized("在售","Active")
                                1 -> localized("已售出","Sold")
                                else -> localized("状态以闲鱼为准","Check official status")
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                            ) {
                                Text(status, modifier = Modifier.padding(start = 8.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    if (item.itemStatus == 0) {
                                        TextButton(
                                            onClick = {
                                                scope.launch {
                                                    editLoadingId = item.id
                                                    error = ""
                                                    runCatching { repository.api.getItemEditDraft(item.id) }
                                                        .onSuccess { editDraft = it }
                                                        .onFailure { error = it.message ?: localized("读取商品编辑信息失败。","Could not load listing data.") }
                                                    editLoadingId = ""
                                                }
                                            },
                                            enabled = editLoadingId.isBlank() && !downShelving && !loading && !loadingMore
                                        ) { Text(if (editLoadingId == item.id) localized("读取中…","Loading…") else localized("编辑","Edit")) }
                                        TextButton(onClick = { downShelfTarget = item }, enabled = !downShelving && !loading && !loadingMore && editLoadingId.isBlank()) { Text(localized("下架","Unlist")) }
                                    }
                                }
                            }
                        }
                    }
                    if (hasMore) {
                        item {
                            TextButton(
                                onClick = {
                                    if (loadingMore) return@TextButton
                                    scope.launch {
                                        loadingMore = true
                                        error = ""
                                        runCatching { load(page + 1) }
                                            .onSuccess { result ->
                                                items = (items + result.items).distinctBy { it.id }
                                                page++
                                                hasMore = result.hasMore
                                            }
                                            .onFailure { error = it.message ?: localized("加载更多商品失败。","Could not load more items.") }
                                        loadingMore = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !loadingMore && !loading && !downShelving
                            ) {
                                if (loadingMore) CircularProgressIndicator() else Text(localized("加载更多","Load more"))
                            }
                        }
                    }
                }
            }
        }
    }

    selected?.let { item ->
        ItemDetailSheet(item, repository, onDismiss = { selected = null }, onFavoriteChanged = {})
    }

    editDraft?.let { draft ->
        EditItemDialog(
            repository = repository,
            draft = draft,
            onDismiss = { editDraft = null },
            onSaved = { refresh++ }
        )
    }

    downShelfTarget?.let { item ->
        AlertDialog(
            onDismissRequest = { if (!downShelving) downShelfTarget = null },
            title = { Text(localized("确认下架商品？","Unlist this item?")) },
            text = { Text(localized("${item.title}\n下架只会停止在售展示，不会删除商品。","${item.title}\nThis stops the sale without deleting the listing.")) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        downShelving = true
                        error = ""
                        runCatching { repository.api.downShelfItem(item.id) }
                            .onSuccess {
                                downShelfTarget = null
                                refresh++
                            }
                            .onFailure { error = it.message ?: localized("商品下架失败。","Unlisting failed.") }
                        downShelving = false
                    }
                }, enabled = !downShelving) { Text(if (downShelving) localized("处理中…","Working…") else localized("确认下架","Unlist")) }
            },
            dismissButton = { TextButton(onClick = { downShelfTarget = null }, enabled = !downShelving) { Text(localized("取消","Cancel")) } }
        )
    }
}
