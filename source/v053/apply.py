from pathlib import Path
import shutil
p=Path("app/src/main/java/io/github/u0axuan/goofishlite")
o=Path("source/v053")
def edit(path,*pairs):
    f=Path(path) if path.startswith("app/") else p/path
    s=f.read_text()
    for a,b in pairs:
        if a not in s: raise RuntimeError("Missing anchor: "+str(f)+" "+a[:120])
        s=s.replace(a,b,1)
    f.write_text(s)
def imp(path,*names):
    f=p/path;s=f.read_text();i=s.index("\n",s.index("package "))
    f.write_text(s[:i]+"".join("\nimport "+n for n in names if "import "+n not in s.splitlines())+s[i:])
for src,dst in [("SkuModels.kt","data/model/SkuModels.kt"),("SkuPricePanel.kt","ui/screens/SkuPricePanel.kt")]:
    shutil.copyfile(o/src,p/dst)
for src,dst in [("SkuParserTest.kt","app/src/test/java/io/github/u0axuan/goofishlite/data/protocol/SkuParserTest.kt"),("ProductUiTest.kt","app/src/androidTest/java/io/github/u0axuan/goofishlite/ProductUiTest.kt")]:
    f=Path(dst);f.parent.mkdir(parents=True,exist_ok=True);shutil.copyfile(o/src,f)
edit("data/model/GoofishModels.kt",('val sellerAvatar: String = ""\n)','val sellerAvatar: String = "",\n    val multiSkuHint: Boolean = false\n)'),('val images: List<String> = emptyList()\n)','val images: List<String> = emptyList(),\n    val sku: SkuSummary = SkuSummary()\n)'))
a="data/network/GoofishApi.kt"
imp(a,"io.github.u0axuan.goofishlite.data.model.SkuParser","io.github.u0axuan.goofishlite.data.model.SkuStatus")
edit(a,('originalPrice = priceInfo.optString("oriPrice")','originalPrice = priceInfo.optString("oriPrice"),\n                        multiSkuHint = SkuParser.listHint(cardData, price)'),
('originalPrice = ex.optString("originalPrice")','originalPrice = ex.optString("originalPrice"),\n                            multiSkuHint = SkuParser.listHint(ex, price)'),
('        val detailItem = item.copy(','        val sku = SkuParser.parse(itemData, item.multiSkuHint)\n        val detailItem = item.copy(\n            multiSkuHint = sku.status == SkuStatus.MULTIPLE,'),
('            images = imageUrls\n','            images = imageUrls,\n            sku = sku\n'))
edit("data/storage/LocalDataStore.kt",('sellerAvatar = item.optString("sellerAvatar")','sellerAvatar = item.optString("sellerAvatar"),\n                            multiSkuHint = item.optBoolean("multiSkuHint",false)'),
('.put("sellerAvatar", item.sellerAvatar)','.put("sellerAvatar", item.sellerAvatar)\n                    .put("multiSkuHint", item.multiSkuHint)'),
('        invalidPrice = preferences.getBoolean("quality_price", false),','        invalidPrice = preferences.getBoolean("quality_price", false),\n        hideMultiSku = preferences.getBoolean("quality_multi_sku", false),'),
('            .putBoolean("quality_price", value.invalidPrice)','            .putBoolean("quality_price", value.invalidPrice)\n            .putBoolean("quality_multi_sku",value.hideMultiSku)'))
edit("data/model/QualityFilter.kt",('val keywords: List<String> = emptyList()','val keywords: List<String> = emptyList(),\n    val hideMultiSku: Boolean = false'),
('        if (!enabled) return false','        if (!enabled) return false\n        if (hideMultiSku && (item.multiSkuHint || item.price.contains("起") || listOf("多规格","多型号","多个型号").any { item.title.contains(it) })) return true'),
('"拍下不发货", "仅供展示勿拍"','"拍下不发货", "仅供展示勿拍", "标价为配件", "标价是定金", "标价非实际价格"'))
edit("ui/screens/QualityFilterBar.kt",('                    FilterToggle("隐藏缺失或无效价格（含零元）", draft.invalidPrice) { draft = draft.copy(invalidPrice = it) }','                    FilterToggle("隐藏缺失或无效价格（含零元）", draft.invalidPrice) { draft = draft.copy(invalidPrice = it) }\n                    FilterToggle("隐藏有多规格线索的商品", draft.hideMultiSku) { draft = draft.copy(hideMultiSku = it) }\n                    Text("仅依据列表明确线索过滤，未核实商品仍可能包含多规格。",style = MaterialTheme.typography.bodySmall)'))
c="ui/screens/Components.kt"
imp(c,"androidx.compose.foundation.layout.fillMaxSize","androidx.compose.foundation.layout.heightIn","androidx.compose.foundation.layout.navigationBarsPadding","androidx.compose.foundation.layout.consumeWindowInsets","androidx.compose.foundation.layout.BoxWithConstraints","androidx.compose.material3.Scaffold","androidx.compose.material3.TopAppBar","androidx.compose.material.icons.outlined.Close","androidx.compose.ui.window.Dialog","androidx.compose.ui.window.DialogProperties","androidx.compose.material3.OutlinedButton","androidx.compose.ui.platform.LocalDensity")
edit(c,('Text(item.price.ifBlank { "价格暂无" }, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)','ListingPrice(item, Modifier.fillMaxWidth())'),
('modifier = Modifier.fillMaxWidth().padding(10.dp),','modifier = Modifier.fillMaxWidth().padding(12.dp),'),
('Modifier.size(104.dp)','Modifier.size(if (LocalDensity.current.fontScale >= 1.3f) 64.dp else 88.dp)'),
('Modifier.size(104.dp)','Modifier.size(if (LocalDensity.current.fontScale >= 1.3f) 64.dp else 88.dp)'),
('''    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            OriginalItemButton(item.id, Modifier.fillMaxWidth())
            Column(
            modifier = Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(bottom = 24.dp),''','''    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(topBar = {
            TopAppBar(title = { Text("商品详情") }, navigationIcon = {
                IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, contentDescription = "关闭详情") }
            }, actions = {
                val context = LocalContext.current
                IconButton(onClick = { openOriginalItem(context,item.id) }) {
                    Icon(Icons.Outlined.OpenInNew, contentDescription = "在闲鱼打开原商品")
                }
            })
        }) { insets ->
            Box(Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets), contentAlignment = Alignment.TopCenter) {
            Column(
            modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),'''),
('''            val images = detail?.images.orEmpty().ifEmpty { listOf(item.imageUrl) }
            ItemGallery(images, detail?.item?.title ?: item.title)
            Text(detail?.item?.title ?: item.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(detail?.item?.price ?: item.price, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)''','''            OriginalItemButton(item.id, Modifier.fillMaxWidth())
            val images = detail?.images.orEmpty().ifEmpty { listOf(item.imageUrl) }
            ItemGallery(images, detail?.item?.title ?: item.title)
            Text(detail?.item?.title ?: item.title, style = MaterialTheme.typography.titleLarge)
            SkuPricePanel(detail?.item ?: item, detail?.sku)'''),
('''            Text("商品 ID：''','''            Text("商品 ID：'''),
('''            }
        }
    }
}

@Composable
fun QrBitmap''','''            }
            }
        }
    }
}

@Composable
fun QrBitmap'''))
f=p/c
v=f.read_text()
start=v.index("                Row(verticalAlignment = Alignment.CenterVertically) {",v.index("fun ProductGridCard"))
end=v.index("                val meta =",start)
v=v[:start]+"                ListingPrice(item, Modifier.fillMaxWidth())\n"+v[end:]
# Use a compact action row separate from the image, rather than overlapping touch targets.
start=v.index("                val context = LocalContext.current",v.index("fun ProductGridCard"))
end=v.index("            Column(",start)
v=v[:start]+"            }\n"+v[end:]
start=v.index("                ListingPrice(item, Modifier.fillMaxWidth())",v.index("fun ProductGridCard"))
idx=v.index("\n            }\n        }\n    }\n}",start)
v=v[:idx]+'''
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    val context = LocalContext.current
                    IconButton(onClick = { openOriginalItem(context, item.id) }) {
                        Icon(Icons.Outlined.OpenInNew, contentDescription = "在闲鱼打开原商品")
                    }
                    if (showFavorite) IconButton(onClick = onFavoriteClick) {
                        Icon(if (isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = if (isFavorite) "取消收藏" else "收藏",
                            tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }'''+v[idx:]
v=v.replace("ContentScale.Crop","ContentScale.Fit").replace("if (isFavorite) MaterialTheme.colorScheme.error","if (isFavorite) MaterialTheme.colorScheme.primary")
f.write_text(v)
for x in ["ui/screens/HomeScreen.kt","ui/screens/SearchScreen.kt"]:
    edit(x,('StaggeredGridCells.Adaptive(148.dp)','StaggeredGridCells.Adaptive(productGridMinWidth())'))
s="ui/screens/SearchScreen.kt"
imp(s,"androidx.compose.foundation.layout.Box","androidx.compose.foundation.layout.heightIn")
edit(s,('''        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = { historyDialog = true }, enabled = !loading) { Text("最近搜索") }
        }
        QualityFilterBar(repository.local, quality, items.size - visibleItems.size)''','''        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { QualityFilterBar(repository.local, quality, items.size - visibleItems.size) }
            TextButton(onClick = { historyDialog = true }, enabled = !loading) { Text("历史") }
        }'''),
('label = { Text("价格最低") }','label = { Text("展示价排序") }'),
('else "价格区间"','else "展示价区间"'))
# A consistent screen title comes from the shared top app bar, not duplicated in Home.
g="ui/GoofishLiteApp.kt"
imp(g,"androidx.compose.ui.platform.LocalDensity","androidx.compose.ui.text.style.TextOverflow")
edit(g,('val expandedNavigation = maxWidth >= 600.dp','val expandedNavigation = maxWidth >= 600.dp'),
('label = { Text(stringResource(tab.labelRes)) }','label = { Text(stringResource(tab.labelRes), maxLines = 1, overflow = TextOverflow.Ellipsis) },\n                                alwaysShowLabel = LocalDensity.current.fontScale < 1.3f'),
('label = { Text(stringResource(tab.labelRes)) }','label = { Text(stringResource(tab.labelRes), maxLines = 1, overflow = TextOverflow.Ellipsis) }'))
edit("ui/screens/HomeScreen.kt",('modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp)','modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)'),
('modifier = Modifier.fillMaxSize()\n            ) {\n                LazyVerticalStaggeredGrid','modifier = Modifier.weight(1f).fillMaxWidth()\n            ) {\n                LazyVerticalStaggeredGrid'),
('start = 12.dp,\n                        end = 12.dp,','start = 16.dp,\n                        end = 16.dp,'))
edit("ui/screens/MyItemsScreen.kt",('items = it.items','items = it.items.distinctBy { item -> item.id }'))
edit("app/build.gradle.kts",("versionCode = 7","versionCode = 8"),('versionName = "0.5.2-beta1"','versionName = "0.5.3-beta1"'),
('    testImplementation("junit:junit:4.13.2")','''    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    androidTestImplementation(platform("androidx.compose:compose-bom:2026.12.00"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    debugImplementation("androidx.compose.ui:ui-test-manifest")'''))
print("v0.5.3 SKU and UI overlay applied")
