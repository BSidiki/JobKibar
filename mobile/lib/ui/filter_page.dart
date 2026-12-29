import 'package:collection/collection.dart';
import 'package:material_ui/material_ui.dart';

import '../data/api_client.dart';
import '../data/models.dart';
import '../data/notice_list_controller.dart';
import '../data/notice_query.dart';
import '../l10n/app_localizations.dart';
import 'brand/icons.dart';
import 'choice_sheet.dart';
import 'formats.dart';
import 'organization_picker_page.dart';
import 'theme.dart';

/// Choix rendu par la page de filtres. [countries] : `null`, tous.
typedef FilterChoice = ({Set<String>? countries, NoticeFilters filters});

/// Filtres de recherche. Rien ne change dans la liste avant « Appliquer les filtres ».
class FilterPage extends StatefulWidget {
  const FilterPage({super.key, required this.api, required this.controller});

  final ApiClient api;
  final NoticeListController controller;

  @override
  State<FilterPage> createState() => _FilterPageState();
}

class _FilterPageState extends State<FilterPage> {
  late final NoticeFilters _initial = widget.controller.query.filters;
  late Set<String> _countries = {...?widget.controller.query.countries};
  late Set<OrganizationSector> _sectors = _initial.sectors;
  late Set<NoticeType> _types = _initial.types;
  late String _level = _initial.educationLevel;
  late Set<String> _categories = _initial.categories;
  late _Period _published = (
    from: _initial.publishedFrom,
    to: _initial.publishedTo,
  );
  late Organization? _organization = _initial.organization;
  late final _locality = TextEditingController(text: _initial.locality);
  late _Period _deadline = (
    from: _initial.deadlineFrom,
    to: _initial.deadlineTo,
  );

  @override
  void initState() {
    super.initState();
    widget.controller.loadReferences();
  }

  @override
  void dispose() {
    _locality.dispose();
    super.dispose();
  }

  void _clear() => setState(() {
    _countries = {};
    _sectors = const {};
    _types = const {};
    _level = '';
    _categories = const {};
    _published = _anyPeriod;
    _organization = null;
    _locality.clear();
    _deadline = _anyPeriod;
  });

  void _apply() {
    final known = widget.controller.countries.map((country) => country.code);
    final everywhere =
        _countries.isEmpty ||
        known.isNotEmpty && known.every(_countries.contains);
    Navigator.of(context).pop<FilterChoice>((
      countries: everywhere ? null : _countries,
      filters: NoticeFilters(
        categories: _categories,
        types: _types,
        sectors: _sectors,
        organization: _organization,
        educationLevel: _level,
        locality: _locality.text.trim(),
        publishedFrom: _published.from,
        publishedTo: _published.to,
        deadlineFrom: _deadline.from,
        deadlineTo: _deadline.to,
      ),
    ));
  }

  Future<void> _pickOrganization() async {
    final picked = await Navigator.of(context).push<Organization>(
      MaterialPageRoute(builder: (_) => OrganizationPickerPage(widget.api)),
    );
    if (picked != null && mounted) setState(() => _organization = picked);
  }

  Future<void> _pickLevel(AppLocalizations l10n) async {
    final picked = await chooseOne(
      context,
      title: l10n.filterLevel,
      choices: [
        ('', l10n.anyLevel),
        for (final level in EducationLevel.values)
          (level.code, levelLabel(l10n, level.code)),
      ],
      selected: _level,
    );
    if (picked != null && mounted) setState(() => _level = picked);
  }

  Future<void> _pickCategories(AppLocalizations l10n) async {
    await widget.controller.loadReferences();
    if (!mounted) return;
    final categories = widget.controller.categories;
    if (categories.isEmpty) {
      _tell(l10n.referencesFailed);
      return;
    }
    final picked = await chooseMany(
      context,
      title: l10n.filterDomain,
      any: l10n.anyDomain,
      choices: [
        // Le serveur trie par nom français.
        for (final category
            in l10n.localeName == 'en'
                ? categories.sortedBy((one) => one.nameEn.toLowerCase())
                : categories)
          (category.code, category.name(l10n.localeName)),
      ],
      selected: _categories,
    );
    if (picked != null && mounted) setState(() => _categories = picked);
  }

  Future<void> _pickPublished(AppLocalizations l10n) async {
    final today = DateUtils.dateOnly(DateTime.now());
    final choice = await chooseOne<int>(
      context,
      title: l10n.filterPublished,
      choices: [
        (-1, l10n.anyDate),
        (0, l10n.dateToday),
        (7, l10n.dateWeek),
        (30, l10n.dateMonth),
        (_chosenPeriod, l10n.dateChoose),
      ],
      selected: _published == _anyPeriod
          ? -1
          : _recentDays(_published) ?? _chosenPeriod,
    );
    if (choice == null || !mounted) return;
    if (choice == _chosenPeriod) {
      final period = await _pickPeriod(_published, lastDate: today);
      if (period != null && mounted) setState(() => _published = period);
      return;
    }
    setState(
      () => _published = choice < 0
          ? _anyPeriod
          : (from: DateUtils.addDaysToDate(today, -choice), to: null),
    );
  }

  Future<void> _pickDeadline() async {
    final period = await _pickPeriod(_deadline);
    if (period != null && mounted) setState(() => _deadline = period);
  }

  Future<_Period?> _pickPeriod(_Period current, {DateTime? lastDate}) async {
    final today = DateUtils.dateOnly(DateTime.now());
    final last = lastDate ?? DateTime(today.year + 5, 12, 31);
    final from = current.from;
    final to = current.to ?? last;
    final picked = await showDateRangePicker(
      context: context,
      firstDate: DateTime(today.year - 5),
      lastDate: last,
      initialDateRange: from == null || from.isAfter(to) || to.isAfter(last)
          ? null
          : DateTimeRange(start: from, end: to),
      saveText: AppLocalizations.of(context).validate,
    );
    return picked == null ? null : (from: picked.start, to: picked.end);
  }

  void _tell(String message) => ScaffoldMessenger.of(context)
    ..hideCurrentSnackBar()
    ..showSnackBar(SnackBar(content: Text(message)));

  void _toggleCountry(String code) => setState(
    () => _countries.contains(code)
        ? _countries.remove(code)
        : _countries.add(code),
  );

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return Scaffold(
      appBar: AppBar(
        title: Text(l10n.filters),
        bottom: const PreferredSize(
          preferredSize: Size.fromHeight(1),
          child: Divider(),
        ),
      ),
      body: SingleChildScrollView(
        padding: const EdgeInsets.fromLTRB(20, 0, 20, 12),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Align(
              alignment: AlignmentDirectional.centerEnd,
              child: TextButton(
                onPressed: _clear,
                style: TextButton.styleFrom(
                  padding: const EdgeInsets.symmetric(horizontal: 4),
                ),
                child: Text(l10n.filtersReset),
              ),
            ),
            _Label(l10n.filterCountry, top: 0),
            ListenableBuilder(
              listenable: widget.controller,
              builder: (context, _) => _buildCountries(l10n),
            ),
            _Label(l10n.filterSector),
            _ChoiceField(
              text: _sectors.isEmpty
                  ? l10n.anySector
                  : _sectors.map((one) => sectorLabel(l10n, one)).join(', '),
              onTap: () async {
                final picked = await chooseMany(
                  context,
                  title: l10n.filterSector,
                  any: l10n.anySector,
                  choices: [
                    for (final sector in OrganizationSector.values)
                      (sector, sectorLabel(l10n, sector)),
                  ],
                  selected: _sectors,
                );
                if (picked != null && mounted) {
                  setState(() => _sectors = picked);
                }
              },
            ),
            _Label(l10n.filterType),
            _ChoiceField(
              text: _types.isEmpty
                  ? l10n.anyType
                  : _types.map((one) => noticeTypeLabel(l10n, one)).join(', '),
              onTap: () async {
                final picked = await chooseMany(
                  context,
                  title: l10n.filterType,
                  any: l10n.anyType,
                  choices: [
                    for (final type in NoticeType.values)
                      (type, noticeTypeLabel(l10n, type)),
                  ],
                  selected: _types,
                );
                if (picked != null && mounted) setState(() => _types = picked);
              },
            ),
            _Label(l10n.filterLevel),
            _ChoiceField(
              text: _level.isEmpty ? l10n.anyLevel : levelLabel(l10n, _level),
              onTap: () => _pickLevel(l10n),
            ),
            _Label(l10n.filterDomain),
            ListenableBuilder(
              listenable: widget.controller,
              builder: (context, _) => _ChoiceField(
                text: _categories.isEmpty
                    ? l10n.anyDomain
                    : _categories
                          .map((code) => _categoryName(l10n, code))
                          .join(', '),
                onTap: () => _pickCategories(l10n),
              ),
            ),
            _Label(l10n.filterPublished),
            _ChoiceField(
              text: _periodLabel(l10n, _published),
              icon: JkIcons.calendar,
              onTap: () => _pickPublished(l10n),
            ),
            const SizedBox(height: 14),
            // JobKibar ne publie que des offres vérifiées : l'interrupteur le montre, et l'explique si on le touche.
            SwitchListTile(
              contentPadding: EdgeInsets.zero,
              title: Text(l10n.verifiedOnly),
              value: true,
              onChanged: (_) => _tell(l10n.verifiedAlways),
            ),
            const Divider(),
            _buildMore(l10n),
          ],
        ),
      ),
      bottomNavigationBar: SafeArea(
        child: Padding(
          padding: const EdgeInsets.fromLTRB(16, 10, 16, 16),
          child: FilledButton(
            onPressed: _apply,
            style: FilledButton.styleFrom(minimumSize: const Size(64, 58)),
            child: Row(
              mainAxisSize: MainAxisSize.min,
              children: [
                const JkIcon(JkIcons.search, size: 28),
                const SizedBox(width: 14),
                Flexible(child: Text(l10n.filtersApply)),
              ],
            ),
          ),
        ),
      ),
    );
  }

  String _categoryName(AppLocalizations l10n, String code) =>
      widget.controller.categories
          .where((category) => category.code == code)
          .firstOrNull
          ?.name(l10n.localeName) ??
      code;

  Widget _buildCountries(AppLocalizations l10n) => Wrap(
    spacing: 13,
    runSpacing: 4,
    children: [
      _CountryChip(
        label: l10n.filterAll,
        selected: _countries.isEmpty,
        onTap: () => setState(() => _countries = {}),
      ),
      for (final country in widget.controller.countries)
        _CountryChip(
          label: country.code,
          name: country.name(l10n.localeName),
          selected: _countries.contains(country.code),
          onTap: () => _toggleCountry(country.code),
        ),
    ],
  );

  /// Critères absents des maquettes, gardés à portée de main.
  Widget _buildMore(AppLocalizations l10n) {
    final organization = _organization;
    return ExpansionTile(
      title: Text(l10n.moreCriteria),
      tilePadding: EdgeInsets.zero,
      childrenPadding: const EdgeInsets.only(bottom: 12),
      expandedCrossAxisAlignment: CrossAxisAlignment.stretch,
      shape: const Border(),
      maintainState: true,
      initiallyExpanded:
          organization != null ||
          _initial.locality.isNotEmpty ||
          _deadline != _anyPeriod,
      children: [
        _Label(l10n.filterOrganization, top: 0),
        _ChoiceField(
          text: organization?.label ?? l10n.anyOrganization,
          onTap: _pickOrganization,
          clearLabel: organization == null ? null : l10n.removeOrganization,
          onClear: () => setState(() => _organization = null),
        ),
        _Label(l10n.filterLocality),
        TextField(
          controller: _locality,
          maxLength: 100,
          decoration: const InputDecoration(counterText: ''),
        ),
        _Label(l10n.filterDeadline),
        _ChoiceField(
          text: _periodLabel(l10n, _deadline),
          icon: JkIcons.calendar,
          onTap: _pickDeadline,
          clearLabel: _deadline == _anyPeriod ? null : l10n.clearDate,
          onClear: () => setState(() => _deadline = _anyPeriod),
        ),
      ],
    );
  }
}

typedef _Period = ({DateTime? from, DateTime? to});

const _Period _anyPeriod = (from: null, to: null);
const _chosenPeriod = -2;

/// Nombre de jours d'une période qui va jusqu'à aujourd'hui, si elle fait partie des choix proposés.
int? _recentDays(_Period period) {
  final from = period.from;
  if (from == null || period.to != null) return null;
  final today = DateUtils.dateOnly(DateTime.now());
  return [0, 7, 30].firstWhereOrNull(
    (days) => DateUtils.isSameDay(from, DateUtils.addDaysToDate(today, -days)),
  );
}

String _periodLabel(AppLocalizations l10n, _Period period) =>
    switch ((period.from, period.to)) {
      (null, null) => l10n.anyDate,
      (final from?, null) => switch (_recentDays(period)) {
        0 => l10n.dateToday,
        7 => l10n.dateWeek,
        30 => l10n.dateMonth,
        _ => l10n.dateSince(formatDate(l10n, from)),
      },
      (null, final to?) => l10n.dateUntil(formatDate(l10n, to)),
      (final from?, final to?) => l10n.dateBetween(
        formatDate(l10n, from),
        formatDate(l10n, to),
      ),
    };

class _Label extends StatelessWidget {
  const _Label(this.text, {this.top = 16});

  final String text;
  final double top;

  @override
  Widget build(BuildContext context) => Padding(
    padding: EdgeInsets.only(top: top, bottom: 8),
    child: Semantics(
      header: true,
      child: Text(text, style: Theme.of(context).textTheme.titleMedium),
    ),
  );
}

class _CountryChip extends StatelessWidget {
  const _CountryChip({
    required this.label,
    required this.selected,
    required this.onTap,
    this.name,
  });

  final String label;

  /// Nom complet, pour les lecteurs d'écran et l'appui long.
  final String? name;
  final bool selected;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) => ChoiceChip(
    label: Text(label, semanticsLabel: name),
    tooltip: name,
    selected: selected,
    onSelected: (_) => onTap(),
    showCheckmark: false,
    backgroundColor: JobKibarColors.chip,
    selectedColor: JobKibarColors.primary,
    side: BorderSide.none,
    shape: const StadiumBorder(),
    labelStyle: TextStyle(
      fontFamily: 'Poppins',
      fontWeight: FontWeight.w600,
      fontSize: 15,
      color: selected ? JobKibarColors.white : JobKibarColors.ink,
    ),
    padding: const EdgeInsets.symmetric(horizontal: 17, vertical: 9),
  );
}

/// Champ qui ouvre une liste de choix.
class _ChoiceField extends StatelessWidget {
  const _ChoiceField({
    required this.text,
    required this.onTap,
    this.icon = JkIcons.chevronDown,
    this.clearLabel,
    this.onClear,
  });

  final String text;
  final VoidCallback onTap;
  final JkIconData icon;

  /// Présent si le choix peut être effacé d'ici.
  final String? clearLabel;
  final VoidCallback? onClear;

  @override
  Widget build(BuildContext context) => Semantics(
    button: true,
    child: Material(
      color: JobKibarColors.white,
      shape: const RoundedRectangleBorder(
        borderRadius: BorderRadius.all(Radius.circular(13)),
        side: BorderSide(color: JobKibarColors.border),
      ),
      clipBehavior: Clip.antiAlias,
      child: InkWell(
        onTap: onTap,
        child: ConstrainedBox(
          constraints: const BoxConstraints(minHeight: 48),
          child: Row(
            children: [
              const SizedBox(width: 20),
              Expanded(
                child: Text(
                  text,
                  maxLines: 2,
                  overflow: TextOverflow.ellipsis,
                  style: Theme.of(context).textTheme.bodyLarge
                      ?.copyWith(height: 1.3),
                ),
              ),
              if (clearLabel case final label?)
                IconButton(
                  tooltip: label,
                  onPressed: onClear,
                  icon: const JkIcon(JkIcons.close, size: 20),
                )
              else
                Padding(
                  padding: const EdgeInsets.symmetric(horizontal: 12),
                  child: JkIcon(icon, size: 25, strokeWidth: 2),
                ),
            ],
          ),
        ),
      ),
    ),
  );
}
