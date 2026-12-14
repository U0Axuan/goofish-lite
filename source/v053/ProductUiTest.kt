package io.github.u0axuan.goofishlite

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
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
    @Test fun selectActualVariantInsteadOfLowestPrice() {
        rule.setContent {
            MaterialTheme { Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) { SkuPricePanel(item,summary) } }
        }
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
                        else HomeScreen(repo,null,onSearchClick={},onPublishClick={},onLoginClick={},onContactSeller={})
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
}
