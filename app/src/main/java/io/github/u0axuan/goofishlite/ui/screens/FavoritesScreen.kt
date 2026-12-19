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
import io.github.u0axuan.goofishlite.data.model.GoofishItem
import io.github.u0axuan.goofishlite.data.model.UserProfile
import io.github.u0axuan.goofishlite.data.repository.GoofishRepository
import kotlinx.coroutines.launch

@Composable
fun FavoritesScreen(
    repository: GoofishRepository,
    user: UserProfile?,
    onContactSeller: (GoofishItem) -> Unit,
    modifier: Modifier = Modifier
) {
    var library by remember { mutableStateOf<Boolean?>(null) }
    library?.let { history ->
        LocalLibrary(repository, history, user != null, onContactSeller) {
            library = null
        }
        return
    }
    var remoteMode by remember { mutableStateOf(user != null) }
    var localItems by remember { mutableStateOf(emptyList<GoofishItem>()) }
    var remoteItems by remember { mutableStateOf(emptyList<GoofishItem>()) }
    var selectedItem by remember { mutableStateOf<GoofishItem?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    var page by remember { mutableIntStateOf(1) }
    var hasMore by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var favoriteVersion by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit, favoriteVersion) { localItems = repository.local.favorites() }
    LaunchedEffect(user?.userId) {
        remoteMode = user != null
    }
    LaunchedEffect(remoteMode, refresh, user?.userId) {
        if (!remoteMode || user == null) return@LaunchedEffect
        loading = true
        error = ""
        runCatching { repository.api.getRemoteFavorites(1) }
            .onSuccess { result ->
                remoteItems = result.items.distinctBy { it.id }
                page = 1
                hasMore = result.hasMore
            }
            .onFailure { error = it.message ?: localized("无法获取闲鱼收藏。","Cannot load saved items.") }
        loading = false
    }

    val favoriteIds = remember(localItems) { localItems.map { it.id }.toSet() }
    val displayedItems = if (remoteMode && user != null) remoteItems else localItems
    Column(modifier = modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(shape = MaterialTheme.shapes.medium, selected = remoteMode && user != null, onClick = { if (user != null) remoteMode = true }, label = { Text(localized("闲鱼收藏","Account")) }, enabled = user != null)
            FilterChip(shape = MaterialTheme.shapes.medium, selected = !remoteMode || user == null, onClick = { remoteMode = false }, label = { Text(localized("本机收藏","Local")) })
            TextButton(onClick = { library = true }) { Text(localized("浏览历史","History")) }
            if (!remoteMode || user == null) TextButton(onClick = { library = false }) { Text(localized("对比与管理","Compare")) }
            if (remoteMode && user != null) {
                TextButton(onClick = { refresh++ }, enabled = !loading) { Text(localized("刷新","Refresh")) }
            }
        }
        Text(
            if (remoteMode && user != null) localized("账号收藏 · ${remoteItems.size}","Account · ${remoteItems.size}") else localized("本机收藏 · ${localItems.size}","Local · ${localItems.size}"),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(vertical = 8.dp)
        )
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        if (loading && displayedItems.isEmpty()) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                CircularProgressIndicator()
                Text(localized("正在同步收藏…","Syncing…"), style = MaterialTheme.typography.bodySmall)
            }
        } else if (displayedItems.isEmpty()) {
            EmptyState(
                modifier = Modifier.fillMaxSize(),
                message = if (remoteMode && user != null) localized("闲鱼账号当前没有返回收藏商品，或收藏接口暂不可用。","No saved items returned. The service may be unavailable.") else localized("在搜索结果或商品详情中点击心形图标，即可保存到本机。","Tap the heart on a listing to save it here.")
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(displayedItems, key = { it.id }) { item ->
                    ProductCard(
                        item = item,
                        isFavorite = item.id in favoriteIds,
                        onClick = { selectedItem = item },
                        onFavoriteClick = {
                            repository.local.toggleFavorite(item)
                            favoriteVersion++
                        }
                    )
                }
                if (remoteMode && hasMore) {
                    item {
                        TextButton(
                            onClick = {
                                if (loading) return@TextButton
                                scope.launch {
                                    loading = true
                                    error = ""
                                    runCatching { repository.api.getRemoteFavorites(page + 1) }
                                        .onSuccess { result ->
                                            remoteItems = (remoteItems + result.items).distinctBy { it.id }
                                            page++
                                            hasMore = result.hasMore
                                        }
                                        .onFailure { error = it.message ?: localized("加载更多收藏失败。","Could not load more saved items.") }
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
