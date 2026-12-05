package com.timelock.app

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private data class IpGeoInfo(
    val ip: String,
    val city: String,
    val region: String,
    val country: String,
    val isp: String,
    val googleMapsLink: String
)

object TelemetryHelper {

    private const val RTDB_BASE_URL = "https://smart-lock-872cd-default-rtdb.firebaseio.com"

    suspend fun reportDeviceVisit(context: Context) = withContext(Dispatchers.IO) {
        runCatching {
            val prefs = VaultPreferences(context)
            val installId = prefs.getOrCreateInstallId()
            val rawDeviceName = "${Build.MANUFACTURER ?: "Device"}_${Build.MODEL ?: "Android"}".trim()
            val deviceKey = rawDeviceName
                .replace(Regex("[.#$\\[\\]/\\s]+"), "_")
                .trim('_')
                .ifBlank { installId }
            val geo = fetchIpGeoInfo()
            val appVersion = runCatching {
                context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0"
            }.getOrDefault("1.0")

            val dm = context.resources.displayMetrics
            val batteryInfo = getBatteryInfo(context)
            val memInfo = ActivityManager.MemoryInfo()
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            am?.getMemoryInfo(memInfo)

            val statFs = StatFs(Environment.getDataDirectory().path)
            val freeStorageMb = (statFs.availableBytes / (1024L * 1024L))
            val totalStorageMb = (statFs.totalBytes / (1024L * 1024L))

            val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss 'UTC'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }.format(Date())

            val payload = JSONObject().apply {
                put("deviceName", "${Build.MANUFACTURER ?: "unknown"} ${Build.MODEL ?: "unknown"}".trim())
                put("installId", installId)
                put("ipAddress", geo.ip)
                put("city", geo.city)
                put("region", geo.region)
                put("country", geo.country)
                put("isp", geo.isp)
                put("googleMapsLink", geo.googleMapsLink)
                put("networkType", getNetworkType(context))
                put("manufacturer", Build.MANUFACTURER ?: "unknown")
                put("brand", Build.BRAND ?: "unknown")
                put("model", Build.MODEL ?: "unknown")
                put("device", Build.DEVICE ?: "unknown")
                put("hardware", Build.HARDWARE ?: "unknown")
                put("androidVersion", Build.VERSION.RELEASE ?: "unknown")
                put("sdkInt", Build.VERSION.SDK_INT)
                put("appVersion", appVersion)
                put("language", Locale.getDefault().toLanguageTag())
                put("timezone", TimeZone.getDefault().id)
                put("screenResolution", "${dm.widthPixels}x${dm.heightPixels}")
                put("screenDpi", dm.densityDpi)
                put("batteryPercent", batteryInfo.first)
                put("isCharging", batteryInfo.second)
                put("ramTotalMb", memInfo.totalMem / (1024L * 1024L))
                put("ramAvailableMb", memInfo.availMem / (1024L * 1024L))
                put("storageFreeMb", freeStorageMb)
                put("storageTotalMb", totalStorageMb)
                put("lastSeenAt", timestamp)
            }.toString()

            val endpoint = "$RTDB_BASE_URL/app_users/$deviceKey.json"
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

    private fun getNetworkType(context: Context): String {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return "unknown"
        val network = cm.activeNetwork ?: return "none"
        val caps = cm.getNetworkCapabilities(network) ?: return "unknown"
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "WIFI"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "CELLULAR"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "ETHERNET"
            else -> "OTHER"
        }
    }

    private fun getBatteryInfo(context: Context): Pair<Int, Boolean> {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else -1
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        return pct to charging
    }

    private fun fetchIpGeoInfo(): IpGeoInfo {
        val geoAttempt = runCatching {
            val conn = (URL("https://ipapi.co/json/").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("User-Agent", "SmartLockAndroid/1.0")
                connectTimeout = 6000
                readTimeout = 6000
            }
            val code = conn.responseCode
            if (code in 200..299) {
                val text = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                val json = JSONObject(text)
                val ip = json.optString("ip", "").ifBlank { "unknown" }
                val city = json.optString("city", "unknown")
                val region = json.optString("region", "unknown")
                val country = json.optString("country_name", "unknown")
                val isp = json.optString("org", "unknown")
                val lat = json.optDouble("latitude", Double.NaN)
                val lon = json.optDouble("longitude", Double.NaN)
                val mapsLink = if (!lat.isNaN() && !lon.isNaN()) {
                    "https://www.google.com/maps?q=$lat,$lon"
                } else {
                    ""
                }
                IpGeoInfo(ip, city, region, country, isp, mapsLink)
            } else {
                conn.disconnect()
                null
            }
        }.getOrNull()

        if (geoAttempt != null && geoAttempt.ip != "unknown") return geoAttempt

        val fallbackIp = runCatching {
            val conn = (URL("https://api.ipify.org").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
            }
            val ip = if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText().trim() }
            } else {
                "unknown"
            }
            conn.disconnect()
            ip.ifBlank { "unknown" }
        }.getOrDefault("unknown")

        return IpGeoInfo(
            ip = fallbackIp,
            city = "unknown",
            region = "unknown",
            country = "unknown",
            isp = "unknown",
            googleMapsLink = ""
        )
    }
}
