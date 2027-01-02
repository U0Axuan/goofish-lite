package io.github.u0axuan.goofishlite.ui
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import io.github.u0axuan.goofishlite.ui.screens.BrowseState
import androidx.compose.runtime.key
import androidx.compose.ui.platform.testTag
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.u0axuan.goofishlite.R
import io.github.u0axuan.goofishlite.data.model.GoofishItem
import io.github.u0axuan.goofishlite.data.model.UserProfile
import io.github.u0axuan.goofishlite.data.repository.GoofishRepository
import io.github.u0axuan.goofishlite.ui.screens.FavoritesScreen
import io.github.u0axuan.goofishlite.ui.screens.HomeScreen
import io.github.u0axuan.goofishlite.ui.screens.MessagesScreen
import io.github.u0axuan.goofishlite.ui.screens.MyItemsSheet
import io.github.u0axuan.goofishlite.ui.screens.PublishScreen
import io.github.u0axuan.goofishlite.ui.screens.ProfileScreen
import io.github.u0axuan.goofishlite.ui.screens.SearchScreen

private enum class AppTab(
    val labelRes: Int,
    val icon: ImageVector
) {
    HOME(R.string.tab_home, Icons.Outlined.Home),
    SEARCH(R.string.tab_search, Icons.Outlined.Search),
    FAVORITES(R.string.tab_favorites, Icons.Outlined.FavoriteBorder),
    MESSAGES(R.string.tab_messages, Icons.Outlined.ChatBubbleOutline),
    PROFILE(R.string.tab_profile, Icons.Outlined.PersonOutline)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoofishLiteApp(repository: GoofishRepository, target: String? = null, consume: () -> Unit = {}) {
    var selectedTab by rememberSaveable { mutableStateOf(AppTab.HOME) }
    val user by repository.user.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current
    var alertCount by remember(user?.userId) { mutableIntStateOf(0) }
    androidx.compose.runtime.DisposableEffect(user?.userId) {
        val store = io.github.u0axuan.goofishlite.data.AlertStore(context, user?.userId.orEmpty())
        fun update() { alertCount = store.entries().count { !it.read } }
        val stop = store.observe { update() }
        update()
        onDispose { stop() }
    }
    var focusSearch by remember { mutableStateOf(false) }
    val home = remember(user?.userId) { BrowseState() }
    val inboxState = remember(user?.userId) { io.github.u0axuan.goofishlite.ui.screens.InboxState() }
    val favorites = remember(user?.userId) { io.github.u0axuan.goofishlite.ui.screens.FavoritesState(user != null) }
    val profileScroll = remember(user?.userId) { androidx.compose.foundation.ScrollState(0) }
    val navScope = androidx.compose.runtime.rememberCoroutineScope()
    val search = remember(user?.userId) { BrowseState() }
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    fun navigate(tab: AppTab) {
        focus.clearFocus(force = true)
        keyboard?.hide()
        if (tab == selectedTab && tab == AppTab.HOME) home.toTop.value++
        if (tab == selectedTab && tab == AppTab.SEARCH) search.toTop.value++
        if (tab == selectedTab) navScope.launch {
            when (tab) {
                AppTab.FAVORITES -> (if (favorites.remote.value) favorites.remoteList else favorites.localList).scrollToItem(0)
                AppTab.MESSAGES -> inboxState.list.scrollToItem(0)
                AppTab.PROFILE -> profileScroll.scrollTo(0)
                else -> Unit
            }
        }
        focusSearch = false
        selectedTab = tab
    }
    androidx.activity.compose.BackHandler(enabled = selectedTab != AppTab.HOME) { navigate(AppTab.HOME) }
    var pendingChatItem by remember { mutableStateOf<GoofishItem?>(null) }
    var inbox by rememberSaveable(user?.userId) { mutableStateOf<String?>(null) }
    LaunchedEffect(target, user?.userId) {
        if (target != null && user != null) {
            inbox = target
            consume()
        }
    }
    if (inbox != null && user != null) {
        io.github.u0axuan.goofishlite.ui.screens.AlertCenter(repository, user?.userId.orEmpty(), inbox.orEmpty(),
            close = { inbox = null }, contact = { pendingChatItem = it; navigate(AppTab.MESSAGES) })
    }
    var pendingSearchQuery by rememberSaveable { mutableStateOf("") }
    var unreadCount by remember { mutableIntStateOf(0) }
    var showPublish by remember { mutableStateOf(false) }
    var showMyItems by remember { mutableStateOf(false) }

    LaunchedEffect(user?.userId) { if (user == null) { unreadCount = 0; pendingChatItem = null; showPublish = false; showMyItems = false } }

    LaunchedEffect(user?.userId, selectedTab) {
        if (user == null || selectedTab == AppTab.MESSAGES || !repository.im.isConnected) return@LaunchedEffect
        repository.im.pushMessages.collect { message ->
            if (!message.isMine) {
                delay(400)
                runCatching { repository.im.loadConversations() }.onSuccess { list ->
                    val muted = repository.local.chatFlags(user?.userId.orEmpty(),"mute")
                    unreadCount = list.filterNot { it.id in muted }.sumOf { it.unreadCount }
                }
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val expandedNavigation = maxWidth >= 600.dp
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(uiString(selectedTab.labelRes), Modifier.testTag("page-title"),
                            style = MaterialTheme.typography.titleLarge, maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                    },
                    actions = {
                        if (user != null && selectedTab in listOf(AppTab.SEARCH, AppTab.FAVORITES, AppTab.PROFILE)) {
                            TextButton(onClick = { inbox = "all" }) { Text(localized("提醒中心","Alerts") + if (alertCount > 0) " ($alertCount)" else "") }
                        }
                        if (selectedTab == AppTab.HOME) {
                            TextButton(onClick = {
                                if (user != null) showPublish = true else selectedTab = AppTab.PROFILE
                            }) { Text(uiString(R.string.publish_action)) }
                        }
                    }
                )
            },
            bottomBar = {
                if (!expandedNavigation) {
                    NavigationBar {
                        AppTab.entries.forEach { tab ->
                            NavigationBarItem(
                                modifier = Modifier.testTag("nav-" + tab.name),
                                selected = selectedTab == tab,
                                onClick = { navigate(tab) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (tab == AppTab.FAVORITES && alertCount > 0) {
                                                Badge { Text(if (alertCount > 99) "99+" else alertCount.toString()) }
                                            } else if (tab == AppTab.MESSAGES && unreadCount > 0) {
                                                Badge { Text(if (unreadCount > 99) "99+" else unreadCount.toString()) }
                                            }
                                        }
                                    ) {
                                        Icon(tab.icon, contentDescription = uiString(tab.labelRes))
                                    }
                                },
                                label = { Text(uiString(tab.labelRes), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                alwaysShowLabel = LocalDensity.current.fontScale < 1.3f
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier.fillMaxSize().padding(innerPadding).consumeWindowInsets(innerPadding).imePadding()
            ) {
                if (expandedNavigation) {
                    NavigationRail {
                        AppTab.entries.forEach { tab ->
                            NavigationRailItem(
                                modifier = Modifier.testTag("nav-" + tab.name),
                                selected = selectedTab == tab,
                                onClick = { navigate(tab) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (tab == AppTab.FAVORITES && alertCount > 0) {
                                                Badge { Text(if (alertCount > 99) "99+" else alertCount.toString()) }
                                            } else if (tab == AppTab.MESSAGES && unreadCount > 0) {
                                                Badge { Text(if (unreadCount > 99) "99+" else unreadCount.toString()) }
                                            }
                                        }
                                    ) {
                                        Icon(tab.icon, contentDescription = uiString(tab.labelRes))
                                    }
                                },
                                label = { Text(uiString(tab.labelRes), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                    }
                }

                Box(Modifier.weight(1f).fillMaxHeight()) {
                    key(user?.userId) { when (selectedTab) {
                        AppTab.HOME -> HomeScreen(
                            browse = home,
                            repository = repository,
                            user = user,
                            onSearchClick = { keyword ->
                                focusSearch = keyword.isBlank()
                                pendingSearchQuery = keyword
                                search.toTop.value++
                                selectedTab = AppTab.SEARCH
                            },
                            onLoginClick = { selectedTab = AppTab.PROFILE },
                            onContactSeller = { item ->
                                pendingChatItem = item
                                selectedTab = AppTab.MESSAGES
                            }
                        )
                        AppTab.SEARCH -> SearchScreen(
                            browse = search,
                            repository = repository,
                            user = user,
                            initialQuery = pendingSearchQuery,
                            requestInput = focusSearch,
                            onInputReady = { focusSearch = false },
                            onInitialQueryConsumed = { pendingSearchQuery = "" },
                            onContactSeller = { item ->
                                pendingChatItem = item
                                selectedTab = AppTab.MESSAGES
                            }
                        )
                        AppTab.FAVORITES -> FavoritesScreen(repository, user, state = favorites,
                            onSearch = { navigate(AppTab.SEARCH); search.toTop.value++; focusSearch = true },
                            onContactSeller = { item ->
                            pendingChatItem = item
                            selectedTab = AppTab.MESSAGES
                        })
                        AppTab.MESSAGES -> MessagesScreen(
                            inboxState = inboxState,
                            signIn = { navigate(AppTab.PROFILE); navScope.launch { profileScroll.scrollTo(0) } },
                            repository = repository,
                            user = user,
                            pendingItem = pendingChatItem,
                            onPendingHandled = { pendingChatItem = null },
                            onUnreadCountChanged = { unreadCount = it }
                        )
                        AppTab.PROFILE -> ProfileScreen(
                            pageScroll = profileScroll,
                            repository = repository,
                            user = user,
                            onUserChanged = {
                                if (it == null) unreadCount = 0
                            },
                            onMyItemsClick = { showMyItems = true },
                            onPublishClick = { showPublish = true }
                        )
                    }
                    }
                }
            }
        }
    }

    if (showPublish && user != null) {
        PublishScreen(repository = repository, onDismiss = { showPublish = false })
    }
    if (showMyItems && user != null) {
        MyItemsSheet(repository = repository, onDismiss = { showMyItems = false })
    }
}
