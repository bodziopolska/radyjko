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
        WeatherHelper.fetchAndCacheWeather(context) { weather ->
            for (appWidgetId in appWidgetIds) {
                updateAppWidget(context, appWidgetManager, appWidgetId, weather)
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
            if (isPlaying != null) lastIsPlaying = isPlaying
            if (stationName != null && stationName.isNotEmpty()) lastStationName = stationName
            if (songTitle != null) lastSongTitle = songTitle

            val views = RemoteViews(context.packageName, R.layout.widget_clock_weather_radio)
            val currentCity = WeatherHelper.getCityName(context)
            val currentWeatherData = weather ?: WeatherHelper.getCachedWeather(context)

            // Pogoda
            views.setTextViewText(R.id.widget_weather_temp, "${currentWeatherData.temp}°")
            views.setTextViewText(R.id.widget_weather_city, currentCity)
            views.setTextViewText(R.id.widget_weather_desc, currentWeatherData.desc)
            views.setImageViewResource(R.id.widget_weather_icon, currentWeatherData.iconRes)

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
        }

        fun updateRadioState(context: Context, isPlaying: Boolean, stationName: String, songTitle: String? = null) {
            lastIsPlaying = isPlaying
            if (stationName.isNotEmpty()) lastStationName = stationName
            if (songTitle != null) lastSongTitle = songTitle

            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, WidgetClockWeatherRadioProvider::class.java))
            for (id in ids) {
                updateAppWidget(context, manager, id, isPlaying = isPlaying, stationName = stationName, songTitle = songTitle)
            }
        }

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, WidgetClockWeatherRadioProvider::class.java))
            for (id in ids) {
                updateAppWidget(context, manager, id)
            }
        }
    }
}
