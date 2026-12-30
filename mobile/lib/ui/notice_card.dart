import 'package:material_ui/material_ui.dart';

import '../data/models.dart';
import '../l10n/app_localizations.dart';
import 'brand/building.dart';
import 'brand/flag.dart';
import 'formats.dart';
import 'theme.dart';

/// Avis dans une liste : bâtiment, titre, organisme, pays et date limite.
class NoticeCard extends StatelessWidget {
  const NoticeCard({
    super.key,
    required this.notice,
    this.action,
    this.expired = false,
    this.onTap,
  });

  final NoticeSummary notice;

  /// Bouton en haut à droite.
  final Widget? action;

  /// Remplace la date limite par la mention « Offre expirée ».
  final bool expired;
  final VoidCallback? onTap;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final theme = Theme.of(context);
    final translated = notice.isTranslatedInto(l10n.localeName)
        ? notice.translatedTitle
        : null;
    return InkWell(
      onTap: onTap,
      child: Padding(
        padding: const EdgeInsetsDirectional.fromSTEB(18, 15, 8, 14),
        child: Row(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Padding(
              padding: const EdgeInsets.only(top: 5),
              child: BuildingIcon(organizationId: notice.organization.id),
            ),
            const SizedBox(width: 14),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    translated?.title ?? notice.title,
                    maxLines: 3,
                    overflow: TextOverflow.ellipsis,
                    style: theme.textTheme.titleMedium,
                  ),
                  if (translated != null)
                    Text(
                      titleTranslatedLabel(l10n, notice.language),
                      style: theme.textTheme.bodySmall,
                    ),
                  const SizedBox(height: 2),
                  Text(
                    notice.organization.label,
                    maxLines: 2,
                    overflow: TextOverflow.ellipsis,
                    style: theme.textTheme.bodyMedium?.copyWith(
                      fontSize: 14.5,
                      color: context.jk.text,
                    ),
                  ),
                  const SizedBox(height: 9),
                  _buildFooter(context, l10n),
                ],
              ),
            ),
            ?action,
          ],
        ),
      ),
    );
  }

  Widget _buildFooter(BuildContext context, AppLocalizations l10n) => Wrap(
    spacing: 14,
    runSpacing: 6,
    crossAxisAlignment: WrapCrossAlignment.center,
    children: [
      Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          CountryFlag(notice.country.code, width: 25, height: 17),
          const SizedBox(width: 9),
          Text(
            notice.country.code,
            semanticsLabel: notice.country.name(l10n.localeName),
            style: const TextStyle(fontSize: 15),
          ),
        ],
      ),
      if (expired)
        Text(
          l10n.favoriteExpired,
          style: TextStyle(fontSize: 15, color: context.jk.muted),
        )
      else
        DeadlineMark(notice.deadline),
    ],
  );
}

/// Date limite, en rouge pendant les sept derniers jours.
class DeadlineMark extends StatelessWidget {
  const DeadlineMark(this.deadline, {super.key, this.now});

  final DateTime? deadline;
  final DateTime? now;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final deadline = this.deadline;
    final urgent = isUrgent(deadline, now);
    return Text(
      deadline == null ? l10n.deadlineNone : formatDate(l10n, deadline),
      semanticsLabel: deadlineSentence(l10n, deadline, now),
      style: TextStyle(
        fontSize: 15,
        color: urgent ? context.jk.red : context.jk.ink,
        fontWeight: urgent ? FontWeight.w600 : null,
      ),
    );
  }
}
