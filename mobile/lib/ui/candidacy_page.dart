import 'package:collection/collection.dart';
import 'package:material_ui/material_ui.dart';

import '../cv/cv_printer.dart';
import '../data/account_controller.dart';
import '../data/api_client.dart';
import '../data/candidacy.dart';
import '../data/interview_practice.dart';
import '../data/cv.dart';
import '../data/personal_files.dart';
import '../l10n/app_localizations.dart';
import 'brand/icons.dart';
import 'candidacy_reply_page.dart';
import 'choice_sheet.dart';
import 'document_page.dart';
import 'formats.dart';
import 'message_view.dart';
import 'resume_page.dart';
import 'theme.dart';

/// Étape, dates, documents envoyés, réponses reçues et note d'une candidature. Se ferme avec `true` si elle a changé.
///
/// Rien n'est gardé avant « Enregistrer ». Les documents ne vont que sur le téléphone, le reste au serveur.
class CandidacyPage extends StatefulWidget {
  const CandidacyPage({
    super.key,
    required this.account,
    required this.files,
    required this.noticeId,
    required this.title,
    required this.organizationName,
    required this.onPremium,
    required this.onInterview,
    this.onNotice,
  });

  final AccountController account;
  final PersonalFiles files;
  final String noticeId;
  final String title;
  final String organizationName;
  final Future<void> Function() onPremium;

  /// Ouvre la préparation de l'entretien pour cette offre.
  final ValueChanged<InterviewTarget> onInterview;

  /// Ouvre l'avis ; `null` si l'on en vient.
  final ValueChanged<String>? onNotice;

  @override
  State<CandidacyPage> createState() => _CandidacyPageState();
}

enum _FileSource { cv, resume, phone }

class _CandidacyPageState extends State<CandidacyPage> {
  final _note = TextEditingController();
  final _place = TextEditingController();
  Candidacies? _loaded;
  ApiFailure? _failure;
  CandidacyStatus _status = CandidacyStatus.toSend;

  /// Jour de l'étape choisie ; `null` tant que celui de l'entretien n'est pas choisi.
  DateTime? _date;
  String? _time;
  List<CandidacyReply> _replies = const [];
  List<SentFile> _sent = const [];
  bool _changed = false;
  bool _busy = false;

  Candidacy? get _candidacy => _loaded?.of(widget.noticeId);

  @override
  void initState() {
    super.initState();
    _load();
  }

  @override
  void dispose() {
    _note.dispose();
    _place.dispose();
    super.dispose();
  }

  Future<void> _load() async {
    setState(() => _failure = null);
    try {
      final loaded = await widget.account.candidacies();
      final sent = await _readSentFiles();
      if (!mounted) return;
      final candidacy = loaded.of(widget.noticeId);
      _note.text = candidacy?.note ?? '';
      _place.text = candidacy?.interviewPlace ?? '';
      setState(() {
        _loaded = loaded;
        // Un suivi commence le plus souvent après l'envoi.
        _status = candidacy?.status ?? CandidacyStatus.sent;
        _date = _dateFor(_status);
        _time = candidacy?.interviewTime;
        _replies = candidacy?.replies ?? const [];
        _sent = sent;
        _changed = false;
      });
    } on ApiException catch (error) {
      if (mounted) setState(() => _failure = error.failure);
    }
  }

  Future<List<SentFile>> _readSentFiles() async {
    try {
      return await widget.files.sentFiles(widget.noticeId);
    } on Object {
      // Liste illisible : le reste du suivi s'affiche quand même.
      return const [];
    }
  }

  void _change(VoidCallback change) => setState(() {
    change();
    _changed = true;
  });

  void _markChanged(String _) {
    if (!_changed) setState(() => _changed = true);
  }

  /// Date déjà notée pour cette étape, sinon aujourd'hui. Celle d'un entretien ne se devine pas.
  DateTime? _dateFor(CandidacyStatus status) =>
      _candidacy?.dateOf(status) ??
      (status == CandidacyStatus.interview ? null : DateTime.now());

  void _choose(CandidacyStatus status) {
    if (status == _status) return;
    _change(() {
      _status = status;
      _date = _dateFor(status);
    });
  }

  Future<void> _pickDate() async {
    final today = DateTime.now();
    final last = _status == CandidacyStatus.interview
        ? DateTime(today.year + 1, today.month, today.day)
        : today;
    final date = _date ?? today;
    final picked = await showDatePicker(
      context: context,
      initialDate: date.isAfter(last) ? last : date,
      firstDate: DateTime(2020),
      lastDate: last,
    );
    if (picked != null && mounted) _change(() => _date = picked);
  }

  Future<void> _pickTime() async {
    final parts = _time?.split(':').map(int.parse).toList();
    final picked = await showTimePicker(
      context: context,
      initialTime: parts == null
          ? const TimeOfDay(hour: 9, minute: 0)
          : TimeOfDay(hour: parts[0], minute: parts[1]),
    );
    if (picked == null || !mounted) return;
    String two(int value) => '$value'.padLeft(2, '0');
    _change(() => _time = '${two(picked.hour)}:${two(picked.minute)}');
  }

  /// Ajoute un message, ou corrige celui de ce rang. Une convocation, un accord ou un refus fait avancer l'étape.
  Future<void> _editReply([int? index]) async {
    final reply = await Navigator.of(context).push<CandidacyReply>(
      MaterialPageRoute(
        builder: (_) =>
            CandidacyReplyPage(reply: index == null ? null : _replies[index]),
      ),
    );
    if (reply == null || !mounted) return;
    _change(
      () => _replies = [
        for (final (rank, other) in _replies.indexed)
          if (rank != index) other,
        reply,
      ].sortedBy((other) => other.receivedOn),
    );
    if (index != null) return;
    final step = reply.kind.step;
    if (step == null || step.index <= _status.index) return;
    setState(() {
      _status = step;
      _date = step.closed ? reply.receivedOn : _dateFor(step);
    });
    if (_date == null) await _pickDate();
  }

  Future<void> _addFile() async {
    final l10n = AppLocalizations.of(context);
    final files = widget.files;
    final sources = [
      if (files.cv case final cv? when cv.name.trim().isNotEmpty)
        (_FileSource.cv, l10n.sentFileMyCv),
      if (files.resume != null) (_FileSource.resume, l10n.sentFileMyPdf),
      (_FileSource.phone, l10n.sentFileOther),
    ];
    final source = sources.length == 1
        ? _FileSource.phone
        : await chooseOne(context, title: l10n.sentFileAdd, choices: sources);
    if (source == null || !mounted) return;
    setState(() => _busy = true);
    await tryWithFile(context, () async {
      final file = switch (source) {
        _FileSource.cv => await _printCv(files.cv!),
        _FileSource.resume => files.resume,
        _FileSource.phone => await files.pickPdf(),
      };
      if (file == null || !mounted) return;
      _change(() => _sent = [..._sent, SentFile(file.name, file.content)]);
    });
    if (mounted) setState(() => _busy = false);
  }

  /// CV dans le modèle et la langue choisis. Le suivi étant réservé aux abonnés, aucun modèle n'est verrouillé ici.
  Future<PersonalFile> _printCv(Cv cv) async => (
    name: cvFileName(cv),
    content: await layOutCv(
      cv,
      await loadCvFonts(),
      photo: widget.files.photo,
      watermark: false,
    ),
  );

  Future<void> _openFile(SentFile file) => tryWithFile(context, () async {
    final navigator = Navigator.of(context);
    final content = await widget.files.readSentFile(widget.noticeId, file);
    await navigator.push<void>(
      MaterialPageRoute(
        builder: (context) => PersonalPdfPage(
          title: file.name,
          file: content,
          files: widget.files,
        ),
      ),
    );
  });

  Future<bool> _confirm(String title, String text, String action) async =>
      await showDialog<bool>(
        context: context,
        builder: (context) => AlertDialog(
          title: Text(title),
          content: Text(text),
          actions: [
            TextButton(
              onPressed: () => Navigator.of(context).pop(false),
              child: Text(AppLocalizations.of(context).cancel),
            ),
            TextButton(
              onPressed: () => Navigator.of(context).pop(true),
              style: TextButton.styleFrom(foregroundColor: context.jk.red),
              child: Text(action),
            ),
          ],
        ),
      ) ??
      false;

  Future<void> _leave() async {
    final l10n = AppLocalizations.of(context);
    final navigator = Navigator.of(context);
    if (await _confirm(
          l10n.unsavedTitle,
          l10n.unsavedInfo,
          l10n.unsavedLeave,
        ) &&
        mounted) {
      navigator.pop();
    }
  }

  Future<void> _save() async {
    final l10n = AppLocalizations.of(context);
    final interview = _status == CandidacyStatus.interview;
    if (interview && _date == null) {
      ScaffoldMessenger.of(context)
        ..hideCurrentSnackBar()
        ..showSnackBar(
          SnackBar(content: Text(l10n.candidacyInterviewDateMissing)),
        );
      return;
    }
    await _submit(
      () => widget.account.saveCandidacy(
        widget.noticeId,
        _status,
        date: _status == CandidacyStatus.toSend ? null : _date,
        note: _note.text,
        replies: _replies,
        interviewTime: interview ? _time : null,
        interviewPlace: interview ? _place.text : '',
      ),
      _sent,
      l10n.candidacySaved,
    );
  }

  Future<void> _remove() async {
    final l10n = AppLocalizations.of(context);
    if (!await _confirm(
          l10n.candidacyRemove,
          l10n.candidacyRemoveInfo,
          l10n.candidacyRemoveConfirm,
        ) ||
        !mounted) {
      return;
    }
    await _submit(
      () => widget.account.removeCandidacy(widget.noticeId),
      const [],
      l10n.candidacyRemoved,
    );
  }

  /// Fait l'appel au serveur, puis écrit les documents sur le téléphone.
  Future<void> _submit(
    Future<void> Function() call,
    List<SentFile> sent,
    String done,
  ) async {
    if (_busy) return;
    final messenger = ScaffoldMessenger.of(context);
    final navigator = Navigator.of(context);
    final l10n = AppLocalizations.of(context);
    setState(() => _busy = true);
    String message;
    try {
      await call();
      message = done;
      try {
        await widget.files.saveSentFiles(widget.noticeId, sent);
      } on Object {
        message = l10n.sentFilesFailed;
      }
      if (mounted) navigator.pop(true);
    } on ApiException catch (error) {
      message = switch (error.failure) {
        ApiFailure.conflict => l10n.candidaciesFull,
        final failure => failureText(l10n, failure),
      };
      if (mounted) {
        setState(() => _busy = false);
        // L'abonnement s'est terminé pendant la saisie : la page passe en lecture seule.
        if (error.failure == ApiFailure.premium) await _load();
      }
    }
    messenger
      ..hideCurrentSnackBar()
      ..showSnackBar(SnackBar(content: Text(message)));
  }

  Future<void> _openPremium() async {
    await widget.onPremium();
    if (mounted) await _load();
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return PopScope(
      canPop: !_changed,
      onPopInvokedWithResult: (popped, _) {
        if (!popped) _leave();
      },
      child: Scaffold(
        appBar: AppBar(title: Text(l10n.candidacy)),
        body: SafeArea(
          child: switch ((_loaded, _failure)) {
            (_, final failure?) => FailureView(
              failure: failure,
              onRetry: _load,
            ),
            (null, _) => const Center(child: CircularProgressIndicator()),
            (final loaded?, _) when !loaded.editable && _candidacy == null =>
              CandidacyPremiumView(onPremium: _openPremium),
            (final loaded?, _) => _buildForm(l10n, loaded.editable),
          },
        ),
      ),
    );
  }

  Widget _buildForm(AppLocalizations l10n, bool editable) {
    final theme = Theme.of(context);
    final candidacy = _candidacy;
    final onNotice = widget.onNotice;
    return ListView(
      padding: const EdgeInsets.fromLTRB(20, 8, 20, 28),
      children: [
        Text(widget.title, style: theme.textTheme.titleLarge),
        const SizedBox(height: 4),
        Text(widget.organizationName),
        if (candidacy != null)
          if (candidacyDeadline(l10n, candidacy) case final deadline?) ...[
            const SizedBox(height: 6),
            Text(
              deadline,
              style: theme.textTheme.bodyMedium?.copyWith(
                color:
                    _status == CandidacyStatus.toSend &&
                        isUrgent(candidacy.deadline)
                    ? context.jk.red
                    : null,
              ),
            ),
          ],
        if (candidacy != null && !candidacy.open) ...[
          const SizedBox(height: 6),
          Text(l10n.candidacyNoticeGone, style: theme.textTheme.bodySmall),
        ] else if (candidacy != null && onNotice != null)
          Align(
            alignment: AlignmentDirectional.centerStart,
            child: TextButton(
              style: TextButton.styleFrom(padding: EdgeInsets.zero),
              onPressed: () => onNotice(widget.noticeId),
              child: Text(l10n.candidacyNotice),
            ),
          ),
        _Heading(l10n.candidacyStep),
        if (!editable) ...[
          Text(l10n.candidacyReadOnly),
          const SizedBox(height: 10),
        ],
        for (final status in CandidacyStatus.values)
          _StatusOption(
            label: candidacyStatusLabel(l10n, status),
            selected: status == _status,
            date: switch (candidacy?.dateOf(status)) {
              // La date de l'étape choisie se lit et se change plus bas.
              final date? when !editable || status != _status => formatDate(
                l10n,
                date,
              ),
              _ => null,
            },
            onTap: editable ? () => _choose(status) : null,
          ),
        if (editable && _status != CandidacyStatus.toSend) ...[
          const SizedBox(height: 10),
          OutlinedButton.icon(
            onPressed: _pickDate,
            icon: JkIcon(JkIcons.calendar, size: 22, color: context.jk.primary),
            label: Text(switch (_date) {
              null => l10n.candidacyInterviewDate,
              final date => switch (_status) {
                CandidacyStatus.toSend || CandidacyStatus.sent =>
                  l10n.candidacySentOn(formatDate(l10n, date)),
                CandidacyStatus.interview => l10n.candidacyInterviewOn(
                  formatDate(l10n, date),
                ),
                CandidacyStatus.accepted || CandidacyStatus.refused =>
                  l10n.candidacyAnsweredOn(formatDate(l10n, date)),
              },
            }, textAlign: TextAlign.center),
          ),
        ],
        if (_status == CandidacyStatus.interview)
          ..._buildInterview(l10n, editable),
        ..._buildReplies(l10n, editable),
        ..._buildFiles(l10n, editable),
        const SizedBox(height: 26),
        TextField(
          key: const ValueKey('note'),
          controller: _note,
          onChanged: _markChanged,
          readOnly: !editable,
          minLines: 3,
          maxLines: 8,
          maxLength: editable ? 1000 : null,
          textCapitalization: TextCapitalization.sentences,
          decoration: InputDecoration(
            labelText: l10n.candidacyNote,
            hintText: l10n.candidacyNoteHint,
            alignLabelWithHint: true,
          ),
        ),
        if (editable) ...[
          const SizedBox(height: 14),
          FilledButton(
            onPressed: _busy ? null : _save,
            child: Text(l10n.candidacySave),
          ),
        ],
        const SizedBox(height: 14),
        Text(l10n.candidacyInfo, style: theme.textTheme.bodySmall),
        if (candidacy != null) ...[
          const SizedBox(height: 8),
          TextButton(
            onPressed: _busy ? null : _remove,
            style: TextButton.styleFrom(foregroundColor: context.jk.red),
            child: Text(l10n.candidacyRemove),
          ),
        ],
      ],
    );
  }

  List<Widget> _buildInterview(AppLocalizations l10n, bool editable) => [
    const SizedBox(height: 10),
    if (editable)
      OutlinedButton.icon(
        onPressed: _pickTime,
        icon: JkIcon(JkIcons.clock, size: 22, color: context.jk.primary),
        label: Text(switch (_time) {
          final time? => l10n.candidacyInterviewAt(formatTime(l10n, time)),
          null => l10n.candidacyInterviewTime,
        }, textAlign: TextAlign.center),
      )
    else if (_time case final time?)
      Text(l10n.candidacyInterviewAt(formatTime(l10n, time))),
    if (editable || _place.text.isNotEmpty) ...[
      const SizedBox(height: 16),
      TextField(
        key: const ValueKey('place'),
        controller: _place,
        onChanged: _markChanged,
        readOnly: !editable,
        minLines: 1,
        maxLines: 3,
        maxLength: editable ? 300 : null,
        textCapitalization: TextCapitalization.sentences,
        decoration: InputDecoration(labelText: l10n.candidacyInterviewPlace),
      ),
    ],
    const SizedBox(height: 10),
    FilledButton.icon(
      onPressed: () => widget.onInterview((
        noticeId: widget.noticeId,
        title: widget.title,
        category: _candidacy?.categoryCode,
      )),
      icon: const JkIcon(JkIcons.school, size: 22, color: JobKibarColors.white),
      label: Text(l10n.candidacyPrepare, textAlign: TextAlign.center),
    ),
  ];

  List<Widget> _buildReplies(AppLocalizations l10n, bool editable) => [
    _Heading(l10n.replies),
    if (_replies.isEmpty) Text(editable ? l10n.repliesInfo : l10n.repliesNone),
    for (final (index, reply) in _replies.indexed)
      _Entry(
        icon: const JkIcon(JkIcons.mail),
        title: replyKindLabel(l10n, reply.kind),
        subtitle: [
          formatDate(l10n, reply.receivedOn),
          if (reply.message.isNotEmpty) reply.message,
        ].join('\n'),
        removeLabel: l10n.replyRemove,
        onTap: editable ? () => _editReply(index) : null,
        onRemove: editable
            ? () => _change(() => _replies = [..._replies]..removeAt(index))
            : null,
      ),
    if (editable && _replies.length < CandidacyReply.maxCount) ...[
      const SizedBox(height: 10),
      OutlinedButton.icon(
        onPressed: _editReply,
        icon: JkIcon(JkIcons.plus, size: 22, color: context.jk.primary),
        label: Text(l10n.replyAdd, textAlign: TextAlign.center),
      ),
    ],
  ];

  List<Widget> _buildFiles(AppLocalizations l10n, bool editable) => [
    _Heading(l10n.sentFiles),
    Text(
      editable || _sent.isNotEmpty
          ? l10n.sentFilesInfo
          : l10n.sentFilesElsewhere,
    ),
    const SizedBox(height: 4),
    for (final file in _sent)
      _Entry(
        icon: const PdfBadge(),
        title: file.name,
        subtitle: formatFileSize(l10n, file.size),
        removeLabel: l10n.sentFileRemove,
        onTap: () => _openFile(file),
        onRemove: editable
            ? () => _change(
                () => _sent = [
                  for (final other in _sent)
                    if (other != file) other,
                ],
              )
            : null,
      ),
    if (editable && _sent.length < SentFile.maxCount) ...[
      const SizedBox(height: 10),
      OutlinedButton.icon(
        onPressed: _busy ? null : _addFile,
        icon: JkIcon(JkIcons.plus, size: 22, color: context.jk.primary),
        label: Text(l10n.sentFileAdd, textAlign: TextAlign.center),
      ),
    ],
  ];
}

class _Heading extends StatelessWidget {
  const _Heading(this.text);

  final String text;

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.only(top: 26, bottom: 10),
    child: Semantics(
      header: true,
      child: Text(text, style: Theme.of(context).textTheme.titleMedium),
    ),
  );
}

/// Réponse ou document, avec de quoi l'ouvrir et le retirer.
class _Entry extends StatelessWidget {
  const _Entry({
    required this.icon,
    required this.title,
    required this.subtitle,
    required this.removeLabel,
    required this.onTap,
    required this.onRemove,
  });

  final Widget icon;
  final String title;
  final String subtitle;
  final String removeLabel;
  final VoidCallback? onTap;

  /// `null` en lecture seule.
  final VoidCallback? onRemove;

  @override
  Widget build(BuildContext context) => Card.outlined(
    margin: const EdgeInsets.only(top: 8),
    clipBehavior: Clip.antiAlias,
    child: ListTile(
      contentPadding: const EdgeInsetsDirectional.only(
        start: 14,
        end: 4,
        top: 4,
        bottom: 4,
      ),
      leading: icon,
      title: Text(title, maxLines: 2, overflow: TextOverflow.ellipsis),
      subtitle: Text(subtitle),
      onTap: onTap,
      trailing: onRemove == null
          ? null
          : IconButton(
              tooltip: removeLabel,
              onPressed: onRemove,
              icon: const JkIcon(JkIcons.trash),
            ),
    ),
  );
}

/// Étape à choisir : jaune une fois choisie, comme les formules Premium.
class _StatusOption extends StatelessWidget {
  const _StatusOption({
    required this.label,
    required this.selected,
    required this.date,
    required this.onTap,
  });

  final String label;
  final bool selected;
  final String? date;
  final VoidCallback? onTap;

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.only(bottom: 4),
    child: Semantics(
      inMutuallyExclusiveGroup: true,
      checked: selected,
      enabled: onTap != null,
      child: Material(
        color: selected ? context.jk.selected : context.jk.surface,
        clipBehavior: Clip.antiAlias,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(12),
          side: BorderSide(
            color: selected ? JobKibarColors.gold : context.jk.line,
            width: 1.5,
          ),
        ),
        child: InkWell(
          onTap: onTap,
          child: Padding(
            padding: const EdgeInsets.fromLTRB(14, 13, 14, 13),
            child: Row(
              children: [
                Container(
                  width: 24,
                  height: 24,
                  padding: const EdgeInsets.all(3.5),
                  decoration: BoxDecoration(
                    color: context.jk.surface,
                    shape: BoxShape.circle,
                    border: Border.all(
                      color: selected ? context.jk.primary : context.jk.muted,
                      width: 2,
                    ),
                  ),
                  child: selected
                      ? DecoratedBox(
                          decoration: BoxDecoration(
                            color: context.jk.primary,
                            shape: BoxShape.circle,
                          ),
                        )
                      : null,
                ),
                const SizedBox(width: 13),
                Expanded(
                  child: Text(
                    label,
                    style: TextStyle(
                      fontFamily: 'Poppins',
                      fontWeight: selected ? FontWeight.w600 : FontWeight.w500,
                      fontSize: 15,
                      color: context.jk.ink,
                    ),
                  ),
                ),
                if (date case final date?) ...[
                  const SizedBox(width: 8),
                  Flexible(
                    child: Text(
                      date,
                      textAlign: TextAlign.end,
                      style: Theme.of(context).textTheme.bodyMedium,
                    ),
                  ),
                ],
              ],
            ),
          ),
        ),
      ),
    ),
  );
}

/// Présente le suivi à une personne sans abonnement. Mène à l'écran Premium, qui ne contient ni prix ni lien d'achat.
class CandidacyPremiumView extends StatelessWidget {
  const CandidacyPremiumView({super.key, required this.onPremium});

  final VoidCallback onPremium;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return MessageView(
      icon: JkIcons.clipboardCheck,
      title: l10n.candidacyPremium,
      text: l10n.candidacyPremiumHint,
      actionLabel: l10n.candidacyPremiumMore,
      onAction: onPremium,
    );
  }
}
