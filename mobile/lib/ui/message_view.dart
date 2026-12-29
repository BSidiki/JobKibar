import 'package:material_ui/material_ui.dart';

import '../data/api_client.dart';
import '../l10n/app_localizations.dart';

/// Message centré : erreur, liste vide, configuration absente.
class MessageView extends StatelessWidget {
  const MessageView({
    super.key,
    required this.icon,
    required this.text,
    this.title,
    this.actionLabel,
    this.onAction,
  });

  final IconData icon;
  final String? title;
  final String text;
  final String? actionLabel;
  final VoidCallback? onAction;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Center(
      child: SingleChildScrollView(
        padding: const EdgeInsets.all(32),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Icon(icon, size: 40, color: theme.colorScheme.onSurfaceVariant),
            const SizedBox(height: 16),
            if (title case final title?) ...[
              Text(
                title,
                style: theme.textTheme.titleMedium,
                textAlign: TextAlign.center,
              ),
              const SizedBox(height: 8),
            ],
            Text(
              text,
              style: theme.textTheme.bodyMedium,
              textAlign: TextAlign.center,
            ),
            if (actionLabel case final label?) ...[
              const SizedBox(height: 20),
              OutlinedButton(onPressed: onAction, child: Text(label)),
            ],
          ],
        ),
      ),
    );
  }
}

class FailureView extends StatelessWidget {
  const FailureView({super.key, required this.failure, required this.onRetry});

  final ApiFailure failure;
  final VoidCallback onRetry;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final gone = failure == ApiFailure.notFound;
    return MessageView(
      icon: switch (failure) {
        ApiFailure.offline => Icons.wifi_off,
        ApiFailure.notFound => Icons.event_busy,
        _ => Icons.error_outline,
      },
      text: failureText(l10n, failure),
      actionLabel: gone ? null : l10n.retry,
      onAction: onRetry,
    );
  }
}

String failureText(AppLocalizations l10n, ApiFailure failure) =>
    switch (failure) {
      ApiFailure.offline => l10n.errorOffline,
      ApiFailure.notFound => l10n.errorNotFound,
      ApiFailure.busy => l10n.errorBusy,
      ApiFailure.unauthorized => l10n.sessionExpired,
      // Les pages qui peuvent recevoir ces refus les expliquent elles-mêmes.
      ApiFailure.invalid ||
      ApiFailure.conflict ||
      ApiFailure.server => l10n.errorServer,
    };
