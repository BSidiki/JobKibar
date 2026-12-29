import 'dart:async';

import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:jobkibar/config.dart';
import 'package:jobkibar/data/api_client.dart';
import 'package:jobkibar/data/models.dart';
import 'package:jobkibar/data/notice_list_controller.dart';
import 'package:jobkibar/data/notice_query.dart';
import 'package:jobkibar/ui/formats.dart';

import 'fake_api.dart';

Matcher failsWith(ApiFailure failure) => throwsA(
  isA<ApiException>().having((error) => error.failure, 'failure', failure),
);

void main() {
  group('adresse de l’API', () {
    test('une version de production exige HTTPS', () {
      expect(parseApiUrl('http://10.0.2.2:8080', allowHttp: false), isNull);
      expect(parseApiUrl('http://10.0.2.2:8080', allowHttp: true), isNotNull);
      expect(parseApiUrl('https://exemple.test', allowHttp: false), isNotNull);
    });

    test('une adresse absente ou illisible est refusée', () {
      for (final value in ['', 'exemple.test', 'ftp://exemple.test', '::']) {
        expect(parseApiUrl(value, allowHttp: true), isNull, reason: value);
      }
    });
  });

  group('critères', () {
    test('sans choix, seul le tri est envoyé : tous les pays', () {
      expect(const NoticeQuery().toParameters(), {
        'sort': ['publishedAt,desc'],
      });
    });

    test('tous les filtres prennent les noms attendus par le serveur', () {
      final query = NoticeQuery(
        keywords: 'infirmier',
        countries: const {'BF', 'ML'},
        sort: NoticeSort.deadline,
        filters: NoticeFilters(
          categories: const {'SANTE_SOCIAL'},
          types: const {NoticeType.cdi, NoticeType.stage},
          organization: const Organization(id: 'org-1', name: 'Clinique'),
          educationLevel: 'BEPC',
          locality: 'Gao',
          publishedFrom: DateTime(2026, 1, 2),
          publishedTo: DateTime(2026, 12, 31),
          deadlineFrom: DateTime(2027, 1, 1),
          deadlineTo: DateTime(2027, 2, 28),
        ),
      );
      expect(query.toParameters(), {
        'q': ['infirmier'],
        'country': ['BF', 'ML'],
        'category': ['SANTE_SOCIAL'],
        'type': ['CDI', 'STAGE'],
        'organizationId': ['org-1'],
        'educationLevel': ['BEPC'],
        'locality': ['Gao'],
        'publishedFrom': ['2026-01-02'],
        'publishedTo': ['2026-12-31'],
        'deadlineFrom': ['2027-01-01'],
        'deadlineTo': ['2027-02-28'],
        'sort': ['deadline,asc'],
      });
      expect(query.filters.activeCount, 7);
    });
  });

  group('client API', () {
    test('lit un avis, accents compris, et garde les absences', () async {
      final notice = await FakeApi().client.notice('0');
      expect(notice.title, 'Avis numéro 0');
      expect(notice.deadline, isNull);
      expect(notice.type, isNull);
      expect(notice.applicationUrl, isNull);
    });

    test('un type inconnu de cette version est ignoré', () {
      final json = {...FakeApi.notice(1), 'type': 'NOUVEAU_TYPE'};
      expect(NoticeSummary.fromJson(json).type, isNull);
    });

    test('traduit chaque échec', () async {
      final expected = {
        0: ApiFailure.offline,
        404: ApiFailure.notFound,
        409: ApiFailure.conflict,
        429: ApiFailure.busy,
        500: ApiFailure.server,
      };
      for (final MapEntry(key: status, value: failure) in expected.entries) {
        final api = FakeApi()..forcedStatus = status;
        await expectLater(api.client.countries(), failsWith(failure));
      }
    });

    test(
      'une page étrangère à l’API n’est pas prise pour une réponse',
      () async {
        for (final body in ['<html></html>', '[]', '{"content": 3}']) {
          final client = ApiClient(
            Uri.parse('https://exemple.test'),
            httpClient: MockClient((_) async => http.Response(body, 200)),
          );
          await expectLater(client.countries(), failsWith(ApiFailure.server));
        }
      },
    );

    test('un serveur muet est abandonné après le délai', () async {
      final client = ApiClient(
        Uri.parse('https://exemple.test'),
        httpClient: MockClient((_) => Completer<http.Response>().future),
        timeout: const Duration(milliseconds: 20),
      );
      await expectLater(client.countries(), failsWith(ApiFailure.offline));
    });
  });

  group('liste', () {
    test('charge les pages l’une après l’autre, puis s’arrête', () async {
      final api = FakeApi(noticeCount: 45);
      final list = NoticeListController(api.client);
      await list.start();
      expect(list.notices, hasLength(20));
      expect(list.total, 45);
      await list.loadMore();
      await list.loadMore();
      expect(list.notices, hasLength(45));
      expect(list.hasNext, isFalse);
      final count = api.requests.length;
      await list.loadMore();
      expect(api.requests, hasLength(count));
    });

    test(
      'une réponse tardive ne remplace pas une recherche plus récente',
      () async {
        final slow = Completer<void>();
        final api = FakeApi();
        api.gate = (uri) async {
          if (uri.queryParameters['q'] == 'lent') await slow.future;
        };
        final list = NoticeListController(api.client);
        await list.start();
        list.search('lent');
        api.noticeCount = 1;
        list.search('rapide');
        await pumpEventQueue();
        expect(list.notices, hasLength(1));
        api.noticeCount = 3;
        slow.complete();
        await pumpEventQueue();
        expect(list.query.keywords, 'rapide');
        expect(list.notices, hasLength(1));
        expect(list.loading, isFalse);
      },
    );

    test('un échec de page suivante garde les avis affichés', () async {
      final api = FakeApi(noticeCount: 30);
      final list = NoticeListController(api.client);
      await list.start();
      api.forcedStatus = 0;
      await list.loadMore();
      expect(list.notices, hasLength(20));
      expect(list.moreFailure, ApiFailure.offline);
      api.forcedStatus = null;
      await list.loadMore();
      expect(list.notices, hasLength(30));
    });

    test(
      'les pays absents au démarrage reviennent à l’actualisation',
      () async {
        final api = FakeApi()..forcedStatus = 0;
        final list = NoticeListController(api.client);
        await list.start();
        expect(list.failure, ApiFailure.offline);
        api.forcedStatus = null;
        await list.refresh();
        await pumpEventQueue();
        expect(list.countries, hasLength(3));
        expect(list.notices, hasLength(3));
      },
    );

    test(
      'le dernier pays ne se retire pas ; tous choisis, aucun filtre',
      () async {
        final api = FakeApi();
        final list = NoticeListController(api.client);
        await list.start();
        expect(list.selectedCountries, {'BF', 'ML', 'NE'});
        expect(list.toggleCountry('BF'), isTrue);
        expect(list.toggleCountry('NE'), isTrue);
        await pumpEventQueue();
        expect(api.lastSearch['country'], ['ML']);
        expect(list.toggleCountry('ML'), isFalse);
        expect(list.selectedCountries, {'ML'});
        list.toggleCountry('BF');
        list.toggleCountry('NE');
        await pumpEventQueue();
        expect(list.query.countries, isNull);
        expect(api.lastSearch.containsKey('country'), isFalse);
      },
    );
  });

  test('un document : progression, puis contenu exact ou échec', () async {
    final api = FakeApi();
    final document = (await api.client.notice('1')).documents.single;
    final progress = <int>[];
    final content = await api.client.document(
      '1',
      document,
      onProgress: progress.add,
    );
    expect(content, api.document);
    expect(progress.last, document.size);
    api.document = [...api.document, 0];
    await expectLater(
      api.client.document('1', document),
      throwsA(
        isA<ApiException>().having(
          (error) => error.failure,
          'failure',
          ApiFailure.server,
        ),
      ),
    );
    api.forcedStatus = 404;
    await expectLater(
      api.client.document('1', document),
      throwsA(
        isA<ApiException>().having(
          (error) => error.failure,
          'failure',
          ApiFailure.notFound,
        ),
      ),
    );
  });

  test('le jour de la date limite est inclus, en UTC', () {
    final deadline = DateTime.parse('2027-01-15');
    expect(daysLeft(deadline, DateTime.utc(2027, 1, 15, 23, 59)), 0);
    expect(daysLeft(deadline, DateTime.utc(2027, 1, 14, 0, 1)), 1);
  });
}
