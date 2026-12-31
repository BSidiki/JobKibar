import 'dart:async';
import 'dart:convert';

import 'package:flutter/foundation.dart';

import 'api_client.dart';
import 'campaign.dart';
import 'candidacy.dart';
import 'interview_guide.dart';
import 'cv_review.dart';
import 'interview_practice.dart';
import 'letter.dart';
import 'models.dart';
import 'notice_query.dart';
import 'notifications.dart';
import 'premium_status.dart';
import 'purchase.dart';
import 'saved_search.dart';
import 'session_store.dart';

/// Compte candidat connecté, ses avis favoris et les organismes qu'il suit. L'application reste utilisable sans compte.
class AccountController extends ChangeNotifier {
  AccountController(this._api, this._store);

  /// Marge avant l'expiration annoncée du jeton d'accès.
  static const _margin = Duration(seconds: 30);

  final ApiClient _api;
  final SessionStore _store;

  String? _email;
  String? _name;
  String? _phone;
  bool _emailVerified = false;

  /// Faux si la personne a refusé que ce téléphone garde sa session.
  bool _remember = true;
  int _unseen = 0;
  PremiumStatus? _premium;
  String? _refreshToken;
  String? _accessToken;
  DateTime? _accessExpiry;
  ({bool letters, bool cv, bool interviews}) _writing = (
    letters: false,
    cv: false,
    interviews: false,
  );
  Future<String>? _renewal;
  Set<String> _favorites = const {};
  Set<String> _followed = const {};
  final Set<String> _changing = {};

  /// Franchi une fois la session de la dernière ouverture relue, qu'il y en ait une ou non.
  final Completer<void> _restored = Completer();

  /// Augmente à chaque changement : une liste demandée avant lui n'est plus à jour.
  int _revision = 0;
  bool _disposed = false;

  bool get signedIn => _refreshToken != null;

  /// `null` sans compte connecté.
  String? get email => _email;

  /// Nom et prénoms donnés par la personne, ou `null`.
  String? get name => _name;

  /// Numéro international donné par la personne, ou `null`.
  String? get phone => _phone;

  /// Notifications arrivées depuis leur dernière ouverture.
  int get unseenNotifications => _unseen;

  /// Faux pour un abonné, si l'offre est fermée, ou tant que le serveur n'a pas répondu.
  bool get premiumProposed =>
      !signedIn ||
      switch (_premium) {
        final status? => status.until == null && status.onSale,
        null => false,
      };

  /// Vrai si l'abonnement est en cours, d'après la dernière réponse du serveur.
  bool get subscriber => _premium?.until != null;

  /// Vrai si des publicités extérieures peuvent s'afficher. Dans le doute, avant la réponse du serveur, aucune : un abonné ne doit
  /// jamais en voir.
  bool get adsAllowed =>
      _restored.isCompleted && (!signedIn || (_premium != null && !subscriber));

  /// Vrai une fois l'adresse confirmée par un code.
  bool get emailVerified => _emailVerified;

  bool isFavorite(String noticeId) => _favorites.contains(noticeId);

  bool isFollowed(String organizationId) => _followed.contains(organizationId);

  /// Reprend la session de la dernière ouverture, même sans réseau.
  Future<void> start() async {
    final resumed = await _restore();
    if (!_restored.isCompleted) _restored.complete();
    _notify();
    if (!resumed) return;
    await Future.wait([loadFavorites(), countNotifications(), loadPremium()]);
  }

  Future<bool> _restore() async {
    try {
      final saved = await _store.read();
      if (saved == null || signedIn) return false;
      final json = jsonDecode(saved) as Json;
      _email = json['email'] as String;
      _name = json['name'] as String?;
      _phone = json['phone'] as String?;
      _emailVerified = json['emailVerified'] as bool? ?? false;
      _refreshToken = json['refreshToken'] as String;
      return true;
    } on Object {
      // Stockage illisible, par exemple après une restauration : il faut se reconnecter.
      _email = null;
      return false;
    }
  }

  /// Une inscription garde la session sur le téléphone, comme une connexion avec « Se souvenir de moi ».
  Future<void> register(
    String email,
    String password, {
    required String termsVersion,
    String name = '',
    String phone = '',
  }) async {
    final tokens = await _api.register(
      email,
      password,
      termsVersion: termsVersion,
      name: name,
      phone: phone,
    );
    _remember = true;
    await _open(tokens);
  }

  Future<void> setProfile({required String name, required String phone}) async {
    final trimmed = name.trim();
    await _authorized(
      (token) => _api.setProfile(token, name: trimmed, phone: phone),
    );
    if (!signedIn) return;
    _name = trimmed.isEmpty ? null : trimmed;
    _phone = phone.isEmpty ? null : phone;
    _notify();
    await _saveSession();
  }

  /// Se connecte par e-mail ou numéro international. Sans [remember], la session s'arrête à la fermeture de
  /// l'application.
  Future<void> signIn(
    String identifier,
    String password, {
    bool remember = true,
  }) async {
    final tokens = await _api.signIn(identifier, password);
    _remember = remember;
    await _open(tokens);
  }

  Future<void> requestPasswordReset(String email, String language) =>
      _api.requestPasswordReset(email, language);

  /// Connecte aussitôt la personne avec son nouveau mot de passe.
  Future<void> resetPassword(
    String email,
    String code,
    String replacement, {
    bool remember = true,
  }) async {
    final tokens = await _api.resetPassword(email, code, replacement);
    _remember = remember;
    await _open(tokens);
  }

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
    _followed = const {};
    _revision++;
    await _accept(tokens);
    _notify();
    await Future.wait([loadFavorites(), countNotifications(), loadPremium()]);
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
      _favorites = ids.notices;
      _followed = ids.organizations;
      _notify();
    } on ApiException {
      return;
    }
  }

  /// Compte les notifications pour la pastille de la cloche. Un échec est sans conséquence.
  Future<void> countNotifications() async {
    if (!signedIn) return;
    try {
      await notifications();
    } on ApiException {
      return;
    }
  }

  Future<CandidateNotifications> notifications() async {
    final loaded = await _authorized(_api.notifications);
    if (signedIn) _setUnseen(loaded.unseen);
    return loaded;
  }

  /// Sans effet sur l'écran en cas d'échec : elles seront comptées de nouveau à la prochaine ouverture.
  Future<void> markNotificationsSeen() async {
    try {
      await _authorized(_api.markNotificationsSeen);
      _setUnseen(0);
    } on ApiException {
      return;
    }
  }

  Future<NotificationSettings> notificationSettings() =>
      _authorized(_api.notificationSettings);

  Future<void> saveNotificationSettings(NotificationSettings settings) =>
      _authorized((token) => _api.saveNotificationSettings(token, settings));

  void _setUnseen(int count) {
    if (_unseen == count) return;
    _unseen = count;
    _notify();
  }

  Future<List<FollowedOrganization>> followedOrganizations() =>
      _authorized(_api.followedOrganizations);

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
  Future<CampaignOffer> campaigns(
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

  Future<PremiumStatus> premium() async {
    final status = await _authorized(_api.premium);
    if (signedIn) {
      _premium = status;
      _notify();
    }
    return status;
  }

  Future<List<Purchase>> purchases() => _authorized(_api.purchases);

  Future<Purchase> purchase(String reference) =>
      _authorized((token) => _api.purchase(token, reference));

  Future<Purchase> order(PremiumPlan plan, DepositOption option) =>
      _authorized((token) => _api.order(token, plan, option));

  Future<Purchase> declarePayment(
    String reference, {
    required String phone,
    required String transactionId,
    required Uint8List proof,
  }) => _authorized(
    (token) => _api.declarePayment(
      token,
      reference,
      phone: phone,
      transactionId: transactionId,
      proof: proof,
    ),
  );

  /// Pour savoir s'il faut encore présenter Premium. Un échec est sans conséquence.
  Future<void> loadPremium() async {
    if (!signedIn) return;
    try {
      await premium();
    } on ApiException {
      return;
    }
  }

  Future<Candidacies> candidacies() => _authorized(_api.candidacies);

  Future<void> saveCandidacy(
    String noticeId,
    CandidacyStatus status, {
    required DateTime? date,
    required String note,
    required List<CandidacyReply> replies,
    String? interviewTime,
    String interviewPlace = '',
  }) => _authorized(
    (token) => _api.saveCandidacy(
      token,
      noticeId,
      status,
      date: date,
      note: note,
      replies: replies,
      interviewTime: interviewTime,
      interviewPlace: interviewPlace,
    ),
  );

  Future<void> removeCandidacy(String noticeId) =>
      _authorized((token) => _api.removeCandidacy(token, noticeId));

  /// Vrai si le serveur sait rédiger des lettres. Faux tant qu'il n'a pas répondu : rien n'est alors proposé.
  bool get writesLetters => _writing.letters;

  bool get improvesCv => _writing.cv;

  bool get simulatesInterviews => _writing.interviews;

  /// Un échec est sans conséquence : la question est reposée à la prochaine occasion.
  Future<void> loadWritingOffer() async {
    if (_writing.letters) return;
    try {
      _writing = await _api.writingOffer();
    } on ApiException {
      return;
    }
    if (_writing.letters || _writing.cv) _notify();
  }

  Future<WritingHelp> writingHelp() => _authorized(_api.writingHelp);

  Future<void> setWritingConsent(bool given) =>
      _authorized((token) => _api.setWritingConsent(token, given));

  Future<Letter> writeLetter(LetterOrder order) =>
      _authorized((token) => _api.writeLetter(token, order));

  /// [name] n'est pas envoyé : il est retiré des textes.
  Future<CvReview> improveCv(CvReviewOrder order, String name) =>
      _authorized((token) => _api.improveCv(token, order, name));

  Future<InterviewPractice> startInterview(InterviewOrder order) =>
      _authorized((token) => _api.startInterview(token, order));

  /// [name] n'est pas envoyé : il est retiré des réponses.
  Future<PracticeReview> reviewInterview(
    InterviewPractice practice, {
    required String cv,
    required String name,
  }) => _authorized(
    (token) => _api.reviewInterview(token, practice, cv: cv, name: name),
  );

  Future<({List<InterviewGuide> guides, Uint8List content})> interviewGuides(
    String language,
  ) => _authorized((token) => _api.interviewGuides(token, language));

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
  Future<void> setFavorite(String noticeId, bool favorite) => _change(
    noticeId,
    isFavorite(noticeId),
    favorite,
    (kept) => _favorites = _with(_favorites, noticeId, kept),
    (token) => _api.setFavorite(token, noticeId, favorite),
  );

  /// Suit un organisme ou cesse de le suivre, comme [setFavorite].
  Future<void> setFollowed(String organizationId, bool followed) => _change(
    organizationId,
    isFollowed(organizationId),
    followed,
    (kept) => _followed = _with(_followed, organizationId, kept),
    (token) => _api.setFollowed(token, organizationId, followed),
  );

  Future<void> _change(
    String id,
    bool before,
    bool after,
    void Function(bool kept) apply,
    Future<void> Function(String token) call,
  ) async {
    if (!_changing.add(id)) return;
    void mark(bool kept) {
      _revision++;
      apply(kept);
      _notify();
    }

    mark(after);
    try {
      await _authorized(call);
    } on ApiException {
      if (signedIn) mark(before);
      rethrow;
    } finally {
      _changing.remove(id);
    }
  }

  static Set<String> _with(Set<String> ids, String id, bool kept) => {
    ...ids.where((other) => other != id),
    if (kept) id,
  };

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
    _phone = tokens.phone;
    _emailVerified = tokens.emailVerified;
    _refreshToken = tokens.refreshToken;
    _accessToken = tokens.accessToken;
    _accessExpiry = DateTime.now().add(tokens.lifetime - _margin);
    return _saveSession();
  }

  Future<void> _saveSession() => _save(
    _remember
        ? jsonEncode({
            'email': _email,
            'name': ?_name,
            'phone': ?_phone,
            'emailVerified': _emailVerified,
            'refreshToken': _refreshToken,
          })
        : null,
  );

  Future<void> _close() {
    _email = null;
    _name = null;
    _phone = null;
    _unseen = 0;
    _premium = null;
    _emailVerified = false;
    _refreshToken = null;
    _accessToken = null;
    _favorites = const {};
    _followed = const {};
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
