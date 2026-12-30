import 'models.dart';
import 'saved_search.dart';

enum NotificationKind {
  newNotice('NOUVELLE_OFFRE'),
  newNotices('NOUVELLES_OFFRES'),
  deadline('DATE_LIMITE'),
  toSend('CANDIDATURE_A_ENVOYER'),
  interviewSoon('ENTRETIEN_PROCHE'),
  corrected('OFFRE_CORRIGEE'),
  documentsChanged('DOSSIER_MODIFIE'),
  premiumActive('PREMIUM_ACTIF'),
  premiumEnding('PREMIUM_BIENTOT_FINI'),
  premiumEnded('PREMIUM_FINI'),
  depositRefused('DEPOT_REFUSE'),
  verifyEmail('ADRESSE_A_VERIFIER');

  const NotificationKind(this.code);

  final String code;

  static NotificationKind? fromCode(Object? code) =>
      values.where((kind) => kind.code == code).firstOrNull;
}

/// Notification d'un candidat. Seules les valeurs utiles à sa sorte sont présentes.
class CandidateNotification {
  CandidateNotification.fromJson(this.kind, Json json)
    : at = DateTime.parse(json['at'] as String).toLocal(),
      unseen = json['unseen'] as bool,
      notice = switch (json['notice']) {
        final Json value => NoticeSummary.fromJson(value),
        _ => null,
      },
      count = json['count'] as int? ?? 0,
      search = switch (json['search']) {
        final Json value => SavedSearch.fromJson(value),
        _ => null,
      },
      organization = switch (json['organization']) {
        final Json value => Organization.fromJson(value),
        _ => null,
      },
      premiumUntil = switch (json['premiumUntil']) {
        final String value => DateTime.parse(value).toLocal(),
        _ => null,
      },
      application = switch (json['application']) {
        final Json value => TrackedApplication.fromJson(value),
        _ => null,
      };

  final NotificationKind kind;
  final DateTime at;

  /// Arrivée depuis la dernière ouverture des notifications.
  final bool unseen;
  final NoticeSummary? notice;

  /// Nombre d'avis réunis, pour une recherche ou un organisme suivi.
  final int count;
  final SavedSearch? search;
  final Organization? organization;
  final DateTime? premiumUntil;

  /// Candidature à envoyer ou entretien à venir.
  final TrackedApplication? application;
}

/// Candidature citée par un rappel.
class TrackedApplication {
  TrackedApplication.fromJson(Json json)
    : noticeId = json['noticeId'] as String,
      title = json['title'] as String,
      organizationName = json['organizationName'] as String,
      deadline = _date(json['deadline']),
      interviewOn = _date(json['interviewOn']),
      interviewTime = json['interviewTime'] as String?;

  final String noticeId;
  final String title;
  final String organizationName;
  final DateTime? deadline;
  final DateTime? interviewOn;

  /// « 09:30 », si elle est connue.
  final String? interviewTime;

  static DateTime? _date(Object? json) =>
      json == null ? null : DateTime.parse(json as String);
}

class CandidateNotifications {
  CandidateNotifications.fromJson(Json json)
    : unseen = json['unseen'] as int,
      all = [
        for (final item in json['notifications'] as List)
          // Une sorte ajoutée plus tard au serveur est ignorée.
          if (NotificationKind.fromCode((item as Json)['type'])
              case final kind?)
            CandidateNotification.fromJson(kind, item),
      ];

  final int unseen;

  /// Les plus récentes d'abord.
  final List<CandidateNotification> all;
}

/// Rythme des e-mails d'alerte.
enum AlertFrequency {
  /// Aussi souvent que l'abonnement le permet : chaque jour sans Premium.
  immediate('IMMEDIATE'),
  daily('QUOTIDIENNE'),
  weekly('HEBDOMADAIRE');

  const AlertFrequency(this.code);

  final String code;
}

/// Préférences de notification.
class NotificationSettings {
  const NotificationSettings({
    required this.deadlineReminders,
    required this.noticeUpdates,
    this.mutedTypes = const {},
    this.frequency = AlertFrequency.immediate,
  });

  NotificationSettings.fromJson(Json json)
    : deadlineReminders = json['deadlineReminders'] as bool,
      noticeUpdates = json['noticeUpdates'] as bool,
      mutedTypes = {
        for (final code in json['mutedTypes'] as List)
          ?NoticeType.fromCode(code as String),
      },
      frequency = AlertFrequency.values.firstWhere(
        (frequency) => frequency.code == json['frequency'],
        orElse: () => AlertFrequency.immediate,
      );

  /// Rappels et mises à jour des avis favoris.
  final bool deadlineReminders;
  final bool noticeUpdates;

  /// Sortes d'offres dont les nouveautés ne sont pas annoncées.
  final Set<NoticeType> mutedTypes;
  final AlertFrequency frequency;

  Json toJson() => {
    'deadlineReminders': deadlineReminders,
    'noticeUpdates': noticeUpdates,
    'mutedTypes': [for (final type in mutedTypes) type.code],
    'frequency': frequency.code,
  };
}
