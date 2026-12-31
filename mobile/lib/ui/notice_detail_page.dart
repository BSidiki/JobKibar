import 'package:material_ui/material_ui.dart';

import '../data/account_controller.dart';
import '../data/api_client.dart';
import '../data/campaign.dart';
import '../data/campaign_feed.dart';
import '../data/network_ads.dart';
import '../data/models.dart';
import '../l10n/app_localizations.dart';
import 'brand/flag.dart';
import 'brand/icons.dart';
import 'campaign_card.dart';
import 'network_ad_card.dart';
import 'document_page.dart';
import 'favorite_button.dart';
import 'formats.dart';
import 'links.dart';
import 'message_view.dart';
import 'report_page.dart';
import 'theme.dart';

class NoticeDetailPage extends StatefulWidget {
  const NoticeDetailPage({
    super.key,
    required this.api,
    required this.account,
    required this.noticeId,
    required this.openLink,
    required this.share,
    required this.onTrack,
    required this.onLetter,
    required this.ads,
    this.adNetwork,
  });

  final ApiClient api;
  final AccountController account;
  final String noticeId;
  final OpenLink openLink;
  final ShareText share;

  /// Ouvre le suivi de sa candidature à cet avis.
  final ValueChanged<NoticeDetail> onTrack;

  /// Ouvre la lettre de motivation pour cet avis.
  final ValueChanged<NoticeDetail> onLetter;
  final NetworkAds ads;
  final AdNetwork? adNetwork;

  @override
  State<NoticeDetailPage> createState() => _NoticeDetailPageState();
}

class _NoticeDetailPageState extends State<NoticeDetailPage> {
  late final CampaignFeed _campaigns = CampaignFeed(
    widget.api,
    widget.account,
    Placement.detail,
  );
  late final NetworkAdSlots _networkAds;
  NoticeDetail? _notice;
  ApiFailure? _failure;

  @override
  void initState() {
    super.initState();
    _networkAds = NetworkAdSlots(widget.adNetwork, widget.ads);
    _load();
  }

  @override
  void dispose() {
    _networkAds.dispose();
    _campaigns.dispose();
    super.dispose();
  }

  Future<void> _load() async {
    setState(() => _failure = null);
    widget.account.loadWritingOffer();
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

  void _read(NoticeDocument document) => Navigator.of(context).push(
    MaterialPageRoute<void>(
      builder: (_) => DocumentPage(
        api: widget.api,
        noticeId: widget.noticeId,
        document: document,
        openLink: widget.openLink,
        share: widget.share,
      ),
    ),
  );

  /// Le navigateur du téléphone enregistre le fichier dans « Téléchargements », sans autorisation à demander.
  void _download(NoticeDocument document) => openNoticeLink(
    context,
    widget.openLink,
    '${widget.api.documentUri(widget.noticeId, document.id)}',
  );

  /// Le lien partagé est celui de la source officielle.
  void _share(NoticeDetail notice) => widget.share(
    [
      notice.title,
      notice.organization.label,
      deadlineSentence(AppLocalizations.of(context), notice.deadline),
      notice.sourceUrl,
    ].join('\n'),
  );

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final notice = _notice;
    final failure = _failure;
    return Scaffold(
      appBar: AppBar(title: Text(l10n.noticeTitle)),
      body: notice != null
          ? _NoticeBody(
              account: widget.account,
              notice: notice,
              campaigns: _campaigns,
              networkAds: _networkAds,
              openLink: widget.openLink,
              onReport: _report,
              onTrack: () => widget.onTrack(notice),
              onLetter: () => widget.onLetter(notice),
              onRead: _read,
              onDownload: _download,
            )
          : failure != null
          ? FailureView(failure: failure, onRetry: _load)
          : const Center(child: CircularProgressIndicator()),
      bottomNavigationBar: notice == null
          ? null
          : _ActionBar(
              account: widget.account,
              notice: notice,
              onApply: () => openNoticeLink(
                context,
                widget.openLink,
                notice.applicationUrl ?? notice.sourceUrl,
              ),
              onRead: _read,
              onShare: () => _share(notice),
            ),
    );
  }
}

/// « Postuler / Candidater », puis PDF, Favoris et Partager, toujours à portée du pouce.
class _ActionBar extends StatelessWidget {
  const _ActionBar({
    required this.account,
    required this.notice,
    required this.onApply,
    required this.onRead,
    required this.onShare,
  });

  final AccountController account;
  final NoticeDetail notice;
  final VoidCallback onApply;
  final ValueChanged<NoticeDocument> onRead;
  final VoidCallback onShare;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    // L'avis d'origine d'abord, sinon la première pièce jointe.
    final document =
        notice.documents
            .where((document) => document.kind == DocumentKind.original)
            .firstOrNull ??
        notice.documents.firstOrNull;
    final applyButton = FilledButton(
      onPressed: onApply,
      style: _wideButton,
      child: Text(
        notice.applicationUrl == null ? l10n.openSource : l10n.apply,
        textAlign: TextAlign.center,
      ),
    );
    final actions = Row(
      children: [
        Expanded(
          child: _Action(
            icon: JkIcons.filePdf,
            label: l10n.actionPdf,
            tooltip: document == null
                ? l10n.noticePdfNone
                : documentKindLabel(l10n, document.kind),
            onPressed: document == null ? null : () => onRead(document),
          ),
        ),
        Expanded(
          child: FavoriteAction(
            account: account,
            noticeId: notice.id,
            builder: (favorite, onPressed) => _Action(
              icon: JkIcons.heart,
              label: l10n.actionFavorite,
              tooltip: favorite ? l10n.favoriteRemove : l10n.favoriteAdd,
              selected: favorite,
              onPressed: onPressed,
            ),
          ),
        ),
        Expanded(
          child: _Action(
            icon: JkIcons.share,
            label: l10n.share,
            onPressed: onShare,
          ),
        ),
      ],
    );
    return Material(
      color: context.jk.surface,
      child: SafeArea(
        top: false,
        child: Padding(
          padding: const EdgeInsets.fromLTRB(20, 8, 20, 4),
          // Téléphone à l'horizontale : une seule ligne, pour laisser sa place au texte.
          child: isShortScreen(context)
              ? Row(
                  children: [
                    Expanded(child: applyButton),
                    const SizedBox(width: 16),
                    Expanded(child: actions),
                  ],
                )
              : Column(
                  mainAxisSize: MainAxisSize.min,
                  crossAxisAlignment: CrossAxisAlignment.stretch,
                  children: [applyButton, const SizedBox(height: 4), actions],
                ),
        ),
      ),
    );
  }
}

const _wideButton = ButtonStyle(
  minimumSize: WidgetStatePropertyAll(Size(64, 56)),
  shape: WidgetStatePropertyAll(
    RoundedRectangleBorder(borderRadius: BorderRadius.all(Radius.circular(14))),
  ),
);

/// Pictogramme et son nom dessous.
class _Action extends StatelessWidget {
  const _Action({
    required this.icon,
    required this.label,
    required this.onPressed,
    this.tooltip,
    this.selected = false,
  });

  final JkIconData icon;
  final String label;

  /// Dit l'action quand le nom seul ne suffit pas.
  final String? tooltip;
  final bool selected;

  /// `null` : action impossible, affichée en gris.
  final VoidCallback? onPressed;

  @override
  Widget build(BuildContext context) {
    final color = onPressed == null ? context.jk.placeholder : context.jk.ink;
    final action = Semantics(
      button: true,
      enabled: onPressed != null,
      child: InkWell(
        onTap: onPressed,
        borderRadius: BorderRadius.circular(12),
        child: Padding(
          padding: const EdgeInsets.symmetric(vertical: 8),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              JkIcon(
                icon,
                size: 29,
                filled: selected,
                color: selected ? context.jk.red : color,
              ),
              const SizedBox(height: 4),
              FittedBox(
                fit: BoxFit.scaleDown,
                child: Text(
                  label,
                  style: TextStyle(fontSize: 14.5, color: color),
                ),
              ),
            ],
          ),
        ),
      ),
    );
    return switch (tooltip) {
      final message? => Tooltip(message: message, child: action),
      null => action,
    };
  }
}

enum _Section { description, documents, contact }

class _NoticeBody extends StatefulWidget {
  const _NoticeBody({
    required this.notice,
    required this.account,
    required this.campaigns,
    required this.networkAds,
    required this.openLink,
    required this.onReport,
    required this.onTrack,
    required this.onLetter,
    required this.onRead,
    required this.onDownload,
  });

  final NoticeDetail notice;
  final AccountController account;
  final CampaignFeed campaigns;
  final NetworkAdSlots networkAds;
  final OpenLink openLink;
  final VoidCallback onReport;
  final VoidCallback onTrack;
  final VoidCallback onLetter;
  final ValueChanged<NoticeDocument> onRead;
  final ValueChanged<NoticeDocument> onDownload;

  @override
  State<_NoticeBody> createState() => _NoticeBodyState();
}

class _NoticeBodyState extends State<_NoticeBody> {
  /// Choix du lecteur ; sans choix, la traduction s'affiche si elle est dans la langue de l'application.
  bool? _translated;
  _Section _section = _Section.description;

  @override
  Widget build(BuildContext context) {
    final notice = widget.notice;
    final l10n = AppLocalizations.of(context);
    final translation =
        (_translated ?? notice.isTranslatedInto(l10n.localeName))
        ? notice.translation
        : null;
    return ListView(
      children: [
        Padding(
          padding: const EdgeInsets.fromLTRB(20, 6, 20, 0),
          child: ClipRRect(
            borderRadius: BorderRadius.circular(16),
            child: ConstrainedBox(
              constraints: BoxConstraints(
                maxHeight: MediaQuery.sizeOf(context).height * .35,
              ),
              child: LayoutBuilder(
                builder: (context, constraints) => SizedBox(
                  height: constraints.constrainHeight(
                    constraints.maxWidth * 300 / 700,
                  ),
                  // Illustration générale : elle ne représente pas l'organisme.
                  child: Image.asset(
                    'assets/images/building.webp',
                    fit: BoxFit.cover,
                    excludeFromSemantics: true,
                  ),
                ),
              ),
            ),
          ),
        ),
        _Heading(notice: notice, title: translation?.title ?? notice.title),
        _SectionTabs(
          labels: [
            l10n.tabDescription,
            l10n.tabDocuments(notice.documents.length),
            l10n.tabContact,
          ],
          selected: _section.index,
          onSelect: (index) =>
              setState(() => _section = _Section.values[index]),
        ),
        Padding(
          padding: const EdgeInsets.fromLTRB(20, 18, 20, 0),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: switch (_section) {
              _Section.description => _buildDescription(l10n, translation),
              _Section.documents => _buildDocuments(l10n),
              _Section.contact => _buildContact(l10n),
            },
          ),
        ),
        Padding(
          padding: const EdgeInsets.fromLTRB(20, 12, 20, 12),
          child: Align(
            alignment: AlignmentDirectional.centerStart,
            child: TextButton.icon(
              onPressed: widget.onReport,
              // Aligné sur le texte de la page.
              style: TextButton.styleFrom(
                foregroundColor: context.jk.muted,
                padding: const EdgeInsetsDirectional.only(end: 12),
                minimumSize: const Size(48, 48),
              ),
              icon: const JkIcon(JkIcons.flag, size: 20),
              label: Text(l10n.reportAction),
            ),
          ),
        ),
        // Après tout le contenu officiel, dont elle reste ainsi séparée.
        ListenableBuilder(
          listenable: Listenable.merge([widget.campaigns, widget.networkAds]),
          builder: (context, _) =>
              switch (widget.campaigns.campaigns.firstOrNull) {
                final campaign? => Padding(
                  padding: const EdgeInsets.fromLTRB(14, 0, 14, 20),
                  child: CampaignCard(
                    key: ValueKey(campaign.id),
                    campaign: campaign,
                    feed: widget.campaigns,
                    openLink: widget.openLink,
                  ),
                ),
                null
                    when widget.campaigns.networkOpen &&
                        widget.networkAds.isOpen(0) =>
                  Padding(
                    padding: const EdgeInsets.fromLTRB(14, 0, 14, 20),
                    child: NetworkAdCard(slots: widget.networkAds, slot: 0),
                  ),
                null => const SizedBox.shrink(),
              },
        ),
      ],
    );
  }

  List<Widget> _buildDescription(
    AppLocalizations l10n,
    NoticeTranslation? translation,
  ) {
    final notice = widget.notice;
    final theme = Theme.of(context);
    final language = l10n.localeName;
    // Seules les informations communiquées par la source sont affichées.
    final facts = <(String, String)>[
      if (notice.type case final value?)
        (l10n.fieldType, noticeTypeLabel(l10n, value)),
      (l10n.filterDomain, notice.category.name(language)),
      if (notice.locality case final value?) (l10n.fieldLocality, value),
      if (notice.educationLevel case final value?) (l10n.fieldLevel, value),
      if (notice.positionCount case final value?)
        (l10n.fieldPositions, '$value'),
      (l10n.filterPublished, formatDate(l10n, notice.publicationDate)),
      (l10n.fieldSource, notice.sourceName),
    ];
    return [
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
        const SizedBox(height: 14),
      ] else if (notice.language.toLowerCase() != language) ...[
        Text(
          '${originalLabel(l10n, notice.language)} ${l10n.noTranslation}',
          style: theme.textTheme.bodySmall,
        ),
        const SizedBox(height: 10),
      ],
      SelectableText(
        translation?.description ?? notice.description,
        style: theme.textTheme.bodyLarge?.copyWith(height: 1.55),
      ),
      if (_mainDocument case final document?) ...[
        const SizedBox(height: 22),
        _DownloadButton(
          label: l10n.downloadNotice(formatFileSize(l10n, document.size)),
          onPressed: () => widget.onDownload(document),
        ),
      ],
      const SizedBox(height: 26),
      Semantics(
        header: true,
        child: Text(l10n.factsTitle, style: theme.textTheme.titleLarge),
      ),
      const SizedBox(height: 6),
      for (final (label, value) in facts) _Fact(label: label, value: value),
      const SizedBox(height: 10),
      _buildFollow(),
      const SizedBox(height: 10),
      ListenableBuilder(
        listenable: widget.account,
        builder: (context, _) => widget.account.writesLetters
            ? Padding(
                padding: const EdgeInsets.only(bottom: 10),
                child: OutlinedButton.icon(
                  onPressed: widget.onLetter,
                  icon: JkIcon(
                    JkIcons.fileText,
                    size: 22,
                    color: context.jk.primary,
                  ),
                  label: Text(l10n.letterWrite, textAlign: TextAlign.center),
                ),
              )
            : const SizedBox.shrink(),
      ),
      OutlinedButton.icon(
        onPressed: widget.onTrack,
        icon: JkIcon(
          JkIcons.clipboardCheck,
          size: 22,
          color: context.jk.primary,
        ),
        label: Text(l10n.candidacyTrack),
      ),
    ];
  }

  /// L'avis d'origine ; une simple pièce jointe se télécharge depuis son onglet.
  NoticeDocument? get _mainDocument => widget.notice.documents
      .where((document) => document.kind == DocumentKind.original)
      .firstOrNull;

  List<Widget> _buildDocuments(AppLocalizations l10n) {
    final documents = widget.notice.documents;
    return [
      if (documents.isEmpty) Text(l10n.documentsNone),
      for (final document in documents)
        _DocumentTile(
          document: document,
          onRead: () => widget.onRead(document),
          onDownload: () => widget.onDownload(document),
        ),
    ];
  }

  Widget _buildFollow() => Align(
    alignment: AlignmentDirectional.centerStart,
    child: FollowButton(
      account: widget.account,
      organizationId: widget.notice.organization.id,
    ),
  );

  List<Widget> _buildContact(AppLocalizations l10n) {
    final notice = widget.notice;
    final applicationUrl = notice.applicationUrl;
    return [
      _Fact(label: l10n.filterOrganization, value: notice.organization.label),
      _buildFollow(),
      _Fact(
        label: l10n.fieldLocality,
        value: [
          ?notice.locality,
          notice.country.name(l10n.localeName),
        ].join(', '),
      ),
      if (applicationUrl != null)
        _LinkTile(
          icon: JkIcons.externalLink,
          title: l10n.applyWebsite,
          address: applicationUrl,
          onTap: () => openNoticeLink(context, widget.openLink, applicationUrl),
        ),
      _LinkTile(
        icon: JkIcons.fileText,
        title: applicationUrl == null ? l10n.fieldSource : l10n.openSource,
        address: notice.sourceUrl,
        onTap: () => openNoticeLink(context, widget.openLink, notice.sourceUrl),
      ),
      const SizedBox(height: 14),
      Text(l10n.contactHint, style: Theme.of(context).textTheme.bodySmall),
    ];
  }
}

/// Titre, organisme, sorte d'offre, pays et informations principales.
class _Heading extends StatelessWidget {
  const _Heading({required this.notice, required this.title});

  final NoticeDetail notice;
  final String title;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final theme = Theme.of(context);
    final country = notice.country;
    final urgent = isUrgent(notice.deadline);
    return Padding(
      padding: const EdgeInsets.fromLTRB(20, 18, 20, 14),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Semantics(
            header: true,
            child: Text(title, style: theme.textTheme.headlineSmall),
          ),
          const SizedBox(height: 8),
          _InfoRow(icon: JkIcons.bank, text: notice.organization.label),
          const SizedBox(height: 8),
          Wrap(
            spacing: 12,
            runSpacing: 8,
            children: [
              if (notice.type case final type?)
                _Tag(
                  color: context.jk.typeTag,
                  child: Text(
                    NoticeType.jobs.contains(type)
                        ? l10n.typeJob
                        : noticeTypeLabel(l10n, type),
                    style: TextStyle(
                      fontFamily: 'Poppins',
                      fontWeight: FontWeight.w500,
                      fontSize: 15,
                      color: context.jk.primary,
                    ),
                  ),
                ),
              _Tag(
                color: context.jk.tag,
                child: Row(
                  mainAxisSize: MainAxisSize.min,
                  children: [
                    CountryFlag(country.code, width: 26, height: 17),
                    const SizedBox(width: 9),
                    Text(
                      country.code,
                      semanticsLabel: country.name(l10n.localeName),
                      style: const TextStyle(fontSize: 15),
                    ),
                  ],
                ),
              ),
            ],
          ),
          const SizedBox(height: 12),
          _InfoRow(
            icon: JkIcons.calendar,
            text: deadlineSentence(l10n, notice.deadline),
            color: urgent ? context.jk.red : context.jk.ink,
          ),
          _InfoRow(
            icon: JkIcons.mapPin,
            text: l10n.detailPlace(
              notice.locality ?? country.name(l10n.localeName),
            ),
          ),
          if (notice.educationLevel case final level?)
            _InfoRow(icon: JkIcons.school, text: l10n.detailLevel(level)),
          _InfoRow(
            icon: JkIcons.check,
            text: l10n.noticeVerified,
            color: context.jk.verified,
          ),
        ],
      ),
    );
  }
}

class _Tag extends StatelessWidget {
  const _Tag({required this.color, required this.child});

  final Color color;
  final Widget child;

  @override
  Widget build(BuildContext context) => Container(
    padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 7),
    decoration: BoxDecoration(
      color: color,
      borderRadius: BorderRadius.circular(10),
    ),
    child: child,
  );
}

class _InfoRow extends StatelessWidget {
  const _InfoRow({required this.icon, required this.text, this.color});

  final JkIconData icon;
  final String text;

  /// `null` : celle du texte.
  final Color? color;

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.symmetric(vertical: 4),
    child: Row(
      children: [
        JkIcon(icon, size: 25, color: color),
        const SizedBox(width: 13),
        Expanded(
          child: Text(
            text,
            style: TextStyle(fontSize: 15.5, height: 1.3, color: color),
          ),
        ),
      ],
    ),
  );
}

class _SectionTabs extends StatelessWidget {
  const _SectionTabs({
    required this.labels,
    required this.selected,
    required this.onSelect,
  });

  final List<String> labels;
  final int selected;
  final ValueChanged<int> onSelect;

  @override
  Widget build(BuildContext context) => Material(
    color: context.jk.bar,
    child: DecoratedBox(
      decoration: BoxDecoration(
        border: Border.symmetric(
          horizontal: BorderSide(color: context.jk.line),
        ),
      ),
      child: Row(
        children: [
          for (final (index, label) in labels.indexed)
            Expanded(
              child: Semantics(
                button: true,
                selected: index == selected,
                child: InkWell(
                  onTap: () => onSelect(index),
                  child: Container(
                    height: 64,
                    alignment: Alignment.center,
                    margin: const EdgeInsets.symmetric(horizontal: 10),
                    decoration: BoxDecoration(
                      border: Border(
                        bottom: BorderSide(
                          width: 5,
                          color: index == selected
                              ? context.jk.primary
                              : Colors.transparent,
                        ),
                      ),
                    ),
                    child: FittedBox(
                      fit: BoxFit.scaleDown,
                      child: Text(
                        label,
                        style: TextStyle(
                          fontFamily: 'Poppins',
                          fontSize: 16,
                          fontWeight: index == selected
                              ? FontWeight.w600
                              : FontWeight.w500,
                          color: index == selected
                              ? context.jk.primary
                              : context.jk.ink,
                        ),
                      ),
                    ),
                  ),
                ),
              ),
            ),
        ],
      ),
    ),
  );
}

class _DownloadButton extends StatelessWidget {
  const _DownloadButton({required this.label, required this.onPressed});

  final String label;
  final VoidCallback onPressed;

  @override
  Widget build(BuildContext context) => OutlinedButton(
    onPressed: onPressed,
    style: OutlinedButton.styleFrom(
      foregroundColor: context.jk.ink,
      minimumSize: const Size(64, 66),
      padding: const EdgeInsets.symmetric(horizontal: 24, vertical: 12),
      shape: const RoundedRectangleBorder(
        borderRadius: BorderRadius.all(Radius.circular(14)),
      ),
      side: BorderSide(color: context.jk.primary, width: 1.3),
    ),
    child: Row(
      children: [
        const PdfBadge(),
        const SizedBox(width: 20),
        Expanded(child: Text(label)),
      ],
    ),
  );
}

class _DocumentTile extends StatelessWidget {
  const _DocumentTile({
    required this.document,
    required this.onRead,
    required this.onDownload,
  });

  final NoticeDocument document;
  final VoidCallback onRead;
  final VoidCallback onDownload;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return Card.outlined(
      margin: const EdgeInsets.only(bottom: 10),
      clipBehavior: Clip.antiAlias,
      child: ListTile(
        onTap: onRead,
        contentPadding: const EdgeInsetsDirectional.only(start: 14, end: 4),
        leading: const PdfBadge(),
        title: Text(documentKindLabel(l10n, document.kind)),
        subtitle: Text(
          '${document.fileName} · ${formatFileSize(l10n, document.size)}',
          maxLines: 2,
          overflow: TextOverflow.ellipsis,
        ),
        trailing: IconButton(
          tooltip: l10n.documentDownload,
          onPressed: onDownload,
          icon: const JkIcon(JkIcons.download),
        ),
      ),
    );
  }
}

class _LinkTile extends StatelessWidget {
  const _LinkTile({
    required this.icon,
    required this.title,
    required this.address,
    required this.onTap,
  });

  final JkIconData icon;
  final String title;
  final String address;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) => ListTile(
    contentPadding: EdgeInsets.zero,
    leading: JkIcon(icon, color: context.jk.primary),
    title: Text(title),
    // Le nom du site dit où mène le lien.
    subtitle: Text(Uri.tryParse(address)?.host ?? address),
    trailing: const JkIcon(JkIcons.chevronRight),
    onTap: onTap,
  );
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
  Widget build(BuildContext context) => Container(
    padding: const EdgeInsets.fromLTRB(14, 12, 14, 2),
    decoration: BoxDecoration(
      color: context.jk.primarySoft,
      borderRadius: BorderRadius.circular(12),
    ),
    child: Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text(text, style: Theme.of(context).textTheme.bodyMedium),
        TextButton.icon(
          onPressed: onPressed,
          style: TextButton.styleFrom(
            padding: const EdgeInsetsDirectional.only(end: 12),
            minimumSize: const Size(48, 48),
          ),
          icon: const JkIcon(JkIcons.language, size: 20),
          label: Text(action),
        ),
      ],
    ),
  );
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
        padding: const EdgeInsets.symmetric(vertical: 11),
        decoration: BoxDecoration(
          border: Border(bottom: BorderSide(color: context.jk.line)),
        ),
        child: Row(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Expanded(
              flex: 2,
              child: Text(
                label,
                style: theme.textTheme.bodyMedium?.copyWith(
                  color: context.jk.muted,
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
