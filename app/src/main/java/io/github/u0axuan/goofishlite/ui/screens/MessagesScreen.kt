package io.github.u0axuan.goofishlite.ui.screens
import io.github.u0axuan.goofishlite.ui.localized
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.mutableStateMapOf
import io.github.u0axuan.goofishlite.data.model.mergeChat
import io.github.u0axuan.goofishlite.data.model.stableKey
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.rememberLazyListState

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.u0axuan.goofishlite.data.model.ChatConversation
import io.github.u0axuan.goofishlite.data.model.ChatMessage
import io.github.u0axuan.goofishlite.data.model.GoofishItem
import io.github.u0axuan.goofishlite.data.model.UserProfile
import io.github.u0axuan.goofishlite.data.repository.GoofishRepository
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessagesScreen(
    repository: GoofishRepository,
    user: UserProfile?,
    pendingItem: GoofishItem?,
    onPendingHandled: () -> Unit,
    onUnreadCountChanged: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val account = user?.userId.orEmpty()
    var pinned by remember(account) { mutableStateOf(repository.local.chatFlags(account,"pin")) }
    var muted by remember(account) { mutableStateOf(repository.local.chatFlags(account,"mute")) }
    val drafts = remember(user?.userId) { mutableStateMapOf<String,String>() }
    var conversations by remember { mutableStateOf(emptyList<ChatConversation>()) }
    var selected by remember { mutableStateOf<ChatConversation?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var refresh by remember { mutableStateOf(false) }
    LaunchedEffect(user?.userId) {
        if (user != null) repository.im.pushMessages.collect {
            delay(500)
            if (!loading) refresh = !refresh
        }
    }
    LaunchedEffect(user?.userId, refresh) {
        if (user == null) return@LaunchedEffect
        var failures = 0
        while (failures < 4) {
            delay(5000L shl failures)
            if (loading || repository.im.isConnected) continue
            failures++
            runCatching { repository.im.ensureConnected() }.onSuccess {
                refresh = !refresh
                return@LaunchedEffect
            }
        }
        error = localized("消息连接已中断，请点击刷新重试。","Disconnected. Refresh to retry.")
    }
    LaunchedEffect(conversations,muted) {
        onUnreadCountChanged(conversations.filterNot { it.id in muted }.sumOf { it.unreadCount })
    }

    LaunchedEffect(user?.userId, refresh) {
        if (user == null) {
            conversations = emptyList()
            onUnreadCountChanged(0)
            return@LaunchedEffect
        }
        loading = true
        error = ""
        runCatching {
            repository.im.ensureConnected()
            repository.im.loadConversations()
        }.onSuccess { conversations = it }
            .onFailure { error = it.message ?: localized("无法读取闲鱼会话。","Cannot load conversations.") }
        loading = false
    }

    LaunchedEffect(pendingItem?.id, user?.userId) {
        val item = pendingItem ?: return@LaunchedEffect
        if (user == null) {
            error = localized("请先登录闲鱼账号，再联系卖家。","Sign in to contact the seller.")
            onPendingHandled()
            return@LaunchedEffect
        }
        loading = true
        error = ""
        runCatching {
            repository.im.ensureConnected()
            repository.im.createItemConversation(item)
        }.onSuccess { conversation ->
            selected = conversation
            refresh = !refresh
        }.onFailure { error = it.message ?: localized("暂时无法建立会话。","Cannot start chat.") }
        loading = false
        onPendingHandled()
    }

    Column(modifier = modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
        if (user != null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(localized("消息通过闲鱼直接收发","Direct Goofish chat"), modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                TextButton(onClick = { refresh = !refresh }, enabled = !loading) { Text(localized("刷新","Refresh")) }
            }
        }
        if (user == null) {
            EmptyState(modifier = Modifier.fillMaxSize(), message = localized("登录闲鱼账号后即可查看会话、读取聊天记录和发送文本消息。","Sign in to read and send messages."))
        } else {
            if (loading && conversations.isEmpty()) {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Text(localized("正在连接闲鱼消息服务…","Connecting…"), style = MaterialTheme.typography.bodySmall)
                }
            } else if (conversations.isEmpty() && error.isBlank()) {
                EmptyState(modifier = Modifier.fillMaxSize(), message = localized("暂时没有会话。你也可以从商品详情点击“联系卖家”发起聊天。","No conversations. Contact a seller from a listing."))
            } else {
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                PullToRefreshBox(
                    isRefreshing = loading,
                    onRefresh = { refresh = !refresh },
                    modifier = Modifier.fillMaxSize()
                ) {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(conversations.sortedByDescending { it.id in pinned }, key = { it.id }) { conversation ->
                            Card(
                                onClick = { selected = conversation },
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                            ) {
                                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(conversation.peerName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (conversation.unreadCount > 0 && conversation.id !in muted) Text(localized("${conversation.unreadCount} 条未读","${conversation.unreadCount} unread"), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                                    }
                                    Text(conversation.lastMessage.ifBlank { conversation.itemTitle.ifBlank { localized("开始聊天","Start chat") } }, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Row {
                                        val id = conversation.id
                                        TextButton(onClick = {
                                            pinned = if (id in pinned) pinned-id else pinned+id
                                            repository.local.setChatFlags(account,"pin",pinned)
                                        }) { Text(if(id in pinned) localized("取消置顶","Unpin") else localized("置顶","Pin")) }
                                        TextButton(onClick = {
                                            muted = if (id in muted) muted-id else muted+id
                                            repository.local.setChatFlags(account,"mute",muted)
                                        }) { Text(if(id in muted) localized("恢复角标","Show badge") else localized("隐藏角标","Hide badge")) }
                                    }
                                    if (conversation.itemTitle.isNotBlank()) Text(localized("关联商品：${conversation.itemTitle}","Listing: ${conversation.itemTitle}"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selected?.let { conversation ->
        ChatDetailSheet(
            repository = repository,
            conversation = conversation,
            drafts = drafts,
            currentUserId = user?.userId.orEmpty(),
            onDismiss = { selected = null },
            onMessageSent = { refresh = !refresh }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatDetailSheet(
    repository: GoofishRepository,
    conversation: ChatConversation,
    drafts: MutableMap<String,String>,
    currentUserId: String,
    onDismiss: () -> Unit,
    onMessageSent: () -> Unit
) {
    var messages by remember(conversation.id) { mutableStateOf(emptyList<ChatMessage>()) }
    val chatList = rememberLazyListState()

    var text by remember(conversation.id) { mutableStateOf(drafts[conversation.id].orEmpty()) }
    var find by remember(conversation.id) { mutableStateOf("") }
    var finding by remember { mutableStateOf(false) }
    val matched = remember(messages, find) { messages.filter { it.text.contains(find.trim(),true) } }
    LaunchedEffect(matched.size,find) { if (matched.isNotEmpty()) chatList.scrollToItem(if (find.isBlank()) matched.lastIndex else 0) }
    androidx.compose.runtime.SideEffect { drafts[conversation.id] = text }
    var loading by remember(conversation.id) { mutableStateOf(true) }
    var failed by remember(conversation.id) { mutableStateOf(false) }
    var sending by remember(conversation.id) { mutableStateOf(false) }
    var error by remember(conversation.id) { mutableStateOf("") }
    var refresh by remember(conversation.id) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(conversation.id) {
        var connected = repository.im.isConnected
        while (true) {
            delay(3000)
            val now = repository.im.isConnected
            if (now && !connected && !loading) refresh = !refresh
            connected = now
        }
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    var pendingPhoto by remember(conversation.id) { mutableStateOf<android.net.Uri?>(null) }
    val picker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()
    ) { pendingPhoto = it }
    pendingPhoto?.let { photo ->
        androidx.compose.material3.AlertDialog(onDismissRequest = { pendingPhoto=null },
            title = { Text(localized("发送给 ","Send to ") + conversation.peerName) },
            text = { coil.compose.AsyncImage(photo,localized("图片预览","Photo preview"),Modifier.fillMaxWidth().heightIn(max=300.dp)) },
            confirmButton = { TextButton(enabled = !sending,onClick = {
                pendingPhoto=null
                sending=true
                error=""
                scope.launch {
                    try {
                        repository.im.sendImage(conversation, readPublishImages(context,listOf(photo)).single())
                        refresh = !refresh
                        onMessageSent()
                    } catch (e:kotlinx.coroutines.CancellationException) { throw e }
                    catch (_:Exception) { error=localized("图片发送未确认，请先刷新聊天记录。","Image delivery unconfirmed. Refresh before retrying.") }
                    finally { sending=false }
                }
            }) { Text(localized("确认发送","Send")) } },
            dismissButton = { TextButton(onClick={pendingPhoto=null}) { Text(localized("取消","Cancel")) } })
    }

    LaunchedEffect(conversation.id, refresh) {
        loading = true
        runCatching { repository.im.loadHistory(conversation) }
            .onSuccess { messages = mergeChat(messages, it); error = "" }
            .onFailure { error = it.message ?: localized("聊天记录读取失败。","Cannot load chat history.") }
        loading = false
    }

    LaunchedEffect(conversation.id) {
        repository.im.pushMessages.collect { message ->
            if (message.conversationId == conversation.id) {
                messages = mergeChat(messages, listOf(message))
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(max = 720.dp).imePadding().padding(horizontal = 16.dp).padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(conversation.peerName, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (conversation.itemTitle.isNotBlank()) Text(localized("商品：${conversation.itemTitle}","Item: ${conversation.itemTitle}"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                TextButton(onClick = { finding = !finding; find = "" }) { Text(localized("查找","Find")) }
                TextButton(onClick = { refresh = !refresh }, enabled = !loading) { Text(localized("刷新","Refresh")) }
            }
            if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            if (finding) OutlinedTextField(find,{find=it},label={ Text(localized("已加载记录 · ","Loaded · ")+matched.size+localized(" 条匹配"," matches")) }, singleLine=true)
            if (loading && messages.isEmpty()) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Text(localized("正在读取聊天记录…","Loading messages…"), style = MaterialTheme.typography.bodySmall)
                }
            } else if (messages.isEmpty()) {
                EmptyState(modifier = Modifier.weight(1f), message = localized("还没有读取到文字消息。可以发送第一条消息。","No messages yet. Start a conversation."))
            } else {
                LazyColumn(state = chatList, modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(matched, key = { it.stableKey() }) { message ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (message.isMine || message.senderId == currentUserId) Arrangement.End else Arrangement.Start
                        ) {
                            SurfaceMessageBubble(message)
                        }
                    }
                }
            }
            if (text.isEmpty() && !finding) Row(Modifier.horizontalScroll(rememberScrollState())) {
                TextButton(enabled = !sending, onClick = {
                    picker.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) { Text(localized("发图片","Photo")) }
                listOf(localized("你好，还在吗？","Is this available?"),localized("有维修记录吗？","Any repairs?"),localized("能发细节图吗？","Could you send close-ups?"),localized("可以自提吗？","Is pickup available?")).forEach { reply ->
                    TextButton(onClick = { text = reply; failed = false }) { Text(reply) }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(shape = MaterialTheme.shapes.medium,
                    value = text,
                    onValueChange = { text = it.take(1000); failed = false },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text(localized("发送消息…","Message…")) },
                    maxLines = 3,
                    enabled = !sending
                )
                Button(shape = MaterialTheme.shapes.medium,
                    onClick = {
                        val outgoing = text.trim()
                        if (outgoing.isNotBlank() && !sending) {
                            scope.launch {
                                sending = true
                                error = ""
                                runCatching { repository.im.sendText(conversation, outgoing) }
                                    .onSuccess {
                                        messages = mergeChat(messages, listOf(ChatMessage(
                                            id = "local-${System.currentTimeMillis()}",
                                            conversationId = conversation.id,
                                            senderId = currentUserId,
                                            text = outgoing,
                                            timestamp = System.currentTimeMillis(),
                                            isMine = true
                                        )))
                                        failed = false
                                        text = ""
                                        onMessageSent()
                                    }
                                    .onFailure { failed = true; error = localized("发送未确认，请先刷新核实，避免重复发送。","Delivery unconfirmed. Refresh before retrying.") }
                                sending = false
                            }
                        }
                    },
                    enabled = text.isNotBlank() && !sending
                ) {
                    if (sending) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp) else Text(if (failed) localized("重试","Retry") else localized("发送","Send"))
                }
            }
        }
    }
}

@Composable
private fun SurfaceMessageBubble(message: ChatMessage) {
    Surface(
        color = if (message.isMine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.widthIn(max = 280.dp)
    ) {
        if (message.pictures.isNotEmpty()) ItemGallery(message.pictures,localized("聊天图片","Chat photo"),Modifier.widthIn(max=248.dp))
        else Text(message.text, modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp), style = MaterialTheme.typography.bodyMedium)
    }
}
