import 'package:material_ui/material_ui.dart';

import '../l10n/app_localizations.dart';
import 'formats.dart';

/// Date limite, mise en évidence pendant les sept derniers jours.
class DeadlineText extends StatelessWidget {
  const DeadlineText(this.deadline, {super.key, this.now});

  final DateTime? deadline;
  final DateTime? now;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final theme = Theme.of(context);
    final deadline = this.deadline;
    final days = deadline == null
        ? null
        : daysLeft(deadline, now ?? DateTime.now());
    final urgent = days != null && days >= 0 && days <= 7;
    final color = urgent
        ? theme.colorScheme.error
        : theme.colorScheme.onSurfaceVariant;
    final String text;
    if (deadline == null) {
      text = l10n.deadlineUnknown;
    } else if (days == 0) {
      text = l10n.deadlineToday;
    } else if (urgent) {
      text = l10n.deadlineInDays(days, formatDate(l10n, deadline));
    } else {
      text = l10n.deadlineOn(formatDate(l10n, deadline));
    }
    return Row(
      children: [
        Icon(Icons.event_outlined, size: 18, color: color),
        const SizedBox(width: 6),
        Expanded(
          child: Text(
            text,
            style: theme.textTheme.bodyMedium?.copyWith(
              color: color,
              fontWeight: urgent ? FontWeight.w600 : null,
            ),
          ),
        ),
      ],
    );
  }
}
