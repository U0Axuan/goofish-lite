package io.github.u0axuan.goofishlite.ui.screens
import io.github.u0axuan.goofishlite.data.model.*
import coil.imageLoader
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.collectLatest

import androidx.compose.runtime.*
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.u0axuan.goofishlite.data.model.GoofishItem

// Owned by a single account and tab. Never serialize a feed into the activity bundle.
class BrowseState {
    val comparing = mutableStateOf(false)
    val picks = mutableStateOf(emptyList<GoofishItem>())
    fun togglePick(item: GoofishItem) {
        val current = picks.value
        if (current.any { it.id == item.id }) picks.value = current.filterNot { it.id == item.id }
        else if (current.size < 4) picks.value = current + item
    }
    fun endComparison() {
        picks.value = emptyList()
        comparing.value = false
    }

    val lens = mutableStateOf(Lens())
    val fresh = mutableStateOf(emptySet<String>())
    fun plan() = Watch(query.value.trim(), lens.value, minPrice.value,maxPrice.value,publishDays.value,quickFilters.value,sortField.value,sortValue.value)
    fun restore(w: Watch) {
        query.value=w.query
        lens.value=w.lens
        minPrice.value=w.low
        maxPrice.value=w.high
        publishDays.value=w.days
        quickFilters.value=w.quick
        sortField.value=w.sort
        sortValue.value=w.order
    }
    val grid = LazyStaggeredGridState()
    val toTop = mutableIntStateOf(0)
    val items = mutableStateOf(emptyList<GoofishItem>())
    val page = mutableIntStateOf(1)
    val hasMore = mutableStateOf(false)
    val autoPage = mutableStateOf(true)
    val error = mutableStateOf("")
    val loadMoreError = mutableStateOf("")
    val submitted = mutableStateOf("")
    val query = mutableStateOf("")
    val sortField = mutableStateOf("")
    val sortValue = mutableStateOf("")
    val minPrice = mutableStateOf("")
    val maxPrice = mutableStateOf("")
    val publishDays = mutableStateOf("")
    val quickFilters = mutableStateOf(emptySet<String>())
}

@Composable
fun FeedSkeleton() {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(2) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1f, .85f, .52f).forEachIndexed { i, width ->
                    Box(Modifier.fillMaxWidth(width).height(if (i == 0) 132.dp else 14.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.shapes.medium))
                }
            }
        }
    }
}

internal fun listingPositions(items: List<GoofishItem>) =
    items.mapIndexed { index, item -> item.id to index }.toMap()

internal fun lastListing(positions: Map<String, Int>, keys: List<Any>): Int =
    keys.maxOfOrNull { if (it is String) positions[it] ?: -1 else -1 } ?: -1

@Composable
internal fun PrefetchListings(items: List<GoofishItem>, grid: LazyStaggeredGridState, positions: Map<String, Int>) {
    val context = androidx.compose.ui.platform.LocalContext.current.applicationContext
    LaunchedEffect(grid, items) {
        if (items.isEmpty()) return@LaunchedEffect
        snapshotFlow { lastListing(positions, grid.layoutInfo.visibleItemsInfo.map { it.key }) }
            .distinctUntilChanged().collectLatest { last ->
                if (last < 0) return@collectLatest
                kotlinx.coroutines.delay(180)
                for (i in last + 1 until minOf(last + 3, items.size)) {
                    val url = items[i].imageUrl
                    if (url.startsWith("https://")) {
                        context.imageLoader.execute(coil.request.ImageRequest.Builder(context)
                            .data(url).size(512).build())
                    }
                }
            }
    }
}
