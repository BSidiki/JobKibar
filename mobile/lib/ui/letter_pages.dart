import 'dart:async';

import 'package:flutter/services.dart';
import 'package:material_ui/material_ui.dart';
import 'package:pdfrx/pdfrx.dart';

import '../cv/cv_printer.dart';
import '../cv/cv_sheet.dart';
import '../cv/letter_pdf.dart';
import '../data/account_controller.dart';
import '../data/cv.dart';
import '../data/letter.dart';
import '../data/models.dart';
import '../data/personal_files.dart';
import '../l10n/app_localizations.dart';
import 'brand/icons.dart';
import 'cv_page.dart';
import 'message_view.dart';
import 'resume_page.dart';
import 'settings_page.dart';
import 'theme.dart';
import 'writing_help.dart';

/// Lettre de motivation pour une offre : accord, choix, rédaction par le serveur. La lettre reçue reste sur le téléphone.
class LetterPage extends StatefulWidget {
  const LetterPage({
    super.key,
    required this.account,
    required this.files,
    required this.notice,
    required this.onPremium,
  });

  final AccountController account;
  final PersonalFiles files;
  final NoticeDetail notice;
  final Future<void> Function() onPremium;

  @override
  State<LetterPage> createState() => _LetterPageState();
}

class _LetterPageState extends State<LetterPage>
    with WritingHelpState<LetterPage> {
  final _note = TextEditingController();
  Letter? _letter;
  LetterStyle _style = LetterStyle.classic;
  late CvLanguage _language = widget.notice.language.toUpperCase() == 'EN'
      ? CvLanguage.en
      : CvLanguage.fr;

  @override
  AccountController get account => widget.account;

  @override
  Future<void> Function() get onPremium => widget.onPremium;

  String get _noticeId => widget.notice.id;

  @override
  void dispose() {
    _note.dispose();
    super.dispose();
  }

  @override
  Future<void> loadKept() async {
    final letter = await widget.files.letter(_noticeId);
    if (mounted) setState(() => _letter = letter);
  }

  Future<void> _openCv() async {
    await Navigator.of(context).push<void>(
      MaterialPageRoute(
        builder: (_) => CvPage(
          files: widget.files,
          account: widget.account,
          onPremium: widget.onPremium,
        ),
      ),
    );
    if (mounted) setState(() {});
  }

  Future<void> _write(Cv cv) async {
    final l10n = AppLocalizations.of(context);
    FocusScope.of(context).unfocus();
    if (_letter != null &&
        !await confirm(
          context,
          l10n.letterReplaceTitle,
          l10n.letterReplaceInfo,
          l10n.letterReplace,
        )) {
      return;
    }
    if (!mounted) return;
    final letter = await write(
      () => widget.account.writeLetter(
        LetterOrder(
          noticeId: _noticeId,
          language: _language,
          style: _style,
          cv: cvForLetter(cv, _language),
          note: withoutIdentity(_note.text.trim(), cv.name),
        ),
      ),
      keep: (letter) => widget.files.saveLetter(_noticeId, letter),
      left: (help) => help.lettersLeft,
      refused: l10n.letterRefused,
    );
    if (letter == null || !mounted) return;
    setState(() => _letter = letter);
    await _open(letter);
  }

  Future<void> _open(Letter letter) async {
    await Navigator.of(context).push<void>(
      MaterialPageRoute(
        builder: (_) => LetterEditPage(
          files: widget.files,
          notice: widget.notice,
          letter: letter,
        ),
      ),
    );
    final kept = await widget.files.letter(_noticeId);
    if (mounted) setState(() => _letter = kept);
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final help = this.help;
    return Scaffold(
      appBar: AppBar(title: Text(l10n.letterTitle)),
      body: SafeArea(
        child: writing
            ? WritingWait(l10n.letterWriting)
            : ListenableBuilder(
                listenable: widget.account,
                builder: (context, _) => switch ((help, loadFailure)) {
                  (_, final failure?) when _letter == null => FailureView(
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
    final cv = widget.files.cv;
    return ListView(
      // Repart du haut quand la demande d'accord laisse place au formulaire.
      key: ValueKey(help?.consent),
      padding: const EdgeInsets.fromLTRB(20, 8, 20, 28),
      children: [
        Text(
          l10n.letterFor(widget.notice.title, widget.notice.organization.name),
          style: theme.textTheme.titleMedium,
        ),
        const SizedBox(height: 16),
        if (_letter case final letter?) ...[
          SettingLine(
            icon: JkIcons.fileText,
            title: l10n.letterKept,
            subtitle: l10n.letterKeptInfo,
            chevron: true,
            onTap: () => _open(letter),
          ),
          const SizedBox(height: 20),
        ],
        if (help == null)
          InlineFailure(failure: loadFailure!, onRetry: load)
        else if (!widget.account.subscriber)
          WritingLocked(
            title: l10n.letterPremium,
            text: l10n.letterPremiumHint,
            onPremium: openPremium,
          )
        else if (!help.open)
          Text(l10n.letterClosed, style: theme.textTheme.bodyLarge)
        else if (!help.consent)
          WritingConsent(
            recipient: help.recipient(l10n.localeName),
            onAccept: busy ? null : () => setConsent(true),
          )
        else if (cv == null || !cvSuitsLetter(cv)) ...[
          Text(l10n.letterCvNeeded, style: theme.textTheme.bodyLarge),
          const SizedBox(height: 16),
          FilledButton(
            onPressed: _openCv,
            child: Text(cv == null ? l10n.cvCreate : l10n.cvEdit),
          ),
        ] else
          ..._buildForm(l10n, help, cv),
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

  List<Widget> _buildForm(AppLocalizations l10n, WritingHelp help, Cv cv) {
    final theme = Theme.of(context);
    return [
      Text(l10n.letterLanguage, style: theme.textTheme.titleMedium),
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
              group: l10n.letterLanguage,
              selected: language == _language,
              onTap: () => setState(() => _language = language),
            ),
        ],
      ),
      const SizedBox(height: 22),
      Text(l10n.letterStyle, style: theme.textTheme.titleMedium),
      const SizedBox(height: 10),
      Wrap(
        spacing: 8,
        runSpacing: 8,
        children: [
          for (final style in LetterStyle.values)
            CvChoice(
              label: switch (style) {
                LetterStyle.classic => l10n.letterClassic,
                LetterStyle.modern => l10n.letterModern,
                LetterStyle.concise => l10n.letterConcise,
              },
              group: l10n.letterStyle,
              selected: style == _style,
              onTap: () => setState(() => _style = style),
            ),
        ],
      ),
      const SizedBox(height: 8),
      Text(switch (_style) {
        LetterStyle.classic => l10n.letterClassicInfo,
        LetterStyle.modern => l10n.letterModernInfo,
        LetterStyle.concise => l10n.letterConciseInfo,
      }, style: theme.textTheme.bodyMedium),
      const SizedBox(height: 22),
      TextField(
        controller: _note,
        minLines: 2,
        maxLines: 5,
        maxLength: LetterLimits.note,
        textCapitalization: TextCapitalization.sentences,
        decoration: InputDecoration(
          labelText: l10n.letterNote,
          hintText: l10n.letterNoteHint,
          hintMaxLines: 3,
          alignLabelWithHint: true,
        ),
      ),
      ExpansionTile(
        tilePadding: EdgeInsets.zero,
        childrenPadding: const EdgeInsets.only(bottom: 12),
        shape: const Border(),
        trailing: JkIcon(JkIcons.chevronDown, color: context.jk.muted),
        title: Text(l10n.letterSeeSent, style: theme.textTheme.bodyLarge),
        children: [
          Container(
            width: double.infinity,
            padding: const EdgeInsets.all(14),
            decoration: BoxDecoration(
              color: context.jk.chip,
              borderRadius: BorderRadius.circular(12),
            ),
            child: Text(
              cvForLetter(cv, _language),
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
        onPressed: busy || help.lettersLeft <= 0 ? null : () => _write(cv),
        child: Text(
          _letter == null ? l10n.letterGenerate : l10n.letterReplace,
          textAlign: TextAlign.center,
        ),
      ),
      const SizedBox(height: 10),
      Text(
        l10n.letterLeft(help.lettersLeft < 0 ? 0 : help.lettersLeft),
        style: theme.textTheme.bodyMedium,
        textAlign: TextAlign.center,
      ),
    ];
  }
}

/// Relecture et correction. Chaque changement s'enregistre sur le téléphone.
class LetterEditPage extends StatefulWidget {
  const LetterEditPage({
    super.key,
    required this.files,
    required this.notice,
    required this.letter,
  });

  final PersonalFiles files;
  final NoticeDetail notice;
  final Letter letter;

  @override
  State<LetterEditPage> createState() => _LetterEditPageState();
}

class _LetterEditPageState extends State<LetterEditPage> {
  late final _subject = TextEditingController(text: _letter.subject);
  late final _body = TextEditingController(text: _letter.body);
  Timer? _saving;
  bool _removed = false;

  Letter get _letter => widget.letter;

  @override
  void dispose() {
    if (_saving?.isActive ?? false) {
      _saving!.cancel();
      // La page n'est plus là pour signaler un échec.
      if (!_removed) _save().ignore();
    }
    _subject.dispose();
    _body.dispose();
    super.dispose();
  }

  Future<void> _save() => widget.files.saveLetter(widget.notice.id, _letter);

  /// Une seule écriture pour plusieurs frappes rapprochées.
  void _changed() {
    _letter
      ..subject = _subject.text
      ..body = _body.text;
    _saving?.cancel();
    _saving = Timer(const Duration(milliseconds: 600), () {
      if (mounted) tryWithFile(context, _save);
    });
    setState(() {});
  }

  Future<void> _remove() async {
    final l10n = AppLocalizations.of(context);
    if (!await confirm(
          context,
          l10n.letterDeleteTitle,
          l10n.letterDeleteInfo,
          l10n.letterDelete,
        ) ||
        !mounted) {
      return;
    }
    _removed = true;
    _saving?.cancel();
    await tryWithFile(
      context,
      () => widget.files.saveLetter(widget.notice.id, null),
    );
    if (mounted) Navigator.of(context).pop();
  }

  Future<void> _copy() async {
    final messenger = ScaffoldMessenger.of(context)..hideCurrentSnackBar();
    final copied = AppLocalizations.of(context).payCopied;
    final name = widget.files.cv?.name.trim() ?? '';
    await Clipboard.setData(
      ClipboardData(
        text: [_letter.body.trim(), if (name.isNotEmpty) name].join('\n\n'),
      ),
    );
    messenger.showSnackBar(SnackBar(content: Text(copied)));
  }

  void _preview() => Navigator.of(context).push<void>(
    MaterialPageRoute(
      builder: (_) => LetterPreviewPage(
        files: widget.files,
        letter: _letter,
        organization: widget.notice.organization.name,
      ),
    ),
  );

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final theme = Theme.of(context);
    final empty = _letter.body.trim().isEmpty;
    return Scaffold(
      appBar: AppBar(
        title: Text(l10n.letterTitle),
        actions: [
          IconButton(
            tooltip: l10n.letterDelete,
            onPressed: _remove,
            icon: const JkIcon(JkIcons.trash),
          ),
        ],
      ),
      body: SafeArea(
        child: ListView(
          padding: const EdgeInsets.fromLTRB(20, 8, 20, 28),
          children: [
            Text(l10n.letterEditInfo, style: theme.textTheme.bodyLarge),
            const SizedBox(height: 16),
            if (_letter.missing.isNotEmpty) ...[
              Container(
                padding: const EdgeInsets.all(14),
                decoration: BoxDecoration(
                  color: context.jk.notice,
                  borderRadius: BorderRadius.circular(12),
                ),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  spacing: 6,
                  children: [
                    Text(
                      l10n.letterMissing,
                      style: theme.textTheme.titleMedium,
                    ),
                    for (final item in _letter.missing)
                      Text('• $item', style: theme.textTheme.bodyMedium),
                    Text(
                      l10n.letterMissingInfo,
                      style: theme.textTheme.bodyMedium,
                    ),
                  ],
                ),
              ),
              const SizedBox(height: 18),
            ],
            TextField(
              controller: _subject,
              onChanged: (_) => _changed(),
              maxLines: null,
              // Le champ grandit avec le texte : un doigt posé dessus fait défiler la page.
              scrollPhysics: const NeverScrollableScrollPhysics(),
              inputFormatters: [
                LengthLimitingTextInputFormatter(LetterLimits.subject),
                FilteringTextInputFormatter.singleLineFormatter,
              ],
              decoration: InputDecoration(labelText: l10n.letterSubject),
            ),
            const SizedBox(height: 16),
            TextField(
              controller: _body,
              onChanged: (_) => _changed(),
              minLines: 10,
              maxLines: null,
              scrollPhysics: const NeverScrollableScrollPhysics(),
              inputFormatters: [
                LengthLimitingTextInputFormatter(LetterLimits.body),
              ],
              textCapitalization: TextCapitalization.sentences,
              decoration: InputDecoration(
                labelText: l10n.letterBody,
                alignLabelWithHint: true,
              ),
            ),
            const SizedBox(height: 18),
            FilledButton(
              onPressed: empty ? null : _preview,
              child: Text(l10n.letterPreview),
            ),
            const SizedBox(height: 10),
            OutlinedButton.icon(
              onPressed: empty ? null : _copy,
              icon: JkIcon(JkIcons.copy, color: context.jk.primary),
              label: Text(l10n.letterCopy, textAlign: TextAlign.center),
            ),
          ],
        ),
      ),
    );
  }
}

/// PDF de la lettre, avec l'en-tête et la signature ajoutés sur le téléphone.
class LetterPreviewPage extends StatefulWidget {
  const LetterPreviewPage({
    super.key,
    required this.files,
    required this.letter,
    required this.organization,
  });

  final PersonalFiles files;
  final Letter letter;
  final String organization;

  @override
  State<LetterPreviewPage> createState() => _LetterPreviewPageState();
}

class _LetterPreviewPageState extends State<LetterPreviewPage> {
  late Future<Uint8List> _pdf = _print();
  bool _exporting = false;

  Cv get _cv => widget.files.cv ?? Cv();

  Future<Uint8List> _print() async => layOutLetter(
    widget.letter,
    _cv,
    await loadCvFonts(),
    organization: widget.organization,
    date: DateTime.now(),
  );

  Future<void> _export(
    Uint8List pdf,
    Future<void> Function(PersonalFile) action,
  ) async {
    setState(() => _exporting = true);
    final name = pdfFileName('${widget.letter.subject} ${_cv.name}');
    await tryWithFile(context, () => action((name: name, content: pdf)));
    if (mounted) setState(() => _exporting = false);
  }

  Future<void> _save(PersonalFile file) async {
    final messenger = ScaffoldMessenger.of(context);
    final done = AppLocalizations.of(context).letterSaved;
    if (await widget.files.savePdf(file)) {
      messenger.showSnackBar(SnackBar(content: Text(done)));
    }
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return Scaffold(
      appBar: AppBar(title: Text(l10n.cvPreview)),
      body: SafeArea(
        child: FutureBuilder(
          future: _pdf,
          builder: (context, snapshot) {
            if (snapshot.hasError) {
              return MessageView(
                icon: JkIcons.filePdf,
                text: l10n.deviceFailed,
                actionLabel: l10n.retry,
                onAction: () => setState(() {
                  _pdf = _print();
                }),
              );
            }
            final pdf = snapshot.data;
            if (pdf == null) {
              return const Center(child: CircularProgressIndicator());
            }
            return Column(
              children: [
                Expanded(
                  child: PdfViewer.data(
                    pdf,
                    sourceName: 'lettre ${identityHashCode(pdf)}',
                    params: PdfViewerParams(
                      backgroundColor: context.jk.chip,
                      errorBannerBuilder: (context, _, _, _) => MessageView(
                        icon: JkIcons.filePdf,
                        text: l10n.deviceFailed,
                      ),
                    ),
                  ),
                ),
                Padding(
                  padding: const EdgeInsets.fromLTRB(20, 10, 20, 12),
                  child: Column(
                    spacing: 10,
                    children: [
                      if (textLosesLetters(
                        '${widget.letter.subject}${widget.letter.body}${_cv.name}',
                      ))
                        Text(
                          l10n.cvLostLetters,
                          style: Theme.of(context).textTheme.bodySmall,
                        ),
                      Row(
                        spacing: 10,
                        children: [
                          Expanded(
                            child: FilledButton(
                              onPressed: _exporting
                                  ? null
                                  : () => _export(pdf, _save),
                              child: Text(
                                l10n.cvSave,
                                textAlign: TextAlign.center,
                              ),
                            ),
                          ),
                          IconButton.outlined(
                            tooltip: l10n.cvShare,
                            onPressed: _exporting
                                ? null
                                : () => _export(pdf, widget.files.sharePdf),
                            style: IconButton.styleFrom(
                              minimumSize: const Size.square(54),
                            ),
                            icon: const JkIcon(JkIcons.share),
                          ),
                        ],
                      ),
                    ],
                  ),
                ),
              ],
            );
          },
        ),
      ),
    );
  }
}
