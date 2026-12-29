import 'package:material_ui/material_ui.dart';

import '../data/models.dart';
import '../l10n/app_localizations.dart';
import 'brand/flag.dart';
import 'brand/icons.dart';
import 'formats.dart';
import 'theme.dart';

/// Avis dans une liste : drapeau, titre, organisme, date limite et pays.
class NoticeCard extends StatelessWidget {
  const NoticeCard({
    super.key,
    required this.notice,
    this.action,
    this.compact = false,
    this.expired = false,
    this.onTap,
  });

  final NoticeSummary notice;

  /// Bouton en haut à droite.
  final Widget? action;

  /// Sans date ni pays, pour l'accueil.
  final bool compact;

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
        padding: EdgeInsetsDirectional.fromSTEB(20, compact ? 9 : 16, 8, 13),
        child: Row(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Padding(
              padding: const EdgeInsets.only(top: 6),
              child: CountryFlag.round(notice.country.code, size: 46),
            ),
            const SizedBox(width: 18),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    translated?.title ?? notice.title,
                    maxLines: compact ? 2 : 3,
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
                      color: JobKibarColors.text,
                    ),
                  ),
                  if (!compact) ...[
                    const SizedBox(height: 9),
                    _buildFooter(l10n),
                  ],
                ],
              ),
            ),
            ?action,
          ],
        ),
      ),
    );
  }

  Widget _buildFooter(AppLocalizations l10n) => Wrap(
    spacing: 34,
    runSpacing: 6,
    children: [
      if (expired)
        _Mark(
          icon: JkIcons.calendar,
          text: l10n.favoriteExpired,
          color: JobKibarColors.muted,
        )
      else
        DeadlineMark(notice.deadline),
      _Mark(
        icon: JkIcons.mapPin,
        text: notice.country.code,
        label: notice.country.name(l10n.localeName),
      ),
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
    return _Mark(
      icon: JkIcons.calendar,
      text: deadline == null ? l10n.deadlineNone : formatDate(l10n, deadline),
      label: deadlineSentence(l10n, deadline, now),
      color: isUrgent(deadline, now) ? JobKibarColors.red : JobKibarColors.ink,
    );
  }
}

class _Mark extends StatelessWidget {
  const _Mark({
    required this.icon,
    required this.text,
    this.label,
    this.color = JobKibarColors.ink,
  });

  final JkIconData icon;
  final String text;

  /// Ce qu'annonce un lecteur d'écran.
  final String? label;
  final Color color;

  @override
  Widget build(BuildContext context) => Row(
    mainAxisSize: MainAxisSize.min,
    children: [
      JkIcon(icon, size: 21, color: color),
      const SizedBox(width: 9),
      Flexible(
        child: Text(
          text,
          semanticsLabel: label,
          style: TextStyle(
            fontSize: 15,
            color: color,
            fontWeight: color == JobKibarColors.red ? FontWeight.w600 : null,
          ),
        ),
      ),
    ],
  );
}
