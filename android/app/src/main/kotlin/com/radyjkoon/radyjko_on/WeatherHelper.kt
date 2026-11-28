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
    val iconRes: Int
)

object WeatherHelper {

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

    fun getCityName(context: Context): String {
        val prefs = context.getSharedPreferences("FlutterSharedPreferences", Context.MODE_PRIVATE)
        return prefs.getString("flutter.weather_city", "Warszawa") ?: "Warszawa"
    }

    fun getCoordinates(context: Context): Pair<Double, Double> {
        val prefs = context.getSharedPreferences("FlutterSharedPreferences", Context.MODE_PRIVATE)
        val lat = try {
            val v = prefs.getFloat("flutter.weather_lat", 52.23f)
            v.toDouble()
        } catch (e: Exception) {
            52.23
        }
        val lon = try {
            val v = prefs.getFloat("flutter.weather_lon", 21.01f)
            v.toDouble()
        } catch (e: Exception) {
            21.01
        }
        return Pair(lat, lon)
    }

    fun getCachedWeather(context: Context): WeatherData {
        val prefs = context.getSharedPreferences("FlutterSharedPreferences", Context.MODE_PRIVATE)
        val temp = prefs.getInt("flutter.cached_temp", 18)
        val code = prefs.getInt("flutter.cached_code", 0)
        val isDay = prefs.getBoolean("flutter.cached_is_day", true)
        val (iconRes, desc) = mapWeatherCode(code, isDay)
        return WeatherData(temp, code, isDay, desc, iconRes)
    }

    fun fetchAndCacheWeather(context: Context, onComplete: ((WeatherData) -> Unit)? = null) {
        val (lat, lon) = getCoordinates(context)
        thread {
            try {
                val urlStr = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code,is_day&timezone=auto"
                val url = URL(urlStr)
                val conn = url.openConnection() as HttpURLConnection
                conn.connectTimeout = 5000
                conn.readTimeout = 5000
                conn.setRequestProperty("User-Agent", "RadyjkoON/1.0")

                if (conn.responseCode == 200) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(body)
                    val current = json.getJSONObject("current")
                    val temp = Math.round(current.getDouble("temperature_2m")).toInt()
                    val code = current.getInt("weather_code")
                    val isDay = current.optInt("is_day", 1) == 1

                    val (iconRes, desc) = mapWeatherCode(code, isDay)
                    val weather = WeatherData(temp, code, isDay, desc, iconRes)

                    // Cache to prefs
                    val prefs = context.getSharedPreferences("FlutterSharedPreferences", Context.MODE_PRIVATE)
                    prefs.edit()
                        .putInt("flutter.cached_temp", temp)
                        .putInt("flutter.cached_code", code)
                        .putBoolean("flutter.cached_is_day", isDay)
                        .putLong("flutter.cached_weather_time", System.currentTimeMillis())
                        .apply()

                    onComplete?.invoke(weather)
                }
            } catch (e: Exception) {
                // Return cached fallback
                onComplete?.invoke(getCachedWeather(context))
            }
        }
    }

    fun getClockIntent(context: Context): PendingIntent {
        val clockIntent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        if (clockIntent.resolveActivity(context.packageManager) != null) {
            return PendingIntent.getActivity(
                context, 101, clockIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?: Intent(context, MainActivity::class.java)
        return PendingIntent.getActivity(
            context, 101, launchIntent,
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
