package com.radyjkoon.radyjko_on

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.embedding.android.FlutterEngineProvider
import io.flutter.plugin.common.MethodChannel
import io.flutter.plugins.GeneratedPluginRegistrant

class MainActivity : FlutterActivity(), FlutterEngineProvider {
    private val CHANNEL = "com.radyjkoon/tile"
    private var methodChannel: MethodChannel? = null

    override fun provideFlutterEngine(context: Context): FlutterEngine? {
        return com.ryanheise.audioservice.AudioServicePlugin.getFlutterEngine(context)
    }

    private val tileReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            methodChannel?.invokeMethod("togglePlayPause", null)
        }
    }

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        GeneratedPluginRegistrant.registerWith(flutterEngine)
        super.configureFlutterEngine(flutterEngine)
        
        methodChannel = MethodChannel(flutterEngine.dartExecutor.binaryMessenger, CHANNEL)
        
        methodChannel?.setMethodCallHandler { call, result ->
            if (call.method == "updateTile") {
                val isPlaying = call.argument<Boolean>("isPlaying") ?: false
                val stationName = call.argument<String>("stationName") ?: "RadyjkoON"
                val songTitle = call.argument<String>("songTitle")
                
                val intent = Intent(this, RadioTileService::class.java).apply {
                    action = "UPDATE_TILE"
                    putExtra("isPlaying", isPlaying)
                    putExtra("stationName", stationName)
                }
                startService(intent)

                // Aktualizacja widgetu na pulpicie
                WidgetClockWeatherRadioProvider.updateRadioState(this, isPlaying, stationName, songTitle)
                result.success(null)
            } else if (call.method == "updateWeather") {
                val city = call.argument<String>("city") ?: "Warszawa"
                val temp = (call.argument<Number>("temp"))?.toInt() ?: 15
                val code = (call.argument<Number>("code"))?.toInt() ?: 0
                val desc = call.argument<String>("desc") ?: "Słonecznie"
                val isDay = call.argument<Boolean>("isDay") ?: true
                val lat = (call.argument<Number>("lat"))?.toDouble() ?: 52.23
                val lon = (call.argument<Number>("lon"))?.toDouble() ?: 21.01

                WeatherHelper.saveWeatherData(this, city, temp, code, desc, isDay, lat, lon)
                WidgetClockWeatherProvider.updateAll(this)
                WidgetClockWeatherRadioProvider.updateAll(this)
                result.success(null)
            } else {
                result.notImplemented()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val filter = IntentFilter().apply {
            addAction("com.radyjkoon.TILE_CLICKED")
            addAction("com.radyjkoon.WIDGET_PLAY_PAUSE")
        }
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(tileReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(tileReceiver, filter)
        }
    }

    override fun onPause() {
        super.onPause()
        unregisterReceiver(tileReceiver)
    }
}
