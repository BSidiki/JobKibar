import 'package:flutter_secure_storage/flutter_secure_storage.dart';

/// Conserve la session entre deux ouvertures de l'application.
abstract interface class SessionStore {
  Future<String?> read();

  /// `null` efface la session.
  Future<void> write(String? value);
}

/// Session chiffrée par une clé qui ne quitte pas le téléphone (Android Keystore).
class SecureSessionStore implements SessionStore {
  static const _key = 'session';

  final _storage = const FlutterSecureStorage();

  @override
  Future<String?> read() => _storage.read(key: _key);

  @override
  Future<void> write(String? value) => _storage.write(key: _key, value: value);
}
