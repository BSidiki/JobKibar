import 'dart:typed_data';

import 'package:flutter/foundation.dart' show compute;
import 'package:flutter/widgets.dart' show Locale;
import 'package:intl/date_symbol_data_local.dart';
import 'package:intl/intl.dart';
import 'package:pdf/pdf.dart';
import 'package:pdf/widgets.dart';

import '../data/cv.dart';
import '../data/letter.dart';
import '../l10n/app_localizations.dart';
import 'cv_pdf.dart';
import 'cv_sheet.dart';

/// Lettre prête à imprimer.
typedef LetterPrintJob = ({
  String name,
  List<String> contacts,
  String organization,
  String date,
  String subject,
  String body,
  CvFonts fonts,
});

/// Ajoute à la lettre l'en-tête et la signature : le nom et les coordonnées du CV ne quittent pas le téléphone.
Future<Uint8List> layOutLetter(
  Letter letter,
  Cv cv,
  CvFonts fonts, {
  required String organization,
  required DateTime date,
}) async {
  // Lettre anglaise dans l'application en français, ou l'inverse.
  await initializeDateFormatting();
  final l10n = lookupAppLocalizations(Locale(letter.language.name));
  final LetterPrintJob job = (
    name: printable(cv.name).trim(),
    contacts: [
      for (final value in [cv.address, cv.phone, cv.email])
        if (printable(value).trim() case final value when value.isNotEmpty)
          value,
    ],
    organization: printable(organization).trim(),
    date: l10n.letterDate(DateFormat.yMMMMd(l10n.localeName).format(date)),
    subject: l10n.letterSubjectLine(printable(letter.subject).trim()),
    body: printable(letter.body).trim(),
    fonts: fonts,
  );
  return compute(printLetter, job);
}

/// PDF au format A4.
Future<Uint8List> printLetter(LetterPrintJob job) {
  const text = TextStyle(fontSize: 11, lineSpacing: 3);
  final document =
      Document(
        title: job.subject,
        author: job.name,
        creator: 'JobKibar',
        theme: ThemeData.withFont(
          base: Font.ttf(job.fonts.sans),
          bold: Font.ttf(job.fonts.sansBold),
        ),
      )..addPage(
        MultiPage(
          pageFormat: PdfPageFormat.a4,
          margin: const EdgeInsets.fromLTRB(62, 54, 62, 54),
          crossAxisAlignment: CrossAxisAlignment.start,
          build: (context) => [
            Text(
              job.name,
              style: TextStyle(fontSize: 13, fontWeight: FontWeight.bold),
            ),
            for (final contact in job.contacts) Text(contact, style: text),
            SizedBox(height: 22),
            Align(
              alignment: Alignment.centerRight,
              child: Text(job.organization, style: text),
            ),
            SizedBox(height: 6),
            Align(
              alignment: Alignment.centerRight,
              child: Text(job.date, style: text),
            ),
            SizedBox(height: 22),
            Text(
              job.subject,
              style: text.copyWith(fontWeight: FontWeight.bold),
            ),
            SizedBox(height: 14),
            for (final paragraph in job.body.split(RegExp(r'\n\s*\n')))
              Padding(
                padding: const EdgeInsets.only(bottom: 10),
                child: Text(
                  paragraph.trim(),
                  style: text,
                  // Un paragraphe très long continue sur la page suivante.
                  overflow: TextOverflow.span,
                ),
              ),
            SizedBox(height: 14),
            Align(
              alignment: Alignment.centerRight,
              child: Text(
                job.name,
                style: text.copyWith(fontWeight: FontWeight.bold),
              ),
            ),
          ],
        ),
      );
  return document.save();
}
