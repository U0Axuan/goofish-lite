package io.github.u0axuan.goofishlite.ui

import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import io.github.u0axuan.goofishlite.R

object Language {
    var english by mutableStateOf(false)
}

fun localized(zh:String, en:String):String = if (Language.english) en else zh

@Composable
fun uiString(id:Int):String {
    if (!Language.english) return stringResource(id)
    return when(id) {
        R.string.tab_home -> "Home"
        R.string.tab_search -> "Search"
        R.string.tab_messages -> "Chat"
        R.string.tab_profile -> "Profile"
        R.string.tab_favorites -> "Saved"
        R.string.publish_action -> "Sell"
        R.string.empty_title -> "Nothing here yet"
        R.string.search_hint -> "Product or model"
        R.string.category_digital -> "Tech"
        R.string.category_computer -> "PC parts"
        R.string.category_home -> "Home"
        R.string.category_games -> "Gaming"
        R.string.category_sports -> "Outdoors"
        R.string.home_feed_login_title -> "Sign in for recommendations"
        R.string.home_feed_login_desc -> "Goofish requires sign-in for your personal feed."
        else -> stringResource(id)
    }
}

fun statusLabel(text:String):String {
    if (!Language.english) return text
    return when (text) {
        "正在恢复登录状态…" -> "Restoring session…"
        "凭证更新未能保存，请稍后重新验证。" -> "Could not save credentials. Verify again later."
        "尚未登录" -> "Signed out"
        "正在验证闲鱼会话…" -> "Verifying session…"
        "会话有效，但凭证保存失败。" -> "Signed in, but credentials could not be saved."
        "会话有效 · 已验证" -> "Signed in and verified"
        "闲鱼确认会话过期，请重新扫码授权。" -> "Session expired. Sign in again."
        "已主动退出登录" -> "Signed out"
        "已屏蔽" -> "Blocked"
        "内容过滤" -> "Content filters"
        "缺少必含词" -> "Missing words"
        "命中排除词" -> "Excluded words"
        "已浏览" -> "Viewed"
        "疑似配件或服务" -> "Possible accessory or service"
        "疑似商家或服务" -> "Possible shop or service"
        "疑似批量销售" -> "Possible bulk sale"
        "重复图文" -> "Duplicate listing"
        else -> if (text.contains("RGV587")) "Service restricted. Session retained." else "Session not verified. Try again later."
    }
}
