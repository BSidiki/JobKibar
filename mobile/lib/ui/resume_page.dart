import 'package:material_ui/material_ui.dart';
import 'package:pdfrx/pdfrx.dart';

import '../data/personal_files.dart';
import '../l10n/app_localizations.dart';
import 'brand/icons.dart';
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

/// CV de la personne, gardé sur ce téléphone seulement.
class ResumePage extends StatelessWidget {
  const ResumePage({super.key, required this.files});

  final PersonalFiles files;

  void _open(BuildContext context, PersonalFile file) =>
      Navigator.of(context).push<void>(
        MaterialPageRoute(
          builder: (context) => Scaffold(
            appBar: AppBar(title: Text(AppLocalizations.of(context).resume)),
            body: SafeArea(
              child: PdfViewer.data(
                file.content,
                sourceName: '${file.name} ${identityHashCode(file.content)}',
                params: PdfViewerParams(
                  backgroundColor: JobKibarColors.chip,
                  errorBannerBuilder: (context, _, _, _) => MessageView(
                    icon: JkIcons.filePdf,
                    text: AppLocalizations.of(context).deviceFailed,
                  ),
                ),
              ),
            ),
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
                  color: JobKibarColors.primarySoft,
                  borderRadius: BorderRadius.circular(14),
                ),
                child: Text(l10n.resumeInfo, style: theme.textTheme.bodyMedium),
              ),
              const SizedBox(height: 20),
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
                FilledButton(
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
                FilledButton(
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
