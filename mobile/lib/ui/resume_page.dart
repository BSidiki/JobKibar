import 'package:material_ui/material_ui.dart';
import 'package:pdfrx/pdfrx.dart';

import '../data/account_controller.dart';
import '../data/personal_files.dart';
import '../l10n/app_localizations.dart';
import 'brand/icons.dart';
import 'cv_page.dart';
import 'document_page.dart';
import 'formats.dart';
import 'message_view.dart';
import 'theme.dart';

/// Dit en bas de l'écran pourquoi un fichier de la personne n'a pas pu servir.
Future<void> tryWithFile(
  BuildContext context,
  Future<void> Function() action,
) async {
  final l10n = AppLocalizations.of(context);
  final messenger = ScaffoldMessenger.of(context)..hideCurrentSnackBar();
  try {
    await action();
  } on ResumeRefused {
    messenger.showSnackBar(SnackBar(content: Text(l10n.resumeRefused)));
  } on Object {
    // Mémoire pleine, fichier retiré ou application de fichiers absente.
    messenger.showSnackBar(SnackBar(content: Text(l10n.deviceFailed)));
  }
}

/// CV saisi dans l'application et CV ajouté en PDF, gardés sur ce téléphone seulement.
class ResumePage extends StatelessWidget {
  const ResumePage({
    super.key,
    required this.files,
    required this.account,
    required this.onPremium,
  });

  final PersonalFiles files;
  final AccountController account;
  final Future<void> Function() onPremium;

  void _open(BuildContext context, PersonalFile file) =>
      Navigator.of(context).push<void>(
        MaterialPageRoute(
          builder: (context) => PersonalPdfPage(
            title: AppLocalizations.of(context).resume,
            file: file,
          ),
        ),
      );

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final theme = Theme.of(context);
    return Scaffold(
      appBar: AppBar(title: Text(l10n.resume)),
      body: ListenableBuilder(
        listenable: files,
        builder: (context, _) {
          final file = files.resume;
          return ListView(
            padding: const EdgeInsets.fromLTRB(20, 12, 20, 24),
            children: [
              Container(
                padding: const EdgeInsets.all(16),
                decoration: BoxDecoration(
                  color: context.jk.primarySoft,
                  borderRadius: BorderRadius.circular(14),
                ),
                child: Text(l10n.resumeInfo, style: theme.textTheme.bodyMedium),
              ),
              const SizedBox(height: 20),
              Text(l10n.cvIntro, style: theme.textTheme.bodyLarge),
              const SizedBox(height: 14),
              FilledButton(
                onPressed: () => Navigator.of(context).push<void>(
                  MaterialPageRoute(
                    builder: (_) => CvPage(
                      files: files,
                      account: account,
                      onPremium: onPremium,
                    ),
                  ),
                ),
                child: Text(files.cv == null ? l10n.cvCreate : l10n.cvEdit),
              ),
              const SizedBox(height: 28),
              const Divider(),
              const SizedBox(height: 20),
              Semantics(
                header: true,
                child: Text(l10n.cvOwnPdf, style: theme.textTheme.titleMedium),
              ),
              const SizedBox(height: 14),
              if (file != null) ...[
                Card.outlined(
                  margin: EdgeInsets.zero,
                  clipBehavior: Clip.antiAlias,
                  child: ListTile(
                    contentPadding: const EdgeInsetsDirectional.only(
                      start: 14,
                      end: 4,
                      top: 6,
                      bottom: 6,
                    ),
                    leading: const PdfBadge(),
                    title: Text(
                      file.name,
                      maxLines: 2,
                      overflow: TextOverflow.ellipsis,
                    ),
                    subtitle: Text(formatFileSize(l10n, file.content.length)),
                    trailing: IconButton(
                      tooltip: l10n.resumeRemove,
                      onPressed: () => tryWithFile(context, files.removeResume),
                      icon: const JkIcon(JkIcons.trash),
                    ),
                  ),
                ),
                const SizedBox(height: 18),
                OutlinedButton(
                  onPressed: () => _open(context, file),
                  child: Text(l10n.resumeOpen),
                ),
                const SizedBox(height: 10),
                OutlinedButton(
                  onPressed: () => tryWithFile(context, files.shareResume),
                  child: Text(l10n.resumeShare),
                ),
                const SizedBox(height: 10),
              ],
              if (file == null)
                OutlinedButton(
                  onPressed: () => tryWithFile(context, files.chooseResume),
                  child: Text(l10n.resumeAdd),
                )
              else
                OutlinedButton(
                  onPressed: () => tryWithFile(context, files.chooseResume),
                  child: Text(l10n.resumeReplace),
                ),
            ],
          );
        },
      ),
    );
  }
}

/// PDF gardé sur le téléphone, ouvert dans l'application.
class PersonalPdfPage extends StatelessWidget {
  const PersonalPdfPage({
    super.key,
    required this.title,
    required this.file,
    this.files,
  });

  final String title;
  final PersonalFile file;

  /// Permet de partager le fichier ; `null` si la page précédente le propose déjà.
  final PersonalFiles? files;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return Scaffold(
      appBar: AppBar(
        title: Text(title),
        actions: [
          if (files case final files?)
            IconButton(
              tooltip: l10n.resumeShare,
              onPressed: () => tryWithFile(context, () => files.sharePdf(file)),
              icon: const JkIcon(JkIcons.share),
            ),
        ],
      ),
      body: SafeArea(
        child: PdfViewer.data(
          file.content,
          sourceName: '${file.name} ${identityHashCode(file.content)}',
          params: PdfViewerParams(
            backgroundColor: context.jk.chip,
            errorBannerBuilder: (context, _, _, _) => MessageView(
              icon: JkIcons.filePdf,
              text: AppLocalizations.of(context).deviceFailed,
            ),
          ),
        ),
      ),
    );
  }
}
