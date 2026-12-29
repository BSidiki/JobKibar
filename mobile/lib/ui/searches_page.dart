import 'package:material_ui/material_ui.dart';

import '../data/account_controller.dart';
import '../data/api_client.dart';
import '../data/notice_list_controller.dart';
import '../data/notice_query.dart';
import '../data/saved_search.dart';
import '../l10n/app_localizations.dart';
import 'brand/icons.dart';
import 'email_code_pages.dart';
import 'message_view.dart';
import 'saved_search_pages.dart';
import 'theme.dart';

/// Recherches enregistrées et leurs alertes.
class SearchesPage extends StatefulWidget {
  const SearchesPage({
    super.key,
    required this.account,
    required this.references,
    required this.onSearch,
  });

  final AccountController account;

  /// Noms des pays et des domaines.
  final NoticeListController references;

  /// Relance une recherche enregistrée.
  final ValueChanged<NoticeQuery> onSearch;

  @override
  State<SearchesPage> createState() => _SearchesPageState();
}

class _SearchesPageState extends State<SearchesPage> {
  List<SavedSearch>? _searches;
  ApiFailure? _failure;

  /// Recherches dont un changement est en cours.
  final Set<String> _changing = {};

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    setState(() => _failure = null);
    widget.references.loadReferences();
    try {
      final searches = await widget.account.savedSearches();
      if (!mounted) return;
      setState(() => _searches = searches);
    } on ApiException catch (error) {
      final failure = error.failure;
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
      appBar: AppBar(title: Text(l10n.searches)),
      body: _buildBody(l10n),
    );
  }

  Widget _buildBody(AppLocalizations l10n) {
    if (_failure case final failure?) {
      return FailureView(failure: failure, onRetry: _load);
    }
    final searches = _searches;
    if (searches == null) {
      return const Center(child: CircularProgressIndicator());
    }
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
            const SizedBox(height: 12),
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
