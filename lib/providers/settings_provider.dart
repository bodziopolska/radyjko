import 'package:flutter/material.dart';
import 'package:shared_preferences/shared_preferences.dart';
import '../services/weather_service.dart';

class SettingsProvider extends ChangeNotifier {
  Locale _locale = const Locale('pl');
  Locale get locale => _locale;

  ThemeMode _themeMode = ThemeMode.dark;
  ThemeMode get themeMode => _themeMode;

  String _defaultCountry = '';
  String get defaultCountry => _defaultCountry;

  String? _rapidApiKey;
  String? get rapidApiKey => _rapidApiKey;

  String _weatherCity = 'Warszawa';
  String get weatherCity => _weatherCity;

  double _weatherLat = 52.2297;
  double get weatherLat => _weatherLat;

  double _weatherLon = 21.0122;
  double get weatherLon => _weatherLon;

  Future<void> init() async {
    final prefs = await SharedPreferences.getInstance();
    final langCode = prefs.getString('locale') ?? 'pl';
    _locale = Locale(langCode);

    final themeStr = prefs.getString('themeMode') ?? 'system';
    _themeMode = _themeModeFromString(themeStr);

    _defaultCountry = prefs.getString('defaultCountry') ?? '';
    _rapidApiKey = prefs.getString('rapidApiKey');

    _weatherCity = prefs.getString('weather_city') ?? 'Warszawa';
    _weatherLat = prefs.getDouble('weather_lat') ?? 52.2297;
    _weatherLon = prefs.getDouble('weather_lon') ?? 21.0122;

    notifyListeners();

    // Odśwież pogodę dla widgetów w tle przy starcie
    WeatherService.updateWidgetWeather(
      cityName: _weatherCity,
      lat: _weatherLat,
      lon: _weatherLon,
    );
  }

  Future<void> setWeatherCity(String city, double lat, double lon) async {
    _weatherCity = city;
    _weatherLat = lat;
    _weatherLon = lon;
    notifyListeners();
    await WeatherService.updateWidgetWeather(
      cityName: city,
      lat: lat,
      lon: lon,
    );
  }

  Future<void> setRapidApiKey(String? key) async {
    _rapidApiKey = (key != null && key.trim().isNotEmpty) ? key.trim() : null;
    notifyListeners();
    final prefs = await SharedPreferences.getInstance();
    if (_rapidApiKey == null) {
      await prefs.remove('rapidApiKey');
    } else {
      await prefs.setString('rapidApiKey', _rapidApiKey!);
    }
  }

  Future<void> setDefaultCountry(String country) async {
    if (_defaultCountry == country) return;
    _defaultCountry = country;
    notifyListeners();
    final prefs = await SharedPreferences.getInstance();
    await prefs.setString('defaultCountry', country);
  }

  Future<void> setLocale(Locale locale) async {
    if (_locale == locale) return;
    _locale = locale;
    notifyListeners();
    final prefs = await SharedPreferences.getInstance();
    await prefs.setString('locale', locale.languageCode);
  }

  Future<void> setThemeMode(ThemeMode mode) async {
    if (_themeMode == mode) return;
    _themeMode = mode;
    notifyListeners();
    final prefs = await SharedPreferences.getInstance();
    await prefs.setString('themeMode', _themeModeToString(mode));
  }

  String _themeModeToString(ThemeMode mode) {
    switch (mode) {
      case ThemeMode.light:
        return 'light';
      case ThemeMode.dark:
        return 'dark';
      case ThemeMode.system:
        return 'system';
    }
  }

  ThemeMode _themeModeFromString(String value) {
    switch (value) {
      case 'light':
        return ThemeMode.light;
      case 'dark':
        return ThemeMode.dark;
      case 'system':
      default:
        return ThemeMode.system;
    }
  }
}
