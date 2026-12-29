import 'package:material_ui/material_ui.dart';

import '../data/account_controller.dart';
import '../data/api_client.dart';
import '../data/models.dart';
import '../data/notifications.dart';
import '../l10n/app_localizations.dart';
import 'brand/icons.dart';
import 'message_view.dart';
import 'theme.dart';

/// Préférences de notification. Rien ne change avant « Enregistrer ».
class PreferencesPage extends StatefulWidget {
  const PreferencesPage({
    super.key,
    required this.account,
    required this.onPremium,
  });

  final AccountController account;

  /// Présente Premium, dont dépend la fréquence immédiate.
  final Future<void> Function() onPremium;

  @override
  State<PreferencesPage> createState() => _PreferencesPageState();
}

class _PreferencesPageState extends State<PreferencesPage> {
  NotificationSettings? _settings;
  bool _subscriber = false;
  bool _saving = false;
  ApiFailure? _failure;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    setState(() => _failure = null);
    try {
      final (settings, premium) = await (
        widget.account.notificationSettings(),
        widget.account.premium(),
      ).wait;
      if (!mounted) return;
      setState(() {
        _settings = settings;
        _subscriber = premium.until != null;
      });
    } on ParallelWaitError catch (error) {
      if (mounted) setState(() => _failure = failureOf(error));
    }
  }

  /// Sans abonnement, « Immédiate » vaut « Quotidienne » pour le serveur, et s'affiche ainsi. La valeur d'origine est
  /// gardée tant que la personne ne choisit pas, pour servir dès qu'elle s'abonne.
  AlertFrequency _shownFrequency(NotificationSettings settings) =>
      settings.frequency == AlertFrequency.immediate && !_subscriber
      ? AlertFrequency.daily
      : settings.frequency;

  void _change({
    bool? general,
    Set<NoticeType>? mutedTypes,
    AlertFrequency? frequency,
  }) => setState(() {
    final settings = _settings!;
    _settings = NotificationSettings(
      deadlineReminders: general ?? settings.deadlineReminders,
      noticeUpdates: general ?? settings.noticeUpdates,
      mutedTypes: mutedTypes ?? settings.mutedTypes,
      frequency: frequency ?? settings.frequency,
    );
  });

  Future<void> _chooseFrequency(AlertFrequency? frequency) async {
    if (frequency == null) return;
    if (frequency != AlertFrequency.immediate || _subscriber) {
      _change(frequency: frequency);
      return;
    }
    await widget.onPremium();
  }

  Future<void> _save() async {
    final l10n = AppLocalizations.of(context);
    final messenger = ScaffoldMessenger.of(context)..hideCurrentSnackBar();
    setState(() => _saving = true);
    try {
      await widget.account.saveNotificationSettings(_settings!);
      messenger.showSnackBar(SnackBar(content: Text(l10n.preferencesSaved)));
      if (mounted) Navigator.of(context).pop();
    } on ApiException catch (error) {
      if (!mounted) return;
      setState(() => _saving = false);
      messenger.showSnackBar(
        SnackBar(content: Text(failureText(l10n, error.failure))),
      );
    }
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final settings = _settings;
    return Scaffold(
      appBar: AppBar(
        title: FittedBox(fit: BoxFit.scaleDown, child: Text(l10n.preferences)),
        bottom: const PreferredSize(
          preferredSize: Size.fromHeight(1),
          child: Divider(),
        ),
      ),
      body: _failure != null
          ? FailureView(failure: _failure!, onRetry: _load)
          : settings == null
          ? const Center(child: CircularProgressIndicator())
          : _buildSettings(l10n, settings),
      bottomNavigationBar: settings == null
          ? null
          : SafeArea(
              child: Padding(
                padding: const EdgeInsets.fromLTRB(20, 8, 20, 14),
                child: FilledButton(
                  onPressed: _saving ? null : _save,
                  style: FilledButton.styleFrom(
                    minimumSize: const Size.fromHeight(56),
                    shape: const RoundedRectangleBorder(
                      borderRadius: BorderRadius.all(Radius.circular(16)),
                    ),
                  ),
                  child: Text(l10n.preferencesSave),
                ),
              ),
            ),
    );
  }

  Widget _buildSettings(AppLocalizations l10n, NotificationSettings settings) {
    final theme = Theme.of(context);
    return ListView(
      children: [
        _Line(
          icon: JkIcons.bell,
          title: l10n.preferencesGeneral,
          subtitle: l10n.preferencesGeneralInfo,
          value: settings.deadlineReminders || settings.noticeUpdates,
          onChanged: (on) => _change(general: on),
        ),
        for (final (icon, title, types) in [
          (
            JkIcons.briefcase,
            l10n.preferencesJobs,
            NoticeType.jobs.union(NoticeType.others),
          ),
          (JkIcons.clipboard, l10n.tileInternships, {NoticeType.stage}),
          (JkIcons.trophy, l10n.tileContests, {NoticeType.concours}),
          (
            JkIcons.school,
            l10n.preferencesTrainings,
            {NoticeType.formation, NoticeType.bourse},
          ),
        ])
          _Line(
            icon: icon,
            title: title,
            value: !settings.mutedTypes.containsAll(types),
            onChanged: (on) => _change(
              mutedTypes: on
                  ? settings.mutedTypes.difference(types)
                  : settings.mutedTypes.union(types),
            ),
          ),
        Padding(
          padding: const EdgeInsets.fromLTRB(20, 22, 20, 4),
          child: Semantics(
            header: true,
            child: Text(
              l10n.preferencesFrequency,
              style: theme.textTheme.titleLarge,
            ),
          ),
        ),
        Padding(
          padding: const EdgeInsets.fromLTRB(20, 0, 20, 4),
          child: Text(
            l10n.preferencesFrequencyInfo,
            style: theme.textTheme.bodySmall,
          ),
        ),
        RadioGroup<AlertFrequency>(
          groupValue: _shownFrequency(settings),
          onChanged: _chooseFrequency,
          child: Column(
            children: [
              for (final (frequency, label) in [
                (AlertFrequency.immediate, l10n.frequencyImmediate),
                (AlertFrequency.daily, l10n.frequencyDaily),
                (AlertFrequency.weekly, l10n.frequencyWeekly),
              ])
                RadioListTile(
                  value: frequency,
                  visualDensity: VisualDensity.compact,
                  contentPadding: const EdgeInsets.symmetric(horizontal: 12),
                  title: Text(label, style: theme.textTheme.bodyLarge),
                  subtitle: frequency == AlertFrequency.immediate
                      ? Text(
                          l10n.frequencyImmediateInfo,
                          style: theme.textTheme.bodySmall,
                        )
                      : null,
                  secondary: frequency == AlertFrequency.immediate
                      ? const JkIcon(
                          JkIcons.crown,
                          size: 24,
                          filled: true,
                          color: JobKibarColors.gold,
                        )
                      : null,
                ),
            ],
          ),
        ),
        const SizedBox(height: 8),
      ],
    );
  }
}

class _Line extends StatelessWidget {
  const _Line({
    required this.icon,
    required this.title,
    required this.value,
    required this.onChanged,
    this.subtitle,
  });

  final JkIconData icon;
  final String title;
  final String? subtitle;
  final bool value;
  final ValueChanged<bool> onChanged;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return DecoratedBox(
      decoration: const BoxDecoration(
        border: Border(bottom: BorderSide(color: JobKibarColors.line)),
      ),
      child: SwitchListTile(
        contentPadding: const EdgeInsets.symmetric(horizontal: 20, vertical: 4),
        secondary: JkIcon(icon, size: 26),
        title: Text(title, style: theme.textTheme.bodyLarge),
        subtitle: switch (subtitle) {
          final text? => Text(text, style: theme.textTheme.bodySmall),
          null => null,
        },
        value: value,
        onChanged: onChanged,
      ),
    );
  }
}
