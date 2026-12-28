import 'package:collection/collection.dart';
import 'package:material_ui/material_ui.dart';

import '../data/api_client.dart';
import '../data/models.dart';
import '../data/notice_list_controller.dart';
import '../data/notice_query.dart';
import '../l10n/app_localizations.dart';
import 'formats.dart';
import 'organization_picker_page.dart';

/// Filtres détaillés. Rien ne change dans la liste avant « Voir les avis ».
class FilterPage extends StatefulWidget {
  const FilterPage({super.key, required this.api, required this.controller});

  final ApiClient api;
  final NoticeListController controller;

  @override
  State<FilterPage> createState() => _FilterPageState();
}

class _FilterPageState extends State<FilterPage> {
  late final NoticeFilters _initial = widget.controller.query.filters;
  late Set<String> _categories = {..._initial.categories};
  late Set<NoticeType> _types = {..._initial.types};
  late Organization? _organization = _initial.organization;
  late final _level = TextEditingController(text: _initial.educationLevel);
  late final _locality = TextEditingController(text: _initial.locality);
  late DateTime? _publishedFrom = _initial.publishedFrom;
  late DateTime? _publishedTo = _initial.publishedTo;
  late DateTime? _deadlineFrom = _initial.deadlineFrom;
  late DateTime? _deadlineTo = _initial.deadlineTo;

  bool get _datesValid =>
      _inOrder(_publishedFrom, _publishedTo) &&
      _inOrder(_deadlineFrom, _deadlineTo);

  static bool _inOrder(DateTime? from, DateTime? to) =>
      from == null || to == null || !to.isBefore(from);

  @override
  void initState() {
    super.initState();
    widget.controller.loadReferences();
  }

  @override
  void dispose() {
    _level.dispose();
    _locality.dispose();
    super.dispose();
  }

  void _clear() => setState(() {
    _categories = {};
    _types = {};
    _organization = null;
    _level.clear();
    _locality.clear();
    _publishedFrom = _publishedTo = _deadlineFrom = _deadlineTo = null;
  });

  void _apply() => Navigator.of(context).pop(
    NoticeFilters(
      categories: _categories,
      types: _types,
      organization: _organization,
      educationLevel: _level.text.trim(),
      locality: _locality.text.trim(),
      publishedFrom: _publishedFrom,
      publishedTo: _publishedTo,
      deadlineFrom: _deadlineFrom,
      deadlineTo: _deadlineTo,
    ),
  );

  Future<void> _pickOrganization() async {
    final picked = await Navigator.of(context).push<Organization>(
      MaterialPageRoute(builder: (_) => OrganizationPickerPage(widget.api)),
    );
    if (picked != null && mounted) setState(() => _organization = picked);
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return Scaffold(
      appBar: AppBar(
        title: Text(l10n.filters),
        actions: [
          TextButton(
            onPressed: _clear,
            style: TextButton.styleFrom(foregroundColor: Colors.white),
            child: Text(l10n.clearFilters),
          ),
        ],
      ),
      body: SafeArea(
        child: ListView(
          padding: const EdgeInsets.fromLTRB(16, 4, 16, 24),
          children: [
            _SectionTitle(l10n.filterType),
            Wrap(
              spacing: 8,
              children: [
                for (final type in NoticeType.values)
                  FilterChip(
                    label: Text(noticeTypeLabel(l10n, type)),
                    selected: _types.contains(type),
                    onSelected: (selected) => setState(
                      () => selected ? _types.add(type) : _types.remove(type),
                    ),
                  ),
              ],
            ),
            _SectionTitle(l10n.filterOrganization),
            _buildOrganization(l10n),
            _SectionTitle(l10n.filterLocality),
            TextField(
              controller: _locality,
              maxLength: 100,
              decoration: const InputDecoration(counterText: ''),
            ),
            _SectionTitle(l10n.filterLevel),
            TextField(
              controller: _level,
              maxLength: 100,
              decoration: InputDecoration(
                hintText: l10n.filterLevelHint,
                counterText: '',
              ),
            ),
            _SectionTitle(l10n.filterDeadline),
            _DateRange(
              from: _deadlineFrom,
              to: _deadlineTo,
              valid: _inOrder(_deadlineFrom, _deadlineTo),
              onFrom: (date) => setState(() => _deadlineFrom = date),
              onTo: (date) => setState(() => _deadlineTo = date),
            ),
            _SectionTitle(l10n.filterPublished),
            _DateRange(
              from: _publishedFrom,
              to: _publishedTo,
              valid: _inOrder(_publishedFrom, _publishedTo),
              onFrom: (date) => setState(() => _publishedFrom = date),
              onTo: (date) => setState(() => _publishedTo = date),
            ),
            _SectionTitle(l10n.filterCategory),
            ListenableBuilder(
              listenable: widget.controller,
              builder: (context, _) => _buildCategories(l10n),
            ),
          ],
        ),
      ),
      bottomNavigationBar: SafeArea(
        child: Padding(
          padding: const EdgeInsets.all(16),
          child: FilledButton(
            onPressed: _datesValid ? _apply : null,
            child: Text(l10n.showResults),
          ),
        ),
      ),
    );
  }

  Widget _buildOrganization(AppLocalizations l10n) => ListTile(
    contentPadding: const EdgeInsets.only(left: 12),
    tileColor: Theme.of(context).colorScheme.surface,
    shape: RoundedRectangleBorder(
      borderRadius: BorderRadius.circular(8),
      side: BorderSide(color: Theme.of(context).colorScheme.outline),
    ),
    title: Text(_organization?.label ?? l10n.anyOrganization),
    trailing: _organization == null
        ? const Padding(
            padding: EdgeInsets.only(right: 12),
            child: Icon(Icons.chevron_right),
          )
        : IconButton(
            tooltip: l10n.removeOrganization,
            icon: const Icon(Icons.close),
            onPressed: () => setState(() => _organization = null),
          ),
    onTap: _pickOrganization,
  );

  Widget _buildCategories(AppLocalizations l10n) {
    // Le serveur trie par nom français.
    final categories = l10n.localeName == 'en'
        ? widget.controller.categories.sortedBy(
            (category) => category.nameEn.toLowerCase(),
          )
        : widget.controller.categories;
    if (categories.isEmpty) {
      return Row(
        children: [
          Expanded(child: Text(l10n.referencesFailed)),
          TextButton(
            onPressed: widget.controller.loadReferences,
            child: Text(l10n.retry),
          ),
        ],
      );
    }
    return Column(
      children: [
        for (final category in categories)
          CheckboxListTile(
            contentPadding: EdgeInsets.zero,
            controlAffinity: ListTileControlAffinity.leading,
            title: Text(category.name(l10n.localeName)),
            value: _categories.contains(category.code),
            onChanged: (selected) => setState(
              () => selected ?? false
                  ? _categories.add(category.code)
                  : _categories.remove(category.code),
            ),
          ),
      ],
    );
  }
}

class _SectionTitle extends StatelessWidget {
  const _SectionTitle(this.text);

  final String text;

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.only(top: 20, bottom: 8),
    child: Semantics(
      header: true,
      child: Text(text, style: Theme.of(context).textTheme.titleMedium),
    ),
  );
}

class _DateRange extends StatelessWidget {
  const _DateRange({
    required this.from,
    required this.to,
    required this.valid,
    required this.onFrom,
    required this.onTo,
  });

  final DateTime? from;
  final DateTime? to;
  final bool valid;
  final ValueChanged<DateTime?> onFrom;
  final ValueChanged<DateTime?> onTo;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final theme = Theme.of(context);
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Row(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Expanded(
              child: _DateField(
                label: l10n.dateFrom,
                value: from,
                onChanged: onFrom,
              ),
            ),
            const SizedBox(width: 12),
            Expanded(
              child: _DateField(label: l10n.dateTo, value: to, onChanged: onTo),
            ),
          ],
        ),
        if (!valid)
          Padding(
            padding: const EdgeInsets.only(top: 6),
            child: Text(
              l10n.dateOrderError,
              style: TextStyle(color: theme.colorScheme.error),
            ),
          ),
      ],
    );
  }
}

class _DateField extends StatelessWidget {
  const _DateField({
    required this.label,
    required this.value,
    required this.onChanged,
  });

  final String label;
  final DateTime? value;
  final ValueChanged<DateTime?> onChanged;

  Future<void> _pick(BuildContext context) async {
    final today = DateTime.now();
    final picked = await showDatePicker(
      context: context,
      initialDate: value ?? today,
      firstDate: DateTime(today.year - 5),
      lastDate: DateTime(today.year + 5, 12, 31),
    );
    if (picked != null) onChanged(picked);
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final value = this.value;
    return InkWell(
      onTap: () => _pick(context),
      borderRadius: BorderRadius.circular(8),
      child: InputDecorator(
        decoration: InputDecoration(
          labelText: label,
          floatingLabelBehavior: FloatingLabelBehavior.always,
          suffixIcon: value == null
              ? const Icon(Icons.calendar_today_outlined, size: 20)
              : IconButton(
                  tooltip: l10n.clearDate,
                  icon: const Icon(Icons.close, size: 20),
                  onPressed: () => onChanged(null),
                ),
        ),
        child: Text(value == null ? l10n.dateAny : formatDate(l10n, value)),
      ),
    );
  }
}
