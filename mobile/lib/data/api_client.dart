import 'dart:async';
import 'dart:convert';

import 'package:http/http.dart' as http;

import 'models.dart';
import 'notice_query.dart';

enum ApiFailure { offline, notFound, busy, server }

class ApiException implements Exception {
  const ApiException(this.failure);

  final ApiFailure failure;

  @override
  String toString() => 'ApiException(${failure.name})';
}

/// Consultation publique de l'API JobKibar, sans compte.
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

  Future<NoticeDetail> notice(String id) =>
      _get(['notices', id], const {}, NoticeDetail.fromJson);

  Future<List<Reference>> _references(String path) => _get(
    [path],
    const {
      'size': ['$_maxPageSize'],
    },
    (json) => PageOf.fromJson(json, Reference.fromJson).content,
  );

  Future<T> _get<T>(
    List<String> path,
    Map<String, List<String>> parameters,
    T Function(Json) parse,
  ) async {
    final uri = baseUrl.replace(
      pathSegments: [
        ...baseUrl.pathSegments.where((segment) => segment.isNotEmpty),
        'api',
        'v1',
        'public',
        ...path,
      ],
      queryParameters: parameters.isEmpty ? null : parameters,
    );
    final http.Response response;
    try {
      response = await _http
          .get(uri, headers: const {'Accept': 'application/json'})
          .timeout(timeout);
    } on Exception {
      // Pas de réseau, serveur injoignable, délai dépassé ou certificat refusé.
      throw const ApiException(ApiFailure.offline);
    }
    switch (response.statusCode) {
      case 200:
        break;
      case 404:
        throw const ApiException(ApiFailure.notFound);
      case 429:
        throw const ApiException(ApiFailure.busy);
      default:
        throw const ApiException(ApiFailure.server);
    }
    try {
      return parse(jsonDecode(utf8.decode(response.bodyBytes)) as Json);
    } on FormatException {
      throw const ApiException(ApiFailure.server);
    } on TypeError {
      // Réponse d'une autre forme, par exemple un portail Wi-Fi ou un autre serveur.
      throw const ApiException(ApiFailure.server);
    }
  }
}
