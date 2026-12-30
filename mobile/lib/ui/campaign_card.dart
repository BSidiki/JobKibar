import 'dart:math';
import 'dart:typed_data';

import 'package:material_ui/material_ui.dart';

import '../data/campaign.dart';
import '../data/campaign_feed.dart';
import '../l10n/app_localizations.dart';
import 'links.dart';
import 'theme.dart';

const _advertiserSize = 17.0;
const _titleSize = 16.5;
const _textSize = 13.5;
const _lineHeight = 1.3;

/// Hauteur commune des publicités de l'accueil : tous leurs textes y tiennent, même en grands caractères.
double campaignHeight(TextScaler scaler) => max(
  146,
  52 +
      _lineHeight *
          (scaler.scale(_advertiserSize) +
              2 * scaler.scale(_titleSize) +
              scaler.scale(_textSize)),
);

/// Publicité. Son fond doré et son étiquette « Pub » la distinguent toujours d'un avis.
class CampaignCard extends StatefulWidget {
  const CampaignCard({
    super.key,
    required this.campaign,
    required this.feed,
    required this.openLink,
    this.height,
  });

  final Campaign campaign;
  final CampaignFeed feed;
  final OpenLink openLink;

  /// Hauteur imposée, à l'accueil : les textes trop longs y sont coupés.
  final double? height;

  @override
  State<CampaignCard> createState() => _CampaignCardState();
}

class _CampaignCardState extends State<CampaignCard> {
  List<ScrollableState> _scrollables = const [];
  final List<ScrollPosition> _positions = [];
  bool _measuring = false;

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    _forget();
    _scrollables = [
      for (
        var ancestor = Scrollable.maybeOf(context);
        ancestor != null;
        ancestor = Scrollable.maybeOf(ancestor.context)
      )
        ancestor,
    ];
    for (final scrollable in _scrollables) {
      _positions.add(scrollable.position..addListener(_measureAfterFrame));
    }
  }

  @override
  void dispose() {
    _forget();
    super.dispose();
  }

  void _forget() {
    for (final position in _positions) {
      position.removeListener(_measureAfterFrame);
    }
    _positions.clear();
  }

  /// Au moment où le défilement change, la carte est encore à son ancienne place.
  void _measureAfterFrame() {
    if (_measuring) return;
    _measuring = true;
    WidgetsBinding.instance.addPostFrameCallback((_) {
      _measuring = false;
      _reportIfVisible();
    });
  }

  /// Une liste construit ses éléments un peu avant de les montrer, et un onglet masqué garde les siens : seul compte ce
  /// qui est visible à moitié au moins.
  void _reportIfVisible() {
    if (!mounted ||
        !Visibility.of(context) ||
        !(ModalRoute.of(context)?.isCurrent ?? true)) {
      return;
    }
    final card = _areaOf(context);
    if (card == null || card.isEmpty) return;
    var visible = card;
    for (final scrollable in _scrollables) {
      if (!scrollable.mounted) return;
      final viewport = _areaOf(scrollable.context);
      if (viewport == null) return;
      visible = visible.intersect(viewport);
      if (visible.width <= 0 || visible.height <= 0) return;
    }
    if (visible.width * visible.height >= card.width * card.height / 2) {
      widget.feed.seen(widget.campaign);
    }
  }

  static Rect? _areaOf(BuildContext context) {
    final box = context.findRenderObject();
    return box is RenderBox && box.attached && box.hasSize
        ? box.localToGlobal(Offset.zero) & box.size
        : null;
  }

  Future<void> _open(String url) async {
    if (await openNoticeLink(context, widget.openLink, url)) {
      widget.feed.opened(widget.campaign);
    }
  }

  @override
  Widget build(BuildContext context) {
    _measureAfterFrame();
    final CampaignCard(:campaign, :feed, :height) = widget;
    final l10n = AppLocalizations.of(context);
    final url = campaign.targetUrl;
    const radius = BorderRadius.all(Radius.circular(14));
    final texts = _Texts(campaign: campaign, limited: height != null);
    final image = campaign.image;
    return LightSurface(
      child: SizedBox(
        height: height,
        child: Stack(
          fit: height == null ? StackFit.passthrough : StackFit.expand,
          children: [
            Padding(
              padding: const EdgeInsets.only(top: 8),
              child: DecoratedBox(
                decoration: const BoxDecoration(
                  borderRadius: radius,
                  gradient: LinearGradient(
                    colors: [JobKibarColors.adLight, JobKibarColors.adDeep],
                  ),
                ),
                child: Semantics(
                  hint: url == null ? null : l10n.adMore,
                  container: true,
                  child: Material(
                    type: MaterialType.transparency,
                    borderRadius: radius,
                    clipBehavior: Clip.antiAlias,
                    child: InkWell(
                      onTap: url == null ? null : () => _open(url),
                      child: Padding(
                        padding: const EdgeInsets.fromLTRB(18, 16, 14, 14),
                        child: image == null
                            ? Padding(
                                // Laisse sa place à l'étiquette.
                                padding: const EdgeInsets.only(right: 52),
                                child: texts,
                              )
                            : Row(
                                crossAxisAlignment: CrossAxisAlignment.center,
                                children: [
                                  Expanded(flex: 5, child: texts),
                                  const SizedBox(width: 12),
                                  Expanded(
                                    flex: 4,
                                    child: Padding(
                                      padding: const EdgeInsets.only(top: 16),
                                      child: _Banner(
                                        image: image,
                                        content: feed.image(campaign, image),
                                      ),
                                    ),
                                  ),
                                ],
                              ),
                      ),
                    ),
                  ),
                ),
              ),
            ),
            Positioned(
              top: 0,
              right: 1,
              child: ExcludeSemantics(
                child: Container(
                  padding: const EdgeInsets.symmetric(
                    horizontal: 14,
                    vertical: 7,
                  ),
                  decoration: const BoxDecoration(
                    color: JobKibarColors.adTag,
                    borderRadius: BorderRadius.all(Radius.circular(8)),
                  ),
                  child: MediaQuery.withClampedTextScaling(
                    maxScaleFactor: 1.3,
                    child: Text(
                      l10n.adBadge,
                      style: const TextStyle(
                        fontFamily: 'Poppins',
                        fontWeight: FontWeight.w600,
                        fontSize: 14,
                        height: 1.3,
                        color: JobKibarColors.ink,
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
}

class _Texts extends StatelessWidget {
  const _Texts({required this.campaign, required this.limited});

  final Campaign campaign;
  final bool limited;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final theme = Theme.of(context);
    Widget part(String text, TextStyle? style, int lines, {String? label}) =>
        Text(
          text,
          semanticsLabel: label,
          style: style?.copyWith(height: _lineHeight),
          maxLines: limited ? lines : null,
          overflow: limited ? TextOverflow.ellipsis : null,
        );

    return Column(
      mainAxisSize: MainAxisSize.min,
      mainAxisAlignment: MainAxisAlignment.center,
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        part(
          campaign.advertiser,
          theme.textTheme.titleSmall?.copyWith(
            fontSize: _advertiserSize,
            color: JobKibarColors.primaryDark,
          ),
          1,
          label: '${l10n.adLabel} · ${campaign.advertiser}',
        ),
        const SizedBox(height: 6),
        part(
          campaign.title(l10n.localeName),
          theme.textTheme.titleMedium?.copyWith(fontSize: _titleSize),
          2,
        ),
        const SizedBox(height: 4),
        part(
          campaign.text(l10n.localeName),
          theme.textTheme.bodyMedium?.copyWith(fontSize: _textSize),
          1,
        ),
      ],
    );
  }
}

/// Image entière, jamais recadrée. Garde sa place pendant le chargement ; disparaît si elle est illisible.
class _Banner extends StatelessWidget {
  const _Banner({required this.image, required this.content});

  final CampaignImage image;
  final Future<Uint8List?> content;

  @override
  Widget build(BuildContext context) => FutureBuilder(
    future: content,
    builder: (context, snapshot) {
      final bytes = snapshot.data;
      final loading = snapshot.connectionState != ConnectionState.done;
      if (!loading && bytes == null) return const SizedBox.shrink();
      return Center(
        child: AspectRatio(
          aspectRatio: image.aspectRatio,
          child: ClipRRect(
            borderRadius: BorderRadius.circular(8),
            child: bytes == null
                ? const ColoredBox(color: Color(0x33FFFFFF))
                : Image.memory(
                    bytes,
                    fit: BoxFit.cover,
                    // Le titre et le texte disent déjà l'essentiel.
                    excludeFromSemantics: true,
                    errorBuilder: (_, _, _) => const SizedBox.shrink(),
                  ),
          ),
        ),
      );
    },
  );
}
