package io.github.u0axuan.goofishlite.ui.screens
import io.github.u0axuan.goofishlite.ui.localized
import io.github.u0axuan.goofishlite.ui.uiString
import io.github.u0axuan.goofishlite.data.model.*
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.u0axuan.goofishlite.data.model.GoofishItem
import io.github.u0axuan.goofishlite.data.model.UserProfile
import io.github.u0axuan.goofishlite.data.repository.GoofishRepository
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    repository: GoofishRepository,
    user: UserProfile?,
    browse: BrowseState = remember(repository) { BrowseState() },
    initialQuery: String = "",
    onInitialQueryConsumed: () -> Unit = {},
    onContactSeller: (GoofishItem) -> Unit,
    modifier: Modifier = Modifier,
    requestInput: Boolean = false,
    onInputReady: () -> Unit = {}
) {
    val input = remember { androidx.compose.ui.focus.FocusRequester() }
    var autoPage by browse.autoPage
    var submitted by browse.submitted
    var query by browse.query
    var items by browse.items
    var history by remember { mutableStateOf(repository.local.searchHistory()) }
    var page by browse.page
    var hasMore by browse.hasMore
    var loading by remember { mutableStateOf(false) }
    var error by browse.error
    var sortField by browse.sortField
    var sortValue by browse.sortValue
    var minPrice by browse.minPrice
    var maxPrice by browse.maxPrice
    var publishDays by browse.publishDays
    var quickFilters by browse.quickFilters
    var priceDialogVisible by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    var historyDialog by remember { mutableStateOf(false) }
    var clearHistoryDialog by remember { mutableStateOf(false) }
    var hiding by remember { mutableStateOf<GoofishItem?>(null) }
    var selectedItem by remember { mutableStateOf<GoofishItem?>(null) }
    var favoriteVersion by remember { mutableIntStateOf(0) }
    val quality by repository.local.qualityFilter.collectAsState()
    val viewed = remember(selectedItem, items) { repository.local.viewedItems().map { it.id }.toSet() }
    var lens by browse.lens
    var showAll by remember(items, quality, lens) { mutableStateOf(false) }
    val prices = remember(selectedItem) { repository.local.verified() }
    val resultSet = remember(items, quality, lens, viewed, prices, browse.submitted.value) {
        discover(items, quality, browse.submitted.value, lens, viewed, prices)
    }
    val visibleItems = if (showAll) items else resultSet.shown
    val favoriteIds = remember(repository, favoriteVersion, user?.userId) {
        repository.local.favorites().mapTo(hashSetOf()) { it.id }
    }
    val gridState = browse.grid
    val positions = remember(visibleItems) { listingPositions(visibleItems) }
    PrefetchListings(visibleItems, gridState, positions)
    val topSignal = browse.toTop.value
    LaunchedEffect(topSignal) {
        if (topSignal > 0) {
            gridState.scrollToItem(0)
            browse.toTop.value = 0
        }
    }

    val scope = rememberCoroutineScope()

    var request by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val focusManager = LocalFocusManager.current
    fun cancelSearch() {
        request?.cancel()
        loading = false
        autoPage = false
        if (page == 0) submitted = ""
    }
    androidx.activity.compose.BackHandler(enabled = loading || expanded) {
        if (loading) cancelSearch() else expanded = false
    }

    fun runSearch(reset: Boolean = true) {
        val keyword = query.trim()
        if (keyword.isBlank() || loading) return
        val targetPage = if (reset) 1 else page + 1
        if (!reset && (keyword != submitted || !hasMore)) return
        focusManager.clearFocus()
        loading = true
        if (reset) {
            autoPage = true
            page = 0
            browse.fresh.value = emptySet()
            submitted = keyword
            items = emptyList()
            hasMore = false
        }
        request = scope.launch {
            error = ""
            runCatching {
                repository.api.search(
                    keyword = keyword,
                    page = targetPage,
                    sortField = sortField,
                    sortValue = sortValue,
                    minPrice = minPrice,
                    maxPrice = maxPrice,
                    publishDays = publishDays,
                    quickFilters = quickFilters
                )
            }
                .onSuccess { result ->
                    if (!coroutineContext[kotlinx.coroutines.Job]!!.isActive) return@launch
                    val oldCount = visibleItems.size
                    items = if (reset) result.items.distinctBy { it.id } else (items + result.items).distinctBy { it.id }
                    val next = discover(items, quality, keyword, lens, viewed, prices)
                    autoPage = reset || next.shown.size > oldCount
                    if (reset) browse.fresh.value = repository.local.refreshPlan(browse.plan(), next.shown.map { it.id }.toSet())
                    page = targetPage
                    hasMore = result.hasMore && result.items.isNotEmpty()
                    if (reset) { repository.local.addSearchHistory(keyword); history = repository.local.searchHistory() }
                }
                .onFailure {
                    if (!coroutineContext[kotlinx.coroutines.Job]!!.isActive) return@launch
                    if (it is kotlinx.coroutines.CancellationException) throw it
                    error = it.message ?: localized("搜索失败，请稍后重试。","Search failed. Try again.")
                }
            loading = false
        }
    }

    LaunchedEffect(positions, loading, hasMore, error, autoPage, submitted, initialQuery) {
        if (initialQuery.isNotBlank() || loading || !hasMore || error.isNotBlank() ||
            !autoPage || visibleItems.isEmpty() || submitted.isEmpty()) return@LaunchedEffect
        snapshotFlow { lastListing(positions, gridState.layoutInfo.visibleItemsInfo.map { it.key }) }
            .first { it >= (visibleItems.size - 3).coerceAtLeast(0) }
        runSearch(false)
    }

    LaunchedEffect(initialQuery) {
        if (initialQuery.isNotBlank()) {
            query = initialQuery
            expanded = false
            runSearch(true)
            onInitialQueryConsumed()
        }
    }

    LaunchedEffect(Unit) {
        history = repository.local.searchHistory()
        if (initialQuery.isBlank() && submitted.isNotBlank() && items.isEmpty() && page < 1 && !loading) runSearch()
    }

    val comparing by browse.comparing
    val picks by browse.picks
    var showComparison by remember { mutableStateOf(false) }
    androidx.activity.compose.BackHandler(enabled = comparing) { browse.endComparison() }
    if (showComparison && picks.size >= 2) {
        CompareItems(picks, repository, user != null, onContactSeller) {
            favoriteVersion++
            showComparison = false
        }
    }
    Column(modifier.fillMaxSize()) {
    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Adaptive(productGridMinWidth()),
        state = gridState,
        modifier = Modifier.fillMaxWidth().weight(1f).testTag("search-grid"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalItemSpacing = 12.dp,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "search-header", span = StaggeredGridItemSpan.FullLine) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LaunchedEffect(requestInput) {
            if (requestInput) {
                input.requestFocus()
                onInputReady()
            }
        }
        OutlinedTextField(shape = MaterialTheme.shapes.medium,
            value = query, onValueChange = {
                if (loading) cancelSearch()
                query = it
                if (it.trim() != submitted) {
                    submitted = ""
                    error = ""
                    items = emptyList()
                    hasMore = false
                }
            },
            modifier = Modifier.fillMaxWidth().focusRequester(input).testTag("search-input"), singleLine = true,
            placeholder = { Text(uiString(io.github.u0axuan.goofishlite.R.string.search_hint)) },
            leadingIcon = {
                if (query.isEmpty()) Icon(Icons.Outlined.Search, contentDescription = null)
                else TextButton(onClick = {
                    cancelSearch()
                    query = ""
                    submitted = ""
                    items = emptyList()
                    error = ""
                    hasMore = false
                }) { Text(localized("清空","Clear")) }
            },
            trailingIcon = {
                if (loading) TextButton(onClick = { cancelSearch() }) { Text(localized("停止","Stop")) }
                else TextButton(onClick = { runSearch(true) }, enabled = query.isNotBlank()) { Text(localized("搜索","Search")) } },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus(); runSearch(true) })
        )
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
            SearchPlans(browse, repository.local, loading) { runSearch() }
            if (!comparing && visibleItems.isNotEmpty()) TextButton(onClick = {
                focusManager.clearFocus()
                browse.comparing.value = true
            }) { Text(localized("选品对比","Compare")) }
            QualityFilterBar(repository.local, quality, resultSet.folded.size)
                Folded(resultSet, showAll) { showAll = !showAll }
            if (lens != Lens() || minPrice.isNotBlank() || maxPrice.isNotBlank() || publishDays.isNotBlank() || quickFilters.isNotEmpty() || sortField.isNotBlank()) {
                TextButton(enabled = !loading, onClick = {
                    minPrice = ""
                    maxPrice = ""
                    lens = Lens()
                    publishDays = ""
                    quickFilters = emptySet()
                    sortField = ""
                    sortValue = ""
                    runSearch()
                }) { Text(localized("重置筛选","Reset")) }
            }
            TextButton(onClick = { historyDialog = true }, enabled = !loading) { Text(localized("历史","History")) }
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(shape = MaterialTheme.shapes.medium,
                enabled = !loading,
                selected = sortField.isBlank(),
                onClick = {
                    sortField = ""
                    sortValue = ""
                    runSearch(true)
                },
                label = { Text(localized("综合","Best match")) }
            )
            FilterChip(shape = MaterialTheme.shapes.medium,
                enabled = !loading,
                selected = sortField == "create",
                onClick = {
                    sortField = "create"
                    sortValue = "desc"
                    runSearch(true)
                },
                label = { Text(localized("最新发布","Newest")) }
            )
            FilterChip(shape = MaterialTheme.shapes.medium,
                enabled = !loading,
                selected = sortField == "price",
                onClick = {
                    sortField = "price"
                    sortValue = "asc"
                    runSearch(true)
                },
                label = { Text(localized("展示价排序","Price ↑")) }
            )
            AssistChip(shape = MaterialTheme.shapes.medium,
                enabled = !loading, onClick = { priceDialogVisible = true },
                label = {
                    Text(
                        if (minPrice.isNotBlank() || maxPrice.isNotBlank()) {
                            localized("价格 ¥","Price ¥") + "${minPrice.ifBlank { "0" }}-${maxPrice.ifBlank { localized("不限","Any") }}"
                        } else localized("展示价区间","Price range")
                    )
                }
            )
            FilterChip(shape = MaterialTheme.shapes.medium,
                enabled = !loading,
                selected = publishDays == "7",
                onClick = {
                    publishDays = if (publishDays == "7") "" else "7"
                    runSearch(true)
                },
                label = { Text(localized("7 天内","Last 7 days")) }
            )
            FilterChip(shape = MaterialTheme.shapes.medium,
                enabled = !loading,
                selected = "filterPersonal" in quickFilters,
                onClick = {
                    quickFilters = if ("filterPersonal" in quickFilters) quickFilters - "filterPersonal" else quickFilters + "filterPersonal"
                    runSearch(true)
                },
                label = { Text(localized("个人闲置","Personal")) }
            )
            FilterChip(shape = MaterialTheme.shapes.medium,
                enabled = !loading,
                selected = "filterFreePostage" in quickFilters,
                onClick = {
                    quickFilters = if ("filterFreePostage" in quickFilters) quickFilters - "filterFreePostage" else quickFilters + "filterFreePostage"
                    runSearch(true)
                },
                label = { Text(localized("包邮","Free shipping")) }
            )
        }

            }
        }
        if (error.isNotBlank()) {
            item(key = "search-error", span = StaggeredGridItemSpan.FullLine) {
                Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (visibleItems.isEmpty()) {
            item(key = "search-empty", span = StaggeredGridItemSpan.FullLine) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (loading) {
                        FeedSkeleton()
                    } else {
                        val suggestions = history.filter { it.contains(query.trim(), ignoreCase = true) }
                        if (suggestions.isNotEmpty()) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(if (query.isBlank()) localized("最近搜索","Recent searches") else localized("匹配的历史搜索","Matching searches"), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                                TextButton(onClick = { clearHistoryDialog = true }) { Text(localized("清空","Clear")) }
                            }
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                suggestions.forEach { keyword -> AssistChip(shape = MaterialTheme.shapes.medium, onClick = { query = keyword; runSearch(true) },
                                    label = { Text(keyword, maxLines = 1, overflow = TextOverflow.Ellipsis) }) }
                            }
                        }
                        when {
                            items.isNotEmpty() -> {
                                Text(localized("当前结果均被过滤，可修改过滤规则。","All results hidden. Adjust filters."))
                                if (hasMore) TextButton(onClick = { runSearch(false) }) { Text(localized("加载更多原始商品","Load more unfiltered items")) }
                            }
                            error.isNotBlank() -> TextButton(onClick = { runSearch(true) }) { Text(localized("重试搜索","Retry search")) }
                            query.isBlank() -> EmptyState(heading = localized("搜索闲置商品","Find listings"), message = localized("输入商品、品牌或型号开始搜索。","Search by product, brand or model."))
                            submitted.isBlank() -> EmptyState(heading = localized("准备搜索","Ready to search"), message = localized("点击搜索或按键盘搜索键查看结果。","Tap Search to view results."))
                            else -> EmptyState(heading = localized("未找到商品","No results"), message = localized("没有找到匹配商品，试试其他关键词。","No matches. Try different words."))
                        }
                    }
                }
            }
        } else {
            items(visibleItems, key = { it.id }) { item ->
                val selected = picks.any { it.id == item.id }
                ProductGridCard(item = item, modifier = Modifier.testTag("result-" + item.id), picked = if (comparing) selected else null,
                    atLimit = comparing && !selected && picks.size >= 4, fresh = item.id in browse.fresh.value, viewed = item.id in viewed, onHide = if (comparing) null else ({ hiding = item }), isFavorite = item.id in favoriteIds,
                    onClick = { if (comparing) browse.togglePick(item) else selectedItem = item }, onFavoriteClick = { repository.local.toggleFavorite(item); favoriteVersion++ })
            }
            if (hasMore) item(key = "search-more", span = StaggeredGridItemSpan.FullLine) {
                TextButton(onClick = { runSearch(false) }, modifier = Modifier.fillMaxWidth(), enabled = !loading) {
                    Text(if (loading) localized("正在加载…","Loading…") else if (error.isNotBlank()) localized("重试加载下一页","Retry next page") else localized("加载更多","Load more"))
                }
            }
        }
    }

    if (comparing) {
        ComparisonTray(picks, browse::togglePick, browse::endComparison) {
            focusManager.clearFocus()
            showComparison = true
        }
    }
    }

    if (historyDialog) {
        AlertDialog(onDismissRequest = { historyDialog = false }, title = { Text(localized("最近搜索","Recent searches")) },
            text = {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                    if (history.isEmpty()) Text(localized("暂无搜索记录","No recent searches"), style = MaterialTheme.typography.bodyMedium)
                    history.forEach { keyword ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { query = keyword; historyDialog = false; runSearch(true) },
                                modifier = Modifier.weight(1f)) { Text(keyword, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                            TextButton(onClick = {
                                repository.local.removeSearchHistory(keyword)
                                history = repository.local.searchHistory()
                            }) { Text(localized("删除","Delete")) }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { historyDialog = false }) { Text(localized("完成","Done")) } },
            dismissButton = { TextButton(onClick = { historyDialog = false; clearHistoryDialog = true },
                enabled = history.isNotEmpty()) { Text(localized("清空全部","Clear all")) } })
    }
    if (clearHistoryDialog) {
        AlertDialog(onDismissRequest = { clearHistoryDialog = false }, title = { Text(localized("清空最近搜索？","Clear recent searches?")) },
            text = { Text(localized("只删除本机搜索记录，不影响闲鱼账号或收藏。","Only local search history will be removed.")) },
            confirmButton = { TextButton(onClick = {
                repository.local.clearSearchHistory()
                history = emptyList()
                clearHistoryDialog = false
            }) { Text(localized("清空","Clear")) } },
            dismissButton = { TextButton(onClick = { clearHistoryDialog = false }) { Text(localized("取消","Cancel")) } })
    }
    if (priceDialogVisible) {
        var draftMin by remember { mutableStateOf(minPrice) }
        var draftMax by remember { mutableStateOf(maxPrice) }
        AlertDialog(
            onDismissRequest = { priceDialogVisible = false },
            title = { Text(localized("价格区间","Price range")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(shape = MaterialTheme.shapes.medium,
                        value = draftMin,
                        onValueChange = { draftMin = it.filter { char -> char.isDigit() }.take(8) },
                        label = { Text(localized("最低价（元）","Minimum (CNY)")) },
                        singleLine = true
                    )
                    OutlinedTextField(shape = MaterialTheme.shapes.medium,
                        value = draftMax,
                        onValueChange = { draftMax = it.filter { char -> char.isDigit() }.take(8) },
                        label = { Text(localized("最高价（元，不限可留空）","Maximum (optional)")) },
                        singleLine = true
                    )
                    if (draftMin.isNotBlank() && draftMax.isNotBlank() &&
                        (draftMin.toLongOrNull() ?: 0L) > (draftMax.toLongOrNull() ?: 0L)
                    ) {
                        Text(localized("最高价不能低于最低价。","Maximum must be at least the minimum."), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (draftMin.isBlank() || draftMax.isBlank() ||
                            (draftMin.toLongOrNull() ?: 0L) <= (draftMax.toLongOrNull() ?: 0L)
                        ) {
                            minPrice = draftMin
                            maxPrice = draftMax
                            priceDialogVisible = false
                            runSearch(true)
                        }
                    }
                ) { Text(localized("应用","Apply")) }
            },
            dismissButton = {
                TextButton(onClick = {
                    minPrice = ""
                    maxPrice = ""
                    priceDialogVisible = false
                    runSearch(true)
                }) { Text(localized("清除价格","Clear price")) }
            }
        )
    }

    hiding?.let { HideListing(it, repository.local) { hiding = null } }
    selectedItem?.let { item ->
        ItemDetailSheet(
            item = item,
            repository = repository,
            onDismiss = { selectedItem = null },
            onFavoriteChanged = { favoriteVersion++ },
            isLoggedIn = user != null,
            onContactSeller = onContactSeller
        )
    }
}
