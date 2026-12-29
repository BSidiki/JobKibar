import 'package:material_ui/material_ui.dart';

import '../data/account_controller.dart';
import '../data/api_client.dart';
import '../data/models.dart';
import '../data/notice_list_controller.dart';
import '../data/notice_query.dart';
import '../l10n/app_localizations.dart';
import 'account_form.dart';
import 'formats.dart';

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
    ...filters.sectors.map((sector) => sectorLabel(l10n, sector)),
    if (filters.organization case final organization?) organization.label,
    if (filters.locality.isNotEmpty) filters.locality,
    if (filters.educationLevel.isNotEmpty)
      levelLabel(l10n, filters.educationLevel),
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
      appBar: AppBar(title: Text(l10n.alertCreate)),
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
