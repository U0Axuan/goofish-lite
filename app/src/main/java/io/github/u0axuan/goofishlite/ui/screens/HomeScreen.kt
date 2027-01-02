package io.github.u0axuan.goofishlite.ui.screens
import io.github.u0axuan.goofishlite.ui.localized
import io.github.u0axuan.goofishlite.ui.uiString
import io.github.u0axuan.goofishlite.data.model.*
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.u0axuan.goofishlite.R
import io.github.u0axuan.goofishlite.data.model.GoofishItem
import io.github.u0axuan.goofishlite.data.model.UserProfile
import io.github.u0axuan.goofishlite.data.repository.GoofishRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    repository: GoofishRepository,
    user: UserProfile?,
    browse: BrowseState = remember(repository) { BrowseState() },
    modifier: Modifier = Modifier,
    onSearchClick: (String) -> Unit,
    onLoginClick: () -> Unit,
    onContactSeller: (GoofishItem) -> Unit
) {
    var items by browse.items
    var page by browse.page
    var hasMore by browse.hasMore
    var loading by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var autoPage by browse.autoPage
    var error by browse.error
    var loadMoreError by browse.loadMoreError
    var hiding by remember { mutableStateOf<GoofishItem?>(null) }
    var selectedItem by remember { mutableStateOf<GoofishItem?>(null) }
    var favoriteVersion by remember { mutableIntStateOf(0) }
    val quality by repository.local.qualityFilter.collectAsState()
    val recent = remember(selectedItem, items) { repository.local.viewedItems() }
    val viewed = remember(recent) { recent.map { it.id }.toSet() }
    var shelf by remember { mutableStateOf("") }
    var lens by browse.lens
    var showAll by remember(items, quality, lens) { mutableStateOf(false) }
    val prices = remember(selectedItem) { repository.local.verified() }
    val resultSet = remember(items, quality, lens, viewed, prices, browse.submitted.value) {
        discover(items, quality, browse.submitted.value, lens, viewed, prices)
    }
    val visibleItems = if (showAll) items else resultSet.shown
    val saved = remember(repository, favoriteVersion, user?.userId) { repository.local.favorites() }
    val favoriteIds = remember(saved) { saved.mapTo(hashSetOf()) { it.id } }
    androidx.activity.compose.BackHandler(enabled = shelf.isNotEmpty()) { shelf = "" }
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

    suspend fun fetchFirstPage() {
        loading = true
        autoPage = true
        error = ""
        loadMoreError = ""
        runCatching { repository.api.getHomeFeed(pageNumber = 1, pageSize = 20) }
            .onSuccess { result ->
                items = result.items.distinctBy { it.id }
                page = 1
                hasMore = result.hasMore
            }
            .onFailure {
                if (it is kotlinx.coroutines.CancellationException) throw it
                error = it.message ?: localized("暂时无法获取首页推荐。","Feed unavailable.")
                items = emptyList()
                hasMore = false
            }
        loading = false
    }

    LaunchedEffect(user?.userId) {
        if (user != null && items.isEmpty() && error.isBlank()) fetchFirstPage()
    }

    fun refreshFeed() {
        if (refreshing || loading || loadingMore || user == null) return
        scope.launch {
            refreshing = true
            autoPage = true
            runCatching { repository.api.getHomeFeed(pageNumber = 1, pageSize = 20) }
                .onSuccess { result ->
                    items = result.items.distinctBy { it.id }
                    page = 1
                    hasMore = result.hasMore
                    error = ""
                    loadMoreError = ""
                }
                .onFailure { if (it is kotlinx.coroutines.CancellationException) throw it else error = it.message ?: localized("刷新推荐失败，请稍后重试。","Refresh failed. Try again later.") }
            refreshing = false
        }
    }

    fun loadMore() {
        if (loadingMore || loading || refreshing || !hasMore || loadMoreError.isNotBlank() || user == null) return
        scope.launch {
            loadingMore = true
            loadMoreError = ""
            runCatching {
                repository.api.getHomeFeed(
                    pageNumber = page + 1,
                    pageSize = 20,
                    lastItemId = items.lastOrNull()?.id.orEmpty()
                )
            }.onSuccess { result ->
                val merged = (items + result.items).distinctBy { it.id }
                autoPage = discover(merged, quality, "", lens, viewed).shown.size > visibleItems.size
                items = merged
                page += 1
                hasMore = result.hasMore && result.items.isNotEmpty()
            }.onFailure {
                if (it is kotlinx.coroutines.CancellationException) throw it
                loadMoreError = it.message ?: localized("加载更多推荐失败。","Could not load more listings.")
            }
            loadingMore = false
        }
    }

    LaunchedEffect(positions, hasMore, loadingMore, refreshing, autoPage, loadMoreError, user?.userId) {
        if (user == null || visibleItems.isEmpty() || !hasMore || loadingMore || refreshing || !autoPage || loadMoreError.isNotBlank()) {
            return@LaunchedEffect
        }
        snapshotFlow { lastListing(positions, gridState.layoutInfo.visibleItemsInfo.map { it.key }) }
            .first { lastVisible -> lastVisible >= (visibleItems.size - 4).coerceAtLeast(0) }
        loadMore()
    }

    PullToRefreshBox(isRefreshing = refreshing, onRefresh = { if (user != null) refreshFeed() }, modifier = modifier.fillMaxSize()) {
        LazyVerticalStaggeredGrid(columns = StaggeredGridCells.Adaptive(productGridMinWidth()), state = gridState,
            modifier = Modifier.fillMaxSize().testTag("home-grid"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalItemSpacing = 12.dp, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            item(key = "home-header", span = StaggeredGridItemSpan.FullLine) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedCard(
                onClick = { onSearchClick("") },
                modifier = Modifier.fillMaxWidth().testTag("home-search"),
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Outlined.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        uiString(R.string.search_hint),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QualityFilterBar(repository.local, quality, resultSet.folded.size)
                Folded(resultSet, showAll) { showAll = !showAll }
                listOf(
                    R.string.category_digital to "数码",
                    R.string.category_computer to "电脑配件",
                    R.string.category_home to "家居",
                    R.string.category_games to "游戏",
                    R.string.category_sports to "运动户外"
                ).forEach { (label, keyword) ->
                    AssistChip(shape = MaterialTheme.shapes.medium,
                        onClick = { onSearchClick(keyword) },
                        label = { Text(uiString(label)) }
                    )
                }
            }
                }
            }
            if (recent.isNotEmpty() || saved.isNotEmpty()) {
                item(key = "home-local", span = StaggeredGridItemSpan.FullLine) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (recent.isNotEmpty()) androidx.compose.material3.FilterChip(
                            selected = shelf == "recent", shape = MaterialTheme.shapes.medium,
                            onClick = { shelf = if (shelf == "recent") "" else "recent" },
                            label = { Text(localized("继续浏览","Recently viewed") + " · " + recent.size) })
                        if (saved.isNotEmpty()) androidx.compose.material3.FilterChip(
                            selected = shelf == "saved", shape = MaterialTheme.shapes.medium,
                            onClick = { shelf = if (shelf == "saved") "" else "saved" },
                            label = { Text(localized("本机收藏","Saved") + " · " + saved.size) })
                    }
                }
                val preview = when (shelf) {
                    "recent" -> recent
                    "saved" -> saved
                    else -> emptyList()
                }
                items(preview.take(4), key = { "preview-" + it.id }, span = { StaggeredGridItemSpan.FullLine }) { entry ->
                    ProductCard(entry, entry.id in favoriteIds, { selectedItem = entry },
                        { repository.local.toggleFavorite(entry); favoriteVersion++ }, showFavorite = false)
                }
            }
            if (user == null) {
                item(key = "home-login", span = StaggeredGridItemSpan.FullLine) {
                    Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(uiString(R.string.home_feed_login_title), style = MaterialTheme.typography.titleMedium)
                            Button(shape = MaterialTheme.shapes.medium, onClick = onLoginClick, modifier = Modifier.fillMaxWidth()) { Text(localized("登录闲鱼","Sign in")) }
                        }
                    }
                }
            } else {
                if (error.isNotBlank()) item(key = "home-error", span = StaggeredGridItemSpan.FullLine) {
                    Column(Modifier.fillMaxWidth()) {
                        Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = { refreshFeed() }) { Text(localized("重新加载","Retry")) }
                    }
                }
                if (visibleItems.isEmpty() && error.isBlank()) item(key = "home-empty", span = StaggeredGridItemSpan.FullLine) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (loading || refreshing) FeedSkeleton()
                        else {
                            Text(if (items.isEmpty()) localized("暂时没有推荐商品","No recommendations yet") else localized("当前商品均被过滤","All items hidden"))
                            TextButton(onClick = { refreshFeed() }, enabled = !loadingMore) { Text(localized("刷新","Refresh")) }
                            if (hasMore) TextButton(onClick = { loadMoreError = ""; loadMore() }, enabled = !loadingMore) { Text(localized("加载更多原始商品","Load more unfiltered items")) }
                        }
                    }
                }
                items(visibleItems, key = { it.id }) { item ->
                    ProductGridCard(item = item, viewed = item.id in viewed, onHide = { hiding = item }, isFavorite = item.id in favoriteIds,
                        onClick = { selectedItem = item }, onFavoriteClick = { repository.local.toggleFavorite(item); favoriteVersion++ })
                }
                if (visibleItems.isNotEmpty() && (hasMore || loadingMore || loadMoreError.isNotBlank())) {
                    item(key = "home-more", span = StaggeredGridItemSpan.FullLine) {
                        if (loadingMore) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
                        else TextButton(onClick = { loadMoreError = ""; loadMore() }, modifier = Modifier.fillMaxWidth(), enabled = !loadingMore) {
                            Text(if (loadingMore) localized("正在加载…","Loading…") else if (loadMoreError.isNotBlank()) localized("加载失败，点击重试","Failed. Tap to retry") else localized("加载更多商品","Load more"))
                        }
                    }
                }
            }
        }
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
