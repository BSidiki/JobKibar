import 'package:material_ui/material_ui.dart';

import '../data/candidacy.dart';
import '../l10n/app_localizations.dart';
import 'brand/icons.dart';
import 'choice_sheet.dart';
import 'formats.dart';
import 'theme.dart';

/// Message reçu de l'organisme, à ajouter ou à corriger. Se ferme avec le message, ou `null` si la personne renonce.
class CandidacyReplyPage extends StatefulWidget {
  const CandidacyReplyPage({super.key, this.reply});

  /// Message à corriger ; `null` pour en ajouter un.
  final CandidacyReply? reply;

  @override
  State<CandidacyReplyPage> createState() => _CandidacyReplyPageState();
}

class _CandidacyReplyPageState extends State<CandidacyReplyPage> {
  late final _message = TextEditingController(text: widget.reply?.message);
  late ReplyKind? _kind = widget.reply?.kind;
  late DateTime _date = widget.reply?.receivedOn ?? DateTime.now();

  @override
  void dispose() {
    _message.dispose();
    super.dispose();
  }

  Future<void> _pickKind() async {
    final l10n = AppLocalizations.of(context);
    final picked = await chooseOne(
      context,
      title: l10n.replyKind,
      choices: [
        for (final kind in ReplyKind.values) (kind, replyKindLabel(l10n, kind)),
      ],
      selected: _kind,
    );
    if (picked != null && mounted) setState(() => _kind = picked);
  }

  Future<void> _pickDate() async {
    final today = DateTime.now();
    final picked = await showDatePicker(
      context: context,
      initialDate: _date.isAfter(today) ? today : _date,
      firstDate: DateTime(2020),
      lastDate: today,
    );
    if (picked != null && mounted) setState(() => _date = picked);
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final kind = _kind;
    return Scaffold(
      appBar: AppBar(title: Text(l10n.reply)),
      body: SafeArea(
        child: ListView(
          padding: const EdgeInsets.fromLTRB(20, 12, 20, 28),
          children: [
            OutlinedButton.icon(
              onPressed: _pickKind,
              icon: JkIcon(JkIcons.mail, size: 22, color: context.jk.primary),
              label: Text(
                kind == null
                    ? l10n.replyKindChoose
                    : replyKindLabel(l10n, kind),
                textAlign: TextAlign.center,
              ),
            ),
            const SizedBox(height: 12),
            OutlinedButton.icon(
              onPressed: _pickDate,
              icon: JkIcon(
                JkIcons.calendar,
                size: 22,
                color: context.jk.primary,
              ),
              label: Text(
                l10n.replyReceivedOn(formatDate(l10n, _date)),
                textAlign: TextAlign.center,
              ),
            ),
            const SizedBox(height: 22),
            TextField(
              controller: _message,
              minLines: 4,
              maxLines: 10,
              maxLength: 1000,
              textCapitalization: TextCapitalization.sentences,
              decoration: InputDecoration(
                labelText: l10n.replyMessage,
                hintText: l10n.replyMessageHint,
                alignLabelWithHint: true,
              ),
            ),
            const SizedBox(height: 14),
            FilledButton(
              onPressed: kind == null
                  ? null
                  : () => Navigator.of(context)
                        .pop(CandidacyReply(kind, _date, _message.text.trim())),
              child: Text(l10n.validate),
            ),
          ],
        ),
      ),
    );
  }
}
