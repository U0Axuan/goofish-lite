package io.github.u0axuan.goofishlite.data.network
import io.github.u0axuan.goofishlite.data.model.SkuParser
import io.github.u0axuan.goofishlite.data.model.SkuStatus
import io.github.u0axuan.goofishlite.data.protocol.SessionFailure
import io.github.u0axuan.goofishlite.data.protocol.classifySessionFailure

import io.github.u0axuan.goofishlite.data.model.FavoritePage
import io.github.u0axuan.goofishlite.data.model.HomeFeedPage
import io.github.u0axuan.goofishlite.data.model.EditItemDraft
import io.github.u0axuan.goofishlite.data.model.GoofishItem
import io.github.u0axuan.goofishlite.data.model.MyItemsPage
import io.github.u0axuan.goofishlite.data.model.PublishAddress
import io.github.u0axuan.goofishlite.data.model.PublishImageInput
import io.github.u0axuan.goofishlite.data.model.PublishLocation
import io.github.u0axuan.goofishlite.data.model.PublishResult
import io.github.u0axuan.goofishlite.data.model.ItemDetail
import io.github.u0axuan.goofishlite.data.model.QrLoginSession
import io.github.u0axuan.goofishlite.data.model.QrLoginStatus
import io.github.u0axuan.goofishlite.data.model.SearchPage
import io.github.u0axuan.goofishlite.data.model.UserProfile
import io.github.u0axuan.goofishlite.data.protocol.CookieParser
import io.github.u0axuan.goofishlite.data.protocol.MtopSigner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID
import java.util.Locale
import java.math.BigDecimal
import java.math.RoundingMode
import java.nio.charset.StandardCharsets

class GoofishApi(private val onCookieChanged: (String) -> Unit = {}) {
    private val requestLock = Any()
    private var cookieEpoch = 0L
    private val cookieLock = Any()
    private val cookies = linkedMapOf<String, String>()

    fun currentCookieHeader(): String = synchronized(cookieLock) {
        cookies.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    fun updateCookieHeader(cookieHeader: String) {
        synchronized(cookieLock) {
            cookieHeader.split(';').forEach { part ->
                val separator = part.indexOf('=')
                if (separator > 0) {
                    val name = part.substring(0, separator).trim()
                    val value = part.substring(separator + 1).trim()
                    if (name.isNotEmpty() && value.isNotEmpty()) cookies[name] = value
                }
            }
        }
    }

    fun clearCookies() = synchronized(cookieLock) { cookieEpoch++; cookies.clear() }

    fun <T> withCookieSnapshot(block: (String) -> T): T = synchronized(cookieLock) { block(currentCookieHeader()) }

    suspend fun createQrLogin(): QrLoginSession = withContext(Dispatchers.IO) {
        val params = linkedMapOf(
            "appName" to "xianyu",
            "fromSite" to "77",
            "appEntrance" to "web",
            "mainPage" to "false",
            "isMobile" to "false",
            "lang" to "zh_CN",
            "umidTag" to "SERVER",
            "bx_et" to "not_loaded"
        )
        val url = "https://passport.goofish.com/newlogin/qrcode/generate.do?${encodeParams(params)}"
        val root = parseJson(requestText(url, "GET"))
        val envelope = root.optJSONObject("content")
        if (envelope?.has("success") == true && !envelope.optBoolean("success")) {
            throw GoofishApiException("闲鱼暂时无法生成登录二维码，请稍后重试。")
        }
        val data = envelope?.optJSONObject("data") ?: root.optJSONObject("data") ?: root
        val timestamp = data.optString("t")
        val checkKey = data.optString("ck")
        val codeContent = data.optString("codeContent")
        if (timestamp.isBlank() || checkKey.isBlank() || codeContent.isBlank()) {
            throw GoofishApiException("登录二维码数据不完整，闲鱼登录接口可能已发生变化。")
        }
        QrLoginSession(timestamp, checkKey, codeContent)
    }

    suspend fun pollQrLogin(session: QrLoginSession): QrLoginStatus = withContext(Dispatchers.IO) {
        val params = linkedMapOf(
            "t" to session.timestamp,
            "ck" to session.checkKey,
            "appName" to "xianyu",
            "fromSite" to "77",
            "appEntrance" to "web",
            "mainPage" to "false",
            "isMobile" to "false",
            "lang" to "zh_CN",
            "umidTag" to "SERVER",
            "isIframe" to "true",
            "defaultView" to "password",
            "bx_et" to "not_loaded"
        )
        val body = encodeParams(params)
        val root = parseJson(
            requestText(
                "https://passport.goofish.com/newlogin/qrcode/query.do",
                "POST",
                body,
                "application/x-www-form-urlencoded; charset=UTF-8",
                "https://passport.goofish.com/"
            )
        )
        val envelope = root.optJSONObject("content")
        if (envelope?.has("success") == true && !envelope.optBoolean("success")) {
            throw GoofishApiException("闲鱼登录状态查询失败，请刷新二维码后重试。")
        }
        val data = envelope?.optJSONObject("data") ?: root.optJSONObject("data") ?: root
        when (data.optString("qrCodeStatus").uppercase()) {
            "NEW" -> QrLoginStatus.NEW
            "SCANED", "SCANNED" -> QrLoginStatus.SCANNED
            "CONFIRMED" -> QrLoginStatus.CONFIRMED
            "CANCELED", "CANCELLED" -> QrLoginStatus.CANCELED
            "EXPIRED" -> QrLoginStatus.EXPIRED
            else -> QrLoginStatus.ERROR
        }
    }

    suspend fun getCurrentUser(): UserProfile = withContext(Dispatchers.IO) {
        val response = mtopRequest("mtop.idle.web.user.page.nav", JSONObject())
        val data = response.optJSONObject("data") ?: JSONObject()
        val nickname = findString(data, setOf("userNick", "userNickName", "nickname", "nickName", "nick", "userName"))
            .ifBlank { "已登录闲鱼账号" }
        val userId = findString(data, setOf("userId", "uid", "user_id")).ifBlank { myUserId() }
        val avatar = normalizeImage(findString(data, setOf("avatarUrl", "portraitUrl", "userAvatarUrl", "avatar")))
        UserProfile(userId, nickname, avatar)
    }

    fun myUserId(): String = CookieParser.parse(currentCookieHeader())["unb"].orEmpty()

    suspend fun getImLoginToken(deviceId: String): String = withContext(Dispatchers.IO) {
        val data = JSONObject()
            .put("appKey", IM_APP_KEY)
            .put("deviceId", deviceId)
        val response = mtopRequest("mtop.taobao.idlemessage.pc.login.token", data)
        response.optJSONObject("data")?.optString("accessToken").orEmpty().ifBlank {
            throw GoofishApiException("闲鱼消息服务暂时无法获取登录令牌，请稍后重试。")
        }
    }

    suspend fun getMyUserIdFromProfile(): String = withContext(Dispatchers.IO) {
        val response = mtopRequest("mtop.idle.web.user.page.head", JSONObject().put("self", true))
        response.optJSONObject("data")?.optJSONObject("baseInfo")?.optString("kcUserId")
            .orEmpty().ifBlank { myUserId() }
    }

    suspend fun getHomeFeed(
        pageNumber: Int = 1,
        pageSize: Int = 20,
        lastItemId: String = ""
    ): HomeFeedPage = withContext(Dispatchers.IO) {
        if (currentCookieHeader().isBlank()) {
            throw GoofishApiException("首页个性化推荐需要先登录闲鱼账号。")
        }
        val data = JSONObject()
            .put("itemId", lastItemId)
            .put("pageSize", pageSize)
            .put("pageNumber", pageNumber)
            .put("machId", "")
        val response = mtopRequest(
            "mtop.taobao.idlehome.home.webpc.feed",
            data,
            version = "1.0",
            referer = "https://www.goofish.com/",
            spmCnt = "a21ybx.home.0.0",
            spmPre = "a21ybx.home.0.0"
        )
        val payload = response.optJSONObject("data") ?: JSONObject()
        val cards = payload.optJSONArray("cardList") ?: JSONArray()
        val items = buildList {
            for (index in 0 until cards.length()) {
                val card = cards.optJSONObject(index) ?: continue
                val cardData = card.optJSONObject("cardData") ?: continue
                val id = cardData.optString("itemId")
                    .ifBlank { cardData.optString("id") }
                    .ifBlank { cardData.optJSONObject("detailParams")?.optString("itemId").orEmpty() }
                if (id.isBlank()) continue

                val title = cardData.optJSONObject("titleSummary")?.optString("text")
                    .orEmpty().ifBlank { cardData.optString("title") }
                val priceInfo = cardData.optJSONObject("priceInfo") ?: JSONObject()
                val price = buildString {
                    append(priceInfo.optString("preText"))
                    append(priceInfo.optString("price"))
                    append(priceInfo.optString("sufText"))
                }.ifBlank { priceInfo.optString("oriPrice") }
                val imageInfo = cardData.optJSONObject("mainPicInfo") ?: JSONObject()
                val images = cardData.optJSONArray("images") ?: JSONArray()
                val image = imageInfo.optString("url").ifBlank {
                    images.optJSONObject(0)?.optString("url").orEmpty()
                }
                val user = cardData.optJSONObject("user") ?: JSONObject()
                val detailParams = cardData.optJSONObject("detailParams") ?: JSONObject()
                val sellerId = findString(detailParams, setOf("sellerId", "userId", "uid"))
                    .ifBlank { user.optString("userId") }
                val wantCount = findString(cardData, setOf("wantCount", "wantCnt", "wantUv"))
                add(
                    GoofishItem(
                        id = id,
                        title = title.ifBlank { "闲置好物" },
                        price = price.ifBlank { "价格暂无" },
                        imageUrl = normalizeImage(image),
                        sellerName = user.optString("userNick"),
                        sellerId = sellerId,
                        sellerAvatar = normalizeImage(user.optString("avatar")),
                        location = cardData.optString("city"),
                        wantCount = wantCount,
                        itemUrl = normalizeItemUrl(cardData.optString("redirectUrl"), id),
                        originalPrice = priceInfo.optString("oriPrice"),
                        multiSkuHint = SkuParser.listHint(cardData, price)
                    )
                )
            }
        }.distinctBy { it.id }
        val hasMore = payload.optBoolean("nextPage", items.size >= pageSize) && items.isNotEmpty()
        HomeFeedPage(items, hasMore)
    }

    suspend fun search(
        keyword: String,
        page: Int = 1,
        sortField: String = "",
        sortValue: String = "",
        minPrice: String = "",
        maxPrice: String = "",
        publishDays: String = "",
        quickFilters: Set<String> = emptySet()
    ): SearchPage = withContext(Dispatchers.IO) {
            val filters = buildList {
                if (minPrice.isNotBlank() || maxPrice.isNotBlank()) {
                    add("priceRange:${minPrice.ifBlank { "0" }},$maxPrice")
                }
                if (publishDays.isNotBlank()) add("publishDays:$publishDays")
                if (quickFilters.isNotEmpty()) add("quickFilter:${quickFilters.joinToString(",")}")
            }
            val searchFilter = if (filters.isEmpty()) "" else filters.joinToString(separator = ";", postfix = ";")
            val data = JSONObject()
                .put("pageNumber", page)
                .put("keyword", keyword)
                .put("fromFilter", sortField.isNotBlank() || searchFilter.isNotBlank())
                .put("rowsPerPage", 30)
                .put("searchReqFromPage", "pcSearch")
                .put("propValueStr", JSONObject().put("searchFilter", searchFilter))
                .put("extraFilterValue", "{}")
                .put("userPositionJson", "{}")
                .put("sortValue", sortValue)
                .put("sortField", sortField)
                .put("customDistance", "")
                .put("gps", "")
                .put("customGps", "")
            val response = mtopRequest("mtop.taobao.idlemtopsearch.pc.search", data)
            val payload = response.optJSONObject("data") ?: JSONObject()
            val resultList = payload.optJSONArray("resultList") ?: JSONArray()
            val items = buildList {
                for (index in 0 until resultList.length()) {
                    val result = resultList.optJSONObject(index) ?: continue
                    val main = result.optJSONObject("data")
                        ?.optJSONObject("item")
                        ?.optJSONObject("main") ?: continue
                    val ex = main.optJSONObject("exContent") ?: continue
                    val id = ex.optString("itemId")
                    if (id.isBlank()) continue
                    val priceArray = ex.optJSONArray("price") ?: JSONArray()
                    val price = buildString {
                        for (p in 0 until priceArray.length()) {
                            append(priceArray.optJSONObject(p)?.optString("text").orEmpty())
                        }
                    }.ifBlank { ex.optString("soldPrice", "价格暂无") }
                    add(
                        GoofishItem(
                            id = id,
                            title = ex.optString("title", "闲置商品"),
                            price = price,
                            imageUrl = normalizeImage(ex.optString("picUrl")),
                            sellerName = ex.optString("userNickName"),
                            sellerId = ex.optString("userId").ifBlank { ex.optString("sellerId") },
                            location = ex.optString("area"),
                            wantCount = ex.optString("want"),
                            itemUrl = normalizeItemUrl(main.optString("targetUrl"), id),
                            originalPrice = ex.optString("originalPrice"),
                            multiSkuHint = SkuParser.listHint(ex, price)
                        )
                    )
                }
            }
            val info = payload.optJSONObject("resultInfo")
            val control = info?.optJSONObject("searchResControlFields")
            val hasMore = info?.optBoolean("hasNextPage", false) == true || control?.optBoolean("nextPage", false) == true
            SearchPage(items, hasMore)
        }

    suspend fun getItemDetail(item: GoofishItem): ItemDetail = withContext(Dispatchers.IO) {
        val response = mtopRequest(
            "mtop.taobao.idle.pc.detail",
            JSONObject().put("itemId", item.id)
        )
        val data = response.optJSONObject("data") ?: JSONObject()
        val itemData = data.optJSONObject("itemDO") ?: JSONObject()
        val seller = data.optJSONObject("sellerDO") ?: JSONObject()
        val images = itemData.optJSONArray("imageInfos") ?: JSONArray()
        val imageUrls = buildList {
            for (index in 0 until images.length()) {
                val url = images.optJSONObject(index)?.optString("url").orEmpty()
                if (url.isNotBlank()) add(normalizeImage(url))
            }
        }
        val sku = SkuParser.parse(itemData, item.multiSkuHint)
        val detailItem = item.copy(
            multiSkuHint = sku.status == SkuStatus.MULTIPLE,
            title = itemData.optString("title").ifBlank { item.title },
            price = itemData.optString("soldPrice").ifBlank { item.price },
            imageUrl = imageUrls.firstOrNull() ?: item.imageUrl,
            sellerName = seller.optString("nick").ifBlank { item.sellerName },
            sellerId = seller.optString("sellerId").ifBlank { item.sellerId },
            location = seller.optString("city").ifBlank { item.location }
        )
        ItemDetail(
            item = detailItem,
            description = itemData.optString("desc"),
            sellerAvatar = normalizeImage(seller.optString("portraitUrl")),
            sellerCity = seller.optString("city"),
            sellerSoldCount = seller.optString("hasSoldNumInteger"),
            images = imageUrls,
            sku = sku
        )
    }

    suspend fun getRemoteFavorites(page: Int = 1): FavoritePage = withContext(Dispatchers.IO) {
        val response = mtopRequest(
            "mtop.taobao.idle.web.favor.item.list",
            JSONObject().put("pageNumber", page).put("rowsPerPage", 30).put("type", "DEFAULT")
        )
        val data = response.optJSONObject("data") ?: JSONObject()
        val items = data.optJSONArray("items") ?: JSONArray()
        val parsed = buildList {
            for (index in 0 until items.length()) {
                val item = items.optJSONObject(index) ?: continue
                val id = item.optString("id").ifBlank { item.optString("longItemId") }
                if (id.isBlank()) continue
                add(
                    GoofishItem(
                        id = id,
                        title = item.optString("title", "闲置商品"),
                        price = item.optString("price", "价格暂无"),
                        imageUrl = normalizeImage(item.optString("picUrl")),
                        sellerName = item.optString("userNick"),
                        sellerId = item.optString("userId"),
                        location = listOf(item.optString("province"), item.optString("city"), item.optString("area"))
                            .filter { it.isNotBlank() }.distinct().joinToString(" "),
                        wantCount = item.optString("wantUv"),
                        itemUrl = normalizeItemUrl("", id),
                        itemStatus = item.optInt("itemStatus")
                    )
                )
            }
        }
        FavoritePage(parsed, data.optBoolean("nextPage", false) && parsed.isNotEmpty())
    }

    suspend fun getMyItems(page: Int = 1): MyItemsPage = withContext(Dispatchers.IO) {
        val userId = myUserId().ifBlank { throw GoofishApiException("登录信息中缺少用户 ID，请重新登录。") }
        val request = JSONObject()
            .put("needGroupInfo", false)
            .put("pageNumber", page)
            .put("pageSize", 20)
            .put("groupName", "在售")
            .put("groupId", "58877261")
            .put("defaultGroup", true)
            .put("userId", userId)
        val response = mtopRequest(
            "mtop.idle.web.xyh.item.list",
            request,
            spmCnt = "a21ybx.im.0.0",
            spmPre = "a21ybx.collection.menu.1.272b5141NafCNK"
        )
        val data = response.optJSONObject("data") ?: JSONObject()
        val cards = data.optJSONArray("cardList") ?: JSONArray()
        val items = buildList {
            for (index in 0 until cards.length()) {
                val card = cards.optJSONObject(index) ?: continue
                val item = card.optJSONObject("cardData") ?: continue
                val id = item.optString("id")
                if (id.isBlank()) continue
                val priceInfo = item.optJSONObject("priceInfo") ?: JSONObject()
                val picInfo = item.optJSONObject("picInfo") ?: JSONObject()
                val image = picInfo.optString("url").ifBlank { picInfo.optString("picUrl") }
                add(
                    GoofishItem(
                        id = id,
                        title = item.optString("title", "闲置商品"),
                        price = priceInfo.optString("preText") + priceInfo.optString("price"),
                        imageUrl = normalizeImage(image),
                        sellerName = "我发布的商品",
                        sellerId = userId,
                        itemUrl = normalizeItemUrl(item.optString("detailUrl"), id),
                        itemStatus = item.optInt("itemStatus")
                    )
                )
            }
        }
        MyItemsPage(items, items.size >= 20)
    }

    suspend fun getItemEditDraft(itemId: String): EditItemDraft = withContext(Dispatchers.IO) {
        if (myUserId().isBlank()) throw GoofishApiException("请先登录闲鱼账号。")
        val response = mtopRequest(
            "mtop.idle.pc.idleitem.editDetail",
            JSONObject().put("itemId", itemId),
            version = "1.0",
            referer = "https://www.goofish.com/publish?itemId=${URLEncoder.encode(itemId, StandardCharsets.UTF_8.name())}"
        )
        val data = response.optJSONObject("data")
            ?: throw GoofishApiException("闲鱼没有返回商品编辑信息，请稍后重试。")
        if ((data.optJSONArray("itemSkuList")?.length() ?: 0) > 0 || SkuParser.listHint(data,"")) {
            throw GoofishApiException("该商品包含规格，请在闲鱼官方 App 中编辑各型号价格；本应用不会用单价覆盖多规格商品。")
        }
        val textData = data.optJSONObject("itemTextDTO") ?: JSONObject()
        val priceData = data.optJSONObject("itemPriceDTO") ?: JSONObject()
        val imageArray = data.optJSONArray("imageInfoDOList") ?: JSONArray()
        val imageUrls = buildList {
            for (index in 0 until imageArray.length()) {
                val url = imageArray.optJSONObject(index)?.optString("url").orEmpty()
                if (url.isNotBlank()) add(normalizeImage(url))
            }
        }
        val payload = JSONObject()
        val preservedKeys = listOf(
            "itemId", "itemStatus", "simpleItem", "itemTypeStr", "quantity",
            "itemTextDTO", "itemPriceDTO", "itemPostFeeDTO", "itemCatDTO",
            "itemLabelExtList", "userRightsProtocols", "imageInfoDOList", "itemAddrDTO",
            "canBargain", "supportBargainPrice", "defaultPrice", "freebies",
            "itemGroupDTO", "itemTopicParams", "baseParams", "asyncSecurityInfo",
            "bucketId", "scene", "bizcode", "attribute_biz_line", "itemProperties",
            "itemSkuList", "yhbItemInfoDTO", "topics", "sourceId", "publishScene"
        )
        preservedKeys.forEach { key ->
            if (data.has(key)) payload.put(key, data.opt(key))
        }
        payload.put("itemId", itemId)
        EditItemDraft(
            itemId = itemId,
            title = textData.optString("title"),
            description = textData.optString("desc"),
            price = centsToYuan(priceData.optString("priceInCent")),
            originalPrice = centsToYuan(priceData.optString("origPriceInCent")),
            imageUrls = imageUrls,
            payloadJson = payload.toString()
        )
    }

    suspend fun updateItem(
        draft: EditItemDraft,
        title: String,
        description: String,
        price: Double
    ): String = withContext(Dispatchers.IO) {
        if (myUserId().isBlank()) throw GoofishApiException("请先登录闲鱼账号。")
        if (title.isBlank()) throw GoofishApiException("商品标题不能为空。")
        if (description.isBlank()) throw GoofishApiException("商品描述不能为空。")
        if (price <= 0.0) throw GoofishApiException("商品价格必须大于 0。")

        val payload = JSONObject(draft.payloadJson)
        if ((payload.optJSONArray("itemSkuList")?.length() ?: 0) > 0 || SkuParser.listHint(payload,"")) throw GoofishApiException("多规格商品请在闲鱼官方 App 编辑。")
        val textData = payload.optJSONObject("itemTextDTO") ?: JSONObject()
        textData.put("title", title.trim())
            .put("desc", description.trim())
            .put("titleDescSeparate", true)
        val priceData = payload.optJSONObject("itemPriceDTO") ?: JSONObject()
        val priceInCent = BigDecimal.valueOf(price)
            .movePointRight(2)
            .setScale(0, RoundingMode.HALF_UP)
            .toPlainString()
        priceData.put("priceInCent", priceInCent)

        payload.put("itemId", draft.itemId)
            .put("itemTextDTO", textData)
            .put("itemPriceDTO", priceData)
            .put("uniqueCode", UUID.randomUUID().toString().replace("-", ""))
            .put("sourceId", payload.optString("sourceId").ifBlank { draft.itemId })
            .put("bizcode", payload.optString("bizcode").ifBlank { "pcMainPublish" })
            .put("publishScene", payload.optString("publishScene").ifBlank { "pcMainPublish" })

        val response = mtopRequest(
            "mtop.idle.pc.idleitem.edit",
            payload,
            version = "1.0",
            referer = "https://www.goofish.com/publish?itemId=${URLEncoder.encode(draft.itemId, StandardCharsets.UTF_8.name())}"
        )
        val result = response.optJSONObject("data")
        if (result?.has("success") == true && !result.optBoolean("success")) {
            throw GoofishApiException(result.optString("message").ifBlank { "闲鱼未确认商品修改成功，请到官方 App 核对。" })
        }
        draft.itemId
    }

    private fun centsToYuan(value: String): String {
        val cents = value.toLongOrNull() ?: return ""
        return String.format(Locale.US, "%.2f", cents / 100.0).trimEnd('0').trimEnd('.')
    }

    suspend fun downShelfItem(itemId: String) = withContext(Dispatchers.IO) {
        if (myUserId().isBlank()) throw GoofishApiException("请先登录闲鱼账号。")
        val response = mtopRequest(
            "mtop.taobao.idle.item.downshelf",
            JSONObject().put("itemId", itemId),
            version = "2.0",
            referer = "https://www.goofish.com/item?id=${URLEncoder.encode(itemId, StandardCharsets.UTF_8.name())}"
        )
        val success = response.optJSONObject("data")?.optBoolean("success", false) == true
        if (!success) throw GoofishApiException("闲鱼未明确确认商品下架成功，请到官方 App 核对商品状态。")
    }

    suspend fun resolvePublishAddress(location: PublishLocation): PublishAddress = withContext(Dispatchers.IO) {
        val response = mtopRequest(
            "mtop.taobao.idle.local.poi.get",
            JSONObject().put("longitude", location.longitude).put("latitude", location.latitude),
            spmCnt = "a21ybx.publish.0.0",
            spmPre = "a21ybx.item.sidebar.1.38262218ame5nr",
            logId = "38262218ame5nr"
        )
        val addresses = response.optJSONObject("data")?.optJSONArray("commonAddresses")
            ?: throw GoofishApiException("闲鱼没有返回可用的发布地址，请检查定位权限或在官方 App 中设置常用地址。")
        val address = addresses.optJSONObject(0)
            ?: throw GoofishApiException("没有获取到可用的发布地址，请在官方 App 中设置常用地址。")
        PublishAddress(
            area = address.optString("area"),
            city = address.optString("city"),
            divisionId = address.optString("divisionId"),
            gps = "${address.optString("longitude")},${address.optString("latitude")}",
            poiId = address.optString("poiId"),
            poiName = address.optString("poi"),
            province = address.optString("prov")
        )
    }

    suspend fun publishItem(
        title: String,
        description: String,
        priceCents: Long,
        originalCents: Long?,
        freeShipping: Boolean,
        pickupOnly: Boolean,
        images: List<PublishImageInput>,
        address: PublishAddress
    ): PublishResult = withContext(Dispatchers.IO) {
        if (myUserId().isBlank()) throw GoofishApiException("请先登录闲鱼账号。")
        if (title.isBlank() || description.isBlank()) throw GoofishApiException("请填写商品标题和描述。")
        if (priceCents <= 0 || (originalCents != null && originalCents < priceCents)) throw GoofishApiException("商品价格无效。")
        if (images.isEmpty()) throw GoofishApiException("至少选择一张商品图片。")
        if (images.size > 9) throw GoofishApiException("最多上传 9 张商品图片。")

        val uploaded = images.map { uploadPublishImage(it) }
        val imageInfos = JSONArray()
        uploaded.forEach { image -> imageInfos.put(imageInfo(image)) }

        val uniqueCode = "${System.currentTimeMillis()}${(100..999).random()}"
        val recommendRequest = JSONObject()
            .put("title", title)
            .put("lockCpv", false)
            .put("multiSKU", false)
            .put("publishScene", "mainPublish")
            .put("scene", "newPublishChoice")
            .put("description", description)
            .put("imageInfos", imageInfos)
            .put("uniqueCode", uniqueCode)
        val recommend = mtopRequest(
            "mtop.taobao.idle.kgraph.property.recommend",
            recommendRequest,
            version = "2.0",
            spmCnt = "a21ybx.publish.0.0",
            spmPre = "a21ybx.item.sidebar.1.67321598K9Vgx8",
            logId = "67321598K9Vgx8"
        ).optJSONObject("data") ?: JSONObject()
        val category = recommend.optJSONObject("categoryPredictResult")
            ?: throw GoofishApiException("闲鱼未能识别商品分类，请调整标题或稍后重试。")
        val labels = JSONArray()
        val cards = recommend.optJSONArray("cardList") ?: JSONArray()
        for (cardIndex in 0 until cards.length()) {
            val cardData = cards.optJSONObject(cardIndex)?.optJSONObject("cardData") ?: continue
            val values = cardData.optJSONArray("valuesList") ?: continue
            for (valueIndex in 0 until values.length()) {
                val value = values.optJSONObject(valueIndex) ?: continue
                if (!value.optBoolean("isClicked")) continue
                val propertyId = cardData.optString("propertyId")
                val propertyName = cardData.optString("propertyName")
                val channelId = value.optString("channelCatId")
                val categoryName = value.optString("catName")
                labels.put(
                    JSONObject()
                        .put("channelCateName", categoryName)
                        .put("valueId", JSONObject.NULL)
                        .put("channelCateId", channelId)
                        .put("valueName", JSONObject.NULL)
                        .put("tbCatId", value.optString("tbCatId"))
                        .put("subPropertyId", JSONObject.NULL)
                        .put("labelType", "common")
                        .put("subValueId", JSONObject.NULL)
                        .put("labelId", JSONObject.NULL)
                        .put("propertyName", propertyName)
                        .put("isUserClick", "1")
                        .put("isUserCancel", JSONObject.NULL)
                        .put("from", "newPublishChoice")
                        .put("propertyId", propertyId)
                        .put("labelFrom", "newPublish")
                        .put("text", categoryName)
                        .put("properties", "$propertyId##$propertyName:$channelId##$categoryName")
                )
            }
        }

        val addressData = JSONObject()
            .put("area", address.area)
            .put("city", address.city)
            .put("divisionId", address.divisionId)
            .put("gps", address.gps)
            .put("poiId", address.poiId)
            .put("poiName", address.poiName)
            .put("prov", address.province)

        val fee = JSONObject()
            .put("canFreeShipping", freeShipping)
            .put("supportFreight", freeShipping)
            .put("onlyTakeSelf", false)
        if (!freeShipping) fee.put("templateId", "0")
        val priceData = JSONObject().put("priceInCent", priceCents.toString())
        originalCents?.let { priceData.put("origPriceInCent", it.toString()) }
        val publishData = JSONObject()
            .put("freebies", false)
            .put("itemTypeStr", "b")
            .put("quantity", "1")
            .put("simpleItem", "true")
            .put("imageInfoDOList", imageInfos)
            .put("itemTextDTO", JSONObject().put("desc", description).put("title", title).put("titleDescSeparate", true))
            .put("itemLabelExtList", labels)
            .put("itemPriceDTO", priceData)
            .put("userRightsProtocols", JSONArray().put(JSONObject().put("enable", false).put("serviceCode", "SKILL_PLAY_NO_MIND")))
            .put("itemPostFeeDTO", fee)
            .put("itemAddrDTO", addressData)
            .put("defaultPrice", false)
            .put("itemCatDTO", JSONObject()
                .put("catId", category.optString("catId"))
                .put("catName", category.optString("catName"))
                .put("channelCatId", category.optString("channelCatId"))
                .put("tbCatId", category.optString("tbCatId")))
            .put("uniqueCode", uniqueCode)
            .put("sourceId", "pcMainPublish")
            .put("bizcode", "pcMainPublish")
            .put("publishScene", "pcMainPublish")
        if (pickupOnly) publishData.put("onlyTakeSelf", true)

        val result = mtopRequest(
            "mtop.idle.pc.idleitem.publish",
            publishData,
            spmCnt = "a21ybx.publish.0.0",
            spmPre = "a21ybx.home.sidebar.1.46413da6EPl7v5",
            logId = "46413da6EPl7v5",
            referer = "https://www.goofish.com/publish"
        )
        val data = result.optJSONObject("data") ?: JSONObject()
        val itemId = data.optString("itemId").ifBlank { data.optJSONObject("item")?.optString("itemId").orEmpty() }
        if (itemId.isBlank()) throw GoofishApiException("闲鱼返回成功，但没有找到新商品编号；请到官方 App 核对发布结果，避免重复提交。")
        PublishResult(itemId, "https://www.goofish.com/item?id=$itemId")
    }

    internal data class UploadedImage(val url: String, val width: Int, val height: Int)

    private fun imageInfo(image: UploadedImage): JSONObject = JSONObject()
        .put("extraInfo", JSONObject().put("isH", "false").put("isT", "false").put("raw", "false"))
        .put("isQrCode", false)
        .put("url", image.url)
        .put("heightSize", image.height)
        .put("widthSize", image.width)
        .put("major", true)
        .put("type", 0)
        .put("status", "done")

    internal fun uploadPublishImage(image: PublishImageInput): UploadedImage {
        val boundary = "----GoofishLite${UUID.randomUUID().toString().replace("-", "")}"
        val url = URL("https://stream-upload.goofish.com/api/upload.api?floderId=0&appkey=xy_chat&_input_charset=utf-8")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 30_000
            doOutput = true
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "*/*")
            setRequestProperty("Origin", "https://www.goofish.com")
            setRequestProperty("Referer", "https://www.goofish.com/")
            setRequestProperty("Cookie", currentCookieHeader())
            setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
        }
        return try {
            val output = connection.outputStream
            output.write("--$boundary\r\n".toByteArray(StandardCharsets.UTF_8))
            output.write("Content-Disposition: form-data; name=\"file\"; filename=\"${image.fileName.replace("\"", "") }\"\r\n".toByteArray(StandardCharsets.UTF_8))
            output.write("Content-Type: ${image.contentType}\r\n\r\n".toByteArray(StandardCharsets.UTF_8))
            output.write(image.bytes)
            output.write("\r\n--$boundary--\r\n".toByteArray(StandardCharsets.UTF_8))
            output.flush()
            output.close()
            val status = connection.responseCode
            val responseText = (if (status in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status !in 200..299) throw GoofishApiException("商品图片上传失败（HTTP $status）。")
            val response = parseJson(responseText)
            if (!response.optBoolean("success", false)) {
                throw GoofishApiException(response.optString("message").ifBlank { "商品图片上传失败。" })
            }
            val obj = response.optJSONObject("object") ?: throw GoofishApiException("图片上传结果缺少文件地址。")
            val imageUrl = normalizeImage(obj.optString("url"))
            if (imageUrl.isBlank()) throw GoofishApiException("图片上传结果缺少文件地址。")
            val dimensions = obj.optString("pix").split("x")
            val width = dimensions.getOrNull(0)?.toIntOrNull() ?: image.width
            val height = dimensions.getOrNull(1)?.toIntOrNull() ?: image.height
            UploadedImage(imageUrl, width, height)
        } finally {
            connection.disconnect()
        }
    }

    private fun mtopRequest(
        api: String,
        data: JSONObject,
        version: String = "1.0",
        referer: String = "https://www.goofish.com/",
        spmCnt: String = "a21ybx.undefined.0.0",
        spmPre: String = "a21ybx.undefined.0.0",
        logId: String = ""
    ): JSONObject = synchronized(requestLock) {
        val requestEpoch = synchronized(cookieLock) { cookieEpoch }
        val initialToken = CookieParser.mtopToken(currentCookieHeader())
        var response = mtopRequestOnce(api, data, version, referer, spmCnt, spmPre, logId, requestEpoch)
        val ret = firstRet(response)
        if (classifySessionFailure(ret) == SessionFailure.TOKEN && synchronized(cookieLock) { cookieEpoch == requestEpoch }) {
            val refreshedToken = CookieParser.mtopToken(currentCookieHeader())
            if (refreshedToken.isNotBlank() && refreshedToken != initialToken) {
                response = mtopRequestOnce(api, data, version, referer, spmCnt, spmPre, logId, requestEpoch)
            }
        }
        val finalRet = firstRet(response)
        if (!finalRet.startsWith("SUCCESS")) {
            when (classifySessionFailure(finalRet)) {
                SessionFailure.RESTRICTED -> throw GoofishApiException("闲鱼限制了此第三方接口请求（RGV587）。官方 App 可能正常且没有验证提示；请稍后重试或在闲鱼查看原商品。登录凭证保留。", SessionFailure.RESTRICTED)
                SessionFailure.VERIFICATION -> throw GoofishApiException("此接口返回 USER_VALIDATE。若官方闲鱼 App 有验证提示，请在那里完成；若没有，请稍后再试。登录凭证保留。", SessionFailure.VERIFICATION)
                SessionFailure.TOKEN -> throw GoofishApiException("闲鱼接口令牌暂不可用，请稍后重试；不会清除登录凭证。", SessionFailure.TOKEN)
                SessionFailure.EXPIRED -> throw GoofishApiException("闲鱼会话已过期，请在我的页面重新验证或扫码。", SessionFailure.EXPIRED)
                else -> Unit
            }
            throw GoofishApiException(finalRet.ifBlank { "闲鱼接口返回异常，请稍后重试。" })
        }
        if (synchronized(cookieLock) { cookieEpoch != requestEpoch }) throw GoofishApiException("会话已切换，请重新操作。")
        response
    }

    private fun mtopRequestOnce(
        api: String,
        data: JSONObject,
        version: String,
        referer: String,
        spmCnt: String,
        spmPre: String,
        logId: String,
        expectedEpoch: Long
    ): JSONObject {
        val timestamp = System.currentTimeMillis().toString()
        val dataText = data.toString()
        val token = CookieParser.mtopToken(currentCookieHeader())
        val signature = MtopSigner.sign(token, timestamp, APP_KEY, dataText)
        val params = linkedMapOf(
            "jsv" to "2.7.2",
            "appKey" to APP_KEY,
            "t" to timestamp,
            "sign" to signature,
            "v" to version,
            "type" to "originaljson",
            "dataType" to "json",
            "api" to api,
            "sessionOption" to "AutoLoginOnly",
            "accountSite" to "xianyu",
            "timeout" to "20000",
            "spm_cnt" to spmCnt,
            "spm_pre" to spmPre
        )
        if (logId.isNotBlank()) params["log_id"] = logId
        val url = "https://h5api.m.goofish.com/h5/$api/$version/?${encodeParams(params)}"
        val body = "data=${encode(dataText)}"
        return parseJson(
            requestText(
                url,
                "POST",
                body,
                "application/x-www-form-urlencoded; charset=UTF-8",
                referer, expectedEpoch
            )
        )
    }

    private fun requestText(
        url: String,
        method: String,
        body: String? = null,
        contentType: String = "application/x-www-form-urlencoded; charset=UTF-8",
        referer: String = "https://passport.goofish.com/",
        expectedEpoch: Long? = null
    ): String = synchronized(requestLock) {
        val (requestEpoch, requestCookie) = synchronized(cookieLock) {
            if (expectedEpoch != null && expectedEpoch != cookieEpoch) throw GoofishApiException("会话已切换，请重新操作。")
            cookieEpoch to currentCookieHeader()
        }
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = 20_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json, text/plain, */*")
            setRequestProperty("Referer", referer)
            setRequestProperty("Origin", if (referer.contains("passport.goofish.com")) "https://passport.goofish.com" else "https://www.goofish.com")
            setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.7")
            if (requestCookie.isNotBlank()) setRequestProperty("Cookie", requestCookie)
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", contentType)
            }
        }
        try {
            if (body != null) {
                connection.outputStream.use { output ->
                    output.write(body.toByteArray(StandardCharsets.UTF_8))
                }
            }
            val status = connection.responseCode
            mergeResponseCookies(connection.headerFields, requestEpoch)
            val stream: InputStream? = if (status in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.use { readFully(it) }.orEmpty()
            if (status !in 200..299) {
                throw GoofishApiException("网络请求失败（HTTP $status）。请检查网络后重试。")
            }
            text
        } finally {
            connection.disconnect()
        }
    }

    private fun mergeResponseCookies(headers: Map<String?, List<String>?>, requestEpoch: Long) {
        val setCookies = headers.entries.firstOrNull { it.key.equals("Set-Cookie", ignoreCase = true) }?.value.orEmpty()
        synchronized(cookieLock) {
            if (requestEpoch != cookieEpoch) return
            val before = currentCookieHeader()
            setCookies.forEach { header ->
                val firstPart = header.substringBefore(';').trim()
                val separator = firstPart.indexOf('=')
                if (separator > 0) {
                    val name = firstPart.substring(0, separator).trim()
                    val value = firstPart.substring(separator + 1).trim()
                    if (name.isNotBlank()) {
                        if (value.isBlank()) cookies.remove(name) else cookies[name] = value
                    }
                }
            }
            val after = currentCookieHeader()
            if (after != before) onCookieChanged(after)
        }
    }

    private fun readFully(input: InputStream): String =
        BufferedReader(InputStreamReader(input, StandardCharsets.UTF_8)).use { it.readText() }

    private fun parseJson(raw: String): JSONObject {
        val cleaned = raw.trim().removePrefix("\uFEFF")
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        if (start < 0 || end <= start) throw GoofishApiException("闲鱼返回了无法识别的数据，请稍后重试。")
        return runCatching { JSONObject(cleaned.substring(start, end + 1)) }
            .getOrElse { throw GoofishApiException("闲鱼接口响应格式发生变化，暂时无法解析。") }
    }

    private fun firstRet(response: JSONObject): String =
        response.optJSONArray("ret")?.optString(0).orEmpty()

    private fun isTokenError(ret: String): Boolean =
        ret.contains("FAIL_SYS_TOKEN_EMPTY") || ret.contains("FAIL_SYS_TOKEN_ILLEGAL") || ret.contains("FAIL_SYS_SESSION_EXPIRED")

    private fun findString(root: JSONObject, names: Set<String>, depth: Int = 0): String {
        if (depth > 6) return ""
        val keys = root.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val value = root.opt(key)
            if (key in names && value != null && value !is JSONObject && value !is JSONArray) {
                val text = value.toString()
                if (text.isNotBlank() && text != "null") return text
            }
        }
        val nestedKeys = root.keys()
        while (nestedKeys.hasNext()) {
            val value = root.opt(nestedKeys.next())
            if (value is JSONObject) {
                val found = findString(value, names, depth + 1)
                if (found.isNotBlank()) return found
            }
        }
        return ""
    }

    private fun normalizeImage(value: String): String = when {
        value.isBlank() -> ""
        value.startsWith("//") -> "https:$value"
        value.startsWith("http://") -> "https://${value.removePrefix("http://")}"
        else -> value
    }

    private fun normalizeItemUrl(value: String, id: String): String = when {
        value.startsWith("http://") || value.startsWith("https://") -> value
        value.startsWith("//") -> "https:$value"
        else -> "https://www.goofish.com/item?id=$id"
    }

    private fun encodeParams(params: Map<String, String>): String =
        params.entries.joinToString("&") { "${encode(it.key)}=${encode(it.value)}" }

    private fun encode(value: String): String = URLEncoder.encode(value, StandardCharsets.UTF_8.name())

    companion object {
        private const val APP_KEY = "34839810"
        private const val IM_APP_KEY = "444e9908a51d1cb236a27862abc769c9"
        private const val USER_AGENT = "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
    }
}

class GoofishApiException(message: String, val failure: SessionFailure = SessionFailure.OTHER) : Exception(message)
