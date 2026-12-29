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

/// Candidature suivie. Le titre et l'organisme restent lisibles quand l'avis n'est plus public.
class Candidacy {
  Candidacy.fromJson(this.status, Json json)
    : noticeId = json['noticeId'] as String,
      title = json['title'] as String,
      organizationName = json['organizationName'] as String,
      open = json['open'] as bool,
      sentOn = _date(json['sentOn']),
      interviewOn = _date(json['interviewOn']),
      answeredOn = _date(json['answeredOn']),
      note = json['note'] as String? ?? '';

  final String noticeId;
  final String title;
  final String organizationName;

  /// Vrai si la fiche de l'avis s'ouvre encore.
  final bool open;
  final CandidacyStatus status;
  final DateTime? sentOn;
  final DateTime? interviewOn;
  final DateTime? answeredOn;
  final String note;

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
