package io.github.u0axuan.goofishlite.data.model

import org.json.JSONArray
import org.json.JSONObject
import java.net.URI

object ChatImages {
    fun allowed(value:String): Boolean = runCatching {
        val uri = URI(value)
        uri.scheme == "https" && uri.rawUserInfo == null && uri.port in listOf(-1,443) &&
            listOf("alicdn.com","goofish.com","tbcdn.cn").any { uri.host == it || uri.host?.endsWith(".$it") == true }
    }.getOrDefault(false)

    fun encode(url:String, width:Int, height:Int): JSONObject {
        require(allowed(url) && width > 0 && height > 0)
        val pic = JSONObject().put("type",0).put("url",url).put("width",width).put("height",height)
        return JSONObject().put("contentType",2).put("image",JSONObject().put("pics",JSONArray().put(pic)))
    }

    fun read(payload:JSONObject?):List<String> {
        val pics = payload?.optJSONObject("image")?.optJSONArray("pics") ?: return emptyList()
        return (0 until minOf(9,pics.length())).mapNotNull {
            pics.optJSONObject(it)?.optString("url")?.takeIf(::allowed)
        }
    }
}
