import 'package:intl/intl.dart';

import '../data/candidacy.dart';
import '../data/models.dart';
import '../data/notice_query.dart';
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
      NoticeType.bourse => l10n.typeBourse,
      NoticeType.formation => l10n.typeFormation,
    };

String sortLabel(AppLocalizations l10n, NoticeSort sort) => switch (sort) {
  NoticeSort.recent => l10n.sortRecent,
  NoticeSort.deadline => l10n.sortDeadline,
  NoticeSort.relevance => l10n.sortRelevance,
};

String candidacyStatusLabel(AppLocalizations l10n, CandidacyStatus status) =>
    switch (status) {
      CandidacyStatus.toSend => l10n.candidacyToSend,
      CandidacyStatus.sent => l10n.candidacySent,
      CandidacyStatus.interview => l10n.candidacyInterview,
      CandidacyStatus.accepted => l10n.candidacyAccepted,
      CandidacyStatus.refused => l10n.candidacyRefused,
    };

String replyKindLabel(AppLocalizations l10n, ReplyKind kind) => switch (kind) {
  ReplyKind.received => l10n.replyAcknowledged,
  ReplyKind.documents => l10n.replyDocuments,
  ReplyKind.invitation => l10n.replyInvitation,
  ReplyKind.accepted => l10n.replyAccepted,
  ReplyKind.refused => l10n.replyRefused,
  ReplyKind.other => l10n.replyOther,
};

/// Heure « 09:30 » de l'API, écrite selon la langue.
String formatTime(AppLocalizations l10n, String time) =>
    DateFormat.jm(l10n.localeName).format(DateTime.parse('2000-01-01 $time'));

/// Jour, et heure si elle est connue.
String formatDateTime(AppLocalizations l10n, DateTime date, String? time) =>
    time == null
    ? formatDate(l10n, date)
    : l10n.candidacyDateTime(formatDate(l10n, date), formatTime(l10n, time));

String sectorLabel(AppLocalizations l10n, OrganizationSector sector) =>
    switch (sector) {
      OrganizationSector.administration => l10n.sectorAdministration,
      OrganizationSector.publicCompany => l10n.sectorPublicCompany,
      OrganizationSector.privateCompany => l10n.sectorPrivateCompany,
      OrganizationSector.ngo => l10n.sectorNgo,
      OrganizationSector.international => l10n.sectorInternational,
    };

/// Nom d'un niveau choisi dans les filtres ; un texte libre enregistré auparavant reste tel quel.
String levelLabel(AppLocalizations l10n, String level) =>
    switch (EducationLevel.fromCode(level)) {
      EducationLevel.cep => l10n.levelCep,
      EducationLevel.bepc => l10n.levelBepc,
      EducationLevel.capBep => l10n.levelCapBep,
      EducationLevel.bac => l10n.levelBac,
      EducationLevel.bac2 => l10n.levelBac2,
      EducationLevel.licence => l10n.levelLicence,
      EducationLevel.master => l10n.levelMaster,
      EducationLevel.doctorat => l10n.levelDoctorat,
      null => level,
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

/// Vrai pendant les sept derniers jours, le dernier compris.
bool isUrgent(DateTime? deadline, [DateTime? now]) {
  if (deadline == null) return false;
  final days = daysLeft(deadline, now ?? DateTime.now());
  return days >= 0 && days <= 7;
}

/// Date limite en toutes lettres, avec les jours restants quand elle approche.
String deadlineSentence(
  AppLocalizations l10n,
  DateTime? deadline, [
  DateTime? now,
]) {
  if (deadline == null) return l10n.deadlineUnknown;
  final date = formatDate(l10n, deadline);
  if (!isUrgent(deadline, now)) return l10n.deadlineOn(date);
  final days = daysLeft(deadline, now ?? DateTime.now());
  return days == 0 ? l10n.deadlineToday : l10n.deadlineInDays(days, date);
}

/// Date limite de l'avis d'une candidature, ou `null` s'il n'en a pas.
String? candidacyDeadline(AppLocalizations l10n, Candidacy candidacy) =>
    switch (candidacy.deadline) {
      null => null,
      final deadline when daysLeft(deadline, DateTime.now()) < 0 =>
        l10n.candidacyDeadlinePassed(formatDate(l10n, deadline)),
      final deadline => deadlineSentence(l10n, deadline),
    };

/// Temps écoulé : minutes, heures, hier, jours, puis la date au-delà d'une semaine.
String elapsedLabel(AppLocalizations l10n, DateTime at, DateTime now) {
  final elapsed = now.difference(at);
  if (elapsed.inMinutes < 1) return l10n.timeNow;
  if (elapsed.inHours < 1) return l10n.timeMinutes(elapsed.inMinutes);
  final days = DateTime.utc(
    now.year,
    now.month,
    now.day,
  ).difference(DateTime.utc(at.year, at.month, at.day)).inDays;
  if (days == 0) return l10n.timeHours(elapsed.inHours);
  if (days == 1) return l10n.timeYesterday;
  return days <= 7 ? l10n.timeDays(days) : formatDate(l10n, at);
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
