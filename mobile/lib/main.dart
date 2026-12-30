import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart';
import 'package:flutter/widgets.dart';
import 'package:share_plus/share_plus.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'package:url_launcher/url_launcher.dart';

import 'admob.dart';
import 'app.dart';
import 'config.dart';
import 'data/api_client.dart';
import 'data/personal_files.dart';
import 'data/session_store.dart';
import 'trial_server.dart';

const _languageKey = 'language';
const _themeKey = 'theme';
const _countriesKey = 'countries';
const _welcomedKey = 'welcomed';

/// Licences des polices et des pictogrammes fournis avec l'application.
const _licences = {
  'Montserrat': 'assets/fonts/Montserrat-OFL.txt',
  'Noto': 'assets/fonts/Noto-OFL.txt',
  'Poppins': 'assets/fonts/Poppins-OFL.txt',
  'Roboto': 'assets/fonts/Roboto-OFL.txt',
  'Tabler Icons': 'assets/TablerIcons-LICENSE.txt',
};

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  LicenseRegistry.addLicense(
    () => Stream.fromFutures([
      for (final MapEntry(:key, :value) in _licences.entries)
        rootBundle
            .loadString(value)
            .then((text) => LicenseEntryWithLineBreaks([key], text)),
    ]),
  );
  final preferences = await SharedPreferences.getInstance();
  final built = configuredApiUrl();
  // Une version de production ne connaît que l'adresse de sa construction.
  final trial = kReleaseMode ? null : TrialServer(preferences, built);
  final adNetwork = configuredAdMob();
  void start(Uri? address) => runApp(
    JobKibarApp(
      key: ValueKey(address),
      api: address == null ? null : ApiClient(address),
      onServerChanged: trial == null
          ? null
          : (changed) async {
              await trial.save(changed);
              start(changed);
            },
      adNetwork: adNetwork,
      purchase: purchase,
      sessionStore: SecureSessionStore(),
      deviceFiles: PrivateDeviceFiles(),
      initialCountries: {...?preferences.getStringList(_countriesKey)},
      onCountriesChanged: (codes) =>
          preferences.setStringList(_countriesKey, codes.toList()),
      initialLanguage: preferences.getString(_languageKey),
      onLanguageChanged: (code) => preferences.setString(_languageKey, code),
      initialTheme: preferences.getString(_themeKey),
      onThemeChanged: (name) => preferences.setString(_themeKey, name),
      openLink: (uri) => launchUrl(uri, mode: LaunchMode.externalApplication),
      share: (text) => SharePlus.instance.share(ShareParams(text: text)),
      splashDuration: const Duration(milliseconds: 1800),
      showWelcome: !(preferences.getBool(_welcomedKey) ?? false),
      onWelcomed: () => preferences.setBool(_welcomedKey, true),
    ),
  );
  start(trial == null ? built : trial.address);
}
