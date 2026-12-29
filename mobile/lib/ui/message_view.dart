import 'dart:async';

import 'package:material_ui/material_ui.dart';

import '../data/api_client.dart';
import '../l10n/app_localizations.dart';
import 'brand/icons.dart';
import 'theme.dart';

/// Message centré : erreur, liste vide, invitation à créer un compte.
class MessageView extends StatelessWidget {
  const MessageView({
    super.key,
    required this.icon,
    required this.text,
    this.title,
    this.actionLabel,
    this.onAction,
  });

  final JkIconData icon;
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
            Container(
              padding: const EdgeInsets.all(18),
              decoration: const BoxDecoration(
                color: JobKibarColors.primarySoft,
                shape: BoxShape.circle,
              ),
              child: JkIcon(icon, size: 34, color: JobKibarColors.primary),
            ),
            const SizedBox(height: 20),
            if (title case final title?) ...[
              Text(
                title,
                style: theme.textTheme.titleLarge,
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
              const SizedBox(height: 24),
              FilledButton(
                onPressed: onAction,
                child: Text(label, textAlign: TextAlign.center),
              ),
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
        ApiFailure.offline => JkIcons.offline,
        ApiFailure.notFound => JkIcons.calendar,
        _ => JkIcons.alert,
      },
      text: failureText(l10n, failure),
      actionLabel: gone ? null : l10n.retry,
      onAction: onRetry,
    );
  }
}

/// Échec signalé sans masquer ce qui est déjà affiché.
class InlineFailure extends StatelessWidget {
  const InlineFailure({
    super.key,
    required this.failure,
    required this.onRetry,
  });

  final ApiFailure failure;
  final VoidCallback onRetry;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return Padding(
      padding: const EdgeInsets.all(16),
      child: Column(
        children: [
          Text(failureText(l10n, failure), textAlign: TextAlign.center),
          TextButton(onPressed: onRetry, child: Text(l10n.retry)),
        ],
      ),
    );
  }
}

String failureText(AppLocalizations l10n, ApiFailure failure) =>
    switch (failure) {
      ApiFailure.offline => l10n.errorOffline,
      ApiFailure.notFound => l10n.errorNotFound,
      ApiFailure.busy => l10n.errorBusy,
      ApiFailure.unauthorized => l10n.sessionExpired,
      ApiFailure.premium => l10n.candidacyReadOnly,
      // Les pages qui peuvent recevoir ces refus les expliquent elles-mêmes.
      ApiFailure.invalid ||
      ApiFailure.conflict ||
      ApiFailure.server => l10n.errorServer,
    };

/// Première cause d'échec de deux lectures faites ensemble.
ApiFailure failureOf(ParallelWaitError<Object?, Object?> error) {
  final (first, second) = error.errors! as (AsyncError?, AsyncError?);
  final cause = (first ?? second)?.error;
  return cause is ApiException ? cause.failure : ApiFailure.server;
}
