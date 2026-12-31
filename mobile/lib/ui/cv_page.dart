import 'package:material_ui/material_ui.dart';

import '../data/account_controller.dart';
import '../data/cv.dart';
import '../data/personal_files.dart';
import '../data/phone.dart';
import '../l10n/app_localizations.dart';
import 'brand/icons.dart';
import 'cv_preview_page.dart';
import 'cv_review_page.dart';
import 'cv_step_page.dart';
import 'resume_page.dart';
import 'settings_page.dart';
import 'theme.dart';

/// Sommaire du CV : langue, étapes et aperçu. Chaque étape s'ouvre directement ou mène à la suivante.
class CvPage extends StatefulWidget {
  const CvPage({
    super.key,
    required this.files,
    required this.account,
    required this.onPremium,
  });

  final PersonalFiles files;
  final AccountController account;
  final Future<void> Function() onPremium;

  @override
  State<CvPage> createState() => _CvPageState();
}

class _CvPageState extends State<CvPage> {
  late final Cv _cv =
      widget.files.cv ??
      widget.files.startCv(
        name: widget.account.name,
        email: widget.account.email,
        phone: switch (widget.account.phone) {
          final phone? => displayPhone(phone),
          null => null,
        },
      );

  @override
  void initState() {
    super.initState();
    widget.account.loadWritingOffer();
  }

  Future<void> _improve() => Navigator.of(context).push<void>(
    MaterialPageRoute(
      builder: (_) => CvReviewPage(
        cv: _cv,
        files: widget.files,
        account: widget.account,
        onPremium: widget.onPremium,
      ),
    ),
  );

  void _preview() {
    if (_cv.name.trim().isEmpty) {
      ScaffoldMessenger.of(context)
        ..hideCurrentSnackBar()
        ..showSnackBar(
          SnackBar(content: Text(AppLocalizations.of(context).cvNameNeeded)),
        );
      return;
    }
    Navigator.of(context).push<void>(
      MaterialPageRoute(
        builder: (_) => CvPreviewPage(
          cv: _cv,
          files: widget.files,
          account: widget.account,
          onPremium: widget.onPremium,
        ),
      ),
    );
  }

  /// Chaque étape rend la suivante, `null` pour revenir au sommaire.
  Future<void> _open(CvStep first) async {
    CvStep? step = first;
    while (step != null && mounted) {
      final current = step;
      final done = await Navigator.of(context).push<bool>(
        MaterialPageRoute(
          builder: (_) =>
              CvStepPage(cv: _cv, files: widget.files, step: current),
        ),
      );
      if (!(done ?? false)) return;
      step = current.next;
      if (step == null && mounted) _preview();
    }
  }

  Future<void> _remove() async {
    final l10n = AppLocalizations.of(context);
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: Text(l10n.cvRemoveTitle),
        content: Text(l10n.cvRemoveInfo),
        actions: [
          TextButton(
            onPressed: () => Navigator.of(context).pop(false),
            child: Text(l10n.cancel),
          ),
          TextButton(
            onPressed: () => Navigator.of(context).pop(true),
            style: TextButton.styleFrom(foregroundColor: context.jk.red),
            child: Text(l10n.cvRemove),
          ),
        ],
      ),
    );
    if (!(confirmed ?? false) || !mounted) return;
    await tryWithFile(context, widget.files.removeCv);
    if (mounted) Navigator.of(context).pop();
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final theme = Theme.of(context);
    return Scaffold(
      appBar: AppBar(
        title: Text(l10n.resume),
        actions: [
          IconButton(
            tooltip: l10n.cvRemove,
            onPressed: _remove,
            icon: const JkIcon(JkIcons.trash),
          ),
        ],
      ),
      body: SafeArea(
        child: ListenableBuilder(
          listenable: Listenable.merge([widget.files, widget.account]),
          builder: (context, _) => ListView(
            padding: const EdgeInsets.fromLTRB(20, 8, 20, 24),
            children: [
              Text(l10n.cvInfo, style: theme.textTheme.bodyMedium),
              const SizedBox(height: 18),
              CvLanguageChoice(
                cv: _cv,
                onChanged: () => tryWithFile(context, widget.files.saveCv),
              ),
              if (_cv.language == CvLanguage.en) ...[
                const SizedBox(height: 10),
                Text(l10n.cvEnglishInfo, style: theme.textTheme.bodySmall),
              ],
              const SizedBox(height: 12),
              for (final step in CvStep.values)
                SettingLine(
                  icon: step.icon,
                  title: step.title(l10n),
                  subtitle: step.progress(l10n, _cv),
                  trailing: step.isEmpty(_cv)
                      ? null
                      : JkIcon(
                          JkIcons.check,
                          filled: true,
                          color: context.jk.verified,
                        ),
                  chevron: true,
                  onTap: () => _open(step),
                ),
              const SizedBox(height: 22),
              FilledButton(onPressed: _preview, child: Text(l10n.cvSee)),
              if (widget.account.improvesCv) ...[
                const SizedBox(height: 10),
                OutlinedButton.icon(
                  onPressed: _improve,
                  icon: JkIcon(
                    JkIcons.trophy,
                    size: 22,
                    color: context.jk.primary,
                  ),
                  label: Text(l10n.cvReviewTitle, textAlign: TextAlign.center),
                ),
              ],
            ],
          ),
        ),
      ),
    );
  }
}

/// Français ou anglais ; la couronne annonce que l'anglais s'enregistre avec Premium.
class CvLanguageChoice extends StatelessWidget {
  const CvLanguageChoice({
    super.key,
    required this.cv,
    required this.onChanged,
  });

  final Cv cv;
  final VoidCallback onChanged;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return Wrap(
      spacing: 8,
      runSpacing: 8,
      children: [
        for (final language in CvLanguage.values)
          CvChoice(
            label: switch (language) {
              CvLanguage.fr => 'Français',
              CvLanguage.en => 'English',
            },
            premium: language == CvLanguage.en,
            group: l10n.cvLanguage,
            selected: language == cv.language,
            onTap: () {
              if (language == cv.language) return;
              cv.language = language;
              onChanged();
            },
          ),
      ],
    );
  }
}

/// Pastille d'un choix unique, avec une couronne s'il fait partie de Premium.
class CvChoice extends StatelessWidget {
  const CvChoice({
    super.key,
    required this.label,
    required this.group,
    required this.selected,
    required this.onTap,
    this.premium = false,
  });

  final String label;

  /// Ce que l'on choisit, pour un lecteur d'écran.
  final String group;
  final bool premium;
  final bool selected;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return Semantics(
      label: '$group : $label${premium ? ', ${l10n.premium}' : ''}',
      inMutuallyExclusiveGroup: true,
      checked: selected,
      button: true,
      excludeSemantics: true,
      onTap: onTap,
      child: Material(
        color: selected ? JobKibarColors.primary : context.jk.chip,
        borderRadius: BorderRadius.circular(16),
        child: InkWell(
          borderRadius: BorderRadius.circular(16),
          onTap: onTap,
          child: Padding(
            padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 12),
            child: Row(
              mainAxisSize: MainAxisSize.min,
              spacing: 7,
              children: [
                Text(
                  label,
                  style: TextStyle(
                    fontFamily: 'Poppins',
                    fontWeight: FontWeight.w500,
                    fontSize: 14.5,
                    color: selected ? JobKibarColors.white : context.jk.ink,
                  ),
                ),
                if (premium)
                  JkIcon(
                    JkIcons.crown,
                    filled: true,
                    size: 18,
                    color: selected ? JobKibarColors.gold : context.jk.muted,
                  ),
              ],
            ),
          ),
        ),
      ),
    );
  }
}
