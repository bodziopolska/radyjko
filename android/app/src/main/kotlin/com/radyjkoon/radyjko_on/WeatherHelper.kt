package com.radyjkoon.radyjko_on

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

data class WeatherData(
    val temp: Int,
    val code: Int,
    val isDay: Boolean,
    val desc: String,
    val iconRes: Int,
    val isLoaded: Boolean = true
)

object WeatherHelper {
    private const val PREFS_NAME = "RadyjkoWidgetPrefs"

    fun mapWeatherCode(code: Int, isDay: Boolean): Pair<Int, String> {
        return when (code) {
            0 -> if (isDay) Pair(R.drawable.ic_weather_sunny, "Słonecznie")
                 else Pair(R.drawable.ic_weather_night, "Czyste niebo")
            1, 2 -> if (isDay) Pair(R.drawable.ic_weather_partly_cloudy, "Umiarkowanie")
                    else Pair(R.drawable.ic_weather_night, "Lekkie chmury")
            3 -> Pair(R.drawable.ic_weather_cloudy, "Pochmurno")
            45, 48 -> Pair(R.drawable.ic_weather_fog, "Mgła")
            51, 53, 55 -> Pair(R.drawable.ic_weather_rain, "Mżawka")
            61, 63, 65 -> Pair(R.drawable.ic_weather_rain, "Deszcz")
            71, 73, 75, 77 -> Pair(R.drawable.ic_weather_snow, "Śnieg")
            80, 81, 82 -> Pair(R.drawable.ic_weather_rain, "Przelotny deszcz")
            85, 86 -> Pair(R.drawable.ic_weather_snow, "Przelotny śnieg")
            95, 96, 99 -> Pair(R.drawable.ic_weather_thunder, "Burza")
            else -> Pair(R.drawable.ic_weather_partly_cloudy, "Umiarkowanie")
        }
    }

    fun saveWeatherData(
        context: Context,
        city: String,
        temp: Int,
        code: Int,
        desc: String,
        isDay: Boolean,
        lat: Double,
        lon: Double,
        isLoaded: Boolean = true
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString("weather_city", city)
            .putInt("cached_temp", temp)
            .putInt("cached_code", code)
            .putString("cached_desc", desc)
            .putBoolean("cached_is_day", isDay)
            .putFloat("weather_lat", lat.toFloat())
            .putFloat("weather_lon", lon.toFloat())
            .putBoolean("has_weather_data", isLoaded)
            .putLong("last_update", System.currentTimeMillis())
            .apply()
    }

    fun getCityName(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val city = prefs.getString("weather_city", null)
        if (!city.isNullOrEmpty()) return city

        try {
            val flutterPrefs = context.getSharedPreferences("FlutterSharedPreferences", Context.MODE_PRIVATE)
            val fCity = flutterPrefs.getString("flutter.weather_city", null)
            if (!fCity.isNullOrEmpty()) return fCity
        } catch (e: Exception) {}

        return "Warszawa"
    }

    fun getCoordinates(context: Context): Pair<Double, Double> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.contains("weather_lat") && prefs.contains("weather_lon")) {
            val lat = prefs.getFloat("weather_lat", 52.23f).toDouble()
            val lon = prefs.getFloat("weather_lon", 21.01f).toDouble()
            return Pair(lat, lon)
        }
        try {
            val flutterPrefs = context.getSharedPreferences("FlutterSharedPreferences", Context.MODE_PRIVATE)
            val prefix = "VGhpcyBpcyB0aGUgcHJlZml4IGZvciBEb3VibGUu"
            val rawLat = flutterPrefs.getString("flutter.weather_lat", null)
            val rawLon = flutterPrefs.getString("flutter.weather_lon", null)
            if (rawLat != null && rawLon != null) {
                val lat = rawLat.removePrefix(prefix).toDoubleOrNull() ?: 52.23
                val lon = rawLon.removePrefix(prefix).toDoubleOrNull() ?: 21.01
                return Pair(lat, lon)
            }
        } catch (e: Exception) {}
        return Pair(52.23, 21.01)
    }

    fun getCachedWeather(context: Context): WeatherData {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.contains("cached_temp")) {
            val isLoaded = prefs.getBoolean("has_weather_data", true)
            if (!isLoaded) {
                val desc = prefs.getString("cached_desc", null) ?: "Pobieranie..."
                return WeatherData(0, 0, true, desc, R.drawable.ic_weather_sunny, isLoaded = false)
            }
            val temp = prefs.getInt("cached_temp", 15)
            val code = prefs.getInt("cached_code", 0)
            val isDay = prefs.getBoolean("cached_is_day", true)
            val (iconRes, defaultDesc) = mapWeatherCode(code, isDay)
            val desc = prefs.getString("cached_desc", null) ?: defaultDesc
            return WeatherData(temp, code, isDay, desc, iconRes, isLoaded = true)
        }

        try {
            val flutterPrefs = context.getSharedPreferences("FlutterSharedPreferences", Context.MODE_PRIVATE)
            if (flutterPrefs.contains("flutter.cached_temp")) {
                val tempLong = flutterPrefs.getLong("flutter.cached_temp", 15L)
                val temp = tempLong.toInt()
                val codeLong = flutterPrefs.getLong("flutter.cached_code", 0L)
                val code = codeLong.toInt()
                val isDay = flutterPrefs.getBoolean("flutter.cached_is_day", true)
                val (iconRes, defaultDesc) = mapWeatherCode(code, isDay)
                return WeatherData(temp, code, isDay, defaultDesc, iconRes, isLoaded = true)
            }
        } catch (e: Exception) {}

        return WeatherData(15, 0, true, "Pobieranie...", R.drawable.ic_weather_sunny, isLoaded = false)
    }

    fun fetchAndCacheWeather(context: Context, onComplete: ((WeatherData) -> Unit)? = null) {
        val (lat, lon) = getCoordinates(context)
        val cityName = getCityName(context)
        thread {
            try {
                val urlStr = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code,is_day&timezone=auto"
                val url = URL(urlStr)
                val conn = url.openConnection() as HttpURLConnection
                conn.connectTimeout = 8000
                conn.readTimeout = 8000
                conn.setRequestProperty("User-Agent", "RadyjkoON/1.0")

                if (conn.responseCode == 200) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(body)
                    val current = json.getJSONObject("current")
                    val temp = Math.round(current.getDouble("temperature_2m")).toInt()
                    val code = current.getInt("weather_code")
                    val isDay = current.optInt("is_day", 1) == 1

                    val (iconRes, desc) = mapWeatherCode(code, isDay)
                    val weather = WeatherData(temp, code, isDay, desc, iconRes, isLoaded = true)

                    saveWeatherData(context, cityName, temp, code, desc, isDay, lat, lon)
                    onComplete?.invoke(weather)
                } else {
                    onComplete?.invoke(getCachedWeather(context))
                }
            } catch (e: Exception) {
                onComplete?.invoke(getCachedWeather(context))
            }
        }
    }

    fun getClockIntent(context: Context): PendingIntent {
        val pm = context.packageManager

        val showAlarmsIntent = Intent(AlarmClock.ACTION_SHOW_ALARMS)
        val resolved = showAlarmsIntent.resolveActivity(pm)
        if (resolved != null && resolved.packageName != "android") {
            val resolvedLaunch = pm.getLaunchIntentForPackage(resolved.packageName)
            if (resolvedLaunch != null) {
                resolvedLaunch.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
                return PendingIntent.getActivity(
                    context, 101, resolvedLaunch,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }
        }

        val knownClockPackages = listOf(
            "com.android.deskclock",
            "com.google.android.deskclock",
            "com.sec.android.app.clockpackage",
            "com.oneplus.deskclock",
            "com.coloros.alarmclock",
            "com.oplus.alarmclock",
            "com.huawei.deskclock",
            "com.asus.deskclock",
            "com.miui.clock"
        )
        for (pkg in knownClockPackages) {
            val launch = pm.getLaunchIntentForPackage(pkg)
            if (launch != null) {
                launch.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
                return PendingIntent.getActivity(
                    context, 101, launch,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }
        }

        val appClockIntent = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, "android.intent.category.APP_CLOCK").apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        if (appClockIntent.resolveActivity(pm) != null) {
            return PendingIntent.getActivity(
                context, 101, appClockIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        showAlarmsIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
        return PendingIntent.getActivity(
            context, 101, showAlarmsIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun getWeatherIntent(context: Context): PendingIntent {
        val cityName = getCityName(context)
        val encodedCity = Uri.encode(cityName)
        val weatherIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=pogoda+$encodedCity")).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        return PendingIntent.getActivity(
            context, 102, weatherIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun getAppLaunchIntent(context: Context): PendingIntent {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?: Intent(context, MainActivity::class.java)
        launchIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
        return PendingIntent.getActivity(
            context, 103, launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun getPlayPauseIntent(context: Context): PendingIntent {
        val intent = Intent("com.radyjkoon.WIDGET_PLAY_PAUSE").apply {
            setPackage(context.packageName)
        }
        return PendingIntent.getBroadcast(
            context, 104, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
