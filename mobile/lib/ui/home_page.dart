import 'package:material_ui/material_ui.dart';

import '../data/account_controller.dart';
import '../data/phone.dart';
import '../data/campaign.dart';
import '../data/campaign_feed.dart';
import '../data/models.dart';
import '../data/notice_list_controller.dart';
import '../l10n/app_localizations.dart';
import 'brand/decor.dart';
import 'brand/icons.dart';
import 'brand/logo.dart';
import 'campaign_card.dart';
import 'favorite_button.dart';
import 'links.dart';
import 'message_view.dart';
import 'notice_card.dart';
import 'theme.dart';

const _recentCount = 6;

/// Accueil : salutation, recherche, raccourcis, publicités et offres récentes.
class HomePage extends StatelessWidget {
  const HomePage({
    super.key,
    required this.account,
    required this.recent,
    required this.campaigns,
    required this.openLink,
    required this.onMenu,
    required this.onAlerts,
    required this.onSearch,
    required this.onTypes,
    required this.onSeeAll,
    required this.onNotice,
    required this.onRefresh,
  });

  final AccountController account;

  /// Offres récentes, sans aucun critère.
  final NoticeListController recent;
  final CampaignFeed campaigns;
  final OpenLink openLink;
  final VoidCallback onMenu;
  final VoidCallback onAlerts;
  final ValueChanged<String> onSearch;
  final ValueChanged<Set<NoticeType>> onTypes;
  final VoidCallback onSeeAll;
  final ValueChanged<NoticeSummary> onNotice;
  final Future<void> Function() onRefresh;

  @override
  Widget build(BuildContext context) => Scaffold(
    body: RefreshIndicator(
      onRefresh: onRefresh,
      edgeOffset: MediaQuery.paddingOf(context).top,
      child: ListView(
        padding: EdgeInsets.zero,
        physics: const AlwaysScrollableScrollPhysics(),
        keyboardDismissBehavior: ScrollViewKeyboardDismissBehavior.onDrag,
        children: [
          _Header(
            account: account,
            onMenu: onMenu,
            onAlerts: onAlerts,
            onSearch: onSearch,
          ),
          _Tiles(onTypes: onTypes),
          const Divider(),
          ListenableBuilder(
            listenable: campaigns,
            builder: (context, _) => campaigns.campaigns.isEmpty
                ? const SizedBox(height: 4)
                : _CampaignPager(
                    // De nouvelles publicités repartent de la première.
                    key: ValueKey(campaigns.campaigns.first.id),
                    feed: campaigns,
                    openLink: openLink,
                  ),
          ),
          _SectionHeader(onSeeAll: onSeeAll),
          ListenableBuilder(
            listenable: recent,
            builder: (context, _) => _buildRecent(context),
          ),
          const SizedBox(height: 16),
        ],
      ),
    ),
  );

  Widget _buildRecent(BuildContext context) {
    final failure = recent.failure;
    if (recent.notices.isEmpty) {
      if (recent.loading) {
        return const Padding(
          padding: EdgeInsets.all(40),
          child: Center(child: CircularProgressIndicator()),
        );
      }
      return failure != null
          ? FailureView(failure: failure, onRetry: recent.refresh)
          : MessageView(
              icon: JkIcons.briefcase,
              text: AppLocalizations.of(context).emptyAll,
            );
    }
    return Column(
      children: [
        if (failure != null)
          InlineFailure(failure: failure, onRetry: recent.refresh),
        for (final notice in recent.notices.take(_recentCount)) ...[
          NoticeCard(
            key: ValueKey(notice.id),
            notice: notice,
            compact: true,
            action: FavoriteButton(
              account: account,
              noticeId: notice.id,
              outline: JobKibarColors.red,
            ),
            onTap: () => onNotice(notice),
          ),
          const Divider(indent: 20, endIndent: 20),
        ],
      ],
    );
  }
}

class _Header extends StatelessWidget {
  const _Header({
    required this.account,
    required this.onMenu,
    required this.onAlerts,
    required this.onSearch,
  });

  final AccountController account;
  final VoidCallback onMenu;
  final VoidCallback onAlerts;
  final ValueChanged<String> onSearch;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final theme = Theme.of(context);
    final width = MediaQuery.sizeOf(context).width;
    // Au-delà, l'illustration couvrirait le texte sur une tablette.
    final portrait = width.clamp(0.0, 460.0) * .6;
    return Stack(
      clipBehavior: Clip.hardEdge,
      children: [
        const Positioned(
          left: 0,
          right: 0,
          bottom: 0,
          height: 220,
          child: CustomPaint(painter: HillPainter()),
        ),
        Positioned(
          right: -portrait * .1,
          bottom: 55,
          width: portrait,
          child: Image.asset(
            'assets/images/candidate.webp',
            fit: BoxFit.fitWidth,
            excludeFromSemantics: true,
          ),
        ),
        Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            SizedBox(height: MediaQuery.paddingOf(context).top),
            ListenableBuilder(
              listenable: account,
              builder: (context, _) => _TopBar(
                unseen: account.unseenNotifications,
                onMenu: onMenu,
                onAlerts: onAlerts,
              ),
            ),
            Padding(
              padding: EdgeInsetsDirectional.fromSTEB(22, 18, width * .37, 0),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Semantics(
                    header: true,
                    child: ListenableBuilder(
                      listenable: account,
                      builder: (context, _) => Text(
                        switch (account.name) {
                          final name? => l10n.greetingName(
                            greetingNameOf(name),
                          ),
                          null => l10n.greeting,
                        },
                        style: theme.textTheme.titleLarge?.copyWith(
                          fontSize: 20,
                        ),
                      ),
                    ),
                  ),
                  const SizedBox(height: 7),
                  Text(
                    l10n.homeIntro,
                    style: theme.textTheme.bodyMedium?.copyWith(
                      fontSize: 15,
                      height: 1.6,
                    ),
                  ),
                ],
              ),
            ),
            // La colline et le téléphone restent sous le texte.
            const SizedBox(height: 106),
            Padding(
              padding: const EdgeInsets.symmetric(horizontal: 12),
              child: _SearchField(onSearch: onSearch),
            ),
            const SizedBox(height: 10),
            Container(
              height: 22,
              decoration: const BoxDecoration(
                color: JobKibarColors.white,
                borderRadius: BorderRadius.vertical(top: Radius.circular(20)),
              ),
            ),
          ],
        ),
      ],
    );
  }
}

class _TopBar extends StatelessWidget {
  const _TopBar({
    required this.unseen,
    required this.onMenu,
    required this.onAlerts,
  });

  final int unseen;
  final VoidCallback onMenu;
  final VoidCallback onAlerts;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return Padding(
      padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 10),
      child: Row(
        children: [
          IconButton(
            tooltip: l10n.menu,
            onPressed: onMenu,
            icon: const JkIcon(JkIcons.menu, size: 38, strokeWidth: 1.6),
          ),
          const Expanded(
            child: Center(child: JobKibarLogo.wordmark(width: 142)),
          ),
          IconButton(
            tooltip: unseen == 0
                ? l10n.tabAlerts
                : '${l10n.tabAlerts} : ${l10n.notificationsUnseen(unseen)}',
            onPressed: onAlerts,
            icon: Stack(
              clipBehavior: Clip.none,
              children: [
                const JkIcon(JkIcons.bell, size: 34, strokeWidth: 1.8),
                if (unseen > 0)
                  Positioned(top: -5, right: -5, child: _Badge(unseen)),
              ],
            ),
          ),
        ],
      ),
    );
  }
}

class _Badge extends StatelessWidget {
  const _Badge(this.count);

  final int count;

  @override
  Widget build(BuildContext context) => ExcludeSemantics(
    child: Container(
      constraints: const BoxConstraints(minWidth: 20, minHeight: 20),
      padding: const EdgeInsets.symmetric(horizontal: 5),
      alignment: Alignment.center,
      decoration: const BoxDecoration(
        color: Color(0xFFE80C14),
        borderRadius: BorderRadius.all(Radius.circular(10)),
      ),
      child: Text(
        count > 9 ? '9+' : '$count',
        textScaler: TextScaler.noScaling,
        style: const TextStyle(
          fontFamily: 'Poppins',
          fontWeight: FontWeight.w600,
          fontSize: 11.5,
          height: 1.2,
          color: JobKibarColors.white,
        ),
      ),
    ),
  );
}

class _SearchField extends StatefulWidget {
  const _SearchField({required this.onSearch});

  final ValueChanged<String> onSearch;

  @override
  State<_SearchField> createState() => _SearchFieldState();
}

class _SearchFieldState extends State<_SearchField> {
  final _text = TextEditingController();

  @override
  void dispose() {
    _text.dispose();
    super.dispose();
  }

  void _submit() {
    FocusScope.of(context).unfocus();
    widget.onSearch(_text.text);
    // La liste affiche et retire ces mots-clés.
    _text.clear();
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return Material(
      color: JobKibarColors.white,
      elevation: 3,
      shadowColor: const Color(0x55000000),
      shape: const StadiumBorder(),
      child: Padding(
        padding: const EdgeInsetsDirectional.fromSTEB(24, 6, 6, 6),
        child: Row(
          children: [
            Expanded(
              child: TextField(
                controller: _text,
                maxLength: 100,
                textInputAction: TextInputAction.search,
                onSubmitted: (_) => _submit(),
                style: const TextStyle(fontSize: 15.5),
                decoration: InputDecoration(
                  isCollapsed: true,
                  filled: false,
                  border: InputBorder.none,
                  enabledBorder: InputBorder.none,
                  hintText: l10n.searchHint,
                  hintStyle: const TextStyle(color: JobKibarColors.muted),
                  hintMaxLines: 1,
                  counterText: '',
                ),
              ),
            ),
            const SizedBox(width: 8),
            IconButton.filled(
              tooltip: l10n.searchAction,
              onPressed: _submit,
              style: IconButton.styleFrom(
                fixedSize: const Size(50, 45),
                minimumSize: const Size(50, 45),
                shape: const RoundedRectangleBorder(
                  borderRadius: BorderRadius.all(Radius.circular(18)),
                ),
              ),
              icon: const JkIcon(
                JkIcons.search,
                size: 28,
                strokeWidth: 2.2,
                color: JobKibarColors.white,
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _Tiles extends StatelessWidget {
  const _Tiles({required this.onTypes});

  final ValueChanged<Set<NoticeType>> onTypes;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final tiles = [
      (
        l10n.tileJobs,
        JkIcons.briefcase,
        JobKibarColors.briefcase,
        NoticeType.jobs,
      ),
      (
        l10n.tileContests,
        JkIcons.trophy,
        JobKibarColors.trophy,
        {NoticeType.concours},
      ),
      (
        l10n.tileInternships,
        JkIcons.school,
        JobKibarColors.red,
        {NoticeType.stage},
      ),
      (
        l10n.tileScholarships,
        JkIcons.coins,
        JobKibarColors.coins,
        {NoticeType.bourse},
      ),
    ];
    return Padding(
      padding: const EdgeInsets.fromLTRB(14, 0, 14, 11),
      child: Row(
        children: [
          for (final (index, (label, icon, color, types)) in tiles.indexed) ...[
            if (index > 0) const SizedBox(width: 11),
            Expanded(
              child: Material(
                color: JobKibarColors.white,
                elevation: 2,
                shadowColor: const Color(0x33000000),
                shape: const RoundedRectangleBorder(
                  borderRadius: BorderRadius.all(Radius.circular(14)),
                  side: BorderSide(color: JobKibarColors.line),
                ),
                clipBehavior: Clip.antiAlias,
                child: Semantics(
                  button: true,
                  child: InkWell(
                    onTap: () => onTypes(types),
                    child: Padding(
                      padding: const EdgeInsets.fromLTRB(4, 12, 4, 10),
                      child: Column(
                        children: [
                          JkIcon(icon, size: 48, color: color, filled: true),
                          const SizedBox(height: 7),
                          // Quatre tuiles tiennent sur une ligne à toute taille de texte.
                          FittedBox(
                            fit: BoxFit.scaleDown,
                            child: Text(
                              label,
                              style: const TextStyle(
                                fontFamily: 'Poppins',
                                fontWeight: FontWeight.w600,
                                fontSize: 14,
                                letterSpacing: -.2,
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
          ],
        ],
      ),
    );
  }
}

/// Publicités de l'accueil. Elles ne défilent jamais seules : chacune n'est comptée que si la personne l'a eue sous les
/// yeux.
class _CampaignPager extends StatefulWidget {
  const _CampaignPager({super.key, required this.feed, required this.openLink});

  final CampaignFeed feed;
  final OpenLink openLink;

  @override
  State<_CampaignPager> createState() => _CampaignPagerState();
}

class _CampaignPagerState extends State<_CampaignPager> {
  int _page = 0;

  @override
  Widget build(BuildContext context) {
    final List<Campaign> campaigns = widget.feed.campaigns;
    final height = campaignHeight(MediaQuery.textScalerOf(context));
    return Padding(
      padding: const EdgeInsets.only(top: 8),
      child: Column(
        children: [
          SizedBox(
            height: height,
            child: PageView.builder(
              itemCount: campaigns.length,
              onPageChanged: (page) => setState(() => _page = page),
              itemBuilder: (context, index) => Padding(
                padding: const EdgeInsets.symmetric(horizontal: 12),
                child: CampaignCard(
                  key: ValueKey(campaigns[index].id),
                  campaign: campaigns[index],
                  feed: widget.feed,
                  openLink: widget.openLink,
                  height: height,
                ),
              ),
            ),
          ),
          if (campaigns.length > 1)
            Padding(
              padding: const EdgeInsets.only(top: 13),
              child: Row(
                mainAxisAlignment: MainAxisAlignment.center,
                children: [
                  for (var index = 0; index < campaigns.length; index++)
                    Container(
                      width: 10,
                      height: 10,
                      margin: const EdgeInsets.symmetric(horizontal: 4.5),
                      decoration: BoxDecoration(
                        shape: BoxShape.circle,
                        color: index == _page
                            ? JobKibarColors.primary
                            : const Color(0xFFB4BABF),
                      ),
                    ),
                ],
              ),
            ),
        ],
      ),
    );
  }
}

class _SectionHeader extends StatelessWidget {
  const _SectionHeader({required this.onSeeAll});

  final VoidCallback onSeeAll;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return Padding(
      padding: const EdgeInsetsDirectional.fromSTEB(22, 12, 8, 0),
      child: Wrap(
        alignment: WrapAlignment.spaceBetween,
        crossAxisAlignment: WrapCrossAlignment.center,
        children: [
          Semantics(
            header: true,
            child: Text(
              l10n.recentNotices,
              style: Theme.of(context).textTheme.titleLarge,
            ),
          ),
          TextButton(
            onPressed: onSeeAll,
            style: TextButton.styleFrom(
              foregroundColor: JobKibarColors.ink,
              minimumSize: const Size(48, 48),
            ),
            child: Row(
              mainAxisSize: MainAxisSize.min,
              children: [
                Flexible(child: Text(l10n.seeAll)),
                const SizedBox(width: 6),
                const JkIcon(JkIcons.arrowRight, size: 20),
              ],
            ),
          ),
        ],
      ),
    );
  }
}
