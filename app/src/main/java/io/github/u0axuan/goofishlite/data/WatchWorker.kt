package io.github.u0axuan.goofishlite.data

import android.app.*
import android.content.Context
import android.content.Intent
import androidx.work.*
import io.github.u0axuan.goofishlite.MainActivity
import io.github.u0axuan.goofishlite.data.model.*
import io.github.u0axuan.goofishlite.data.storage.*
import io.github.u0axuan.goofishlite.data.network.GoofishApi
import java.util.concurrent.TimeUnit

class WatchWorker(context:Context, params:WorkerParameters):CoroutineWorker(context,params) {
    companion object {
        private const val NAME = "watch-refresh"
        private fun prefs(c:Context) = c.getSharedPreferences(NAME,0)
        fun enabled(c:Context, account:String) = account.isNotBlank() && prefs(c).getString("account","") == account
        const val TARGET = "listingAlert"
        fun monitoring(c: Context, account: String) = enabled(c, account) && prefs(c).getBoolean("monitor", false)
        @Synchronized fun monitor(c: Context, account: String, value: Boolean) {
            if (enabled(c, account)) prefs(c).edit().putBoolean("monitor", value).apply()
        }
        @Synchronized fun schedule(c:Context, account:String) {
            prefs(c).edit().clear().putString("account",account).apply()
            val work = WorkManager.getInstance(c)
            if (account.isEmpty()) {
                work.cancelUniqueWork(NAME)
                c.getSystemService(NotificationManager::class.java).cancel(701)
                return
            }
            val task = PeriodicWorkRequestBuilder<WatchWorker>(1,TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
            work.enqueueUniquePeriodicWork(NAME,ExistingPeriodicWorkPolicy.UPDATE,task)
        }
    }

    override suspend fun doWork():Result {
        val c = applicationContext
        val account = prefs(c).getString("account","").orEmpty()
        if (account.isBlank()) return Result.success()
        val manager = c.getSystemService(NotificationManager::class.java)
        if (!manager.areNotificationsEnabled()) return Result.success()
        try {
            val local = LocalDataStore(c)
            val api = GoofishApi()
            api.updateCookieHeader(SecureCookieStore(c).read() ?: return Result.success())
            if (api.myUserId() != account || !enabled(c,account)) return Result.success()
            val batch = mutableListOf<ListingAlert>()
            val english = c.getSharedPreferences("settings",0).getBoolean("english",false)
            val favorites = if (monitoring(c, account)) local.favorites() else emptyList()
            if (favorites.isNotEmpty()) {
                val index = prefs(c).getInt("cursor", 0) % favorites.size
                val saved = favorites[index]
                prefs(c).edit().putInt("cursor", index + 1).apply()
                // Do not mistake the API's fallback price for a fresh quote.
                val detail = api.getItemDetail(saved.copy(price = ""))
                val now = listingCents(detail.item.price)
                synchronized(Companion) {
                    if (now != null && !isStopped && monitoring(c, account) && local.isFavorite(saved.id)) {
                        val old = local.savedPrices()[saved.id]?.latest ?: listingCents(saved.price)
                        local.observePrice(detail.item, detail.sku)
                        if (old != null && old > now) batch.add(ListingAlert(detail.item, "", old - now))
                    }
                }
            }
            fun publish() = synchronized(Companion) {
                if (isStopped || !enabled(c, account)) return@synchronized
                val alerts = batch.filter { it.drop == 0L || monitoring(c, account) }.distinctBy { it.item.id }
                if (alerts.isEmpty()) return@synchronized
                AlertStore(c, account).add(alerts)
                manager.createNotificationChannel(NotificationChannel(NAME,if (english) "Alerts" else "商品提醒",NotificationManager.IMPORTANCE_DEFAULT))
                val action = PendingIntent.getActivity(c,701,Intent(c,MainActivity::class.java)
                    .putExtra(TARGET, alerts.singleOrNull()?.token ?: "all")
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
                val message = if (english) "Listing alerts: ${alerts.size}" else "收到 ${alerts.size} 条商品提醒"
                manager.notify(701,Notification.Builder(c,NAME).setSmallIcon(android.R.drawable.ic_menu_search)
                    .setContentTitle("Goofish Lite").setContentText(message)
                    .setContentIntent(action).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).build())
            }
            val plans = local.plans()
            if (plans.isEmpty()) { publish(); return Result.success() }
            val index = prefs(c).getInt("next",0) % plans.size
            val w = plans[index]
            val rows = try {
                api.search(w.query,1,w.sort,w.order,w.low,w.high,w.days,w.quick).items
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { publish(); return Result.success() }
            val visible = discover(rows,local.qualityFilter.value,w.query,w.lens,local.viewedItems().map { it.id }.toSet())
            synchronized(Companion) {
                if (!enabled(c,account) || isStopped) return Result.success()
                if (w in local.plans()) {
                    val ids = visible.shown.map { it.id }.toSet()
                    val key = "background:"+w.encode()
                    val known = prefs(c).getStringSet(key, null).orEmpty() + local.seen(w)
                    batch += visible.shown.filter { it.id !in known }.map { ListingAlert(it,w.query,0) }
                    prefs(c).edit().putInt("next",index+1).putStringSet(key,(ids+known).take(500).toSet()).apply()
                }
                publish()
            }
        } catch (e:kotlinx.coroutines.CancellationException) { throw e }
        catch (_:Exception) { return Result.success() }
        return Result.success()
    }
}
