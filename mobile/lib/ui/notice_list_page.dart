import 'package:intl/intl.dart';
import 'package:material_ui/material_ui.dart';

import '../data/account_controller.dart';
import '../data/api_client.dart';
import '../data/campaign.dart';
import '../data/campaign_feed.dart';
import '../data/models.dart';
import '../data/notice_list_controller.dart';
import '../data/notice_query.dart';
import '../l10n/app_localizations.dart';
import 'brand/icons.dart';
import 'campaign_card.dart';
import 'favorite_button.dart';
import 'filter_page.dart';
import 'links.dart';
import 'message_view.dart';
import 'notice_card.dart';
import 'theme.dart';

/// Offres publiées, avec leur tri et leurs filtres.
class NoticeListPage extends StatelessWidget {
  const NoticeListPage({
    super.key,
    required this.api,
    required this.account,
    required this.controller,
    required this.campaigns,
    required this.openLink,
    required this.onBack,
    required this.onNotice,
    required this.onCreateAlert,
    required this.onRefresh,
  });

  final ApiClient api;
  final AccountController account;
  final NoticeListController controller;
  final CampaignFeed campaigns;
  final OpenLink openLink;
  final VoidCallback onBack;
  final ValueChanged<NoticeSummary> onNotice;
  final VoidCallback onCreateAlert;
  final Future<void> Function() onRefresh;

  Future<void> _openFilters(BuildContext context) async {
    final choice = await Navigator.of(context).push<FilterChoice>(
      MaterialPageRoute(
        builder: (_) => FilterPage(api: api, controller: controller),
      ),
    );
    if (choice != null) {
      controller.applyFilters(choice.countries, choice.filters);
    }
  }

  bool _onScroll(ScrollNotification notification) {
    // Après un échec, la suite n'est redemandée que par le bouton « Réessayer ».
    if (notification.metrics.axis == Axis.vertical &&
        notification.metrics.extentAfter < 600 &&
        controller.moreFailure == null) {
      controller.loadMore();
    }
    return false;
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return ListenableBuilder(
      listenable: Listenable.merge([controller, campaigns]),
      builder: (context, _) => Scaffold(
        appBar: AppBar(
          leading: BackButton(onPressed: onBack),
          title: Text(l10n.noticesTitle),
          actions: [
            IconButton(
              tooltip: l10n.filters,
              onPressed: () => _openFilters(context),
              icon: Badge(
                isLabelVisible: controller.query.filterCount > 0,
                label: Text('${controller.query.filterCount}'),
                child: const JkIcon(JkIcons.filter, size: 30, strokeWidth: 1.7),
              ),
            ),
            const SizedBox(width: 10),
          ],
        ),
        body: RefreshIndicator(
          onRefresh: onRefresh,
          child: NotificationListener<ScrollNotification>(
            onNotification: _onScroll,
            child: CustomScrollView(
              physics: const AlwaysScrollableScrollPhysics(),
              slivers: [
                SliverToBoxAdapter(child: _buildCriteria(l10n)),
                ..._buildResults(l10n),
              ],
            ),
          ),
        ),
      ),
    );
  }

  Widget _buildCriteria(AppLocalizations l10n) {
    final query = controller.query;
    return Padding(
      padding: const EdgeInsetsDirectional.fromSTEB(22, 8, 16, 8),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Wrap(
            alignment: WrapAlignment.spaceBetween,
            crossAxisAlignment: WrapCrossAlignment.center,
            spacing: 8,
            children: [
              if (controller.notices.isEmpty)
                const SizedBox.shrink()
              else
                Text(
                  l10n.resultCount(
                    controller.total,
                    NumberFormat.decimalPattern(l10n.localeName)
                        .format(controller.total),
                  ),
                  style: const TextStyle(fontSize: 15.5),
                ),
              _SortMenu(controller: controller),
            ],
          ),
          if (!query.withoutDates().isDefault)
            Wrap(
              spacing: 8,
              crossAxisAlignment: WrapCrossAlignment.center,
              children: [
                if (query.keywords.isNotEmpty)
                  InputChip(
                    label: Text(query.keywords),
                    onDeleted: () => controller.search(''),
                    deleteIcon: const JkIcon(JkIcons.close, size: 18),
                    deleteButtonTooltipMessage: l10n.clearSearch,
                    backgroundColor: JobKibarColors.chip,
                    side: BorderSide.none,
                    shape: const StadiumBorder(),
                  ),
                TextButton.icon(
                  onPressed: onCreateAlert,
                  style: TextButton.styleFrom(
                    padding: const EdgeInsets.symmetric(horizontal: 4),
                    minimumSize: const Size(48, 48),
                  ),
                  icon: const JkIcon(JkIcons.bell, size: 20),
                  label: Text(l10n.alertCreate),
                ),
              ],
            ),
        ],
      ),
    );
  }

  List<Widget> _buildResults(AppLocalizations l10n) {
    final notices = controller.notices;
    if (notices.isEmpty) {
      final failure = controller.failure;
      final Widget child;
      if (!controller.started) {
        // Onglet pas encore ouvert : une animation cachée tournerait pour rien.
        child = const SizedBox.shrink();
      } else if (controller.loading) {
        child = const Center(child: CircularProgressIndicator());
      } else if (failure != null) {
        child = FailureView(failure: failure, onRetry: controller.refresh);
      } else {
        final filtered = !controller.query.isDefault;
        child = MessageView(
          icon: JkIcons.searchOff,
          title: filtered ? l10n.emptyTitle : null,
          text: filtered ? l10n.emptyFiltered : l10n.emptyAll,
          actionLabel: filtered ? l10n.resetSearch : null,
          onAction: controller.reset,
        );
      }
      return [SliverFillRemaining(hasScrollBody: false, child: child)];
    }
    final entries = withCampaigns(notices, campaigns.campaigns);
    return [
      if (controller.failure case final failure?)
        SliverToBoxAdapter(
          child: InlineFailure(failure: failure, onRetry: controller.refresh),
        ),
      SliverList.separated(
        itemCount: entries.length,
        separatorBuilder: (_, _) => const Divider(indent: 16, endIndent: 16),
        itemBuilder: (context, index) => switch (entries[index]) {
          CampaignEntry(:final campaign) => Padding(
            padding: const EdgeInsets.fromLTRB(14, 10, 14, 14),
            child: CampaignCard(
              key: ValueKey(campaign.id),
              campaign: campaign,
              feed: campaigns,
              openLink: openLink,
            ),
          ),
          NoticeEntry(:final notice) => NoticeCard(
            key: ValueKey(notice.id),
            notice: notice,
            action: FavoriteButton(account: account, noticeId: notice.id),
            onTap: () => onNotice(notice),
          ),
        },
      ),
      SliverToBoxAdapter(child: _buildFooter()),
    ];
  }

  Widget _buildFooter() {
    if (controller.moreFailure case final failure?) {
      return InlineFailure(failure: failure, onRetry: controller.loadMore);
    }
    return SizedBox(
      height: 72,
      child: controller.loadingMore
          ? const Center(child: CircularProgressIndicator())
          : null,
    );
  }
}

class _SortMenu extends StatelessWidget {
  const _SortMenu({required this.controller});

  final NoticeListController controller;

  static String _label(AppLocalizations l10n, NoticeSort sort) =>
      switch (sort) {
        NoticeSort.recent => l10n.sortRecent,
        NoticeSort.deadline => l10n.sortDeadline,
        NoticeSort.relevance => l10n.sortRelevance,
      };

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return MenuAnchor(
      menuChildren: [
        for (final sort in NoticeSort.values)
          if (sort != NoticeSort.relevance ||
              controller.query.keywords.isNotEmpty)
            MenuItemButton(
              onPressed: () => controller.sortBy(sort),
              child: Text(_label(l10n, sort)),
            ),
      ],
      builder: (context, menu, _) => OutlinedButton(
        onPressed: () => menu.isOpen ? menu.close() : menu.open(),
        style: OutlinedButton.styleFrom(
          foregroundColor: JobKibarColors.ink,
          minimumSize: const Size(48, 42),
          padding: const EdgeInsets.symmetric(horizontal: 15),
          shape: const RoundedRectangleBorder(
            borderRadius: BorderRadius.all(Radius.circular(17)),
          ),
          side: const BorderSide(color: JobKibarColors.border),
          textStyle: const TextStyle(fontFamily: 'Roboto', fontSize: 15),
        ),
        child: Row(
          mainAxisSize: MainAxisSize.min,
          children: [
            Flexible(child: Text(_label(l10n, controller.query.sort))),
            const SizedBox(width: 9),
            const JkIcon(JkIcons.chevronDown, size: 20, strokeWidth: 2.2),
          ],
        ),
      ),
    );
  }
}
