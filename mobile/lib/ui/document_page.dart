import 'dart:async';
import 'dart:typed_data';

import 'package:material_ui/material_ui.dart';
import 'package:pdfrx/pdfrx.dart';

import '../data/api_client.dart';
import '../data/models.dart';
import '../l10n/app_localizations.dart';
import 'brand/icons.dart';
import 'formats.dart';
import 'links.dart';
import 'message_view.dart';

/// Lecture d'un PDF d'origine. Le fichier reste en mémoire : rien n'est enregistré sans « Télécharger ».
class DocumentPage extends StatefulWidget {
  const DocumentPage({
    super.key,
    required this.api,
    required this.noticeId,
    required this.document,
    required this.openLink,
  });

  final ApiClient api;
  final String noticeId;
  final NoticeDocument document;
  final OpenLink openLink;

  @override
  State<DocumentPage> createState() => _DocumentPageState();
}

class _DocumentPageState extends State<DocumentPage> {
  /// Quitter la page interrompt le téléchargement, pour ne pas consommer de données inutilement.
  final _closed = Completer<void>();
  Uint8List? _content;
  int _received = 0;
  ApiFailure? _failure;

  @override
  void initState() {
    super.initState();
    _load();
  }

  @override
  void dispose() {
    _closed.complete();
    super.dispose();
  }

  Future<void> _load() async {
    setState(() {
      _failure = null;
      _received = 0;
    });
    try {
      final content = await widget.api.document(
        widget.noticeId,
        widget.document,
        abort: _closed.future,
        onProgress: (received) {
          if (mounted) setState(() => _received = received);
        },
      );
      if (mounted) setState(() => _content = content);
    } on ApiException catch (error) {
      if (mounted) setState(() => _failure = error.failure);
    }
  }

  /// Le navigateur du téléphone enregistre le fichier dans « Téléchargements », sans autorisation à demander.
  void _download() => openNoticeLink(
    context,
    widget.openLink,
    '${widget.api.documentUri(widget.noticeId, widget.document.id)}',
  );

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final content = _content;
    final failure = _failure;
    return Scaffold(
      appBar: AppBar(
        title: Text(documentKindLabel(l10n, widget.document.kind)),
        actions: [
          IconButton(
            onPressed: _download,
            icon: const JkIcon(JkIcons.download),
            tooltip: l10n.documentDownload,
          ),
        ],
      ),
      body: SafeArea(
        child: content != null
            ? _Viewer(
                content: content,
                document: widget.document,
                openLink: widget.openLink,
                onDownload: _download,
              )
            : failure != null
            ? FailureView(failure: failure, onRetry: _load)
            : _Progress(received: _received, total: widget.document.size),
      ),
    );
  }
}

class _Viewer extends StatelessWidget {
  const _Viewer({
    required this.content,
    required this.document,
    required this.openLink,
    required this.onDownload,
  });

  final Uint8List content;
  final NoticeDocument document;
  final OpenLink openLink;
  final VoidCallback onDownload;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return PdfViewer.data(
      content,
      sourceName: document.id,
      params: PdfViewerParams(
        backgroundColor: Theme.of(context).colorScheme.surfaceContainerHighest,
        linkHandlerParams: PdfLinkHandlerParams(
          onLinkTap: (link) {
            if (link.url case final url?) {
              openNoticeLink(context, openLink, '$url');
            }
          },
        ),
        errorBannerBuilder: (context, error, stackTrace, documentRef) =>
            MessageView(
              icon: JkIcons.filePdf,
              text: l10n.documentUnreadable,
              actionLabel: l10n.documentDownload,
              onAction: onDownload,
            ),
      ),
    );
  }
}

class _Progress extends StatelessWidget {
  const _Progress({required this.received, required this.total});

  final int received;
  final int total;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return Center(
      child: Padding(
        padding: const EdgeInsets.all(32),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            LinearProgressIndicator(
              value: received == 0 ? null : (received / total).clamp(0, 1),
              semanticsLabel: l10n.documentLoading,
            ),
            const SizedBox(height: 16),
            Text('${l10n.documentLoading} (${formatFileSize(l10n, total)})'),
          ],
        ),
      ),
    );
  }
}
