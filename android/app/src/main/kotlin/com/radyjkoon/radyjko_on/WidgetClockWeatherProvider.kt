package com.radyjkoon.radyjko_on

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.widget.RemoteViews

class WidgetClockWeatherProvider : AppWidgetProvider() {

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

    companion object {
        fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            weather: WeatherData? = null
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_clock_weather)
            val currentCity = WeatherHelper.getCityName(context)
            val currentWeatherData = weather ?: WeatherHelper.getCachedWeather(context)

            views.setTextViewText(R.id.widget_weather_temp, "${currentWeatherData.temp}°")
            views.setTextViewText(R.id.widget_weather_city, currentCity)
            views.setTextViewText(R.id.widget_weather_desc, currentWeatherData.desc)
            views.setImageViewResource(R.id.widget_weather_icon, currentWeatherData.iconRes)

            // Kliknięcie w zegar -> aplikacja Zegar / Budzik
            views.setOnClickPendingIntent(R.id.layout_clock, WeatherHelper.getClockIntent(context))
            // Kliknięcie w pogodę -> Prognoza pogody Google dla wybranego miasta
            views.setOnClickPendingIntent(R.id.layout_weather, WeatherHelper.getWeatherIntent(context))

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, WidgetClockWeatherProvider::class.java))
            for (id in ids) {
                updateAppWidget(context, manager, id)
            }
        }
    }
}
