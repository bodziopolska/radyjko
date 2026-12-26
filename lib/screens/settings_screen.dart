import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import 'package:url_launcher/url_launcher.dart';
import 'package:package_info_plus/package_info_plus.dart';
import 'package:font_awesome_flutter/font_awesome_flutter.dart';
import '../providers/settings_provider.dart';
import '../l10n/app_strings.dart';
import '../providers/auth_provider.dart';
import '../providers/radio_provider.dart';
import '../services/update_service.dart';
import '../services/weather_service.dart';

class SettingsScreen extends StatelessWidget {
  const SettingsScreen({super.key});

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final settings = context.watch<SettingsProvider>();
    final strings = AppStrings.forLocale(settings.locale);
    final auth = context.watch<AuthProvider>();

    return Scaffold(
      appBar: AppBar(
        title: Text(strings.settings),
      ),
      body: ListView(
        children: [
          // Language section
          _buildSectionHeader(theme, strings.languageSetting),
          Padding(
            padding: const EdgeInsets.symmetric(horizontal: 24, vertical: 8),
            child: SegmentedButton<String>(
              segments: const [
                ButtonSegment(value: 'pl', label: Text('Polski')),
                ButtonSegment(value: 'en', label: Text('English')),
              ],
              selected: {settings.locale.languageCode},
              onSelectionChanged: (newSelection) {
                settings.setLocale(Locale(newSelection.first));
              },
            ),
          ),
          const Divider(),

          // Default country section
          _buildSectionHeader(theme, strings.defaultCountry),
          Padding(
            padding: const EdgeInsets.symmetric(horizontal: 24, vertical: 8),
            child: DropdownButtonFormField<String>(
              decoration: InputDecoration(
                border: OutlineInputBorder(
                  borderRadius: BorderRadius.circular(12),
                ),
                contentPadding: const EdgeInsets.symmetric(horizontal: 16, vertical: 8),
              ),
              initialValue: settings.defaultCountry,
              items: [
                DropdownMenuItem(value: '', child: Text(strings.allCountries)),
                const DropdownMenuItem(value: 'Poland', child: Text('Polska')),
                const DropdownMenuItem(value: 'United Kingdom', child: Text('United Kingdom')),
                const DropdownMenuItem(value: 'United States', child: Text('United States')),
                const DropdownMenuItem(value: 'Germany', child: Text('Niemcy')),
                const DropdownMenuItem(value: 'France', child: Text('Francja')),
                const DropdownMenuItem(value: 'Spain', child: Text('Hiszpania')),
                const DropdownMenuItem(value: 'Italy', child: Text('Włochy')),
              ],
              onChanged: (val) async {
                if (val != null) {
                  await settings.setDefaultCountry(val);
                  if (context.mounted) {
                    context.read<RadioProvider>().loadStations();
                  }
                }
              },
            ),
          ),
          const Divider(),

          // Theme section
          _buildSectionHeader(theme, strings.theme),
          Padding(
            padding: const EdgeInsets.symmetric(horizontal: 24, vertical: 8),
            child: SegmentedButton<ThemeMode>(
              segments: [
                ButtonSegment(
                    value: ThemeMode.system,
                    label: Text(strings.themeSystem),
                    icon: const Icon(Icons.brightness_auto)),
                ButtonSegment(
                    value: ThemeMode.light,
                    label: Text(strings.themeLight),
                    icon: const Icon(Icons.light_mode)),
                ButtonSegment(
                    value: ThemeMode.dark,
                    label: Text(strings.themeDark),
                    icon: const Icon(Icons.dark_mode)),
              ],
              selected: {settings.themeMode},
              onSelectionChanged: (Set<ThemeMode> newSelection) {
                settings.setThemeMode(newSelection.first);
              },
            ),
          ),
          const Divider(),

          // Song Recognition Section (Shazam / RapidAPI)
          _buildSectionHeader(theme, 'Rozpoznawanie muzyki'),
          ListTile(
            leading: const Icon(Icons.graphic_eq),
            title: const Text('Klucz RapidAPI (Shazam)'),
            subtitle: Text(
              settings.rapidApiKey != null
                  ? 'Klucz skonfigurowany (${settings.rapidApiKey!.substring(0, (settings.rapidApiKey!.length > 6 ? 6 : settings.rapidApiKey!.length))}...)'
                  : 'Kliknij, aby podać swój darmowy klucz RapidAPI Shazam',
            ),
            trailing: const Icon(Icons.chevron_right),
            onTap: () => _showRapidApiKeyDialog(context, settings),
          ),
          const Divider(),

          // Home Screen Widgets & Weather section
          _buildSectionHeader(theme, 'Widgety na pulpit (Zegar i Pogoda)'),
          ListTile(
            leading: const Icon(Icons.wb_sunny_outlined),
            title: const Text('Miejscowość dla widgetu'),
            subtitle: Text('${settings.weatherCity} (dotknij, aby zmienić)'),
            trailing: const Icon(Icons.chevron_right),
            onTap: () => _showCitySearchDialog(context, settings),
          ),
          ListTile(
            leading: const Icon(Icons.widgets_outlined),
            title: const Text('Dostępne widgety na pulpit'),
            subtitle: const Text('1. Zegar i Pogoda\n2. Zegar, Pogoda i Radio\nPrzytrzymaj palec na pulpicie telefonu, aby dodać widget.'),
          ),
          const Divider(),

          // Cloud Account Section
          _buildSectionHeader(theme, 'Konto w chmurze'),
          if (auth.isAuthenticated)
            ListTile(
              leading: const Icon(Icons.cloud_done, color: Colors.green),
              title: Text(auth.user?.displayName ?? 'Zalogowano', style: theme.textTheme.titleMedium),
              subtitle: Text(auth.user?.email ?? '', style: theme.textTheme.bodySmall),
              trailing: TextButton(
                onPressed: () => auth.signOut(),
                child: const Text('Wyloguj'),
              ),
            )
          else
            ListTile(
              leading: const Icon(Icons.cloud_sync, color: Colors.blue),
              title: Text('Zapisuj ulubione w chmurze', style: theme.textTheme.titleMedium),
              subtitle: Text('Zaloguj się, aby odzyskać stacje na nowym telefonie', style: theme.textTheme.bodySmall),
              trailing: auth.isLoading
                  ? const CircularProgressIndicator()
                  : FilledButton.icon(
                      icon: const Icon(Icons.login, size: 18),
                      label: const Text('Zaloguj z Google'),
                      onPressed: () => auth.signInWithGoogle(),
                    ),
            ),
          const Divider(),

          // About & Updates section
          _buildSectionHeader(theme, strings.about),
          ListTile(
            leading: const Icon(Icons.info_outline),
            title: Text(strings.appName),
            subtitle: FutureBuilder<PackageInfo>(
              future: PackageInfo.fromPlatform(),
              builder: (context, snapshot) {
                if (snapshot.hasData) {
                  return Text('Wersja ${snapshot.data!.version} (Build ${snapshot.data!.buildNumber})');
                }
                return const Text('Wersja ${UpdateService.currentVersion} (Build ${UpdateService.currentBuild})');
              },
            ),
          ),
          ListTile(
            leading: const FaIcon(FontAwesomeIcons.github, size: 24),
            title: const Text('GitHub (Wydania i aktualizacje)'),
            subtitle: const Text('Otwórz stronę projektu na GitHubie'),
            trailing: const Icon(Icons.open_in_new, size: 20),
            onTap: () async {
              final url = Uri.parse('https://github.com/bodziopolska/radyjko/releases');
              try {
                await launchUrl(url, mode: LaunchMode.externalApplication);
              } catch (_) {}
            },
          ),
          ListTile(
            leading: const Icon(Icons.system_update_rounded),
            title: const Text('Sprawdź aktualizacje'),
            subtitle: const Text('Wyszukaj nowszą wersję aplikacji w chmurze'),
            trailing: const Icon(Icons.refresh),
            onTap: () => UpdateService.checkAndPrompt(context, showFeedbackIfLatest: true),
          ),
          ListTile(
            leading: const Icon(Icons.cloud_queue),
            title: Text(strings.apiSource),
            subtitle: const Text('radio-browser.info'),
          ),
        ],
      ),
    );
  }

  void _showRapidApiKeyDialog(BuildContext context, SettingsProvider settings) {
    showDialog(
      context: context,
      builder: (ctx) => _RapidApiKeyDialog(settings: settings),
    );
  }

  Widget _buildSectionHeader(ThemeData theme, String title) {
    return Padding(
      padding: const EdgeInsets.fromLTRB(24, 16, 24, 8),
      child: Text(
        title,
        style: theme.textTheme.titleSmall?.copyWith(
          color: theme.colorScheme.primary,
          fontWeight: FontWeight.bold,
        ),
      ),
    );
  }

  void _showCitySearchDialog(BuildContext context, SettingsProvider settings) {
    showDialog(
      context: context,
      builder: (ctx) => _CitySearchDialog(settings: settings),
    );
  }
}

class _RapidApiKeyDialog extends StatefulWidget {
  final SettingsProvider settings;
  const _RapidApiKeyDialog({required this.settings});

  @override
  State<_RapidApiKeyDialog> createState() => _RapidApiKeyDialogState();
}

class _RapidApiKeyDialogState extends State<_RapidApiKeyDialog> {
  late final TextEditingController _controller;

  @override
  void initState() {
    super.initState();
    _controller = TextEditingController(text: widget.settings.rapidApiKey ?? '');
  }

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return AlertDialog(
      title: const Text('Klucz RapidAPI (Shazam)'),
      content: Column(
        mainAxisSize: MainAxisSize.min,
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          const Text(
            'Podaj swój darmowy klucz z RapidAPI (Shazam API free), aby rozpoznawać utwory bezpośrednio w bazie Shazama.\n\nDarmowy pakiet na rapidapi.com odnawia pulę darmowych zapytań co miesiąc.',
            style: TextStyle(fontSize: 13),
          ),
          const SizedBox(height: 16),
          TextField(
            controller: _controller,
            decoration: const InputDecoration(
              labelText: 'Klucz X-RapidAPI-Key',
              border: OutlineInputBorder(),
              hintText: 'np. 9f4a8b...',
            ),
          ),
          const SizedBox(height: 8),
          TextButton.icon(
            onPressed: () async {
              final url = Uri.parse('https://rapidapi.com/diyorbekkanal/api/shazam-api-free');
              try {
                await launchUrl(url, mode: LaunchMode.externalApplication);
              } catch (_) {}
            },
            icon: const Icon(Icons.open_in_new, size: 16),
            label: const Text('Otwórz stronę RapidAPI Shazam'),
          ),
        ],
      ),
      actions: [
        if (widget.settings.rapidApiKey != null)
          TextButton(
            onPressed: () {
              widget.settings.setRapidApiKey(null);
              Navigator.pop(context);
            },
            child: const Text('Wyczyść'),
          ),
        TextButton(
          onPressed: () => Navigator.pop(context),
          child: const Text('Anuluj'),
        ),
        FilledButton(
          onPressed: () {
            final text = _controller.text.trim();
            widget.settings.setRapidApiKey(text.isNotEmpty ? text : null);
            Navigator.pop(context);
          },
          child: const Text('Zapisz'),
        ),
      ],
    );
  }
}

class _CitySearchDialog extends StatefulWidget {
  final SettingsProvider settings;
  const _CitySearchDialog({required this.settings});

  @override
  State<_CitySearchDialog> createState() => _CitySearchDialogState();
}

class _CitySearchDialogState extends State<_CitySearchDialog> {
  final _controller = TextEditingController();
  List<CitySearchResult> _results = [];
  bool _isLoading = false;
  String? _errorMessage;

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  final _quickCities = const [
    ('Warszawa', 52.2297, 21.0122),
    ('Kraków', 50.0647, 19.9450),
    ('Lublin', 51.2465, 22.5684),
    ('Wrocław', 51.1079, 17.0385),
    ('Poznań', 52.4064, 16.9252),
    ('Gdańsk', 54.3520, 18.6466),
    ('Katowice', 50.2649, 19.0238),
    ('Łódź', 51.7592, 19.4560),
    ('Szczecin', 53.4285, 14.5528),
    ('Białystok', 53.1325, 23.1688),
  ];

  Future<void> _search(String query) async {
    if (query.trim().isEmpty) return;
    setState(() {
      _isLoading = true;
      _errorMessage = null;
    });

    try {
      final cities = await WeatherService.searchCities(query);
      if (mounted) {
        setState(() {
          _results = cities;
          _isLoading = false;
          if (cities.isEmpty) {
            _errorMessage = 'Nie znaleziono miejscowości o tej nazwie.';
          }
        });
      }
    } catch (e) {
      if (mounted) {
        setState(() {
          _isLoading = false;
          _errorMessage = 'Błąd wyszukiwania: $e';
        });
      }
    }
  }

  void _selectCity(String name, double lat, double lon) async {
    await widget.settings.setWeatherCity(name, lat, lon);
    if (mounted) {
      Navigator.pop(context);
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(
          content: Text('Ustawiono miejscowość: $name'),
          duration: const Duration(seconds: 2),
        ),
      );
    }
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return AlertDialog(
      title: const Text('Miejscowość dla widgetu'),
      content: SizedBox(
        width: double.maxFinite,
        child: SingleChildScrollView(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              const Text(
                'Wybierz lub wpisz miejscowość, aby widget na pulpicie pokazywał aktualną temperaturę:',
                style: TextStyle(fontSize: 13),
              ),
              const SizedBox(height: 12),
              TextField(
                controller: _controller,
                autofocus: true,
                textInputAction: TextInputAction.search,
                onSubmitted: _search,
                decoration: InputDecoration(
                  hintText: 'np. Lublin, Zakopane...',
                  prefixIcon: const Icon(Icons.search),
                  suffixIcon: IconButton(
                    icon: const Icon(Icons.arrow_forward),
                    onPressed: () => _search(_controller.text),
                  ),
                  border: const OutlineInputBorder(),
                  isDense: true,
                ),
              ),
              const SizedBox(height: 12),
              Text(
                'Popularne miejscowości:',
                style: theme.textTheme.labelMedium?.copyWith(
                  color: theme.colorScheme.primary,
                  fontWeight: FontWeight.bold,
                ),
              ),
              const SizedBox(height: 6),
              Wrap(
                spacing: 6,
                runSpacing: 4,
                children: _quickCities.map((city) {
                  final isSelected = widget.settings.weatherCity == city.$1;
                  return ChoiceChip(
                    label: Text(city.$1),
                    selected: isSelected,
                    onSelected: (_) => _selectCity(city.$1, city.$2, city.$3),
                  );
                }).toList(),
              ),
              if (_isLoading)
                const Padding(
                  padding: EdgeInsets.all(16.0),
                  child: Center(child: CircularProgressIndicator()),
                )
              else if (_errorMessage != null)
                Padding(
                  padding: const EdgeInsets.symmetric(vertical: 8.0),
                  child: Text(
                    _errorMessage!,
                    style: TextStyle(color: theme.colorScheme.error, fontSize: 13),
                  ),
                )
              else if (_results.isNotEmpty) ...[
                const SizedBox(height: 10),
                const Divider(),
                ConstrainedBox(
                  constraints: const BoxConstraints(maxHeight: 180),
                  child: ListView.builder(
                    shrinkWrap: true,
                    itemCount: _results.length,
                    itemBuilder: (ctx, i) {
                      final item = _results[i];
                      return ListTile(
                        dense: true,
                        leading: const Icon(Icons.location_on_outlined, size: 20),
                        title: Text(item.name, style: const TextStyle(fontWeight: FontWeight.bold)),
                        subtitle: Text(item.displayName),
                        onTap: () => _selectCity(item.name, item.latitude, item.longitude),
                      );
                    },
                  ),
                ),
              ],
            ],
          ),
        ),
      ),
      actions: [
        TextButton(
          onPressed: () => Navigator.pop(context),
          child: const Text('Zamknij'),
        ),
      ],
    );
  }
}
