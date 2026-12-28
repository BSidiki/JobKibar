import 'package:intl/intl.dart';

import '../data/models.dart';
import '../l10n/app_localizations.dart';

String formatDate(AppLocalizations l10n, DateTime date) =>
    DateFormat.yMMMd(l10n.localeName).format(date);

String noticeTypeLabel(AppLocalizations l10n, NoticeType type) =>
    switch (type) {
      NoticeType.cdi => l10n.typeCdi,
      NoticeType.cdd => l10n.typeCdd,
      NoticeType.stage => l10n.typeStage,
      NoticeType.concours => l10n.typeConcours,
      NoticeType.consultance => l10n.typeConsultance,
    };

/// Jours restants avant la date limite, incluse et comptée en UTC comme sur le serveur.
int daysLeft(DateTime deadline, DateTime now) {
  final today = now.toUtc();
  return DateTime.utc(
    deadline.year,
    deadline.month,
    deadline.day,
  ).difference(DateTime.utc(today.year, today.month, today.day)).inDays;
}
