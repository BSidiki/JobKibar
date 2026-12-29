import 'package:material_ui/material_ui.dart';

import '../data/account_controller.dart';
import '../data/api_client.dart';
import '../data/campaign.dart';
import '../data/campaign_feed.dart';
import '../data/models.dart';
import '../l10n/app_localizations.dart';
import 'campaign_card.dart';
import 'deadline_text.dart';
import 'document_page.dart';
import 'favorite_button.dart';
import 'formats.dart';
import 'links.dart';
import 'message_view.dart';
import 'report_page.dart';

class NoticeDetailPage extends StatefulWidget {
  const NoticeDetailPage({
    super.key,
    required this.api,
    required this.account,
    required this.noticeId,
    required this.openLink,
  });

  final ApiClient api;
  final AccountController account;
  final String noticeId;
  final OpenLink openLink;

  @override
  State<NoticeDetailPage> createState() => _NoticeDetailPageState();
}

class _NoticeDetailPageState extends State<NoticeDetailPage> {
  late final CampaignFeed _campaigns = CampaignFeed(
    widget.api,
    widget.account,
    Placement.detail,
  );
  NoticeDetail? _notice;
  ApiFailure? _failure;

  @override
  void initState() {
    super.initState();
    _load();
  }

  @override
  void dispose() {
    _campaigns.dispose();
    super.dispose();
  }

  Future<void> _load() async {
    setState(() => _failure = null);
    try {
      final notice = await widget.api.notice(widget.noticeId);
      if (!mounted) return;
      setState(() => _notice = notice);
      _campaigns.load({notice.country.code});
    } on ApiException catch (error) {
      if (mounted) setState(() => _failure = error.failure);
    }
  }

  Future<void> _report() async {
    final messenger = ScaffoldMessenger.of(context);
    final sent = await Navigator.of(context).push<bool>(
      MaterialPageRoute(
        builder: (_) => ReportPage(api: widget.api, noticeId: widget.noticeId),
      ),
    );
    if ((sent ?? false) && mounted) {
      messenger.showSnackBar(
        SnackBar(content: Text(AppLocalizations.of(context).reportSent)),
      );
    }
  }

  void _openDocument(NoticeDocument document) => Navigator.of(context).push(
    MaterialPageRoute<void>(
      builder: (_) => DocumentPage(
        api: widget.api,
        noticeId: widget.noticeId,
        document: document,
        openLink: widget.openLink,
      ),
    ),
  );

  @override
  Widget build(BuildContext context) {
    final notice = _notice;
    final failure = _failure;
    return Scaffold(
      appBar: AppBar(
        title: Text(AppLocalizations.of(context).noticeTitle),
        actions: [
          if (notice != null)
            FavoriteButton(account: widget.account, noticeId: notice.id),
        ],
      ),
      body: SafeArea(
        child: notice != null
            ? _NoticeBody(
                notice: notice,
                campaigns: _campaigns,
                openLink: widget.openLink,
                onReport: _report,
                onDocument: _openDocument,
              )
            : failure != null
            ? FailureView(failure: failure, onRetry: _load)
            : const Center(child: CircularProgressIndicator()),
      ),
    );
  }
}

class _NoticeBody extends StatefulWidget {
  const _NoticeBody({
    required this.notice,
    required this.campaigns,
    required this.openLink,
    required this.onReport,
    required this.onDocument,
  });

  final NoticeDetail notice;
  final CampaignFeed campaigns;
  final OpenLink openLink;
  final VoidCallback onReport;
  final ValueChanged<NoticeDocument> onDocument;

  @override
  State<_NoticeBody> createState() => _NoticeBodyState();
}

class _NoticeBodyState extends State<_NoticeBody> {
  /// Choix du lecteur ; sans choix, la traduction s'affiche si elle est dans la langue de l'application.
  bool? _translated;

  @override
  Widget build(BuildContext context) {
    final _NoticeBody(:notice, :openLink, :onReport, :onDocument) = widget;
    final l10n = AppLocalizations.of(context);
    final translation =
        (_translated ?? notice.isTranslatedInto(l10n.localeName))
        ? notice.translation
        : null;
    final theme = Theme.of(context);
    final language = l10n.localeName;
    // Seules les informations communiquées par la source sont affichées.
    final facts = <(String, String)>[
      (l10n.fieldCountry, notice.country.name(language)),
      if (notice.locality case final value?) (l10n.fieldLocality, value),
      (l10n.fieldCategory, notice.category.name(language)),
      if (notice.type case final value?)
        (l10n.fieldType, noticeTypeLabel(l10n, value)),
      if (notice.educationLevel case final value?) (l10n.fieldLevel, value),
      if (notice.positionCount case final value?)
        (l10n.fieldPositions, '$value'),
      (l10n.fieldPublished, formatDate(l10n, notice.publicationDate)),
      (l10n.fieldSource, notice.sourceName),
    ];
    final applicationUrl = notice.applicationUrl;
    void openSource() => openNoticeLink(context, openLink, notice.sourceUrl);
    return ListView(
      padding: const EdgeInsets.all(16),
      children: [
        Text(
          translation?.title ?? notice.title,
          style: theme.textTheme.headlineSmall?.copyWith(
            fontWeight: FontWeight.w700,
            height: 1.25,
          ),
        ),
        const SizedBox(height: 8),
        Text(notice.organization.label, style: theme.textTheme.titleMedium),
        const SizedBox(height: 12),
        if (notice.translation case final available?) ...[
          _LanguageNote(
            text: translation == null
                ? originalLabel(l10n, notice.language)
                : translatedLabel(l10n, notice.language),
            action: translation != null
                ? l10n.showOriginal
                : available.language == 'EN'
                ? l10n.readEnglishTranslation
                : l10n.readFrenchTranslation,
            onPressed: () => setState(() => _translated = translation == null),
          ),
          const SizedBox(height: 12),
        ],
        DeadlineText(notice.deadline),
        const SizedBox(height: 20),
        if (applicationUrl != null) ...[
          FilledButton.icon(
            onPressed: () => openNoticeLink(context, openLink, applicationUrl),
            icon: const Icon(Icons.open_in_new),
            label: Text(l10n.apply),
          ),
          const SizedBox(height: 8),
          OutlinedButton.icon(
            onPressed: openSource,
            icon: const Icon(Icons.article_outlined),
            label: Text(l10n.openSource),
          ),
        ] else
          FilledButton.icon(
            onPressed: openSource,
            icon: const Icon(Icons.open_in_new),
            label: Text(l10n.openSource),
          ),
        if (notice.documents.isNotEmpty) ...[
          const SizedBox(height: 16),
          for (final document in notice.documents)
            _DocumentTile(
              document: document,
              onTap: () => onDocument(document),
            ),
        ],
        const SizedBox(height: 24),
        for (final (label, value) in facts) _Fact(label: label, value: value),
        const SizedBox(height: 8),
        Align(
          alignment: AlignmentDirectional.centerStart,
          child: TextButton.icon(
            onPressed: onReport,
            // Aligné sur le texte de la page.
            style: TextButton.styleFrom(
              padding: const EdgeInsetsDirectional.only(end: 12),
            ),
            icon: const Icon(Icons.flag_outlined),
            label: Text(l10n.reportAction),
          ),
        ),
        const SizedBox(height: 24),
        Text(
          l10n.descriptionTitle,
          style: theme.textTheme.titleLarge?.copyWith(
            fontWeight: FontWeight.w600,
          ),
        ),
        const SizedBox(height: 4),
        Text(
          translation != null
              ? translatedLabel(l10n, notice.language)
              : [
                  originalLabel(l10n, notice.language),
                  if (notice.translation == null &&
                      notice.language.toLowerCase() != l10n.localeName)
                    l10n.noTranslation,
                ].join(' '),
          style: theme.textTheme.bodyMedium?.copyWith(
            color: theme.colorScheme.onSurfaceVariant,
          ),
        ),
        const SizedBox(height: 12),
        SelectableText(
          translation?.description ?? notice.description,
          style: theme.textTheme.bodyLarge?.copyWith(height: 1.5),
        ),
        const SizedBox(height: 24),
        // Après tout le contenu officiel, dont elle reste ainsi séparée.
        ListenableBuilder(
          listenable: widget.campaigns,
          builder: (context, _) =>
              switch (widget.campaigns.campaigns.firstOrNull) {
                final campaign? => Padding(
                  padding: const EdgeInsets.only(bottom: 24),
                  child: CampaignCard(
                    key: ValueKey(campaign.id),
                    campaign: campaign,
                    feed: widget.campaigns,
                    openLink: openLink,
                  ),
                ),
                null => const SizedBox.shrink(),
              },
        ),
      ],
    );
  }
}

class _DocumentTile extends StatelessWidget {
  const _DocumentTile({required this.document, required this.onTap});

  final NoticeDocument document;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return Card.outlined(
      margin: const EdgeInsets.only(bottom: 8),
      clipBehavior: Clip.antiAlias,
      child: ListTile(
        onTap: onTap,
        leading: const Icon(Icons.picture_as_pdf_outlined),
        title: Text(documentKindLabel(l10n, document.kind)),
        subtitle: Text(
          '${document.fileName} · ${formatFileSize(l10n, document.size)}',
          maxLines: 2,
          overflow: TextOverflow.ellipsis,
        ),
        trailing: const Icon(Icons.chevron_right),
      ),
    );
  }
}

/// Dit si le texte affiché est l'original ou sa traduction, et permet de passer de l'un à l'autre.
class _LanguageNote extends StatelessWidget {
  const _LanguageNote({
    required this.text,
    required this.action,
    required this.onPressed,
  });

  final String text;
  final String action;
  final VoidCallback onPressed;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Container(
      padding: const EdgeInsets.fromLTRB(12, 10, 12, 2),
      decoration: BoxDecoration(
        border: Border.all(color: theme.colorScheme.outlineVariant),
        borderRadius: BorderRadius.circular(10),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(text, style: theme.textTheme.bodyMedium),
          TextButton.icon(
            onPressed: onPressed,
            style: TextButton.styleFrom(
              padding: const EdgeInsetsDirectional.only(end: 12),
            ),
            icon: const Icon(Icons.translate),
            label: Text(action),
          ),
        ],
      ),
    );
  }
}

class _Fact extends StatelessWidget {
  const _Fact({required this.label, required this.value});

  final String label;
  final String value;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return MergeSemantics(
      child: Container(
        padding: const EdgeInsets.symmetric(vertical: 10),
        decoration: BoxDecoration(
          border: Border(
            bottom: BorderSide(color: theme.colorScheme.outlineVariant),
          ),
        ),
        child: Row(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Expanded(
              flex: 2,
              child: Text(
                label,
                style: theme.textTheme.bodyMedium?.copyWith(
                  color: theme.colorScheme.onSurfaceVariant,
                ),
              ),
            ),
            const SizedBox(width: 12),
            Expanded(
              flex: 3,
              child: Text(value, style: theme.textTheme.bodyMedium),
            ),
          ],
        ),
      ),
    );
  }
}
