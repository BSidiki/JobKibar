import 'dart:async';
import 'dart:convert';

import 'package:flutter/foundation.dart';

import 'api_client.dart';
import 'campaign.dart';
import 'models.dart';
import 'notice_query.dart';
import 'premium_status.dart';
import 'saved_search.dart';
import 'session_store.dart';

/// Compte candidat connecté et ses avis favoris. L'application reste utilisable sans compte.
class AccountController extends ChangeNotifier {
  AccountController(this._api, this._store);

  /// Marge avant l'expiration annoncée du jeton d'accès.
  static const _margin = Duration(seconds: 30);

  final ApiClient _api;
  final SessionStore _store;

  String? _email;
  String? _name;
  bool _emailVerified = false;
  int _unseenNews = 0;
  String? _refreshToken;
  String? _accessToken;
  DateTime? _accessExpiry;
  Future<String>? _renewal;
  Set<String> _favorites = const {};
  final Set<String> _changing = {};

  /// Franchi une fois la session de la dernière ouverture relue, qu'il y en ait une ou non.
  final Completer<void> _restored = Completer();

  /// Augmente à chaque changement : une liste demandée avant lui n'est plus à jour.
  int _revision = 0;
  bool _disposed = false;

  bool get signedIn => _refreshToken != null;

  /// `null` sans compte connecté.
  String? get email => _email;

  /// Prénom donné par la personne, ou `null`.
  String? get name => _name;

  /// Nouveaux avis pour ses alertes, pas encore vus.
  int get unseenNews => _unseenNews;

  /// Vrai une fois l'adresse confirmée par un code.
  bool get emailVerified => _emailVerified;

  bool isFavorite(String noticeId) => _favorites.contains(noticeId);

  /// Reprend la session de la dernière ouverture, même sans réseau.
  Future<void> start() async {
    final resumed = await _restore();
    if (!_restored.isCompleted) _restored.complete();
    if (!resumed) return;
    _notify();
    await Future.wait([loadFavorites(), loadNews()]);
  }

  Future<bool> _restore() async {
    try {
      final saved = await _store.read();
      if (saved == null || signedIn) return false;
      final json = jsonDecode(saved) as Json;
      _email = json['email'] as String;
      _name = json['name'] as String?;
      _emailVerified = json['emailVerified'] as bool? ?? false;
      _refreshToken = json['refreshToken'] as String;
      return true;
    } on Object {
      // Stockage illisible, par exemple après une restauration : il faut se reconnecter.
      _email = null;
      return false;
    }
  }

  Future<void> register(String email, String password, {String? name}) async =>
      _open(await _api.register(email, password, name: name));

  Future<void> setName(String name) async {
    final trimmed = name.trim();
    await _authorized((token) => _api.setName(token, trimmed));
    if (!signedIn) return;
    _name = trimmed.isEmpty ? null : trimmed;
    _notify();
    await _saveSession();
  }

  Future<void> signIn(String email, String password) async =>
      _open(await _api.signIn(email, password));

  Future<void> requestPasswordReset(String email, String language) =>
      _api.requestPasswordReset(email, language);

  /// Connecte aussitôt la personne avec son nouveau mot de passe.
  Future<void> resetPassword(
    String email,
    String code,
    String replacement,
  ) async => _open(await _api.resetPassword(email, code, replacement));

  /// Renvoie `false` si l'adresse était déjà vérifiée, par exemple depuis un autre téléphone.
  Future<bool> requestEmailVerification(String language) async {
    try {
      await _authorized(
        (token) => _api.requestEmailVerification(token, language),
      );
      return true;
    } on ApiException catch (error) {
      if (error.failure != ApiFailure.conflict) rethrow;
      await _markVerified();
      return false;
    }
  }

  Future<void> verifyEmail(String code) async {
    await _authorized((token) => _api.verifyEmail(token, code));
    await _markVerified();
  }

  Future<void> _markVerified() async {
    if (!signedIn) return;
    _emailVerified = true;
    _notify();
    await _saveSession();
  }

  Future<void> _open(SessionTokens tokens) async {
    _favorites = const {};
    _revision++;
    await _accept(tokens);
    _notify();
    await Future.wait([loadFavorites(), loadNews()]);
  }

  /// Ferme la session sur ce téléphone, même hors ligne.
  Future<void> signOut() async {
    final token = _refreshToken;
    await _close();
    if (token == null) return;
    try {
      await _api.signOut(token);
    } on ApiException {
      // Le serveur garde la session jusqu'à son expiration, mais son jeton n'existe plus ici.
    }
  }

  Future<void> changePassword(String current, String replacement) async =>
      _accept(
        await _authorized(
          (token) => _api.changePassword(token, current, replacement),
        ),
      );

  Future<void> deleteAccount(String password) async {
    await _authorized((token) => _api.deleteAccount(token, password));
    await _close();
  }

  /// Un échec est sans conséquence : seules les marques des favoris manquent jusqu'à l'actualisation.
  Future<void> loadFavorites() async {
    if (!signedIn) return;
    final revision = _revision;
    try {
      final ids = await _authorized(_api.favoriteIds);
      if (revision != _revision) return;
      _favorites = ids;
      _notify();
    } on ApiException {
      return;
    }
  }

  /// Compte les nouveautés pour la pastille de la cloche. Un échec est sans conséquence.
  Future<void> loadNews() async {
    if (!signedIn) return;
    try {
      await news();
    } on ApiException {
      return;
    }
  }

  Future<CandidateNews> news() async {
    final loaded = await _authorized(_api.news);
    if (signedIn) _setUnseenNews(loaded.unseen);
    return loaded;
  }

  /// Sans effet sur l'écran en cas d'échec : elles seront comptées de nouveau à la prochaine ouverture.
  Future<void> markNewsSeen() async {
    try {
      await _authorized(_api.markNewsSeen);
      _setUnseenNews(0);
    } on ApiException {
      return;
    }
  }

  void _setUnseenNews(int count) {
    if (_unseenNews == count) return;
    _unseenNews = count;
    _notify();
  }

  Future<List<Favorite>> favorites() async {
    final all = <Favorite>[];
    PageOf<Favorite> page;
    var index = 0;
    do {
      final current = index++;
      page = await _authorized((token) => _api.favorites(token, current));
      all.addAll(page.content);
    } while (page.hasNext);
    return all;
  }

  /// Attend de savoir si une personne est connectée : un abonné Premium ne doit voir aucune publicité, même un instant.
  Future<List<Campaign>> campaigns(
    Placement placement,
    Set<String> countries,
  ) async {
    await _restored.future;
    return signedIn
        ? _authorized(
            (token) => _api.campaigns(placement, countries, token: token),
          )
        : _api.campaigns(placement, countries);
  }

  Future<PremiumStatus> premium() => _authorized(_api.premium);

  Future<List<SavedSearch>> savedSearches() => _authorized(_api.savedSearches);

  Future<void> saveSearch(
    String name,
    NoticeQuery query, {
    required bool alert,
    required String language,
  }) => _authorized(
    (token) =>
        _api.saveSearch(token, name, query, alert: alert, language: language),
  );

  Future<void> setSearchAlert(
    SavedSearch search, {
    required bool alert,
    required String language,
  }) => _authorized(
    (token) =>
        _api.setSearchAlert(token, search, alert: alert, language: language),
  );

  Future<void> deleteSearch(String id) =>
      _authorized((token) => _api.deleteSearch(token, id));

  /// Le changement s'affiche aussitôt, et s'annule si le serveur le refuse.
  Future<void> setFavorite(String noticeId, bool favorite) async {
    if (!_changing.add(noticeId)) return;
    final before = isFavorite(noticeId);
    _mark(noticeId, favorite);
    try {
      await _authorized((token) => _api.setFavorite(token, noticeId, favorite));
    } on ApiException {
      if (signedIn) _mark(noticeId, before);
      rethrow;
    } finally {
      _changing.remove(noticeId);
    }
  }

  void _mark(String noticeId, bool favorite) {
    _revision++;
    _favorites = {
      ..._favorites.where((id) => id != noticeId),
      if (favorite) noticeId,
    };
    _notify();
  }

  /// Appelle l'API avec un jeton valable, renouvelé si le serveur l'a retiré.
  Future<T> _authorized<T>(Future<T> Function(String token) call) async {
    final token = await _validToken();
    try {
      return await call(token);
    } on ApiException catch (error) {
      if (error.failure != ApiFailure.unauthorized) rethrow;
      if (_accessToken == token) _accessToken = null;
      return call(await _validToken());
    }
  }

  Future<String> _validToken() {
    final token = _accessToken;
    if (token != null && DateTime.now().isBefore(_accessExpiry!)) {
      return Future.value(token);
    }
    // Jamais deux renouvellements à la fois : le serveur y verrait un jeton volé.
    return _renewal ??= _renew().whenComplete(() => _renewal = null);
  }

  Future<String> _renew() async {
    final used = _refreshToken;
    if (used == null) throw const ApiException(ApiFailure.unauthorized);
    final SessionTokens tokens;
    try {
      tokens = await _api.renew(used);
    } on ApiException catch (error) {
      if (error.failure == ApiFailure.unauthorized && _refreshToken == used) {
        await _close();
      }
      rethrow;
    }
    // Déconnexion ou autre compte pendant l'attente.
    if (_refreshToken != used) {
      throw const ApiException(ApiFailure.unauthorized);
    }
    await _accept(tokens);
    return tokens.accessToken;
  }

  Future<void> _accept(SessionTokens tokens) {
    _email = tokens.email;
    _name = tokens.name;
    _emailVerified = tokens.emailVerified;
    _refreshToken = tokens.refreshToken;
    _accessToken = tokens.accessToken;
    _accessExpiry = DateTime.now().add(tokens.lifetime - _margin);
    return _saveSession();
  }

  Future<void> _saveSession() => _save(
    jsonEncode({
      'email': _email,
      'name': ?_name,
      'emailVerified': _emailVerified,
      'refreshToken': _refreshToken,
    }),
  );

  Future<void> _close() {
    _email = null;
    _name = null;
    _unseenNews = 0;
    _emailVerified = false;
    _refreshToken = null;
    _accessToken = null;
    _favorites = const {};
    _revision++;
    _notify();
    return _save(null);
  }

  Future<void> _save(String? value) async {
    try {
      await _store.write(value);
    } on Exception {
      // Sans stockage, la session vaut jusqu'à la fermeture de l'application.
    }
  }

  void _notify() {
    if (!_disposed) notifyListeners();
  }

  @override
  void dispose() {
    _disposed = true;
    super.dispose();
  }
}
