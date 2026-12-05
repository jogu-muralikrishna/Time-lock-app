package com.timelock.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateInfo(
    val updatedAt: String,
    val downloadUrl: String
)

object UpdateHelper {

    private const val GITHUB_LATEST_RELEASE_API =
        "https://api.github.com/repos/jogu-muralikrishna/Time-lock-app/releases/latest"

    suspend fun checkForUpdate(context: Context): AppUpdateInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(GITHUB_LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "SmartLockAndroid/1.0")
                connectTimeout = 6000
                readTimeout = 6000
            }
            if (conn.responseCode !in 200..299) {
                conn.disconnect()
                return@runCatching null
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val json = JSONObject(body)
            val assets = json.optJSONArray("assets") ?: return@runCatching null
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "")
                if (name.equals("app-release.apk", ignoreCase = true)) {
                    val updatedAt = asset.optString("updated_at", json.optString("published_at", ""))
                    val url = asset.optString("browser_download_url", "")
                    if (url.isNotBlank() && updatedAt.isNotBlank()) {
                        val prefs = VaultPreferences(context)
                        val seen = prefs.lastSeenReleaseDate
                        if (seen.isBlank()) {
                            prefs.lastSeenReleaseDate = updatedAt
                            return@runCatching null
                        }
                        if (updatedAt > seen) {
                            return@runCatching AppUpdateInfo(updatedAt = updatedAt, downloadUrl = url)
                        }
                    }
                }
            }
            null
        }.getOrNull()
    }

    suspend fun downloadAndInstall(context: Context, info: AppUpdateInfo): Result<Unit> = withContext(Dispatchers.Main) {
        runCatching {
            VaultPreferences(context).lastSeenReleaseDate = info.updatedAt
            val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(info.downloadUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(browserIntent)
        }
    }
}
