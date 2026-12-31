import 'package:material_ui/material_ui.dart';

import '../data/account_controller.dart';
import '../data/api_client.dart';
import '../data/interview_guide.dart';
import '../data/interview_practice.dart';
import '../data/personal_files.dart';
import '../l10n/app_localizations.dart';
import 'brand/icons.dart';
import 'interview_practice_page.dart';
import 'message_view.dart';
import 'settings_page.dart';
import 'theme.dart';

/// Fiches de préparation aux entretiens. La fiche générale est gratuite, celles des métiers s'ouvrent avec Premium.
class InterviewGuidesPage extends StatefulWidget {
  const InterviewGuidesPage({
    super.key,
    required this.account,
    required this.files,
    required this.onPremium,
    this.target,
  });

  final AccountController account;

  /// Garde les fiches reçues, pour les relire sans réseau.
  final PersonalFiles files;
  final Future<void> Function() onPremium;

  /// Offre d'où l'on vient : la fiche de sa catégorie est proposée d'abord.
  final InterviewTarget? target;

  @override
  State<InterviewGuidesPage> createState() => _InterviewGuidesPageState();
}

class _InterviewGuidesPageState extends State<InterviewGuidesPage> {
  List<InterviewGuide>? _guides;
  ApiFailure? _failure;
  String? _language;

  @override
  void initState() {
    super.initState();
    widget.account.loadWritingOffer();
  }

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    final language = AppLocalizations.of(context).localeName;
    if (language == _language) return;
    _language = language;
    _load(language);
  }

  Future<void> _load(String language) async {
    if (_failure != null) setState(() => _failure = null);
    try {
      final loaded = await widget.account.interviewGuides(language);
      if (mounted) setState(() => _guides = loaded.guides);
      await widget.files.keepGuides(language, loaded.content);
    } on ApiException catch (error) {
      final kept = error.failure == ApiFailure.offline
          ? await widget.files.guides(language)
          : null;
      if (!mounted) return;
      setState(() {
        _guides = kept;
        _failure = kept == null ? error.failure : null;
      });
    }
  }

  Future<void> _practice() => Navigator.of(context).push<void>(
    MaterialPageRoute(
      builder: (_) => InterviewPracticePage(
        account: widget.account,
        files: widget.files,
        onPremium: widget.onPremium,
        target: widget.target,
      ),
    ),
  );

  Future<void> _open(InterviewGuide guide) async {
    if (!guide.locked) {
      await Navigator.of(context).push<void>(
        MaterialPageRoute(builder: (_) => InterviewGuidePage(guide: guide)),
      );
      return;
    }
    await widget.onPremium();
    if (mounted) await _load(_language!);
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return Scaffold(
      appBar: AppBar(title: Text(l10n.interviewGuides)),
      body: SafeArea(
        child: switch ((_guides, _failure)) {
          (_, final failure?) => FailureView(
            failure: failure,
            onRetry: () => _load(_language!),
          ),
          (null, _) => const Center(child: CircularProgressIndicator()),
          (final guides?, _) => _buildList(l10n, guides),
        },
      ),
    );
  }

  Widget _buildList(AppLocalizations l10n, List<InterviewGuide> guides) {
    final theme = Theme.of(context);
    final suggested = guides
        .where((guide) => guide.code == widget.target?.category)
        .firstOrNull;
    final general = [
      for (final guide in guides)
        if (guide.general) guide,
    ];
    return ListView(
      padding: const EdgeInsets.fromLTRB(14, 4, 14, 24),
      children: [
        Padding(
          padding: const EdgeInsets.symmetric(horizontal: 6),
          child: Text(
            l10n.interviewGuidesInfo,
            style: theme.textTheme.bodyLarge,
          ),
        ),
        ListenableBuilder(
          listenable: widget.account,
          builder: (context, _) => widget.account.simulatesInterviews
              ? Padding(
                  padding: const EdgeInsets.fromLTRB(6, 18, 6, 0),
                  child: FilledButton.icon(
                    onPressed: _practice,
                    icon: const JkIcon(
                      JkIcons.clipboardCheck,
                      size: 22,
                      color: JobKibarColors.white,
                    ),
                    label: Text(
                      l10n.practiceTitle,
                      textAlign: TextAlign.center,
                    ),
                  ),
                )
              : const SizedBox.shrink(),
        ),
        for (final (title, shown) in [
          if (suggested != null) (l10n.interviewForNotice, [suggested]),
          (l10n.interviewToStart, general),
          (
            l10n.interviewByJob,
            [
              for (final guide in guides)
                if (!guide.general && guide != suggested) guide,
            ],
          ),
        ]) ...[
          _Heading(title),
          for (final guide in shown)
            SettingLine(
              icon: guide.general ? JkIcons.school : JkIcons.briefcase,
              title: guide.title,
              subtitle: l10n.interviewQuestions(guide.questionCount),
              trailing: guide.locked
                  ? Semantics(
                      label: l10n.premium,
                      child: const JkIcon(
                        JkIcons.crown,
                        filled: true,
                        color: JobKibarColors.gold,
                      ),
                    )
                  : null,
              chevron: true,
              onTap: () => _open(guide),
            ),
        ],
        if (guides.any((guide) => guide.locked))
          Padding(
            padding: const EdgeInsets.fromLTRB(6, 16, 6, 0),
            child: Text(l10n.interviewLocked, style: theme.textTheme.bodySmall),
          ),
      ],
    );
  }
}

/// Une fiche : conseils, puis questions. La réponse reste cachée, pour que la personne cherche d'abord la sienne.
class InterviewGuidePage extends StatelessWidget {
  const InterviewGuidePage({super.key, required this.guide});

  final InterviewGuide guide;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final theme = Theme.of(context);
    return Scaffold(
      appBar: AppBar(title: Text(l10n.interviewGuide)),
      body: SafeArea(
        child: ListView(
          padding: const EdgeInsets.fromLTRB(14, 4, 14, 28),
          children: [
            Padding(
              padding: const EdgeInsets.symmetric(horizontal: 6),
              child: Text(guide.title, style: theme.textTheme.headlineSmall),
            ),
            for (final section in guide.sections) ...[
              _Heading(section.title),
              for (final item in section.items) _Advice(item),
            ],
            _Heading(l10n.interviewQuestionsTitle),
            Padding(
              padding: const EdgeInsets.fromLTRB(6, 0, 6, 12),
              child: Text(
                l10n.interviewQuestionsInfo,
                style: theme.textTheme.bodyMedium,
              ),
            ),
            for (final question in guide.questions) _QuestionCard(question),
          ],
        ),
      ),
    );
  }
}

class _Heading extends StatelessWidget {
  const _Heading(this.text);

  final String text;

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.fromLTRB(6, 24, 6, 8),
    child: Semantics(
      header: true,
      child: Text(text, style: Theme.of(context).textTheme.titleLarge),
    ),
  );
}

class _Advice extends StatelessWidget {
  const _Advice(this.text);

  final String text;

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.fromLTRB(6, 5, 6, 5),
    child: Row(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        JkIcon(
          JkIcons.check,
          filled: true,
          size: 22,
          color: context.jk.verified,
        ),
        const SizedBox(width: 12),
        Expanded(
          child: Text(text, style: Theme.of(context).textTheme.bodyLarge),
        ),
      ],
    ),
  );
}

class _QuestionCard extends StatelessWidget {
  const _QuestionCard(this.question);

  final InterviewQuestion question;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final theme = Theme.of(context);
    return Card.outlined(
      margin: const EdgeInsets.fromLTRB(6, 0, 6, 8),
      clipBehavior: Clip.antiAlias,
      child: ExpansionTile(
        shape: const Border(),
        tilePadding: const EdgeInsets.symmetric(horizontal: 14, vertical: 4),
        childrenPadding: const EdgeInsets.fromLTRB(14, 0, 14, 16),
        expandedCrossAxisAlignment: CrossAxisAlignment.start,
        iconColor: context.jk.primary,
        collapsedIconColor: context.jk.primary,
        title: Text(question.question, style: theme.textTheme.titleMedium),
        children: [
          Text(l10n.interviewHow, style: theme.textTheme.titleSmall),
          const SizedBox(height: 4),
          Text(question.advice, style: theme.textTheme.bodyLarge),
          const SizedBox(height: 14),
          Container(
            width: double.infinity,
            padding: const EdgeInsets.all(14),
            decoration: BoxDecoration(
              color: context.jk.primarySoft,
              borderRadius: BorderRadius.circular(12),
            ),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(l10n.interviewExample, style: theme.textTheme.titleSmall),
                const SizedBox(height: 4),
                Text(question.answer, style: theme.textTheme.bodyLarge),
              ],
            ),
          ),
        ],
      ),
    );
  }
}
