import 'dart:async';
import 'dart:convert';
import 'dart:typed_data';

import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:jobkibar/data/api_client.dart';
import 'package:jobkibar/data/personal_files.dart';
import 'package:jobkibar/data/session_store.dart';

/// Stockage de session en mémoire.
class MemorySessionStore implements SessionStore {
  MemorySessionStore([this.value]);

  String? value;

  @override
  Future<String?> read() async => value;

  @override
  Future<void> write(String? value) async => this.value = value;
}

/// Fichiers du téléphone en mémoire. [photo] et [pdf] sont ce que la personne choisit.
class MemoryDeviceFiles implements DeviceFiles {
  final Map<String, Uint8List> stored = {};
  final List<String> shared = [];
  final List<PersonalFile> saved = [];

  /// Vrai si la personne renonce à enregistrer.
  bool saveRefused = false;
  Uint8List? photo;
  PersonalFile? pdf;
  Uint8List? proof;

  @override
  Future<Uint8List?> read(String owner, String name) async =>
      stored['$owner/$name'];

  @override
  Future<void> write(String owner, String name, Uint8List? content) async {
    if (content == null) {
      stored.remove('$owner/$name');
    } else {
      stored['$owner/$name'] = content;
    }
  }

  @override
  Future<void> clear(String owner) async =>
      stored.removeWhere((path, _) => path.startsWith('$owner/'));

  @override
  Future<Uint8List?> pickPhoto() async => photo;

  @override
  Future<Uint8List?> pickProof() async => proof;

  @override
  Future<PersonalFile?> pickPdf() async => pdf;

  @override
  Future<void> sharePdf(PersonalFile file) async => shared.add(file.name);

  @override
  Future<bool> savePdf(PersonalFile file) async {
    if (saveRefused) return false;
    saved.add(file);
    return true;
  }
}

/// API simulée : mêmes chemins et mêmes champs que docs/development/API.md.
class FakeApi {
  FakeApi({this.noticeCount = 3});

  int noticeCount;

  /// Traduction anglaise relue, présente sur l'avis 0.
  bool translated = false;

  /// Statut imposé à toutes les réponses ; 0 simule l'absence de réseau.
  int? forcedStatus;

  /// Réponse retenue tant que ce jalon n'est pas franchi, pour les tests de concurrence.
  Future<void> Function(Uri uri)? gate;
  final List<Uri> requests = [];

  /// Contenu renvoyé pour tout document, et taille annoncée dans l'avis.
  List<int> document = utf8.encode('%PDF-1.4');
  int documentSize = 8;

  /// Mot de passe de chaque compte candidat.
  final Map<String, String> accounts = {};
  final List<String> favorites = [];

  /// Avis favoris dont la date limite est passée, ou retirés par JobKibar.
  final Set<String> expired = {};
  final Set<String> withdrawn = {};

  /// Recherches enregistrées, telles que le serveur les renvoie.
  final List<Map<String, Object?>> searches = [];

  /// Aide à la rédaction : proposée, ouverte, acceptée, et lettres demandées telles que reçues. Trois par mois.
  bool lettersOffered = false;
  bool lettersOpen = true;
  bool letterConsent = false;
  int lettersUsed = 0;

  /// Relectures de CV, deux par mois : demandes telles que reçues, et réponse à donner selon la demande.
  int cvUsed = 0;
  final List<Map<String, Object?>> cvOrders = [];
  List<Map<String, Object?>> Function(List<Map<String, Object?>> parts)?
  cvSuggestions;
  final List<Map<String, Object?>> letterOrders = [];

  /// Entretiens simulés, un par mois et deux bilans : demandes telles que reçues.
  final List<Map<String, Object?>> interviewOrders = [];
  final List<Map<String, Object?>> interviewReviews = [];

  /// Statut imposé à la prochaine rédaction.
  int? letterStatus;

  /// Abonnement Premium renvoyé par le serveur.
  String? premiumUntil;
  bool premiumOnSale = true;

  /// Opérateurs à qui payer par dépôt, `pays/opérateur`, et demandes, la plus récente d'abord.
  List<String> depositOptions = [];
  final List<Map<String, Object?>> purchases = [];

  /// Corps brut des preuves reçues, et refus de la prochaine.
  final List<String> declarations = [];
  int? declarationStatus;

  /// Publicités en cours, par emplacement, telles que le serveur les renvoie.
  final Map<String, List<Map<String, Object?>>> campaigns = {};

  /// Consigne du serveur sur la régie extérieure ; `null` : champ absent, comme sur un serveur plus ancien.
  bool? networkAds;

  /// Affichages et clics reçus, par exemple `ad-1/views`.
  final List<String> campaignEvents = [];

  /// Langue reçue avec chaque réglage d'alerte.
  final List<Object?> alertLanguages = [];

  /// Code envoyé à une adresse, et langue de chaque e-mail.
  static const emailCode = '012345';
  final List<String> emails = [];
  bool emailVerified = false;

  String? name;
  String? phone;

  /// Conditions acceptées à la dernière inscription.
  String? termsVersion;

  /// Notifications telles que le serveur les renvoie, et réglages enregistrés.
  final List<Map<String, Object?>> notifications = [];
  Map<String, Object?> notificationSettings = {
    'deadlineReminders': true,
    'noticeUpdates': true,
    'mutedTypes': const <String>[],
    'frequency': 'IMMEDIATE',
  };

  /// Organismes suivis ; `org-2` en est un autre que celui des avis.
  final List<String> followed = [];

  /// Candidatures suivies, telles que le serveur les renvoie.
  final List<Map<String, Object?>> applications = [];

  /// Seuls jetons acceptés ; chaque connexion ou renouvellement les remplace.
  String? accessToken;
  String? refreshToken;
  int _tokens = 0;

  /// Corps des signalements acceptés.
  final List<Object?> reports = [];

  late final ApiClient client = ApiClient(
    Uri.parse('https://api.exemple.test'),
    httpClient: MockClient(_handle),
  );

  /// Sans les demandes du seul nombre d'offres, faites par la page des filtres.
  Iterable<Uri> get noticeSearches => requests.where(
    (uri) =>
        uri.path.endsWith('/public/notices') &&
        uri.queryParameters['size'] != '1',
  );

  Map<String, List<String>> get lastSearch =>
      noticeSearches.last.queryParametersAll;

  Future<http.Response> _handle(http.Request request) async {
    final uri = request.url;
    requests.add(uri);
    await gate?.call(uri);
    final status = forcedStatus;
    if (status == 0) throw http.ClientException('hors ligne');
    if (status != null) return http.Response('{}', status);
    final segments = uri.pathSegments;
    if (segments case ['api', 'v1', 'auth', ...final path]) {
      return _auth(path.join('/'), jsonDecode(request.body) as Map);
    }
    if (segments case ['api', 'v1', 'candidate' || 'account', ...]) {
      if (request.headers['Authorization'] != 'Bearer $accessToken') {
        return http.Response('{}', 401);
      }
      return _account(request);
    }
    return switch (segments) {
      ['api', 'v1', 'health'] =>
        uri.host == '10.0.0.5'
            ? _json({'status': 'UP'})
            : throw http.ClientException('injoignable'),
      ['api', 'v1', 'public', 'campaigns'] => _campaigns(uri),
      ['api', 'v1', 'public', 'campaigns', final id, 'views' || 'clicks']
          when request.method == 'POST' =>
        () {
          campaignEvents.add('$id/${segments.last}');
          return http.Response('', 204);
        }(),
      ['api', 'v1', 'public', 'campaigns', _, 'images', 'broken'] =>
        http.Response('{}', 404),
      ['api', 'v1', 'public', 'campaigns', _, 'images', _] =>
        http.Response.bytes(_pixel, 200),
      ['api', 'v1', 'public', 'assistance'] => _json({
        'letters': lettersOffered,
        'cv': lettersOffered,
        'interviews': lettersOffered,
      }),
      ['api', 'v1', 'public', 'premium', 'plans'] => _page(uri, [
        _plan('plan-1', 1, 30, 500),
        _plan('plan-3', 3, 90, 1200),
      ]),
      ['api', 'v1', 'public', 'premium', 'deposits'] => _json([
        for (final option in depositOptions)
          {
            'accountId': option,
            'method': option.split('/').last,
            'countryCode': option.split('/').first,
            'countryFr': option.startsWith('BF') ? 'Burkina Faso' : 'Mali',
            'countryEn': option.startsWith('BF') ? 'Burkina Faso' : 'Mali',
          },
      ]),
      ['api', 'v1', 'public', 'countries'] => _page(uri, [
        _reference('BF', 'Burkina Faso', 'Burkina Faso'),
        _reference('ML', 'Mali', 'Mali'),
        _reference('NE', 'Niger', 'Niger'),
      ]),
      ['api', 'v1', 'public', 'categories'] => _page(uri, [
        _reference('SANTE_SOCIAL', 'Santé et action sociale', 'Health'),
      ]),
      ['api', 'v1', 'public', 'organizations'] => _page(uri, [
        {'id': 'org-1', 'name': 'Clinique Exemple', 'acronym': 'CE'},
      ]),
      ['api', 'v1', 'public', 'notices'] => _page(uri, [
        for (var index = 0; index < noticeCount; index++)
          {
            ...notice(index),
            'translation': translated && index == 0
                ? {'language': 'EN', 'title': 'Notice number 0'}
                : null,
          },
      ]),
      ['api', 'v1', 'public', 'notices', final id] => _json({
        ...notice(int.parse(id)),
        'description': 'Texte original <b>brut</b>',
        'sourceName': 'Site officiel',
        'sourceUrl': 'https://exemple.test/avis/$id',
        'applicationUrl': id == '2' ? 'https://exemple.test/postuler' : null,
        // L'avis 0 n'a aucun document.
        'documents': [
          if (id != '0')
            {
              'id': 'doc-1',
              'kind': 'AVIS_ORIGINAL',
              'fileName': 'avis.pdf',
              'size': documentSize,
            },
        ],
        'translation': translated && id == '0'
            ? {
                'language': 'EN',
                'title': 'Notice number 0',
                'description': 'Translated <b>text</b>',
              }
            : null,
      }),
      ['api', 'v1', 'public', 'notices', _, 'documents', 'doc-1'] =>
        http.Response.bytes(document, 200),
      ['api', 'v1', 'public', 'notices', _, 'reports']
          when request.method == 'POST' =>
        () {
          reports.add(jsonDecode(request.body));
          return http.Response('', 204);
        }(),
      _ => http.Response('{}', 404),
    };
  }

  http.Response _auth(String path, Map<Object?, Object?> body) {
    final email = body['email'] as String?;
    final password = body['password'] as String?;
    switch (path) {
      case 'candidate/register':
        if (accounts.containsKey(email)) return http.Response('{}', 409);
        accounts[email!] = password!;
        _setProfile(body);
        termsVersion = body['termsVersion'] as String?;
        return _session(email, 201);
      case 'candidate/login':
        final address = body['phone'] == null
            ? email
            : body['phone'] == phone
            ? accounts.keys.single
            : null;
        if (accounts[address] != password) return http.Response('{}', 401);
        return _session(address!);
      case 'candidate/password-reset/request':
        if (accounts.containsKey(email)) {
          emails.add('$email ${body['language']}');
        }
        return http.Response('', 204);
      case 'candidate/password-reset':
        if (!accounts.containsKey(email) || body['code'] != emailCode) {
          return _refused('InvalidCode');
        }
        accounts[email!] = body['newPassword'] as String;
        emailVerified = true;
        return _session(email);
      case 'refresh':
        if (body['refreshToken'] != refreshToken) {
          return http.Response('{}', 401);
        }
        return _session(accounts.keys.single);
      case 'logout':
        refreshToken = null;
        return http.Response('', 204);
    }
    return http.Response('{}', 404);
  }

  /// Comme l'API, une valeur vide efface la précédente.
  void _setProfile(Map<Object?, Object?> body) {
    String? read(String key) => switch (body[key] as String? ?? '') {
      '' => null,
      final value => value,
    };
    name = read('fullName');
    phone = read('phone');
  }

  http.Response _session(String email, [int status = 200]) {
    _tokens++;
    accessToken = 'acces-$_tokens';
    refreshToken = 'renouvellement-$_tokens';
    return _json({
      'accessToken': accessToken,
      'refreshToken': refreshToken,
      'expiresIn': 900,
      'user': {
        'email': email,
        'fullName': name,
        'phone': phone,
        'emailVerified': emailVerified,
      },
    }, status);
  }

  static final List<int> _pixel = base64Decode(
    'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==',
  );

  http.Response _campaigns(Uri uri) => _json({
    'campaigns': campaigns[uri.queryParameters['placement']] ?? const [],
    'networkAds': ?networkAds,
  });

  static Map<String, Object?> campaign(
    String id, {
    String? url = 'https://annonceur.test/',
    String? imageId,
    bool english = false,
  }) => {
    'id': id,
    'advertiserName': 'École Exemple',
    'titleFr': 'Formation $id',
    'textFr': 'Inscriptions ouvertes.',
    'titleEn': english ? 'Training $id' : null,
    'textEn': english ? 'Enrol now.' : null,
    'targetUrl': url,
    'image': imageId == null
        ? null
        : {'id': imageId, 'size': 70, 'width': 1200, 'height': 600},
  };

  http.Response _account(http.Request request) {
    final email = accounts.keys.single;
    if (request.url.path.endsWith('/declaration')) return _declare(request);
    final body = request.body.isEmpty ? null : jsonDecode(request.body) as Map;
    switch (request.url.pathSegments.skip(2).toList()) {
      case ['account', 'password']:
        if (body!['currentPassword'] != accounts[email]) return _wrongPassword;
        accounts[email] = body['newPassword'] as String;
        return _session(email);
      case ['candidate', 'account', 'profile']:
        _setProfile(body!);
        return http.Response('', 204);
      case ['candidate', 'notifications']:
        return _json({
          'unseen': notifications
              .where((notification) => notification['unseen'] == true)
              .length,
          'notifications': notifications,
        });
      case ['candidate', 'notifications', 'seen']:
        for (final notification in notifications) {
          notification['unseen'] = false;
        }
        return http.Response('', 204);
      case ['candidate', 'notifications', 'settings']:
        if (request.method == 'GET') return _json(notificationSettings);
        notificationSettings = {...body!.cast<String, Object?>()};
        return http.Response('', 204);
      case ['candidate', 'account', 'email-verification', 'request']:
        if (emailVerified) return http.Response('{}', 409);
        emails.add('$email ${body!['language']}');
        return http.Response('', 204);
      case ['candidate', 'account', 'email-verification']:
        if (body!['code'] != emailCode) return _refused('InvalidCode');
        emailVerified = true;
        return http.Response('', 204);
      case ['candidate', 'account', 'deletion']:
        if (body!['password'] != accounts[email]) return _wrongPassword;
        accounts.clear();
        return http.Response('', 204);
      case ['candidate', 'campaigns']:
        return premiumUntil == null
            ? _campaigns(request.url)
            : _json({'campaigns': const <Object>[]});
      case ['candidate', 'premium']:
        return _json({
          'active': premiumUntil != null,
          'until': premiumUntil,
          'onSale': premiumOnSale,
        });
      case ['candidate', 'premium', 'payments']:
        return _page(request.url, purchases);
      case ['candidate', 'premium', 'payments', final reference]:
        return _json(
          purchases.firstWhere((item) => item['reference'] == reference),
        );
      case ['candidate', 'premium', 'deposits']:
        final wave = '${body!['accountId']}'.endsWith('WAVE');
        purchases.insert(0, {
          'reference': 'JK-PAY-${purchases.length + 1}',
          'status': 'EN_ATTENTE',
          'amount': body['price'],
          'method': '${body['accountId']}'.split('/').last,
          'planFr': body['planId'] == 'plan-1' ? '1 mois' : '3 mois',
          'planEn': body['planId'] == 'plan-1' ? '1 month' : '3 months',
          'startsAt': null,
          'endsAt': null,
          'deposit': {
            'status': 'ATTENDU',
            'accountNumber': '70 00 00 00',
            'accountHolder': 'JobKibar',
            'ussdCode': wave ? null : '*144*2*1*70000000*${body['price']}#',
            'transactionId': null,
            'refusalReason': null,
          },
        });
        return _json(purchases.first, 201);
      case ['candidate', 'applications']:
        return _json({
          'editable': premiumUntil != null,
          'applications': applications,
        });
      case ['candidate', 'applications', final id]:
        final index = applications.indexWhere((item) => item['noticeId'] == id);
        final previous = index < 0 ? null : applications.removeAt(index);
        if (request.method == 'DELETE') return http.Response('', 204);
        if (premiumUntil == null) {
          if (previous != null) applications.insert(index, previous);
          return http.Response('{}', 403);
        }
        final date = body!['date'];
        applications.insert(0, {
          'noticeId': id,
          'title': 'Avis numéro $id',
          'organizationName': 'Clinique Exemple',
          'open': true,
          'sentOn': previous?['sentOn'],
          'interviewOn': previous?['interviewOn'],
          'answeredOn': null,
          'deadline': previous?['deadline'],
          'categoryCode': 'SANTE_SOCIAL',
          'interviewTime': body['interviewTime'],
          'interviewPlace': body['interviewPlace'],
          'replies': body['replies'],
          'status': body['status'],
          'note': body['note'],
          ...switch (body['status']) {
            'ENVOYEE' => {'sentOn': date},
            'ENTRETIEN' => {'interviewOn': date},
            'ACCEPTEE' || 'REFUSEE' => {'answeredOn': date},
            _ => const {},
          },
        });
        return http.Response('', 204);
      case ['candidate', 'interview-guides']:
        final english = request.url.queryParameters['language'] == 'en';
        return _json([
          _guide('GENERAL', english ? 'All occupations' : 'Tous les métiers'),
          _guide('ADMINISTRATION', 'Administration', premium: true),
          _guide('SANTE_SOCIAL', 'Santé et action sociale', premium: true),
        ]);
      case ['candidate', 'assistance']:
        return _json({
          'open': lettersOpen,
          'consent': letterConsent,
          'recipientFr': 'un prestataire d’essai.',
          'recipientEn': 'a test provider.',
          'letterLimit': 3,
          'lettersUsed': lettersUsed,
          'cvLimit': 2,
          'cvUsed': cvUsed,
          'interviewLimit': 1,
          'interviewsUsed': interviewOrders.length,
          'interviewReviewLimit': 2,
          'interviewReviewsUsed': interviewReviews.length,
        });
      case ['candidate', 'assistance', 'consent']:
        letterConsent = request.method == 'PUT';
        return http.Response('', 204);
      case ['candidate', 'assistance', 'letters']:
        if (letterStatus case final status?) return http.Response('{}', status);
        letterOrders.add(body!.cast<String, Object?>());
        lettersUsed++;
        return _json({
          'subject': 'Candidature au poste d’infirmier',
          'body':
              'Madame, Monsieur,\n\nTexte reçu $lettersUsed.\n\nCordialement,',
          'missing': ['Permis de conduire'],
          'letterLimit': 3,
          'lettersUsed': lettersUsed,
        });
      case ['candidate', 'assistance', 'cv']:
        if (letterStatus case final status?) return http.Response('{}', status);
        final order = body!.cast<String, Object?>();
        cvOrders.add(order);
        cvUsed++;
        return _json({
          'suggestions': cvSuggestions!(
            (order['parts']! as List).cast<Map<String, Object?>>(),
          ),
          'advice': ['Précisez la taille de votre équipe.'],
          'limit': 2,
          'used': cvUsed,
        });
      case ['candidate', 'assistance', 'interviews']:
        if (letterStatus case final status?) return http.Response('{}', status);
        interviewOrders.add(body!.cast<String, Object?>());
        return _json({
          'questions': [
            {'question': 'Présentez-vous.', 'hint': 'Un résumé court.'},
            {'question': 'Pourquoi ce poste ?', 'hint': 'Votre motivation.'},
            {
              'question': 'Une caisse est fausse : que faites-vous ?',
              'hint': '',
            },
          ],
          'limit': 1,
          'used': interviewOrders.length,
        });
      case ['candidate', 'assistance', 'interviews', 'review']:
        if (letterStatus case final status?) return http.Response('{}', status);
        interviewReviews.add(body!.cast<String, Object?>());
        return _json({
          'summary': 'Bon début, bilan ${interviewReviews.length}.',
          'comments': [
            for (final (i, answer) in (body['answers']! as List).indexed)
              {
                'number': i + 1,
                'good': (answer as Map)['answer'] == ''
                    ? ''
                    : 'Réponse claire.',
                'improve': 'Ajoutez un exemple.',
                'example': 'Je tiens la caisse depuis [nombre] ans.',
              },
          ],
          'oral': ['Parlez lentement.'],
          'limit': 2,
          'used': interviewReviews.length,
        });
      case ['candidate', 'saved-searches']:
        if (request.method == 'GET') return _page(request.url, searches);
        if (searches.length == 10) return http.Response('{}', 409);
        alertLanguages.add(body!['language']);
        final organizationId = body['organizationId'];
        searches.insert(0, {
          for (final MapEntry(:key, :value) in body.entries)
            if (key != 'language' && key != 'organizationId')
              key as String: value == '' ? null : value,
          'id': 'recherche-${searches.length}',
          'organization': organizationId == null
              ? null
              : {'id': organizationId, 'name': 'Clinique Exemple'},
        });
        return _json(searches.first, 201);
      case ['candidate', 'saved-searches', final id]:
        final index = searches.indexWhere((search) => search['id'] == id);
        if (request.method == 'DELETE') {
          if (index >= 0) searches.removeAt(index);
          return http.Response('', 204);
        }
        if (index < 0) return http.Response('{}', 404);
        alertLanguages.add(body!['language']);
        searches[index]['alertEnabled'] = body['alertEnabled'];
        return _json(searches[index]);
      case ['candidate', 'favorites', 'ids']:
        return _json({'noticeIds': favorites, 'organizationIds': followed});
      case ['candidate', 'favorites']:
        return _page(request.url, [
          for (final id in favorites)
            {
              'noticeId': id,
              'availability': withdrawn.contains(id)
                  ? 'RETIRE'
                  : expired.contains(id)
                  ? 'EXPIRE'
                  : 'OUVERT',
              'notice': withdrawn.contains(id) ? null : notice(int.parse(id)),
            },
        ]);
      case ['candidate', 'favorites', 'organizations']:
        return _page(request.url, [
          for (final id in followed)
            {
              'organization': {
                'id': id,
                'name': id == 'org-1' ? 'Clinique Exemple' : 'Banque Exemple',
              },
              'country': id == 'org-1'
                  ? _reference('BF', 'Burkina Faso', 'Burkina Faso')
                  : null,
              'sector': id == 'org-1' ? 'ENTREPRISE_PRIVEE' : null,
              'openNotices': id == 'org-1' ? 3 : 0,
            },
        ]);
      case ['candidate', 'favorites', 'organizations', final id]:
        followed.remove(id);
        if (request.method == 'PUT') followed.insert(0, id);
        return http.Response('', 204);
      case ['candidate', 'favorites', final id]:
        favorites.remove(id);
        if (request.method == 'PUT') favorites.insert(0, id);
        return http.Response('', 204);
    }
    return http.Response('{}', 404);
  }

  Map<String, Object?> _guide(
    String code,
    String title, {
    bool premium = false,
  }) {
    final locked = premium && premiumUntil == null;
    return {
      'code': code,
      'title': title,
      'questionCount': 1,
      'locked': locked,
      'sections': [
        if (!locked)
          {
            'title': 'Avant l’entretien',
            'items': ['Relisez l’avis.'],
          },
      ],
      'questions': [
        if (!locked)
          {
            'question': 'Question $code ?',
            'advice': 'Conseil $code',
            'answer': 'Réponse $code',
          },
      ],
    };
  }

  http.Response _declare(http.Request request) {
    if (declarationStatus case final status?) {
      return http.Response('{}', status);
    }
    declarations.add(latin1.decode(request.bodyBytes));
    decide('A_VERIFIER');
    return _json(purchases.first);
  }

  /// Fait avancer la dernière demande, comme un administrateur.
  void decide(String status, {String? reason}) {
    final purchase = purchases.first;
    purchase['status'] = switch (status) {
      'VALIDE' => 'CONFIRME',
      'REFUSE' => 'ECHOUE',
      _ => 'EN_ATTENTE',
    };
    if (status == 'VALIDE') {
      purchase['startsAt'] = '2026-12-30T12:00:00Z';
      purchase['endsAt'] = premiumUntil = '2099-01-29T12:00:00Z';
    }
    (purchase['deposit']! as Map)
      ..['status'] = status
      ..['transactionId'] = '9487563210'
      ..['refusalReason'] = reason;
  }

  static Map<String, Object?> _plan(
    String id,
    int months,
    int days,
    int price,
  ) => {
    'id': id,
    'nameFr': '$months mois',
    'nameEn': '$months month${months == 1 ? '' : 's'}',
    'durationDays': days,
    'price': price,
  };

  /// Notification pas encore vue, arrivée à l'instant.
  static Map<String, Object?> notification(
    String type, [
    Map<String, Object?> values = const {},
  ]) => {
    'type': type,
    'at': DateTime.now().toUtc().toIso8601String(),
    'unseen': true,
    ...values,
  };

  static http.Response get _wrongPassword => _refused('WrongPassword');

  static http.Response _refused(String code) => _json({
    'errors': [
      {'code': code},
    ],
  }, 400);

  static Map<String, Object?> _reference(String code, String fr, String en) => {
    'code': code,
    'nameFr': fr,
    'nameEn': en,
  };

  /// L'avis 0 ne porte que les champs obligatoires.
  static Map<String, Object?> notice(int index) => {
    'id': '$index',
    'title': 'Avis numéro $index',
    'language': 'FR',
    'organization': {
      'id': 'org-1',
      'name': 'Clinique Exemple',
      'acronym': null,
    },
    'country': _reference('BF', 'Burkina Faso', 'Burkina Faso'),
    'category': _reference('SANTE_SOCIAL', 'Santé et action sociale', 'Health'),
    'type': index == 0 ? null : 'STAGE',
    'locality': index == 0 ? null : 'Ouagadougou',
    'educationLevel': index == 0 ? null : 'BEPC',
    'positionCount': index == 0 ? null : 4,
    'publicationDate': '2026-12-28',
    'deadline': index == 0 ? null : '2099-01-15',
    'publishedAt': '2026-12-28T10:00:00Z',
  };

  static http.Response _page(Uri uri, List<Map<String, Object?>> all) {
    final page = int.parse(uri.queryParameters['page'] ?? '0');
    final size = int.parse(uri.queryParameters['size'] ?? '20');
    return _json({
      'content': all.skip(page * size).take(size).toList(),
      'page': page,
      'size': size,
      'totalElements': all.length,
      'totalPages': (all.length / size).ceil(),
    });
  }

  static http.Response _json(Object body, [int status = 200]) =>
      http.Response.bytes(utf8.encode(jsonEncode(body)), status);
}
