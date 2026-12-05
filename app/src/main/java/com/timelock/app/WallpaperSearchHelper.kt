package com.timelock.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class OnlineWallpaperItem(
    val title: String,
    val thumbUrl: String,
    val fullUrl: String
)

object WallpaperSearchHelper {

    suspend fun searchWallpapers(query: String): Result<List<OnlineWallpaperItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanQuery = query.trim().ifBlank { "nature" }
            val encoded = URLEncoder.encode("$cleanQuery wallpaper", "UTF-8")
            val apiUrl = "https://commons.wikimedia.org/w/api.php" +
                "?action=query&generator=search&gsrsearch=$encoded" +
                "&gsrnamespace=6&gsrlimit=12&prop=imageinfo" +
                "&iiprop=url&iiurlwidth=900&format=json"

            val conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("User-Agent", "SmartLockAndroid/1.0 (https://github.com)")
                connectTimeout = 8000
                readTimeout = 8000
            }

            val response = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val json = JSONObject(response)
            val pages = json.optJSONObject("query")?.optJSONObject("pages")
                ?: return@runCatching emptyList()

            val items = mutableListOf<OnlineWallpaperItem>()
            val keys = pages.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val page = pages.optJSONObject(key) ?: continue
                val title = page.optString("title", "Wallpaper").removePrefix("File:")
                val infoArray = page.optJSONArray("imageinfo") ?: continue
                val info = infoArray.optJSONObject(0) ?: continue
                val fullUrl = info.optString("thumburl").ifBlank { info.optString("url") }
                val lower = fullUrl.lowercase()
                if (fullUrl.isNotBlank() &&
                    (lower.contains(".jpg") || lower.contains(".jpeg") || lower.contains(".png") || lower.contains(".webp"))
                ) {
                    items.add(OnlineWallpaperItem(title = title, thumbUrl = fullUrl, fullUrl = fullUrl))
                }
            }
            items
        }
    }

    suspend fun loadBitmap(url: String): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("User-Agent", "SmartLockAndroid/1.0")
                connectTimeout = 8000
                readTimeout = 8000
            }
            conn.inputStream.use { stream ->
                BitmapFactory.decodeStream(stream)
            }.also {
                conn.disconnect()
            }
        }.getOrNull()
    }
}
