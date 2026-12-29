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

String reportReasonLabel(AppLocalizations l10n, ReportReason reason) =>
    switch (reason) {
      ReportReason.deadline => l10n.reasonDeadline,
      ReportReason.link => l10n.reasonLink,
      ReportReason.details => l10n.reasonDetails,
      ReportReason.closed => l10n.reasonClosed,
      ReportReason.fraud => l10n.reasonFraud,
      ReportReason.other => l10n.reasonOther,
    };

String documentKindLabel(AppLocalizations l10n, DocumentKind kind) =>
    switch (kind) {
      DocumentKind.original => l10n.documentOriginal,
      DocumentKind.attachment => l10n.documentAttachment,
    };

String formatFileSize(AppLocalizations l10n, int bytes) {
  final kilobytes = bytes / 1024;
  return kilobytes < 1024
      ? l10n.sizeKilobytes('${kilobytes.ceil()}')
      : l10n.sizeMegabytes(
          NumberFormat('0.0', l10n.localeName).format(kilobytes / 1024),
        );
}

/// Jours restants avant la date limite, incluse et comptée en UTC comme sur le serveur.
int daysLeft(DateTime deadline, DateTime now) {
  final today = now.toUtc();
  return DateTime.utc(
    deadline.year,
    deadline.month,
    deadline.day,
  ).difference(DateTime.utc(today.year, today.month, today.day)).inDays;
}

/// Langue d'origine d'un titre affiché traduit.
String titleTranslatedLabel(AppLocalizations l10n, String originalLanguage) =>
    originalLanguage == 'EN'
    ? l10n.titleTranslatedFromEnglish
    : l10n.titleTranslatedFromFrench;

String originalLabel(AppLocalizations l10n, String originalLanguage) =>
    originalLanguage == 'EN' ? l10n.originalEnglish : l10n.originalFrench;

String translatedLabel(AppLocalizations l10n, String originalLanguage) =>
    originalLanguage == 'EN'
    ? l10n.translatedFromEnglish
    : l10n.translatedFromFrench;
