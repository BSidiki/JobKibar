import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart';
import 'package:intl/date_symbol_data_local.dart';

import '../data/cv.dart';
import 'cv_pdf.dart';
import 'cv_sheet.dart';

Future<CvFonts> loadCvFonts() async {
  Future<ByteData> load(String name) =>
      rootBundle.load('assets/fonts/$name.ttf');
  final (sans, sansBold, serif, serifBold) = await (
    load('NotoSans-Regular'),
    load('NotoSans-SemiBold'),
    load('NotoSerif-Regular'),
    load('NotoSerif-Bold'),
  ).wait;
  return (sans: sans, sansBold: sansBold, serif: serif, serifBold: serifBold);
}

/// Met le CV en page, hors du fil d'affichage. [watermark] : « Aperçu » en travers, pour un modèle verrouillé.
Future<Uint8List> layOutCv(
  Cv cv,
  CvFonts fonts, {
  required Uint8List? photo,
  required bool watermark,
}) async {
  // Un CV anglais dans l'application en français, ou l'inverse : les noms de mois des deux langues sont nécessaires.
  await initializeDateFormatting();
  final CvPrintJob job = (
    sheet: CvSheet(cv, cv.language),
    template: cv.template,
    fonts: fonts,
    photo: cv.showPhoto ? photo : null,
    watermark: watermark,
  );
  return compute(printCv, job);
}

/// « CV Awa OUÉDRAOGO.pdf », sans les signes qu'un téléphone ou un PC refuse dans un nom de fichier.
String cvFileName(Cv cv) {
  final name = cv.name
      .replaceAll(RegExp(r'[\\/:*?"<>|\x00-\x1F]'), ' ')
      .replaceAll(RegExp(r'\s+'), ' ')
      .trim();
  return 'CV $name${cv.language == CvLanguage.en ? ' (English)' : ''}.pdf';
}
