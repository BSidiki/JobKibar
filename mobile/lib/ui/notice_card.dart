import 'package:material_ui/material_ui.dart';

import '../data/models.dart';
import '../l10n/app_localizations.dart';
import 'deadline_text.dart';
import 'formats.dart';

class NoticeCard extends StatelessWidget {
  const NoticeCard({
    super.key,
    required this.notice,
    required this.action,
    this.expired = false,
    this.onTap,
  });

  final NoticeSummary notice;

  /// Bouton en haut à droite.
  final Widget action;

  /// Remplace la date limite par la mention « Offre expirée ».
  final bool expired;
  final VoidCallback? onTap;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final theme = Theme.of(context);
    final muted = theme.textTheme.bodyMedium?.copyWith(
      color: theme.colorScheme.onSurfaceVariant,
    );
    final country = notice.country.name(l10n.localeName);
    final place = switch (notice.locality) {
      final locality? => '$locality, $country',
      null => country,
    };
    final type = notice.type;
    final translated = notice.isTranslatedInto(l10n.localeName)
        ? notice.translatedTitle
        : null;
    return Card(
      margin: EdgeInsets.zero,
      elevation: 0,
      color: theme.colorScheme.surface,
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(10),
        side: BorderSide(color: theme.colorScheme.outlineVariant),
      ),
      clipBehavior: Clip.antiAlias,
      child: InkWell(
        onTap: onTap,
        child: Padding(
          padding: const EdgeInsetsDirectional.fromSTEB(16, 6, 6, 16),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Row(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Expanded(
                    child: Padding(
                      padding: const EdgeInsets.only(top: 10),
                      child: Text(
                        translated?.title ?? notice.title,
                        maxLines: 3,
                        overflow: TextOverflow.ellipsis,
                        style: theme.textTheme.titleMedium?.copyWith(
                          fontWeight: FontWeight.w600,
                          height: 1.3,
                        ),
                      ),
                    ),
                  ),
                  action,
                ],
              ),
              if (translated != null) ...[
                const SizedBox(height: 2),
                Text(titleTranslatedLabel(l10n, notice.language), style: muted),
              ],
              const SizedBox(height: 4),
              Text(
                notice.organization.label,
                maxLines: 2,
                overflow: TextOverflow.ellipsis,
                style: theme.textTheme.bodyMedium,
              ),
              const SizedBox(height: 4),
              Text(
                type == null
                    ? place
                    : '$place · ${noticeTypeLabel(l10n, type)}',
                style: muted,
              ),
              const SizedBox(height: 10),
              if (expired)
                Text(
                  l10n.favoriteExpired,
                  style: muted?.copyWith(fontWeight: FontWeight.w600),
                )
              else
                DeadlineText(notice.deadline),
            ],
          ),
        ),
      ),
    );
  }
}
