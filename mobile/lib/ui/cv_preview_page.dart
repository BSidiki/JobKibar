import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:material_ui/material_ui.dart';
import 'package:pdfrx/pdfrx.dart';

import '../cv/cv_pdf.dart';
import '../cv/cv_sheet.dart';
import '../data/account_controller.dart';
import '../data/api_client.dart';
import '../data/cv.dart';
import '../data/personal_files.dart';
import '../l10n/app_localizations.dart';
import 'brand/icons.dart';
import 'cv_page.dart';
import 'message_view.dart';
import 'resume_page.dart';
import 'theme.dart';

/// Aperçu du PDF, choix du modèle, enregistrement et partage.
///
/// Un modèle Premium se regarde sans abonnement, avec « Aperçu » en travers de la page ; ce fichier-là ne sort jamais de l'écran.
class CvPreviewPage extends StatefulWidget {
  const CvPreviewPage({
    super.key,
    required this.cv,
    required this.files,
    required this.account,
    required this.onPremium,
  });

  final Cv cv;
  final PersonalFiles files;
  final AccountController account;
  final Future<void> Function() onPremium;

  @override
  State<CvPreviewPage> createState() => _CvPreviewPageState();
}

class _CvPreviewPageState extends State<CvPreviewPage> {
  late final Future<CvFonts> _fonts = _loadFonts();

  /// `null` pendant la mise en page.
  Uint8List? _pdf;
  bool _failed = false;

  /// Vrai si le PDF affiché porte « Aperçu ».
  bool _locked = false;
  bool _exporting = false;

  /// Augmente à chaque demande : seule la dernière mise en page s'affiche.
  int _request = 0;

  Cv get _cv => widget.cv;

  @override
  void initState() {
    super.initState();
    _print();
    widget.account.addListener(_onAccount);
    if (!widget.account.subscriber) _checkPremium();
  }

  @override
  void dispose() {
    widget.account.removeListener(_onAccount);
    super.dispose();
  }

  /// L'abonnement est relu : il a pu commencer depuis l'ouverture de l'application.
  Future<void> _checkPremium() async {
    try {
      await widget.account.premium();
    } on ApiException {
      // Hors ligne, le modèle gratuit reste disponible et les autres restent en aperçu.
    }
  }

  void _onAccount() {
    if (_locked != _isLocked) _print();
  }

  bool get _isLocked => _cv.premium && !widget.account.subscriber;

  static Future<CvFonts> _loadFonts() async {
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

  Future<void> _print() async {
    final request = ++_request;
    final locked = _isLocked;
    setState(() {
      _pdf = null;
      _failed = false;
      _locked = locked;
    });
    try {
      final fonts = await _fonts;
      // Un CV anglais dans l'application en français, ou l'inverse : les noms de mois des deux langues sont nécessaires.
      await initializeDateFormatting();
      final CvPrintJob job = (
        sheet: CvSheet(_cv, _cv.language),
        template: _cv.template,
        fonts: fonts,
        photo: _cv.showPhoto ? widget.files.photo : null,
        watermark: locked,
      );
      final pdf = await compute(printCv, job);
      if (mounted && request == _request) setState(() => _pdf = pdf);
    } on Object {
      if (mounted && request == _request) setState(() => _failed = true);
    }
  }

  /// Le choix est gardé pour la prochaine fois.
  void _choose(VoidCallback change) {
    change();
    _print();
    tryWithFile(context, widget.files.saveCv);
  }

  /// « CV Awa OUÉDRAOGO.pdf », sans les signes qu'un téléphone ou un PC refuse dans un nom de fichier.
  String get _fileName {
    final name = _cv.name
        .replaceAll(RegExp(r'[\\/:*?"<>|\x00-\x1F]'), ' ')
        .replaceAll(RegExp(r'\s+'), ' ')
        .trim();
    return 'CV $name${_cv.language == CvLanguage.en ? ' (English)' : ''}.pdf';
  }

  Future<void> _export(Future<void> Function(PersonalFile file) action) async {
    final pdf = _pdf;
    if (pdf == null || _locked || _exporting) return;
    setState(() => _exporting = true);
    await tryWithFile(context, () => action((name: _fileName, content: pdf)));
    if (mounted) setState(() => _exporting = false);
  }

  Future<void> _save(PersonalFile file) async {
    final messenger = ScaffoldMessenger.of(context);
    final done = AppLocalizations.of(context).cvSaved;
    if (await widget.files.savePdf(file)) {
      messenger.showSnackBar(SnackBar(content: Text(done)));
    }
  }

  String _templateName(AppLocalizations l10n, CvTemplate template) =>
      switch (template) {
        CvTemplate.simple => l10n.cvTemplateSimple,
        CvTemplate.modern => l10n.cvTemplateModern,
        CvTemplate.elegant => l10n.cvTemplateElegant,
        CvTemplate.banner => l10n.cvTemplateBanner,
      };

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final theme = Theme.of(context);
    final untranslated = _cv.untranslated(_cv.language);
    final notes = [
      if (untranslated > 0) l10n.cvUntranslated(untranslated),
      if (losesLetters(_cv)) l10n.cvLostLetters,
      if (_locked) _cv.template.premium ? l10n.cvLocked : l10n.cvLockedEnglish,
    ];
    return Scaffold(
      appBar: AppBar(title: Text(l10n.cvPreview)),
      body: SafeArea(
        child: Column(
          children: [
            SingleChildScrollView(
              scrollDirection: Axis.horizontal,
              padding: const EdgeInsets.fromLTRB(16, 4, 16, 10),
              child: Row(
                spacing: 8,
                children: [
                  for (final template in CvTemplate.values)
                    CvChoice(
                      label: _templateName(l10n, template),
                      group: l10n.cvTemplate,
                      premium: template.premium,
                      selected: template == _cv.template,
                      onTap: () {
                        if (template != _cv.template) {
                          _choose(() => _cv.template = template);
                        }
                      },
                    ),
                ],
              ),
            ),
            Expanded(child: _buildPdf(l10n)),
            Padding(
              padding: const EdgeInsets.fromLTRB(20, 10, 20, 12),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  CvLanguageChoice(cv: _cv, onChanged: () => _choose(() {})),
                  if (notes.isNotEmpty)
                    Padding(
                      padding: const EdgeInsets.only(top: 8),
                      child: Text(
                        notes.join(' '),
                        style: theme.textTheme.bodySmall,
                      ),
                    ),
                  const SizedBox(height: 10),
                  if (_locked)
                    FilledButton.icon(
                      onPressed: widget.onPremium,
                      icon: const JkIcon(
                        JkIcons.crown,
                        filled: true,
                        color: JobKibarColors.white,
                      ),
                      label: Text(l10n.candidacyPremiumMore),
                    )
                  else
                    Row(
                      spacing: 10,
                      children: [
                        Expanded(
                          child: FilledButton(
                            onPressed: _pdf == null || _exporting
                                ? null
                                : () => _export(_save),
                            child: Text(
                              l10n.cvSave,
                              textAlign: TextAlign.center,
                            ),
                          ),
                        ),
                        IconButton.outlined(
                          tooltip: l10n.cvShare,
                          onPressed: _pdf == null || _exporting
                              ? null
                              : () => _export(widget.files.sharePdf),
                          style: IconButton.styleFrom(
                            minimumSize: const Size.square(54),
                          ),
                          icon: const JkIcon(JkIcons.share),
                        ),
                      ],
                    ),
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }

  Widget _buildPdf(AppLocalizations l10n) {
    if (_failed) {
      return MessageView(
        icon: JkIcons.filePdf,
        text: l10n.deviceFailed,
        actionLabel: l10n.retry,
        onAction: _print,
      );
    }
    final pdf = _pdf;
    if (pdf == null) return const Center(child: CircularProgressIndicator());
    return PdfViewer.data(
      pdf,
      key: ValueKey(_request),
      sourceName: 'cv ${identityHashCode(pdf)}',
      params: PdfViewerParams(
        backgroundColor: context.jk.chip,
        errorBannerBuilder: (context, _, _, _) =>
            MessageView(icon: JkIcons.filePdf, text: l10n.deviceFailed),
      ),
    );
  }
}
