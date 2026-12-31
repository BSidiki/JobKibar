import 'cv.dart';
import 'letter.dart';
import 'models.dart';

/// Textes du CV qui peuvent être améliorés. Les autres ne sont pas envoyés.
enum CvPlace {
  headline(CvLimits.line),
  summary(CvLimits.summary),
  skills(CvLimits.lines),
  experienceTitle(CvLimits.line),
  experienceDetails(CvLimits.details),
  educationTitle(CvLimits.line),
  educationDetails(CvLimits.details);

  const CvPlace(this.limit);

  final int limit;

  bool get _oneLine => limit == CvLimits.line;
}

typedef _Field = ({CvPlace place, CvText text, CvEntry? entry});

/// Du plus important au moins important : ce qui dépasse la limite du serveur est à la fin.
List<_Field> _fields(Cv cv) => [
  (place: CvPlace.headline, text: cv.headline, entry: null),
  (place: CvPlace.summary, text: cv.summary, entry: null),
  (place: CvPlace.skills, text: cv.skills, entry: null),
  for (final entry in CvEntry.sorted(cv.experiences)) ...[
    (place: CvPlace.experienceTitle, text: entry.title, entry: entry),
    (place: CvPlace.experienceDetails, text: entry.details, entry: entry),
  ],
  for (final entry in CvEntry.sorted(cv.educations)) ...[
    (place: CvPlace.educationTitle, text: entry.title, entry: entry),
    (place: CvPlace.educationDetails, text: entry.details, entry: entry),
  ],
];

class _Part {
  _Part(this.place, this.before, this.label, String name) {
    sent = replaceIdentity(before, name, (found) {
      _hidden.add(found);
      return '⟦${_hidden.length}⟧';
    });
  }

  final CvPlace place;
  final String before;
  final String label;
  final List<String> _hidden = [];
  late final String sent;

  /// Remet ce qui avait été caché. `null` si la proposition en a perdu ou si elle ne tient plus dans le CV.
  String? restore(String proposed) {
    var text = proposed.trim();
    if (place._oneLine) text = text.replaceAll(RegExp(r'\s*\n\s*'), ' ');
    for (final (i, secret) in _hidden.indexed) {
      final parts = text.split('⟦${i + 1}⟧');
      if (parts.length != 2) return null;
      text = parts.join(secret);
    }
    final valid =
        text.isNotEmpty &&
        text.length <= place.limit &&
        text != before.trim() &&
        (_hidden.isEmpty ? !text.contains('⟦') || before.contains('⟦') : true);
    return valid ? text : null;
  }
}

/// Demande d'amélioration d'un CV, dans la langue où il est écrit : ni nom, ni coordonnées, ni informations personnelles.
class CvReviewOrder {
  CvReviewOrder(Cv cv) : language = cv.language {
    var length = 0;
    for (final (:place, :text, :entry) in _fields(cv)) {
      final before = text[language];
      final mayBeEmpty = place == CvPlace.summary || place == CvPlace.skills;
      if (before.trim().isEmpty && !mayBeEmpty) continue;
      final part = _Part(place, before, _label(place, entry), cv.name);
      length += part.sent.length + part.label.length;
      if (length > _maxLength || _parts.length == _maxParts) {
        complete = false;
        return;
      }
      _parts.add(part);
    }
  }

  /// Limites du serveur.
  static const _maxLength = 9000;
  static const _maxParts = 80;

  final CvLanguage language;
  final List<_Part> _parts = [];

  /// Faux si le CV est trop long pour être relu en entier : les textes les plus anciens manquent.
  bool complete = true;

  String _label(CvPlace place, CvEntry? entry) {
    final french = language == CvLanguage.fr;
    final name = switch (place) {
      CvPlace.headline => french ? 'Titre du CV' : 'CV headline',
      CvPlace.summary => french ? 'Profil' : 'Summary',
      CvPlace.skills =>
        french ? 'Compétences, une par ligne' : 'Skills, one per line',
      CvPlace.experienceTitle => french ? 'Poste' : 'Job title',
      CvPlace.experienceDetails =>
        french ? 'Tâches, une par ligne' : 'Tasks, one per line',
      CvPlace.educationTitle => french ? 'Diplôme' : 'Degree',
      CvPlace.educationDetails =>
        french ? 'Détails de la formation' : 'Education details',
    };
    if (entry == null) return name;
    final years = {
      ?entry.start?.year,
      if (!entry.ongoing) ?entry.end?.year,
    }.join('-');
    final about = [
      entry.title.of(language),
      entry.organization.trim(),
      years,
    ].where((part) => part.isNotEmpty).join(', ');
    // Coupé à la limite du serveur.
    final label = about.isEmpty ? name : '$name : $about';
    return label.length <= 380 ? label : label.substring(0, 380);
  }

  /// Ce que la personne peut lire avant l'envoi.
  String get preview => [
    for (final part in _parts)
      if (part.sent.trim().isNotEmpty) '${part.label}\n${part.sent.trim()}',
  ].join('\n\n');

  /// [name] retiré aussi des descriptions, où un employeur peut le porter.
  Json toJson(String name) => {
    'language': language.name.toUpperCase(),
    'parts': [
      for (final (i, part) in _parts.indexed)
        {
          'id': 't$i',
          'label': withoutIdentity(part.label, name),
          'text': part.sent.trim(),
          'maxLength': part.place.limit,
        },
    ],
  };

  CvReview read(Json json) => CvReview._(
    language: language,
    complete: complete,
    advice: (json['advice'] as List).cast<String>(),
    suggestions: [
      for (final item in (json['suggestions'] as List).cast<Json>())
        if (_partOf(item['id'] as String) case final part?)
          if (part.restore(item['text'] as String) case final after?)
            CvSuggestion(
              place: part.place,
              before: part.before,
              after: after,
              reason: item['reason'] as String,
            ),
    ],
  );

  _Part? _partOf(String id) => switch (int.tryParse(id.substring(1))) {
    final i? when i >= 0 && i < _parts.length => _parts[i],
    _ => null,
  };
}

class CvSuggestion {
  const CvSuggestion({
    required this.place,
    required this.before,
    required this.after,
    required this.reason,
  });

  CvSuggestion.fromJson(Json json)
    : place = CvPlace.values.byName(json['place'] as String),
      before = json['before'] as String,
      after = json['after'] as String,
      reason = json['reason'] as String;

  final CvPlace place;

  /// Texte du CV au moment de la demande ; vide si la proposition en crée un.
  final String before;
  final String after;
  final String reason;

  Json toJson() => {
    'place': place.name,
    'before': before,
    'after': after,
    'reason': reason,
  };
}

/// Propositions en attente et conseils, gardés sur ce téléphone seulement.
class CvReview {
  CvReview._({
    required this.language,
    required this.complete,
    required this.suggestions,
    required this.advice,
  });

  CvReview.fromJson(Json json)
    : language = CvLanguage.values.byName(json['language'] as String),
      complete = json['complete'] as bool,
      advice = (json['advice'] as List).cast<String>(),
      suggestions = [
        for (final item in json['suggestions'] as List)
          CvSuggestion.fromJson(item as Json),
      ];

  final CvLanguage language;
  final bool complete;
  final List<CvSuggestion> suggestions;
  final List<String> advice;

  /// Texte du CV que remplace cette proposition, et l'expérience ou la formation concernée. `null` si la personne l'a
  /// changé ou supprimé depuis : la proposition ne vaut plus.
  ({CvText text, CvEntry? entry})? target(Cv cv, CvSuggestion suggestion) {
    for (final (:place, :text, :entry) in _fields(cv)) {
      if (place == suggestion.place && text[language] == suggestion.before) {
        return (text: text, entry: entry);
      }
    }
    return null;
  }

  Json toJson() => {
    'language': language.name,
    'complete': complete,
    'suggestions': [for (final one in suggestions) one.toJson()],
    'advice': advice,
  };
}
