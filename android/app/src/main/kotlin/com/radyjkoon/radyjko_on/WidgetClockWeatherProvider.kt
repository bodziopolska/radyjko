package com.radyjkoon.radyjko_on

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.widget.RemoteViews

class WidgetClockWeatherProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        // 1. Zaktualizuj widok natychmiast z pamięci podręcznej
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }

        // 2. Pobierz świeże dane w tle z goAsync()
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        WeatherHelper.fetchAndCacheWeather(appContext) { weather ->
            try {
                val manager = AppWidgetManager.getInstance(appContext)
                val ids = manager.getAppWidgetIds(ComponentName(appContext, WidgetClockWeatherProvider::class.java))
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

    companion object {
        fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            weather: WeatherData? = null
        ) {
            try {
                val views = RemoteViews(context.packageName, R.layout.widget_clock_weather)
                val currentCity = WeatherHelper.getCityName(context)
                val currentWeatherData = weather ?: WeatherHelper.getCachedWeather(context)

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

                // Kliknięcie w zegar -> aplikacja Zegar / Budzik
                views.setOnClickPendingIntent(R.id.layout_clock, WeatherHelper.getClockIntent(context))
                // Kliknięcie w pogodę -> Prognoza pogody Google dla wybranego miasta
                views.setOnClickPendingIntent(R.id.layout_weather, WeatherHelper.getWeatherIntent(context))

                appWidgetManager.updateAppWidget(appWidgetId, views)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        fun updateAll(context: Context) {
            try {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, WidgetClockWeatherProvider::class.java))
                for (id in ids) {
                    updateAppWidget(context, manager, id)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}
