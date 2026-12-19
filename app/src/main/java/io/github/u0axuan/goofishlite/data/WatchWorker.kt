package io.github.u0axuan.goofishlite.data

import android.app.*
import android.content.Context
import android.content.Intent
import androidx.work.*
import io.github.u0axuan.goofishlite.MainActivity
import io.github.u0axuan.goofishlite.data.model.discover
import io.github.u0axuan.goofishlite.data.storage.*
import io.github.u0axuan.goofishlite.data.network.GoofishApi
import java.util.concurrent.TimeUnit

class WatchWorker(context:Context, params:WorkerParameters):CoroutineWorker(context,params) {
    companion object {
        private const val NAME = "watch-refresh"
        private fun prefs(c:Context) = c.getSharedPreferences(NAME,0)
        fun enabled(c:Context, account:String) = account.isNotBlank() && prefs(c).getString("account","") == account
        fun schedule(c:Context, account:String) {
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
            val plans = local.plans()
            if (plans.isEmpty()) return Result.success()
            val api = GoofishApi()
            api.updateCookieHeader(SecureCookieStore(c).read() ?: return Result.success())
            if (api.myUserId() != account || !enabled(c,account)) return Result.success()
            val index = prefs(c).getInt("next",0) % plans.size
            val w = plans[index]
            val rows = api.search(w.query,1,w.sort,w.order,w.low,w.high,w.days,w.quick).items
            if (!enabled(c,account) || w !in local.plans() || isStopped) return Result.success()
            val visible = discover(rows,local.qualityFilter.value,w.query,w.lens,local.viewedItems().map { it.id }.toSet())
            val ids = visible.shown.map { it.id }.toSet()
            val key = "background:"+w.encode()
            if (!enabled(c,account)) return Result.success()
            val known = prefs(c).getStringSet(key, null).orEmpty() + local.seen(w)
            val count = (ids-known).size
            if (count > 0 && enabled(c,account)) {
                manager.createNotificationChannel(NotificationChannel(NAME,"搜索订阅",NotificationManager.IMPORTANCE_DEFAULT))
                val action = PendingIntent.getActivity(c,701,Intent(c,MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)
                manager.notify(701,Notification.Builder(c,NAME).setSmallIcon(android.R.drawable.ic_menu_search)
                    .setContentTitle("Goofish Lite").setContentText("订阅有 "+count+" 件新商品，请在搜索页查看")
                    .setContentIntent(action).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).build())
            }
            prefs(c).edit().putInt("next",index+1).putStringSet(key,(ids+known).take(500).toSet()).apply()
        } catch (e:kotlinx.coroutines.CancellationException) { throw e }
        catch (_:Exception) { return Result.success() }
        return Result.success()
    }
}
