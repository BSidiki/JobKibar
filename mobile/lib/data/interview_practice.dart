import 'cv.dart';
import 'letter.dart';
import 'models.dart';

/// Offre dont on prépare l'entretien.
typedef InterviewTarget = ({String noticeId, String title, String? category});

abstract final class PracticeLimits {
  /// Limites du serveur.
  static const jobTitle = 300;
  static const answer = 1500;
}

/// Entretien à simuler. [cv] vient de [cvForLetter], vide si la personne n'a pas rempli le sien.
class InterviewOrder {
  const InterviewOrder({
    required this.noticeId,
    required this.jobTitle,
    required this.language,
    required this.cv,
  });

  /// Offre visée, si l'on en vient. Le serveur s'en passe quand elle n'est plus publiée.
  final String? noticeId;
  final String jobTitle;
  final CvLanguage language;
  final String cv;

  Json toJson() => {
    'noticeId': noticeId,
    'jobTitle': jobTitle,
    'language': language.name.toUpperCase(),
    'cv': cv,
  };
}

class PracticeQuestion {
  PracticeQuestion.fromJson(Json json)
    : question = json['question'] as String,
      hint = json['hint'] as String,
      answer = json['answer'] as String? ?? '';

  final String question;

  /// Ce que le recruteur cherche à savoir.
  final String hint;

  /// Vide tant que la personne n'a pas répondu.
  String answer;

  Json toJson() => {'question': question, 'hint': hint, 'answer': answer};
}

/// Entretien simulé, gardé sur ce téléphone seulement, un à la fois.
class InterviewPractice {
  InterviewPractice.started(InterviewOrder order, Json json)
    : noticeId = order.noticeId,
      jobTitle = order.jobTitle,
      language = order.language,
      questions = _questions(json['questions']);

  InterviewPractice.fromJson(Json json)
    : noticeId = json['noticeId'] as String?,
      jobTitle = json['jobTitle'] as String,
      language = CvLanguage.values.byName(json['language'] as String),
      questions = _questions(json['questions']),
      review = switch (json['review']) {
        final Json review => PracticeReview.fromJson(review),
        _ => null,
      };

  static List<PracticeQuestion> _questions(Object? json) => [
    for (final item in json! as List) PracticeQuestion.fromJson(item as Json),
  ];

  final String? noticeId;
  final String jobTitle;
  final CvLanguage language;
  final List<PracticeQuestion> questions;

  /// Dernier bilan reçu.
  PracticeReview? review;

  bool get answered =>
      questions.any((question) => question.answer.trim().isNotEmpty);

  /// Demande de bilan, sans le nom ni les coordonnées que la personne aurait écrits.
  Json reviewOrder(String cv, String name) => {
    'interview': InterviewOrder(
      noticeId: noticeId,
      jobTitle: jobTitle,
      language: language,
      cv: cv,
    ),
    'answers': [
      for (final one in questions)
        {
          'question': one.question,
          'answer': withoutIdentity(one.answer.trim(), name),
        },
    ],
  };

  Json toJson() => {
    'noticeId': noticeId,
    'jobTitle': jobTitle,
    'language': language.name,
    'questions': [for (final one in questions) one.toJson()],
    'review': review?.toJson(),
  };
}

class PracticeComment {
  PracticeComment.fromJson(Json json, {String? answer})
    : number = json['number'] as int,
      good = json['good'] as String,
      improve = json['improve'] as String,
      example = json['example'] as String,
      answer = answer ?? json['answer'] as String;

  /// Place de la question, à partir de 1.
  final int number;
  final String good;
  final String improve;
  final String example;

  /// Réponse commentée : elle peut avoir été retravaillée depuis.
  final String answer;

  Json toJson() => {
    'number': number,
    'good': good,
    'improve': improve,
    'example': example,
    'answer': answer,
  };
}

class PracticeReview {
  PracticeReview.received(InterviewPractice practice, Json json)
    : summary = json['summary'] as String,
      oral = (json['oral'] as List).cast<String>(),
      comments = [
        for (final item in (json['comments'] as List).cast<Json>())
          if (item['number'] case final int number
              when number >= 1 && number <= practice.questions.length)
            PracticeComment.fromJson(
              item,
              answer: practice.questions[number - 1].answer.trim(),
            ),
      ];

  PracticeReview.fromJson(Json json)
    : summary = json['summary'] as String,
      oral = (json['oral'] as List).cast<String>(),
      comments = [
        for (final item in json['comments'] as List)
          PracticeComment.fromJson(item as Json),
      ];

  final String summary;
  final List<String> oral;
  final List<PracticeComment> comments;

  Json toJson() => {
    'summary': summary,
    'oral': oral,
    'comments': [for (final one in comments) one.toJson()],
  };
}
