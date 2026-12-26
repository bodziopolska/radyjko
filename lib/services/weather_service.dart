import 'dart:convert';
import 'package:flutter/services.dart';
import 'package:http/http.dart' as http;
import 'package:shared_preferences/shared_preferences.dart';

class CitySearchResult {
  final String name;
  final String country;
  final String admin1;
  final double latitude;
  final double longitude;

  CitySearchResult({
    required this.name,
    required this.country,
    required this.admin1,
    required this.latitude,
    required this.longitude,
  });

  String get displayName {
    final parts = [name];
    if (admin1.isNotEmpty && admin1 != name) parts.add(admin1);
    if (country.isNotEmpty) parts.add(country);
    return parts.join(', ');
  }
}

class WeatherInfo {
  final int temp;
  final int code;
  final bool isDay;
  final String description;

  WeatherInfo({
    required this.temp,
    required this.code,
    required this.isDay,
    required this.description,
  });
}

class WeatherService {
  static const _tileChannel = MethodChannel('com.radyjkoon/tile');

  static String mapWeatherCode(int code, bool isDay) {
    switch (code) {
      case 0:
        return isDay ? 'Słonecznie' : 'Czyste niebo';
      case 1:
      case 2:
        return isDay ? 'Umiarkowanie' : 'Lekkie chmury';
      case 3:
        return 'Pochmurno';
      case 45:
      case 48:
        return 'Mgła';
      case 51:
      case 53:
      case 55:
        return 'Mżawka';
      case 61:
      case 63:
      case 65:
        return 'Deszcz';
      case 71:
      case 73:
      case 75:
      case 77:
        return 'Śnieg';
      case 80:
      case 81:
      case 82:
        return 'Przelotny deszcz';
      case 85:
      case 86:
        return 'Przelotny śnieg';
      case 95:
      case 96:
      case 99:
        return 'Burza';
      default:
        return 'Umiarkowanie';
    }
  }

  static Future<List<CitySearchResult>> searchCities(String query) async {
    if (query.trim().isEmpty) return [];
    try {
      final uri = Uri.parse(
        'https://geocoding-api.open-meteo.com/v1/search?name=${Uri.encodeComponent(query.trim())}&count=10&language=pl&format=json',
      );
      final res = await http.get(uri).timeout(const Duration(seconds: 5));
      if (res.statusCode == 200) {
        final data = json.decode(res.body) as Map<String, dynamic>;
        final results = data['results'] as List?;
        if (results != null) {
          return results.map((item) {
            return CitySearchResult(
              name: item['name'] as String? ?? query,
              country: item['country'] as String? ?? '',
              admin1: item['admin1'] as String? ?? '',
              latitude: (item['latitude'] as num).toDouble(),
              longitude: (item['longitude'] as num).toDouble(),
            );
          }).toList();
        }
      }
    } catch (_) {}
    return [];
  }

  static Future<WeatherInfo?> fetchWeather(double lat, double lon) async {
    try {
      final uri = Uri.parse(
        'https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code,is_day&timezone=auto',
      );
      final res = await http.get(uri).timeout(const Duration(seconds: 5));
      if (res.statusCode == 200) {
        final data = json.decode(res.body) as Map<String, dynamic>;
        final current = data['current'] as Map<String, dynamic>;
        final temp = (current['temperature_2m'] as num).round();
        final code = (current['weather_code'] as num).toInt();
        final isDay = (current['is_day'] as num?)?.toInt() == 1;
        final desc = mapWeatherCode(code, isDay);
        return WeatherInfo(
          temp: temp,
          code: code,
          isDay: isDay,
          description: desc,
        );
      }
    } catch (_) {}
    return null;
  }

  static Future<void> updateWidgetWeather({
    required String cityName,
    required double lat,
    required double lon,
  }) async {
    final prefs = await SharedPreferences.getInstance();
    await prefs.setString('weather_city', cityName);
    await prefs.setDouble('weather_lat', lat);
    await prefs.setDouble('weather_lon', lon);

    final cachedCity = prefs.getString('cached_weather_city');
    final cachedTemp = prefs.getInt('cached_temp');
    final cachedCode = prefs.getInt('cached_code');
    final cachedIsDay = prefs.getBool('cached_is_day') ?? true;
    final cachedDesc = cachedCode != null ? mapWeatherCode(cachedCode, cachedIsDay) : null;

    // Najpierw wyślij dane z cache natychmiast tylko jeśli dotyczą tego samego miasta
    if (cachedCity == cityName && cachedTemp != null && cachedCode != null) {
      try {
        await _tileChannel.invokeMethod('updateWeather', {
          'city': cityName,
          'temp': cachedTemp,
          'code': cachedCode,
          'desc': cachedDesc ?? 'Słonecznie',
          'isDay': cachedIsDay,
          'lat': lat,
          'lon': lon,
          'isLoaded': true,
        });
      } catch (_) {}
    } else {
      // Nowe miasto bez świeżych danych — ustaw nazwę miasta i stan ładowania
      try {
        await _tileChannel.invokeMethod('updateWeather', {
          'city': cityName,
          'temp': 0,
          'code': 0,
          'desc': 'Pobieranie...',
          'isDay': true,
          'lat': lat,
          'lon': lon,
          'isLoaded': false,
        });
      } catch (_) {}
    }

    // Następnie pobierz najnowszą pogodę z internetu
    final weather = await fetchWeather(lat, lon);
    if (weather != null) {
      await prefs.setString('cached_weather_city', cityName);
      await prefs.setInt('cached_temp', weather.temp);
      await prefs.setInt('cached_code', weather.code);
      await prefs.setBool('cached_is_day', weather.isDay);
      await prefs.setInt('cached_weather_time', DateTime.now().millisecondsSinceEpoch);

      try {
        await _tileChannel.invokeMethod('updateWeather', {
          'city': cityName,
          'temp': weather.temp,
          'code': weather.code,
          'desc': weather.description,
          'isDay': weather.isDay,
          'lat': lat,
          'lon': lon,
          'isLoaded': true,
        });
      } catch (_) {}
    } else if (cachedCity != cityName || cachedTemp == null) {
      // Jeśli brak internetu dla nowego miasta, pozostaw nazwę miasta i informację o ładowaniu
      try {
        await _tileChannel.invokeMethod('updateWeather', {
          'city': cityName,
          'temp': 0,
          'code': 0,
          'desc': 'Brak danych',
          'isDay': true,
          'lat': lat,
          'lon': lon,
          'isLoaded': false,
        });
      } catch (_) {}
    }
  }
}
