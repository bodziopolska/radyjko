package com.radyjkoon.radyjko_on

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.KeyEvent
import android.widget.RemoteViews

class WidgetClockWeatherRadioProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        WeatherHelper.fetchAndCacheWeather(appContext) { weather ->
            try {
                val manager = AppWidgetManager.getInstance(appContext)
                val ids = manager.getAppWidgetIds(ComponentName(appContext, WidgetClockWeatherRadioProvider::class.java))
                for (id in ids) {
                    updateAppWidget(appContext, manager, id, weather)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == "com.radyjkoon.WIDGET_PLAY_PAUSE") {
            // 1. Wyślij zdarzenie przycisku multimedialnego do audio_service
            val mediaIntentDown = Intent(Intent.ACTION_MEDIA_BUTTON).apply {
                setPackage(context.packageName)
                putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE))
            }
            context.sendBroadcast(mediaIntentDown)

            val mediaIntentUp = Intent(Intent.ACTION_MEDIA_BUTTON).apply {
                setPackage(context.packageName)
                putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE))
            }
            context.sendBroadcast(mediaIntentUp)

            // 2. Wyślij również do aktywnego MainActivity jeśli jest otwarte
            val tileIntent = Intent("com.radyjkoon.TILE_CLICKED")
            context.sendBroadcast(tileIntent)
        }
    }

    companion object {
        private var lastIsPlaying: Boolean = false
        private var lastStationName: String = "RadyjkoON"
        private var lastSongTitle: String = "Dotknij, aby włączyć radio"

        fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            weather: WeatherData? = null,
            isPlaying: Boolean? = null,
            stationName: String? = null,
            songTitle: String? = null
        ) {
            try {
                val prefs = context.getSharedPreferences("RadyjkoWidgetPrefs", Context.MODE_PRIVATE)

                if (isPlaying != null) {
                    lastIsPlaying = isPlaying
                } else if (prefs.contains("radio_is_playing")) {
                    lastIsPlaying = prefs.getBoolean("radio_is_playing", false)
                }

                if (stationName != null && stationName.isNotEmpty()) {
                    lastStationName = stationName
                } else if (prefs.contains("radio_station")) {
                    lastStationName = prefs.getString("radio_station", "RadyjkoON") ?: "RadyjkoON"
                }

                if (songTitle != null) {
                    lastSongTitle = songTitle
                } else if (prefs.contains("radio_song")) {
                    lastSongTitle = prefs.getString("radio_song", "Dotknij, aby włączyć radio") ?: "Dotknij, aby włączyć radio"
                }

                val views = RemoteViews(context.packageName, R.layout.widget_clock_weather_radio)
                val currentCity = WeatherHelper.getCityName(context)
                val currentWeatherData = weather ?: WeatherHelper.getCachedWeather(context)

                // Pogoda
                if (currentWeatherData.isLoaded) {
                    views.setTextViewText(R.id.widget_weather_temp, "${currentWeatherData.temp}°")
                    views.setTextViewText(R.id.widget_weather_city, currentCity)
                    views.setTextViewText(R.id.widget_weather_desc, currentWeatherData.desc)
                    views.setImageViewResource(R.id.widget_weather_icon, currentWeatherData.iconRes)
                } else {
                    views.setTextViewText(R.id.widget_weather_temp, "--°")
                    views.setTextViewText(R.id.widget_weather_city, currentCity)
                    views.setTextViewText(R.id.widget_weather_desc, "Pobieranie...")
                    views.setImageViewResource(R.id.widget_weather_icon, R.drawable.ic_weather_sunny)
                }

                // Radio
                views.setTextViewText(R.id.widget_radio_station, lastStationName)
                views.setTextViewText(
                    R.id.widget_radio_song,
                    if (lastIsPlaying && lastSongTitle.isNotEmpty()) lastSongTitle else (if (lastIsPlaying) "Odtwarzanie..." else "Dotknij, aby włączyć radio")
                )
                views.setImageViewResource(
                    R.id.btn_widget_play_pause,
                    if (lastIsPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
                )

                // Kliknięcie w zegar -> Zegar / Budzik
                views.setOnClickPendingIntent(R.id.layout_clock, WeatherHelper.getClockIntent(context))
                // Kliknięcie w pogodę -> Prognoza Google
                views.setOnClickPendingIntent(R.id.layout_weather, WeatherHelper.getWeatherIntent(context))
                // Kliknięcie w nazwę radia -> Otwórz aplikację RadyjkoON
                views.setOnClickPendingIntent(R.id.layout_radio_info, WeatherHelper.getAppLaunchIntent(context))
                // Kliknięcie w Play/Pause -> Przełącz odtwarzanie bez otwierania aplikacji
                views.setOnClickPendingIntent(R.id.btn_widget_play_pause, WeatherHelper.getPlayPauseIntent(context))

                appWidgetManager.updateAppWidget(appWidgetId, views)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        fun updateRadioState(context: Context, isPlaying: Boolean, stationName: String, songTitle: String? = null) {
            lastIsPlaying = isPlaying
            if (stationName.isNotEmpty()) lastStationName = stationName
            if (songTitle != null) lastSongTitle = songTitle

            try {
                val prefs = context.getSharedPreferences("RadyjkoWidgetPrefs", Context.MODE_PRIVATE)
                prefs.edit()
                    .putBoolean("radio_is_playing", isPlaying)
                    .putString("radio_station", lastStationName)
                    .putString("radio_song", lastSongTitle)
                    .apply()

                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, WidgetClockWeatherRadioProvider::class.java))
                for (id in ids) {
                    updateAppWidget(context, manager, id, isPlaying = isPlaying, stationName = stationName, songTitle = songTitle)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        fun updateAll(context: Context) {
            try {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, WidgetClockWeatherRadioProvider::class.java))
                for (id in ids) {
                    updateAppWidget(context, manager, id)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}
