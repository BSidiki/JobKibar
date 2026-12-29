import 'package:flutter/widgets.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'package:url_launcher/url_launcher.dart';

import 'app.dart';
import 'config.dart';
import 'data/api_client.dart';
import 'data/session_store.dart';

const String _languageKey = 'language';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  final preferences = await SharedPreferences.getInstance();
  final apiUrl = configuredApiUrl();
  runApp(
    JobKibarApp(
      api: apiUrl == null ? null : ApiClient(apiUrl),
      sessionStore: SecureSessionStore(),
      initialLanguage: preferences.getString(_languageKey),
      onLanguageChanged: (code) => preferences.setString(_languageKey, code),
      openLink: (uri) => launchUrl(uri, mode: LaunchMode.externalApplication),
    ),
  );
}
