package io.github.u0axuan.goofishlite.data

import android.content.Context
import io.github.u0axuan.goofishlite.data.model.GoofishItem
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class ListingAlert(val item: GoofishItem, val source: String, val drop: Long,
                        val time: Long = System.currentTimeMillis(), val token: String = UUID.randomUUID().toString())

class AlertStore(context: Context, private val account: String) {
    private val prefs = context.getSharedPreferences("watch-refresh", 0)
    private fun active() = account.isNotBlank() && prefs.getString("account", "") == account
    fun entries(): List<ListingAlert> {
        if (!active()) return emptyList()
        return runCatching {
            val data = JSONArray(prefs.getString("inbox", "[]"))
            List(data.length()) { i ->
                val row = data.getJSONObject(i)
                ListingAlert(GoofishItem(row.getString("id"), row.getString("title"), row.getString("price"),
                    row.optString("image"), multiSkuHint = row.optBoolean("multi")),
                    row.getString("source"), row.getLong("drop"), row.getLong("time"), row.getString("token"))
            }
        }.getOrDefault(emptyList())
    }

    fun add(batch: List<ListingAlert>) = synchronized(WatchWorker.Companion) {
        if (!active()) return@synchronized
        val rows = JSONArray()
        (batch + entries()).distinctBy { it.item.id }.take(100).forEach { alert ->
            val item = alert.item
            rows.put(JSONObject().put("id", item.id).put("title", item.title).put("price", item.price)
                .put("image", item.imageUrl).put("multi", item.multiSkuHint).put("source", alert.source)
                .put("drop", alert.drop).put("time", alert.time).put("token", alert.token))
        }
        prefs.edit().putString("inbox", rows.toString()).apply()
    }

    fun clear() = synchronized(WatchWorker.Companion) {
        if (active()) prefs.edit().remove("inbox").apply()
    }
}
