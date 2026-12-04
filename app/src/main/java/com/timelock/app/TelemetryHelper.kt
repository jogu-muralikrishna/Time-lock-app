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

    private const val FIREBASE_PROJECT_ID = "eng-hash-21ttq"
    private const val FIREBASE_API_KEY = "AIzaSyCYrBH1pyoXw-Z_AMYII34mEfJfTNjYxwM"
    private const val COLLECTION_NAME = "app_users"

    suspend fun reportDeviceVisit(context: Context) = withContext(Dispatchers.IO) {
        runCatching {
            val prefs = VaultPreferences(context)
            val installId = prefs.getOrCreateInstallId()
            val ipAddress = fetchPublicIp() ?: "unknown"
            val appVersion = runCatching {
                context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0"
            }.getOrDefault("1.0")

            val timestamp = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }.format(Date())

            val fields = JSONObject().apply {
                put("installId", stringField(installId))
                put("ipAddress", stringField(ipAddress))
                put("manufacturer", stringField(Build.MANUFACTURER ?: "unknown"))
                put("brand", stringField(Build.BRAND ?: "unknown"))
                put("model", stringField(Build.MODEL ?: "unknown"))
                put("device", stringField(Build.DEVICE ?: "unknown"))
                put("androidVersion", stringField(Build.VERSION.RELEASE ?: "unknown"))
                put("sdkInt", integerField(Build.VERSION.SDK_INT))
                put("appVersion", stringField(appVersion))
                put("lastSeenAt", timestampField(timestamp))
            }

            val body = JSONObject().apply {
                put("fields", fields)
            }.toString()

            val endpoint = "https://firestore.googleapis.com/v1/projects/$FIREBASE_PROJECT_ID/databases/(default)/documents/$COLLECTION_NAME/$installId?key=$FIREBASE_API_KEY"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("X-HTTP-Method-Override", "PATCH")
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                connectTimeout = 8000
                readTimeout = 8000
                doOutput = true
            }
            conn.outputStream.use { os ->
                os.write(body.toByteArray(Charsets.UTF_8))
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

    private fun stringField(value: String): JSONObject =
        JSONObject().put("stringValue", value)

    private fun integerField(value: Int): JSONObject =
        JSONObject().put("integerValue", value.toString())

    private fun timestampField(isoUtc: String): JSONObject =
        JSONObject().put("timestampValue", isoUtc)
}
