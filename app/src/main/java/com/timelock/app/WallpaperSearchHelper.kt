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
            val encoded = URLEncoder.encode(cleanQuery, "UTF-8")
            val apiUrl = "https://api.openverse.org/v1/images/?q=$encoded&page_size=15&mature=false"

            val conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("User-Agent", "SmartLockAndroid/1.0")
                connectTimeout = 8000
                readTimeout = 8000
            }

            val response = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val json = JSONObject(response)
            val results = json.optJSONArray("results") ?: return@runCatching emptyList()

            val items = mutableListOf<OnlineWallpaperItem>()
            for (i in 0 until results.length()) {
                val obj = results.optJSONObject(i) ?: continue
                val title = obj.optString("title", "Wallpaper").ifBlank { "Wallpaper" }
                val fullUrl = obj.optString("url", "")
                val thumbUrl = obj.optString("thumbnail", "").ifBlank { fullUrl }
                if (fullUrl.isNotBlank()) {
                    items.add(
                        OnlineWallpaperItem(
                            title = title,
                            thumbUrl = thumbUrl,
                            fullUrl = fullUrl
                        )
                    )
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
