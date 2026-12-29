import 'models.dart';

enum NoticeSort {
  recent('publishedAt,desc'),
  deadline('deadline,asc'),

  /// N'a de sens qu'avec des mots-clés.
  relevance('relevance');

  const NoticeSort(this.parameter);

  final String parameter;
}

/// Critères de la page de filtres, hors mots-clés et pays.
class NoticeFilters {
  const NoticeFilters({
    this.categories = const {},
    this.types = const {},
    this.sectors = const {},
    this.organization,
    this.educationLevel = '',
    this.locality = '',
    this.publishedFrom,
    this.publishedTo,
    this.deadlineFrom,
    this.deadlineTo,
  });

  final Set<String> categories;
  final Set<NoticeType> types;
  final Set<OrganizationSector> sectors;
  final Organization? organization;

  /// Code d'un [EducationLevel], ou texte libre d'une recherche enregistrée auparavant.
  final String educationLevel;
  final String locality;
  final DateTime? publishedFrom;
  final DateTime? publishedTo;
  final DateTime? deadlineFrom;
  final DateTime? deadlineTo;

  /// Nombre de rubriques utilisées, affiché sur le bouton des filtres.
  int get activeCount => [
    categories.isNotEmpty,
    types.isNotEmpty,
    sectors.isNotEmpty,
    organization != null,
    educationLevel.isNotEmpty,
    locality.isNotEmpty,
    publishedFrom != null || publishedTo != null,
    deadlineFrom != null || deadlineTo != null,
  ].where((used) => used).length;
}

class NoticeQuery {
  const NoticeQuery({
    this.keywords = '',
    this.countries,
    this.filters = const NoticeFilters(),
    this.sort = NoticeSort.recent,
  });

  final String keywords;

  /// Codes des pays choisis ; `null` : tous, le choix par défaut.
  final Set<String>? countries;
  final NoticeFilters filters;
  final NoticeSort sort;

  /// Nombre de rubriques utilisées dans la page de filtres.
  int get filterCount => filters.activeCount + (countries == null ? 0 : 1);

  bool get isDefault =>
      keywords.isEmpty && countries == null && filters.activeCount == 0;

  /// Vrai si des dates restreignent la recherche. Elles ne s'enregistrent pas : figées, elles la videraient peu à peu.
  bool get hasDates =>
      filters.publishedFrom != null ||
      filters.publishedTo != null ||
      filters.deadlineFrom != null ||
      filters.deadlineTo != null;

  NoticeQuery withoutDates() => NoticeQuery(
    keywords: keywords,
    countries: countries,
    filters: NoticeFilters(
      categories: filters.categories,
      types: filters.types,
      sectors: filters.sectors,
      organization: filters.organization,
      educationLevel: filters.educationLevel,
      locality: filters.locality,
    ),
    sort: sort,
  );

  Map<String, List<String>> toParameters() {
    final parameters = <String, List<String>>{
      'sort': [sort.parameter],
    };
    void add(String name, String? value) {
      if (value != null && value.isNotEmpty) parameters[name] = [value];
    }

    void addAll(String name, Iterable<String> values) {
      if (values.isNotEmpty) parameters[name] = values.toList();
    }

    add('q', keywords);
    addAll('country', countries ?? const {});
    addAll('category', filters.categories);
    addAll('type', filters.types.map((type) => type.code));
    addAll('sector', filters.sectors.map((sector) => sector.code));
    add('organizationId', filters.organization?.id);
    add('educationLevel', filters.educationLevel);
    add('locality', filters.locality);
    add('publishedFrom', _isoDate(filters.publishedFrom));
    add('publishedTo', _isoDate(filters.publishedTo));
    add('deadlineFrom', _isoDate(filters.deadlineFrom));
    add('deadlineTo', _isoDate(filters.deadlineTo));
    return parameters;
  }
}

String? _isoDate(DateTime? date) => date == null
    ? null
    : '${date.year.toString().padLeft(4, '0')}-'
          '${date.month.toString().padLeft(2, '0')}-'
          '${date.day.toString().padLeft(2, '0')}';
