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
import 'theme.dart';

/// Lecture d'un PDF d'origine. Le fichier reste en mémoire : rien n'est enregistré sans « Télécharger ».
class DocumentPage extends StatefulWidget {
  const DocumentPage({
    super.key,
    required this.api,
    required this.noticeId,
    required this.document,
    required this.openLink,
    required this.share,
  });

  final ApiClient api;
  final String noticeId;
  final NoticeDocument document;
  final OpenLink openLink;
  final ShareText share;

  @override
  State<DocumentPage> createState() => _DocumentPageState();
}

class _DocumentPageState extends State<DocumentPage> {
  /// Quitter la page interrompt le téléchargement, pour ne pas consommer de données inutilement.
  final _closed = Completer<void>();
  final _viewer = PdfViewerController();
  Uint8List? _content;

  /// Page affichée et nombre de pages ; `null` tant que le PDF n'est pas affiché.
  (int, int)? _page;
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
  void _download() => openNoticeLink(context, widget.openLink, '$_address');

  Uri get _address =>
      widget.api.documentUri(widget.noticeId, widget.document.id);

  void _share() => widget.share('${widget.document.fileName}\n$_address');

  void _showPage(int? page) {
    if (page != null && mounted) {
      setState(() => _page = (page, _viewer.pageCount));
    }
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final content = _content;
    final failure = _failure;
    return Scaffold(
      appBar: AppBar(
        title: Text(documentKindLabel(l10n, widget.document.kind)),
      ),
      body: SafeArea(
        child: Column(
          children: [
            _FileRow(name: widget.document.fileName, onShare: _share),
            Expanded(
              child: Container(
                margin: const EdgeInsets.symmetric(horizontal: 20),
                clipBehavior: Clip.antiAlias,
                foregroundDecoration: BoxDecoration(
                  border: Border.all(color: JobKibarColors.line, width: 1.5),
                  borderRadius: BorderRadius.circular(12),
                ),
                decoration: BoxDecoration(
                  borderRadius: BorderRadius.circular(12),
                ),
                child: content != null
                    ? _Viewer(
                        controller: _viewer,
                        content: content,
                        document: widget.document,
                        openLink: widget.openLink,
                        onPage: _showPage,
                      )
                    : failure != null
                    ? FailureView(failure: failure, onRetry: _load)
                    : _Progress(
                        received: _received,
                        total: widget.document.size,
                      ),
              ),
            ),
            Padding(
              padding: const EdgeInsets.fromLTRB(20, 10, 20, 8),
              child: Row(
                children: [
                  if (_page case (final page, final count)) ...[
                    _PageCount(page: page, count: count),
                    const Spacer(),
                    _RoundButton(
                      icon: JkIcons.zoomIn,
                      tooltip: l10n.documentZoom,
                      onPressed: _viewer.zoomUp,
                    ),
                    const SizedBox(width: 14),
                  ] else
                    const Spacer(),
                  _RoundButton(
                    icon: JkIcons.share,
                    tooltip: l10n.share,
                    onPressed: _share,
                  ),
                ],
              ),
            ),
            Padding(
              padding: const EdgeInsets.fromLTRB(20, 2, 20, 14),
              child: FilledButton(
                onPressed: _download,
                style: FilledButton.styleFrom(
                  minimumSize: const Size.fromHeight(56),
                  shape: const RoundedRectangleBorder(
                    borderRadius: BorderRadius.all(Radius.circular(14)),
                  ),
                ),
                child: Text(l10n.documentDownload),
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _FileRow extends StatelessWidget {
  const _FileRow({required this.name, required this.onShare});

  final String name;
  final VoidCallback onShare;

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsetsDirectional.fromSTEB(20, 4, 10, 10),
    child: Row(
      children: [
        const PdfBadge(),
        const SizedBox(width: 14),
        Expanded(
          child: Text(
            name,
            maxLines: 2,
            overflow: TextOverflow.ellipsis,
            style: Theme.of(context).textTheme.bodyLarge,
          ),
        ),
        IconButton(
          onPressed: onShare,
          tooltip: AppLocalizations.of(context).share,
          icon: const JkIcon(JkIcons.share, size: 27),
        ),
      ],
    ),
  );
}

/// Pastille rouge des fichiers PDF.
class PdfBadge extends StatelessWidget {
  const PdfBadge({super.key});

  @override
  Widget build(BuildContext context) => Container(
    width: 34,
    height: 38,
    alignment: Alignment.center,
    decoration: const BoxDecoration(
      color: Color(0xFFEE1C1F),
      borderRadius: BorderRadius.all(Radius.circular(7)),
    ),
    child: const JkIcon(JkIcons.filePdf, size: 28, color: JobKibarColors.white),
  );
}

class _PageCount extends StatelessWidget {
  const _PageCount({required this.page, required this.count});

  final int page;
  final int count;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 9),
      decoration: const ShapeDecoration(
        color: JobKibarColors.chip,
        shape: StadiumBorder(),
      ),
      child: Text(
        l10n.documentPage(page, count),
        semanticsLabel: l10n.documentPageLabel(page, count),
        style: const TextStyle(fontSize: 16),
      ),
    );
  }
}

class _RoundButton extends StatelessWidget {
  const _RoundButton({
    required this.icon,
    required this.tooltip,
    required this.onPressed,
  });

  final JkIconData icon;
  final String tooltip;
  final VoidCallback onPressed;

  @override
  Widget build(BuildContext context) => IconButton(
    onPressed: onPressed,
    tooltip: tooltip,
    style: IconButton.styleFrom(
      backgroundColor: JobKibarColors.chip,
      minimumSize: const Size.square(48),
    ),
    icon: JkIcon(icon, size: 24),
  );
}

class _Viewer extends StatelessWidget {
  const _Viewer({
    required this.controller,
    required this.content,
    required this.document,
    required this.openLink,
    required this.onPage,
  });

  final PdfViewerController controller;
  final Uint8List content;
  final NoticeDocument document;
  final OpenLink openLink;
  final ValueChanged<int?> onPage;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return PdfViewer.data(
      content,
      sourceName: document.id,
      controller: controller,
      params: PdfViewerParams(
        backgroundColor: JobKibarColors.white,
        onViewerReady: (_, controller) => onPage(controller.pageNumber ?? 1),
        onPageChanged: onPage,
        linkHandlerParams: PdfLinkHandlerParams(
          onLinkTap: (link) {
            if (link.url case final url?) {
              openNoticeLink(context, openLink, '$url');
            }
          },
        ),
        errorBannerBuilder: (context, error, stackTrace, documentRef) =>
            MessageView(icon: JkIcons.filePdf, text: l10n.documentUnreadable),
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
