import 'dart:async';
import 'dart:convert';

import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:jobkibar/data/api_client.dart';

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

  /// Corps des signalements acceptés.
  final List<Object?> reports = [];

  late final ApiClient client = ApiClient(
    Uri.parse('https://api.exemple.test'),
    httpClient: MockClient(_handle),
  );

  Iterable<Uri> get noticeSearches =>
      requests.where((uri) => uri.path.endsWith('/public/notices'));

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
    return switch (segments) {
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
        'applicationUrl': null,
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

  static http.Response _json(Object body) =>
      http.Response.bytes(utf8.encode(jsonEncode(body)), 200);
}
