package io.github.u0axuan.goofishlite.data.im
import io.github.u0axuan.goofishlite.data.model.ChatImages
import io.github.u0axuan.goofishlite.data.model.PublishImageInput

import android.util.Base64
import io.github.u0axuan.goofishlite.data.model.ChatConversation
import io.github.u0axuan.goofishlite.data.model.ChatMessage
import io.github.u0axuan.goofishlite.data.model.GoofishItem
import io.github.u0axuan.goofishlite.data.network.GoofishApi
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/** Direct, device-to-Goofish IMPaaS connection. No app-owned relay or cookie upload. */
class GoofishImService(private val api: GoofishApi) {
    private val client = OkHttpClient.Builder()
        .pingInterval(15, TimeUnit.SECONDS)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val connectMutex = Mutex()
    private val pending = ConcurrentHashMap<String, CompletableDeferred<JSONObject>>()
    private val _pushMessages = MutableSharedFlow<ChatMessage>(extraBufferCapacity = 64)
    val pushMessages: SharedFlow<ChatMessage> = _pushMessages.asSharedFlow()

    private val generation = java.util.concurrent.atomic.AtomicLong()
    @Volatile private var socket: WebSocket? = null
    @Volatile private var myId: String = ""
    private var heartbeatJob: Job? = null
    private var deviceId: String = ""

    val isConnected: Boolean get() = socket != null

    suspend fun ensureConnected() = connectMutex.withLock {
        if (socket != null) return@withLock
        val epoch = generation.incrementAndGet()
        myId = api.getMyUserIdFromProfile().ifBlank { api.myUserId() }
        if (myId.isBlank()) throw IllegalStateException("无法读取当前闲鱼用户 ID，请重新登录。")
        deviceId = "${UUID.randomUUID()}-${System.currentTimeMillis()}"
        val token = api.getImLoginToken(deviceId)
        val opened = CompletableDeferred<Unit>()
        val request = Request.Builder()
            .url(WS_URL)
            .header("Cookie", api.currentCookieHeader())
            .header("Origin", "https://www.goofish.com")
            .header("User-Agent", WS_USER_AGENT)
            .header("Accept-Language", "zh-CN,zh;q=0.9")
            .build()
        val ws = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (epoch != generation.get()) { webSocket.cancel(); return }
                socket = webSocket
                opened.complete(Unit)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (epoch == generation.get()) handleIncoming(text)
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                if (epoch == generation.get()) handleIncoming(bytes.utf8())
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (!opened.isCompleted) opened.completeExceptionally(t)
                if (epoch != generation.get()) return
                socket = null
                pending.values.forEach { it.completeExceptionally(t) }
                pending.clear()
                heartbeatJob?.cancel()
                heartbeatJob = null
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (epoch != generation.get()) return
                socket = null
                pending.values.forEach { it.completeExceptionally(IllegalStateException("闲鱼消息连接已关闭。")) }
                pending.clear()
                heartbeatJob?.cancel()
                heartbeatJob = null
            }
        })
        if (epoch != generation.get()) { ws.cancel(); throw IllegalStateException("账号已切换") }
        try {
            withTimeout(CONNECT_TIMEOUT_MS) { opened.await() }
            val registerHeaders = JSONObject()
                .put("cache-header", "app-key token ua wv")
                .put("app-key", IM_APP_KEY)
                .put("token", token)
                .put("ua", IM_USER_AGENT)
                .put("dt", "j")
                .put("wv", "im:3,au:3,sy:6")
                .put("sync", "0,0;0;0;")
                .put("did", deviceId)
            sendRequest("/reg", registerHeaders, null)

            val syncResponse = sendRequest(
                "/r/SyncStatus/getState",
                JSONObject(),
                JSONArray().put(JSONObject().put("topic", "sync"))
            )
            val syncBody = syncResponse.optJSONObject("body")
                ?: throw IllegalStateException("闲鱼消息服务同步初始化失败。")
            sendRequest(
                "/r/SyncStatus/ackDiff",
                JSONObject(),
                JSONArray().put(syncBody)
            )
            startHeartbeat()
        } catch (error: Throwable) {
            generation.compareAndSet(epoch, epoch + 1)
            ws.cancel()
            socket = null
            throw error
        }
    }

    suspend fun loadConversations(limit: Int = 30): List<ChatConversation> {
        ensureConnected()
        val response = sendRequest(
            "/r/Conversation/listNewestPagination",
            JSONObject(),
            JSONArray().put(MAX_SAFE_CURSOR).put(limit)
        )
        val body = response.optJSONObject("body") ?: JSONObject()
        val conversations = body.optJSONArray("userConvs") ?: JSONArray()
        return buildList {
            for (index in 0 until conversations.length()) {
                val raw = conversations.optJSONObject(index) ?: continue
                val wrapper = raw.optJSONObject("singleChatUserConversation") ?: continue
                val single = wrapper.optJSONObject("singleChatConversation") ?: continue
                val cidRaw = single.optString("cid")
                if (cidRaw.isBlank()) continue
                val pairFirst = single.optString("pairFirst")
                val pairSecond = single.optString("pairSecond")
                val extension = single.optJSONObject("extension") ?: JSONObject()
                val peerId = extension.optString("extUserId")
                    .ifBlank { extension.optString("itemSellerId") }
                    .ifBlank { inferPeerId(pairFirst, pairSecond) }
                val last = wrapper.optJSONObject("lastMessage")?.optJSONObject("message") ?: JSONObject()
                val lastExtension = last.optJSONObject("extension") ?: JSONObject()
                val custom = last.optJSONObject("content")?.optJSONObject("custom") ?: JSONObject()
                val name = lastExtension.optString("reminderTitle")
                    .ifBlank { extension.optString("extUserName") }
                    .ifBlank { "闲鱼用户" }
                add(
                    ChatConversation(
                        id = plainId(cidRaw),
                        peerId = plainId(peerId),
                        peerName = name,
                        peerAvatar = normalizeImage(extension.optString("extUserAvatar")),
                        lastMessage = lastExtension.optString("reminderContent").ifBlank { custom.optString("summary") },
                        updatedAt = last.optLong("createAt", wrapper.optLong("modifyTime")),
                        unreadCount = wrapper.optInt("redPoint"),
                        itemId = extension.optString("itemId"),
                        itemTitle = extension.optString("itemTitle"),
                        itemImage = normalizeImage(extension.optString("itemMainPic")),
                        pairFirst = pairFirst,
                        pairSecond = pairSecond,
                        conversationType = raw.optInt("type", 1)
                    )
                )
            }
        }
    }

    suspend fun loadHistory(conversation: ChatConversation, limit: Int = 30): List<ChatMessage> {
        ensureConnected()
        val response = sendRequest(
            "/r/MessageManager/listUserMessages",
            JSONObject(),
            JSONArray()
                .put(withDomain(conversation.id))
                .put(false)
                .put(MAX_SAFE_CURSOR)
                .put(limit)
                .put(false)
        )
        val body = response.optJSONObject("body") ?: JSONObject()
        val models = body.optJSONArray("userMessageModels") ?: JSONArray()
        return buildList {
            for (index in models.length() - 1 downTo 0) {
                val model = models.optJSONObject(index) ?: continue
                parseHistoryMessage(model, conversation.id)?.let(::add)
            }
        }
    }

    suspend fun createItemConversation(item: GoofishItem): ChatConversation {
        ensureConnected()
        val peer = item.sellerId.ifBlank { throw IllegalStateException("商品详情中没有卖家 ID，暂时无法发起聊天。") }
        if (peer == myId) throw IllegalStateException("这是你自己的商品，不能联系自己。")
        val pair = listOf(myId, peer).sortedBy { it.toLongOrNull() ?: Long.MAX_VALUE }
        val pairFirst = withDomain(pair[0])
        val pairSecond = withDomain(pair[1])
        val request = JSONObject()
            .put("pairFirst", pairFirst)
            .put("pairSecond", pairSecond)
            .put("bizType", "1")
            .put("extension", JSONObject().put("itemId", item.id).put("orderId", "").put("source", ""))
            .put("ctx", JSONObject().put("appVersion", "1.0").put("platform", "web"))
        val response = sendRequest(
            "/r/SingleChatConversation/create",
            JSONObject(),
            JSONArray().put(request)
        )
        val created = response.optJSONObject("body")?.optJSONObject("singleChatConversation")
            ?: throw IllegalStateException("闲鱼没有返回会话信息，请稍后重试。")
        return ChatConversation(
            id = plainId(created.optString("cid")),
            peerId = peer,
            peerName = item.sellerName.ifBlank { "闲鱼卖家" },
            itemId = item.id,
            itemTitle = item.title,
            itemImage = item.imageUrl,
            pairFirst = created.optString("pairFirst").ifBlank { pairFirst },
            pairSecond = created.optString("pairSecond").ifBlank { pairSecond },
            conversationType = 1
        )
    }

    suspend fun sendText(conversation: ChatConversation, text: String) {
        ensureConnected()
        val content = JSONObject()
            .put("contentType", 1)
            .put("text", JSONObject().put("text", text))
        sendContent(conversation, content)
    }

    suspend fun sendImage(conversation:ChatConversation, image:PublishImageInput):String {
        val account = api.myUserId()
        require(account.isNotBlank())
        ensureConnected()
        val uploaded = kotlinx.coroutines.withContext(Dispatchers.IO) { api.uploadPublishImage(image) }
        check(api.myUserId() == account)
        sendContent(conversation, ChatImages.encode(uploaded.url, uploaded.width, uploaded.height))
        return uploaded.url
    }

    private suspend fun sendContent(conversation:ChatConversation, content:JSONObject) {
        val encoded = Base64.encodeToString(content.toString().toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
        val message = JSONObject()
            .put("uuid", "-${System.currentTimeMillis()}${Random.nextInt(0, 10)}")
            .put("cid", withDomain(conversation.id))
            .put("conversationType", conversation.conversationType)
            .put("content", JSONObject()
                .put("contentType", 101)
                .put("custom", JSONObject().put("type", 1).put("data", encoded)))
            .put("redPointPolicy", 0)
            .put("extension", JSONObject().put("extJson", "{}"))
            .put("ctx", JSONObject().put("appVersion", "1.0").put("platform", "web"))
            .put("mtags", JSONObject())
            .put("msgReadStatusSetting", 1)
        val receivers = JSONArray().put(conversation.pairFirst).put(conversation.pairSecond)
        sendRequest(
            "/r/MessageSend/sendByReceiverScope",
            JSONObject(),
            JSONArray().put(message).put(JSONObject().put("actualReceivers", receivers))
        )
    }

    fun disconnect() {
        generation.incrementAndGet()
        heartbeatJob?.cancel()
        heartbeatJob = null
        socket?.close(1000, "user logout")
        socket = null
        pending.values.forEach { it.completeExceptionally(IllegalStateException("已退出闲鱼账号。")) }
        pending.clear()
    }

    private suspend fun sendRequest(lwp: String, headers: JSONObject, body: JSONArray?): JSONObject {
        val current = socket ?: throw IllegalStateException("闲鱼消息服务尚未连接。")
        val mid = newMid()
        val requestHeaders = JSONObject(headers.toString()).put("mid", mid)
        val request = JSONObject().put("lwp", lwp).put("headers", requestHeaders)
        if (body != null) request.put("body", body)
        val deferred = CompletableDeferred<JSONObject>()
        pending[mid] = deferred
        if (!current.send(request.toString())) {
            pending.remove(mid)
            throw IllegalStateException("闲鱼消息请求发送失败，请检查网络。")
        }
        return try {
            val response = withTimeout(REQUEST_TIMEOUT_MS) { deferred.await() }
            val code = response.optInt("code", 200)
            if (code != 200) {
                val reason = response.optJSONObject("body")?.optString("reason").orEmpty()
                throw IllegalStateException(reason.ifBlank { "闲鱼消息请求失败（$code）。" })
            }
            response
        } finally {
            pending.remove(mid)
        }
    }

    private fun handleIncoming(raw: String) {
        val message = runCatching { JSONObject(raw) }.getOrNull() ?: return
        val headers = message.optJSONObject("headers")
        val mid = headers?.optString("mid").orEmpty()
        if (mid.isNotBlank() && message.has("code")) {
            pending.remove(mid)?.complete(message)
        }
        if (headers != null && !message.has("code")) {
            val ackHeaders = JSONObject()
            listOf("mid", "sid", "app-key", "ua", "dt").forEach { key ->
                if (headers.has(key)) ackHeaders.put(key, headers.opt(key))
            }
            socket?.send(JSONObject().put("code", 200).put("headers", ackHeaders).toString())
        }
        if (message.optString("lwp") == "/s/sync") {
            decodePushMessages(message).forEach { _pushMessages.tryEmit(it) }
        }
    }

    private fun decodePushMessages(frame: JSONObject): List<ChatMessage> {
        val data = frame.optJSONObject("body")?.optJSONObject("syncPushPackage")?.optJSONArray("data")
            ?: return emptyList()
        val result = mutableListOf<ChatMessage>()
        for (index in 0 until data.length()) {
            val encoded = data.optJSONObject(index)?.optString("data").orEmpty()
            if (encoded.isBlank()) continue
            val bytes = runCatching {
                val normalized = encoded.replace('-', '+').replace('_', '/')
                Base64.decode(normalized, Base64.DEFAULT)
            }.getOrNull() ?: continue
            val root = runCatching {
                MessagePackReader(bytes).readValue()
            }.getOrNull() as? Map<*, *> ?: continue
            val message = root[1L] as? Map<*, *> ?: continue
            val extension = message[10L] as? Map<*, *> ?: continue
            val senderId = extension["senderUserId"]?.toString().orEmpty()
            val cid = plainId(message[2L]?.toString().orEmpty())
            if (senderId.isBlank() || cid.isBlank()) continue
            val content = message[6L] as? Map<*, *>
            val custom = content?.get(3L) as? Map<*, *>
            val payloadText = custom?.get(5L)?.toString().orEmpty()
            val payload = decodeCustomPayload(payloadText)
            val pictures = ChatImages.read(payload)
            val text = if (pictures.isNotEmpty()) "[图片]" else payload?.optJSONObject("text")?.optString("text")
                ?: extension["reminderContent"]?.toString().orEmpty()
            if (text.isBlank()) continue
            result += ChatMessage(
                id = message[3L]?.toString().orEmpty().ifBlank { UUID.randomUUID().toString() },
                conversationId = cid,
                senderId = senderId,
                text = text,
                timestamp = message[5L]?.toString()?.toLongOrNull() ?: System.currentTimeMillis(),
                pictures = pictures, isMine = senderId == myId
            )
        }
        return result
    }

    private fun parseHistoryMessage(model: JSONObject, conversationId: String): ChatMessage? {
        val message = model.optJSONObject("message") ?: return null
        val extension = message.optJSONObject("extension") ?: JSONObject()
        val senderId = extension.optString("senderUserId")
            .ifBlank { message.optJSONObject("sender")?.optString("uid").orEmpty() }
        val custom = message.optJSONObject("content")?.optJSONObject("custom") ?: JSONObject()
        val rawData = custom.optString("data")
        val payload = decodeCustomPayload(rawData)
        val pictures = ChatImages.read(payload)
        val text = if (pictures.isNotEmpty()) "[图片]" else payload?.optJSONObject("text")?.optString("text").orEmpty()
            .ifBlank { custom.optString("summary") }
            .ifBlank { extension.optString("reminderContent") }
        if (text.isBlank()) return null
        return ChatMessage(
            id = message.optString("messageId").ifBlank { message.optString("uuid") },
            conversationId = plainId(message.optString("cid")).ifBlank { conversationId },
            senderId = senderId,
            text = text,
            timestamp = message.optLong("createAt"),
            pictures = pictures, isMine = senderId == myId
        )
    }

    private fun decodeCustomPayload(value: String): JSONObject? {
        if (value.isBlank()) return null
        val direct = runCatching { JSONObject(value) }.getOrNull()
        if (direct != null) return direct
        val decoded = runCatching { Base64.decode(value, Base64.DEFAULT).toString(StandardCharsets.UTF_8) }.getOrNull()
            ?: return null
        return runCatching { JSONObject(decoded) }.getOrNull()
    }


    private fun inferPeerId(pairFirst: String, pairSecond: String): String {
        val first = plainId(pairFirst)
        val second = plainId(pairSecond)
        return when {
            first == myId -> second
            second == myId -> first
            else -> ""
        }
    }

    private fun startHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (socket != null) {
                delay(HEARTBEAT_INTERVAL_MS)
                socket?.send(JSONObject().put("lwp", "/!").put("headers", JSONObject().put("mid", newMid())).toString())
            }
        }
    }

    private fun newMid(): String = "${System.currentTimeMillis()} ${Random.nextInt(100, 1000)}"
    private fun withDomain(id: String): String = if (id.endsWith("@goofish")) id else "$id@goofish"
    private fun plainId(id: String): String = id.removeSuffix("@goofish")
    private fun normalizeImage(value: String): String = when {
        value.isBlank() -> ""
        value.startsWith("//") -> "https:$value"
        value.startsWith("http://") -> "https://${value.removePrefix("http://")}" 
        else -> value
    }

    companion object {
        private const val WS_URL = "wss://wss-goofish.dingtalk.com/"
        private const val IM_APP_KEY = "444e9908a51d1cb236a27862abc769c9"
        private const val IM_USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.0.0 Safari/537.36 DingTalk(2.1.5) OS(Windows/10) Browser(Chrome/133.0.0.0) DingWeb/2.1.5 IMPaaS DingWeb/2.1.5"
        private const val WS_USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.0.0 Safari/537.36"
        private const val MAX_SAFE_CURSOR = 9_007_199_254_740_991L
        private const val CONNECT_TIMEOUT_MS = 20_000L
        private const val REQUEST_TIMEOUT_MS = 20_000L
        private const val HEARTBEAT_INTERVAL_MS = 15_000L
    }
}


/** Small bounded MessagePack decoder for the integer-keyed IM push envelope. */
private class MessagePackReader(private val bytes: ByteArray) {
    private var offset = 0

    fun readValue(depth: Int = 0): Any? {
        require(depth <= 64) { "MessagePack nesting limit exceeded" }
        val code = readUByte()
        return when {
            code <= 0x7f -> code.toLong()
            code >= 0xe0 -> (code - 256).toLong()
            code in 0x80..0x8f -> readMap(code and 0x0f, depth + 1)
            code in 0x90..0x9f -> readArray(code and 0x0f, depth + 1)
            code in 0xa0..0xbf -> readString(code and 0x1f)
            else -> when (code) {
                0xc0 -> null
                0xc2 -> false
                0xc3 -> true
                0xc4 -> readBytes(readUByte())
                0xc5 -> readBytes(readUInt16())
                0xc6 -> readBytes(readLength32())
                0xca -> Float.fromBits(readUInt32().toInt()).toDouble()
                0xcb -> Double.fromBits(readInt64())
                0xcc -> readUByte().toLong()
                0xcd -> readUInt16().toLong()
                0xce -> readUInt32()
                0xcf -> readInt64()
                0xd0 -> readUByte().toByte().toLong()
                0xd1 -> readUInt16().toShort().toLong()
                0xd2 -> readUInt32().toInt().toLong()
                0xd3 -> readInt64()
                0xd4 -> readExtension(1)
                0xd5 -> readExtension(2)
                0xd6 -> readExtension(4)
                0xd7 -> readExtension(8)
                0xd8 -> readExtension(16)
                0xd9 -> readString(readUByte())
                0xda -> readString(readUInt16())
                0xdb -> readString(readLength32())
                0xdc -> readArray(readUInt16(), depth + 1)
                0xdd -> readArray(readLength32(), depth + 1)
                0xde -> readMap(readUInt16(), depth + 1)
                0xdf -> readMap(readLength32(), depth + 1)
                0xc7 -> readExtension(readUByte())
                0xc8 -> readExtension(readUInt16())
                0xc9 -> readExtension(readLength32())
                else -> throw IllegalArgumentException("Unsupported MessagePack code: 0x${code.toString(16)}")
            }
        }
    }

    private fun readArray(size: Int, depth: Int): List<Any?> {
        require(size in 0..10_000) { "MessagePack array is too large" }
        return List(size) { readValue(depth) }
    }

    private fun readMap(size: Int, depth: Int): Map<Any?, Any?> {
        require(size in 0..10_000) { "MessagePack map is too large" }
        val result = LinkedHashMap<Any?, Any?>(size)
        repeat(size) { result[readValue(depth)] = readValue(depth) }
        return result
    }

    private fun readString(size: Int): String = String(readBytes(size), Charsets.UTF_8)

    private fun readExtension(size: Int): Map<String, Any?> {
        val type = readUByte().toByte().toInt()
        return mapOf("extensionType" to type, "extensionData" to readBytes(size))
    }

    private fun readLength32(): Int {
        val size = readUInt32()
        require(size in 0L..1_048_576L) { "MessagePack payload field is too large" }
        return size.toInt()
    }

    private fun readBytes(size: Int): ByteArray {
        require(size >= 0 && offset + size <= bytes.size) { "Unexpected end of MessagePack payload" }
        return bytes.copyOfRange(offset, offset + size).also { offset += size }
    }

    private fun readUByte(): Int {
        require(offset < bytes.size) { "Unexpected end of MessagePack payload" }
        return bytes[offset++].toInt() and 0xff
    }

    private fun readUInt16(): Int = (readUByte() shl 8) or readUByte()

    private fun readUInt32(): Long =
        (readUByte().toLong() shl 24) or
            (readUByte().toLong() shl 16) or
            (readUByte().toLong() shl 8) or
            readUByte().toLong()

    private fun readInt64(): Long =
        (readUByte().toLong() shl 56) or
            (readUByte().toLong() shl 48) or
            (readUByte().toLong() shl 40) or
            (readUByte().toLong() shl 32) or
            (readUByte().toLong() shl 24) or
            (readUByte().toLong() shl 16) or
            (readUByte().toLong() shl 8) or
            readUByte().toLong()
}
