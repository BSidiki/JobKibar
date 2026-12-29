import 'package:material_ui/material_ui.dart';

import '../data/account_controller.dart';
import '../data/api_client.dart';
import '../data/models.dart';
import '../data/notice_list_controller.dart';
import '../data/notice_query.dart';
import '../data/saved_search.dart';
import '../l10n/app_localizations.dart';
import 'account_form.dart';
import 'email_code_pages.dart';
import 'formats.dart';
import 'message_view.dart';

const _maxNameLength = 80;

/// Critères d'une recherche en une ligne, par exemple « infirmier · Mali · CDD ».
String describeQuery(
  AppLocalizations l10n,
  NoticeListController references,
  NoticeQuery query,
) {
  // Une référence pas encore chargée, ou désactivée depuis, garde son code.
  Iterable<String> names(Iterable<String> codes, List<Reference> known) =>
      codes.map(
        (code) =>
            known
                .where((reference) => reference.code == code)
                .firstOrNull
                ?.name(l10n.localeName) ??
            code,
      );
  final filters = query.filters;
  return [
    if (query.keywords.isNotEmpty) query.keywords,
    ...names(query.countries ?? const {}, references.countries),
    ...names(filters.categories, references.categories),
    ...filters.types.map((type) => noticeTypeLabel(l10n, type)),
    if (filters.organization case final organization?) organization.label,
    if (filters.locality.isNotEmpty) filters.locality,
    if (filters.educationLevel.isNotEmpty) filters.educationLevel,
  ].join(' · ');
}

/// Donne un nom à la recherche en cours. Se ferme avec `true` une fois la recherche enregistrée.
class SaveSearchPage extends StatefulWidget {
  const SaveSearchPage({
    super.key,
    required this.account,
    required this.query,
    required this.description,
  });

  final AccountController account;
  final NoticeQuery query;
  final String description;

  @override
  State<SaveSearchPage> createState() => _SaveSearchPageState();
}

class _SaveSearchPageState extends State<SaveSearchPage> {
  final _form = GlobalKey<AccountFormState>();
  late final _name = TextEditingController(
    text: widget.description.characters.take(_maxNameLength).string.trim(),
  );
  bool _alert = true;

  @override
  void dispose() {
    _name.dispose();
    super.dispose();
  }

  Future<void> _save() async {
    await widget.account.saveSearch(
      _name.text.trim(),
      widget.query,
      alert: _alert,
      language: Localizations.localeOf(context).languageCode,
    );
    if (mounted) Navigator.of(context).pop(true);
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return Scaffold(
      appBar: AppBar(title: Text(l10n.searchSave)),
      body: SafeArea(
        child: AccountForm(
          key: _form,
          intro: widget.description,
          action: l10n.searchSaveAction,
          onSubmit: _save,
          describe: (error) =>
              error.failure == ApiFailure.conflict ? l10n.searchesFull : null,
          fields: [
            if (widget.query.hasDates) Text(l10n.searchDatesIgnored),
            TextFormField(
              controller: _name,
              maxLength: _maxNameLength,
              textInputAction: TextInputAction.done,
              onFieldSubmitted: (_) => _form.currentState?.submit(),
              validator: (value) => value == null || value.trim().isEmpty
                  ? l10n.searchNameMissing
                  : null,
              decoration: InputDecoration(
                labelText: l10n.searchName,
                counterText: '',
              ),
            ),
            SwitchListTile(
              contentPadding: EdgeInsets.zero,
              title: Text(l10n.searchAlert),
              subtitle: Text(l10n.searchAlertInfo),
              value: _alert,
              onChanged: (value) => setState(() => _alert = value),
            ),
          ],
        ),
      ),
    );
  }
}

/// Recherches enregistrées. Se ferme avec celle que la personne veut relancer.
class SavedSearchesPage extends StatefulWidget {
  const SavedSearchesPage({
    super.key,
    required this.account,
    required this.references,
  });

  final AccountController account;
  final NoticeListController references;

  @override
  State<SavedSearchesPage> createState() => _SavedSearchesPageState();
}

class _SavedSearchesPageState extends State<SavedSearchesPage> {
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
    try {
      final searches = await widget.account.savedSearches();
      if (mounted) setState(() => _searches = searches);
    } on ApiException catch (error) {
      if (!mounted) return;
      // Une liste déjà affichée reste lisible hors ligne.
      if (_searches != null && widget.account.signedIn) {
        _explain(error);
      } else {
        setState(() {
          _searches = null;
          _failure = error.failure;
        });
      }
    }
  }

  void _explain(ApiException error) => ScaffoldMessenger.of(context)
    ..hideCurrentSnackBar()
    ..showSnackBar(
      SnackBar(
        content: Text(failureText(AppLocalizations.of(context), error.failure)),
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
        _explain(error);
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
    final searches = _searches;
    final failure = _failure;
    return Scaffold(
      appBar: AppBar(title: Text(l10n.searches)),
      body: SafeArea(
        child: failure != null
            ? FailureView(failure: failure, onRetry: _load)
            : searches == null
            ? const Center(child: CircularProgressIndicator())
            : searches.isEmpty
            ? MessageView(
                icon: Icons.manage_search,
                title: l10n.searchesNone,
                text: l10n.searchesNoneHint,
              )
            : RefreshIndicator(
                onRefresh: _load,
                // Le nom des critères et l'état de l'adresse peuvent arriver après la liste.
                child: ListenableBuilder(
                  listenable: Listenable.merge([
                    widget.account,
                    widget.references,
                  ]),
                  builder: (context, _) => ListView(
                    physics: const AlwaysScrollableScrollPhysics(),
                    padding: const EdgeInsets.all(16),
                    children: [
                      if (!widget.account.emailVerified &&
                          searches.any((search) => search.alert))
                        _buildVerification(l10n),
                      for (final search in searches) _buildItem(l10n, search),
                    ],
                  ),
                ),
              ),
      ),
    );
  }

  Widget _buildVerification(AppLocalizations l10n) {
    final colors = Theme.of(context).colorScheme;
    return Card.filled(
      margin: const EdgeInsets.only(bottom: 16),
      color: colors.secondaryContainer,
      child: Padding(
        padding: const EdgeInsets.fromLTRB(16, 16, 16, 8),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text(
              l10n.searchAlertUnverified,
              style: TextStyle(color: colors.onSecondaryContainer),
            ),
            TextButton(onPressed: _verifyEmail, child: Text(l10n.emailVerify)),
          ],
        ),
      ),
    );
  }

  Widget _buildItem(AppLocalizations l10n, SavedSearch search) {
    final description = describeQuery(l10n, widget.references, search.query);
    final busy = _changing.contains(search.id);
    return Card.outlined(
      key: ValueKey(search.id),
      margin: const EdgeInsets.only(bottom: 10),
      clipBehavior: Clip.antiAlias,
      child: Column(
        children: [
          ListTile(
            contentPadding: const EdgeInsetsDirectional.only(start: 16, end: 6),
            title: Text(search.name),
            subtitle: description == search.name ? null : Text(description),
            onTap: () => Navigator.of(context).pop(search),
            trailing: IconButton(
              tooltip: l10n.searchDelete,
              icon: const Icon(Icons.delete_outline),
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
