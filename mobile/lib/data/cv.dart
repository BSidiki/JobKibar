import 'models.dart';

/// Longueurs permises, pour qu'aucun texte ne dépasse une page.
abstract final class CvLimits {
  static const line = 100;
  static const summary = 600;
  static const lines = 600;
  static const details = 1000;
}

/// Langues dans lesquelles un CV peut être écrit.
enum CvLanguage {
  fr,
  en;

  CvLanguage get other => this == fr ? en : fr;
}

/// Modèles de mise en page. Un modèle [premium] se regarde librement et s'enregistre avec un abonnement.
enum CvTemplate {
  simple,
  modern(premium: true),
  elegant(premium: true),
  banner(premium: true);

  const CvTemplate({this.premium = false});

  final bool premium;
}

/// Texte écrit par la personne, une fois par langue.
class CvText {
  CvText([this.fr = '', this.en = '']);

  CvText.fromJson(Object? json)
    : this(
        (json as Json?)?['fr'] as String? ?? '',
        json?['en'] as String? ?? '',
      );

  String fr;
  String en;

  String operator [](CvLanguage language) =>
      language == CvLanguage.fr ? fr : en;

  void operator []=(CvLanguage language, String text) {
    if (language == CvLanguage.fr) {
      fr = text;
    } else {
      en = text;
    }
  }

  bool get isEmpty => fr.trim().isEmpty && en.trim().isEmpty;

  /// Vrai si le texte n'existe que dans l'autre langue.
  bool lacks(CvLanguage language) => !isEmpty && this[language].trim().isEmpty;

  /// Texte dans cette langue, sinon dans l'autre.
  String of(CvLanguage language) =>
      this[lacks(language) ? language.other : language].trim();

  Json toJson() => {'fr': fr, 'en': en};
}

/// Année, avec le mois si la personne s'en souvient.
class CvDate implements Comparable<CvDate> {
  const CvDate(this.year, [this.month]);

  static CvDate? fromJson(Object? json) => switch (json) {
    {'year': final int year} => CvDate(year, json['month'] as int?),
    _ => null,
  };

  final int year;
  final int? month;

  @override
  int compareTo(CvDate other) => year != other.year
      ? year.compareTo(other.year)
      : (month ?? 0).compareTo(other.month ?? 0);

  /// Vrai si [other] vient sûrement avant : une même année sans mois ne dit rien.
  bool isAfter(CvDate other) =>
      year > other.year ||
      year == other.year &&
          month != null &&
          other.month != null &&
          month! > other.month!;

  Json toJson() => {'year': year, 'month': month};
}

/// Expérience ou formation.
class CvEntry {
  CvEntry();

  CvEntry.fromJson(Json json)
    : title = CvText.fromJson(json['title']),
      organization = json['organization'] as String? ?? '',
      place = json['place'] as String? ?? '',
      start = CvDate.fromJson(json['start']),
      end = CvDate.fromJson(json['end']),
      ongoing = json['ongoing'] as bool? ?? false,
      details = CvText.fromJson(json['details']);

  /// Poste ou diplôme.
  CvText title = CvText();

  /// Employeur ou établissement.
  String organization = '';
  String place = '';
  CvDate? start;
  CvDate? end;

  /// Vrai si le poste ou la formation continue ; [end] ne compte alors plus.
  bool ongoing = false;

  /// Une tâche ou un résultat par ligne.
  CvText details = CvText();

  bool get isEmpty =>
      title.isEmpty &&
      organization.trim().isEmpty &&
      place.trim().isEmpty &&
      start == null &&
      end == null &&
      details.isEmpty;

  bool get endsBeforeStart {
    final (start, end) = (this.start, this.end);
    return !ongoing && start != null && end != null && start.isAfter(end);
  }

  /// Du plus récent au plus ancien ; sans date, en dernier.
  static List<CvEntry> sorted(List<CvEntry> entries) {
    int compare(CvDate? a, CvDate? b) => switch ((a, b)) {
      (null, null) => 0,
      (null, _) => 1,
      (_, null) => -1,
      (final a?, final b?) => b.compareTo(a),
    };
    final indexed = entries.indexed.toList()
      ..sort((x, y) {
        final (i, a) = x;
        final (j, b) = y;
        if (a.ongoing != b.ongoing) return a.ongoing ? -1 : 1;
        final ends = a.ongoing
            ? 0
            : compare(a.end ?? a.start, b.end ?? b.start);
        if (ends != 0) return ends;
        final starts = compare(a.start, b.start);
        return starts != 0 ? starts : i.compareTo(j);
      });
    return [for (final (_, entry) in indexed) entry];
  }

  Json toJson() => {
    'title': title.toJson(),
    'organization': organization,
    'place': place,
    'start': start?.toJson(),
    'end': end?.toJson(),
    'ongoing': ongoing,
    'details': details.toJson(),
  };
}

enum SpokenLevel { basic, intermediate, fluent, native }

class CvSpoken {
  CvSpoken(this.name, [this.level = SpokenLevel.fluent]);

  CvSpoken.fromJson(Json json)
    : name = CvText.fromJson(json['name']),
      level =
          SpokenLevel.values.asNameMap()[json['level']] ?? SpokenLevel.fluent;

  /// Langues proposées, avec leur nom dans chaque langue du CV.
  static const common = [
    ('Français', 'French'),
    ('Anglais', 'English'),
    ('Mooré', 'Mooré'),
    ('Dioula', 'Dioula'),
    ('Fulfuldé', 'Fulfulde'),
    ('Bambara', 'Bambara'),
    ('Haoussa', 'Hausa'),
    ('Zarma', 'Zarma'),
    ('Tamasheq', 'Tamasheq'),
    ('Arabe', 'Arabic'),
  ];

  CvText name;
  SpokenLevel level;

  Json toJson() => {'name': name.toJson(), 'level': level.name};
}

/// CV saisi dans l'application. Modifié sur place par les pages, qui l'enregistrent après chaque changement.
class Cv {
  Cv({this.name = '', this.email = '', this.phone = ''});

  Cv.fromJson(Json json)
    : name = json['name'] as String? ?? '',
      email = json['email'] as String? ?? '',
      phone = json['phone'] as String? ?? '',
      address = json['address'] as String? ?? '',
      headline = CvText.fromJson(json['headline']),
      personal = CvText.fromJson(json['personal']),
      summary = CvText.fromJson(json['summary']),
      experiences = _list(json['experiences'], CvEntry.fromJson),
      educations = _list(json['educations'], CvEntry.fromJson),
      skills = CvText.fromJson(json['skills']),
      languages = _list(json['languages'], CvSpoken.fromJson),
      interests = CvText.fromJson(json['interests']),
      references = CvText.fromJson(json['references']),
      showPhoto = json['showPhoto'] as bool? ?? true,
      template =
          CvTemplate.values.asNameMap()[json['template']] ?? CvTemplate.simple,
      language =
          CvLanguage.values.asNameMap()[json['language']] ?? CvLanguage.fr;

  static List<T> _list<T>(Object? json, T Function(Json) parse) => [
    for (final item in json as List<Object?>? ?? const []) parse(item as Json),
  ];

  String name;
  String email;
  String phone;
  String address = '';

  /// Métier ou poste recherché, sous le nom.
  CvText headline = CvText();

  /// Nationalité, permis de conduire… : une information par ligne.
  CvText personal = CvText();
  CvText summary = CvText();
  List<CvEntry> experiences = [];
  List<CvEntry> educations = [];

  /// Une par ligne, comme [interests] et [references].
  CvText skills = CvText();
  List<CvSpoken> languages = [];
  CvText interests = CvText();
  CvText references = CvText();
  bool showPhoto = true;
  CvTemplate template = CvTemplate.simple;

  /// Langue choisie en dernier, pour la saisie comme pour l'aperçu.
  CvLanguage language = CvLanguage.fr;

  /// Vrai si cette présentation ne s'enregistre qu'avec un abonnement.
  bool get premium => template.premium || language == CvLanguage.en;

  /// Nombre de textes écrits dans l'autre langue seulement.
  int untranslated(CvLanguage language) => [
    headline,
    personal,
    summary,
    for (final entry in [...experiences, ...educations]) ...[
      entry.title,
      entry.details,
    ],
    skills,
    for (final spoken in languages) spoken.name,
    interests,
    references,
  ].where((text) => text.lacks(language)).length;

  Json toJson() => {
    'name': name,
    'email': email,
    'phone': phone,
    'address': address,
    'headline': headline.toJson(),
    'personal': personal.toJson(),
    'summary': summary.toJson(),
    'experiences': [for (final entry in experiences) entry.toJson()],
    'educations': [for (final entry in educations) entry.toJson()],
    'skills': skills.toJson(),
    'languages': [for (final spoken in languages) spoken.toJson()],
    'interests': interests.toJson(),
    'references': references.toJson(),
    'showPhoto': showPhoto,
    'template': template.name,
    'language': language.name,
  };
}

/// Lignes d'un texte, sans les puces que la personne aurait tapées ou collées.
List<String> cvLines(String text) => [
  for (final line in text.split('\n'))
    if (line
            .replaceFirst(RegExp(r'^\s*[-–—•*▪●◦‣·\uF0A7\uF0B7]+\s+'), '')
            .trim()
        case final line when line.isNotEmpty)
      line,
];
