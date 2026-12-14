package io.github.u0axuan.goofishlite.ui.screens

import android.content.Context
import android.content.Intent
import android.content.ActivityNotFoundException
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.SubcomposeAsyncImage
import io.github.u0axuan.goofishlite.data.protocol.OriginalItemLinks
import kotlinx.coroutines.launch

fun openOriginalItem(context: Context, id: String) {
    val web = OriginalItemLinks.web(id)
    val app = OriginalItemLinks.app(id)
    if (web == null || app == null) {
        Toast.makeText(context, "商品 ID 无效，无法打开原商品", Toast.LENGTH_SHORT).show()
        return
    }
    fun launch(url: String, packageName: String? = null): Boolean = try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            if (packageName != null) setPackage(packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
        true
    } catch (_: ActivityNotFoundException) { false }
      catch (_: SecurityException) { false }
    if (launch(app, "com.taobao.idlefish") || launch(web, "com.taobao.idlefish")) return
    if (launch(web)) Toast.makeText(context, "未能直接唤起闲鱼，已打开原商品网页", Toast.LENGTH_SHORT).show()
    else Toast.makeText(context, "无法打开原商品，请检查闲鱼或浏览器是否已安装", Toast.LENGTH_LONG).show()
}

@Composable
private fun GalleryPhoto(url: String, label: String, modifier: Modifier = Modifier) {
    SubcomposeAsyncImage(model = url, contentDescription = label, modifier = modifier,
        contentScale = ContentScale.Fit,
        loading = { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(Modifier.size(32.dp), strokeWidth = 2.dp)
        } },
        error = { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("图片暂时无法加载", style = MaterialTheme.typography.bodyMedium)
        } })
}

@Composable
fun ItemGallery(images: List<String>, title: String, modifier: Modifier = Modifier) {
    val urls = images.filter { it.startsWith("https://") }.distinct()
    if (urls.isEmpty()) return
    val pager = rememberPagerState(pageCount = { urls.size })
    var full by remember { mutableStateOf(false) }
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalPager(state = pager, modifier = Modifier.fillMaxWidth().height(248.dp)) { index ->
            GalleryPhoto(urls[index], "商品图片 " + (index + 1) + "：" + title,
                Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .clickable(onClickLabel = "查看完整图片") { full = true })
        }
        TextButton(onClick = { full = true }) {
            Text((pager.currentPage + 1).toString() + "/" + urls.size + " · 查看完整图片")
        }
    }
    if (full) FullItemGallery(urls, pager.currentPage.coerceIn(0, urls.lastIndex), title) { full = false }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FullItemGallery(urls: List<String>, initialPage: Int, title: String, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val pager = rememberPagerState(initialPage = initialPage, pageCount = { urls.size })
        val scope = rememberCoroutineScope()
        var scale by remember { mutableFloatStateOf(1f) }
        var offset by remember { mutableStateOf(Offset.Zero) }
        var viewport by remember { mutableStateOf(IntSize.Zero) }
        fun reset() { scale = 1f; offset = Offset.Zero }
        LaunchedEffect(pager.currentPage) { reset() }
        val transform = rememberTransformableState { zoom, pan, _ ->
            scale = (scale * zoom).coerceIn(1f, 4f)
            val x = viewport.width * (scale - 1f) / 2f
            val y = viewport.height * (scale - 1f) / 2f
            offset = if (scale <= 1f) Offset.Zero else Offset(
                (offset.x + pan.x).coerceIn(-x, x), (offset.y + pan.y).coerceIn(-y, y))
        }
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Scaffold(topBar = { TopAppBar(
                title = { Text("商品图片 " + (pager.currentPage + 1) + "/" + urls.size) },
                navigationIcon = { IconButton(onClick = onClose) {
                    Icon(Icons.Outlined.Close, contentDescription = "关闭图片查看")
                } }) },
                bottomBar = {
                    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("双指缩放 · 拖动查看细节", style = MaterialTheme.typography.bodySmall)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            TextButton(onClick = { reset(); scope.launch { pager.animateScrollToPage((pager.currentPage - 1).coerceAtLeast(0)) } },
                                enabled = pager.currentPage > 0) { Text("上一张") }
                            TextButton(onClick = { if (scale > 1f) reset() else scale = 2f }) {
                                Text(if (scale > 1f) "还原" else "放大")
                            }
                            TextButton(onClick = { reset(); scope.launch { pager.animateScrollToPage((pager.currentPage + 1).coerceAtMost(urls.lastIndex)) } },
                                enabled = pager.currentPage < urls.lastIndex) { Text("下一张") }
                        }
                    }
                }) { padding ->
                HorizontalPager(state = pager, userScrollEnabled = scale <= 1f,
                    modifier = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) { index ->
                    Box(Modifier.fillMaxSize().clipToBounds().onSizeChanged { viewport = it }
                        .transformable(state = transform, canPan = { scale > 1f }), contentAlignment = Alignment.Center) {
                        GalleryPhoto(urls[index], "商品图片 " + (index + 1) + "：" + title,
                            Modifier.fillMaxSize().graphicsLayer {
                                if (index == pager.currentPage) {
                                    scaleX = scale; scaleY = scale
                                    translationX = offset.x; translationY = offset.y
                                }
                            })
                    }
                }
            }
        }
    }
}

@Composable
fun OriginalItemButton(id: String, modifier: Modifier = Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current
    OutlinedButton(onClick = { openOriginalItem(context, id) }, modifier = modifier,
        enabled = OriginalItemLinks.web(id) != null) {
        Icon(Icons.Outlined.OpenInNew, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text("在闲鱼查看原商品")
    }
}
