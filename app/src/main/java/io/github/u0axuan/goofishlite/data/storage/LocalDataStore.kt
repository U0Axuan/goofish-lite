package io.github.u0axuan.goofishlite.data.storage
import io.github.u0axuan.goofishlite.data.model.*
import io.github.u0axuan.goofishlite.data.model.QualityFilter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

import android.content.Context
import io.github.u0axuan.goofishlite.data.model.GoofishItem
import org.json.JSONArray
import org.json.JSONObject

/** Lightweight local-only storage for saved items and recent searches. */
class LocalDataStore(context: Context) {
    private val backgrounds = context.getSharedPreferences("watch-refresh",0)
    private val preferences = context.getSharedPreferences("local_data", Context.MODE_PRIVATE)
    private val lock get() = Companion
    private val _qualityFilter = MutableStateFlow(QualityFilter(
        clean = preferences.getBoolean("clean",false),
        hideOffers = preferences.getBoolean("offers", false),
        blocked = preferences.getStringSet("blocked", emptySet()).orEmpty().toSet(),
        enabled = preferences.getBoolean("quality_enabled", true),
        suspicious = preferences.getBoolean("quality_suspicious", true),
        missingImage = preferences.getBoolean("quality_image", false),
        invalidPrice = preferences.getBoolean("quality_price", false),
        hideMultiSku = preferences.getBoolean("quality_multi_sku", false),
        keywords = preferences.getString("quality_keywords", "").orEmpty().lines().filter { it.isNotBlank() }
    ))
    val qualityFilter = _qualityFilter.asStateFlow()
    fun setQualityFilter(value: QualityFilter) {
        preferences.edit().putBoolean("quality_enabled", value.enabled)
            .putBoolean("clean",value.clean).putBoolean("offers", value.hideOffers).putStringSet("blocked", value.blocked)
            .putBoolean("quality_suspicious", value.suspicious)
            .putBoolean("quality_image", value.missingImage)
            .putBoolean("quality_price", value.invalidPrice)
            .putBoolean("quality_multi_sku",value.hideMultiSku)
            .putString("quality_keywords", value.keywords.joinToString("\n")).apply()
        _qualityFilter.value = value
    }

    fun chatFlags(account:String, kind:String) = preferences.getStringSet("chat:$account:$kind",emptySet()).orEmpty().toSet()
    fun setChatFlags(account:String,kind:String,ids:Set<String>) {
        preferences.edit().putStringSet("chat:$account:$kind",ids).apply()
    }
    fun plans():List<Watch> = preferences.getStringSet("watches", emptySet()).orEmpty()
        .mapNotNull { runCatching { Watch.decode(it) }.getOrNull() }.sortedBy { it.query }
    fun savePlan(plan:Watch, ids:Set<String>) {
        val key = plan.encode()
        val keys = preferences.getStringSet("watches",emptySet()).orEmpty() + key
        preferences.edit().putStringSet("watches",keys).putStringSet("seen:"+key, ids.take(500).toSet()).apply()
    }
    fun removePlan(plan:Watch) {
        backgrounds.edit().remove("background:"+plan.encode()).apply()
        val key = plan.encode()
        preferences.edit().putStringSet("watches",preferences.getStringSet("watches",emptySet()).orEmpty()-key)
            .remove("seen:"+key).apply()
    }
    fun seen(w:Watch) = preferences.getStringSet("seen:"+w.encode(),emptySet()).orEmpty().toSet()
    fun refreshPlan(plan:Watch, ids:Set<String>):Set<String> {
        val key = "seen:"+plan.encode()
        val old = preferences.getStringSet(key,null) ?: return emptySet()
        preferences.edit().putStringSet(key,(ids+old).take(500).toSet()).apply()
        return ids-old
    }
    private fun prices() = runCatching { JSONObject(preferences.getString("quotes","{}") ?: "{}") }.getOrDefault(JSONObject())
    fun observePrice(item:GoofishItem, sku:SkuSummary) = synchronized(lock) {
        val data = prices()
        val row = data.optJSONObject(item.id) ?: JSONObject()
        val latest = listingCents(item.price)
        // An unavailable price must not renew an older observation.
        if (!row.has("priceAt")) row.put("priceAt", row.optLong("at"))
        if (latest != null) row.put("priceAt", System.currentTimeMillis())
        if (latest != null && latest != row.optLong("now")) {
            row.put("was",row.optLong("now")).put("now",latest)
        }
        row.put("at",System.currentTimeMillis())
        row.put("range",sku.priceRange ?: "")
        row.put("min",if (sku.priceRange == null) 0L else sku.rows.filter { it.quantity != 0 }.mapNotNull { it.cents }.minOrNull() ?: 0L)
        data.put(item.id,row)
        if (data.length() > 400) data.keys().asSequence().minByOrNull { data.optJSONObject(it)?.optLong("at") ?: 0L }?.let { data.remove(it) }
        preferences.edit().putString("quotes",data.toString()).apply()
    }
    fun savedPrices(): Map<String, SavedPrice> {
        val data = prices()
        return data.keys().asSequence().mapNotNull { id ->
            val row = data.optJSONObject(id) ?: return@mapNotNull null
            val latest = row.optLong("now")
            if (latest <= 0) null else id to SavedPrice(
                row.optLong("was"), latest, row.optLong("priceAt", row.optLong("at"))
            )
        }.toMap()
    }

    fun verified():Map<String,Long> {
        val data = prices()
        return data.keys().asSequence().mapNotNull { id ->
            val row = data.optJSONObject(id) ?: return@mapNotNull null
            val min = row.optLong("min")
            if (min > 0 && System.currentTimeMillis()-row.optLong("at") in 0L..86400000L) id to min else null
        }.toMap()
    }
    fun quote(id:String):String {
        val row = prices().optJSONObject(id) ?: return ""
        val was = row.optLong("was")
        val now = row.optLong("now")
        val range = row.optString("range")
        return listOfNotNull(if (range.isNotBlank()) "规格记录 "+range else null,
            if (was > 0 && now > 0) "挂牌 "+formatCents(was)+" → "+formatCents(now) else null,
            java.text.SimpleDateFormat("MM-dd HH:mm",java.util.Locale.CHINA).format(java.util.Date(row.optLong("at")))).joinToString(" · ")
    }

    fun favorites(): List<GoofishItem> = synchronized(lock) {
        readItems(KEY_FAVORITES)
    }

    fun isFavorite(itemId: String): Boolean = synchronized(lock) {
        readItems(KEY_FAVORITES).any { it.id == itemId }
    }

    /** Returns true when the item is saved after this operation. */
    fun toggleFavorite(item: GoofishItem): Boolean = synchronized(lock) {
        val current = readItems(KEY_FAVORITES).toMutableList()
        val exists = current.any { it.id == item.id }
        if (exists) current.removeAll { it.id == item.id } else current.add(0, item)
        writeItems(KEY_FAVORITES, current.take(MAX_FAVORITES))
        !exists
    }

    fun restoreFavorite(item: GoofishItem, position: Int) = synchronized(lock) {
        val items = readItems(KEY_FAVORITES).toMutableList()
        if (items.none { it.id == item.id } && items.size < MAX_FAVORITES) {
            items.add(position.coerceIn(0, items.size), item)
            writeItems(KEY_FAVORITES, items)
        }
    }

    fun addViewedItem(item: GoofishItem) = synchronized(lock) {
        val current = readItems(KEY_VIEWED).filterNot { it.id == item.id }.toMutableList()
        current.add(0, item.copy(viewedAt = System.currentTimeMillis()))
        writeItems(KEY_VIEWED, current.take(MAX_VIEWED))
    }

    fun removeLocal(ids: Set<String>, history: Boolean) = synchronized(lock) {
        val key = if (history) KEY_VIEWED else KEY_FAVORITES
        writeItems(key, readItems(key).filterNot { it.id in ids })
    }

    fun viewedItems(): List<GoofishItem> = synchronized(lock) {
        readItems(KEY_VIEWED)
    }

    fun addSearchHistory(keyword: String) = synchronized(lock) {
        val value = keyword.trim()
        if (value.isBlank()) return@synchronized
        val current = searchHistory().filterNot { it.equals(value, ignoreCase = true) }.toMutableList()
        current.add(0, value)
        preferences.edit().putString(KEY_SEARCHES, JSONArray(current.take(MAX_SEARCHES)).toString()).apply()
    }

    fun removeSearchHistory(keyword: String) = synchronized(lock) {
        val current = searchHistory().filterNot { it.equals(keyword, ignoreCase = true) }
        preferences.edit().putString(KEY_SEARCHES, JSONArray(current).toString()).apply()
    }
    fun clearSearchHistory() = synchronized(lock) {
        preferences.edit().remove(KEY_SEARCHES).apply()
    }

    fun savePublishDraft(
        title: String,
        description: String,
        price: String,
        originalPrice: String,
        freeShipping: Boolean,
        pickupOnly: Boolean
    ) = synchronized(lock) {
        val draft = JSONObject()
            .put("title", title)
            .put("description", description)
            .put("price", price)
            .put("originalPrice", originalPrice)
            .put("freeShipping", freeShipping)
            .put("pickupOnly", pickupOnly)
        preferences.edit().putString(KEY_PUBLISH_DRAFT, draft.toString()).apply()
    }

    fun publishDraft(): JSONObject = synchronized(lock) {
        val raw = preferences.getString(KEY_PUBLISH_DRAFT, null) ?: return@synchronized JSONObject()
        runCatching { JSONObject(raw) }.getOrDefault(JSONObject())
    }

    fun clearPublishDraft() = synchronized(lock) {
        preferences.edit().remove(KEY_PUBLISH_DRAFT).apply()
    }

    fun searchHistory(): List<String> = synchronized(lock) {
        val raw = preferences.getString(KEY_SEARCHES, null) ?: return@synchronized emptyList()
        runCatching {
            val array = JSONArray(raw)
            buildList { for (i in 0 until array.length()) array.optString(i).takeIf { it.isNotBlank() }?.let(::add) }
        }.getOrDefault(emptyList())
    }

    private fun readItems(key: String): List<GoofishItem> {
        val raw = preferences.getString(key, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val id = item.optString("id")
                    if (id.isBlank()) continue
                    add(
                        GoofishItem(
                            id = id,
                            viewedAt = item.optLong("viewedAt"),
                            title = item.optString("title"),
                            price = item.optString("price"),
                            imageUrl = item.optString("imageUrl"),
                            sellerName = item.optString("sellerName"),
                            sellerId = item.optString("sellerId"),
                            location = item.optString("location"),
                            wantCount = item.optString("wantCount"),
                            itemUrl = item.optString("itemUrl"),
                            itemStatus = if (item.has("itemStatus") && !item.isNull("itemStatus")) item.optInt("itemStatus") else null,
                            originalPrice = item.optString("originalPrice"),
                            sellerAvatar = item.optString("sellerAvatar"),
                            multiSkuHint = item.optBoolean("multiSkuHint",false)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeItems(key: String, items: List<GoofishItem>) {
        val array = JSONArray()
        items.forEach { item ->
            array.put(
                JSONObject()
                    .put("id", item.id)
                    .put("viewedAt",item.viewedAt)
                    .put("title", item.title)
                    .put("price", item.price)
                    .put("imageUrl", item.imageUrl)
                    .put("sellerName", item.sellerName)
                    .put("sellerId", item.sellerId)
                    .put("location", item.location)
                    .put("wantCount", item.wantCount)
                    .put("itemUrl", item.itemUrl)
                    .put("itemStatus", item.itemStatus ?: JSONObject.NULL)
                    .put("originalPrice", item.originalPrice)
                    .put("sellerAvatar", item.sellerAvatar)
                    .put("multiSkuHint", item.multiSkuHint)
            )
        }
        preferences.edit().putString(key, array.toString()).apply()
    }

    companion object {
        private const val KEY_FAVORITES = "favorites"
        private const val KEY_VIEWED = "viewed_items"
        private const val KEY_SEARCHES = "search_history"
        private const val KEY_PUBLISH_DRAFT = "publish_draft"
        private const val MAX_FAVORITES = 300
        private const val MAX_VIEWED = 50
        private const val MAX_SEARCHES = 12
    }
}
