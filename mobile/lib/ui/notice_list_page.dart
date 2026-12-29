import 'dart:async';

import 'package:flutter/foundation.dart';
import 'package:intl/intl.dart';
import 'package:material_ui/material_ui.dart';

import '../data/account_controller.dart';
import '../data/api_client.dart';
import '../data/campaign.dart';
import '../data/campaign_feed.dart';
import '../data/models.dart';
import '../data/notice_list_controller.dart';
import '../data/notice_query.dart';
import '../data/saved_search.dart';
import '../l10n/app_localizations.dart';
import 'account_page.dart';
import 'campaign_card.dart';
import 'favorite_button.dart';
import 'favorites_page.dart';
import 'filter_page.dart';
import 'links.dart';
import 'message_view.dart';
import 'notice_card.dart';
import 'notice_detail_page.dart';
import 'saved_search_pages.dart';
import 'sign_in_page.dart';

/// Accueil : recherche, choix des pays et liste des avis publiés.
class NoticeListPage extends StatefulWidget {
  const NoticeListPage({
    super.key,
    required this.api,
    required this.account,
    required this.openLink,
    required this.onToggleLanguage,
  });

  final ApiClient api;
  final AccountController account;
  final OpenLink openLink;
  final VoidCallback onToggleLanguage;

  @override
  State<NoticeListPage> createState() => _NoticeListPageState();
}

class _NoticeListPageState extends State<NoticeListPage> {
  late final NoticeListController _controller = NoticeListController(
    widget.api,
  );
  late final CampaignFeed _campaigns = CampaignFeed(
    widget.api,
    widget.account,
    Placement.list,
  );
  Set<String> _campaignCountries = const {};
  final _searchField = TextEditingController();
  Timer? _searchDelay;

  @override
  void initState() {
    super.initState();
    _controller
      ..addListener(_followCountries)
      ..start();
    _campaigns.load(_campaignCountries);
  }

  /// Les publicités dépendent des pays choisis, pas des autres critères.
  void _followCountries() {
    final countries = _controller.query.countries ?? const {};
    if (setEquals(countries, _campaignCountries)) return;
    _campaignCountries = countries;
    _campaigns.load(countries);
  }

  @override
  void dispose() {
    _searchDelay?.cancel();
    _searchField.dispose();
    _campaigns.dispose();
    _controller.dispose();
    super.dispose();
  }

  void _onSearchChanged(String text) {
    _searchDelay?.cancel();
    _searchDelay = Timer(
      const Duration(milliseconds: 500),
      () => _controller.search(text),
    );
  }

  void _searchNow(String text) {
    _searchDelay?.cancel();
    _controller.search(text);
  }

  void _reset() {
    _searchDelay?.cancel();
    _searchField.clear();
    _controller.reset();
  }

  void _toggleCountry(String code) {
    if (_controller.toggleCountry(code)) return;
    ScaffoldMessenger.of(context)
      ..hideCurrentSnackBar()
      ..showSnackBar(
        SnackBar(content: Text(AppLocalizations.of(context).keepOneCountry)),
      );
  }

  Future<void> _openFilters() async {
    final filters = await Navigator.of(context).push<NoticeFilters>(
      MaterialPageRoute(
        fullscreenDialog: true,
        builder: (_) => FilterPage(api: widget.api, controller: _controller),
      ),
    );
    if (filters != null && mounted) _controller.applyFilters(filters);
  }

  void _openNotice(NoticeSummary notice) {
    FocusScope.of(context).unfocus();
    Navigator.of(context).push<void>(
      MaterialPageRoute(
        builder: (_) => NoticeDetailPage(
          api: widget.api,
          account: widget.account,
          noticeId: notice.id,
          openLink: widget.openLink,
        ),
      ),
    );
  }

  /// Demande d'abord de se connecter si nécessaire.
  Future<void> _openWithAccount(Widget page) async {
    final account = widget.account;
    if (!account.signedIn && !await askToSignIn(context, account)) return;
    if (!mounted) return;
    await Navigator.of(context)
        .push<void>(MaterialPageRoute(builder: (_) => page));
  }

  Future<void> _saveSearch() async {
    _searchDelay?.cancel();
    _controller.search(_searchField.text);
    final query = _controller.query;
    final account = widget.account;
    if (!account.signedIn && !await askToSignIn(context, account)) return;
    if (!mounted) return;
    final saved = await Navigator.of(context).push<bool>(
      MaterialPageRoute(
        builder: (context) => SaveSearchPage(
          account: account,
          query: query,
          description: describeQuery(
            AppLocalizations.of(context),
            _controller,
            query,
          ),
        ),
      ),
    );
    // La liste confirme l'enregistrement et propose de vérifier l'adresse si l'alerte en dépend.
    if ((saved ?? false) && mounted) await _openSavedSearches();
  }

  Future<void> _openSavedSearches() async {
    final account = widget.account;
    if (!account.signedIn && !await askToSignIn(context, account)) return;
    if (!mounted) return;
    final search = await Navigator.of(context).push<SavedSearch>(
      MaterialPageRoute(
        builder: (_) =>
            SavedSearchesPage(account: account, references: _controller),
      ),
    );
    if (search == null || !mounted) return;
    _searchDelay?.cancel();
    _searchField.text = search.query.keywords;
    _controller.open(search.query);
  }

  Future<void> _openAccount() async {
    // Après l'inscription, la personne revient à sa recherche.
    if (!widget.account.signedIn) {
      await askToSignIn(context, widget.account);
      return;
    }
    await _openWithAccount(AccountPage(account: widget.account));
  }

  Future<void> _refresh() => Future.wait([
    _controller.refresh(),
    widget.account.loadFavorites(),
    _campaigns.load(_campaignCountries),
  ]);

  bool _onScroll(ScrollNotification notification) {
    // Après un échec, la suite n'est redemandée que par le bouton « Réessayer ».
    if (notification.metrics.axis == Axis.vertical &&
        notification.metrics.extentAfter < 600 &&
        _controller.moreFailure == null) {
      _controller.loadMore();
    }
    return false;
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return Scaffold(
      appBar: AppBar(
        title: const Text(
          'JobKibar',
          style: TextStyle(fontWeight: FontWeight.w700),
        ),
        actions: [
          IconButton(
            tooltip: l10n.favorites,
            icon: const Icon(Icons.bookmarks_outlined),
            onPressed: () => _openWithAccount(
              FavoritesPage(
                api: widget.api,
                account: widget.account,
                openLink: widget.openLink,
              ),
            ),
          ),
          IconButton(
            tooltip: l10n.account,
            icon: const Icon(Icons.account_circle_outlined),
            onPressed: _openAccount,
          ),
          TextButton(
            onPressed: widget.onToggleLanguage,
            style: TextButton.styleFrom(foregroundColor: Colors.white),
            // Trois boutons doivent tenir sur un petit écran, même en grands caractères.
            child: MediaQuery.withClampedTextScaling(
              maxScaleFactor: 1.3,
              child: Text(l10n.changeLanguage),
            ),
          ),
        ],
      ),
      body: SafeArea(
        child: ListenableBuilder(
          listenable: Listenable.merge([_controller, _campaigns]),
          builder: (context, _) => RefreshIndicator(
            onRefresh: _refresh,
            child: NotificationListener<ScrollNotification>(
              onNotification: _onScroll,
              child: CustomScrollView(
                physics: const AlwaysScrollableScrollPhysics(),
                keyboardDismissBehavior:
                    ScrollViewKeyboardDismissBehavior.onDrag,
                slivers: [
                  SliverToBoxAdapter(child: _buildCriteria(l10n)),
                  ..._buildResults(l10n),
                ],
              ),
            ),
          ),
        ),
      ),
    );
  }

  Widget _buildCriteria(AppLocalizations l10n) {
    final selected = _controller.selectedCountries;
    final filterCount = _controller.query.filters.activeCount;
    return Padding(
      padding: const EdgeInsets.fromLTRB(16, 16, 16, 0),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          TextField(
            controller: _searchField,
            maxLength: 100,
            textInputAction: TextInputAction.search,
            onChanged: _onSearchChanged,
            onSubmitted: _searchNow,
            decoration: InputDecoration(
              hintText: l10n.searchHint,
              counterText: '',
              prefixIcon: const Icon(Icons.search),
              suffixIcon: ValueListenableBuilder(
                valueListenable: _searchField,
                builder: (context, value, _) => value.text.isEmpty
                    ? const SizedBox.shrink()
                    : IconButton(
                        tooltip: l10n.clearSearch,
                        icon: const Icon(Icons.close),
                        onPressed: () {
                          _searchField.clear();
                          _searchNow('');
                        },
                      ),
              ),
            ),
          ),
          if (_controller.countries.isNotEmpty) ...[
            const SizedBox(height: 12),
            Semantics(
              label: l10n.countriesLabel,
              container: true,
              explicitChildNodes: true,
              child: Wrap(
                spacing: 8,
                children: [
                  for (final country in _controller.countries)
                    FilterChip(
                      label: Text(country.name(l10n.localeName)),
                      selected: selected.contains(country.code),
                      onSelected: (_) => _toggleCountry(country.code),
                    ),
                ],
              ),
            ),
          ],
          const SizedBox(height: 4),
          Wrap(
            spacing: 8,
            children: [
              TextButton.icon(
                onPressed: _openFilters,
                icon: const Icon(Icons.tune),
                label: Text(
                  filterCount == 0
                      ? l10n.filters
                      : l10n.filtersWithCount(filterCount),
                ),
              ),
              MenuAnchor(
                builder: (context, menu, _) => TextButton.icon(
                  onPressed: () => menu.isOpen ? menu.close() : menu.open(),
                  icon: const Icon(Icons.swap_vert),
                  label: Text(_sortLabel(l10n, _controller.query.sort)),
                ),
                menuChildren: [
                  for (final sort in NoticeSort.values)
                    MenuItemButton(
                      onPressed: () => _controller.sortBy(sort),
                      child: Text(_sortLabel(l10n, sort)),
                    ),
                ],
              ),
              if (!_controller.query.withoutDates().isDefault)
                TextButton.icon(
                  onPressed: _saveSearch,
                  icon: const Icon(Icons.notification_add_outlined),
                  label: Text(l10n.searchSave),
                ),
              TextButton.icon(
                onPressed: _openSavedSearches,
                icon: const Icon(Icons.manage_search),
                label: Text(l10n.searches),
              ),
            ],
          ),
        ],
      ),
    );
  }

  String _sortLabel(AppLocalizations l10n, NoticeSort sort) => switch (sort) {
    NoticeSort.recent => l10n.sortRecent,
    NoticeSort.deadline => l10n.sortDeadline,
  };

  List<Widget> _buildResults(AppLocalizations l10n) {
    final notices = _controller.notices;
    if (notices.isEmpty) {
      final failure = _controller.failure;
      final Widget child;
      if (_controller.loading) {
        child = const Center(child: CircularProgressIndicator());
      } else if (failure != null) {
        child = FailureView(failure: failure, onRetry: _controller.refresh);
      } else {
        final filtered = !_controller.query.isDefault;
        child = MessageView(
          icon: Icons.search_off,
          title: filtered ? l10n.emptyTitle : null,
          text: filtered ? l10n.emptyFiltered : l10n.emptyAll,
          actionLabel: filtered ? l10n.resetSearch : null,
          onAction: _reset,
        );
      }
      return [SliverFillRemaining(hasScrollBody: false, child: child)];
    }
    final entries = withCampaigns(notices, _campaigns.campaigns);
    final theme = Theme.of(context);
    return [
      SliverPadding(
        padding: const EdgeInsets.fromLTRB(16, 4, 16, 8),
        sliver: SliverToBoxAdapter(
          child: Text(
            l10n.resultCount(
              _controller.total,
              NumberFormat.decimalPattern(l10n.localeName)
                  .format(_controller.total),
            ),
            style: theme.textTheme.titleSmall,
          ),
        ),
      ),
      if (_controller.failure case final failure?)
        SliverToBoxAdapter(
          child: _InlineFailure(failure: failure, onRetry: _controller.refresh),
        ),
      SliverPadding(
        padding: const EdgeInsets.symmetric(horizontal: 16),
        sliver: SliverList.separated(
          itemCount: entries.length,
          separatorBuilder: (_, _) => const SizedBox(height: 10),
          itemBuilder: (context, index) => switch (entries[index]) {
            CampaignEntry(:final campaign) => CampaignCard(
              key: ValueKey(campaign.id),
              campaign: campaign,
              feed: _campaigns,
              openLink: widget.openLink,
            ),
            NoticeEntry(:final notice) => NoticeCard(
              key: ValueKey(notice.id),
              notice: notice,
              action: FavoriteButton(
                account: widget.account,
                noticeId: notice.id,
              ),
              onTap: () => _openNotice(notice),
            ),
          },
        ),
      ),
      SliverToBoxAdapter(child: _buildFooter()),
    ];
  }

  Widget _buildFooter() {
    if (_controller.moreFailure case final failure?) {
      return _InlineFailure(failure: failure, onRetry: _controller.loadMore);
    }
    return SizedBox(
      height: 72,
      child: _controller.loadingMore
          ? const Center(child: CircularProgressIndicator())
          : null,
    );
  }
}

/// Échec signalé sans masquer les avis déjà chargés.
class _InlineFailure extends StatelessWidget {
  const _InlineFailure({required this.failure, required this.onRetry});

  final ApiFailure failure;
  final VoidCallback onRetry;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return Padding(
      padding: const EdgeInsets.all(16),
      child: Column(
        children: [
          Text(failureText(l10n, failure), textAlign: TextAlign.center),
          TextButton(onPressed: onRetry, child: Text(l10n.retry)),
        ],
      ),
    );
  }
}
