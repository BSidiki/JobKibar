import 'models.dart';

/// Étape d'une candidature, dans l'ordre où elles se suivent.
enum CandidacyStatus {
  toSend('A_ENVOYER'),
  sent('ENVOYEE'),
  interview('ENTRETIEN'),
  accepted('ACCEPTEE'),
  refused('REFUSEE');

  const CandidacyStatus(this.code);

  final String code;

  /// Vrai une fois la réponse connue.
  bool get closed => this == accepted || this == refused;

  static CandidacyStatus? fromCode(Object? code) =>
      values.where((status) => status.code == code).firstOrNull;
}

/// Nature d'un message reçu de l'organisme.
enum ReplyKind {
  received('ACCUSE_RECEPTION'),
  documents('DEMANDE_PIECES'),
  invitation('CONVOCATION'),
  accepted('ACCEPTATION'),
  refused('REFUS'),
  other('AUTRE');

  const ReplyKind(this.code);

  final String code;

  /// Étape à laquelle ce message fait passer, s'il en change.
  CandidacyStatus? get step => switch (this) {
    invitation => CandidacyStatus.interview,
    accepted => CandidacyStatus.accepted,
    refused => CandidacyStatus.refused,
    received || documents || other => null,
  };

  /// Une sorte ajoutée plus tard au serveur se lit comme « Autre ».
  static ReplyKind fromCode(Object? code) =>
      values.firstWhere((kind) => kind.code == code, orElse: () => other);
}

/// Message reçu de l'organisme et noté par la personne.
class CandidacyReply {
  const CandidacyReply(this.kind, this.receivedOn, this.message);

  CandidacyReply.fromJson(Json json)
    : kind = ReplyKind.fromCode(json['kind']),
      receivedOn = DateTime.parse(json['receivedOn'] as String),
      message = json['message'] as String? ?? '';

  /// Nombre de messages acceptés par le serveur pour une candidature.
  static const maxCount = 20;

  final ReplyKind kind;
  final DateTime receivedOn;
  final String message;

  Json toJson() => {
    'kind': kind.code,
    'receivedOn': calendarDay(receivedOn),
    'message': message,
  };
}

/// Un jour du calendrier, sans heure ni fuseau.
String calendarDay(DateTime day) => DateTime.utc(
  day.year,
  day.month,
  day.day,
).toIso8601String().substring(0, 10);

/// Candidature suivie. Le titre et l'organisme restent lisibles quand l'avis n'est plus public.
class Candidacy {
  Candidacy.fromJson(this.status, Json json)
    : noticeId = json['noticeId'] as String,
      title = json['title'] as String,
      organizationName = json['organizationName'] as String,
      open = json['open'] as bool,
      deadline = _date(json['deadline']),
      categoryCode = json['categoryCode'] as String?,
      sentOn = _date(json['sentOn']),
      interviewOn = _date(json['interviewOn']),
      interviewTime = json['interviewTime'] as String?,
      interviewPlace = json['interviewPlace'] as String? ?? '',
      answeredOn = _date(json['answeredOn']),
      replies = [
        for (final reply in json['replies'] as List? ?? const [])
          CandidacyReply.fromJson(reply as Json),
      ],
      note = json['note'] as String? ?? '';

  final String noticeId;
  final String title;
  final String organizationName;

  /// Vrai si la fiche de l'avis s'ouvre encore.
  final bool open;

  /// Date limite de l'avis, même passée ; `null` s'il n'en a pas ou s'il a été retiré.
  final DateTime? deadline;

  /// Catégorie de l'avis, pour proposer la fiche d'entretien de ce métier.
  final String? categoryCode;
  final CandidacyStatus status;
  final DateTime? sentOn;
  final DateTime? interviewOn;

  /// Heure de l'entretien, « 09:30 ».
  final String? interviewTime;

  /// Adresse, numéro ou lien de l'entretien.
  final String interviewPlace;
  final DateTime? answeredOn;
  final String note;

  /// Du plus ancien au plus récent.
  final List<CandidacyReply> replies;

  /// Prochain jour à ne pas manquer : date limite d'une candidature à envoyer, ou entretien.
  DateTime? get nextDate => switch (status) {
    CandidacyStatus.toSend => deadline,
    CandidacyStatus.interview => interviewOn,
    _ => null,
  };

  /// Jour où cette étape a été franchie, s'il est connu.
  DateTime? dateOf(CandidacyStatus step) => switch (step) {
    CandidacyStatus.toSend => null,
    CandidacyStatus.sent => sentOn,
    CandidacyStatus.interview => interviewOn,
    CandidacyStatus.accepted ||
    CandidacyStatus.refused => step == status ? answeredOn : null,
  };

  static DateTime? _date(Object? json) =>
      json == null ? null : DateTime.parse(json as String);
}

class Candidacies {
  Candidacies.fromJson(Json json)
    : editable = json['editable'] as bool,
      all = [
        for (final item in json['applications'] as List)
          // Une étape ajoutée plus tard au serveur est ignorée par cette version.
          if (CandidacyStatus.fromCode((item as Json)['status'])
              case final status?)
            Candidacy.fromJson(status, item),
      ];

  /// Vrai pour un abonné Premium. Sinon, le suivi existant se lit et s'efface seulement.
  final bool editable;
  final List<Candidacy> all;

  Candidacy? of(String noticeId) =>
      all.where((candidacy) => candidacy.noticeId == noticeId).firstOrNull;
}
