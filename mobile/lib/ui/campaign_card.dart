import 'dart:math';
import 'dart:typed_data';

import 'package:material_ui/material_ui.dart';

import '../data/campaign.dart';
import '../data/campaign_feed.dart';
import '../l10n/app_localizations.dart';
import 'links.dart';
import 'theme.dart';

/// Publicité. Sa couleur et sa mention la distinguent toujours d'un avis de recrutement.
class CampaignCard extends StatefulWidget {
  const CampaignCard({
    super.key,
    required this.campaign,
    required this.feed,
    required this.openLink,
  });

  final Campaign campaign;
  final CampaignFeed feed;
  final OpenLink openLink;

  @override
  State<CampaignCard> createState() => _CampaignCardState();
}

class _CampaignCardState extends State<CampaignCard> {
  ScrollPosition? _position;
  bool _measuring = false;

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    _position?.removeListener(_measureAfterFrame);
    _position = Scrollable.maybeOf(context)?.position
      ?..addListener(_measureAfterFrame);
  }

  @override
  void dispose() {
    _position?.removeListener(_measureAfterFrame);
    super.dispose();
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

  /// La liste construit ses éléments un peu avant de les montrer : seul compte ce qui est visible à moitié au moins.
  void _reportIfVisible() {
    if (!mounted || !(ModalRoute.of(context)?.isCurrent ?? true)) return;
    final card = context.findRenderObject();
    final viewport = Scrollable.maybeOf(context)?.context.findRenderObject();
    if (card is! RenderBox || !card.hasSize || !card.attached) return;
    if (viewport is! RenderBox || !viewport.hasSize) return;
    final top = card.localToGlobal(Offset.zero, ancestor: viewport).dy;
    final visible =
        min(top + card.size.height, viewport.size.height) - max(top, 0);
    if (visible >= card.size.height / 2) widget.feed.seen(widget.campaign);
  }

  Future<void> _open(String url) async {
    if (await openNoticeLink(context, widget.openLink, url)) {
      widget.feed.opened(widget.campaign);
    }
  }

  @override
  Widget build(BuildContext context) {
    _measureAfterFrame();
    final CampaignCard(:campaign, :feed) = widget;
    final l10n = AppLocalizations.of(context);
    final theme = Theme.of(context);
    final url = campaign.targetUrl;
    return Card(
      margin: EdgeInsets.zero,
      elevation: 0,
      color: JobKibarColors.sponsored,
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(10),
        side: const BorderSide(color: JobKibarColors.sponsoredLine),
      ),
      clipBehavior: Clip.antiAlias,
      child: InkWell(
        onTap: url == null ? null : () => _open(url),
        child: Padding(
          padding: const EdgeInsets.all(16),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text.rich(
                TextSpan(
                  children: [
                    TextSpan(
                      text: l10n.adLabel,
                      style: const TextStyle(
                        color: JobKibarColors.sponsoredInk,
                        fontWeight: FontWeight.w700,
                      ),
                    ),
                    TextSpan(text: ' · ${campaign.advertiser}'),
                  ],
                ),
                style: theme.textTheme.bodySmall,
              ),
              if (campaign.image case final image?)
                _Banner(image: image, content: feed.image(campaign, image)),
              const SizedBox(height: 10),
              Text(
                campaign.title(l10n.localeName),
                style: theme.textTheme.titleMedium?.copyWith(
                  fontWeight: FontWeight.w600,
                ),
              ),
              const SizedBox(height: 4),
              Text(
                campaign.text(l10n.localeName),
                style: theme.textTheme.bodyMedium,
              ),
              if (url != null) ...[
                const SizedBox(height: 10),
                Row(
                  children: [
                    Flexible(
                      child: Text(
                        l10n.adMore,
                        style: theme.textTheme.labelLarge?.copyWith(
                          color: theme.colorScheme.primary,
                        ),
                      ),
                    ),
                    const SizedBox(width: 6),
                    Icon(
                      Icons.open_in_new,
                      size: 18,
                      color: theme.colorScheme.primary,
                    ),
                  ],
                ),
              ],
            ],
          ),
        ),
      ),
    );
  }
}

/// Garde la place de l'image pendant son chargement ; disparaît si elle est illisible.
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
      return Padding(
        padding: const EdgeInsets.only(top: 10),
        child: AspectRatio(
          aspectRatio: image.aspectRatio,
          child: ClipRRect(
            borderRadius: BorderRadius.circular(6),
            child: bytes == null
                ? const ColoredBox(color: JobKibarColors.sponsoredLine)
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
