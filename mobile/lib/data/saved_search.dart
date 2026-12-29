import 'models.dart';
import 'notice_query.dart';

/// Recherche gardée par un candidat, avec ou sans alerte par e-mail.
class SavedSearch {
  const SavedSearch({
    required this.id,
    required this.name,
    required this.alert,
    required this.query,
  });

  SavedSearch.fromJson(Json json)
    : id = json['id'] as String,
      name = json['name'] as String,
      alert = json['alertEnabled'] as bool,
      query = NoticeQuery(
        keywords: json['q'] as String? ?? '',
        countries: switch (_codes(json['country'])) {
          final codes when codes.isEmpty => null,
          final codes => codes,
        },
        filters: NoticeFilters(
          categories: _codes(json['category']),
          types: _codes(json['type']).map(NoticeType.fromCode).nonNulls.toSet(),
          sectors: _codes(json['sector'] ?? const <Object>[])
              .map(OrganizationSector.fromCode)
              .nonNulls
              .toSet(),
          organization: switch (json['organization']) {
            final Json value => Organization.fromJson(value),
            _ => null,
          },
          educationLevel: json['educationLevel'] as String? ?? '',
          locality: json['locality'] as String? ?? '',
        ),
      );

  final String id;
  final String name;
  final bool alert;
  final NoticeQuery query;

  SavedSearch withAlert(bool alert) =>
      SavedSearch(id: id, name: name, alert: alert, query: query);

  static Set<String> _codes(Object? json) => {
    for (final code in json as List) code as String,
  };
}
