import 'package:material_ui/material_ui.dart';

import '../data/api_client.dart';
import '../data/models.dart';
import '../l10n/app_localizations.dart';
import 'formats.dart';
import 'message_view.dart';

/// Signalement d'une information incorrecte. Se ferme avec `true` une fois envoyé.
class ReportPage extends StatefulWidget {
  const ReportPage({super.key, required this.api, required this.noticeId});

  final ApiClient api;
  final String noticeId;

  @override
  State<ReportPage> createState() => _ReportPageState();
}

class _ReportPageState extends State<ReportPage> {
  final _message = TextEditingController();
  ReportReason? _reason;
  bool _submitted = false;
  bool _sending = false;
  ApiFailure? _failure;

  bool get _messageMissing =>
      _reason == ReportReason.other && _message.text.trim().isEmpty;

  @override
  void dispose() {
    _message.dispose();
    super.dispose();
  }

  Future<void> _send() async {
    final reason = _reason;
    setState(() {
      _submitted = true;
      _failure = null;
    });
    if (reason == null || _messageMissing || _sending) return;
    setState(() => _sending = true);
    try {
      await widget.api.report(widget.noticeId, reason, _message.text.trim());
      if (mounted) Navigator.of(context).pop(true);
    } on ApiException catch (error) {
      if (mounted) {
        setState(() {
          _sending = false;
          _failure = error.failure;
        });
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final theme = Theme.of(context);
    final error = _errorText(l10n);
    return Scaffold(
      appBar: AppBar(title: Text(l10n.reportTitle)),
      body: SafeArea(
        // Une liste paresseuse retirerait la saisie de l'écran pendant l'ouverture du clavier.
        child: SingleChildScrollView(
          padding: const EdgeInsets.all(16),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Text(l10n.reportIntro, style: theme.textTheme.bodyLarge),
              const SizedBox(height: 20),
              Semantics(
                header: true,
                child: Text(
                  l10n.reportReasonLabel,
                  style: theme.textTheme.titleMedium,
                ),
              ),
              RadioGroup<ReportReason>(
                groupValue: _reason,
                onChanged: (reason) => setState(() => _reason = reason),
                child: Column(
                  children: [
                    for (final reason in ReportReason.values)
                      RadioListTile<ReportReason>(
                        contentPadding: EdgeInsets.zero,
                        value: reason,
                        title: Text(reportReasonLabel(l10n, reason)),
                      ),
                  ],
                ),
              ),
              const SizedBox(height: 12),
              TextField(
                controller: _message,
                maxLength: 1000,
                minLines: 3,
                maxLines: 8,
                textCapitalization: TextCapitalization.sentences,
                onChanged: (_) => setState(() {}),
                decoration: InputDecoration(
                  labelText: _reason == ReportReason.other
                      ? l10n.reportMessageLabel
                      : l10n.reportMessageOptional,
                  alignLabelWithHint: true,
                  helperText: l10n.reportPrivacy,
                  helperMaxLines: 4,
                ),
              ),
              const SizedBox(height: 16),
              if (error != null)
                Semantics(
                  liveRegion: true,
                  child: Padding(
                    padding: const EdgeInsets.only(bottom: 12),
                    child: Text(
                      error,
                      style: theme.textTheme.bodyMedium?.copyWith(
                        color: theme.colorScheme.error,
                      ),
                    ),
                  ),
                ),
              FilledButton(
                onPressed: _sending ? null : _send,
                child: _sending
                    ? const SizedBox.square(
                        dimension: 20,
                        child: CircularProgressIndicator(strokeWidth: 2),
                      )
                    : Text(l10n.reportSend),
              ),
            ],
          ),
        ),
      ),
    );
  }

  String? _errorText(AppLocalizations l10n) {
    if (_failure case final failure?) {
      return failure == ApiFailure.conflict
          ? l10n.reportAlreadyKnown
          : failureText(l10n, failure);
    }
    if (!_submitted) return null;
    if (_reason == null) return l10n.reportReasonMissing;
    return _messageMissing ? l10n.reportMessageMissing : null;
  }
}
