package io.github.u0axuan.goofishlite.ui.screens
import io.github.u0axuan.goofishlite.ui.localized
import io.github.u0axuan.goofishlite.ui.uiString
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.material.icons.outlined.Close
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.text.style.TextAlign

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import io.github.u0axuan.goofishlite.R
import io.github.u0axuan.goofishlite.data.model.GoofishItem
import io.github.u0axuan.goofishlite.data.model.ItemDetail
import io.github.u0axuan.goofishlite.data.repository.GoofishRepository

@Composable
fun EmptyState(
    modifier: Modifier = Modifier,
    message: String,
    heading: String? = null,
    action: String? = null,
    onAction: () -> Unit = {}
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(androidx.compose.ui.res.painterResource(R.drawable.fish_mark), contentDescription = null,
            modifier = Modifier.size(72.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        Text(
            text = heading ?: uiString(R.string.empty_title),
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = message,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (action != null) {
            Spacer(Modifier.height(12.dp))
            Button(onClick = onAction, shape = MaterialTheme.shapes.medium) { Text(action) }
        }
    }
}

@Composable
fun ProductCard(
    item: GoofishItem,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    modifier: Modifier = Modifier,
    showFavorite: Boolean = true,
    priceNote: String? = null
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (item.imageUrl.isNotBlank()) {
                AsyncImage(
                    model = item.imageUrl,
                    contentDescription = item.title,
                    modifier = Modifier.size(if (LocalDensity.current.fontScale >= 1.3f) 64.dp else 88.dp).clip(MaterialTheme.shapes.medium),
                    contentScale = ContentScale.Fit
                )
            } else {
                Box(
                    Modifier.size(if (LocalDensity.current.fontScale >= 1.3f) 64.dp else 88.dp).background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.medium),
                    contentAlignment = Alignment.Center
                ) { Text(localized("闲置好物","Items"), style = MaterialTheme.typography.labelMedium) }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(item.title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                ListingPrice(item, Modifier.fillMaxWidth())
                if (priceNote != null) Text(priceNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                val meta = listOf(item.location, item.sellerName).filter { it.isNotBlank() }.joinToString(" · ")
                if (meta.isNotBlank()) Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (item.wantCount.isNotBlank()) Text(localized("${item.wantCount} 人想要","${item.wantCount} interested"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (showFavorite) {
                IconButton(onClick = onFavoriteClick) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = if (isFavorite) localized("取消收藏","Unsave") else localized("收藏","Save"),
                        tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemDetailSheet(
    item: GoofishItem,
    repository: GoofishRepository,
    onDismiss: () -> Unit,
    onFavoriteChanged: () -> Unit,
    isLoggedIn: Boolean = false,
    onContactSeller: (GoofishItem) -> Unit = {},
    loadDetail: suspend (GoofishItem) -> ItemDetail = { repository.api.getItemDetail(it) },
    onLoaded: (ItemDetail) -> Unit = {},
    useOption: ((io.github.u0axuan.goofishlite.data.model.ItemSku) -> Unit)? = null
) {
    var detail by remember(item.id) { mutableStateOf<ItemDetail?>(null) }
    var error by remember(item.id) { mutableStateOf("") }
    var loading by remember(item.id) { mutableStateOf(true) }
    var isFavorite by remember(item.id) { mutableStateOf(repository.local.isFavorite(item.id)) }

    var attempt by remember(item.id) { mutableStateOf(0) }
    LaunchedEffect(item.id, attempt) {
        loading = true
        error = ""
        if (attempt == 0) repository.local.addViewedItem(item)
        runCatching { loadDetail(item) }
            .onSuccess { detail = it; repository.local.observePrice(it.item, it.sku); onLoaded(it) }
            .onFailure { error = it.message ?: localized("请检查网络","Check your connection") }
        loading = false
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(topBar = {
            TopAppBar(title = { Text(localized("商品详情","Item details")) }, navigationIcon = {
                IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, contentDescription = localized("关闭详情","Close details")) }
            }, actions = {
                val context = LocalContext.current
                IconButton(onClick = { openOriginalItem(context,item.id) }) {
                    Icon(Icons.Outlined.OpenInNew, contentDescription = localized("在闲鱼打开原商品","Open original listing"))
                }
            })
        }, bottomBar = {
            val resolved = detail?.item ?: item
            androidx.compose.material3.Surface(tonalElevation = 2.dp) {
                Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconButton(onClick = {
                        isFavorite = repository.local.toggleFavorite(resolved)
                        onFavoriteChanged()
                    }) {
                        Icon(if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = if (isFavorite) localized("取消收藏商品","Unsave item") else localized("收藏商品","Save item"))
                    }
                    if (isLoggedIn && resolved.sellerId.isNotBlank()) {
                        Button(onClick = { onDismiss(); onContactSeller(resolved) },
                            shape = MaterialTheme.shapes.medium, modifier = Modifier.weight(1f)) { Text(localized("联系卖家","Contact seller")) }
                    } else OriginalItemButton(item.id, Modifier.weight(1f))
                }
            }
        }) { insets ->
            Box(Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets), contentAlignment = Alignment.TopCenter) {
            Column(
            modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            if (loading) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
            if (!loading && error.isNotBlank()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(localized("详情加载失败，当前显示列表信息","Details unavailable. Showing listing preview."),
                        Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    androidx.compose.material3.TextButton(onClick = { attempt++ }) { Text(localized("重新加载详情","Retry")) }
                }
            }
            Text(detail?.item?.title ?: item.title, style = MaterialTheme.typography.titleMedium)
            SkuPricePanel(detail?.item ?: item, detail?.sku, useOption = useOption)
            val images = detail?.images.orEmpty().ifEmpty { listOf(item.imageUrl) }
            ItemGallery(images, detail?.item?.title ?: item.title)
            val record = remember(detail) { repository.local.quote(item.id) }
            if (record.isNotEmpty()) Text(record, style = MaterialTheme.typography.bodySmall)
            ListingActions(detail?.item ?: item)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = listOf(detail?.sellerCity ?: item.location, detail?.item?.sellerName ?: item.sellerName).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { localized("卖家信息暂不可用","Seller unavailable") },
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (detail != null) {
                if (detail?.description?.isNotBlank() == true) {
                    Text(localized("商品描述","Description"), style = MaterialTheme.typography.titleMedium)
                    Text(detail!!.description, style = MaterialTheme.typography.bodyMedium)
                }
                val sold = detail?.sellerSoldCount.orEmpty()
                if (sold.isNotBlank()) Text(localized("卖家已售：$sold","Seller sales: $sold"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(localized("商品 ID：${item.id}","Item ID: ${item.id}"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            }
        }
    }
}

@Composable
fun QrBitmap(bitmap: Bitmap, modifier: Modifier = Modifier) {
    Image(bitmap = bitmap.asImageBitmap(), contentDescription = localized("闲鱼登录二维码","Goofish sign-in QR code"), modifier = modifier)
}


@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun ProductGridCard(
    item: GoofishItem,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onFavoriteClick: () -> Unit,
    modifier: Modifier = Modifier,
    showFavorite: Boolean = true,
    onHide: (() -> Unit)? = null,
    fresh: Boolean = false,
    viewed: Boolean = false,
    picked: Boolean? = null,
    atLimit: Boolean = false
) {
    Card(
        modifier = modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
            .combinedClickable(enabled = !atLimit, onClick = onClick, onLongClickLabel = localized("不感兴趣","Not interested"), onLongClick = onHide),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column {
            Box(
                modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                contentAlignment = Alignment.Center
            ) {
                if (item.imageUrl.isNotBlank()) {
                    AsyncImage(
                        model = item.imageUrl,
                        contentDescription = item.title,
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                        contentScale = ContentScale.Fit
                    )
                } else {
                    Box(
                        Modifier.fillMaxWidth().aspectRatio(1f)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(localized("闲置好物","Items"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    minLines = 2
                )
                ListingPrice(item, Modifier.fillMaxWidth())
                val meta = listOf(if (fresh) localized("订阅新增","New") else if (viewed) localized("看过","Viewed") else "", item.location, item.sellerName).filter { it.isNotBlank() }.joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (picked != null) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        androidx.compose.material3.Checkbox(checked = picked, onCheckedChange = null, enabled = !atLimit)
                        Text(when {
                            picked -> localized("已选","Selected")
                            atLimit -> localized("已满 4 件","Limit: 4")
                            else -> localized("加入对比","Select")
                        }, style = MaterialTheme.typography.labelMedium)
                    }
                } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    val context = LocalContext.current
                    IconButton(onClick = { openOriginalItem(context, item.id) }) {
                        Icon(Icons.Outlined.OpenInNew, contentDescription = localized("在闲鱼打开原商品","Open original listing"))
                    }
                    if (showFavorite) IconButton(onClick = onFavoriteClick) {
                        Icon(if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = if (isFavorite) localized("取消收藏","Unsave") else localized("收藏","Save"),
                            tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun ListingActions(item: GoofishItem) {
    val context = LocalContext.current
    val clip = androidx.compose.ui.platform.LocalClipboardManager.current
    val address = io.github.u0axuan.goofishlite.data.protocol.OriginalItemLinks.web(item.id)
    var copied by remember(item.id) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            kotlinx.coroutines.delay(2000)
            copied = false
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        androidx.compose.material3.OutlinedButton(modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium,
            onClick = {
                clip.setText(androidx.compose.ui.text.AnnotatedString(address ?: item.id))
                copied = true
            }) {
            Text(when {
                copied -> localized("已复制","Copied")
                address == null -> localized("复制编号","Copy ID")
                else -> localized("复制链接","Copy link")
            })
        }
        if (address != null) androidx.compose.material3.OutlinedButton(
            modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium,
            onClick = {
                val send = android.content.Intent(android.content.Intent.ACTION_SEND)
                    .setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, item.title + "\n" + address)
                context.startActivity(android.content.Intent.createChooser(send, null))
            }) { Text(localized("分享商品","Share")) }
    }
}
