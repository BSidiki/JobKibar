import 'models.dart';

/// Fiche de préparation aux entretiens : générale, ou propre à une catégorie d'avis.
class InterviewGuide {
  InterviewGuide.fromJson(Json json)
    : code = json['code'] as String,
      title = json['title'] as String,
      questionCount = json['questionCount'] as int,
      locked = json['locked'] as bool,
      sections = [
        for (final section in json['sections'] as List)
          (
            title: (section as Json)['title'] as String,
            items: [
              for (final item in section['items'] as List) item as String,
            ],
          ),
      ],
      questions = [
        for (final question in json['questions'] as List)
          (
            question: (question as Json)['question'] as String,
            advice: question['advice'] as String,
            answer: question['answer'] as String,
          ),
      ];

  static const _general = 'GENERAL';

  /// Catégorie d'avis à laquelle elle s'applique, sauf pour la fiche générale.
  final String code;
  final String title;
  final int questionCount;

  /// Vrai s'il faut Premium : les conseils et les questions sont alors vides.
  final bool locked;
  final List<InterviewSection> sections;
  final List<InterviewQuestion> questions;

  bool get general => code == _general;
}

typedef InterviewSection = ({String title, List<String> items});

typedef InterviewQuestion = ({String question, String advice, String answer});
