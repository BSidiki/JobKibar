import 'dart:async';

import 'package:material_ui/material_ui.dart';

import '../data/account_controller.dart';
import '../data/cv.dart';
import '../data/interview_practice.dart';
import '../data/letter.dart';
import '../data/personal_files.dart';
import '../l10n/app_localizations.dart';
import 'brand/icons.dart';
import 'cv_page.dart';
import 'resume_page.dart';
import 'settings_page.dart';
import 'theme.dart';
import 'writing_help.dart';

/// Entretien simulé : choix du poste, une question à la fois, puis bilan. Tout reste sur le téléphone entre les demandes.
class InterviewPracticePage extends StatefulWidget {
  const InterviewPracticePage({
    super.key,
    required this.account,
    required this.files,
    required this.onPremium,
    this.target,
  });

  final AccountController account;
  final PersonalFiles files;
  final Future<void> Function() onPremium;
  final InterviewTarget? target;

  @override
  State<InterviewPracticePage> createState() => _InterviewPracticePageState();
}

class _InterviewPracticePageState extends State<InterviewPracticePage>
    with WritingHelpState<InterviewPracticePage> {
  late final _job = TextEditingController(text: widget.target?.title);
  final _answer = TextEditingController();
  Timer? _saving;
  CvLanguage? _language;
  InterviewPractice? _practice;

  /// Question affichée ; `null` pour le choix du poste. Après la dernière, le bilan.
  int? _step;

  @override
  AccountController get account => widget.account;

  @override
  Future<void> Function() get onPremium => widget.onPremium;

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    _language ??= AppLocalizations.of(context).localeName == 'en'
        ? CvLanguage.en
        : CvLanguage.fr;
  }

  @override
  void dispose() {
    if (_saving?.isActive ?? false) {
      _saving!.cancel();
      // La page n'est plus là pour signaler un échec.
      widget.files.savePractice(_practice!).ignore();
    }
    _job.dispose();
    _answer.dispose();
    super.dispose();
  }

  @override
  Future<void> loadKept() async {
    final practice = await widget.files.practice();
    // Une réponse en cours de frappe l'emporte sur le fichier.
    if (mounted && _step == null) setState(() => _practice = practice);
  }

  String _cvFor(CvLanguage language) => switch (widget.files.cv) {
    final cv? when cvSuitsLetter(cv) => cvForLetter(cv, language),
    _ => '',
  };

  /// Noms à cacher : celui du CV et celui du compte.
  String get _name => '${widget.files.cv?.name ?? ''} ${account.name ?? ''}';

  void _go(int? step) {
    _flush();
    FocusScope.of(context).unfocus();
    final practice = _practice;
    if (step != null && practice != null && step < practice.questions.length) {
      _answer.text = practice.questions[step].answer;
    }
    setState(() {
      _step = step;
      problem = null;
    });
  }

  void _resume(InterviewPractice practice) {
    final empty = practice.questions.indexWhere(
      (question) => question.answer.trim().isEmpty,
    );
    _go(
      practice.review != null
          ? practice.questions.length
          : empty < 0
          ? practice.questions.length - 1
          : empty,
    );
  }

  void _typed(InterviewPractice practice, int step, String text) {
    // Le premier mot permet de demander le bilan.
    setState(() => practice.questions[step].answer = text);
    _saving?.cancel();
    _saving = Timer(const Duration(milliseconds: 600), () => _save(practice));
  }

  void _flush() {
    if (!(_saving?.isActive ?? false)) return;
    _saving!.cancel();
    _save(_practice!);
  }

  void _save(InterviewPractice practice) =>
      tryWithFile(context, () => widget.files.savePractice(practice));

  Future<void> _start() async {
    final l10n = AppLocalizations.of(context);
    final target = widget.target;
    final job = _job.text.trim();
    if (_practice case final practice?
        when practice.answered &&
            practice.review == null &&
            !await confirm(
              context,
              l10n.practiceReplaceTitle,
              l10n.practiceReplaceInfo,
              l10n.practiceStart,
            )) {
      return;
    }
    if (!mounted) return;
    FocusScope.of(context).unfocus();
    final practice = await write(
      () => account.startInterview(
        InterviewOrder(
          // Un autre poste que celui de l'offre : elle ne sert plus.
          noticeId: job == target?.title.trim() ? target?.noticeId : null,
          jobTitle: job,
          language: _language!,
          cv: _cvFor(_language!),
        ),
      ),
      keep: widget.files.savePractice,
      left: (help) => help.interviewsLeft,
      refused: l10n.practiceRefused,
    );
    if (practice == null || !mounted) return;
    _practice = practice;
    _go(0);
  }

  Future<void> _askReview(InterviewPractice practice) async {
    _flush();
    final review = await write(
      () => account.reviewInterview(
        practice,
        cv: _cvFor(practice.language),
        name: _name,
      ),
      keep: (review) {
        practice.review = review;
        return widget.files.savePractice(practice);
      },
      left: (help) => help.interviewReviewsLeft,
      refused: AppLocalizations.of(context).practiceRefused,
    );
    if (review != null && mounted) _go(practice.questions.length);
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final (practice, step) = (_practice, _step);
    return PopScope(
      canPop: step == null && !writing,
      onPopInvokedWithResult: (didPop, _) {
        if (!didPop && !writing) _go(null);
      },
      child: Scaffold(
        appBar: AppBar(title: Text(l10n.practiceTitle)),
        body: SafeArea(
          child: writing
              ? WritingWait(
                  step == null ? l10n.practiceStarting : l10n.practiceReviewing,
                )
              : ListenableBuilder(
                  listenable: account,
                  builder: (context, _) => ListView(
                    // Chaque étape commence en haut.
                    key: ValueKey((step, help?.consent)),
                    padding: const EdgeInsets.fromLTRB(20, 8, 20, 28),
                    children: practice == null || step == null
                        ? _buildStart(l10n)
                        : step < practice.questions.length
                        ? _buildQuestion(l10n, practice, step)
                        : _buildReview(l10n, practice, practice.review!),
                  ),
                ),
        ),
      ),
    );
  }

  List<Widget> _buildStart(AppLocalizations l10n) {
    final theme = Theme.of(context);
    final help = this.help;
    final cv = _cvFor(_language!);
    return [
      if (_practice case final practice?) ...[
        SettingLine(
          icon: JkIcons.clipboardCheck,
          title: practice.review == null
              ? l10n.practiceResume
              : l10n.practiceSeeReview,
          subtitle: practice.jobTitle,
          chevron: true,
          onTap: () => _resume(practice),
        ),
        const SizedBox(height: 20),
      ],
      if (gate(l10n.practicePremium, l10n.practicePremiumHint) case final gate?)
        gate
      else ...[
        Text(l10n.practiceInfo, style: theme.textTheme.bodyLarge),
        const SizedBox(height: 18),
        TextField(
          controller: _job,
          maxLength: PracticeLimits.jobTitle,
          maxLines: null,
          textInputAction: TextInputAction.done,
          textCapitalization: TextCapitalization.sentences,
          onChanged: (_) => setState(() {}),
          decoration: InputDecoration(
            labelText: l10n.practiceJob,
            counterText: '',
          ),
        ),
        const SizedBox(height: 18),
        Text(l10n.practiceLanguage, style: theme.textTheme.titleMedium),
        const SizedBox(height: 10),
        Wrap(
          spacing: 8,
          runSpacing: 8,
          children: [
            for (final (language, label) in [
              (CvLanguage.fr, 'Français'),
              (CvLanguage.en, 'English'),
            ])
              CvChoice(
                label: label,
                group: l10n.practiceLanguage,
                selected: language == _language,
                onTap: () => setState(() => _language = language),
              ),
          ],
        ),
        const SizedBox(height: 14),
        if (cv.isEmpty)
          Text(l10n.practiceNoCv, style: theme.textTheme.bodyMedium)
        else
          SentText(cv),
        const SizedBox(height: 12),
        ...buildProblem(),
        FilledButton(
          onPressed:
              busy || help!.interviewsLeft <= 0 || _job.text.trim().isEmpty
              ? null
              : _start,
          child: Text(l10n.practiceStart),
        ),
        const SizedBox(height: 10),
        Text(
          l10n.practiceLeft(help!.interviewsLeft < 0 ? 0 : help.interviewsLeft),
          style: theme.textTheme.bodyMedium,
          textAlign: TextAlign.center,
        ),
      ],
      ...buildWithdraw(),
    ];
  }

  List<Widget> _buildQuestion(
    AppLocalizations l10n,
    InterviewPractice practice,
    int step,
  ) {
    final theme = Theme.of(context);
    final question = practice.questions[step];
    final count = practice.questions.length;
    final last = step == count - 1;
    final closed = last
        ? gate(l10n.practicePremium, l10n.practicePremiumHint)
        : null;
    final left = help?.interviewReviewsLeft ?? 0;
    return [
      LinearProgressIndicator(
        value: (step + 1) / count,
        borderRadius: BorderRadius.circular(4),
        minHeight: 6,
      ),
      const SizedBox(height: 8),
      Text(
        l10n.practiceQuestionOf(step + 1, count),
        style: theme.textTheme.bodySmall,
      ),
      const SizedBox(height: 14),
      Semantics(
        header: true,
        child: Text(question.question, style: theme.textTheme.titleLarge),
      ),
      if (question.hint.isNotEmpty)
        ExpansionTile(
          tilePadding: EdgeInsets.zero,
          childrenPadding: const EdgeInsets.only(bottom: 12),
          expandedAlignment: Alignment.centerLeft,
          shape: const Border(),
          trailing: JkIcon(JkIcons.chevronDown, color: context.jk.muted),
          title: Text(l10n.practiceHint, style: theme.textTheme.bodyLarge),
          children: [Text(question.hint, style: theme.textTheme.bodyLarge)],
        ),
      const SizedBox(height: 6),
      TextField(
        key: ValueKey(step),
        controller: _answer,
        minLines: 6,
        maxLines: null,
        maxLength: PracticeLimits.answer,
        // Le geste fait défiler la page, pas le champ.
        scrollPhysics: const NeverScrollableScrollPhysics(),
        textCapitalization: TextCapitalization.sentences,
        onChanged: (text) => _typed(practice, step, text),
        decoration: InputDecoration(
          labelText: l10n.practiceAnswer,
          alignLabelWithHint: true,
        ),
      ),
      const SizedBox(height: 4),
      Text(l10n.practiceSpeak, style: theme.textTheme.bodyMedium),
      const SizedBox(height: 18),
      ...buildProblem(),
      if (!last)
        FilledButton(
          onPressed: () => _go(step + 1),
          child: Text(
            question.answer.trim().isEmpty ? l10n.practiceSkip : l10n.cvNext,
          ),
        )
      else if (closed != null)
        closed
      else ...[
        FilledButton(
          onPressed: busy || left <= 0 || !practice.answered
              ? null
              : () => _askReview(practice),
          child: Text(l10n.practiceAskReview, textAlign: TextAlign.center),
        ),
        const SizedBox(height: 10),
        Text(
          l10n.practiceReviewsLeft(left < 0 ? 0 : left),
          style: theme.textTheme.bodyMedium,
          textAlign: TextAlign.center,
        ),
      ],
      if (step > 0) ...[
        const SizedBox(height: 6),
        TextButton(
          onPressed: () => _go(step - 1),
          child: Text(l10n.practicePrevious),
        ),
      ],
    ];
  }

  List<Widget> _buildReview(
    AppLocalizations l10n,
    InterviewPractice practice,
    PracticeReview review,
  ) {
    final theme = Theme.of(context);
    return [
      Text(practice.jobTitle, style: theme.textTheme.titleMedium),
      const SizedBox(height: 14),
      Semantics(
        header: true,
        child: Text(l10n.practiceReview, style: theme.textTheme.titleLarge),
      ),
      const SizedBox(height: 6),
      Text(review.summary, style: theme.textTheme.bodyLarge),
      const SizedBox(height: 18),
      for (final comment in review.comments)
        _CommentCard(
          question: practice.questions[comment.number - 1].question,
          comment: comment,
        ),
      if (review.oral.isNotEmpty) ...[
        const SizedBox(height: 6),
        Semantics(
          header: true,
          child: Text(l10n.practiceOral, style: theme.textTheme.titleMedium),
        ),
        const SizedBox(height: 8),
        for (final advice in review.oral)
          Padding(
            padding: const EdgeInsets.only(bottom: 8),
            child: Text('• $advice', style: theme.textTheme.bodyLarge),
          ),
      ],
      const SizedBox(height: 14),
      FilledButton(
        onPressed: () => _go(0),
        child: Text(l10n.practiceRework, textAlign: TextAlign.center),
      ),
      const SizedBox(height: 10),
      OutlinedButton(
        onPressed: () => _go(null),
        child: Text(l10n.practiceNew, textAlign: TextAlign.center),
      ),
    ];
  }
}

class _CommentCard extends StatelessWidget {
  const _CommentCard({required this.question, required this.comment});

  final String question;
  final PracticeComment comment;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final theme = Theme.of(context);
    return Card.outlined(
      margin: const EdgeInsets.only(bottom: 14),
      child: Padding(
        padding: const EdgeInsets.all(14),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Text(
              '${comment.number}. $question',
              style: theme.textTheme.titleMedium,
            ),
            const SizedBox(height: 8),
            Text(
              comment.answer.isEmpty ? l10n.practiceSkipped : comment.answer,
              style: theme.textTheme.bodyMedium?.copyWith(
                color: context.jk.muted,
              ),
            ),
            for (final (title, text) in [
              (l10n.practiceGood, comment.good),
              (l10n.practiceImprove, comment.improve),
            ])
              if (text.isNotEmpty) ...[
                const SizedBox(height: 12),
                Text(title, style: theme.textTheme.titleSmall),
                const SizedBox(height: 2),
                Text(text, style: theme.textTheme.bodyLarge),
              ],
            if (comment.example.isNotEmpty) ...[
              const SizedBox(height: 12),
              Container(
                padding: const EdgeInsets.all(14),
                decoration: BoxDecoration(
                  color: context.jk.primarySoft,
                  borderRadius: BorderRadius.circular(12),
                ),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      l10n.practiceExample,
                      style: theme.textTheme.titleSmall,
                    ),
                    const SizedBox(height: 4),
                    Text(comment.example, style: theme.textTheme.bodyLarge),
                  ],
                ),
              ),
            ],
          ],
        ),
      ),
    );
  }
}
