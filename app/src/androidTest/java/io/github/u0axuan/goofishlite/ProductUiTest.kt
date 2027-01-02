package io.github.u0axuan.goofishlite
import io.github.u0axuan.goofishlite.ui.GoofishLiteApp
import io.github.u0axuan.goofishlite.data.AlertStore
import io.github.u0axuan.goofishlite.data.ListingAlert
import io.github.u0axuan.goofishlite.ui.theme.GoofishLiteTheme

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import io.github.u0axuan.goofishlite.data.repository.GoofishRepository
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.darkColorScheme
import io.github.u0axuan.goofishlite.data.model.*
import io.github.u0axuan.goofishlite.ui.screens.*
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.*

class ProductUiTest {
    @get:Rule val rule = createComposeRule()
    private val item = GoofishItem("123","手机及配件 多型号 这是一条用于测试长标题的商品","¥9.9", multiSkuHint=true)
    private val summary = SkuSummary(SkuStatus.MULTIPLE, listOf(
        ItemSku("1","型号：手机壳",990,1),
        ItemSku("2","型号：手机整机",239900,2),
        ItemSku("3","型号：无库存配件",1,0)
    ),true)
    @Test fun previewAndHomeSearch() {
        val repo = GoofishRepository(InstrumentationRegistry.getInstrumentation().targetContext)
        val sample = GoofishItem("876543", "便携投影仪", "¥299")
        repo.local.addViewedItem(sample)
        try {
            rule.setContent { GoofishLiteTheme { GoofishLiteApp(repo) } }
            rule.onNodeWithText(sample.title).assertDoesNotExist()
            rule.onNodeWithText("继续浏览", substring = true).performClick()
            rule.onNodeWithText(sample.title).assertIsDisplayed()
            capture("PREVIEW")
            rule.onNodeWithTag("home-search").performClick()
            rule.onNodeWithTag("search-input").assertIsFocused()
        } finally {
            repo.local.removeLocal(setOf(sample.id), true)
        }
    }

    @Test fun detailActions() {
        rule.setContent { GoofishLiteTheme {
            Column(Modifier.fillMaxSize().padding(20.dp)) {
                Text(item.title)
                ListingActions(item)
            }
        } }
        rule.onNodeWithText("分享商品").assertHasClickAction()
        capture("ACTIONS")
        rule.onNodeWithText("复制链接").performClick()
        rule.onNodeWithText("已复制").assertExists()
    }

    @Test fun alertHistory() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val repo = GoofishRepository(context)
        val prefs = context.getSharedPreferences("watch-refresh", 0)
        prefs.edit().clear().putString("account", "test").apply()
        try {
            val store = AlertStore(context, "test")
            store.add((1..105).map { ListingAlert(item.copy(id = it.toString()), "手机", 0L) })
            assertEquals(100, store.entries().size)
            assertTrue(AlertStore(context, "other").entries().isEmpty())
            store.clear()
            val alert = ListingAlert(item.copy(title = "二手手机"), "手机", 0L)
            store.add(listOf(alert, alert, ListingAlert(item.copy(id = "456", title = "蓝牙耳机"), "", 500L)))
            assertEquals(2, store.entries().size)
            assertEquals(alert.token, store.entries().first().token)
            rule.setContent { GoofishLiteTheme { AlertCenter(repo, "test", "all", {}, {}) } }
            rule.onNodeWithText("提醒中心").assertIsDisplayed()
            rule.onNodeWithText("挂牌价降 ¥5", substring = true).assertExists()
            rule.onNodeWithText("确认清空", substring = true).assertDoesNotExist()
            rule.onNodeWithText("蓝牙耳机", substring = true).assertIsDisplayed()
            InstrumentationRegistry.getInstrumentation().uiAutomation.waitForIdle(650, 6000)
            capture("ALERTS")
            rule.onNodeWithText("降价").performClick()
            rule.onNodeWithText("二手手机", substring = true).assertDoesNotExist()
            rule.onNodeWithText("上新").performClick()
            rule.onNodeWithText("蓝牙耳机", substring = true).assertDoesNotExist()
            rule.onNodeWithText("全部标为已读").performClick()
            rule.onNodeWithText("未读 0").performClick()
            rule.onNodeWithText("暂无匹配提醒，查看全部").performClick()
            assertTrue(store.entries().all { it.read })
            rule.runOnIdle { store.add(listOf(alert.copy(token = "fresh"))) }
            rule.onNodeWithText("未读 1").assertExists()
            rule.onNodeWithText("清空").performClick()
            rule.onNodeWithText("确认清空").performClick()
            rule.waitForIdle()
            assertTrue(store.entries().isEmpty())
        } finally {
            prefs.edit().clear().apply()
        }
    }

    @Test fun localPriceFilters() {
        val repo = GoofishRepository(InstrumentationRegistry.getInstrumentation().targetContext)
        val sample = GoofishItem("drop-test", "便携显示器", "¥399", location = "上海")
        val local = repo.local
        if (!local.isFavorite(sample.id)) local.toggleFavorite(sample)
        try {
            for (price in listOf("399","299","299","面议")) {
                local.observePrice(sample.copy(price = price), SkuSummary())
            }
            assertEquals(10000L, local.savedPrices().getValue(sample.id).drop)
            rule.setContent { GoofishLiteTheme { FavoritesScreen(repo, null, {}) } }
            rule.onNodeWithText("只看降价").performClick()
            rule.onNodeWithText("降 ¥100", substring = true).assertIsDisplayed()
            capture("DROPS")
            rule.onNodeWithContentDescription("取消收藏").performClick()
            rule.onNodeWithText("撤销").assertIsDisplayed()
            capture("UNDO")
            rule.onNodeWithText("撤销").performClick()
            rule.onNodeWithText(sample.title).assertExists()
            assertTrue(local.isFavorite(sample.id))
            rule.onNode(hasSetTextAction()).performTextInput("不存在的商品")
            rule.onNodeWithText("重置筛选").performClick()
            rule.onNodeWithText(sample.title).assertExists()
        } finally {
            if (local.isFavorite(sample.id)) local.toggleFavorite(sample)
        }
    }
    @Test fun selectActualVariantInsteadOfLowestPrice() {
        rule.setContent {
            MaterialTheme { Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { SkuPricePanel(item,summary) } }
        }
        capture("SKU")
        rule.onNodeWithText("¥9.9–¥2399").assertExists()
        rule.onNode(hasText("型号：手机整机") and hasClickAction()).performClick()
        rule.onNodeWithTag("detail-price").assertTextEquals("¥2399")
    }
    @Test fun narrowLargeFontCardMaintainsPriceAndActions() {
        rule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,2f)) {
                MaterialTheme { Column(Modifier.width(320.dp).verticalScroll(rememberScrollState()).testTag("narrow-card")) {
                    ProductGridCard(item,false,{}, {})
                } }
            }
        }
        capture("LARGE")
        rule.onNodeWithText("可能多规格 · 展示价",useUnmergedTree=true).assertExists()
        rule.onNodeWithTag("listing-price",useUnmergedTree=true).performScrollTo().assertIsDisplayed()
        rule.onNodeWithContentDescription("在闲鱼打开原商品").performScrollTo().assertIsDisplayed().assertHasClickAction()
        rule.onNodeWithContentDescription("收藏").assertIsDisplayed().assertHasClickAction()
        val card = rule.onNodeWithTag("narrow-card").fetchSemanticsNode().boundsInRoot
        val price = rule.onNodeWithTag("listing-price",useUnmergedTree=true).fetchSemanticsNode().boundsInRoot
        assertTrue(price.left >= card.left - 1 && price.right <= card.right + 1)
        val open = rule.onNodeWithContentDescription("在闲鱼打开原商品").fetchSemanticsNode().boundsInRoot
        val favorite = rule.onNodeWithContentDescription("收藏").fetchSemanticsNode().boundsInRoot
        assertTrue(open.right <= favorite.left || favorite.right <= open.left)
    }
    @Test fun missingSkuShowsUnverifiedPrice() {
        rule.setContent { MaterialTheme { SkuPricePanel(item,null) } }
        rule.onNodeWithText("展示价 · 规格未核实").assertExists()
        rule.onNodeWithText("当前接口未返回可核对的规格明细",substring=true).assertExists()
    }
    @Test fun actualHomeAndSearchRemainScrollableAtLargeFont() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val repo = GoofishRepository(context)
        var showSearch by mutableStateOf(false)
        rule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,2f)) {
                MaterialTheme(colorScheme = darkColorScheme()) {
                    Box(Modifier.width(320.dp).fillMaxHeight()) {
                        if (showSearch) SearchScreen(repo,null,onContactSeller={})
                        else HomeScreen(repo,null,onSearchClick={},onLoginClick={},onContactSeller={})
                    }
                }
            }
        }
        rule.onNodeWithTag("home-grid").assertIsDisplayed()
        rule.onNodeWithTag("home-grid").performScrollToIndex(1)
        rule.onNodeWithText("登录闲鱼").assertIsDisplayed()
        rule.runOnIdle { showSearch = true }
        rule.onNodeWithTag("search-grid").assertIsDisplayed()
        rule.onNodeWithTag("search-input").assertIsDisplayed()
        rule.onNodeWithTag("search-grid").performScrollToIndex(1)
        rule.onNodeWithText("输入商品、品牌或型号开始搜索。").assertExists()
    }

    @Test fun editingQueryDoesNotReportEmptyResultsBeforeSubmit() {
        val repo = GoofishRepository(InstrumentationRegistry.getInstrumentation().targetContext)
        rule.setContent { MaterialTheme { SearchScreen(repo,null,onContactSeller={}) } }
        rule.onNodeWithTag("search-input").performTextInput("耳机")
        rule.onNodeWithTag("search-grid").performScrollToIndex(1)
        rule.onNodeWithText("点击搜索或按键盘搜索键查看结果。").assertExists()
        rule.onNodeWithText("没有找到匹配商品，试试其他关键词。").assertDoesNotExist()
    }

    @Test fun allTabsShareTitleOrigin() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val repo = GoofishRepository(context)
        rule.setContent { GoofishLiteTheme { GoofishLiteApp(repo) } }
        val title = rule.onNodeWithTag("page-title", useUnmergedTree = true)
        val origin = title.fetchSemanticsNode().boundsInRoot.topLeft
        for ((tab, label) in listOf("HOME" to R.string.tab_home, "SEARCH" to R.string.tab_search,
            "FAVORITES" to R.string.tab_favorites, "MESSAGES" to R.string.tab_messages,
            "PROFILE" to R.string.tab_profile)) {
            rule.onNodeWithTag("nav-" + tab).performClick()
            title.assertIsDisplayed().assertTextEquals(context.getString(label))
            assertEquals(tab, origin, title.fetchSemanticsNode().boundsInRoot.topLeft)
            capture(tab)
            if (tab == "SEARCH") {
                rule.onNodeWithTag("search-input").performTextInput("耳机")
            }
        }
        rule.onNodeWithTag("nav-SEARCH").performClick()
        rule.onNodeWithTag("search-input").assertTextContains("耳机")
        rule.onNodeWithTag("nav-HOME").performClick()
        rule.onNodeWithTag("home-grid").performScrollToIndex(1)
        assertEquals(origin, title.fetchSemanticsNode().boundsInRoot.topLeft)
        rule.onNodeWithText(context.getString(R.string.publish_action)).assertIsDisplayed()
    }

    private fun capture(name: String) {
        rule.waitForIdle()
        val inst = InstrumentationRegistry.getInstrumentation()
        // Capture first. Keep the MediaStore entry pending until the PNG is complete.
        android.os.SystemClock.sleep(380)
        val bitmap = requireNotNull(inst.uiAutomation.takeScreenshot())
        val resolver = inst.targetContext.contentResolver
        try {
            for (attempt in 1..3) {
                val values = android.content.ContentValues().apply {
                    put("_display_name", "$name.png")
                    put("mime_type", "image/png")
                    put("relative_path", "Pictures/GoofishTests/")
                    put("is_pending", 1)
                }
                val out = requireNotNull(resolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values))
                try {
                    requireNotNull(resolver.openOutputStream(out)).use {
                        assertTrue(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it))
                    }
                    values.clear()
                    values.put("is_pending", 0)
                    check(resolver.update(out, values, null, null) == 1)
                    return
                } catch (e: java.io.FileNotFoundException) {
                    resolver.delete(out, null, null)
                    if (attempt == 3) throw e
                    android.os.SystemClock.sleep(300)
                }
            }
        } finally {
            bitmap.recycle()
        }
    }

    @Test fun filteredFeedCanHideAndRestoreItems() {
        val repo = GoofishRepository(InstrumentationRegistry.getInstrumentation().targetContext)
        val state = BrowseState()
        state.items.value = listOf(item)
        val old = repo.local.qualityFilter.value
        try {
            repo.local.setQualityFilter(QualityFilter())
            rule.setContent { GoofishLiteTheme { SearchScreen(repo, null, browse = state, onContactSeller = {}) } }
            rule.onNodeWithTag("search-grid").performScrollToIndex(1)
            rule.onNodeWithText(item.title, useUnmergedTree = true).assertExists()
            capture("LISTING")
            rule.runOnIdle { repo.local.setQualityFilter(QualityFilter(blocked = setOf("item:123"))) }
            rule.onNodeWithText(item.title, useUnmergedTree = true).assertDoesNotExist()
            rule.runOnIdle { repo.local.setQualityFilter(QualityFilter()) }
            rule.onNodeWithText(item.title, useUnmergedTree = true).assertExists()
        } finally { repo.local.setQualityFilter(old) }
    }

    @Test fun phoneLoginIsRestrictedToOfficialPackage() {
        val action = requireNotNull(PhoneLogin.intent("https://passport.goofish.com/login?test=1"))
        assertEquals("com.taobao.idlefish", action.getPackage())
        assertNull(PhoneLogin.intent("https://goofish.com.example.org/login"))
        assertNull(PhoneLogin.intent("https://a@goofish.com/login"))
        assertNull(PhoneLogin.intent("intent://example"))
    }
    @Test fun temporaryLoginImageIsRemoved() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val bitmap = android.graphics.Bitmap.createBitmap(32,32,android.graphics.Bitmap.Config.ARGB_8888)
        kotlinx.coroutines.runBlocking { PhoneLogin.temporary(context, bitmap) }
        val prefs = context.getSharedPreferences("temporary_qr",0)
        val uri = android.net.Uri.parse(requireNotNull(prefs.getString("uri",null)))
        PhoneLogin.cleanup(context)
        rule.waitUntil(5000) { !prefs.contains("uri") }
        assertTrue(context.contentResolver.query(uri,null,null,null,null)?.use { it.count == 0 } != false)
    }

    @Test fun advancedSearchAndSubscription() {
        val repo = GoofishRepository(InstrumentationRegistry.getInstrumentation().targetContext)
        val state = BrowseState()
        state.query.value = "fixture-070"
        state.submitted.value = "fixture-070"
        state.items.value = listOf(item)
        val plan = state.plan()
        try {
            rule.setContent { GoofishLiteTheme { SearchScreen(repo,null,browse=state,onContactSeller={}) } }
            rule.onNodeWithText("筛选与订阅").performClick()
            rule.onNodeWithText("保存当前搜索").performScrollTo().performClick()
            rule.onNodeWithText("已保存当前条件").assertExists()
            capture("WATCH")
            assertTrue(plan in repo.local.plans())
            assertEquals(setOf("new"),repo.local.refreshPlan(plan,setOf(item.id,"new")))
            assertTrue(repo.local.refreshPlan(plan,setOf("new")).isEmpty())
        } finally { repo.local.removePlan(plan) }
    }

    @Test fun compareAcrossSearches() {
        val repo = GoofishRepository(InstrumentationRegistry.getInstrumentation().targetContext)
        val state = BrowseState()
        val first = GoofishItem("101", "便携显示器", "¥299")
        val second = GoofishItem("102", "桌面显示器", "¥359")
        state.items.value = listOf(first)
        rule.setContent { GoofishLiteTheme { SearchScreen(repo, null, browse = state, onContactSeller = {}) } }
        rule.onNodeWithText("选品对比").performClick()
        rule.onNodeWithTag("result-101").performClick()
        rule.onNodeWithText("查看对比").assertIsNotEnabled()
        rule.runOnIdle {
            state.query.value = "显示器"
            state.items.value = listOf(second)
        }
        rule.onNodeWithTag("result-102").performClick()
        rule.onNodeWithText("查看对比").assertIsEnabled()
        capture("PICKS")
        rule.onNodeWithText("查看对比").performClick()
        rule.onNodeWithText("+¥60", substring = true).assertExists()
        rule.onNodeWithText("完成").performClick()
        rule.onNodeWithContentDescription("移除便携显示器").performClick()
        rule.onNodeWithText("查看对比").assertIsNotEnabled()
        rule.onNodeWithText("退出").performClick()
        rule.runOnIdle { assertTrue(state.picks.value.isEmpty()) }
    }

    @Test fun savedPageSkipsDuplicateRequests() {
        val repo = GoofishRepository(InstrumentationRegistry.getInstrumentation().targetContext)
        val state = FavoritesState(true)
        var show by mutableStateOf(true)
        var calls = 0
        rule.setContent { GoofishLiteTheme {
            if (show) FavoritesScreen(repo, UserProfile(userId = "demo"), {}, state = state,
                load = { calls++; FavoritePage(listOf(item.copy(title = "模拟收藏")), false) })
        } }
        rule.onNodeWithText("模拟收藏").assertExists()
        rule.runOnIdle { show = false }
        rule.waitForIdle()
        rule.runOnIdle { show = true }
        rule.onNodeWithText("模拟收藏").assertExists()
        rule.runOnIdle { assertEquals(1, calls) }
        rule.onNodeWithText("刷新").performScrollTo().performClick()
        rule.runOnIdle { assertEquals(2, calls) }
        rule.onNodeWithText("本机收藏").performScrollTo().performClick()
        rule.runOnIdle { show = false }
        rule.waitForIdle()
        rule.runOnIdle { show = true }
        rule.onNodeWithText("本机收藏").assertIsSelected()
        rule.runOnIdle { assertEquals(2, calls) }
    }

    @Test fun guestNavigationShortcuts() {
        val repo = GoofishRepository(InstrumentationRegistry.getInstrumentation().targetContext)
        rule.setContent { GoofishLiteTheme { GoofishLiteApp(repo) } }
        rule.onNodeWithTag("nav-MESSAGES").performClick()
        rule.onNodeWithText("前往登录").performClick()
        rule.onNodeWithTag("nav-PROFILE").assertIsSelected()
        rule.onNodeWithTag("nav-FAVORITES").performClick()
        rule.onNodeWithText("去搜索").performClick()
        rule.onNodeWithTag("search-input").assertIsFocused()
    }

    @Test fun sellerFilterAndPagination() {
        val repo = GoofishRepository(InstrumentationRegistry.getInstrumentation().targetContext)
        val active = GoofishItem("744", "便携显示器", "¥299", itemStatus = 0)
        val sold = GoofishItem("755", "机械键盘", "¥99", itemStatus = 1)
        rule.setContent { GoofishLiteTheme {
            MyItemsSheet(repo, load = { page ->
                if (page == 1) MyItemsPage(listOf(active), true) else MyItemsPage(listOf(sold), false)
            }) {}
        } }
        rule.onNodeWithText("已售出").performClick()
        rule.onNodeWithText("没有匹配商品，重置筛选").assertExists()
        rule.onNodeWithText("加载更多").performClick()
        rule.onNodeWithText(sold.title, substring = true).assertExists()
        rule.onNodeWithText("下架").assertDoesNotExist()
        rule.onNodeWithText("全部").performClick()
        rule.onNodeWithText("编辑").assertExists()
        capture("SELLER")
        rule.onNode(hasSetTextAction()).performTextInput("755")
        rule.onNodeWithText(active.title, substring = true).assertDoesNotExist()
    }

    @Test fun reviewPhotoOrder() {
        fun sample(i: Int): ListingPhoto {
            val bitmap = android.graphics.Bitmap.createBitmap(32,32,android.graphics.Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(if (i == 1) 0xff64748b.toInt() else 0xff164e63.toInt())
            val bytes = java.io.ByteArrayOutputStream()
            bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, bytes)
            bitmap.recycle()
            return ListingPhoto(android.net.Uri.parse("content://example/$i"),
                PublishImageInput(bytes.toByteArray(), "$i.jpg", "image/jpeg", 32,32))
        }
        val original = listOf(sample(1), sample(2))
        var photos by mutableStateOf(original)
        var preview by mutableStateOf(false)
        rule.setContent { GoofishLiteTheme {
            Column(Modifier.fillMaxSize().padding(20.dp)) {
                if (!preview) PhotoEditor(photos, true) { photos = it }
                else ListingPreview("便携显示器", "自用，含支架与连接线。", "199.99", "299", photos, "示例地区", false, true)
            }
        } }
        rule.onNodeWithText("设为封面").performClick()
        rule.runOnIdle { assertEquals(original.reversed(), photos); preview = true }
        rule.onNodeWithText("¥199.99").assertExists()
        rule.onNodeWithText("仅自提").assertExists()
        capture("SELLREVIEW")
        rule.runOnIdle { preview = false }
        rule.onAllNodesWithText("移除")[0].performClick()
        rule.runOnIdle { assertEquals(original.take(1), photos) }
    }

    @Test fun filterInboxAndKeepDraft() {
        val inbox = InboxState()
        val rows = listOf(ChatConversation("a","1","小林", lastMessage="周末可以", unreadCount=2,
            itemTitle="蓝牙耳机",pairFirst="me",pairSecond="1"),
            ChatConversation("b","2","小周",itemTitle="机械键盘",pairFirst="me",pairSecond="2"))
        inbox.drafts["b"] = "请问可以自提吗？"
        var show by mutableStateOf(true)
        rule.setContent { GoofishLiteTheme {
            if (show) Column(Modifier.fillMaxSize().padding(16.dp)) {
                ConversationList(rows, inbox, setOf("a"), emptySet(), {}, {}, {})
            }
        } }
        rule.onNodeWithText("小林").assertIsDisplayed()
        capture("INBOX")
        rule.onNodeWithText("未读").performClick()
        rule.onNodeWithText("小周").assertDoesNotExist()
        rule.onNodeWithText("草稿").performClick()
        rule.onNodeWithText("小林").assertDoesNotExist()
        rule.runOnIdle { show = false }
        rule.waitForIdle()
        rule.runOnIdle { show = true }
        rule.onNodeWithText("草稿 · 请问可以自提吗？").assertIsDisplayed()
        rule.onNodeWithTag("chat-query").performTextInput("耳机")
        rule.onNodeWithText("没有匹配的会话，查看全部").performClick()
        rule.onNodeWithText("小林").assertExists()
    }

    @Test fun incomingMessageKeepsReadingPosition() {
        var rows by mutableStateOf((1..35).map {
            ChatMessage("$it","a","peer","历史消息 $it",it.toLong(),false)
        })
        rule.setContent { GoofishLiteTheme { ChatTimeline(rows, "me", "", Modifier.fillMaxSize().padding(16.dp)) } }
        rule.onNodeWithText("历史消息 35").assertIsDisplayed()
        rule.onNodeWithTag("chat-history").performScrollToIndex(20)
        rule.onNodeWithText("历史消息 15").assertIsDisplayed()
        rule.runOnIdle { rows = rows + ChatMessage("36","a","peer","刚收到的新消息",36L,false) }
        rule.onNodeWithText("历史消息 15").assertIsDisplayed()
        rule.onNodeWithText("有新消息 · 回到底部").assertIsDisplayed()
        capture("TIMELINE")
        rule.onNodeWithText("有新消息 · 回到底部").performClick()
        rule.onNodeWithText("刚收到的新消息").assertIsDisplayed()
    }

    @Test fun compareActualOption() {
        val repo = GoofishRepository(InstrumentationRegistry.getInstrumentation().targetContext)
        val phone = item.copy(id = "98176", title = "手机与配件")
        val other = GoofishItem("98177", "另一台手机", "¥2299")
        try {
            rule.setContent { GoofishLiteTheme {
                CompareItems(listOf(phone, other), repo, load = { ItemDetail(it, sku = summary) }) {}
            } }
            rule.onNodeWithTag("inspect-98176").performClick()
            rule.onNode(hasText("型号：手机整机") and hasClickAction()).performScrollTo().performClick()
            rule.onNodeWithText("按此规格对比", substring = true).performScrollTo().performClick()
            rule.onNodeWithText("已选 · 型号：手机整机").assertExists()
            rule.onNodeWithText("¥2399  ·  +¥100").assertExists()
            rule.onNodeWithText("+¥100", substring = true).assertExists()
            rule.onAllNodesWithText("收藏")[0].performClick()
            rule.onNodeWithText("已收藏").assertExists()
            assertTrue(repo.local.isFavorite(phone.id))
            capture("VARIANT")
            rule.onNodeWithText("清除规格").performScrollTo().performClick()
            rule.onNodeWithText("+¥100", substring = true).assertDoesNotExist()
        } finally {
            repo.local.removeLocal(setOf(phone.id), false)
            repo.local.removeLocal(setOf(phone.id), true)
        }
    }

    @Test fun compareTwoListings() {
        val repo = GoofishRepository(InstrumentationRegistry.getInstrumentation().targetContext)
        rule.setContent { GoofishLiteTheme { CompareItems(listOf(item,item.copy(id="456",title="第二件商品",price="¥999",multiSkuHint=false)),repo) {} } }
        rule.onNodeWithText("第二件商品", substring = true).assertExists()
        rule.onNodeWithText("请核对规格", substring = true).assertExists()
        capture("COMPARE")
    }

    @Test fun englishTabsAndLicense() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val repo = GoofishRepository(context)
        val language = io.github.u0axuan.goofishlite.ui.Language
        try {
            language.english=true
            rule.setContent { GoofishLiteTheme { GoofishLiteApp(repo) } }
            rule.onNodeWithTag("nav-SEARCH").performClick()
            rule.onNodeWithText("Filters & alerts").assertExists()
            capture("ENGLISH")
            rule.onNodeWithTag("nav-PROFILE").performClick()
            rule.onNodeWithText("License & source").performScrollTo().performClick()
            rule.onNodeWithText("View source").assertExists()
            capture("LICENSE")
        } finally { rule.runOnIdle { language.english=false } }
    }
}
