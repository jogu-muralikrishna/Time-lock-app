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
            val cleanQuery = query.trim().ifBlank { "wallpaper" }
            val encoded = URLEncoder.encode(cleanQuery, "UTF-8")

            // Prefer vertical mobile-friendly top wallpapers first
            val portraitUrl = "https://wallhaven.cc/api/v1/search?q=$encoded&purity=100&categories=100&ratios=9x16,10x16,9x18,3x4&sorting=toplist&topRange=1y"
            val portraitList = fetchWallhavenList(portraitUrl)
            if (portraitList.isNotEmpty()) return@runCatching portraitList

            // Fallback to general top-favorited wallpapers if no portrait match
            val fallbackUrl = "https://wallhaven.cc/api/v1/search?q=$encoded&purity=100&categories=100&sorting=favorites&order=desc"
            fetchWallhavenList(fallbackUrl)
        }
    }

    private fun fetchWallhavenList(apiUrl: String): List<OnlineWallpaperItem> {
        val conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("User-Agent", "SmartLockAndroid/1.0")
            connectTimeout = 8000
            readTimeout = 8000
        }

        if (conn.responseCode !in 200..299) {
            val code = conn.responseCode
            conn.disconnect()
            throw IllegalStateException("Search error (HTTP $code)")
        }

        val response = conn.inputStream.bufferedReader().use { it.readText() }
        conn.disconnect()

        val json = JSONObject(response)
        val data = json.optJSONArray("data") ?: return emptyList()

        val items = mutableListOf<OnlineWallpaperItem>()
        for (i in 0 until data.length()) {
            val obj = data.optJSONObject(i) ?: continue
            val id = obj.optString("id", "Wallpaper")
            val thumbs = obj.optJSONObject("thumbs")
            val thumbUrl = thumbs?.optString("small").orEmpty()
            val fullUrl = thumbs?.optString("large").orEmpty()
                .ifBlank { obj.optString("path", "") }
            if (fullUrl.isNotBlank()) {
                items.add(
                    OnlineWallpaperItem(
                        title = id,
                        thumbUrl = thumbUrl.ifBlank { fullUrl },
                        fullUrl = fullUrl
                    )
                )
            }
        }
        return items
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
