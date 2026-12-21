package io.github.u0axuan.goofishlite.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.u0axuan.goofishlite.data.AlertStore
import io.github.u0axuan.goofishlite.data.model.GoofishItem
import io.github.u0axuan.goofishlite.data.model.formatCents
import io.github.u0axuan.goofishlite.data.repository.GoofishRepository
import io.github.u0axuan.goofishlite.ui.localized

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlertCenter(repository: GoofishRepository, account: String, target: String,
                close: () -> Unit, contact: (GoofishItem) -> Unit) {
    val context = LocalContext.current
    val store = remember(account) { AlertStore(context, account) }
    var rows by remember(account, target) { mutableStateOf(store.entries()) }
    var selected by remember(account, target) { mutableStateOf(rows.find { it.token == target }?.item) }
    var confirm by remember { mutableStateOf(false) }
    var favorites by remember { mutableStateOf(repository.local.favorites().map { it.id }.toSet()) }
    val date = remember { java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault()) }
    val item = selected
    if (item != null) {
        ItemDetailSheet(item, repository, onDismiss = { selected = null },
            onFavoriteChanged = { favorites = repository.local.favorites().map { it.id }.toSet() },
            isLoggedIn = true, onContactSeller = { close(); contact(it) })
        return
    }
    ModalBottomSheet(onDismissRequest = close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text(localized("提醒中心","Alerts"), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                if (rows.isNotEmpty()) TextButton(onClick = { confirm = true }) { Text(localized("清空","Clear")) }
                TextButton(onClick = close) { Text(localized("关闭","Close")) }
            }
            Text(if (rows.isEmpty()) localized("暂无提醒。可在「我的」开启订阅提醒和收藏降价监测。","No alerts. Enable alerts and price tracking in Profile.")
                else localized("最多保留 100 件商品，挂牌价以详情为准。","Up to 100 listings. Check details for current prices."),
                style = MaterialTheme.typography.bodySmall)
            LazyColumn(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(rows, key = { it.token }) { row ->
                    val reason = if (row.drop > 0) localized("挂牌价降 ${formatCents(row.drop)}","Down ${formatCents(row.drop)}")
                        else localized("订阅 · ${row.source}","Search · ${row.source}")
                    ProductCard(row.item, row.item.id in favorites, { selected = row.item }, {
                        repository.local.toggleFavorite(row.item)
                        favorites = repository.local.favorites().map { it.id }.toSet()
                    }, priceNote = reason + " · " + date.format(java.util.Date(row.time)))
                }
            }
        }
    }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false },
        title = { Text(localized("清空全部提醒？","Clear all alerts?")) },
        text = { Text(localized("收藏和订阅条件会保留。","Saved items and searches will stay.")) },
        confirmButton = { TextButton(onClick = {
            store.clear()
            context.getSystemService(android.app.NotificationManager::class.java).cancel(701)
            rows = emptyList()
            confirm = false
        }) { Text(localized("确认清空","Confirm")) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text(localized("取消","Cancel")) } })
}
