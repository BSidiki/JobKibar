import 'dart:convert';

import 'package:flutter/widgets.dart' show Locale;
import 'package:intl/intl.dart';

import '../data/cv.dart';
import '../l10n/app_localizations.dart';

/// Expérience ou formation prête à imprimer. Seules les listes et les textes non vides s'affichent.
typedef CvBlock = ({
  String title,
  String place,
  String period,
  List<String> details,
});

/// Contenu d'un CV dans une langue, sans mise en page : chaque modèle imprime le même.
class CvSheet {
  const CvSheet._({
    required this.labels,
    required this.name,
    required this.headline,
    required this.contacts,
    required this.personal,
    required this.summary,
    required this.experiences,
    required this.educations,
    required this.skills,
    required this.languages,
    required this.interests,
    required this.references,
    required this.preview,
  });

  factory CvSheet(Cv cv, CvLanguage language) {
    final l10n = lookupAppLocalizations(Locale(language.name));
    String text(CvText value) => printable(value.of(language)).trim();
    List<String> lines(CvText value) => cvLines(text(value));
    List<CvBlock> blocks(List<CvEntry> entries) => [
      for (final entry in CvEntry.sorted(entries))
        if (!entry.isEmpty)
          (
            title: text(entry.title),
            place: [
              for (final part in [entry.organization, entry.place])
                if (printable(part).trim() case final part when part.isNotEmpty)
                  part,
            ].join(', '),
            period: cvPeriod(l10n, entry),
            details: lines(entry.details),
          ),
    ];
    return CvSheet._(
      labels: (
        summary: l10n.cvSummary,
        contact: l10n.cvContact,
        personal: l10n.cvPersonal,
        experiences: l10n.cvExperiences,
        educations: l10n.cvEducations,
        skills: l10n.cvSkills,
        languages: l10n.cvLanguages,
        interests: l10n.cvInterests,
        references: l10n.cvReferences,
      ),
      name: printable(cv.name).trim(),
      headline: text(cv.headline),
      contacts: [
        for (final value in [cv.phone, cv.email, cv.address])
          if (printable(value).trim() case final value when value.isNotEmpty)
            value,
      ],
      personal: lines(cv.personal),
      summary: text(cv.summary).replaceAll(RegExp(r'\s*\n\s*'), '\n'),
      experiences: blocks(cv.experiences),
      educations: blocks(cv.educations),
      skills: lines(cv.skills),
      languages: [
        for (final spoken in cv.languages)
          if (text(spoken.name) case final name when name.isNotEmpty)
            (name, spokenLevelLabel(l10n, spoken.level)),
      ],
      interests: lines(cv.interests),
      references: lines(cv.references),
      preview: l10n.cvWatermark,
    );
  }

  final ({
    String summary,
    String contact,
    String personal,
    String experiences,
    String educations,
    String skills,
    String languages,
    String interests,
    String references,
  })
  labels;
  final String name;
  final String headline;
  final List<String> contacts;
  final List<String> personal;
  final String summary;
  final List<CvBlock> experiences;
  final List<CvBlock> educations;
  final List<String> skills;
  final List<(String, String)> languages;
  final List<String> interests;
  final List<String> references;

  /// Mot imprimé en travers d'un aperçu.
  final String preview;
}

/// Caractères présents dans les polices du CV, qui couvrent aussi les langues nationales de l'AES (ɛ, ɔ, ŋ, ɓ…).
final _unprintable = RegExp(
  r'[^\n\u0020-\u007E\u00A0-\u036F\u1E00-\u1EFF\u2010-\u2015\u2018-\u201E\u2020-\u2022\u2026\u2030\u2039\u203A\u20AC\u2116\u2122\u2212]',
  unicode: true,
);

/// Texte sans les caractères que le PDF ne peut pas montrer, comme les émojis.
String printable(String text) => text
    .replaceAll('\r\n', '\n')
    .replaceAll(RegExp('[\t\u2000-\u200A\u202F]'), ' ')
    .replaceAll(_unprintable, '');

/// Vrai si des lettres, par exemple arabes, manqueraient dans le PDF.
bool losesLetters(Cv cv) => textLosesLetters(jsonEncode(cv));

bool textLosesLetters(String text) => _unprintable
    .allMatches(text)
    .any((match) => RegExp(r'\p{L}', unicode: true).hasMatch(match[0]!));

String cvDateLabel(AppLocalizations l10n, CvDate date) => switch (date.month) {
  final month? => DateFormat.yMMM(
    l10n.localeName,
  ).format(DateTime(date.year, month)),
  null => '${date.year}',
};

/// « janv. 2021 – mars 2023 », ou ce que la personne a indiqué. Vide sans date.
String cvPeriod(AppLocalizations l10n, CvEntry entry) {
  final start = switch (entry.start) {
    final date? => cvDateLabel(l10n, date),
    null => null,
  };
  if (entry.ongoing) {
    return start == null ? l10n.cvOngoing : l10n.cvSince(start);
  }
  final end = switch (entry.end) {
    final date? => cvDateLabel(l10n, date),
    null => null,
  };
  return {?start, ?end}.join(' – ');
}

String spokenLevelLabel(AppLocalizations l10n, SpokenLevel level) =>
    switch (level) {
      SpokenLevel.basic => l10n.cvLevelBasic,
      SpokenLevel.intermediate => l10n.cvLevelIntermediate,
      SpokenLevel.fluent => l10n.cvLevelFluent,
      SpokenLevel.native => l10n.cvLevelNative,
    };

String cvMonthName(AppLocalizations l10n, int month) =>
    DateFormat.MMMM(l10n.localeName).format(DateTime(2000, month));
