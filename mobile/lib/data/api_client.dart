import 'dart:async';
import 'dart:convert';
import 'dart:typed_data';

import 'package:http/http.dart' as http;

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

enum ApiFailure {
  offline,

  /// Saisie refusée ; [ApiException.reason] dit pourquoi.
  invalid,

  /// Identifiants refusés, ou session terminée.
  unauthorized,

  /// Fonction réservée aux abonnés Premium.
  premium,
  notFound,
  conflict,
  busy,
  server,
}

class ApiException implements Exception {
  const ApiException(this.failure, {this.reason});

  final ApiFailure failure;

  /// Code du premier champ refusé, par exemple `WrongPassword`.
  final String? reason;

  @override
  String toString() => 'ApiException(${failure.name})';
}

/// Accès à l'API. La session est gérée par `AccountController`, qui fournit les jetons.
class ApiClient {
  ApiClient(
    this.baseUrl, {
    http.Client? httpClient,
    this.timeout = const Duration(seconds: 20),
  }) : _http = httpClient ?? http.Client();

  static const int noticePageSize = 20;
  static const int _maxPageSize = 100;

  final Uri baseUrl;
  final Duration timeout;
  final http.Client _http;

  /// Vrai si une API JobKibar répond à cette autre adresse.
  Future<bool> answersAt(Uri address) async {
    final uri = address.replace(path: '/api/v1/health');
    try {
      final response = await _http.get(uri).timeout(const Duration(seconds: 8));
      return response.statusCode == 200 &&
          (jsonDecode(response.body) as Json)['status'] == 'UP';
    } on Object {
      return false;
    }
  }

  Future<List<Reference>> countries() => _references('countries');

  Future<List<Reference>> categories() => _references('categories');

  Future<PageOf<Organization>> organizations(String search) => _get(
    ['organizations'],
    {
      'size': ['30'],
      if (search.isNotEmpty) 'q': [search],
    },
    (json) => PageOf.fromJson(json, Organization.fromJson),
  );

  Future<PageOf<NoticeSummary>> notices(NoticeQuery query, {int page = 0}) =>
      _get(
        ['notices'],
        {
          ...query.toParameters(),
          'page': ['$page'],
          'size': ['$noticePageSize'],
        },
        (json) => PageOf.fromJson(json, NoticeSummary.fromJson),
      );

  /// Nombre d'avis qui répondent à cette recherche.
  Future<int> countNotices(NoticeQuery query) => _get(
    ['notices'],
    {
      ...query.toParameters(),
      'page': ['0'],
      'size': ['1'],
    },
    (json) => json['totalElements'] as int,
  );

  Future<NoticeDetail> notice(String id) =>
      _get(['notices', id], const {}, NoticeDetail.fromJson);

  /// Vrai si ce serveur sait rédiger des lettres.
  Future<({bool letters, bool cv, bool interviews})> writingOffer() => _get(
    ['assistance'],
    const {},
    (json) => (
      letters: json['letters'] == true,
      cv: json['cv'] == true,
      interviews: json['interviews'] == true,
    ),
  );

  /// Page web où Premium s'achète, servie à côté de l'API.
  Uri get premiumPage => baseUrl.replace(
    pathSegments: [
      ...baseUrl.pathSegments.where((segment) => segment.isNotEmpty),
      'premium',
      '',
    ],
  );

  Uri documentUri(String noticeId, String documentId) =>
      _uri(['public', 'notices', noticeId, 'documents', documentId]);

  /// Contenu d'un PDF d'origine. Sur un réseau lent, seul un silence de [timeout] interrompt la lecture.
  Future<Uint8List> document(
    String noticeId,
    NoticeDocument document, {
    Future<void>? abort,
    void Function(int received)? onProgress,
  }) async {
    final content = BytesBuilder(copy: false);
    final int status;
    try {
      final response = await _http
          .send(
            http.AbortableRequest(
              'GET',
              documentUri(noticeId, document.id),
              abortTrigger: abort,
            )..headers['Accept'] = 'application/pdf, application/problem+json',
          )
          .timeout(timeout);
      status = response.statusCode;
      await for (final part in response.stream.timeout(timeout)) {
        content.add(part);
        // Une réponse plus longue que prévu ne vient pas de JobKibar.
        if (content.length > document.size) break;
        onProgress?.call(content.length);
      }
    } on Exception {
      throw const ApiException(ApiFailure.offline);
    }
    if (status != 200) throw ApiException(_failureOf(status));
    if (content.length != document.size) {
      throw const ApiException(ApiFailure.server);
    }
    return content.takeBytes();
  }

  /// Publicités à montrer. Avec un compte, le serveur n'en renvoie aucune à un abonné Premium.
  Future<CampaignOffer> campaigns(
    Placement placement,
    Set<String> countries, {
    String? token,
  }) async => _parse(
    await _call(
      'GET',
      [token == null ? 'public' : 'candidate', 'campaigns'],
      token: token,
      parameters: {
        'placement': [placement.code],
        if (countries.isNotEmpty) 'country': [...countries],
      },
    ),
    CampaignOffer.fromJson,
  );

  Future<Uint8List> campaignImage(String campaignId, String imageId) async {
    final response = await _call('GET', [
      'public',
      'campaigns',
      campaignId,
      'images',
      imageId,
    ]);
    return response.bodyBytes;
  }

  Future<void> countCampaignView(String id) =>
      _call('POST', ['public', 'campaigns', id, 'views']);

  Future<void> countCampaignClick(String id) =>
      _call('POST', ['public', 'campaigns', id, 'clicks']);

  /// Signale une information incorrecte, sans compte.
  Future<void> report(
    String noticeId,
    ReportReason reason,
    String message,
  ) async {
    await _call(
      'POST',
      ['public', 'notices', noticeId, 'reports'],
      body: {
        'reason': reason.code,
        'message': message.isEmpty ? null : message,
      },
    );
  }

  Future<SessionTokens> register(
    String email,
    String password, {
    required String termsVersion,
    String name = '',
    String phone = '',
  }) => _session('candidate/register', {
    'email': email,
    'password': password,
    'fullName': name,
    'phone': phone,
    'termsVersion': termsVersion,
  });

  /// Une valeur vide efface la précédente.
  Future<void> setProfile(
    String token, {
    required String name,
    required String phone,
  }) => _call(
    'PUT',
    ['candidate', 'account', 'profile'],
    token: token,
    body: {'fullName': name, 'phone': phone},
  );

  /// Un numéro international désigne un téléphone ; tout le reste, une adresse e-mail.
  Future<SessionTokens> signIn(String identifier, String password) =>
      _session('candidate/login', {
        identifier.startsWith('+') ? 'phone' : 'email': identifier,
        'password': password,
      });

  /// Envoie un code à cette adresse, si elle a un compte. L'API ne dit pas si c'est le cas.
  Future<void> requestPasswordReset(String email, String language) => _call(
    'POST',
    ['auth', 'candidate', 'password-reset', 'request'],
    body: {'email': email, 'language': language},
  );

  Future<SessionTokens> resetPassword(
    String email,
    String code,
    String replacement,
  ) => _session('candidate/password-reset', {
    'email': email,
    'code': code,
    'newPassword': replacement,
  });

  Future<void> requestEmailVerification(String token, String language) => _call(
    'POST',
    ['candidate', 'account', 'email-verification', 'request'],
    token: token,
    body: {'language': language},
  );

  Future<void> verifyEmail(String token, String code) => _call(
    'POST',
    ['candidate', 'account', 'email-verification'],
    token: token,
    body: {'code': code},
  );

  /// Chaque jeton de renouvellement ne sert qu'une fois.
  Future<SessionTokens> renew(String refreshToken) =>
      _session('refresh', {'refreshToken': refreshToken});

  Future<void> signOut(String refreshToken) =>
      _call('POST', ['auth', 'logout'], body: {'refreshToken': refreshToken});

  /// Retire tous les jetons précédents, y compris [token].
  Future<SessionTokens> changePassword(
    String token,
    String current,
    String replacement,
  ) async => _parse(
    await _call(
      'POST',
      ['account', 'password'],
      token: token,
      body: {'currentPassword': current, 'newPassword': replacement},
    ),
    SessionTokens.fromJson,
  );

  Future<void> deleteAccount(String token, String password) => _call(
    'POST',
    ['candidate', 'account', 'deletion'],
    token: token,
    body: {'password': password},
  );

  Future<FavoriteIds> favoriteIds(String token) async => _parse(
    await _call('GET', ['candidate', 'favorites', 'ids'], token: token),
    FavoriteIds.fromJson,
  );

  Future<PageOf<Favorite>> favorites(String token, int page) async =>
      _favoritePage(token, const [], page, Favorite.fromJson);

  /// Le serveur en accepte moins qu'une page.
  Future<List<FollowedOrganization>> followedOrganizations(
    String token,
  ) async => (await _favoritePage(
    token,
    const ['organizations'],
    0,
    FollowedOrganization.fromJson,
  )).content;

  Future<PageOf<T>> _favoritePage<T>(
    String token,
    List<String> path,
    int page,
    T Function(Json) parse,
  ) async => _parse(
    await _call(
      'GET',
      ['candidate', 'favorites', ...path],
      token: token,
      parameters: {
        'page': ['$page'],
        'size': ['$_maxPageSize'],
      },
    ),
    (json) => PageOf.fromJson(json, parse),
  );

  Future<void> setFavorite(String token, String noticeId, bool favorite) =>
      _call(favorite ? 'PUT' : 'DELETE', [
        'candidate',
        'favorites',
        noticeId,
      ], token: token);

  Future<void> setFollowed(
    String token,
    String organizationId,
    bool followed,
  ) => _call(followed ? 'PUT' : 'DELETE', [
    'candidate',
    'favorites',
    'organizations',
    organizationId,
  ], token: token);

  Future<PremiumStatus> premium(String token) async => _parse(
    await _call('GET', ['candidate', 'premium'], token: token),
    PremiumStatus.fromJson,
  );

  /// Formules en vente et opérateurs à qui payer par dépôt.
  Future<PremiumOffer> premiumOffer() async {
    final (plans, options) = await (
      _get(
        ['premium', 'plans'],
        const {
          'size': ['$_maxPageSize'],
          'sort': ['durationDays'],
        },
        (json) => PageOf.fromJson(json, PremiumPlan.fromJson).content,
      ),
      _call('GET', [
        'public',
        'premium',
        'deposits',
      ]).then((response) => _parseList(response, DepositOption.fromJson)),
    ).wait;
    return PremiumOffer(plans: plans, options: options);
  }

  /// Dernières demandes payées par dépôt, la plus récente d'abord.
  Future<List<Purchase>> purchases(String token) async => _parse(
    await _call('GET', ['candidate', 'premium', 'payments'], token: token),
    (json) => [
      for (final item in json['content'] as List)
        if ((item as Json)['deposit'] != null) Purchase.fromJson(item),
    ],
  );

  Future<Purchase> purchase(String token, String reference) async => _parse(
    await _call('GET', [
      'candidate',
      'premium',
      'payments',
      reference,
    ], token: token),
    Purchase.fromJson,
  );

  /// Commence une demande. Le prix montré est renvoyé : le serveur refuse s'il a changé.
  Future<Purchase> order(
    String token,
    PremiumPlan plan,
    DepositOption option,
  ) async => _parse(
    await _call(
      'POST',
      ['candidate', 'premium', 'deposits'],
      token: token,
      body: {
        'planId': plan.id,
        'price': plan.price,
        'accountId': option.accountId,
      },
    ),
    Purchase.fromJson,
  );

  /// Envoie la preuve du paiement. [proof] est en JPEG.
  Future<Purchase> declarePayment(
    String token,
    String reference, {
    required String phone,
    required String transactionId,
    required Uint8List proof,
  }) async {
    final request =
        http.MultipartRequest(
            'POST',
            _uri([
              'candidate',
              'premium',
              'deposits',
              reference,
              'declaration',
            ]),
          )
          ..fields['senderPhone'] = phone
          ..fields['transactionId'] = transactionId
          ..files.add(
            http.MultipartFile.fromBytes(
              'proof',
              proof,
              filename: 'capture.jpg',
            ),
          );
    // Une capture part lentement sur un réseau faible.
    return _parse(await _send(request, token, timeout * 4), Purchase.fromJson);
  }

  Future<Candidacies> candidacies(String token) async => _parse(
    await _call('GET', ['candidate', 'applications'], token: token),
    Candidacies.fromJson,
  );

  Future<void> saveCandidacy(
    String token,
    String noticeId,
    CandidacyStatus status, {
    required DateTime? date,
    required String note,
    required List<CandidacyReply> replies,
    String? interviewTime,
    String interviewPlace = '',
  }) => _call(
    'PUT',
    ['candidate', 'applications', noticeId],
    token: token,
    body: {
      'status': status.code,
      'date': date == null ? null : calendarDay(date),
      'note': note,
      'interviewTime': interviewTime,
      'interviewPlace': interviewPlace,
      'replies': replies,
    },
  );

  Future<void> removeCandidacy(String token, String noticeId) =>
      _call('DELETE', ['candidate', 'applications', noticeId], token: token);

  /// Fiches d'entretien en français ou en anglais. Rend aussi le texte reçu, pour le garder sur le téléphone.
  Future<({List<InterviewGuide> guides, Uint8List content})> interviewGuides(
    String token,
    String language,
  ) async {
    final response = await _call(
      'GET',
      ['candidate', 'interview-guides'],
      token: token,
      parameters: {
        'language': [language],
      },
    );
    return (
      guides: _parseList(response, InterviewGuide.fromJson),
      content: response.bodyBytes,
    );
  }

  /// Le serveur en accepte bien moins qu'une page.
  Future<List<SavedSearch>> savedSearches(String token) async => _parse(
    await _call(
      'GET',
      ['candidate', 'saved-searches'],
      token: token,
      parameters: {
        'size': ['$_maxPageSize'],
      },
    ),
    (json) => PageOf.fromJson(json, SavedSearch.fromJson).content,
  );

  /// [language] : langue des e-mails d'alerte.
  Future<void> saveSearch(
    String token,
    String name,
    NoticeQuery query, {
    required bool alert,
    required String language,
  }) => _call(
    'POST',
    ['candidate', 'saved-searches'],
    token: token,
    body: {
      'name': name,
      'alertEnabled': alert,
      'language': language,
      'q': query.keywords,
      'country': [...?query.countries],
      'category': [...query.filters.categories],
      'type': [for (final type in query.filters.types) type.code],
      'sector': [for (final sector in query.filters.sectors) sector.code],
      'organizationId': query.filters.organization?.id,
      'educationLevel': query.filters.educationLevel,
      'locality': query.filters.locality,
    },
  );

  Future<void> setSearchAlert(
    String token,
    SavedSearch search, {
    required bool alert,
    required String language,
  }) => _call(
    'PUT',
    ['candidate', 'saved-searches', search.id],
    token: token,
    body: {'name': search.name, 'alertEnabled': alert, 'language': language},
  );

  Future<void> deleteSearch(String token, String id) =>
      _call('DELETE', ['candidate', 'saved-searches', id], token: token);

  Future<CandidateNotifications> notifications(String token) async => _parse(
    await _call('GET', ['candidate', 'notifications'], token: token),
    CandidateNotifications.fromJson,
  );

  Future<void> markNotificationsSeen(String token) =>
      _call('POST', ['candidate', 'notifications', 'seen'], token: token);

  Future<NotificationSettings> notificationSettings(String token) async =>
      _parse(
        await _call('GET', [
          'candidate',
          'notifications',
          'settings',
        ], token: token),
        NotificationSettings.fromJson,
      );

  Future<void> saveNotificationSettings(
    String token,
    NotificationSettings settings,
  ) => _call(
    'PUT',
    ['candidate', 'notifications', 'settings'],
    token: token,
    body: settings.toJson(),
  );

  Future<SessionTokens> _session(String path, Json body) async => _parse(
    await _call('POST', ['auth', ...path.split('/')], body: body),
    SessionTokens.fromJson,
  );

  Future<List<Reference>> _references(String path) => _get(
    [path],
    const {
      'size': ['$_maxPageSize'],
    },
    (json) => PageOf.fromJson(json, Reference.fromJson).content,
  );

  Uri _uri(
    List<String> path, [
    Map<String, List<String>> parameters = const {},
  ]) => baseUrl.replace(
    pathSegments: [
      ...baseUrl.pathSegments.where((segment) => segment.isNotEmpty),
      'api',
      'v1',
      ...path,
    ],
    queryParameters: parameters.isEmpty ? null : parameters,
  );

  Future<T> _get<T>(
    List<String> path,
    Map<String, List<String>> parameters,
    T Function(Json) parse,
  ) async => _parse(
    await _call('GET', ['public', ...path], parameters: parameters),
    parse,
  );

  static T _parse<T>(http.Response response, T Function(Json) parse) {
    try {
      return parse(jsonDecode(utf8.decode(response.bodyBytes)) as Json);
    } on FormatException {
      throw const ApiException(ApiFailure.server);
    } on TypeError {
      // Réponse d'une autre forme, par exemple un portail Wi-Fi ou un autre serveur.
      throw const ApiException(ApiFailure.server);
    }
  }

  static List<T> _parseList<T>(http.Response response, T Function(Json) parse) {
    try {
      return [
        for (final item in jsonDecode(utf8.decode(response.bodyBytes)) as List)
          parse(item as Json),
      ];
    } on FormatException {
      throw const ApiException(ApiFailure.server);
    } on TypeError {
      throw const ApiException(ApiFailure.server);
    }
  }

  Future<http.Response> _call(
    String method,
    List<String> path, {
    Map<String, List<String>> parameters = const {},
    String? token,
    Json? body,
  }) async {
    final request = http.Request(method, _uri(path, parameters));
    if (body != null) {
      request
        ..headers['Content-Type'] = 'application/json'
        ..body = jsonEncode(body);
    }
    return _send(request, token, timeout);
  }

  Future<http.Response> _send(
    http.BaseRequest request,
    String? token,
    Duration timeout,
  ) async {
    request.headers['Accept'] = 'application/json';
    if (token != null) request.headers['Authorization'] = 'Bearer $token';
    final http.Response response;
    try {
      response = await _http
          .send(request)
          .then(http.Response.fromStream)
          .timeout(timeout);
    } on Exception {
      // Pas de réseau, serveur injoignable, délai dépassé ou certificat refusé.
      throw const ApiException(ApiFailure.offline);
    }
    if (const {200, 201, 204}.contains(response.statusCode)) return response;
    throw ApiException(
      _failureOf(response.statusCode),
      reason: response.statusCode == 400 ? _reasonOf(response) : null,
    );
  }

  Future<WritingHelp> writingHelp(String token) async => _parse(
    await _call('GET', ['candidate', 'assistance'], token: token),
    WritingHelp.fromJson,
  );

  Future<void> setWritingConsent(String token, bool given) => _call(
    given ? 'PUT' : 'DELETE',
    ['candidate', 'assistance', 'consent'],
    token: token,
    body: given ? const {'textVersion': letterConsentVersion} : null,
  );

  /// La rédaction prend souvent une demi-minute : l'attente permise est plus longue.
  Future<Letter> writeLetter(String token, LetterOrder order) => _write(
    token,
    'letters',
    order.toJson(),
    (json) => Letter.written(order, json),
  );

  Future<CvReview> improveCv(String token, CvReviewOrder order, String name) =>
      _write(token, 'cv', order.toJson(name), order.read);

  Future<InterviewPractice> startInterview(
    String token,
    InterviewOrder order,
  ) => _write(
    token,
    'interviews',
    order.toJson(),
    (json) => InterviewPractice.started(order, json),
  );

  Future<PracticeReview> reviewInterview(
    String token,
    InterviewPractice practice, {
    required String cv,
    required String name,
  }) => _write(
    token,
    'interviews/review',
    practice.reviewOrder(cv, name),
    (json) => PracticeReview.received(practice, json),
  );

  Future<T> _write<T>(
    String token,
    String kind,
    Json body,
    T Function(Json) parse,
  ) async {
    final request =
        http.Request(
            'POST',
            _uri(['candidate', 'assistance', ...kind.split('/')]),
          )
          ..headers['Content-Type'] = 'application/json'
          ..body = jsonEncode(body);
    return _parse(await _send(request, token, timeout * 8), parse);
  }

  static String? _reasonOf(http.Response response) {
    try {
      final json = jsonDecode(utf8.decode(response.bodyBytes)) as Json;
      return ((json['errors'] as List).first as Json)['code'] as String;
    } on Object {
      return null;
    }
  }

  static ApiFailure _failureOf(int statusCode) => switch (statusCode) {
    400 => ApiFailure.invalid,
    401 => ApiFailure.unauthorized,
    403 => ApiFailure.premium,
    404 => ApiFailure.notFound,
    409 => ApiFailure.conflict,
    429 => ApiFailure.busy,
    _ => ApiFailure.server,
  };
}
