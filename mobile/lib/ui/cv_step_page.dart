import 'package:flutter/services.dart';
import 'package:material_ui/material_ui.dart';

import '../cv/cv_sheet.dart';
import '../data/cv.dart';
import '../data/personal_files.dart';
import '../data/phone.dart';
import '../l10n/app_localizations.dart';
import 'brand/icons.dart';
import 'resume_page.dart';
import 'theme.dart';

/// Étapes du CV, dans l'ordre où on les remplit.
enum CvStep {
  contact(JkIcons.user),
  summary(JkIcons.fileText),
  experiences(JkIcons.briefcase),
  educations(JkIcons.school),
  skills(JkIcons.trophy),
  languages(JkIcons.language),
  extras(JkIcons.plus);

  const CvStep(this.icon);

  final JkIconData icon;

  CvStep? get next => index + 1 < values.length ? values[index + 1] : null;

  String title(AppLocalizations l10n) => switch (this) {
    contact => l10n.cvContact,
    summary => l10n.cvSummary,
    experiences => l10n.cvExperiences,
    educations => l10n.cvEducations,
    skills => l10n.cvSkills,
    languages => l10n.cvLanguages,
    extras => l10n.cvExtras,
  };

  bool isEmpty(Cv cv) => switch (this) {
    contact => cv.name.trim().isEmpty,
    summary => cv.summary.isEmpty,
    experiences => cv.experiences.isEmpty,
    educations => cv.educations.isEmpty,
    skills => cv.skills.isEmpty,
    languages => cv.languages.isEmpty,
    extras =>
      cv.personal.isEmpty && cv.interests.isEmpty && cv.references.isEmpty,
  };

  String progress(AppLocalizations l10n, Cv cv) => switch (this) {
    experiences => l10n.cvEntries(cv.experiences.length),
    educations => l10n.cvEntries(cv.educations.length),
    languages => l10n.cvEntries(cv.languages.length),
    _ => isEmpty(cv) ? l10n.cvStepEmpty : l10n.cvStepDone,
  };
}

/// Une étape du CV, enregistrée à chaque frappe. Se ferme avec `true` pour passer à la suivante.
class CvStepPage extends StatefulWidget {
  const CvStepPage({
    super.key,
    required this.cv,
    required this.files,
    required this.step,
  });

  final Cv cv;
  final PersonalFiles files;
  final CvStep step;

  @override
  State<CvStepPage> createState() => _CvStepPageState();
}

class _CvStepPageState extends State<CvStepPage> {
  Cv get _cv => widget.cv;

  Future<void> _save() => tryWithFile(context, widget.files.saveCv);

  void _change(VoidCallback change) {
    setState(change);
    _save();
  }

  Future<void> _edit(List<CvEntry> entries, CvEntry? existing) async {
    final entry = existing ?? CvEntry();
    if (existing == null) entries.add(entry);
    final keep = await Navigator.of(context).push<bool>(
      MaterialPageRoute(
        builder: (_) => CvEntryPage(
          entry: entry,
          language: _cv.language,
          education: widget.step == CvStep.educations,
          onChanged: _save,
        ),
      ),
    );
    if (!mounted) return;
    _change(() {
      if (!(keep ?? true) || entry.isEmpty) entries.remove(entry);
    });
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final step = widget.step;
    return Scaffold(
      appBar: AppBar(title: Text(step.title(l10n))),
      body: SafeArea(
        child: Column(
          children: [
            Expanded(
              child: ListView(
                padding: const EdgeInsets.fromLTRB(20, 4, 20, 20),
                children: [
                  LinearProgressIndicator(
                    value: (step.index + 1) / CvStep.values.length,
                    borderRadius: BorderRadius.circular(4),
                    minHeight: 6,
                  ),
                  const SizedBox(height: 8),
                  Text(
                    l10n.cvStepOf(step.index + 1, CvStep.values.length),
                    style: Theme.of(context).textTheme.bodySmall,
                  ),
                  const SizedBox(height: 14),
                  ...switch (step) {
                    CvStep.contact => _buildContact(l10n),
                    CvStep.summary => _buildSummary(l10n),
                    CvStep.experiences => _buildEntries(
                      l10n,
                      _cv.experiences,
                      info: l10n.cvExperiencesInfo,
                      add: l10n.cvAddExperience,
                    ),
                    CvStep.educations => _buildEntries(
                      l10n,
                      _cv.educations,
                      info: l10n.cvEducationsInfo,
                      add: l10n.cvAddEducation,
                    ),
                    CvStep.skills => _buildSkills(l10n),
                    CvStep.languages => _buildLanguages(l10n),
                    CvStep.extras => _buildExtras(l10n),
                  },
                ],
              ),
            ),
            Padding(
              padding: const EdgeInsets.fromLTRB(20, 8, 20, 14),
              child: SizedBox(
                width: double.infinity,
                child: FilledButton(
                  onPressed: () => Navigator.of(context).pop(true),
                  child: Text(step.next == null ? l10n.cvSee : l10n.cvNext),
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }

  Widget _info(String text) => Padding(
    padding: const EdgeInsets.only(bottom: 16),
    child: Text(text, style: Theme.of(context).textTheme.bodyMedium),
  );

  List<Widget> _buildContact(AppLocalizations l10n) => [
    CvField(
      label: l10n.cvName,
      initial: _cv.name,
      capitalization: TextCapitalization.words,
      onChanged: (text) => _change(() => _cv.name = text),
    ),
    CvTextField(
      label: l10n.cvHeadline,
      hint: l10n.cvHeadlineHint,
      text: _cv.headline,
      language: _cv.language,
      onChanged: _save,
    ),
    CvField(
      label: l10n.cvPhone,
      initial: _cv.phone,
      keyboard: TextInputType.phone,
      onChanged: (text) => _change(() => _cv.phone = text),
    ),
    CvField(
      label: l10n.cvEmail,
      initial: _cv.email,
      keyboard: TextInputType.emailAddress,
      error: _cv.email.trim().isEmpty || isEmailAddress(_cv.email.trim())
          ? null
          : l10n.emailInvalid,
      onChanged: (text) => _change(() => _cv.email = text),
    ),
    CvField(
      label: l10n.cvAddress,
      initial: _cv.address,
      capitalization: TextCapitalization.words,
      onChanged: (text) => _change(() => _cv.address = text),
    ),
    SwitchListTile(
      contentPadding: EdgeInsets.zero,
      title: Text(l10n.cvPhoto),
      subtitle: widget.files.photo == null ? Text(l10n.cvPhotoNone) : null,
      value: _cv.showPhoto && widget.files.photo != null,
      onChanged: widget.files.photo == null
          ? null
          : (show) => _change(() => _cv.showPhoto = show),
    ),
  ];

  List<Widget> _buildSummary(AppLocalizations l10n) => [
    _info(l10n.cvSummaryInfo),
    CvTextField(
      label: l10n.cvSummary,
      hint: l10n.cvSummaryHint,
      text: _cv.summary,
      language: _cv.language,
      lines: 6,
      maxLength: CvLimits.summary,
      onChanged: _save,
    ),
  ];

  List<Widget> _buildEntries(
    AppLocalizations l10n,
    List<CvEntry> entries, {
    required String info,
    required String add,
  }) {
    final theme = Theme.of(context);
    return [
      _info(info),
      for (final entry in CvEntry.sorted(entries))
        Card.outlined(
          margin: const EdgeInsets.only(bottom: 10),
          clipBehavior: Clip.antiAlias,
          child: ListTile(
            title: Text(
              entry.title.isEmpty
                  ? l10n.cvUntitled
                  : entry.title.of(_cv.language),
              style: theme.textTheme.titleMedium,
            ),
            subtitle: Text(
              [
                entry.organization.trim(),
                cvPeriod(l10n, entry),
              ].where((part) => part.isNotEmpty).join('\n'),
            ),
            trailing: const JkIcon(JkIcons.chevronRight, size: 22),
            onTap: () => _edit(entries, entry),
          ),
        ),
      const SizedBox(height: 4),
      OutlinedButton.icon(
        onPressed: () => _edit(entries, null),
        icon: JkIcon(JkIcons.plus, size: 22, color: context.jk.primary),
        label: Text(add),
      ),
    ];
  }

  List<Widget> _buildSkills(AppLocalizations l10n) => [
    _info(l10n.cvSkillsInfo),
    CvTextField(
      label: l10n.cvSkills,
      hint: l10n.cvSkillsHint,
      helper: l10n.cvOnePerLine,
      text: _cv.skills,
      language: _cv.language,
      lines: 8,
      maxLength: CvLimits.lines,
      onChanged: _save,
    ),
  ];

  List<Widget> _buildLanguages(AppLocalizations l10n) {
    final chosen = {for (final spoken in _cv.languages) spoken.name.fr.trim()};
    void add(CvText name) =>
        _change(() => _cv.languages = [..._cv.languages, CvSpoken(name)]);
    return [
      _info(l10n.cvLanguagesInfo),
      Wrap(
        spacing: 8,
        children: [
          for (final (fr, en) in CvSpoken.common)
            if (!chosen.contains(fr))
              ActionChip(
                label: Text(_cv.language == CvLanguage.fr ? fr : en),
                onPressed: () => add(CvText(fr, en)),
              ),
          ActionChip(
            avatar: const JkIcon(JkIcons.plus, size: 18),
            label: Text(l10n.cvOtherLanguage),
            onPressed: () => add(CvText()),
          ),
        ],
      ),
      const SizedBox(height: 16),
      for (final spoken in _cv.languages)
        Padding(
          key: ObjectKey(spoken),
          padding: const EdgeInsets.only(bottom: 6),
          child: Card.outlined(
            margin: EdgeInsets.zero,
            child: Padding(
              padding: const EdgeInsets.fromLTRB(14, 14, 6, 14),
              child: Row(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Expanded(
                    child: Column(
                      children: [
                        CvTextField(
                          label: l10n.cvLanguageName,
                          text: spoken.name,
                          language: _cv.language,
                          onChanged: () => _change(() {}),
                        ),
                        DropdownButtonFormField<SpokenLevel>(
                          initialValue: spoken.level,
                          isExpanded: true,
                          style: Theme.of(context).textTheme.bodyLarge,
                          decoration: InputDecoration(labelText: l10n.cvLevel),
                          items: [
                            for (final level in SpokenLevel.values)
                              DropdownMenuItem(
                                value: level,
                                child: Text(spokenLevelLabel(l10n, level)),
                              ),
                          ],
                          onChanged: (level) =>
                              _change(() => spoken.level = level!),
                        ),
                      ],
                    ),
                  ),
                  IconButton(
                    tooltip: l10n.cvRemove,
                    onPressed: () => _change(
                      () => _cv.languages = [
                        for (final other in _cv.languages)
                          if (other != spoken) other,
                      ],
                    ),
                    icon: const JkIcon(JkIcons.trash),
                  ),
                ],
              ),
            ),
          ),
        ),
    ];
  }

  List<Widget> _buildExtras(AppLocalizations l10n) => [
    CvTextField(
      label: l10n.cvPersonal,
      hint: l10n.cvPersonalHint,
      helper: l10n.cvOnePerLine,
      text: _cv.personal,
      language: _cv.language,
      lines: 4,
      maxLength: CvLimits.lines,
      onChanged: _save,
    ),
    CvTextField(
      label: l10n.cvInterests,
      helper: l10n.cvOnePerLine,
      text: _cv.interests,
      language: _cv.language,
      lines: 3,
      maxLength: CvLimits.lines,
      onChanged: _save,
    ),
    CvTextField(
      label: l10n.cvReferences,
      hint: l10n.cvReferencesHint,
      helper: '${l10n.cvOnePerLine}. ${l10n.cvReferencesInfo}',
      text: _cv.references,
      language: _cv.language,
      lines: 4,
      maxLength: CvLimits.lines,
      onChanged: _save,
    ),
  ];
}

/// Une expérience ou une formation. Se ferme avec `false` pour la supprimer.
class CvEntryPage extends StatefulWidget {
  const CvEntryPage({
    super.key,
    required this.entry,
    required this.language,
    required this.education,
    required this.onChanged,
  });

  final CvEntry entry;
  final CvLanguage language;
  final bool education;
  final VoidCallback onChanged;

  @override
  State<CvEntryPage> createState() => _CvEntryPageState();
}

class _CvEntryPageState extends State<CvEntryPage> {
  CvEntry get _entry => widget.entry;

  void _change(VoidCallback change) {
    setState(change);
    widget.onChanged();
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final education = widget.education;
    return Scaffold(
      appBar: AppBar(
        title: Text(education ? l10n.cvEducation : l10n.cvExperience),
        actions: [
          IconButton(
            tooltip: l10n.cvRemove,
            onPressed: () => Navigator.of(context).pop(false),
            icon: const JkIcon(JkIcons.trash),
          ),
        ],
      ),
      body: SafeArea(
        child: ListView(
          padding: const EdgeInsets.fromLTRB(20, 8, 20, 24),
          children: [
            CvTextField(
              label: education ? l10n.cvDiploma : l10n.cvJob,
              text: _entry.title,
              language: widget.language,
              onChanged: widget.onChanged,
            ),
            CvField(
              label: education ? l10n.cvSchool : l10n.cvEmployer,
              initial: _entry.organization,
              onChanged: (text) => _change(() => _entry.organization = text),
            ),
            CvField(
              label: l10n.cvPlace,
              initial: _entry.place,
              capitalization: TextCapitalization.words,
              onChanged: (text) => _change(() => _entry.place = text),
            ),
            _DateField(
              label: l10n.cvStart,
              date: _entry.start,
              onChanged: (date) => _change(() => _entry.start = date),
            ),
            CheckboxListTile(
              contentPadding: EdgeInsets.zero,
              controlAffinity: ListTileControlAffinity.leading,
              title: Text(education ? l10n.cvStudyOngoing : l10n.cvJobOngoing),
              value: _entry.ongoing,
              onChanged: (ongoing) =>
                  _change(() => _entry.ongoing = ongoing ?? false),
            ),
            const SizedBox(height: 8),
            if (!_entry.ongoing)
              _DateField(
                label: l10n.cvEnd,
                date: _entry.end,
                error: _entry.endsBeforeStart ? l10n.cvEndBeforeStart : null,
                onChanged: (date) => _change(() => _entry.end = date),
              ),
            CvTextField(
              label: education ? l10n.cvStudyDetails : l10n.cvTasks,
              hint: education ? null : l10n.cvTasksHint,
              helper: l10n.cvOnePerLine,
              text: _entry.details,
              language: widget.language,
              lines: education ? 3 : 7,
              maxLength: CvLimits.details,
              onChanged: widget.onChanged,
            ),
            const SizedBox(height: 4),
            FilledButton(
              onPressed: () => Navigator.of(context).pop(true),
              child: Text(l10n.validate),
            ),
          ],
        ),
      ),
    );
  }
}

/// Mois facultatif et année.
class _DateField extends StatelessWidget {
  const _DateField({
    required this.label,
    required this.date,
    required this.onChanged,
    this.error,
  });

  final String label;
  final CvDate? date;
  final String? error;
  final ValueChanged<CvDate?> onChanged;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final date = this.date;
    final thisYear = DateTime.now().year;
    // Une année enregistrée reste proposée, même hors des bornes.
    final years = {
      for (var year = thisYear + 6; year >= thisYear - 65; year--) year,
      ?date?.year,
    };
    return Padding(
      padding: const EdgeInsets.only(bottom: 16),
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        spacing: 10,
        children: [
          Expanded(
            child: DropdownButtonFormField<int?>(
              key: ValueKey((label, 'year')),
              initialValue: date?.year,
              isExpanded: true,
              style: Theme.of(context).textTheme.bodyLarge,
              decoration: InputDecoration(
                labelText: '$label : ${l10n.cvYear.toLowerCase()}',
                errorText: error,
                errorMaxLines: 3,
              ),
              items: [
                DropdownMenuItem(child: Text(l10n.cvNoYear)),
                for (final year in years)
                  DropdownMenuItem(value: year, child: Text('$year')),
              ],
              onChanged: (year) =>
                  onChanged(year == null ? null : CvDate(year, date?.month)),
            ),
          ),
          Expanded(
            child: DropdownButtonFormField<int?>(
              // Sans année, un mois ne veut rien dire.
              key: ValueKey((label, 'month', date == null)),
              initialValue: date?.month,
              isExpanded: true,
              style: Theme.of(context).textTheme.bodyLarge,
              decoration: InputDecoration(labelText: l10n.cvMonth),
              items: [
                DropdownMenuItem(child: Text(l10n.cvNoMonth)),
                for (var month = 1; month <= 12; month++)
                  DropdownMenuItem(
                    value: month,
                    child: Text(cvMonthName(l10n, month)),
                  ),
              ],
              onChanged: date == null
                  ? null
                  : (month) => onChanged(CvDate(date.year, month)),
            ),
          ),
        ],
      ),
    );
  }
}

/// Texte écrit une fois par langue. L'autre version s'affiche dessous, pour la traduire sans quitter la page.
class CvTextField extends StatelessWidget {
  const CvTextField({
    super.key,
    required this.label,
    required this.text,
    required this.language,
    required this.onChanged,
    this.hint,
    this.helper,
    this.lines = 1,
    this.maxLength = CvLimits.line,
  });

  final String label;
  final String? hint;
  final String? helper;
  final CvText text;
  final CvLanguage language;
  final int lines;
  final int maxLength;
  final VoidCallback onChanged;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final other = text[language.other].trim();
    return CvField(
      label: label,
      hint: hint,
      helper: [
        ?helper,
        if (language == CvLanguage.en && other.isNotEmpty)
          l10n.cvFrenchText(other)
        else if (text.lacks(language))
          l10n.cvOtherText(other),
      ].join('\n'),
      initial: text[language],
      lines: lines,
      maxLength: maxLength,
      onChanged: (value) {
        text[language] = value;
        onChanged();
      },
    );
  }
}

class CvField extends StatelessWidget {
  const CvField({
    super.key,
    required this.label,
    required this.initial,
    required this.onChanged,
    this.hint,
    this.helper,
    this.error,
    this.lines = 1,
    this.maxLength = CvLimits.line,
    this.keyboard,
    this.capitalization = TextCapitalization.sentences,
  });

  final String label;
  final String initial;
  final ValueChanged<String> onChanged;
  final String? hint;
  final String? helper;
  final String? error;
  final int lines;
  final int maxLength;
  final TextInputType? keyboard;
  final TextCapitalization capitalization;

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.only(bottom: 16),
    child: TextFormField(
      initialValue: initial,
      onChanged: onChanged,
      keyboardType: keyboard ?? (lines > 1 ? TextInputType.multiline : null),
      textCapitalization: keyboard == null
          ? capitalization
          : TextCapitalization.none,
      autocorrect: keyboard == null,
      minLines: lines > 1 ? lines : null,
      maxLines: lines > 1 ? lines * 2 : 1,
      maxLength: lines > 1 ? maxLength : null,
      inputFormatters: lines > 1
          ? null
          : [LengthLimitingTextInputFormatter(maxLength)],
      decoration: InputDecoration(
        labelText: label,
        hintText: hint,
        hintMaxLines: 6,
        helperText: helper == null || helper!.isEmpty ? null : helper,
        helperMaxLines: 12,
        errorText: error,
        errorMaxLines: 3,
        alignLabelWithHint: true,
      ),
    ),
  );
}
