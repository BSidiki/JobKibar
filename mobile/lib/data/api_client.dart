import 'dart:async';
import 'dart:convert';

import 'package:http/http.dart' as http;

import 'models.dart';
import 'notice_query.dart';

enum ApiFailure { offline, notFound, conflict, busy, server }

class ApiException implements Exception {
  const ApiException(this.failure);

  final ApiFailure failure;

  @override
  String toString() => 'ApiException(${failure.name})';
}

/// Consultation publique et signalements, sans compte.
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

  /// Signale une information incorrecte, sans compte.
  Future<void> report(
    String noticeId,
    ReportReason reason,
    String message,
  ) async {
    final body = jsonEncode({
      'reason': reason.code,
      'message': message.isEmpty ? null : message,
    });
    await _send(
      () => _http.post(
        _uri(['notices', noticeId, 'reports']),
        headers: const {
          'Accept': 'application/json',
          'Content-Type': 'application/json',
        },
        body: body,
      ),
      expectedStatus: 204,
    );
  }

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
      'public',
      ...path,
    ],
    queryParameters: parameters.isEmpty ? null : parameters,
  );

  Future<T> _get<T>(
    List<String> path,
    Map<String, List<String>> parameters,
    T Function(Json) parse,
  ) async {
    final response = await _send(
      () => _http.get(
        _uri(path, parameters),
        headers: const {'Accept': 'application/json'},
      ),
    );
    try {
      return parse(jsonDecode(utf8.decode(response.bodyBytes)) as Json);
    } on FormatException {
      throw const ApiException(ApiFailure.server);
    } on TypeError {
      // Réponse d'une autre forme, par exemple un portail Wi-Fi ou un autre serveur.
      throw const ApiException(ApiFailure.server);
    }
  }

  Future<http.Response> _send(
    Future<http.Response> Function() request, {
    int expectedStatus = 200,
  }) async {
    final http.Response response;
    try {
      response = await request().timeout(timeout);
    } on Exception {
      // Pas de réseau, serveur injoignable, délai dépassé ou certificat refusé.
      throw const ApiException(ApiFailure.offline);
    }
    if (response.statusCode == expectedStatus) return response;
    throw ApiException(switch (response.statusCode) {
      404 => ApiFailure.notFound,
      409 => ApiFailure.conflict,
      429 => ApiFailure.busy,
      _ => ApiFailure.server,
    });
  }
}
