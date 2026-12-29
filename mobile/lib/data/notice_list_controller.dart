import 'package:flutter/foundation.dart';

import 'api_client.dart';
import 'models.dart';
import 'notice_query.dart';

/// État de la liste : critères, avis déjà chargés et page suivante.
class NoticeListController extends ChangeNotifier {
  NoticeListController(this._api);

  final ApiClient _api;

  NoticeQuery query = const NoticeQuery();
  List<Reference> countries = const [];
  List<Reference> categories = const [];
  List<NoticeSummary> notices = const [];
  int total = 0;
  bool loading = false;
  bool loadingMore = false;

  /// Échec du premier chargement ou d'une actualisation.
  ApiFailure? failure;

  /// Échec de la page suivante : les avis déjà affichés restent lisibles.
  ApiFailure? moreFailure;

  int _page = 0;
  bool _hasNext = false;
  bool _disposed = false;

  /// Une réponse n'est retenue que si aucune autre recherche n'a été lancée depuis.
  int _request = 0;

  bool get hasNext => _hasNext;

  Set<String> get selectedCountries =>
      query.countries ?? {for (final country in countries) country.code};

  Future<void> start() => Future.wait([loadReferences(), refresh()]);

  Future<void> loadReferences() => Future.wait([
    if (countries.isEmpty)
      _loadReference(_api.countries, (values) => countries = values),
    if (categories.isEmpty)
      _loadReference(_api.categories, (values) => categories = values),
  ]);

  Future<void> _loadReference(
    Future<List<Reference>> Function() load,
    void Function(List<Reference>) store,
  ) async {
    try {
      store(await load());
      _notify();
    } on ApiException {
      // La liste des avis reste utilisable ; nouvel essai à la prochaine actualisation.
    }
  }

  void search(String keywords) {
    final trimmed = keywords.trim();
    if (trimmed == query.keywords) return;
    _change(keywords: trimmed);
  }

  /// Renvoie `false` si le pays est le dernier choisi : la liste serait vide sans raison visible.
  bool toggleCountry(String code) {
    final selected = {...selectedCountries};
    if (!selected.remove(code)) selected.add(code);
    if (selected.isEmpty) return false;
    final all = countries.every((country) => selected.contains(country.code));
    _start(
      NoticeQuery(
        keywords: query.keywords,
        countries: all ? null : selected,
        filters: query.filters,
        sort: query.sort,
      ),
    );
    return true;
  }

  void applyFilters(NoticeFilters filters) => _change(filters: filters);

  void sortBy(NoticeSort sort) {
    if (sort != query.sort) _change(sort: sort);
  }

  /// Remplace tous les critères ; le tri choisi est conservé.
  void open(NoticeQuery saved) => _start(
    NoticeQuery(
      keywords: saved.keywords,
      countries: saved.countries,
      filters: saved.filters,
      sort: query.sort,
    ),
  );

  void reset() => _start(NoticeQuery(sort: query.sort));

  void _change({String? keywords, NoticeFilters? filters, NoticeSort? sort}) =>
      _start(
        NoticeQuery(
          keywords: keywords ?? query.keywords,
          countries: query.countries,
          filters: filters ?? query.filters,
          sort: sort ?? query.sort,
        ),
      );

  void _start(NoticeQuery next) {
    query = next;
    notices = const [];
    total = 0;
    _hasNext = false;
    refresh();
  }

  /// Recharge la première page. En cas d'échec, les avis déjà affichés sont conservés.
  Future<void> refresh() async {
    final request = ++_request;
    loading = true;
    loadingMore = false;
    failure = null;
    moreFailure = null;
    _notify();
    if (countries.isEmpty || categories.isEmpty) {
      if (request > 1) loadReferences();
    }
    try {
      final result = await _api.notices(query);
      if (request != _request) return;
      notices = result.content;
      _store(result);
    } on ApiException catch (error) {
      if (request != _request) return;
      failure = error.failure;
    }
    loading = false;
    _notify();
  }

  Future<void> loadMore() async {
    if (loading || loadingMore || !_hasNext) return;
    final request = _request;
    loadingMore = true;
    moreFailure = null;
    _notify();
    try {
      final result = await _api.notices(query, page: _page + 1);
      if (request != _request) return;
      // Un avis publié entre deux pages décale la suite : ne pas l'afficher deux fois.
      final known = {for (final notice in notices) notice.id};
      notices = [
        ...notices,
        ...result.content.where((notice) => !known.contains(notice.id)),
      ];
      _store(result);
    } on ApiException catch (error) {
      if (request != _request) return;
      moreFailure = error.failure;
    }
    loadingMore = false;
    _notify();
  }

  void _store(PageOf<NoticeSummary> result) {
    total = result.totalElements;
    _page = result.page;
    _hasNext = result.hasNext;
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
