import 'package:shared_preferences/shared_preferences.dart';

import 'config.dart';

/// Adresse de l'API saisie dans une version d'essai, à la place de celle de la construction. Jamais utilisé en version
/// `release` (voir `main.dart`).
class TrialServer {
  TrialServer(this._preferences, this._built);

  static const _key = 'trialServer';

  final SharedPreferences _preferences;

  /// Adresse de la construction.
  final Uri? _built;

  /// Le choix est oublié quand un nouvel APK apporte une autre adresse.
  Uri? get address {
    final saved = _preferences.getStringList(_key);
    if (saved == null || saved.length != 2 || saved.first != '$_built') {
      return _built;
    }
    return parseApiUrl(saved.last, allowHttp: true) ?? _built;
  }

  Future<void> save(Uri address) =>
      _preferences.setStringList(_key, ['$_built', '$address']);
}

/// Complète une adresse courte : `10.0.0.5` devient `http://10.0.0.5:18080`, port de l'API sur un poste.
Uri? parseTrialAddress(String typed) {
  final text = typed.trim();
  final uri = parseApiUrl(
    text.contains('://') ? text : 'http://$text',
    allowHttp: true,
  );
  if (uri == null) return null;
  return Uri(
    scheme: uri.scheme,
    host: uri.host,
    port: uri.hasPort
        ? uri.port
        : uri.scheme == 'http'
        ? 18080
        : null,
  );
}
