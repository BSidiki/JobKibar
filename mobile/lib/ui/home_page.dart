import 'package:collection/collection.dart';
import 'package:material_ui/material_ui.dart';

import '../data/account_controller.dart';
import '../data/phone.dart';
import '../data/campaign.dart';
import '../data/campaign_feed.dart';
import '../data/network_ads.dart';
import '../data/models.dart';
import '../data/notice_list_controller.dart';
import '../l10n/app_localizations.dart';
import 'brand/icons.dart';
import 'campaign_card.dart';
import 'network_ad_card.dart';
import 'favorite_button.dart';
import 'links.dart';
import 'message_view.dart';
import 'notice_card.dart';
import 'theme.dart';

const _recentCount = 6;

/// Rang de l'offre récente suivie des publicités.
const _campaignAfter = 1;

/// Accueil : salutation, recherche, raccourcis, Premium et offres récentes.
class HomePage extends StatelessWidget {
  const HomePage({
    super.key,
    required this.scroll,
    required this.account,
    required this.recent,
    required this.campaigns,
    required this.networkAds,
    required this.openLink,
    required this.onAlerts,
    required this.onSearch,
    required this.onTypes,
    required this.onPremium,
    required this.onSeeAll,
    required this.onNotice,
    required this.onRefresh,
  });

  final ScrollController scroll;
  final AccountController account;

  /// Offres récentes, sans aucun critère.
  final NoticeListController recent;
  final CampaignFeed campaigns;
  final NetworkAdSlots networkAds;
  final OpenLink openLink;
  final VoidCallback onAlerts;
  final ValueChanged<String> onSearch;
  final ValueChanged<Set<NoticeType>> onTypes;
  final VoidCallback onPremium;
  final VoidCallback onSeeAll;
  final ValueChanged<NoticeSummary> onNotice;
  final Future<void> Function() onRefresh;

  @override
  Widget build(BuildContext context) => Scaffold(
    body: RefreshIndicator(
      onRefresh: onRefresh,
      edgeOffset: MediaQuery.paddingOf(context).top,
      child: ListView(
        controller: scroll,
        padding: EdgeInsets.zero,
        physics: const AlwaysScrollableScrollPhysics(),
        keyboardDismissBehavior: ScrollViewKeyboardDismissBehavior.onDrag,
        children: [
          SizedBox(height: MediaQuery.paddingOf(context).top + 14),
          ListenableBuilder(
            listenable: account,
            builder: (context, _) =>
                _Greeting(account: account, onAlerts: onAlerts),
          ),
          Padding(
            padding: const EdgeInsets.fromLTRB(20, 18, 20, 22),
            child: _SearchField(onSearch: onSearch),
          ),
          _Categories(onTypes: onTypes),
          ListenableBuilder(
            listenable: account,
            builder: (context, _) => account.premiumProposed
                ? _PremiumBanner(onTap: onPremium)
                : const SizedBox.shrink(),
          ),
          _SectionHeader(onSeeAll: onSeeAll),
          ListenableBuilder(
            listenable: Listenable.merge([recent, campaigns, networkAds]),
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
        for (final (index, notice)
            in recent.notices.take(_recentCount).indexed) ...[
          NoticeCard(
            key: ValueKey(notice.id),
            notice: notice,
            action: SaveButton(account: account, noticeId: notice.id),
            onTap: () => onNotice(notice),
          ),
          const Divider(indent: 20, endIndent: 20),
          // Après les premières offres, dont elles restent ainsi séparées.
          if (index == _campaignAfter && campaigns.campaigns.isNotEmpty) ...[
            _CampaignPager(
              // De nouvelles publicités repartent de la première.
              key: ValueKey(campaigns.campaigns.first.id),
              feed: campaigns,
              openLink: openLink,
            ),
            const SizedBox(height: 12),
            const Divider(indent: 20, endIndent: 20),
          ] else if (index == _campaignAfter &&
              campaigns.networkOpen &&
              networkAds.isOpen(0)) ...[
            Padding(
              padding: const EdgeInsets.fromLTRB(12, 14, 12, 14),
              child: NetworkAdCard(slots: networkAds, slot: 0),
            ),
            const Divider(indent: 20, endIndent: 20),
          ],
        ],
      ],
    );
  }
}

/// « Bonjour, » puis les prénoms en vert, et la cloche des notifications.
class _Greeting extends StatelessWidget {
  const _Greeting({required this.account, required this.onAlerts});

  final AccountController account;
  final VoidCallback onAlerts;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final theme = Theme.of(context);
    final unseen = account.unseenNotifications;
    final name = switch (account.name) {
      final name? => greetingNameOf(name),
      null => l10n.homeGuest,
    };
    return Padding(
      padding: const EdgeInsetsDirectional.fromSTEB(20, 0, 10, 0),
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Expanded(
            child: MergeSemantics(
              child: Semantics(
                header: true,
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      l10n.homeHello,
                      style: theme.textTheme.bodyLarge?.copyWith(fontSize: 18),
                    ),
                    Text(
                      '$name 👋',
                      maxLines: 2,
                      overflow: TextOverflow.ellipsis,
                      style: theme.textTheme.titleLarge?.copyWith(
                        fontSize: 23,
                        color: context.jk.primary,
                      ),
                    ),
                  ],
                ),
              ),
            ),
          ),
          IconButton(
            tooltip: unseen == 0
                ? l10n.notifications
                : '${l10n.notifications} : ${l10n.notificationsUnseen(unseen)}',
            onPressed: onAlerts,
            icon: Stack(
              clipBehavior: Clip.none,
              children: [
                const JkIcon(JkIcons.bell, size: 32, strokeWidth: 1.8),
                if (unseen > 0)
                  Positioned(
                    top: 0,
                    right: 1,
                    child: Container(
                      width: 13,
                      height: 13,
                      decoration: BoxDecoration(
                        color: const Color(0xFFE80C14),
                        shape: BoxShape.circle,
                        border: Border.all(
                          color: context.jk.surface,
                          width: 1.5,
                        ),
                      ),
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
    return TextField(
      controller: _text,
      maxLength: 100,
      textInputAction: TextInputAction.search,
      onSubmitted: (_) => _submit(),
      decoration: InputDecoration(
        hintText: l10n.searchHint,
        hintStyle: TextStyle(color: context.jk.placeholder),
        hintMaxLines: 1,
        counterText: '',
        contentPadding: const EdgeInsets.symmetric(vertical: 15),
        prefixIcon: IconButton(
          tooltip: l10n.searchAction,
          onPressed: _submit,
          icon: JkIcon(
            JkIcons.search,
            size: 26,
            strokeWidth: 2.2,
            color: context.jk.ink,
          ),
        ),
      ),
    );
  }
}

/// Raccourcis ronds vers chaque sorte d'offre, trois par ligne.
class _Categories extends StatelessWidget {
  const _Categories({required this.onTypes});

  final ValueChanged<Set<NoticeType>> onTypes;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final categories = [
      (
        l10n.tileJobs,
        JkIcons.briefcase,
        0xFFC9F2D6,
        0xFF0B7A33,
        NoticeType.jobs,
      ),
      (
        l10n.tileInternships,
        JkIcons.clipboard,
        0xFFE3D6FA,
        0xFF4B2A9B,
        {NoticeType.stage},
      ),
      (
        l10n.tileContests,
        JkIcons.trophy,
        0xFFDCCFFA,
        0xFF3F1D9E,
        {NoticeType.concours},
      ),
      (
        l10n.tileTrainings,
        JkIcons.school,
        0xFFD9E4FF,
        0xFF1D3FC4,
        {NoticeType.formation},
      ),
      (
        l10n.tileScholarships,
        JkIcons.coins,
        0xFFFFE3BD,
        0xFFB05300,
        {NoticeType.bourse},
      ),
      (
        l10n.tileOthers,
        JkIcons.category,
        0xFFFFD6D6,
        0xFFC4161C,
        NoticeType.others,
      ),
    ];
    return Padding(
      padding: const EdgeInsets.symmetric(horizontal: 14),
      child: Column(
        children: [
          for (final row in categories.slices(3))
            Row(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                for (final (label, icon, background, color, types) in row)
                  Expanded(
                    child: Semantics(
                      button: true,
                      child: InkWell(
                        borderRadius: BorderRadius.circular(16),
                        onTap: () => onTypes(types),
                        child: Padding(
                          padding: const EdgeInsets.fromLTRB(4, 4, 4, 14),
                          child: Column(
                            children: [
                              Container(
                                width: 62,
                                height: 62,
                                alignment: Alignment.center,
                                decoration: BoxDecoration(
                                  color: Color(background),
                                  shape: BoxShape.circle,
                                ),
                                child: JkIcon(
                                  icon,
                                  size: 33,
                                  color: Color(color),
                                ),
                              ),
                              const SizedBox(height: 8),
                              // Trois raccourcis tiennent sur une ligne à toute taille de texte.
                              FittedBox(
                                fit: BoxFit.scaleDown,
                                child: Text(
                                  label,
                                  style: const TextStyle(
                                    fontFamily: 'Poppins',
                                    fontWeight: FontWeight.w500,
                                    fontSize: 15,
                                  ),
                                ),
                              ),
                            ],
                          ),
                        ),
                      ),
                    ),
                  ),
              ],
            ),
        ],
      ),
    );
  }
}

/// Présente Premium à qui n'est pas abonné. Mène à la page de l'application, qui n'a ni prix ni bouton d'achat.
class _PremiumBanner extends StatelessWidget {
  const _PremiumBanner({required this.onTap});

  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final theme = jobKibarTheme();
    return Padding(
      padding: const EdgeInsets.fromLTRB(20, 4, 20, 8),
      child: Material(
        clipBehavior: Clip.antiAlias,
        borderRadius: BorderRadius.circular(16),
        child: Ink(
          decoration: const BoxDecoration(
            gradient: LinearGradient(
              colors: [Color(0xFFFFD84A), Color(0xFFFBC22D)],
            ),
          ),
          child: Semantics(
            button: true,
            child: InkWell(
              onTap: onTap,
              child: Padding(
                padding: const EdgeInsets.fromLTRB(18, 16, 14, 16),
                child: Row(
                  children: [
                    Expanded(
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Text(
                            l10n.homePremium,
                            style: theme.textTheme.titleMedium?.copyWith(
                              fontSize: 17,
                            ),
                          ),
                          const SizedBox(height: 4),
                          Text(
                            l10n.homePremiumText,
                            style: theme.textTheme.bodyMedium?.copyWith(
                              fontSize: 14.5,
                            ),
                          ),
                        ],
                      ),
                    ),
                    const SizedBox(width: 12),
                    const JkIcon(
                      JkIcons.crown,
                      size: 66,
                      filled: true,
                      color: Color(0xFFE58A00),
                    ),
                  ],
                ),
              ),
            ),
          ),
        ),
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
                            ? context.jk.primary
                            : context.jk.border,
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
            style: TextButton.styleFrom(minimumSize: const Size(48, 48)),
            child: Text(l10n.seeAll),
          ),
        ],
      ),
    );
  }
}
