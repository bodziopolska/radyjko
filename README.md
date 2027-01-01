# RadyjkoON

Wieloplatformowa aplikacja do słuchania polskiego radia internetowego na **Androida** i **Windows**, zbudowana we **Flutterze**.

Cross-platform Polish internet radio app for **Android** and **Windows**, built with **Flutter**.

## Funkcje / Features
- Odtwarzanie strumieni radiowych w tle (`just_audio`, `just_audio_windows`, `audio_service`)
- Rozpoznawanie utworów ze strumienia przez Shazam (opcjonalnie z własnym kluczem RapidAPI w ustawieniach)
- Automatyczne okładki albumów i szybki skrót do Spotify
- Wersje na Androida (`APK`) oraz Windows

## Pobieranie / Releases
Najnowsze wydania znajdziesz w zakładce [Releases](https://github.com/bodziopolska/radyjko/releases).

## Budowanie lokalne / Build
Wymagania: Flutter SDK (Dart `^3.12.2`).

```bash
flutter pub get
flutter test
flutter build apk --release
# Windows:
flutter build windows --release
```

## Struktura projektu
- `lib/screens/` — ekrany aplikacji
- `lib/services/` — strumienie audio i integracje
- `lib/providers/` — zarządzanie stanem (`provider`)
- `lib/models/` — modele danych
- `lib/widgets/` — komponenty UI
- `lib/theme/` — motywy i stylistyka
- `lib/l10n/` — tłumaczenia
- `test/` — testy

## Licencja / License
Projekt jest udostępniany na licencji [MIT](LICENSE).
