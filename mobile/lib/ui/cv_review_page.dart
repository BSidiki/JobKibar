import 'package:material_ui/material_ui.dart';

import '../data/account_controller.dart';
import '../data/cv.dart';
import '../data/cv_review.dart';
import '../data/letter.dart';
import '../data/personal_files.dart';
import '../l10n/app_localizations.dart';
import 'brand/icons.dart';
import 'message_view.dart';
import 'resume_page.dart';
import 'theme.dart';
import 'writing_help.dart';

/// Amélioration du CV : la personne accepte ou écarte chaque proposition. Rien ne change dans le CV sans elle.
class CvReviewPage extends StatefulWidget {
  const CvReviewPage({
    super.key,
    required this.cv,
    required this.files,
    required this.account,
    required this.onPremium,
  });

  final Cv cv;
  final PersonalFiles files;
  final AccountController account;
  final Future<void> Function() onPremium;

  @override
  State<CvReviewPage> createState() => _CvReviewPageState();
}

class _CvReviewPageState extends State<CvReviewPage>
    with WritingHelpState<CvReviewPage> {
  CvReview? _review;

  Cv get _cv => widget.cv;

  @override
  AccountController get account => widget.account;

  @override
  Future<void> Function() get onPremium => widget.onPremium;

  @override
  Future<void> loadKept() async {
    final review = await widget.files.cvReview();
    if (mounted) setState(() => _review = review);
  }

  /// Propositions dont le texte est encore dans le CV.
  List<CvSuggestion> _pending(CvReview review) => [
    for (final suggestion in review.suggestions)
      if (review.target(_cv, suggestion) != null) suggestion,
  ];

  Future<void> _ask() async {
    final l10n = AppLocalizations.of(context);
    final review = _review;
    if (review != null &&
        _pending(review).isNotEmpty &&
        !await confirm(
          context,
          l10n.cvReviewReplaceTitle,
          l10n.cvReviewReplaceInfo,
          l10n.cvReviewAgain,
        )) {
      return;
    }
    if (!mounted) return;
    final order = CvReviewOrder(_cv);
    final received = await write(
      () => account.improveCv(order, _cv.name),
      keep: (review) async {
        // Le CV a pu être supprimé entre-temps.
        if (widget.files.cv == _cv) await widget.files.saveCvReview(review);
      },
      left: (help) => help.cvLeft,
      refused: l10n.cvReviewRefused,
    );
    if (received != null && mounted) setState(() => _review = received);
  }

  void _decide(CvReview review, CvSuggestion suggestion, {required bool use}) {
    final l10n = AppLocalizations.of(context);
    final text = review.target(_cv, suggestion)?.text;
    if (text == null) return;
    final index = review.suggestions.indexOf(suggestion);
    void change(VoidCallback action) {
      if (mounted) {
        setState(action);
      } else {
        action();
      }
    }

    Future<void> save() async {
      if (use) await widget.files.saveCv();
      await widget.files.saveCvReview(review);
    }

    change(() {
      if (use) text[review.language] = suggestion.after;
      review.suggestions.removeAt(index);
    });
    tryWithFile(context, save);
    ScaffoldMessenger.of(context)
      ..hideCurrentSnackBar()
      ..showSnackBar(
        SnackBar(
          persist: false,
          content: Text(use ? l10n.cvReviewUsed : l10n.cvReviewIgnored),
          action: SnackBarAction(
            label: l10n.cvReviewUndo,
            onPressed: () {
              // Une correction faite depuis à la main reste.
              final untouched =
                  text[review.language] ==
                  (use ? suggestion.after : suggestion.before);
              if (!untouched || widget.files.cv != _cv) return;
              change(() {
                text[review.language] = suggestion.before;
                review.suggestions.insert(
                  index.clamp(0, review.suggestions.length),
                  suggestion,
                );
              });
              save().ignore();
            },
          ),
        ),
      );
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final help = this.help;
    return Scaffold(
      appBar: AppBar(title: Text(l10n.cvReviewTitle)),
      body: SafeArea(
        child: writing
            ? WritingWait(l10n.cvReviewWriting)
            : ListenableBuilder(
                listenable: account,
                builder: (context, _) => switch ((help, loadFailure)) {
                  (_, final failure?) when _review == null => FailureView(
                    failure: failure,
                    onRetry: load,
                  ),
                  (null, null) => const Center(
                    child: CircularProgressIndicator(),
                  ),
                  _ => _buildContent(l10n, help),
                },
              ),
      ),
    );
  }

  Widget _buildContent(AppLocalizations l10n, WritingHelp? help) {
    final theme = Theme.of(context);
    return ListView(
      // Repart du haut après l'accord et à l'arrivée des propositions.
      key: ValueKey((help?.consent, _review)),
      padding: const EdgeInsets.fromLTRB(20, 8, 20, 28),
      children: [
        if (_review case final review?) ..._buildReview(l10n, review),
        if (help == null)
          InlineFailure(failure: loadFailure!, onRetry: load)
        else if (!account.subscriber)
          WritingLocked(
            title: l10n.cvReviewPremium,
            text: l10n.cvReviewPremiumHint,
            onPremium: openPremium,
          )
        else if (!help.open)
          Text(l10n.letterClosed, style: theme.textTheme.bodyLarge)
        else if (!help.consent)
          WritingConsent(
            recipient: help.recipient(l10n.localeName),
            onAccept: busy ? null : () => setConsent(true),
          )
        else if (!cvSuitsLetter(_cv))
          Text(l10n.cvReviewCvNeeded, style: theme.textTheme.bodyLarge)
        else
          ..._buildForm(l10n, help),
        if (help != null && help.consent) ...[
          const SizedBox(height: 18),
          TextButton(
            onPressed: busy ? null : () => setConsent(false),
            child: Text(l10n.letterWithdraw, textAlign: TextAlign.center),
          ),
        ],
      ],
    );
  }

  List<Widget> _buildForm(AppLocalizations l10n, WritingHelp help) {
    final theme = Theme.of(context);
    return [
      if (_review == null) ...[
        Text(l10n.cvReviewInfo, style: theme.textTheme.bodyLarge),
        const SizedBox(height: 8),
      ],
      Text(
        _cv.language == CvLanguage.fr
            ? l10n.cvReviewFrench
            : l10n.cvReviewEnglish,
        style: theme.textTheme.bodyMedium,
      ),
      ExpansionTile(
        tilePadding: EdgeInsets.zero,
        childrenPadding: const EdgeInsets.only(bottom: 12),
        shape: const Border(),
        trailing: JkIcon(JkIcons.chevronDown, color: context.jk.muted),
        title: Text(l10n.letterSeeSent, style: theme.textTheme.bodyLarge),
        children: [
          _Box(
            Text(
              withoutIdentity(CvReviewOrder(_cv).preview, _cv.name),
              style: theme.textTheme.bodySmall,
            ),
          ),
        ],
      ),
      const SizedBox(height: 10),
      if (problem case final text?) ...[
        Semantics(
          liveRegion: true,
          child: Text(
            text,
            style: theme.textTheme.bodyLarge?.copyWith(color: context.jk.red),
          ),
        ),
        const SizedBox(height: 12),
      ],
      FilledButton(
        onPressed: busy || help.cvLeft <= 0 ? null : _ask,
        child: Text(
          _review == null ? l10n.cvReviewAsk : l10n.cvReviewAgain,
          textAlign: TextAlign.center,
        ),
      ),
      const SizedBox(height: 10),
      Text(
        l10n.cvReviewLeft(help.cvLeft < 0 ? 0 : help.cvLeft),
        style: theme.textTheme.bodyMedium,
        textAlign: TextAlign.center,
      ),
    ];
  }

  List<Widget> _buildReview(AppLocalizations l10n, CvReview review) {
    final theme = Theme.of(context);
    final pending = _pending(review);
    return [
      Semantics(
        header: true,
        child: Text(
          l10n.cvReviewCount(pending.length),
          style: theme.textTheme.titleLarge,
        ),
      ),
      const SizedBox(height: 6),
      if (pending.isNotEmpty) ...[
        Text(l10n.cvReviewCheck, style: theme.textTheme.bodyMedium),
        const SizedBox(height: 14),
      ],
      for (final suggestion in pending)
        _SuggestionCard(
          key: ObjectKey(suggestion),
          suggestion: suggestion,
          entry: review
              .target(_cv, suggestion)
              ?.entry
              ?.title
              .of(review.language),
          onUse: () => _decide(review, suggestion, use: true),
          onIgnore: () => _decide(review, suggestion, use: false),
        ),
      if (!review.complete) ...[
        Text(l10n.cvReviewPartial, style: theme.textTheme.bodyMedium),
        const SizedBox(height: 14),
      ],
      if (review.advice.isNotEmpty) ...[
        const SizedBox(height: 6),
        Semantics(
          header: true,
          child: Text(l10n.cvReviewAdvice, style: theme.textTheme.titleMedium),
        ),
        const SizedBox(height: 8),
        for (final advice in review.advice)
          Padding(
            padding: const EdgeInsets.only(bottom: 8),
            child: Text('• $advice', style: theme.textTheme.bodyLarge),
          ),
      ],
      const Divider(height: 36),
    ];
  }
}

class _SuggestionCard extends StatelessWidget {
  const _SuggestionCard({
    super.key,
    required this.suggestion,
    required this.entry,
    required this.onUse,
    required this.onIgnore,
  });

  final CvSuggestion suggestion;

  /// Poste ou diplôme concerné.
  final String? entry;
  final VoidCallback onUse;
  final VoidCallback onIgnore;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final theme = Theme.of(context);
    final before = suggestion.before.trim();
    final title = switch (suggestion.place) {
      CvPlace.headline => l10n.cvHeadline,
      CvPlace.summary => l10n.cvSummary,
      CvPlace.skills => l10n.cvSkills,
      CvPlace.experienceTitle ||
      CvPlace.experienceDetails => l10n.cvExperiences,
      CvPlace.educationTitle || CvPlace.educationDetails => l10n.cvEducations,
    };
    return Card.outlined(
      margin: const EdgeInsets.only(bottom: 14),
      child: Padding(
        padding: const EdgeInsets.all(14),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Text(
              [title, ?entry].where((part) => part.isNotEmpty).join(' : '),
              style: theme.textTheme.titleMedium,
            ),
            const SizedBox(height: 10),
            if (before.isNotEmpty) ...[
              Text(l10n.cvReviewBefore, style: theme.textTheme.bodySmall),
              const SizedBox(height: 2),
              Text(
                before,
                style: theme.textTheme.bodyMedium?.copyWith(
                  color: context.jk.muted,
                ),
              ),
              const SizedBox(height: 10),
            ],
            Text(l10n.cvReviewAfter, style: theme.textTheme.bodySmall),
            const SizedBox(height: 4),
            _Box(Text(suggestion.after, style: theme.textTheme.bodyLarge)),
            if (suggestion.reason.isNotEmpty) ...[
              const SizedBox(height: 10),
              Text(suggestion.reason, style: theme.textTheme.bodyMedium),
            ],
            const SizedBox(height: 12),
            FilledButton(onPressed: onUse, child: Text(l10n.cvReviewUse)),
            const SizedBox(height: 4),
            TextButton(onPressed: onIgnore, child: Text(l10n.cvReviewIgnore)),
          ],
        ),
      ),
    );
  }
}

class _Box extends StatelessWidget {
  const _Box(this.child);

  final Widget child;

  @override
  Widget build(BuildContext context) => Container(
    width: double.infinity,
    padding: const EdgeInsets.all(14),
    decoration: BoxDecoration(
      color: context.jk.chip,
      borderRadius: BorderRadius.circular(12),
    ),
    child: child,
  );
}
