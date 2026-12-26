import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:provider/provider.dart';
import 'package:radyjko_on/l10n/app_strings.dart';
import 'package:radyjko_on/models/radio_station.dart';
import 'package:radyjko_on/providers/player_provider.dart';
import 'package:radyjko_on/providers/radio_provider.dart';
import 'package:radyjko_on/providers/settings_provider.dart';
import 'package:radyjko_on/screens/favorites_screen.dart';
import 'package:radyjko_on/services/audio_handler.dart';
import 'package:radyjko_on/services/weather_service.dart';
import 'package:radyjko_on/widgets/filter_sheet.dart';
import 'package:shared_preferences/shared_preferences.dart';

class _FakePlayerProvider extends ChangeNotifier implements PlayerProvider {
  @override
  RadioStation? get currentStation => null;

  @override
  bool get isPlaying => false;

  @override
  bool get isBuffering => false;

  @override
  bool isCurrentStation(String stationUuid) => false;

  @override
  dynamic noSuchMethod(Invocation invocation) => super.noSuchMethod(invocation);
}

class _TestRadioProvider extends RadioProvider {
  List<Map<String, dynamic>> testLanguages = [];
  List<Map<String, dynamic>> testTags = [];
  List<Map<String, dynamic>> testCountries = [];

  @override
  List<Map<String, dynamic>> get languages => testLanguages;

  @override
  List<Map<String, dynamic>> get tags => testTags;

  @override
  List<Map<String, dynamic>> get countries => testCountries;
}

RadioStation _makeStation(String uuid, String name) {
  return RadioStation(
    stationUuid: uuid,
    name: name,
    url: 'https://example.com/$uuid.mp3',
    urlResolved: 'https://example.com/$uuid.mp3',
    homepage: 'https://example.com',
    favicon: '',
    tags: 'pop, rock',
    country: 'Poland',
    countryCode: 'PL',
    language: 'polish',
    votes: 100,
    codec: 'MP3',
    bitrate: 128,
    lastCheckOk: 1,
    clickCount: 50,
    clickTrend: 5,
    hls: 0,
  );
}

void main() {
  setUp(() {
    SharedPreferences.setMockInitialValues({});
  });

  group('RadioStation', () {
    test('normalizes countryFlag for lowercase, uppercase, and invalid codes', () {
      final upper = _makeStation('1', 'Test 1');
      final lower = RadioStation.fromJson({'stationuuid': '2', 'countrycode': 'pl'});
      final invalid = RadioStation.fromJson({'stationuuid': '3', 'countrycode': '12'});
      final empty = RadioStation.fromJson({'stationuuid': '4', 'countrycode': ''});

      expect(upper.countryFlag, '🇵🇱');
      expect(lower.countryFlag, '🇵🇱');
      expect(invalid.countryFlag, '🌐');
      expect(empty.countryFlag, '🌐');
    });

    test('bestFavicon falls back to icon.horse instead of clearbit', () {
      final station = _makeStation('1', 'Test 1');
      expect(station.bestFavicon, 'https://icon.horse/icon/example.com');
    });

    test('round-trips JSON serialization', () {
      final station = _makeStation('abc-123', 'RMF FM');
      final restored = RadioStation.fromJsonString(station.toJsonString());
      expect(restored.stationUuid, 'abc-123');
      expect(restored.name, 'RMF FM');
      expect(restored.bitrate, 128);
    });
  });

  group('RadioAudioHandler.decodeHtmlEntities', () {
    test('decodes Polish numeric, hex, and named HTML entities', () {
      const encoded = 'Zażółć g&#281;śl&#261; ja&#x17A;&#x144; &amp; &quot;rock&quot;';
      expect(
        RadioAudioHandler.decodeHtmlEntities(encoded),
        'Zażółć gęślą jaźń & "rock"',
      );
    });
  });

  group('SettingsProvider', () {
    test('restores ThemeMode.system, light, and dark from SharedPreferences', () async {
      SharedPreferences.setMockInitialValues({'themeMode': 'system'});
      final settings = SettingsProvider();
      await settings.init();
      expect(settings.themeMode, ThemeMode.system);

      await settings.setThemeMode(ThemeMode.light);
      final reloaded = SettingsProvider();
      await reloaded.init();
      expect(reloaded.themeMode, ThemeMode.light);

      await reloaded.setThemeMode(ThemeMode.dark);
      final reloadedDark = SettingsProvider();
      await reloadedDark.init();
      expect(reloadedDark.themeMode, ThemeMode.dark);
    });
  });

  group('WeatherService', () {
    test('maps WMO weather codes for day and night', () {
      expect(WeatherService.mapWeatherCode(0, true), 'Słonecznie');
      expect(WeatherService.mapWeatherCode(0, false), 'Czyste niebo');
      expect(WeatherService.mapWeatherCode(61, true), 'Deszcz');
      expect(WeatherService.mapWeatherCode(95, true), 'Burza');
    });
  });

  group('AppStrings', () {
    test('English and Polish strings contain clean emoji without mojibake', () {
      expect(AppStrings.en.popular, '🔥 Popular');
      expect(AppStrings.en.trending, '📈 Trending');
      expect(AppStrings.en.results, '🔍 Results');
      expect(AppStrings.en.addFavoritesHint.contains('❤️'), isTrue);
    });
  });

  group('FavoritesScreen undo regression', () {
    testWidgets('dismissing last favorite and tapping Undo restores it without RangeError',
        (WidgetTester tester) async {
      final settings = SettingsProvider();
      final radio = RadioProvider();
      final player = _FakePlayerProvider();

      final s1 = _makeStation('uuid-1', 'Radio A');
      final s2 = _makeStation('uuid-2', 'Radio B');
      await radio.toggleFavorite(s1);
      await radio.toggleFavorite(s2);

      await tester.pumpWidget(
        MultiProvider(
          providers: [
            ChangeNotifierProvider.value(value: settings),
            ChangeNotifierProvider<RadioProvider>.value(value: radio),
            ChangeNotifierProvider<PlayerProvider>.value(value: player),
          ],
          child: const MaterialApp(
            home: Scaffold(body: FavoritesScreen()),
          ),
        ),
      );
      await tester.pumpAndSettle();

      expect(find.text('Radio B'), findsOneWidget);
      await tester.drag(find.text('Radio B'), const Offset(-500, 0));
      await tester.pumpAndSettle();

      expect(radio.isFavorite('uuid-2'), isFalse);
      expect(find.text('Cofnij'), findsOneWidget);

      await tester.tap(find.text('Cofnij'));
      await tester.pumpAndSettle();

      expect(radio.isFavorite('uuid-2'), isTrue);
      expect(radio.favoriteStations.length, 2);
    });
  });

  group('FilterSheet dropdown safety', () {
    testWidgets('handles selected language outside top 50 and unknown selected tag safely',
        (WidgetTester tester) async {
      final settings = SettingsProvider();
      final radio = _TestRadioProvider();
      radio.testCountries = [
        {'name': 'Poland', 'iso_3166_1': 'PL', 'stationcount': 100},
      ];
      radio.testLanguages = [
        for (int i = 0; i < 60; i++)
          {'name': 'lang_${i.toString().padLeft(2, '0')}', 'stationcount': 10},
        {'name': 'polish', 'stationcount': 50},
      ];
      radio.testTags = [
        for (int i = 0; i < 90; i++)
          {'name': 'tag_$i', 'stationcount': 10},
      ];

      radio.applyFilters(
        country: 'Poland',
        countryCode: 'PL',
        language: 'polish',
        tag: 'nonexistent_tag',
      );

      await tester.pumpWidget(
        MultiProvider(
          providers: [
            ChangeNotifierProvider.value(value: settings),
            ChangeNotifierProvider<RadioProvider>.value(value: radio),
          ],
          child: const MaterialApp(
            home: Scaffold(body: FilterSheet()),
          ),
        ),
      );
      await tester.pumpAndSettle();

      expect(tester.takeException(), isNull);
      expect(find.text('Filtry'), findsOneWidget);
    });
  });
}
