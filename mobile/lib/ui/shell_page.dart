import 'package:flutter/foundation.dart';
import 'package:material_ui/material_ui.dart';

import '../data/account_controller.dart';
import '../data/api_client.dart';
import '../data/campaign.dart';
import '../data/campaign_feed.dart';
import '../data/models.dart';
import '../data/network_ads.dart';
import '../data/notice_list_controller.dart';
import '../data/notice_query.dart';
import '../data/personal_files.dart';
import '../l10n/app_localizations.dart';
import 'account_page.dart';
import 'brand/icons.dart';
import 'candidacies_page.dart';
import 'candidacy_page.dart';
import 'favorites_page.dart';
import 'home_page.dart';
import 'interview_pages.dart';
import 'letter_pages.dart';
import 'links.dart';
import 'notice_detail_page.dart';
import 'notice_list_page.dart';
import 'notifications_page.dart';
import 'preferences_page.dart';
import 'premium_page.dart';
import 'purchase_pages.dart';
import 'saved_search_pages.dart';
import 'searches_page.dart';
import 'settings_page.dart';
import 'sign_in_page.dart';
import 'theme.dart';
import 'trial_server_page.dart';

/// Absence après laquelle les offres affichées ne sont plus sûres : une date limite a pu passer.
const _staleAfter = Duration(minutes: 30);

enum _Tab { home, notices, favorites, profile }

/// Les quatre onglets de l'application.
class ShellPage extends StatefulWidget {
  const ShellPage({
    super.key,
    required this.api,
    required this.account,
    required this.openLink,
    required this.share,
    required this.onToggleLanguage,
    required this.files,
    required this.countries,
    required this.onCountries,
    required this.theme,
    required this.onTheme,
    this.onServerChanged,
    this.adNetwork,
    this.purchase = false,
    @visibleForTesting this.now = DateTime.now,
  });

  final ApiClient api;
  final AccountController account;
  final OpenLink openLink;
  final ShareText share;
  final VoidCallback onToggleLanguage;
  final PersonalFiles files;

  /// Pays proposés d'abord ; aucun : tous.
  final ValueNotifier<Set<String>> countries;
  final ValueChanged<Set<String>> onCountries;

  final ValueNotifier<ThemeMode> theme;
  final ValueChanged<ThemeMode> onTheme;

  /// Change l'adresse de l'API ; `null` en version de production.
  final ValueChanged<Uri>? onServerChanged;

  /// Régie extérieure ; `null` : seules les campagnes de JobKibar s'affichent.
  final AdNetwork? adNetwork;

  /// Permet d'acheter Premium dans l'application.
  final bool purchase;
  final DateTime Function() now;

  @override
  State<ShellPage> createState() => _ShellPageState();
}

class _ShellPageState extends State<ShellPage> {
  late final _recent = NoticeListController(widget.api);
  late final _list = NoticeListController(widget.api);
  late final _campaigns = CampaignFeed(
    widget.api,
    widget.account,
    Placement.list,
  );
  late final _ads = NetworkAds(widget.adNetwork, widget.account);
  // Une page garde ses propres annonces : chacune ne s'affiche qu'à un seul endroit.
  late final _homeAds = NetworkAdSlots(widget.adNetwork, _ads);
  late final _listAds = NetworkAdSlots(widget.adNetwork, _ads);
  Set<String> _campaignCountries = const {};
  final _homeScroll = ScrollController();
  final _listScroll = ScrollController();
  late final AppLifecycleListener _lifecycle;
  DateTime? _hiddenAt;
  _Tab _tab = _Tab.home;

  @override
  void initState() {
    super.initState();
    _recent.open(_query());
    _list.addListener(_followCountries);
    _campaigns.load(_campaignCountries);
    _lifecycle = AppLifecycleListener(
      onHide: () => _hiddenAt = widget.now(),
      onShow: _return,
    );
  }

  @override
  void dispose() {
    _lifecycle.dispose();
    _homeScroll.dispose();
    _listScroll.dispose();
    _homeAds.dispose();
    _listAds.dispose();
    _ads.dispose();
    _campaigns.dispose();
    _list.dispose();
    _recent.dispose();
    super.dispose();
  }

  /// Au retour dans l'application, remplace des offres trop anciennes et retente ce qui avait échoué.
  void _return() {
    final hiddenAt = _hiddenAt;
    final stale =
        hiddenAt != null && widget.now().difference(hiddenAt) >= _staleAfter;
    final shown = [_recent, if (_list.started) _list];
    if (stale) {
      _refresh(shown);
    } else {
      for (final notices in shown) {
        if (notices.failure != null) notices.refresh();
      }
    }
  }

  /// Les publicités dépendent des pays choisis, pas des autres critères.
  void _followCountries() {
    final countries = _list.query.countries ?? const {};
    if (setEquals(countries, _campaignCountries)) return;
    _campaignCountries = countries;
    _campaigns.load(countries);
  }

  void _select(_Tab tab) {
    ScaffoldMessenger.of(context).hideCurrentSnackBar();
    if (tab == _tab) {
      final scroll = switch (tab) {
        _Tab.home => _homeScroll,
        _Tab.notices => _listScroll,
        _Tab.favorites || _Tab.profile => null,
      };
      if (scroll != null && scroll.hasClients) {
        scroll.animateTo(
          0,
          duration: const Duration(milliseconds: 300),
          curve: Curves.easeOut,
        );
      }
      return;
    }
    if (tab == _Tab.notices && !_list.started) _list.open(_query());
    setState(() => _tab = tab);
  }

  void _search(NoticeQuery query) {
    _list.open(query);
    _select(_Tab.notices);
  }

  /// Recherche lancée depuis l'accueil, dans les pays des paramètres.
  NoticeQuery _query({
    String keywords = '',
    Set<NoticeType> types = const {},
  }) => NoticeQuery(
    keywords: keywords,
    countries: widget.countries.value.isEmpty ? null : widget.countries.value,
    filters: NoticeFilters(types: types),
  );

  void _changeCountries(Set<String> countries) {
    widget.onCountries(countries);
    _recent.open(_query());
    _list.open(_query());
  }

  void _openNotice(NoticeSummary notice) => _openNoticeId(notice.id);

  void _openNoticeId(String id) {
    FocusScope.of(context).unfocus();
    Navigator.of(context).push<void>(
      MaterialPageRoute(
        builder: (_) => NoticeDetailPage(
          api: widget.api,
          account: widget.account,
          noticeId: id,
          openLink: widget.openLink,
          share: widget.share,
          onTrack: (notice) => _openCandidacy(
            noticeId: notice.id,
            title: notice.title,
            organizationName: notice.organization.name,
            fromNotice: true,
          ),
          onLetter: _openLetter,
          ads: _ads,
          adNetwork: widget.adNetwork,
        ),
      ),
    );
  }

  /// Renvoie vrai si la personne est connectée, après le lui avoir proposé si nécessaire.
  Future<bool> _signedIn() async =>
      widget.account.signedIn ||
      await askToSignIn(context, widget.account) && mounted;

  Future<void> _createAlert() async {
    if (!await _signedIn() || !mounted) return;
    final query = _list.query;
    final saved = await Navigator.of(context).push<bool>(
      MaterialPageRoute(
        builder: (context) => SaveSearchPage(
          account: widget.account,
          query: query,
          description: describeQuery(
            AppLocalizations.of(context),
            _list,
            query,
          ),
        ),
      ),
    );
    // La page confirme l'enregistrement et propose de vérifier l'adresse si l'alerte en dépend.
    if ((saved ?? false) && mounted) await _openSearches();
  }

  Future<void> _openSearches() async {
    if (!await _signedIn() || !mounted) return;
    await Navigator.of(context).push<void>(
      MaterialPageRoute(
        builder: (context) => SearchesPage(
          account: widget.account,
          references: _list,
          onSearch: (query) {
            // Les notifications peuvent être ouvertes en dessous.
            Navigator.of(context).popUntil((route) => route.isFirst);
            _search(query);
          },
        ),
      ),
    );
  }

  Future<void> _openNotifications() async {
    final account = widget.account;
    await Navigator.of(context).push<void>(
      MaterialPageRoute(
        builder: (context) => ListenableBuilder(
          listenable: account,
          builder: (context, _) => NotificationsPage(
            // Se recharge après une connexion.
            key: ValueKey(account.signedIn),
            account: account,
            onSettings: _openPreferences,
            onNotice: _openNoticeId,
            onSearch: (query) {
              Navigator.of(context).pop();
              _search(query);
            },
            onPremium: _openPremium,
            onCandidacy: (application) => _openCandidacy(
              noticeId: application.noticeId,
              title: application.title,
              organizationName: application.organizationName,
            ),
          ),
        ),
      ),
    );
  }

  Future<void> _openPreferences() async {
    if (!await _signedIn() || !mounted) return;
    await Navigator.of(context).push<void>(
      MaterialPageRoute(
        builder: (_) =>
            PreferencesPage(account: widget.account, onPremium: _openPremium),
      ),
    );
  }

  Future<void> _openSettings() {
    _list.loadReferences();
    return Navigator.of(context).push<void>(
      MaterialPageRoute(
        builder: (_) => SettingsPage(
          account: widget.account,
          ads: _ads,
          references: _list,
          countries: widget.countries,
          onCountries: _changeCountries,
          theme: widget.theme,
          onTheme: widget.onTheme,
          onToggleLanguage: widget.onToggleLanguage,
          onPreferences: _openPreferences,
          serverAddress: '${widget.api.baseUrl}',
          onServer: widget.onServerChanged == null ? null : _openServer,
        ),
      ),
    );
  }

  Future<void> _openPremium() async {
    if (!await _signedIn() || !mounted) return;
    final purchase = widget.purchase
        ? PurchaseFlow(
            account: widget.account,
            files: widget.files,
            onExplore: () {
              Navigator.of(context).popUntil((route) => route.isFirst);
              _select(_Tab.notices);
            },
          )
        : null;
    await Navigator.of(context).push<void>(
      MaterialPageRoute(
        settings: const RouteSettings(name: premiumRoute),
        builder: (_) => PremiumPage(
          account: widget.account,
          api: widget.api,
          openLink: widget.openLink,
          purchase: purchase,
          purchaseUrl: widget.purchase ? widget.api.premiumPage : null,
        ),
      ),
    );
  }

  Future<void> _openCandidacies() async {
    if (!await _signedIn() || !mounted) return;
    await Navigator.of(context).push<void>(
      MaterialPageRoute(
        builder: (_) => CandidaciesPage(
          account: widget.account,
          onPremium: _openPremium,
          onOpen: (candidacy) => _openCandidacy(
            noticeId: candidacy.noticeId,
            title: candidacy.title,
            organizationName: candidacy.organizationName,
          ),
        ),
      ),
    );
  }

  /// Renvoie vrai si le suivi a changé.
  Future<bool> _openCandidacy({
    required String noticeId,
    required String title,
    required String organizationName,
    bool fromNotice = false,
  }) async {
    if (!await _signedIn() || !mounted) return false;
    final changed = await Navigator.of(context).push<bool>(
      MaterialPageRoute(
        builder: (_) => CandidacyPage(
          account: widget.account,
          files: widget.files,
          noticeId: noticeId,
          title: title,
          organizationName: organizationName,
          onPremium: _openPremium,
          onInterview: _openInterviews,
          onNotice: fromNotice ? null : _openNoticeId,
        ),
      ),
    );
    return changed ?? false;
  }

  Future<void> _openLetter(NoticeDetail notice) async {
    if (!await _signedIn() || !mounted) return;
    await Navigator.of(context).push<void>(
      MaterialPageRoute(
        builder: (_) => LetterPage(
          account: widget.account,
          files: widget.files,
          notice: notice,
          onPremium: _openPremium,
        ),
      ),
    );
  }

  /// [category] : catégorie de l'offre dont on prépare l'entretien.
  Future<void> _openInterviews([String? category]) async {
    if (!await _signedIn() || !mounted) return;
    await Navigator.of(context).push<void>(
      MaterialPageRoute(
        builder: (_) => InterviewGuidesPage(
          account: widget.account,
          files: widget.files,
          onPremium: _openPremium,
          category: category,
        ),
      ),
    );
  }

  Future<void> _openServer() => Navigator.of(context).push<void>(
    MaterialPageRoute(
      builder: (_) =>
          TrialServerPage(api: widget.api, onChanged: widget.onServerChanged!),
    ),
  );

  Future<void> _refresh(List<NoticeListController> lists) {
    _homeAds.refresh();
    _listAds.refresh();
    return Future.wait([
      for (final notices in lists) notices.refresh(),
      widget.account.loadFavorites(),
      widget.account.countNotifications(),
      // Un abonnement pris sur le site retire aussitôt les publicités.
      widget.account.loadPremium(),
      _campaigns.load(_campaignCountries),
    ]);
  }

  @override
  Widget build(BuildContext context) {
    final kept = _tab.index <= _Tab.notices.index;
    return PopScope(
      canPop: _tab == _Tab.home,
      onPopInvokedWithResult: (popped, _) {
        if (!popped) _select(_Tab.home);
      },
      child: Scaffold(
        body: ListenableBuilder(
          listenable: widget.account,
          builder: (context, _) => IndexedStack(
            index: kept ? _tab.index : 2,
            children: [
              HomePage(
                scroll: _homeScroll,
                account: widget.account,
                recent: _recent,
                campaigns: _campaigns,
                networkAds: _homeAds,
                openLink: widget.openLink,
                onAlerts: _openNotifications,
                onSearch: (text) => _search(_query(keywords: text.trim())),
                onTypes: (types) => _search(_query(types: types)),
                onPremium: _openPremium,
                onSeeAll: () => _search(_query()),
                onNotice: _openNotice,
                onRefresh: () => _refresh([_recent]),
              ),
              NoticeListPage(
                scroll: _listScroll,
                api: widget.api,
                account: widget.account,
                controller: _list,
                campaigns: _campaigns,
                networkAds: _listAds,
                openLink: widget.openLink,
                onNotice: _openNotice,
                onCreateAlert: _createAlert,
                onRefresh: () => _refresh([_list]),
              ),
              // Ces onglets se rechargent à chaque ouverture et à chaque connexion.
              KeyedSubtree(
                key: ValueKey((_tab, widget.account.signedIn)),
                child: _buildPersonalTab(),
              ),
            ],
          ),
        ),
        bottomNavigationBar: _BottomBar(selected: _tab, onSelect: _select),
      ),
    );
  }

  Widget _buildPersonalTab() => switch (_tab) {
    _Tab.home || _Tab.notices => const SizedBox.shrink(),
    _Tab.favorites => FavoritesPage(
      api: widget.api,
      account: widget.account,
      onBack: () => _select(_Tab.home),
      onNotice: _openNoticeId,
      onOrganization: (organization) => _search(
        NoticeQuery(filters: NoticeFilters(organization: organization)),
      ),
    ),
    _Tab.profile => AccountPage(
      account: widget.account,
      onBack: () => _select(_Tab.home),
      files: widget.files,
      onPremium: _openPremium,
      onCandidacies: _openCandidacies,
      onInterviews: _openInterviews,
      onSearches: _openSearches,
      onSettings: _openSettings,
    ),
  };
}

class _BottomBar extends StatelessWidget {
  const _BottomBar({required this.selected, required this.onSelect});

  final _Tab selected;
  final ValueChanged<_Tab> onSelect;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return Material(
      color: context.jk.surface,
      child: DecoratedBox(
        decoration: BoxDecoration(
          border: Border(top: BorderSide(color: context.jk.line)),
        ),
        child: SafeArea(
          top: false,
          child: Row(
            children: [
              for (final (tab, icon, label) in [
                (_Tab.home, JkIcons.home, l10n.tabHome),
                (_Tab.notices, JkIcons.briefcase, l10n.tabNotices),
                (_Tab.favorites, JkIcons.heart, l10n.tabFavorites),
                (_Tab.profile, JkIcons.user, l10n.tabProfile),
              ])
                Expanded(child: _buildItem(context, tab, icon, label)),
            ],
          ),
        ),
      ),
    );
  }

  Widget _buildItem(
    BuildContext context,
    _Tab tab,
    JkIconData icon,
    String label,
  ) {
    final active = tab == selected;
    final color = active ? context.jk.primary : context.jk.ink;
    return Semantics(
      button: true,
      selected: active,
      child: InkWell(
        onTap: () => onSelect(tab),
        child: Padding(
          padding: const EdgeInsets.fromLTRB(2, 9, 2, 5),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              JkIcon(
                icon,
                size: 32,
                color: color,
                filled: active,
                strokeWidth: 1.7,
              ),
              const SizedBox(height: 5),
              FittedBox(
                fit: BoxFit.scaleDown,
                child: Text(
                  label,
                  style: TextStyle(
                    fontFamily: 'Poppins',
                    fontWeight: active ? FontWeight.w600 : FontWeight.w500,
                    fontSize: 12.5,
                    color: color,
                  ),
                ),
              ),
              const SizedBox(height: 4),
              Container(
                width: 38,
                height: 2.5,
                decoration: BoxDecoration(
                  color: active ? context.jk.primary : null,
                  borderRadius: BorderRadius.circular(2),
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}
