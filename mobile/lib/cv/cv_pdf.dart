import 'dart:math' as math;
import 'dart:typed_data';

import 'package:image/image.dart' as img;
import 'package:pdf/pdf.dart';
import 'package:pdf/widgets.dart';

import '../data/cv.dart';
import 'cv_sheet.dart';

/// Polices des CV, lues dans les fichiers de l'application.
typedef CvFonts = ({
  ByteData sans,
  ByteData sansBold,
  ByteData serif,
  ByteData serifBold,
});

/// Tout ce qu'il faut pour imprimer un CV hors du fil de l'interface.
typedef CvPrintJob = ({
  CvSheet sheet,
  CvTemplate template,
  CvFonts fonts,

  /// `null` : CV sans photo.
  Uint8List? photo,

  /// Vrai pour un modèle regardé sans abonnement : « Aperçu » est imprimé en travers de chaque page.
  bool watermark,
});

/// PDF au format A4.
Future<Uint8List> printCv(CvPrintJob job) {
  final serif = job.template == CvTemplate.elegant;
  final document = Document(
    title: ['CV', job.sheet.name].join(' ').trim(),
    author: job.sheet.name,
    creator: 'JobKibar',
    theme: ThemeData.withFont(
      base: Font.ttf(serif ? job.fonts.serif : job.fonts.sans),
      bold: Font.ttf(serif ? job.fonts.serifBold : job.fonts.sansBold),
    ),
  );
  final photo = _photo(job.photo);
  final layout = switch (job.template) {
    CvTemplate.simple => _Simple(job.sheet, photo),
    CvTemplate.modern => _Modern(job.sheet, photo),
    CvTemplate.elegant => _Elegant(job.sheet, photo),
    CvTemplate.banner => _Banner(job.sheet, photo),
  };
  document.addPage(
    MultiPage(
      pageTheme: PageTheme(
        pageFormat: PdfPageFormat.a4,
        margin: layout.margin,
        buildBackground: (context) =>
            FullPage(ignoreMargins: true, child: layout.background()),
        buildForeground: job.watermark
            ? (context) => _Watermark(job.sheet.preview)
            : null,
      ),
      header: layout.header,
      build: (context) => layout.build(),
    ),
  );
  return document.save();
}

/// Photo redressée et recadrée au carré, ou `null` si son format n'est pas lisible : le CV s'imprime alors sans elle.
MemoryImage? _photo(Uint8List? content) {
  if (content == null) return null;
  try {
    final decoded = img.decodeImage(content);
    if (decoded == null) return null;
    final square = img.copyResizeCropSquare(
      img.bakeOrientation(decoded),
      size: 400,
      interpolation: img.Interpolation.average,
    );
    // Un fond transparent deviendrait noir.
    final opaque = img.Image(width: 400, height: 400)
      ..clear(img.ColorRgb8(255, 255, 255));
    img.compositeImage(opaque, square);
    return MemoryImage(img.encodeJpg(opaque, quality: 88));
  } on Object {
    return null;
  }
}

class _Watermark extends StatelessWidget {
  _Watermark(this.text);

  final String text;

  @override
  Widget build(Context context) => FullPage(
    ignoreMargins: true,
    child: Column(
      mainAxisAlignment: MainAxisAlignment.spaceEvenly,
      children: [
        for (var i = 0; i < 3; i++)
          Transform.rotate(
            angle: math.pi / 7,
            child: Opacity(
              opacity: .22,
              child: Text(
                text,
                style: TextStyle(
                  fontSize: 74,
                  fontWeight: FontWeight.bold,
                  color: PdfColors.grey600,
                ),
              ),
            ),
          ),
      ],
    ),
  );
}

/// Mise en page commune. Les listes renvoyées sont à plat : chaque élément tient sur une page, et le CV se coupe entre eux.
abstract class _Layout {
  _Layout(this.sheet, this.photo);

  final CvSheet sheet;
  final MemoryImage? photo;

  EdgeInsets get margin;

  PdfColor get accent;

  PdfColor get ink => const PdfColor.fromInt(0xFF1D232B);

  PdfColor get muted => const PdfColor.fromInt(0xFF5B6470);

  double get size => 10;

  Widget background() => SizedBox();

  Widget header(Context context) => SizedBox();

  List<Widget> build();

  /// Titre d'une rubrique.
  Widget heading(String text);

  TextStyle get body => TextStyle(fontSize: size, color: ink, lineSpacing: 2.2);

  TextStyle get bold => body.copyWith(fontWeight: FontWeight.bold);

  /// Rubrique vide : rien. Le titre reste toujours avec la première ligne.
  List<Widget> section(
    String title,
    List<Widget> lines, {
    Widget Function(String)? heading,
  }) => lines.isEmpty
      ? const []
      : [
          _together([
            // Avant le titre : un espace en fin de liste pourrait ajouter une page blanche.
            SizedBox(height: 11),
            (heading ?? this.heading)(title),
            lines.first,
          ]),
          ...lines.skip(1),
        ];

  List<Widget> paragraph(String text, {TextStyle? style}) => [
    for (final line in cvLines(text))
      Padding(
        padding: const EdgeInsets.only(bottom: 3),
        child: Text(line, style: style ?? body),
      ),
  ];

  List<Widget> bullets(List<String> lines, {TextStyle? style, PdfColor? dot}) =>
      [
        for (final line in lines)
          Padding(
            padding: const EdgeInsets.only(bottom: 3),
            child: Row(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Container(
                  width: 3.2,
                  height: 3.2,
                  margin: const EdgeInsets.only(top: 5.2, right: 7),
                  decoration: BoxDecoration(
                    color: dot ?? accent,
                    shape: BoxShape.circle,
                  ),
                ),
                Expanded(child: Text(line, style: style ?? body)),
              ],
            ),
          ),
      ];

  List<Widget> spoken({TextStyle? name, TextStyle? level}) => [
    for (final (language, mastery) in sheet.languages)
      Padding(
        padding: const EdgeInsets.only(bottom: 3),
        child: RichText(
          text: TextSpan(
            children: [
              TextSpan(text: language, style: name ?? bold),
              TextSpan(text: ' – $mastery', style: level ?? body),
            ],
          ),
        ),
      ),
  ];

  List<Widget> blocks(List<CvBlock> blocks) => [
    for (final (index, block) in blocks.indexed) ...[
      if (index > 0) SizedBox(height: 7),
      ...this.block(block),
    ],
  ];

  /// Titre à gauche, dates à droite, puis employeur et tâches.
  List<Widget> block(CvBlock block) {
    final details = bullets(block.details);
    final title = block.title.isEmpty ? block.place : block.title;
    return [
      _together([
        Row(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Expanded(
              child: Text(title, style: bold.copyWith(fontSize: size + .8)),
            ),
            if (block.period.isNotEmpty)
              Padding(
                padding: const EdgeInsets.only(left: 12, top: 1),
                child: Text(
                  block.period,
                  style: body.copyWith(color: muted, fontSize: size - .8),
                ),
              ),
          ],
        ),
        if (block.title.isNotEmpty && block.place.isNotEmpty)
          Text(block.place, style: body.copyWith(color: accent)),
        SizedBox(height: 3),
        ...details.take(1),
      ]),
      ...details.skip(1),
    ];
  }

  static Widget _together(List<Widget> children) => Inseparable(
    child: Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: children,
    ),
  );

  /// Courtes lignes sur deux colonnes, pour qu'un CV courant tienne sur une page.
  List<Widget> pairs(List<String> lines) =>
      lines.any((line) => line.length > 42)
      ? bullets(lines)
      : columns(bullets(lines));

  List<Widget> columns(List<Widget> cells) => [
    for (var i = 0; i < cells.length; i += 2)
      Row(
        children: [
          Expanded(child: cells[i]),
          SizedBox(width: 12),
          Expanded(child: i + 1 < cells.length ? cells[i + 1] : SizedBox()),
        ],
      ),
  ];

  Widget portrait(double size, {bool round = true, PdfColor? border}) =>
      Container(
        width: size,
        height: size,
        decoration: BoxDecoration(
          shape: round ? BoxShape.circle : BoxShape.rectangle,
          border: border == null ? null : Border.all(color: border, width: 2),
          image: DecorationImage(image: photo!, fit: BoxFit.cover),
        ),
      );

  /// Colonne qui passe à la page suivante quand elle déborde.
  static Column column(List<Widget> children) => Column(
    crossAxisAlignment: CrossAxisAlignment.stretch,
    children: children,
  );
}

/// Une colonne, noir sur blanc : le modèle gratuit, lisible aussi par les logiciels de recrutement.
class _Simple extends _Layout {
  _Simple(super.sheet, super.photo);

  @override
  EdgeInsets get margin => const EdgeInsets.fromLTRB(52, 40, 52, 36);

  @override
  PdfColor get accent => const PdfColor.fromInt(0xFF3A4450);

  @override
  Widget heading(String text) => Container(
    margin: const EdgeInsets.only(bottom: 7),
    padding: const EdgeInsets.only(bottom: 3),
    decoration: BoxDecoration(
      border: Border(bottom: BorderSide(color: ink, width: .8)),
    ),
    child: Text(text, style: bold.copyWith(fontSize: 12.5)),
  );

  @override
  List<Widget> build() => [
    Row(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Expanded(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(sheet.name, style: bold.copyWith(fontSize: 23)),
              if (sheet.headline.isNotEmpty)
                Padding(
                  padding: const EdgeInsets.only(top: 2),
                  child: Text(
                    sheet.headline,
                    style: body.copyWith(fontSize: 13, color: muted),
                  ),
                ),
              SizedBox(height: 8),
              for (final contact in sheet.contacts) Text(contact, style: body),
            ],
          ),
        ),
        if (photo != null) ...[SizedBox(width: 16), portrait(84, round: false)],
      ],
    ),
    SizedBox(height: 5),
    ...section(sheet.labels.summary, paragraph(sheet.summary)),
    ...section(sheet.labels.experiences, blocks(sheet.experiences)),
    ...section(sheet.labels.educations, blocks(sheet.educations)),
    ...section(sheet.labels.skills, pairs(sheet.skills)),
    ...section(sheet.labels.languages, columns(spoken())),
    ...section(sheet.labels.personal, pairs(sheet.personal)),
    ...section(sheet.labels.interests, pairs(sheet.interests)),
    ...section(sheet.labels.references, bullets(sheet.references)),
  ];
}

/// Colonne verte à gauche : photo, coordonnées, compétences et langues.
class _Modern extends _Layout {
  _Modern(super.sheet, super.photo);

  static const _side = 188.0;
  static const _white = PdfColors.white;
  static const _light = PdfColor.fromInt(0xFFDCEBE3);
  static const _gold = PdfColor.fromInt(0xFFFCC104);

  @override
  EdgeInsets get margin => const EdgeInsets.fromLTRB(22, 38, 36, 38);

  @override
  PdfColor get accent => const PdfColor.fromInt(0xFF015E2F);

  @override
  double get size => 9.6;

  @override
  Widget background() => Align(
    alignment: Alignment.centerLeft,
    child: Container(width: _side, color: accent),
  );

  @override
  Widget heading(String text) => Padding(
    padding: const EdgeInsets.only(bottom: 7),
    child: Row(
      children: [
        Container(width: 16, height: 3, color: _gold),
        SizedBox(width: 8),
        Expanded(
          child: Text(text, style: bold.copyWith(fontSize: 13, color: accent)),
        ),
      ],
    ),
  );

  /// Une longue adresse e-mail passe à la ligne avant « @ » : la colonne est étroite.
  static String _foldable(String contact) =>
      contact.length > 28 ? contact.replaceFirst('@', '\n@') : contact;

  Widget _sideHeading(String text) => Container(
    margin: const EdgeInsets.only(bottom: 7),
    padding: const EdgeInsets.only(bottom: 4),
    decoration: const BoxDecoration(
      border: Border(bottom: BorderSide(color: _gold, width: 1)),
    ),
    child: Text(text, style: bold.copyWith(fontSize: 11.5, color: _white)),
  );

  @override
  List<Widget> build() {
    final light = body.copyWith(color: _light, fontSize: 9.2);
    final strong = bold.copyWith(color: _white, fontSize: 9.2);
    List<Widget> side(String title, List<Widget> lines) =>
        section(title, lines, heading: _sideHeading);
    return [
      Partitions(
        children: [
          Partition(
            width: _side - margin.left - 20,
            child: _Layout.column([
              if (photo != null) ...[
                Center(child: portrait(112, border: _white)),
                SizedBox(height: 9),
              ],
              ...side(sheet.labels.contact, [
                for (final contact in sheet.contacts)
                  Padding(
                    padding: const EdgeInsets.only(bottom: 4),
                    child: Text(_foldable(contact), style: light),
                  ),
              ]),
              ...side(
                sheet.labels.personal,
                bullets(sheet.personal, style: light, dot: _gold),
              ),
              ...side(
                sheet.labels.skills,
                bullets(sheet.skills, style: light, dot: _gold),
              ),
              ...side(
                sheet.labels.languages,
                spoken(name: strong, level: light),
              ),
              ...side(
                sheet.labels.interests,
                bullets(sheet.interests, style: light, dot: _gold),
              ),
            ]),
          ),
          Partition(width: 42, child: _Layout.column([SizedBox()])),
          Partition(
            child: _Layout.column([
              Text(
                sheet.name,
                style: bold.copyWith(fontSize: 25, color: accent),
              ),
              if (sheet.headline.isNotEmpty)
                Padding(
                  padding: const EdgeInsets.only(top: 2),
                  child: Text(
                    sheet.headline,
                    style: body.copyWith(fontSize: 13, color: muted),
                  ),
                ),
              SizedBox(height: 7),
              ...section(sheet.labels.summary, paragraph(sheet.summary)),
              ...section(sheet.labels.experiences, blocks(sheet.experiences)),
              ...section(sheet.labels.educations, blocks(sheet.educations)),
              ...section(sheet.labels.references, bullets(sheet.references)),
            ]),
          ),
        ],
      ),
    ];
  }
}

/// Caractères à empattements, titres centrés entre deux filets dorés, dates dans la marge.
class _Elegant extends _Layout {
  _Elegant(super.sheet, super.photo);

  static const _dates = 104.0;

  @override
  EdgeInsets get margin => const EdgeInsets.fromLTRB(54, 36, 54, 32);

  @override
  PdfColor get accent => const PdfColor.fromInt(0xFF8F6B14);

  @override
  double get size => 9.5;

  static Widget _centered(String text, TextStyle style) => Center(
    child: Text(text, textAlign: TextAlign.center, style: style),
  );

  Widget _rule() => Expanded(child: Container(height: .7, color: accent));

  @override
  Widget heading(String text) => Padding(
    padding: const EdgeInsets.only(bottom: 6),
    child: Row(
      children: [
        _rule(),
        Padding(
          padding: const EdgeInsets.symmetric(horizontal: 12),
          child: Text(
            text.toUpperCase(),
            style: bold.copyWith(
              fontSize: 10.5,
              letterSpacing: 1.6,
              color: accent,
            ),
          ),
        ),
        _rule(),
      ],
    ),
  );

  Widget _dated(String date, Widget child) => Row(
    crossAxisAlignment: CrossAxisAlignment.start,
    children: [
      SizedBox(
        width: _dates,
        child: Text(date, style: body.copyWith(color: muted, fontSize: 9)),
      ),
      Expanded(child: child),
    ],
  );

  @override
  List<Widget> block(CvBlock block) {
    final details = bullets(block.details);
    return [
      _dated(
        block.period,
        Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            if (block.title.isNotEmpty)
              Text(block.title, style: bold.copyWith(fontSize: 11)),
            if (block.place.isNotEmpty)
              Text(block.place, style: body.copyWith(color: accent)),
            SizedBox(height: 3),
            ...details.take(1),
          ],
        ),
      ),
      for (final detail in details.skip(1)) _dated('', detail),
    ];
  }

  @override
  List<Widget> build() => [
    if (photo != null) ...[
      Center(child: portrait(80, border: accent)),
      SizedBox(height: 8),
    ],
    _centered(sheet.name, bold.copyWith(fontSize: 26)),
    if (sheet.headline.isNotEmpty)
      Padding(
        padding: const EdgeInsets.only(top: 3),
        child: _centered(
          sheet.headline,
          body.copyWith(fontSize: 13, color: accent),
        ),
      ),
    SizedBox(height: 8),
    Center(
      child: Wrap(
        alignment: WrapAlignment.center,
        spacing: 16,
        runSpacing: 2,
        children: [
          for (final contact in sheet.contacts) Text(contact, style: body),
        ],
      ),
    ),
    SizedBox(height: 5),
    ...section(sheet.labels.summary, paragraph(sheet.summary)),
    ...section(sheet.labels.experiences, blocks(sheet.experiences)),
    ...section(sheet.labels.educations, blocks(sheet.educations)),
    ...section(sheet.labels.skills, pairs(sheet.skills)),
    ...section(sheet.labels.languages, columns(spoken())),
    ...section(sheet.labels.personal, pairs(sheet.personal)),
    ...section(sheet.labels.interests, pairs(sheet.interests)),
    ...section(sheet.labels.references, bullets(sheet.references)),
  ];
}

/// Bandeau bleu nuit en haut de la première page, puis deux colonnes.
class _Banner extends _Layout {
  _Banner(super.sheet, super.photo);

  static const _white = PdfColors.white;
  static const _side = 40.0;

  @override
  EdgeInsets get margin => const EdgeInsets.only(bottom: 38);

  @override
  PdfColor get accent => const PdfColor.fromInt(0xFF1F3B63);

  @override
  double get size => 9.7;

  /// Le bandeau touche le bord de la première page ; les suivantes gardent une marge.
  @override
  Widget header(Context context) =>
      SizedBox(height: context.pageNumber == 1 ? 0 : 38);

  @override
  Widget heading(String text) => Padding(
    padding: const EdgeInsets.only(bottom: 7),
    child: Row(
      children: [
        Container(
          width: 4,
          height: 14,
          margin: const EdgeInsets.only(right: 8),
          color: const PdfColor.fromInt(0xFFE08A1E),
        ),
        Expanded(
          child: Text(text, style: bold.copyWith(fontSize: 13, color: accent)),
        ),
      ],
    ),
  );

  @override
  List<Widget> build() => [
    Container(
      color: accent,
      padding: const EdgeInsets.fromLTRB(_side, 30, _side, 28),
      child: Row(
        children: [
          if (photo != null) ...[
            portrait(98, border: _white),
            SizedBox(width: 24),
          ],
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  sheet.name,
                  style: bold.copyWith(fontSize: 25, color: _white),
                ),
                if (sheet.headline.isNotEmpty)
                  Padding(
                    padding: const EdgeInsets.only(top: 2),
                    child: Text(
                      sheet.headline,
                      style: body.copyWith(
                        fontSize: 13,
                        color: const PdfColor.fromInt(0xFFF6CB8C),
                      ),
                    ),
                  ),
                SizedBox(height: 9),
                Wrap(
                  spacing: 18,
                  runSpacing: 3,
                  children: [
                    for (final contact in sheet.contacts)
                      Text(contact, style: body.copyWith(color: _white)),
                  ],
                ),
              ],
            ),
          ),
        ],
      ),
    ),
    SizedBox(height: 11),
    Partitions(
      children: [
        Partition(width: _side, child: _Layout.column([SizedBox()])),
        Partition(
          child: _Layout.column([
            ...section(sheet.labels.summary, paragraph(sheet.summary)),
            ...section(sheet.labels.experiences, blocks(sheet.experiences)),
            ...section(sheet.labels.educations, blocks(sheet.educations)),
            ...section(sheet.labels.references, bullets(sheet.references)),
          ]),
        ),
        Partition(width: 26, child: _Layout.column([SizedBox()])),
        Partition(
          width: 150,
          child: _Layout.column([
            ...section(sheet.labels.skills, bullets(sheet.skills)),
            ...section(sheet.labels.languages, spoken()),
            ...section(sheet.labels.personal, bullets(sheet.personal)),
            ...section(sheet.labels.interests, bullets(sheet.interests)),
          ]),
        ),
        Partition(width: _side, child: _Layout.column([SizedBox()])),
      ],
    ),
  ];
}
