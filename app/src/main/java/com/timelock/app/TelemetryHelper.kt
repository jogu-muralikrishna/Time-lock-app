package com.timelock.app

import android.content.Context
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object TelemetryHelper {

    private const val RTDB_BASE_URL = "https://eng-hash-21ttq-default-rtdb.firebaseio.com"

    suspend fun reportDeviceVisit(context: Context) = withContext(Dispatchers.IO) {
        runCatching {
            val prefs = VaultPreferences(context)
            val installId = prefs.getOrCreateInstallId()
            val ipAddress = fetchPublicIp() ?: "unknown"
            val appVersion = runCatching {
                context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0"
            }.getOrDefault("1.0")

            val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss 'UTC'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }.format(Date())

            val payload = JSONObject().apply {
                put("installId", installId)
                put("ipAddress", ipAddress)
                put("manufacturer", Build.MANUFACTURER ?: "unknown")
                put("brand", Build.BRAND ?: "unknown")
                put("model", Build.MODEL ?: "unknown")
                put("device", Build.DEVICE ?: "unknown")
                put("androidVersion", Build.VERSION.RELEASE ?: "unknown")
                put("sdkInt", Build.VERSION.SDK_INT)
                put("appVersion", appVersion)
                put("lastSeenAt", timestamp)
            }.toString()

            val endpoint = "$RTDB_BASE_URL/app_users/$installId.json"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "PUT"
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                connectTimeout = 8000
                readTimeout = 8000
                doOutput = true
            }
            conn.outputStream.use { os ->
                os.write(payload.toByteArray(Charsets.UTF_8))
            }
            conn.responseCode
            conn.disconnect()
        }
    }

    private fun fetchPublicIp(): String? {
        return runCatching {
            val conn = (URL("https://api.ipify.org").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
            }
            val code = conn.responseCode
            val ip = if (code in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText().trim() }
            } else {
                null
            }
            conn.disconnect()
            ip?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }
}
