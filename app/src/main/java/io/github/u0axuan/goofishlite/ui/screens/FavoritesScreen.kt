package io.github.u0axuan.goofishlite.ui.screens
import io.github.u0axuan.goofishlite.ui.localized
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.Alignment

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.lazy.LazyListState
import io.github.u0axuan.goofishlite.data.model.*
import io.github.u0axuan.goofishlite.data.model.UserProfile
import io.github.u0axuan.goofishlite.data.repository.GoofishRepository
import kotlinx.coroutines.launch
import kotlinx.coroutines.isActive

class FavoritesState(signedIn: Boolean) {
    val remote = mutableStateOf(signedIn)
    val rows = mutableStateOf(emptyList<GoofishItem>())
    val page = mutableIntStateOf(1)
    val more = mutableStateOf(false)
    val query = mutableStateOf("")
    val drops = mutableStateOf(false)
    val order = mutableStateOf(SavedOrder.RECENT)
    val localList = LazyListState()
    val remoteList = LazyListState()
    var fetchedAt: Long? = null
    var applied: Triple<String, Boolean, SavedOrder>? = null
    fun fresh(now: Long) = fetchedAt?.let { now - it in 0L until 60_000L } == true
}

@Composable
fun FavoritesScreen(
    repository: GoofishRepository,
    user: UserProfile?,
    onContactSeller: (GoofishItem) -> Unit,
    modifier: Modifier = Modifier,
    state: FavoritesState = remember(user?.userId) { FavoritesState(user != null) },
    onSearch: () -> Unit = {},
    load: suspend (Int) -> FavoritePage = { repository.api.getRemoteFavorites(it) }
) {
    var library by remember { mutableStateOf<Boolean?>(null) }
    var remoteMode by state.remote

    var remoteItems by state.rows
    var selectedItem by remember { mutableStateOf<GoofishItem?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    var page by state.page
    var hasMore by state.more
    var loading by remember(remoteMode) { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var favoriteVersion by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    var paging by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    val localItems = remember(favoriteVersion) { repository.local.favorites() }
    LaunchedEffect(remoteMode, refresh, user?.userId) {
        if (!remoteMode) paging?.cancel()
        if (!remoteMode || user == null || state.fresh(android.os.SystemClock.elapsedRealtime())) return@LaunchedEffect
        loading = true
        error = ""
        runCatching { load(1) }
            .onSuccess { result ->
                if (!kotlinx.coroutines.currentCoroutineContext().isActive) return@LaunchedEffect
                state.fetchedAt = android.os.SystemClock.elapsedRealtime()
                remoteItems = result.items.distinctBy { it.id }
                page = 1
                hasMore = result.hasMore
            }
            .onFailure { if (it is kotlinx.coroutines.CancellationException) throw it else error = it.message ?: localized("无法获取闲鱼收藏。","Cannot load saved items.") }
        loading = false
    }

    val favoriteIds = remember(localItems) { localItems.map { it.id }.toSet() }
    val remote = remoteMode && user != null
    var query by state.query
    var dropsOnly by state.drops
    var order by state.order
    val prices = remember(favoriteVersion) { repository.local.savedPrices() }
    val displayedItems = if (remote) remoteItems else remember(localItems, prices, query, dropsOnly, order) {
        filterSaved(localItems, prices, query, dropsOnly, order)
    }
    val dateFormat = remember { java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault()) }
    library?.let { history ->
        LocalLibrary(repository, history, user != null, onContactSeller) {
            favoriteVersion++
            library = null
        }
        return
    }
    val feedback = remember { androidx.compose.material3.SnackbarHostState() }
    val list = if (remote) state.remoteList else state.localList
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    LaunchedEffect(query, dropsOnly, order, remote) {
        val criteria = Triple(query, dropsOnly, order)
        if (!remote && state.applied != criteria) {
            list.scrollToItem(0)
            state.applied = criteria
        }
    }
    androidx.activity.compose.BackHandler(enabled = !remote && (query.isNotEmpty() || dropsOnly || order != SavedOrder.RECENT)) {
        query = ""
        dropsOnly = false
        order = SavedOrder.RECENT
        focus.clearFocus()
    }
    androidx.compose.foundation.layout.Box(modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(shape = MaterialTheme.shapes.medium, selected = remoteMode && user != null, onClick = { if (user != null) remoteMode = true }, label = { Text(localized("闲鱼收藏","Account")) }, enabled = user != null)
            FilterChip(shape = MaterialTheme.shapes.medium, selected = !remoteMode || user == null, onClick = { remoteMode = false }, label = { Text(localized("本机收藏","Local")) })
            TextButton(onClick = { library = true }) { Text(localized("浏览历史","History")) }
            if (!remoteMode || user == null) TextButton(onClick = { library = false }) { Text(localized("对比与管理","Compare")) }
            if (remoteMode && user != null) {
                TextButton(onClick = { state.fetchedAt = null; refresh++ }, enabled = !loading) { Text(localized("刷新","Refresh")) }
            }
        }
        if (!remote && localItems.isNotEmpty()) {
            OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { focus.clearFocus() }),
                modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
                label = { Text(localized("搜商品、卖家或地区","Title, seller or location")) },
                trailingIcon = if (query.isEmpty()) null else {
                    { TextButton(onClick = { query = "" }) { Text(localized("清空","Clear")) } }
                }
            )
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = dropsOnly, onClick = { dropsOnly = !dropsOnly },
                    shape = MaterialTheme.shapes.medium, label = { Text(localized("只看降价","Drops only")) })
                SavedOrder.entries.forEach { option ->
                    FilterChip(selected = order == option, onClick = { order = option },
                        shape = MaterialTheme.shapes.medium, label = { Text(when (option) {
                            SavedOrder.RECENT -> localized("最新收藏","Newest")
                            SavedOrder.CHEAPEST -> localized("价格最低","Lowest price")
                            SavedOrder.LARGEST_DROP -> localized("降额最大","Biggest drop")
                        }) })
                }
            }
        }
        Text(
            if (remote) localized("账号收藏 · ${remoteItems.size}","Account · ${remoteItems.size}")
            else localized("本机收藏 · ${displayedItems.size}/${localItems.size}","Local · ${displayedItems.size}/${localItems.size}"),
            style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(vertical = 8.dp)
        )
        if (remote && loading && displayedItems.isNotEmpty()) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
        if (remote && error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        if (remote && loading && displayedItems.isEmpty()) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                CircularProgressIndicator()
                Text(localized("正在同步收藏…","Syncing…"), style = MaterialTheme.typography.bodySmall)
            }
        } else if (!remote && displayedItems.isEmpty() && localItems.isNotEmpty()) {
            Column(Modifier.fillMaxWidth()) {
                Text(if (dropsOnly) localized("没有匹配的降价记录。打开详情可记录挂牌价，价格变化后可比较。","No matching drops. Revisit details to record price changes.")
                    else localized("没有匹配的收藏","No matches"))
                TextButton(onClick = { query = ""; dropsOnly = false; order = SavedOrder.RECENT }) {
                    Text(localized("重置筛选","Reset filters"))
                }
            }
        } else if (displayedItems.isEmpty()) {
            EmptyState(
                modifier = Modifier.fillMaxSize(),
                heading = if (remote) localized("暂无账号收藏","No account saves") else localized("还没有本机收藏","No local saves"),
                action = if (remote) localized("查看本机收藏","View local saves") else localized("去搜索","Search listings"),
                onAction = { if (remote) remoteMode = false else onSearch() },
                message = if (remoteMode && user != null) localized("闲鱼账号当前没有返回收藏商品，或收藏接口暂不可用。","No saved items returned. The service may be unavailable.") else localized("在搜索结果或商品详情中点击心形图标，即可保存到本机。","Tap the heart on a listing to save it here.")
            )
        } else {
            LazyColumn(state = list, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!remote) item {
                    Text(localized("按最近两次不同挂牌价比较，打开详情更新。多规格展示价仅供参考。","Compares distinct asking prices recorded on detail visits. Variant prices may differ."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                items(displayedItems, key = { it.id }) { item ->
                    val price = if (remote) null else prices[item.id]
                    ProductCard(
                        item = if (price == null) item else item.copy(price = formatCents(price.latest)),
                        priceNote = price?.let {
                            val time = dateFormat.format(java.util.Date(it.observedAt))
                            val change = if (it.drop > 0) localized("降 ${formatCents(it.drop)} · ","Down ${formatCents(it.drop)} · ") else ""
                            change + localized("记录于 $time","Seen $time")
                        },
                        isFavorite = item.id in favoriteIds,
                        onClick = { selectedItem = item },
                        onFavoriteClick = {
                            val position = localItems.indexOfFirst { it.id == item.id }
                            val added = repository.local.toggleFavorite(item)
                            feedback.currentSnackbarData?.dismiss()
                            if (!added && position >= 0) {
                                val original = localItems[position]
                                scope.launch {
                                    val result = feedback.showSnackbar(localized("已取消本机收藏","Removed from local saves"),
                                        actionLabel = localized("撤销","Undo"), duration = androidx.compose.material3.SnackbarDuration.Short)
                                    if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                                        repository.local.restoreFavorite(original, position)
                                        favoriteVersion++
                                    }
                                }
                            }
                            favoriteVersion++
                        }
                    )
                }
                if (remoteMode && hasMore) {
                    item {
                        TextButton(
                            onClick = {
                                if (loading) return@TextButton
                                paging = scope.launch {
                                    loading = true
                                    error = ""
                                    runCatching { load(page + 1) }
                                        .onSuccess { result ->
                                            if (!isActive) return@launch
                                            remoteItems = (remoteItems + result.items).distinctBy { it.id }
                                            page++
                                            hasMore = result.hasMore
                                        }
                                        .onFailure { if (it is kotlinx.coroutines.CancellationException) throw it else error = it.message ?: localized("加载更多收藏失败。","Could not load more saved items.") }
                                    loading = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !loading
                        ) { Text(if (loading) localized("正在加载…","Loading…") else localized("加载更多","Load more")) }
                    }
                }
            }
        }
    }

        androidx.compose.material3.SnackbarHost(feedback, Modifier.align(Alignment.BottomCenter))
    }
    selectedItem?.let { item ->
        ItemDetailSheet(
            item = item,
            repository = repository,
            onDismiss = { selectedItem = null; favoriteVersion++ },
            onFavoriteChanged = { favoriteVersion++ },
            isLoggedIn = user != null,
            onContactSeller = onContactSeller
        )
    }
}
