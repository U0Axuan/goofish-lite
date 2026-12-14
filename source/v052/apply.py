from pathlib import Path
import shutil
p=Path("app/src/main/java/io/github/u0axuan/goofishlite")
o=Path("source/v052")
def edit(path,*pairs):
    f=Path(path) if path.startswith("app/") else p/path
    s=f.read_text()
    for a,b in pairs:
        if a not in s: raise RuntimeError("Missing anchor in "+str(f)+": "+a[:100])
        s=s.replace(a,b,1)
    f.write_text(s)
def imports(path,*names):
    f=p/path
    s=f.read_text()
    pos=s.index("\n",s.index("package "))
    add="".join("\nimport "+n for n in names if "import "+n not in s.splitlines())
    f.write_text(s[:pos]+add+s[pos:])
for src,dst in [("ItemGallery.kt","ui/screens/ItemGallery.kt"),("OriginalItemLinks.kt","data/protocol/OriginalItemLinks.kt")]:
    shutil.copyfile(o/src,p/dst)
shutil.copyfile(o/"OriginalItemLinksTest.kt","app/src/test/java/io/github/u0axuan/goofishlite/data/protocol/OriginalItemLinksTest.kt")
c="ui/screens/Components.kt"
imports(c,"androidx.compose.material.icons.outlined.OpenInNew","androidx.compose.ui.platform.LocalContext","androidx.compose.material3.rememberModalBottomSheetState")
edit(c,('shape = RoundedCornerShape(18.dp),','shape = MaterialTheme.shapes.large,'),
('    ModalBottomSheet(onDismissRequest = onDismiss) {\n        Column(\n            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),','    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {\n        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {\n            OriginalItemButton(item.id, Modifier.fillMaxWidth())\n            Column(\n            modifier = Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(bottom = 24.dp),'),
('''            val image = detail?.images?.firstOrNull().orEmpty().ifBlank { item.imageUrl }
            if (image.isNotBlank()) {
                AsyncImage(
                    model = image,
                    contentDescription = item.title,
                    modifier = Modifier.fillMaxWidth().height(230.dp),
                    contentScale = ContentScale.Crop
                )
            }''','''            val images = detail?.images.orEmpty().ifEmpty { listOf(item.imageUrl) }
            ItemGallery(images, detail?.item?.title ?: item.title)'''),
('''        }
    }
}

@Composable
fun QrBitmap''','''            }
        }
    }
}

@Composable
fun QrBitmap'''),
('''                if (showFavorite) {
                    IconButton(
                        onClick = onFavoriteClick,''','''                val context = LocalContext.current
                IconButton(onClick = { openOriginalItem(context, item.id) },
                    modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f), CircleShape).size(48.dp)) {
                    Icon(Icons.Outlined.OpenInNew, contentDescription = "在闲鱼打开原商品")
                }
                if (showFavorite) {
                    IconButton(
                        onClick = onFavoriteClick,'''))
f=p/c
v=f.read_text().replace("color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold","color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold").replace("color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold","color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold").replace("color = MaterialTheme.colorScheme.error,\n                        fontWeight = FontWeight.Bold","color = MaterialTheme.colorScheme.primary,\n                        fontWeight = FontWeight.Bold")
f.write_text(v)
edit("data/network/GoofishApi.kt",('''            if (finalRet.contains("RGV587", ignoreCase = true) || finalRet.contains("USER_VALIDATE", ignoreCase = true)) {
                throw GoofishApiException("闲鱼要求进行安全验证。请先打开官方闲鱼 App 完成验证，稍后再试；Goofish Lite 不会绕过风控。", SessionFailure.VERIFICATION)
            }
            when (classifySessionFailure(finalRet)) {''','''            when (classifySessionFailure(finalRet)) {
                SessionFailure.RESTRICTED -> throw GoofishApiException("闲鱼限制了此第三方接口请求（RGV587）。官方 App 可能正常且没有验证提示；请稍后重试或在闲鱼查看原商品。登录凭证保留。", SessionFailure.RESTRICTED)
                SessionFailure.VERIFICATION -> throw GoofishApiException("此接口返回 USER_VALIDATE。若官方闲鱼 App 有验证提示，请在那里完成；若没有，请稍后再试。登录凭证保留。", SessionFailure.VERIFICATION)'''))
edit("data/protocol/SessionFailure.kt",('OTHER, TOKEN, EXPIRED, VERIFICATION','OTHER, TOKEN, EXPIRED, VERIFICATION, RESTRICTED'),
('    ret.contains("RGV587", true) || ret.contains("USER_VALIDATE", true) -> SessionFailure.VERIFICATION','    ret.substringBefore("::").contains("RGV587", true) -> SessionFailure.RESTRICTED\n    ret.substringBefore("::").contains("USER_VALIDATE", true) -> SessionFailure.VERIFICATION'))
edit("data/repository/GoofishRepository.kt",('SessionFailure.VERIFICATION -> "需在官方 App 完成安全验证；凭证已保留。"','SessionFailure.VERIFICATION -> "该接口要求验证；若官方 App 无提示，请稍后重试。凭证已保留。"\n                            SessionFailure.RESTRICTED -> "第三方接口暂受限（RGV587），不代表官方 App 需要验证。凭证已保留。"'))
s="ui/screens/SearchScreen.kt"
imports(s,"androidx.compose.ui.Alignment","androidx.compose.ui.text.style.TextOverflow")
edit(s,('    var expanded by remember { mutableStateOf(false) }','    var expanded by remember { mutableStateOf(false) }\n    var historyDialog by remember { mutableStateOf(false) }\n    var clearHistoryDialog by remember { mutableStateOf(false) }'),
('                    repository.local.addSearchHistory(keyword)\n                    history = repository.local.searchHistory()','                    if (reset) { repository.local.addSearchHistory(keyword); history = repository.local.searchHistory() }'),
('        QualityFilterBar(repository.local, quality, items.size - visibleItems.size)','''        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = { historyDialog = true }, enabled = !loading) { Text("最近搜索") }
        }
        QualityFilterBar(repository.local, quality, items.size - visibleItems.size)'''),
('                Text(stringResource(io.github.u0axuan.goofishlite.R.string.recent_searches), style = MaterialTheme.typography.titleSmall)','''                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(io.github.u0axuan.goofishlite.R.string.recent_searches), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    TextButton(onClick = { clearHistoryDialog = true }) { Text("清空") }
                }'''),
('history.take(6).forEach { keyword ->','history.take(12).forEach { keyword ->'),
('    if (priceDialogVisible) {','''    if (historyDialog) {
        AlertDialog(onDismissRequest = { historyDialog = false }, title = { Text("最近搜索") },
            text = {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                    if (history.isEmpty()) Text("暂无搜索记录", style = MaterialTheme.typography.bodyMedium)
                    history.forEach { keyword ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { query = keyword; historyDialog = false; runSearch(true) },
                                modifier = Modifier.weight(1f)) { Text(keyword, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                            TextButton(onClick = {
                                repository.local.removeSearchHistory(keyword)
                                history = repository.local.searchHistory()
                            }) { Text("删除") }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { historyDialog = false }) { Text("完成") } },
            dismissButton = { TextButton(onClick = { historyDialog = false; clearHistoryDialog = true },
                enabled = history.isNotEmpty()) { Text("清空全部") } })
    }
    if (clearHistoryDialog) {
        AlertDialog(onDismissRequest = { clearHistoryDialog = false }, title = { Text("清空最近搜索？") },
            text = { Text("只删除本机搜索记录，不影响闲鱼账号或收藏。") },
            confirmButton = { TextButton(onClick = {
                repository.local.clearSearchHistory()
                history = emptyList()
                clearHistoryDialog = false
            }) { Text("清空") } },
            dismissButton = { TextButton(onClick = { clearHistoryDialog = false }) { Text("取消") } })
    }
    if (priceDialogVisible) {'''))
f=p/s
v=f.read_text()
for field,name in [("","综合"),("create","最新发布"),("price","价格最低")]:
    predicate="sortField.isBlank()" if not field else 'sortField == "'+field+'"'
    original='            AssistChip(\n                onClick = {\n                    sortField = "'+field+'"'
    if original not in v: raise RuntimeError("Sort chip anchor")
    v=v.replace(original,'            FilterChip(\n                selected = '+predicate+',\n                onClick = {\n                    sortField = "'+field+'"',1)
    old='label = { Text(if ('+predicate+') "'+("综合排序" if not field else name)+' ✓" else "'+name+'") }'
    if old not in v: raise RuntimeError("Sort label anchor "+name)
    v=v.replace(old,'label = { Text("'+name+'") }',1)
f.write_text(v)
edit("data/storage/LocalDataStore.kt",('    fun clearSearchHistory() = synchronized(lock) {','''    fun removeSearchHistory(keyword: String) = synchronized(lock) {
        val current = searchHistory().filterNot { it.equals(keyword, ignoreCase = true) }
        preferences.edit().putString(KEY_SEARCHES, JSONArray(current).toString()).apply()
    }
    fun clearSearchHistory() = synchronized(lock) {'''))
r="ui/screens/ProfileScreen.kt"
imports(r,"androidx.compose.material3.CardDefaults")
f=p/r
v=f.read_text().replace("Card(shape = RoundedCornerShape(20.dp))","Card(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow))").replace(".padding(18.dp)",".padding(16.dp)").replace("遇到闲鱼验证码或安全验证时，请在官方 App 中完成，不要向任何人提供 Cookie。","第三方接口可能单独受限；官方 App 有验证提示时才在那里完成。不要向任何人提供 Cookie。")
f.write_text(v)
edit("ui/screens/HomeScreen.kt",("padding(horizontal = 18.dp, vertical = 10.dp)","padding(horizontal = 16.dp, vertical = 10.dp)"))
f="ui/screens/FavoritesScreen.kt"
imports(f,"androidx.compose.foundation.horizontalScroll","androidx.compose.foundation.rememberScrollState","androidx.compose.ui.Alignment")
edit(f,('    user: UserProfile?,\n    modifier: Modifier = Modifier','    user: UserProfile?,\n    onContactSeller: (GoofishItem) -> Unit,\n    modifier: Modifier = Modifier'),
('remoteItems = result.items','remoteItems = result.items.distinctBy { it.id }'),
('remoteItems = remoteItems + result.items','remoteItems = (remoteItems + result.items).distinctBy { it.id }'),
('Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {','Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {'),
('            isLoggedIn = user != null\n','            isLoggedIn = user != null,\n            onContactSeller = onContactSeller\n'))
edit("ui/GoofishLiteApp.kt",('AppTab.FAVORITES -> FavoritesScreen(repository, user)','AppTab.FAVORITES -> FavoritesScreen(repository, user, onContactSeller = { item ->\n                            pendingChatItem = item\n                            selectedTab = AppTab.MESSAGES\n                        })'),
('''                        actions = {
                            if (user != null) Text("已登录", modifier = Modifier.padding(end = 16.dp))
                        }''','''                        actions = {}'''))
edit("ui/screens/MessagesScreen.kt",('Column(Modifier.fillMaxWidth().padding(14.dp)','Column(Modifier.fillMaxWidth().padding(16.dp)'),
('Text(conversation.peerName, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))','Text(conversation.peerName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)'),
('shape = RoundedCornerShape(16.dp),','shape = MaterialTheme.shapes.medium,'))
edit("ui/screens/PublishScreen.kt",('shape = RoundedCornerShape(24.dp),','shape = MaterialTheme.shapes.extraLarge,'),
('verticalScroll(rememberScrollState()).padding(20.dp)','verticalScroll(rememberScrollState()).padding(16.dp)'))
edit("ui/screens/MyItemsScreen.kt",('padding(horizontal = 18.dp).padding(bottom = 28.dp)','padding(horizontal = 16.dp).padding(bottom = 24.dp)'))
f=p/"ui/theme/Theme.kt"
v=f.read_text()
start=v.index("private val GoofishShapes = Shapes(")
end=v.index("\n\n@Composable",start)
f.write_text(v[:start]+"private val GoofishShapes = Shapes()"+v[end:])
edit("app/build.gradle.kts",("versionCode = 6","versionCode = 7"),('versionName = "0.5.1-beta1"','versionName = "0.5.2-beta1"'))
print("v0.5.2 overlay applied")
