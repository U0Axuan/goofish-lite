from pathlib import Path
import shutil
p=Path("app/src/main/java/io/github/u0axuan/goofishlite")
o=Path("source/v051")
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
for src,dst in [("GoofishRepository.kt","data/repository/GoofishRepository.kt"),("SessionFailure.kt","data/protocol/SessionFailure.kt"),("QualityFilter.kt","data/model/QualityFilter.kt"),("QualityFilterBar.kt","ui/screens/QualityFilterBar.kt")]:
    shutil.copyfile(o/src,p/dst)
shutil.copyfile(o/"SessionAndFilterTest.kt","app/src/test/java/io/github/u0axuan/goofishlite/data/protocol/SessionAndFilterTest.kt")
a="data/network/GoofishApi.kt"
imports(a,"io.github.u0axuan.goofishlite.data.protocol.SessionFailure","io.github.u0axuan.goofishlite.data.protocol.classifySessionFailure")
edit(a,
("class GoofishApi {","class GoofishApi(private val onCookieChanged: (String) -> Unit = {}) {\n    private val requestLock = Any()\n    private var cookieEpoch = 0L"),
("fun clearCookies() = synchronized(cookieLock) { cookies.clear() }","fun clearCookies() = synchronized(cookieLock) { cookieEpoch++; cookies.clear() }"),
('): JSONObject {\n        val initialToken =','): JSONObject = synchronized(requestLock) {\n        val requestEpoch = synchronized(cookieLock) { cookieEpoch }\n        val initialToken ='),
("if (isTokenError(ret)) {","if (classifySessionFailure(ret) == SessionFailure.TOKEN && synchronized(cookieLock) { cookieEpoch == requestEpoch }) {"),
('if (isTokenError(finalRet)) {\n                throw GoofishApiException("登录状态已失效，请重新扫码登录。")\n            }','when (classifySessionFailure(finalRet)) {\n                SessionFailure.TOKEN -> throw GoofishApiException("闲鱼接口令牌暂不可用，请稍后重试；不会清除登录凭证。", SessionFailure.TOKEN)\n                SessionFailure.EXPIRED -> throw GoofishApiException("闲鱼会话已过期，请在我的页面重新验证或扫码。", SessionFailure.EXPIRED)\n                else -> Unit\n            }'),
('GoofishApiException("闲鱼要求进行安全验证。请先打开官方闲鱼 App 完成验证，稍后再试；Goofish Lite 不会绕过风控。")','GoofishApiException("闲鱼要求进行安全验证。请先打开官方闲鱼 App 完成验证，稍后再试；Goofish Lite 不会绕过风控。", SessionFailure.VERIFICATION)'),
("        return response\n    }\n\n    private fun mtopRequestOnce","        if (synchronized(cookieLock) { cookieEpoch != requestEpoch }) throw GoofishApiException(\"会话已切换，请重新操作。\")\n        response\n    }\n\n    private fun mtopRequestOnce"),
('    ): String {\n        val connection = (URL(url).openConnection()','    ): String = synchronized(requestLock) {\n        val requestEpoch = synchronized(cookieLock) { cookieEpoch }\n        val connection = (URL(url).openConnection()'),
('mergeResponseCookies(connection.headerFields)','mergeResponseCookies(connection.headerFields, requestEpoch)'),
('            return text\n        } finally {','            text\n        } finally {'),
('private fun mergeResponseCookies(headers: Map<String?, List<String>?>) {','private fun mergeResponseCookies(headers: Map<String?, List<String>?>, requestEpoch: Long) {'),
('        synchronized(cookieLock) {\n            setCookies.forEach','        synchronized(cookieLock) {\n            if (requestEpoch != cookieEpoch) return\n            val before = currentCookieHeader()\n            setCookies.forEach'),
('            }\n        }\n    }\n\n    private fun readFully','            }\n            val after = currentCookieHeader()\n            if (after != before) onCookieChanged(after)\n        }\n    }\n\n    private fun readFully'),
('class GoofishApiException(message: String) : Exception(message)','class GoofishApiException(message: String, val failure: SessionFailure = SessionFailure.OTHER) : Exception(message)'))
edit("data/storage/SecureCookieStore.kt",
('        return runCatching {\n            val cipher','        return run {\n            val cipher'),
('        }.getOrElse {\n            clear()\n            null\n        }','        }'),
('        preferences.edit()\n            .putString(KEY_IV','        check(preferences.edit()\n            .putString(KEY_IV'),
('            .apply()\n    }\n\n    fun read()','            .commit()) { "Unable to persist encrypted session" }\n    }\n\n    fun read()'))
l="data/storage/LocalDataStore.kt"
imports(l,"io.github.u0axuan.goofishlite.data.model.QualityFilter","kotlinx.coroutines.flow.MutableStateFlow","kotlinx.coroutines.flow.asStateFlow")
edit(l,("    private val lock = Any()",'''    private val lock = Any()
    private val _qualityFilter = MutableStateFlow(QualityFilter(
        enabled = preferences.getBoolean("quality_enabled", true),
        suspicious = preferences.getBoolean("quality_suspicious", true),
        missingImage = preferences.getBoolean("quality_image", false),
        invalidPrice = preferences.getBoolean("quality_price", false),
        keywords = preferences.getString("quality_keywords", "").orEmpty().lines().filter { it.isNotBlank() }
    ))
    val qualityFilter = _qualityFilter.asStateFlow()
    fun setQualityFilter(value: QualityFilter) {
        preferences.edit().putBoolean("quality_enabled", value.enabled)
            .putBoolean("quality_suspicious", value.suspicious)
            .putBoolean("quality_image", value.missingImage)
            .putBoolean("quality_price", value.invalidPrice)
            .putString("quality_keywords", value.keywords.joinToString("\\n")).apply()
        _qualityFilter.value = value
    }'''))
a="ui/GoofishLiteApp.kt"
imports(a,"androidx.compose.runtime.collectAsState","androidx.compose.foundation.layout.consumeWindowInsets","androidx.compose.foundation.layout.imePadding")
edit(a,('    var user by remember { mutableStateOf<UserProfile?>(null) }','    val user by repository.user.collectAsState()'),
('    LaunchedEffect(Unit) {\n        user = repository.restoreSession()\n    }','    LaunchedEffect(user?.userId) { if (user == null) { unreadCount = 0; pendingChatItem = null; showPublish = false; showMyItems = false } }'),
('modifier = Modifier.fillMaxSize().padding(innerPadding)','modifier = Modifier.fillMaxSize().padding(innerPadding).consumeWindowInsets(innerPadding).imePadding()'),
('                                user = it\n',''))
m="MainActivity.kt"
imports(m,"androidx.lifecycle.lifecycleScope","kotlinx.coroutines.launch")
edit(m,("    override fun onCreate","    override fun onResume() {\n        super.onResume()\n        if (::repository.isInitialized) lifecycleScope.launch { repository.restoreSession() }\n    }\n\n    override fun onCreate"))
r="ui/screens/ProfileScreen.kt"
imports(r,"androidx.compose.runtime.collectAsState","androidx.compose.runtime.DisposableEffect","androidx.compose.foundation.layout.fillMaxSize")
edit(r,
('    val scope = rememberCoroutineScope()','    val scope = rememberCoroutineScope()\n    val sessionStatus by repository.sessionStatus.collectAsState()\n    val quality by repository.local.qualityFilter.collectAsState()\n    DisposableEffect(Unit) { onDispose { repository.cancelLogin() } }'),
('        scope.launch {\n            generating = true','        scope.launch {\n            repository.beginLogin()\n            generating = true'),
('                qrError = result.exceptionOrNull()?.message ?: "登录状态查询失败。"\n                return@LaunchedEffect','                qrError = "二维码状态暂时无法查询，正在有限重试…"\n                return@repeat'),
('            when (result.getOrThrow()) {','            qrError = ""\n            when (result.getOrThrow()) {'),
('modifier = modifier.verticalScroll(rememberScrollState()).padding(18.dp)','modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)'),
('                Spacer(Modifier.height(4.dp))','                Text(sessionStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)\n                TextButton(onClick = { scope.launch { repository.restoreSession(force = true) } }) { Text("重新验证登录状态") }\n                Spacer(Modifier.height(4.dp))'),
('        Card(shape = RoundedCornerShape(20.dp)) {\n            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {\n                Text("账号与隐私"','        Card(shape = RoundedCornerShape(20.dp)) {\n            Column(Modifier.fillMaxWidth().padding(16.dp)) {\n                Text("内容偏好", style = MaterialTheme.typography.titleMedium)\n                QualityFilterBar(repository.local, quality)\n            }\n        }\n        Card(shape = RoundedCornerShape(20.dp)) {\n            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {\n                Text("账号与隐私"'),
('                loginDialogVisible = false\n                qrSession = null\n            },','                loginDialogVisible = false\n                qrSession = null\n                repository.cancelLogin()\n            },'),
('Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {\n                    when {','Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {\n                    when {'),
('                    loginDialogVisible = false\n                    qrSession = null\n                }) { Text("取消") }','                    loginDialogVisible = false\n                    qrSession = null\n                    repository.cancelLogin()\n                }) { Text("取消") }'))
for s in ["ui/screens/HomeScreen.kt","ui/screens/SearchScreen.kt"]:
    imports(s,"androidx.compose.runtime.collectAsState","androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan")
    edit(s,('    val gridState = rememberLazyStaggeredGridState()','    val quality by repository.local.qualityFilter.collectAsState()\n    val visibleItems = remember(items, quality) { items.filterNot { quality.hides(it) } }\n    val gridState = rememberLazyStaggeredGridState()'),
    ('columns = StaggeredGridCells.Fixed(2)','columns = StaggeredGridCells.Adaptive(148.dp)'),
    ('items(items, key = { it.id })','items(visibleItems, key = { it.id })'))
h="ui/screens/HomeScreen.kt"
imports(h,"androidx.compose.ui.text.style.TextOverflow")
edit(h,
('if (refreshing || user == null) return','if (refreshing || loading || loadingMore || user == null) return'),
('if (loadingMore || !hasMore || loadMoreError.isNotBlank() || user == null) return','if (loadingMore || loading || refreshing || !hasMore || loadMoreError.isNotBlank() || user == null) return'),
('items = result.items\n                page = 1','items = result.items.distinctBy { it.id }\n                page = 1'),
('items = result.items\n                    page = 1','items = result.items.distinctBy { it.id }\n                    page = 1'),
('LaunchedEffect(items.size, hasMore, loadingMore, loadMoreError, user?.userId)','LaunchedEffect(visibleItems.size, hasMore, loadingMore, refreshing, loadMoreError, user?.userId)'),
('if (user == null || items.isEmpty() || !hasMore || loadingMore || loadMoreError.isNotBlank())','if (user == null || visibleItems.isEmpty() || !hasMore || loadingMore || refreshing || loadMoreError.isNotBlank())'),
('lastVisible >= items.size - 4','lastVisible >= visibleItems.size - 4'),
('style = MaterialTheme.typography.headlineMedium)','style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)'),
('style = MaterialTheme.typography.bodyMedium,\n                        color = MaterialTheme.colorScheme.onSurfaceVariant','style = MaterialTheme.typography.bodySmall,\n                        maxLines = 2, overflow = TextOverflow.Ellipsis,\n                        color = MaterialTheme.colorScheme.onSurfaceVariant'),
('            }\n        }\n\n        if (user == null)','            }\n            QualityFilterBar(repository.local, quality, items.size - visibleItems.size)\n        }\n\n        if (user == null)'),
('        } else if (items.isEmpty()) {\n            EmptyState(modifier = Modifier.fillMaxSize(), message = "闲鱼暂时没有返回推荐商品，请稍后下拉刷新。")','        } else if (visibleItems.isEmpty()) {\n            Column(Modifier.fillMaxWidth().weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {\n                Text(if (items.isEmpty()) "暂时没有推荐商品" else "当前商品均被过滤", modifier = Modifier.padding(12.dp))\n                TextButton(onClick = { refreshFeed() }, enabled = !refreshing && !loadingMore) { Text("刷新") }\n                if (hasMore) TextButton(onClick = { loadMoreError = ""; loadMore() }, enabled = !loadingMore) { Text("加载更多原始商品") }\n            }'),
('                    if (loadingMore) {\n                        item {','                    if (loadingMore) {\n                        item(span = StaggeredGridItemSpan.FullLine) {'),
('                    if (loadMoreError.isNotBlank()) {\n                        item {','                    if (loadMoreError.isNotBlank()) {\n                        item(span = StaggeredGridItemSpan.FullLine) {'),
('                                    loadMoreError = ""\n                                },','                                    loadMoreError = ""\n                                    loadMore()\n                                },'))
s="ui/screens/SearchScreen.kt"
imports(s,"androidx.compose.foundation.text.KeyboardActions","androidx.compose.foundation.text.KeyboardOptions","androidx.compose.ui.text.input.ImeAction","androidx.compose.ui.platform.LocalFocusManager")
f=p/s
v=f.read_text()
start=v.index("        SearchBar(")
end=v.index("\n        Row(",start)
v=v[:start]+'''        val focusManager = LocalFocusManager.current
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(), singleLine = true,
            placeholder = { Text(stringResource(io.github.u0axuan.goofishlite.R.string.search_hint)) },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = { TextButton(onClick = { focusManager.clearFocus(); runSearch(true) }, enabled = query.isNotBlank() && !loading) { Text("搜索") } },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus(); runSearch(true) })
        )
        QualityFilterBar(repository.local, quality, items.size - visibleItems.size)
'''+v[end:]
f.write_text(v)
edit(s,('items = if (reset) result.items else (items + result.items).distinctBy { it.id }','items = if (reset) result.items.distinctBy { it.id } else (items + result.items).distinctBy { it.id }'),
('if (items.isEmpty() && !loading) {','if (visibleItems.isEmpty() && !loading) {'),
('            if (query.isBlank()) {','            if (items.isNotEmpty()) {\n                Text("当前结果均被过滤，可修改过滤规则。", style = MaterialTheme.typography.bodyMedium)\n                if (hasMore) TextButton(onClick = { runSearch(false) }) { Text("加载更多原始商品") }\n            } else if (query.isBlank()) {'),
('                if (hasMore) {\n                    item {','                if (hasMore) {\n                    item(span = StaggeredGridItemSpan.FullLine) {'))
c="ui/screens/Components.kt"
imports(c,"androidx.compose.foundation.rememberScrollState","androidx.compose.foundation.verticalScroll","androidx.compose.foundation.layout.widthIn","androidx.compose.ui.text.style.TextAlign")
edit(c,('modifier = modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 36.dp)','modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)'),
('            text = message,\n            style','            text = message,\n            textAlign = TextAlign.Center,\n            style'),
('modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp)','modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp)'),
('.size(36.dp)','.size(48.dp)'),
('modifier = Modifier.weight(1f)\n                    )\n                    if (item.originalPrice','modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis\n                    )\n                    if (item.originalPrice'),
('color = MaterialTheme.colorScheme.onSurfaceVariant,\n                            maxLines = 1\n','color = MaterialTheme.colorScheme.onSurfaceVariant,\n                            modifier = Modifier.widthIn(max = 64.dp), maxLines = 1, overflow = TextOverflow.Ellipsis\n'))
m="ui/screens/MessagesScreen.kt"
imports(m,"androidx.compose.foundation.layout.imePadding","androidx.compose.foundation.lazy.rememberLazyListState")
edit(m,('modifier = Modifier.fillMaxWidth().heightIn(min = 460.dp, max = 720.dp).padding(horizontal = 16.dp).padding(bottom = 24.dp)','modifier = Modifier.fillMaxWidth().heightIn(max = 720.dp).imePadding().padding(horizontal = 16.dp).padding(bottom = 12.dp)'),
('    var messages by remember(conversation.id) { mutableStateOf(emptyList<ChatMessage>()) }','    var messages by remember(conversation.id) { mutableStateOf(emptyList<ChatMessage>()) }\n    val chatList = rememberLazyListState()\n    LaunchedEffect(messages.size) { if (messages.isNotEmpty()) chatList.scrollToItem(messages.lastIndex) }'),
('LazyColumn(modifier = Modifier.weight(1f), verticalArrangement','LazyColumn(state = chatList, modifier = Modifier.weight(1f), verticalArrangement'),
('Text(conversation.peerName, style = MaterialTheme.typography.titleLarge)','Text(conversation.peerName, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)'))
u="ui/screens/PublishScreen.kt"
imports(u,"androidx.compose.foundation.layout.imePadding","androidx.compose.foundation.layout.widthIn")
edit(u,('Modifier.fillMaxWidth().padding(horizontal = 12.dp).heightIn(max = 820.dp)','Modifier.widthIn(max = 640.dp).fillMaxWidth().imePadding().padding(horizontal = 12.dp).heightIn(max = 820.dp)'),
('onDismissRequest = onDismiss,\n        properties = DialogProperties','onDismissRequest = { if (!publishing) onDismiss() },\n        properties = DialogProperties'))
edit("app/build.gradle.kts",("versionCode = 5","versionCode = 6"),('versionName = "0.5.0-beta1"','versionName = "0.5.1-beta1"'))
print("v0.5.1 overlay applied; all anchors matched")


# Keep automatic paging bounded if the quality rules hide a complete page.
h="ui/screens/HomeScreen.kt"
edit(h,('    var loadingMore by remember { mutableStateOf(false) }','    var loadingMore by remember { mutableStateOf(false) }\n    var autoPage by remember { mutableStateOf(true) }'),
('        loading = true\n        error = ""','        loading = true\n        autoPage = true\n        error = ""'),
('            refreshing = true','            refreshing = true\n            autoPage = true'),
('                val merged = (items + result.items).distinctBy { it.id }\n                items = merged','                val merged = (items + result.items).distinctBy { it.id }\n                autoPage = merged.count { !quality.hides(it) } > items.count { !quality.hides(it) }\n                items = merged'),
('LaunchedEffect(visibleItems.size, hasMore, loadingMore, refreshing, loadMoreError, user?.userId)','LaunchedEffect(visibleItems.size, hasMore, loadingMore, refreshing, autoPage, loadMoreError, user?.userId)'),
('if (user == null || visibleItems.isEmpty() || !hasMore || loadingMore || refreshing || loadMoreError.isNotBlank())','if (user == null || visibleItems.isEmpty() || !hasMore || loadingMore || refreshing || !autoPage || loadMoreError.isNotBlank())'),
('                    if (loadingMore) {\n                        item(span = StaggeredGridItemSpan.FullLine) {','                    if (hasMore && !autoPage && !loadingMore && loadMoreError.isBlank()) {\n                        item(span = StaggeredGridItemSpan.FullLine) {\n                            TextButton(onClick = { loadMore() }, modifier = Modifier.fillMaxWidth()) { Text("加载更多商品") }\n                        }\n                    }\n                    if (loadingMore) {\n                        item(span = StaggeredGridItemSpan.FullLine) {'))
r="ui/screens/ProfileScreen.kt"
edit(r,('        repeat(60) {','        var consecutiveErrors = 0\n        repeat(60) {'),
('                qrError = "二维码状态暂时无法查询，正在有限重试…"\n                return@repeat','                val failure = result.exceptionOrNull()\n                if (failure is kotlinx.coroutines.CancellationException) throw failure\n                consecutiveErrors++\n                if (failure !is java.io.IOException || consecutiveErrors >= 3) {\n                    qrError = "二维码状态无法查询，请检查网络或刷新二维码。"\n                    return@LaunchedEffect\n                }\n                qrError = "网络暂时不可用，正在有限重试…"\n                return@repeat'),
('            qrError = ""\n            when (result.getOrThrow()) {','            consecutiveErrors = 0\n            qrError = ""\n            when (result.getOrThrow()) {'))
# Associate a signed MTop request with the exact session epoch and cookie snapshot.
a="data/network/GoofishApi.kt"
f=p/a
v=f.read_text()
old='mtopRequestOnce(api, data, version, referer, spmCnt, spmPre, logId)'
if v.count(old)!=2: raise RuntimeError("MTop call anchors")
v=v.replace(old,'mtopRequestOnce(api, data, version, referer, spmCnt, spmPre, logId, requestEpoch)')
f.write_text(v)
edit(a,('        logId: String\n    ): JSONObject {','        logId: String,\n        expectedEpoch: Long\n    ): JSONObject {'),
('                "application/x-www-form-urlencoded; charset=UTF-8",\n                referer\n            )','                "application/x-www-form-urlencoded; charset=UTF-8",\n                referer, expectedEpoch\n            )'),
('        referer: String = "https://passport.goofish.com/"\n    ): String = synchronized(requestLock) {\n        val requestEpoch = synchronized(cookieLock) { cookieEpoch }','        referer: String = "https://passport.goofish.com/",\n        expectedEpoch: Long? = null\n    ): String = synchronized(requestLock) {\n        val (requestEpoch, requestCookie) = synchronized(cookieLock) {\n            if (expectedEpoch != null && expectedEpoch != cookieEpoch) throw GoofishApiException("会话已切换，请重新操作。")\n            cookieEpoch to currentCookieHeader()\n        }'),
('            val cookieHeader = currentCookieHeader()\n            if (cookieHeader.isNotBlank()) setRequestProperty("Cookie", cookieHeader)','            if (requestCookie.isNotBlank()) setRequestProperty("Cookie", requestCookie)'),
('    fun clearCookies() = synchronized(cookieLock) { cookieEpoch++; cookies.clear() }','    fun clearCookies() = synchronized(cookieLock) { cookieEpoch++; cookies.clear() }\n\n    fun <T> withCookieSnapshot(block: (String) -> T): T = synchronized(cookieLock) { block(currentCookieHeader()) }'))
print("v0.5.1 bounded paging, QR retries and session epoch checks applied")
