package io.github.u0axuan.goofishlite.data.model

import org.json.JSONArray
import org.json.JSONObject

data class Lens(val must:String="", val exclude:String="", val city:String="", val unread:Boolean=false, val verified:Boolean=false)
data class Results(val shown:List<GoofishItem>, val folded:Map<String,String>)
private val space = Regex("[，,\\s]+")
private fun words(s:String) = s.lowercase().split(space).filter { it.isNotBlank() }
private val parts = listOf("手机壳","保护壳","保护膜","包装盒","空盒","散热器","转接线","展示机模","维修服务","租赁服务")
private val machines = listOf("手机","iphone","小米","红米","显卡","笔记本","ipad","相机","耳机","电脑","switch","rtx")
fun discover(rows:List<GoofishItem>, q:QualityFilter, query:String, lens:Lens, viewed:Set<String>, prices:Map<String,Long> = emptyMap()):Results {
    val must = words(lens.must)
    val exclude = words(lens.exclude)
    val clean = q.enabled && q.clean
    val matchParts = clean && machines.any { query.contains(it,true) } && parts.none { query.contains(it) }
    val sellers = if (clean) rows.groupingBy { it.sellerId }.eachCount() else emptyMap()
    val seen = hashSetOf<String>()
    val hidden = linkedMapOf<String,String>()
    val visible = rows.filter { item ->
        val title = item.title.lowercase()
        val key = title.replace(space,"") + "|" + item.imageUrl.substringBefore('?')
        val reason = when {
            q.hides(item) -> if ("item:"+item.id in q.blocked || "seller:"+item.sellerId in q.blocked) "已屏蔽" else "内容过滤"
            must.any { it !in title } -> "缺少必含词"
            exclude.any { it in title } -> "命中排除词"
            lens.unread && item.id in viewed -> "已浏览"
            matchParts && parts.any { title.startsWith(it) || title.endsWith(it) || title.contains("仅售"+it) } -> "疑似配件或服务"
            clean && listOf("批发价","大量现货","全国招商","一件代发","长期供货","批量出货","专业回收","出租不卖").any { it in title } -> "疑似商家或服务"
            clean && item.sellerId.isNotBlank() && (sellers[item.sellerId] ?: 0) >= 4 &&
                listOf("库存充足","多台可选","全新未拆批发").any { it in title } -> "疑似批量销售"
            clean && item.imageUrl.isNotBlank() && !seen.add(key) -> "重复图文"
            else -> null
        }
        if (reason != null) hidden[item.id] = reason
        reason == null
    }
    val sorted = if (lens.city.isBlank() && !lens.verified) visible else visible.sortedWith(
        compareBy<GoofishItem> { !it.location.contains(lens.city.trim(),true) }
            .thenBy { if (lens.verified) prices[it.id] ?: Long.MAX_VALUE else 0L })
    return Results(sorted,hidden)
}

data class Watch(val query:String, val lens:Lens, val low:String, val high:String, val days:String,
                 val quick:Set<String>, val sort:String, val order:String) {
    fun encode():String = JSONArray(listOf(query,lens.must,lens.exclude,lens.city,lens.unread,lens.verified,low,high,days,quick.sorted().joinToString(","),sort,order)).toString()
    companion object {
        fun decode(raw:String):Watch {
            val a = JSONArray(raw)
            return Watch(a.getString(0),Lens(a.getString(1),a.getString(2),a.getString(3),a.getBoolean(4),a.getBoolean(5)),
                a.getString(6),a.getString(7),a.getString(8),a.getString(9).split(",").filter { it.isNotBlank() }.toSet(),a.getString(10),a.getString(11))
        }
    }
}

fun listingCents(text:String):Long? = runCatching {
    text.trim().removePrefix("¥").removePrefix("￥").trim().toBigDecimal().movePointRight(2).longValueExact()
}.getOrNull()?.takeIf { it > 0 }
