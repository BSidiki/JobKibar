import 'package:collection/collection.dart';
import 'package:material_ui/material_ui.dart';

import '../data/account_controller.dart';
import '../data/api_client.dart';
import '../data/candidacy.dart';
import '../l10n/app_localizations.dart';
import 'brand/icons.dart';
import 'candidacy_page.dart' show CandidacyPremiumView;
import 'formats.dart';
import 'message_view.dart';
import 'tab_parts.dart';
import 'theme.dart';

/// « Mes candidatures » : celles en cours, puis celles qui ont reçu une réponse.
class CandidaciesPage extends StatefulWidget {
  const CandidaciesPage({
    super.key,
    required this.account,
    required this.onPremium,
    required this.onOpen,
  });

  final AccountController account;
  final Future<void> Function() onPremium;

  /// Ouvre une candidature ; renvoie vrai si elle a changé.
  final Future<bool> Function(Candidacy candidacy) onOpen;

  @override
  State<CandidaciesPage> createState() => _CandidaciesPageState();
}

class _CandidaciesPageState extends State<CandidaciesPage> {
  Candidacies? _candidacies;
  ApiFailure? _failure;
  bool _closed = false;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    setState(() => _failure = null);
    try {
      final loaded = await widget.account.candidacies();
      if (mounted) setState(() => _candidacies = loaded);
    } on ApiException catch (error) {
      if (!mounted) return;
      // Une liste déjà affichée reste lisible hors ligne.
      if (_candidacies != null && widget.account.signedIn) {
        ScaffoldMessenger.of(context)
          ..hideCurrentSnackBar()
          ..showSnackBar(
            SnackBar(
              content: Text(
                failureText(AppLocalizations.of(context), error.failure),
              ),
            ),
          );
      } else {
        setState(() {
          _candidacies = null;
          _failure = error.failure;
        });
      }
    }
  }

  Future<void> _open(Candidacy candidacy) async {
    if (await widget.onOpen(candidacy) && mounted) await _load();
  }

  Future<void> _openPremium() async {
    await widget.onPremium();
    if (mounted) await _load();
  }

  /// Les prochaines échéances d'abord, puis le reste dans l'ordre du serveur : le tri de `collection` est stable.
  static int _byNextDate(Candidacy a, Candidacy b) {
    DateTime? upcoming(Candidacy candidacy) => switch (candidacy.nextDate) {
      final day? when daysLeft(day, DateTime.now()) >= 0 => day,
      _ => null,
    };
    return switch ((upcoming(a), upcoming(b))) {
      (final first?, final second?) => first.compareTo(second),
      (_?, null) => -1,
      (null, _?) => 1,
      (null, null) => 0,
    };
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return Scaffold(
      appBar: AppBar(title: Text(l10n.candidacies)),
      body: SafeArea(
        child: switch ((_candidacies, _failure)) {
          (_, final failure?) => FailureView(failure: failure, onRetry: _load),
          (null, _) => const Center(child: CircularProgressIndicator()),
          (final loaded?, _) => _buildContent(l10n, loaded),
        },
      ),
    );
  }

  Widget _buildContent(AppLocalizations l10n, Candidacies loaded) {
    if (loaded.all.isEmpty) {
      return loaded.editable
          ? MessageView(
              icon: JkIcons.clipboardCheck,
              title: l10n.candidaciesNone,
              text: l10n.candidaciesNoneHint,
            )
          : CandidacyPremiumView(onPremium: _openPremium);
    }
    final closed = [
      for (final candidacy in loaded.all)
        if (candidacy.status.closed) candidacy,
    ];
    final shown = _closed
        ? closed
        : [
            for (final candidacy in loaded.all)
              if (!candidacy.status.closed) candidacy,
          ].sorted(_byNextDate);
    return RefreshIndicator(
      onRefresh: _load,
      child: ListView(
        padding: const EdgeInsets.only(bottom: 24),
        children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(18, 8, 18, 16),
            child: Row(
              children: [
                Expanded(
                  child: TabPill(
                    label: l10n.candidaciesOpen(
                      loaded.all.length - closed.length,
                    ),
                    selected: !_closed,
                    onTap: () => setState(() => _closed = false),
                  ),
                ),
                const SizedBox(width: 11),
                Expanded(
                  child: TabPill(
                    label: l10n.candidaciesClosed(closed.length),
                    selected: _closed,
                    onTap: () => setState(() => _closed = true),
                  ),
                ),
              ],
            ),
          ),
          if (!loaded.editable)
            Padding(
              padding: const EdgeInsets.fromLTRB(20, 0, 20, 14),
              child: Text(l10n.candidacyReadOnly),
            ),
          if (shown.isEmpty)
            Padding(
              padding: const EdgeInsets.all(32),
              child: Text(
                l10n.candidaciesNoneHere,
                textAlign: TextAlign.center,
              ),
            ),
          for (final candidacy in shown)
            _CandidacyCard(candidacy: candidacy, onTap: () => _open(candidacy)),
        ],
      ),
    );
  }
}

class _CandidacyCard extends StatelessWidget {
  const _CandidacyCard({required this.candidacy, required this.onTap});

  final Candidacy candidacy;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final theme = Theme.of(context);
    final status = candidacy.status;
    final (date, urgent) = switch (status) {
      CandidacyStatus.toSend => (
        candidacyDeadline(l10n, candidacy),
        isUrgent(candidacy.deadline),
      ),
      CandidacyStatus.interview => (
        switch (candidacy.interviewOn) {
          final day? => formatDateTime(l10n, day, candidacy.interviewTime),
          null => null,
        },
        isUrgent(candidacy.interviewOn),
      ),
      _ => (
        switch (candidacy.dateOf(status)) {
          final day? => formatDate(l10n, day),
          null => null,
        },
        false,
      ),
    };
    return ListCard(
      child: InkWell(
        onTap: onTap,
        child: Padding(
          padding: const EdgeInsets.fromLTRB(16, 15, 12, 15),
          child: Row(
            children: [
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(candidacy.title, style: theme.textTheme.titleMedium),
                    const SizedBox(height: 2),
                    Text(
                      candidacy.organizationName,
                      style: theme.textTheme.bodyMedium?.copyWith(
                        color: context.jk.text,
                      ),
                    ),
                    const SizedBox(height: 10),
                    Wrap(
                      spacing: 12,
                      runSpacing: 6,
                      crossAxisAlignment: WrapCrossAlignment.center,
                      children: [
                        _StatusChip(status),
                        if (date != null)
                          Text(
                            date,
                            style: theme.textTheme.bodyMedium?.copyWith(
                              color: urgent ? context.jk.red : null,
                            ),
                          ),
                      ],
                    ),
                  ],
                ),
              ),
              const SizedBox(width: 8),
              const JkIcon(JkIcons.chevronRight, size: 22),
            ],
          ),
        ),
      ),
    );
  }
}

class _StatusChip extends StatelessWidget {
  const _StatusChip(this.status);

  final CandidacyStatus status;

  @override
  Widget build(BuildContext context) {
    final (background, foreground) = switch (status) {
      CandidacyStatus.toSend => (context.jk.chip, context.jk.ink),
      CandidacyStatus.sent => (JobKibarColors.contest, JobKibarColors.white),
      CandidacyStatus.interview => (JobKibarColors.gold, JobKibarColors.ink),
      CandidacyStatus.accepted => (
        JobKibarColors.verified,
        JobKibarColors.white,
      ),
      CandidacyStatus.refused => (JobKibarColors.red, JobKibarColors.white),
    };
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 11, vertical: 5),
      decoration: BoxDecoration(
        color: background,
        borderRadius: BorderRadius.circular(9),
      ),
      child: Text(
        candidacyStatusLabel(AppLocalizations.of(context), status),
        style: TextStyle(
          fontFamily: 'Poppins',
          fontWeight: FontWeight.w600,
          fontSize: 13,
          color: foreground,
        ),
      ),
    );
  }
}
