import 'dart:async';

import 'package:material_ui/material_ui.dart';

import '../data/account_controller.dart';
import '../data/api_client.dart';
import '../data/models.dart';
import '../data/notice_list_controller.dart';
import '../data/notice_query.dart';
import '../data/saved_search.dart';
import '../l10n/app_localizations.dart';
import 'brand/icons.dart';
import 'email_code_pages.dart';
import 'favorite_button.dart';
import 'message_view.dart';
import 'notice_card.dart';
import 'saved_search_pages.dart';
import 'sign_in_page.dart';
import 'theme.dart';

const _shortNews = 5;

/// Nouvelles offres qui répondent aux alertes, puis recherches enregistrées.
class AlertsPage extends StatefulWidget {
  const AlertsPage({
    super.key,
    required this.account,
    required this.references,
    required this.onBack,
    required this.onNotice,
    required this.onSearch,
  });

  final AccountController account;

  /// Noms des pays et des domaines.
  final NoticeListController references;
  final VoidCallback onBack;
  final ValueChanged<NoticeSummary> onNotice;

  /// Relance une recherche enregistrée.
  final ValueChanged<NoticeQuery> onSearch;

  @override
  State<AlertsPage> createState() => _AlertsPageState();
}

class _AlertsPageState extends State<AlertsPage> {
  List<SavedSearch>? _searches;
  List<NoticeSummary> _news = const [];
  bool _allNews = false;
  ApiFailure? _failure;

  /// Recherches dont un changement est en cours.
  final Set<String> _changing = {};

  @override
  void initState() {
    super.initState();
    if (widget.account.signedIn) _load();
  }

  Future<void> _load() async {
    setState(() => _failure = null);
    widget.references.loadReferences();
    try {
      final (searches, news) = await (
        widget.account.savedSearches(),
        widget.account.news(),
      ).wait;
      if (!mounted) return;
      setState(() {
        _searches = searches;
        _news = news.notices;
      });
      if (news.unseen > 0) await widget.account.markNewsSeen();
    } on ParallelWaitError catch (error) {
      final failure = _failureOf(error);
      if (!mounted) return;
      // Une liste déjà affichée reste lisible hors ligne.
      if (_searches != null && widget.account.signedIn) {
        _explain(failure);
      } else {
        setState(() {
          _searches = null;
          _failure = failure;
        });
      }
    }
  }

  static ApiFailure _failureOf(ParallelWaitError error) {
    final (searches, news) = error.errors as (AsyncError?, AsyncError?);
    final cause = (searches ?? news)?.error;
    return cause is ApiException ? cause.failure : ApiFailure.server;
  }

  void _explain(ApiFailure failure) => ScaffoldMessenger.of(context)
    ..hideCurrentSnackBar()
    ..showSnackBar(
      SnackBar(
        content: Text(failureText(AppLocalizations.of(context), failure)),
      ),
    );

  /// Remplace la recherche par [changed], ou la retire si elle est nulle, une fois le serveur d'accord.
  Future<void> _change(
    SavedSearch search,
    SavedSearch? changed,
    Future<void> Function() call,
  ) async {
    if (!_changing.add(search.id)) return;
    setState(() {});
    try {
      await call();
      if (!mounted) return;
      setState(
        () => _searches = [
          for (final other in _searches ?? const <SavedSearch>[])
            if (other.id != search.id) other else ?changed,
        ],
      );
    } on ApiException catch (error) {
      if (!mounted) return;
      if (error.failure == ApiFailure.notFound) {
        // Supprimée depuis un autre téléphone.
        await _load();
      } else {
        _explain(error.failure);
      }
    } finally {
      _changing.remove(search.id);
      if (mounted) setState(() {});
    }
  }

  Future<void> _setAlert(SavedSearch search, bool alert) => _change(
    search,
    search.withAlert(alert),
    () => widget.account.setSearchAlert(
      search,
      alert: alert,
      language: Localizations.localeOf(context).languageCode,
    ),
  );

  Future<void> _delete(SavedSearch search) async {
    final l10n = AppLocalizations.of(context);
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        // Petit écran et grands caractères.
        scrollable: true,
        title: Text(l10n.searchDeleteQuestion),
        content: Text(search.name),
        actions: [
          TextButton(
            onPressed: () => Navigator.of(context).pop(false),
            child: Text(l10n.cancel),
          ),
          TextButton(
            onPressed: () => Navigator.of(context).pop(true),
            child: Text(l10n.searchDelete),
          ),
        ],
      ),
    );
    if (!(confirmed ?? false) || !mounted) return;
    await _change(search, null, () => widget.account.deleteSearch(search.id));
  }

  Future<void> _verifyEmail() async {
    final messenger = ScaffoldMessenger.of(context);
    final done = AppLocalizations.of(context).emailVerified;
    final verified = await Navigator.of(context).push<bool>(
      MaterialPageRoute(
        builder: (_) => EmailVerificationPage(account: widget.account),
      ),
    );
    if (verified ?? false) {
      messenger.showSnackBar(SnackBar(content: Text(done)));
    }
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return Scaffold(
      appBar: AppBar(
        leading: BackButton(onPressed: widget.onBack),
        title: Text(l10n.tabAlerts),
      ),
      body: _buildBody(l10n),
    );
  }

  Widget _buildBody(AppLocalizations l10n) {
    if (!widget.account.signedIn) {
      return MessageView(
        icon: JkIcons.bell,
        text: l10n.alertsGuest,
        actionLabel: l10n.registerTitle,
        onAction: () => askToSignIn(context, widget.account),
      );
    }
    if (_failure case final failure?) {
      return FailureView(failure: failure, onRetry: _load);
    }
    final searches = _searches;
    if (searches == null) {
      return const Center(child: CircularProgressIndicator());
    }
    if (searches.isEmpty && _news.isEmpty) {
      return MessageView(
        icon: JkIcons.bell,
        title: l10n.searchesNone,
        text: l10n.searchesNoneHint,
        actionLabel: l10n.tabNotices,
        onAction: () => widget.onSearch(const NoticeQuery()),
      );
    }
    final news = _allNews ? _news : _news.take(_shortNews);
    return RefreshIndicator(
      onRefresh: _load,
      // Le nom des critères et l'état de l'adresse peuvent arriver après la liste.
      child: ListenableBuilder(
        listenable: Listenable.merge([widget.account, widget.references]),
        builder: (context, _) => ListView(
          physics: const AlwaysScrollableScrollPhysics(),
          padding: const EdgeInsets.only(bottom: 16),
          children: [
            if (!widget.account.emailVerified &&
                searches.any((search) => search.alert))
              _buildVerification(l10n),
            _Title(l10n.alertsNews),
            if (_news.isEmpty)
              Padding(
                padding: const EdgeInsets.fromLTRB(20, 0, 20, 12),
                child: Text(l10n.alertsNewsNone),
              ),
            for (final notice in news) ...[
              NoticeCard(
                key: ValueKey('avis-${notice.id}'),
                notice: notice,
                action: FavoriteButton(
                  account: widget.account,
                  noticeId: notice.id,
                ),
                onTap: () => widget.onNotice(notice),
              ),
              const Divider(indent: 16, endIndent: 16),
            ],
            if (news.length < _news.length)
              TextButton(
                onPressed: () => setState(() => _allNews = true),
                child: Text(l10n.seeAll),
              ),
            _Title(l10n.searches),
            if (searches.isEmpty)
              Padding(
                padding: const EdgeInsets.fromLTRB(20, 0, 20, 12),
                child: Text(l10n.searchesNoneHint),
              ),
            for (final search in searches) _buildSearch(l10n, search),
          ],
        ),
      ),
    );
  }

  Widget _buildVerification(AppLocalizations l10n) => Card.filled(
    margin: const EdgeInsets.fromLTRB(16, 12, 16, 4),
    color: JobKibarColors.primarySoft,
    child: Padding(
      padding: const EdgeInsets.fromLTRB(16, 16, 16, 8),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(l10n.searchAlertUnverified),
          TextButton(
            onPressed: _verifyEmail,
            style: TextButton.styleFrom(
              padding: const EdgeInsetsDirectional.only(end: 12),
              minimumSize: const Size(48, 48),
            ),
            child: Text(l10n.emailVerify),
          ),
        ],
      ),
    ),
  );

  Widget _buildSearch(AppLocalizations l10n, SavedSearch search) {
    final description = describeQuery(l10n, widget.references, search.query);
    final busy = _changing.contains(search.id);
    return Card.outlined(
      key: ValueKey(search.id),
      margin: const EdgeInsets.fromLTRB(16, 0, 16, 10),
      shape: const RoundedRectangleBorder(
        borderRadius: BorderRadius.all(Radius.circular(14)),
        side: BorderSide(color: JobKibarColors.border),
      ),
      clipBehavior: Clip.antiAlias,
      child: Column(
        children: [
          ListTile(
            contentPadding: const EdgeInsetsDirectional.only(start: 16, end: 6),
            title: Text(
              search.name,
              style: Theme.of(context).textTheme.titleMedium,
            ),
            subtitle: description == search.name ? null : Text(description),
            onTap: () => widget.onSearch(search.query),
            trailing: IconButton(
              tooltip: l10n.searchDelete,
              icon: const JkIcon(JkIcons.trash),
              onPressed: busy ? null : () => _delete(search),
            ),
          ),
          SwitchListTile(
            title: Text(l10n.searchAlertShort),
            value: search.alert,
            onChanged: busy ? null : (value) => _setAlert(search, value),
          ),
        ],
      ),
    );
  }
}

class _Title extends StatelessWidget {
  const _Title(this.text);

  final String text;

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.fromLTRB(20, 20, 20, 10),
    child: Semantics(
      header: true,
      child: Text(text, style: Theme.of(context).textTheme.titleLarge),
    ),
  );
}
