package io.github.u0axuan.goofishlite.data.repository

import android.content.Context
import android.os.SystemClock
import io.github.u0axuan.goofishlite.data.im.GoofishImService
import io.github.u0axuan.goofishlite.data.model.UserProfile
import io.github.u0axuan.goofishlite.data.network.GoofishApi
import io.github.u0axuan.goofishlite.data.network.GoofishApiException
import io.github.u0axuan.goofishlite.data.protocol.CookieParser
import io.github.u0axuan.goofishlite.data.protocol.SessionFailure
import io.github.u0axuan.goofishlite.data.storage.LocalDataStore
import io.github.u0axuan.goofishlite.data.storage.SecureCookieStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class GoofishRepository(context: Context) {
    private val appContext = context.applicationContext
    private val times = context.getSharedPreferences("session_times", 0)
    private val _verified = MutableStateFlow(times.getLong("verified", 0L))
    val verified = _verified.asStateFlow()
    private val _signedIn = MutableStateFlow(times.getLong("login", 0L))
    val signedIn = _signedIn.asStateFlow()
    private fun record(newLogin: Boolean) {
        val now = System.currentTimeMillis()
        val edit = times.edit().putLong("verified", now)
        _verified.value = now
        if (newLogin) {
            _signedIn.value = now
            edit.putLong("login", now)
        }
        edit.apply()
    }
    private val store = SecureCookieStore(context.applicationContext)
    private val sessionLock = Mutex()
    private val stateLock = Any()
    @Volatile private var expired = false
    private val _user = MutableStateFlow<UserProfile?>(null)
    val user = _user.asStateFlow()
    private val _sessionStatus = MutableStateFlow("正在恢复登录状态…")
    val sessionStatus = _sessionStatus.asStateFlow()
    @Volatile private var activeId = ""
    @Volatile private var loginInProgress = false
    @Volatile private var generation = 0L
    @Volatile private var initialized = false
    private var lastCheck = 0L
    @Volatile private var storageFailed = false

    val api = GoofishApi { header ->
        val id = CookieParser.parse(header)["unb"].orEmpty()
        if (activeId.isNotBlank() && id == activeId && !loginInProgress &&
            CookieParser.mtopToken(header).isNotBlank()) {
            try {
                store.save(header)
                storageFailed = false
            } catch (_: Exception) {
                storageFailed = true
                _sessionStatus.value = "凭证更新未能保存，请稍后重新验证。"
            }
        }
    }
    val im = GoofishImService(api)
    val local = LocalDataStore(context.applicationContext)

    suspend fun restoreSession(force: Boolean = false): UserProfile? = withContext(Dispatchers.IO) {
        sessionLock.withLock {
            if (loginInProgress || expired) return@withLock _user.value
            val epoch = generation
            val now = SystemClock.elapsedRealtime()
            if (!force && initialized && now - lastCheck < 30_000L) return@withLock _user.value
            lastCheck = now
            try {
                if (!initialized || (force && api.currentCookieHeader().isBlank())) {
                    val stored = store.read()
                    synchronized(stateLock) {
                        if (epoch != generation || loginInProgress) return@withLock _user.value
                        initialized = true
                        if (stored.isNullOrBlank()) {
                            _sessionStatus.value = "尚未登录"
                            return@withLock null
                        }
                        api.updateCookieHeader(stored)
                        activeId = CookieParser.parse(stored)["unb"].orEmpty()
                        if (activeId.isNotBlank() && _user.value == null) _user.value = UserProfile(userId = activeId, nickname = "闲鱼账号（验证中）")
                    }
                }
                if (api.currentCookieHeader().isBlank()) return@withLock _user.value
                _sessionStatus.value = "正在验证闲鱼会话…"
                val profile = api.getCurrentUser()
                synchronized(stateLock) {
                    if (epoch != generation || loginInProgress) return@withLock _user.value
                    if (profile.userId.isBlank() || api.myUserId().isBlank()) throw GoofishApiException("账号信息不完整，请稍后验证。")
                    activeId = api.myUserId()
                    record(false)
                    _user.value = profile
                    try { api.withCookieSnapshot { store.save(it) }; storageFailed = false }
                    catch (_: Exception) { storageFailed = true }
                    _sessionStatus.value = if (storageFailed) "会话有效，但凭证保存失败。" else "会话有效 · 已验证"
                    profile
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                synchronized(stateLock) {
                    if (epoch != generation || loginInProgress) return@withLock _user.value
                    if (e is GoofishApiException && e.failure == SessionFailure.EXPIRED) {
                        expired = true
                        io.github.u0axuan.goofishlite.data.WatchWorker.schedule(appContext,"")
                        activeId = ""
                        im.disconnect()
                        _user.value = null
                        _sessionStatus.value = "闲鱼确认会话过期，请重新扫码授权。"
                    } else {
                        if (_user.value == null && activeId.isNotBlank())
                            _user.value = UserProfile(userId = activeId, nickname = "闲鱼账号（待验证）")
                        _sessionStatus.value = when ((e as? GoofishApiException)?.failure) {
                            SessionFailure.VERIFICATION -> "该接口要求验证；若官方 App 无提示，请稍后重试。凭证已保留。"
                            SessionFailure.RESTRICTED -> "第三方接口暂受限（RGV587），不代表官方 App 需要验证。凭证已保留。"
                            SessionFailure.TOKEN -> "接口令牌暂不可用；凭证已保留，请稍后验证。"
                            else -> "暂时无法验证会话；不会因临时异常清除凭证。"
                        }
                    }
                    _user.value
                }
            }
        }
    }

    fun beginLogin() = synchronized(stateLock) {
        io.github.u0axuan.goofishlite.data.WatchWorker.schedule(appContext,"")
        expired = false
        if (!loginInProgress) {
            generation++
            activeId = ""
            loginInProgress = true
            im.disconnect()
            api.clearCookies()
        }
    }

    fun cancelLogin() = synchronized(stateLock) {
        if (loginInProgress) {
            generation++
            loginInProgress = false
            api.clearCookies()
            initialized = false
        }
    }

    suspend fun completeLogin(): UserProfile = withContext(Dispatchers.IO) {
        sessionLock.withLock {
            val epoch = generation
            val profile = api.getCurrentUser()
            synchronized(stateLock) {
                check(epoch == generation && loginInProgress) { "登录已取消，请重新扫码。" }
                val cookie = api.currentCookieHeader()
                val id = api.myUserId()
                check(cookie.isNotBlank() && id.isNotBlank()) { "登录接口没有返回有效会话，请重新扫码。" }
                api.withCookieSnapshot { current ->
                    store.save(current)
                    activeId = id
                    loginInProgress = false
                }
                initialized = true
                lastCheck = SystemClock.elapsedRealtime()
                storageFailed = false
                record(true)
                _user.value = profile
                _sessionStatus.value = "会话有效 · 已验证"
                profile
            }
        }
    }

    fun logout() = synchronized(stateLock) {
        io.github.u0axuan.goofishlite.data.WatchWorker.schedule(appContext,"")
        generation++
        activeId = ""
        loginInProgress = false
        initialized = true
        im.disconnect()
        api.clearCookies()
        store.clear()
        times.edit().clear().apply()
        _signedIn.value = 0L
        _verified.value = 0L
        _user.value = null
        _sessionStatus.value = "已主动退出登录"
    }
}
