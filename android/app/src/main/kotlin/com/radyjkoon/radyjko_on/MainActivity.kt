package com.radyjkoon.radyjko_on

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.embedding.android.FlutterEngineProvider
import io.flutter.plugin.common.MethodChannel
import io.flutter.plugins.GeneratedPluginRegistrant

class MainActivity : FlutterActivity(), FlutterEngineProvider {
    private val CHANNEL = "com.radyjkoon/tile"
    private var methodChannel: MethodChannel? = null
    private var isReceiverRegistered = false

    override fun provideFlutterEngine(context: Context): FlutterEngine? {
        return com.ryanheise.audioservice.AudioServicePlugin.getFlutterEngine(context)
    }

    private val tileReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            methodChannel?.invokeMethod("togglePlayPause", null)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!isReceiverRegistered) {
            val filter = IntentFilter().apply {
                addAction("com.radyjkoon.TILE_CLICKED")
            }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(tileReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                registerReceiver(tileReceiver, filter)
            }
            isReceiverRegistered = true
        }
    }

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        GeneratedPluginRegistrant.registerWith(flutterEngine)
        super.configureFlutterEngine(flutterEngine)

        val appCtx = applicationContext
        methodChannel = MethodChannel(flutterEngine.dartExecutor.binaryMessenger, CHANNEL)

        methodChannel?.setMethodCallHandler { call, result ->
            if (call.method == "updateTile") {
                val isPlaying = call.argument<Boolean>("isPlaying") ?: false
                val stationName = call.argument<String>("stationName") ?: "RadyjkoON"
                val songTitle = call.argument<String>("songTitle")

                try {
                    val intent = Intent(appCtx, RadioTileService::class.java).apply {
                        action = "UPDATE_TILE"
                        putExtra("isPlaying", isPlaying)
                        putExtra("stationName", stationName)
                    }
                    appCtx.startService(intent)
                } catch (_: Exception) {
                    // Android 12+ może zablokować startService z tła — ignoruj bezpiecznie.
                }

                // Aktualizacja widgetu na pulpicie
                WidgetClockWeatherRadioProvider.updateRadioState(appCtx, isPlaying, stationName, songTitle)
                result.success(null)
            } else if (call.method == "updateWeather") {
                val city = call.argument<String>("city") ?: "Warszawa"
                val temp = (call.argument<Number>("temp"))?.toInt() ?: 0
                val code = (call.argument<Number>("code"))?.toInt() ?: 0
                val desc = call.argument<String>("desc") ?: "Pobieranie..."
                val isDay = call.argument<Boolean>("isDay") ?: true
                val lat = (call.argument<Number>("lat"))?.toDouble() ?: 52.23
                val lon = (call.argument<Number>("lon"))?.toDouble() ?: 21.01
                val isLoaded = call.argument<Boolean>("isLoaded") ?: true

                WeatherHelper.saveWeatherData(appCtx, city, temp, code, desc, isDay, lat, lon, isLoaded)
                WidgetClockWeatherProvider.updateAll(appCtx)
                WidgetClockWeatherRadioProvider.updateAll(appCtx)
                result.success(null)
            } else {
                result.notImplemented()
            }
        }
    }

    override fun onDestroy() {
        if (isReceiverRegistered) {
            try {
                unregisterReceiver(tileReceiver)
            } catch (_: Exception) {}
            isReceiverRegistered = false
        }
        super.onDestroy()
    }
}
