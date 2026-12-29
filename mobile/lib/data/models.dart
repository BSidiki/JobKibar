typedef Json = Map<String, dynamic>;

/// Pays ou catégorie, nommé dans les deux langues.
class Reference {
  const Reference({
    required this.code,
    required this.nameFr,
    required this.nameEn,
  });

  Reference.fromJson(Json json)
    : code = json['code'] as String,
      nameFr = json['nameFr'] as String,
      nameEn = json['nameEn'] as String;

  final String code;
  final String nameFr;
  final String nameEn;

  String name(String languageCode) => languageCode == 'en' ? nameEn : nameFr;
}

class Organization {
  const Organization({required this.id, required this.name, this.acronym});

  Organization.fromJson(Json json)
    : id = json['id'] as String,
      name = json['name'] as String,
      acronym = json['acronym'] as String?;

  final String id;
  final String name;
  final String? acronym;

  String get label => acronym == null ? name : '$name ($acronym)';
}

enum NoticeType {
  cdi('CDI'),
  cdd('CDD'),
  stage('STAGE'),
  concours('CONCOURS'),
  consultance('CONSULTANCE'),
  bourse('BOURSE'),
  formation('FORMATION');

  const NoticeType(this.code);

  final String code;

  /// Types réunis sous « Emplois ».
  static const jobs = {cdi, cdd};

  /// Types réunis sous « Autres ».
  static const others = {consultance};

  /// Un type ajouté plus tard au serveur est ignoré par une ancienne version de l'application.
  static NoticeType? fromCode(Object? code) =>
      values.where((type) => type.code == code).firstOrNull;
}

/// Secteur d'activité de l'organisme.
enum OrganizationSector {
  administration('ADMINISTRATION'),
  publicCompany('ENTREPRISE_PUBLIQUE'),
  privateCompany('ENTREPRISE_PRIVEE'),
  ngo('ONG'),
  international('ORGANISATION_INTERNATIONALE');

  const OrganizationSector(this.code);

  final String code;

  static OrganizationSector? fromCode(Object? code) =>
      values.where((sector) => sector.code == code).firstOrNull;
}

/// Niveaux proposés pour filtrer. Le serveur les reconnaît sous leurs écritures courantes ; le niveau d'un avis reste
/// le texte de sa source.
enum EducationLevel {
  cep('CEP'),
  bepc('BEPC'),
  capBep('CAP_BEP'),
  bac('BAC'),
  bac2('BAC2'),
  licence('LICENCE'),
  master('MASTER'),
  doctorat('DOCTORAT');

  const EducationLevel(this.code);

  final String code;

  static EducationLevel? fromCode(String code) =>
      values.where((level) => level.code == code).firstOrNull;
}

/// Ce qui est incorrect dans un avis, selon le visiteur.
enum ReportReason {
  deadline('DATE_LIMITE'),
  link('LIEN'),
  details('CONTENU'),
  closed('OFFRE_CLOSE'),
  fraud('FRAUDE'),

  /// Le serveur exige des précisions.
  other('AUTRE');

  const ReportReason(this.code);

  final String code;
}

enum DocumentKind {
  original('AVIS_ORIGINAL'),
  attachment('PIECE_JOINTE');

  const DocumentKind(this.code);

  final String code;
}

/// PDF d'origine joint à un avis.
class NoticeDocument {
  NoticeDocument.fromJson(Json json)
    : id = json['id'] as String,
      // Une sorte ajoutée plus tard au serveur reste lisible.
      kind = json['kind'] == DocumentKind.original.code
          ? DocumentKind.original
          : DocumentKind.attachment,
      fileName = json['fileName'] as String,
      size = json['size'] as int;

  final String id;
  final DocumentKind kind;
  final String fileName;

  /// En octets.
  final int size;
}

/// Titre d'un avis traduit et relu par JobKibar.
class TranslatedTitle {
  TranslatedTitle.fromJson(Json json)
    : language = json['language'] as String,
      title = json['title'] as String;

  /// FR ou EN.
  final String language;
  final String title;
}

class NoticeTranslation extends TranslatedTitle {
  NoticeTranslation.fromJson(super.json)
    : description = json['description'] as String,
      super.fromJson();

  final String description;
}

/// Avis dans une liste. Une valeur nulle signifie « non communiqué par la source ».
class NoticeSummary {
  NoticeSummary.fromJson(Json json)
    : id = json['id'] as String,
      title = json['title'] as String,
      language = json['language'] as String,
      organization = Organization.fromJson(json['organization'] as Json),
      country = Reference.fromJson(json['country'] as Json),
      category = Reference.fromJson(json['category'] as Json),
      type = NoticeType.fromCode(json['type']),
      locality = json['locality'] as String?,
      educationLevel = json['educationLevel'] as String?,
      positionCount = json['positionCount'] as int?,
      publicationDate = DateTime.parse(json['publicationDate'] as String),
      deadline = switch (json['deadline']) {
        final String value => DateTime.parse(value),
        _ => null,
      },
      translatedTitle = switch (json['translation']) {
        final Json value => TranslatedTitle.fromJson(value),
        _ => null,
      };

  final String id;
  final String title;

  /// Langue du texte original : FR ou EN.
  final String language;
  final Organization organization;
  final Reference country;
  final Reference category;
  final NoticeType? type;
  final String? locality;
  final String? educationLevel;
  final int? positionCount;
  final DateTime publicationDate;
  final DateTime? deadline;

  /// S'ajoute au titre original, sans le remplacer.
  final TranslatedTitle? translatedTitle;

  /// Vrai si une traduction existe dans cette langue (fr ou en).
  bool isTranslatedInto(String languageCode) =>
      translatedTitle?.language.toLowerCase() == languageCode;
}

class NoticeDetail extends NoticeSummary {
  NoticeDetail.fromJson(super.json)
    : description = json['description'] as String,
      sourceName = json['sourceName'] as String,
      sourceUrl = json['sourceUrl'] as String,
      applicationUrl = json['applicationUrl'] as String?,
      // Absents d'un serveur plus ancien que l'application.
      documents = [
        for (final item in json['documents'] as List? ?? const [])
          NoticeDocument.fromJson(item as Json),
      ],
      translation = switch (json['translation']) {
        final Json value => NoticeTranslation.fromJson(value),
        _ => null,
      },
      super.fromJson();

  final String description;
  final String sourceName;
  final String sourceUrl;
  final String? applicationUrl;
  final List<NoticeDocument> documents;
  final NoticeTranslation? translation;
}

/// Avis favori. [notice] est absent si l'avis a été retiré.
class Favorite {
  Favorite.fromJson(Json json)
    : noticeId = json['noticeId'] as String,
      open = json['availability'] == 'OUVERT',
      notice = switch (json['notice']) {
        final Json value => NoticeSummary.fromJson(value),
        _ => null,
      };

  final String noticeId;

  /// Faux si l'avis a expiré ou a été retiré : sa fiche ne s'ouvre plus.
  final bool open;
  final NoticeSummary? notice;
}

/// Organisme suivi par un candidat.
class FollowedOrganization {
  FollowedOrganization.fromJson(Json json)
    : organization = Organization.fromJson(json['organization'] as Json),
      country = switch (json['country']) {
        final Json value => Reference.fromJson(value),
        _ => null,
      },
      sector = OrganizationSector.fromCode(json['sector']),
      openNotices = json['openNotices'] as int;

  final Organization organization;

  /// Absent pour un organisme régional ou international.
  final Reference? country;
  final OrganizationSector? sector;

  /// Nombre d'avis encore ouverts.
  final int openNotices;
}

/// Identifiants de tout ce qu'un candidat garde.
class FavoriteIds {
  FavoriteIds.fromJson(Json json)
    : notices = _ids(json['noticeIds']),
      organizations = _ids(json['organizationIds']);

  final Set<String> notices;
  final Set<String> organizations;

  static Set<String> _ids(Object? json) => {
    for (final id in json as List) id as String,
  };
}

/// Jetons remis à la connexion et à chaque renouvellement.
class SessionTokens {
  SessionTokens.fromJson(Json json)
    : accessToken = json['accessToken'] as String,
      refreshToken = json['refreshToken'] as String,
      lifetime = Duration(seconds: json['expiresIn'] as int),
      email = (json['user'] as Json)['email'] as String,
      name = (json['user'] as Json)['fullName'] as String?,
      phone = (json['user'] as Json)['phone'] as String?,
      emailVerified = (json['user'] as Json)['emailVerified'] as bool? ?? false;

  final String accessToken;
  final String refreshToken;

  /// Durée du jeton d'accès.
  final Duration lifetime;
  final String email;

  /// Nom et prénoms, si la personne les a donnés.
  final String? name;

  /// Numéro international, si la personne l'a donné.
  final String? phone;
  final bool emailVerified;
}

class PageOf<T> {
  const PageOf({
    required this.content,
    required this.page,
    required this.totalElements,
    required this.totalPages,
  });

  PageOf.fromJson(Json json, T Function(Json) parse)
    : content = [
        for (final item in json['content'] as List) parse(item as Json),
      ],
      page = json['page'] as int,
      totalElements = json['totalElements'] as int,
      totalPages = json['totalPages'] as int;

  final List<T> content;
  final int page;
  final int totalElements;
  final int totalPages;

  bool get hasNext => page + 1 < totalPages;
}
