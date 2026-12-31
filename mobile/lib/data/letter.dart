import '../cv/cv_sheet.dart';
import 'cv.dart';
import 'models.dart';

/// Version du texte d'accord, conservée par le serveur avec sa date. À changer avec son contenu.
const letterConsentVersion = '2026-12-31-2';

abstract final class LetterLimits {
  /// Limites du serveur.
  static const cv = 12000;
  static const note = 600;

  /// Lettre corrigée par la personne.
  static const subject = 200;
  static const body = 6000;
}

enum LetterStyle {
  classic('CLASSIQUE'),
  modern('MODERNE'),
  concise('CONCIS');

  const LetterStyle(this.code);

  final String code;
}

/// Ce que le serveur sait de l'aide par intelligence artificielle pour ce compte.
class WritingHelp {
  WritingHelp.fromJson(Json json)
    : open = json['open'] as bool,
      consent = json['consent'] as bool,
      _recipientFr = json['recipientFr'] as String? ?? '',
      _recipientEn = json['recipientEn'] as String? ?? '',
      lettersLeft = (json['letterLimit'] as int) - (json['lettersUsed'] as int),
      cvLeft = (json['cvLimit'] as int? ?? 0) - (json['cvUsed'] as int? ?? 0),
      interviewsLeft =
          (json['interviewLimit'] as int? ?? 0) -
          (json['interviewsUsed'] as int? ?? 0),
      interviewReviewsLeft =
          (json['interviewReviewLimit'] as int? ?? 0) -
          (json['interviewReviewsUsed'] as int? ?? 0);

  /// Faux si l'aide est fermée, par exemple parce que la dépense du mois est atteinte.
  final bool open;

  /// Vrai si la personne accepte l'envoi de ses textes à ce prestataire.
  final bool consent;

  /// Lettres encore possibles ce mois-ci.
  final int lettersLeft;

  /// Améliorations de CV encore possibles ce mois-ci.
  final int cvLeft;

  /// Entretiens simulés et bilans encore possibles ce mois-ci.
  final int interviewsLeft;
  final int interviewReviewsLeft;

  final String _recipientFr;
  final String _recipientEn;

  /// Qui reçoit les textes.
  String recipient(String language) =>
      language == 'en' ? _recipientEn : _recipientFr;
}

/// Demande de lettre. [cv] vient de [cvForLetter].
class LetterOrder {
  const LetterOrder({
    required this.noticeId,
    required this.language,
    required this.style,
    required this.cv,
    this.note = '',
  });

  final String noticeId;
  final CvLanguage language;
  final LetterStyle style;
  final String cv;
  final String note;

  Json toJson() => {
    'noticeId': noticeId,
    'language': language.name.toUpperCase(),
    'style': style.code,
    'cv': cv,
    'note': note,
  };
}

/// Lettre reçue puis corrigée, gardée sur ce téléphone seulement.
class Letter {
  Letter.written(LetterOrder order, Json json)
    : subject = json['subject'] as String,
      body = json['body'] as String,
      missing = _texts(json['missing']),
      language = order.language;

  Letter.fromJson(Json json)
    : subject = json['subject'] as String,
      body = json['body'] as String,
      missing = _texts(json['missing']),
      language = CvLanguage.values.byName(json['language'] as String);

  static List<String> _texts(Object? json) => (json! as List).cast<String>();

  String subject;

  /// Salutation, paragraphes et formule finale, sans signature.
  String body;

  /// Ce que l'offre demande et que le CV ne montre pas.
  final List<String> missing;
  final CvLanguage language;

  Json toJson() => {
    'subject': subject,
    'body': body,
    'missing': missing,
    'language': language.name,
  };
}

/// Vrai si le CV dit assez pour écrire une lettre.
bool cvSuitsLetter(Cv? cv) =>
    cv != null &&
    [...cv.experiences, ...cv.educations].any((entry) => !entry.isEmpty);

/// Partie du CV envoyée au prestataire : ni nom, ni coordonnées, ni photo, ni informations personnelles, ni références.
String cvForLetter(Cv cv, CvLanguage language) {
  final sheet = CvSheet(cv, language);
  final labels = sheet.labels;
  final text = [
    sheet.headline,
    for (final (title, lines) in [
      (labels.summary, [sheet.summary]),
      (labels.experiences, _blocks(sheet.experiences)),
      (labels.educations, _blocks(sheet.educations)),
      (labels.skills, sheet.skills),
      (
        labels.languages,
        [for (final (name, level) in sheet.languages) '$name : $level'],
      ),
    ])
      if (lines.any((line) => line.isNotEmpty)) '$title\n${lines.join('\n')}',
  ].where((part) => part.isNotEmpty).join('\n\n');
  final safe = withoutIdentity(text, cv.name);
  return safe.length <= LetterLimits.cv
      ? safe
      : safe.substring(0, LetterLimits.cv);
}

List<String> _blocks(List<CvBlock> blocks) => [
  for (final block in blocks)
    [
      [
        block.title,
        block.place,
        block.period,
      ].where((part) => part.isNotEmpty).join(', '),
      for (final detail in block.details) '- $detail',
    ].join('\n'),
];

/// Retire d'un texte libre les adresses e-mail, les liens, les numéros de téléphone et le nom de la personne.
String withoutIdentity(String text, String name) =>
    replaceIdentity(text, name, (_) => '…');

/// Comme [withoutIdentity], avec le remplaçant choisi par [replace].
String replaceIdentity(
  String text,
  String name,
  String Function(String found) replace,
) {
  String hide(Match match) => replace(match[0]!);
  var safe = text
      .replaceAllMapped(RegExp(r'[^\s@,;:()<>]+@[^\s@,;:()<>]+'), hide)
      .replaceAllMapped(
        RegExp(r'(https?://|www\.)\S+', caseSensitive: false),
        hide,
      )
      // Avec un indicatif, huit chiffres collés, ou quatre paires séparées de la même façon : jamais « 2019 - 2022 ».
      .replaceAllMapped(RegExp(r'(\+|\b00)\d([ .\-]?\d){6,14}'), hide)
      .replaceAllMapped(RegExp(r'\b\d{8}\b'), hide)
      .replaceAllMapped(RegExp(r'\b\d{2}([ .\-])\d{2}\1\d{2}\1\d{2}\b'), hide);
  final words = [
    for (final word in name.trim().split(RegExp(r'\s+')))
      if (word.length > 2) RegExp.escape(word),
  ];
  if (words.isNotEmpty) {
    // \b ne connaît pas les lettres accentuées.
    safe = safe.replaceAllMapped(
      RegExp(
        '(?<![\\p{L}\\p{N}])(${words.join('|')})(?![\\p{L}\\p{N}])',
        caseSensitive: false,
        unicode: true,
      ),
      hide,
    );
  }
  return safe;
}
