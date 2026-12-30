import 'package:flutter/foundation.dart';

/// Adresse fournie à la construction : `--dart-define=JOBKIBAR_API_URL=https://...`
const String _apiUrl = String.fromEnvironment('JOBKIBAR_API_URL');

/// Vrai si Premium s'achète dans l'application : `--dart-define=JOBKIBAR_PURCHASE=true`.
///
/// Réservé à l'APK distribué hors de Google Play, qui interdit cet achat. Absent, il n'existe pas : un oubli ne peut pas
/// mettre en ligne une version refusée.
const bool purchase = bool.fromEnvironment('JOBKIBAR_PURCHASE');

/// Adresse de l'API, ou `null` si elle est absente ou refusée.
Uri? configuredApiUrl() => parseApiUrl(_apiUrl, allowHttp: !kReleaseMode);

/// HTTP n'est accepté que hors version de production, pour l'API d'un poste de développement.
Uri? parseApiUrl(String value, {required bool allowHttp}) {
  final uri = Uri.tryParse(value.trim());
  if (uri == null || uri.host.isEmpty) return null;
  if (uri.scheme != 'https' && !(allowHttp && uri.scheme == 'http')) {
    return null;
  }
  return uri;
}
