import 'package:flutter/foundation.dart';
import 'package:material_ui/material_ui.dart';

import '../data/account_controller.dart';
import '../data/api_client.dart';
import '../data/campaign.dart';
import '../data/campaign_feed.dart';
import '../data/models.dart';
import '../data/notice_list_controller.dart';
import '../data/notice_query.dart';
import '../l10n/app_localizations.dart';
import 'account_page.dart';
import 'alert_settings_page.dart';
import 'candidacies_page.dart';
import 'brand/icons.dart';
import 'brand/logo.dart';
import 'favorites_page.dart';
import 'home_page.dart';
import 'links.dart';
import 'notice_detail_page.dart';
import 'notice_list_page.dart';
import 'notifications_page.dart';
import 'premium_page.dart';
import 'saved_search_pages.dart';
import 'sign_in_page.dart';
import 'theme.dart';
import 'trial_server_page.dart';

enum _Tab { home, notices, favorites, alerts, profile }

/// Les cinq onglets de l'application et son menu.
class ShellPage extends StatefulWidget {
  const ShellPage({
    super.key,
    required this.api,
    required this.account,
    required this.openLink,
    required this.share,
    required this.onToggleLanguage,
    this.onServerChanged,
  });

  final ApiClient api;
  final AccountController account;
  final OpenLink openLink;
  final ShareText share;
  final VoidCallback onToggleLanguage;

  /// Change l'adresse de l'API ; `null` en version de production.
  final ValueChanged<Uri>? onServerChanged;

  @override
  State<ShellPage> createState() => _ShellPageState();
}

class _ShellPageState extends State<ShellPage> {
  final _scaffold = GlobalKey<ScaffoldState>();
  late final _recent = NoticeListController(widget.api);
  late final _list = NoticeListController(widget.api);
  late final _campaigns = CampaignFeed(
    widget.api,
    widget.account,
    Placement.list,
  );
  Set<String> _campaignCountries = const {};
  _Tab _tab = _Tab.home;

  @override
  void initState() {
    super.initState();
    _recent.start();
    _list.addListener(_followCountries);
    _campaigns.load(_campaignCountries);
  }

  @override
  void dispose() {
    _campaigns.dispose();
    _list.dispose();
    _recent.dispose();
    super.dispose();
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
    if (tab == _Tab.notices && !_list.started) _list.start();
    setState(() => _tab = tab);
  }

  void _search(NoticeQuery query) {
    _list.open(query);
    _select(_Tab.notices);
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
          onPremium: _openPremium,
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
    if ((saved ?? false) && mounted) await _openAlertSettings();
  }

  Future<void> _openAlertSettings() async {
    if (!await _signedIn() || !mounted) return;
    await Navigator.of(context).push<void>(
      MaterialPageRoute(
        builder: (context) => AlertSettingsPage(
          account: widget.account,
          references: _list,
          onSearch: (query) {
            Navigator.of(context).pop();
            _search(query);
          },
        ),
      ),
    );
  }

  Future<void> _openPremium() async {
    if (!await _signedIn() || !mounted) return;
    await Navigator.of(context).push<void>(
      MaterialPageRoute(builder: (_) => PremiumPage(account: widget.account)),
    );
  }

  Future<void> _openCandidacies() async {
    if (!await _signedIn() || !mounted) return;
    await Navigator.of(context).push<void>(
      MaterialPageRoute(
        builder: (_) => CandidaciesPage(
          account: widget.account,
          onPremium: _openPremium,
          onNotice: _openNoticeId,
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

  Future<void> _refresh(NoticeListController notices) => Future.wait([
    notices.refresh(),
    widget.account.loadFavorites(),
    widget.account.countNotifications(),
    _campaigns.load(_campaignCountries),
  ]);

  @override
  Widget build(BuildContext context) {
    final kept = _tab.index <= _Tab.notices.index;
    return PopScope(
      canPop: _tab == _Tab.home,
      onPopInvokedWithResult: (popped, _) {
        if (popped) return;
        final scaffold = _scaffold.currentState;
        if (scaffold?.isDrawerOpen ?? false) {
          scaffold!.closeDrawer();
        } else {
          _select(_Tab.home);
        }
      },
      child: Scaffold(
        key: _scaffold,
        drawer: _Menu(
          account: widget.account,
          onSearches: _openAlertSettings,
          onCandidacies: _openCandidacies,
          onPremium: _openPremium,
          onToggleLanguage: widget.onToggleLanguage,
          onSignIn: () =>
              askToSignIn(context, widget.account, registering: false),
        ),
        // Le menu s'ouvre par son bouton : le bord gauche reste au geste de retour d'Android.
        drawerEnableOpenDragGesture: false,
        body: ListenableBuilder(
          listenable: widget.account,
          builder: (context, _) => IndexedStack(
            index: kept ? _tab.index : 2,
            children: [
              HomePage(
                account: widget.account,
                recent: _recent,
                campaigns: _campaigns,
                openLink: widget.openLink,
                onMenu: () => _scaffold.currentState?.openDrawer(),
                onAlerts: () => _select(_Tab.alerts),
                onSearch: (text) => _search(NoticeQuery(keywords: text.trim())),
                onTypes: (types) =>
                    _search(NoticeQuery(filters: NoticeFilters(types: types))),
                onSeeAll: () => _search(const NoticeQuery()),
                onNotice: _openNotice,
                onRefresh: () => _refresh(_recent),
              ),
              NoticeListPage(
                api: widget.api,
                account: widget.account,
                controller: _list,
                campaigns: _campaigns,
                openLink: widget.openLink,
                onBack: () => _select(_Tab.home),
                onNotice: _openNotice,
                onCreateAlert: _createAlert,
                onRefresh: () => _refresh(_list),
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
    _Tab.alerts => NotificationsPage(
      account: widget.account,
      onBack: () => _select(_Tab.home),
      onSettings: _openAlertSettings,
      onNotice: _openNoticeId,
      onSearch: _search,
      onPremium: _openPremium,
    ),
    _Tab.profile => AccountPage(
      account: widget.account,
      onBack: () => _select(_Tab.home),
      onToggleLanguage: widget.onToggleLanguage,
      onPremium: _openPremium,
      onCandidacies: _openCandidacies,
      serverAddress: '${widget.api.baseUrl}',
      onServer: widget.onServerChanged == null ? null : _openServer,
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
      color: JobKibarColors.white,
      child: DecoratedBox(
        decoration: const BoxDecoration(
          border: Border(top: BorderSide(color: JobKibarColors.line)),
        ),
        child: SafeArea(
          top: false,
          child: Row(
            children: [
              for (final (tab, icon, label) in [
                (_Tab.home, JkIcons.home, l10n.tabHome),
                (_Tab.notices, JkIcons.briefcase, l10n.tabNotices),
                (_Tab.favorites, JkIcons.heart, l10n.tabFavorites),
                (_Tab.alerts, JkIcons.bell, l10n.tabAlerts),
                (_Tab.profile, JkIcons.user, l10n.tabProfile),
              ])
                Expanded(child: _buildItem(tab, icon, label)),
            ],
          ),
        ),
      ),
    );
  }

  Widget _buildItem(_Tab tab, JkIconData icon, String label) {
    final active = tab == selected;
    final color = active ? JobKibarColors.primary : JobKibarColors.ink;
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
                  color: active ? JobKibarColors.primary : null,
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

class _Menu extends StatelessWidget {
  const _Menu({
    required this.account,
    required this.onSearches,
    required this.onCandidacies,
    required this.onPremium,
    required this.onToggleLanguage,
    required this.onSignIn,
  });

  final AccountController account;
  final VoidCallback onSearches;
  final VoidCallback onCandidacies;
  final VoidCallback onPremium;
  final VoidCallback onToggleLanguage;
  final VoidCallback onSignIn;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    Widget item(JkIconData icon, String label, VoidCallback action) => ListTile(
      leading: JkIcon(icon),
      title: Text(label, style: Theme.of(context).textTheme.labelLarge),
      onTap: () {
        Navigator.of(context).pop();
        action();
      },
    );
    return Drawer(
      backgroundColor: JobKibarColors.white,
      child: ListenableBuilder(
        listenable: account,
        builder: (context, _) => ListView(
          padding: EdgeInsets.zero,
          children: [
            Container(
              color: JobKibarColors.primary,
              padding: EdgeInsets.fromLTRB(
                20,
                MediaQuery.paddingOf(context).top + 24,
                20,
                20,
              ),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  const JobKibarLogo.symbolOnDark(width: 72),
                  const SizedBox(height: 14),
                  Text(
                    account.name ?? account.email ?? l10n.tagline,
                    style: Theme.of(context).textTheme.titleMedium
                        ?.copyWith(color: Colors.white),
                  ),
                ],
              ),
            ),
            const SizedBox(height: 8),
            item(JkIcons.search, l10n.searches, onSearches),
            item(JkIcons.clipboardCheck, l10n.candidacies, onCandidacies),
            item(JkIcons.crown, l10n.premium, onPremium),
            item(JkIcons.language, l10n.changeLanguage, onToggleLanguage),
            const Divider(),
            if (account.signedIn)
              item(JkIcons.logout, l10n.signOut, account.signOut)
            else
              item(JkIcons.user, l10n.signInTitle, onSignIn),
          ],
        ),
      ),
    );
  }
}
