import 'dart:async';

import 'package:material_ui/material_ui.dart';

import '../data/account_controller.dart';
import '../data/api_client.dart';
import '../data/models.dart';
import '../l10n/app_localizations.dart';
import 'brand/flag.dart';
import 'brand/icons.dart';
import 'favorite_button.dart';
import 'formats.dart';
import 'message_view.dart';
import 'notice_card.dart';
import 'organization_picker_page.dart';
import 'sign_in_page.dart';
import 'tab_parts.dart';
import 'theme.dart';

enum _MenuAction { added, other, clean }

/// Avis favoris et organismes suivis.
class FavoritesPage extends StatefulWidget {
  const FavoritesPage({
    super.key,
    required this.api,
    required this.account,
    required this.onBack,
    required this.onNotice,
    required this.onOrganization,
  });

  final ApiClient api;
  final AccountController account;
  final VoidCallback onBack;

  /// Ouvre l'avis qui porte cet identifiant.
  final ValueChanged<String> onNotice;

  /// Montre les avis de cet organisme.
  final ValueChanged<Organization> onOrganization;

  @override
  State<FavoritesPage> createState() => _FavoritesPageState();
}

class _FavoritesPageState extends State<FavoritesPage> {
  /// Du plus récemment ajouté au plus ancien.
  List<Favorite>? _favorites;
  List<FollowedOrganization> _followed = const [];
  ApiFailure? _failure;
  bool _organizations = false;

  /// Par date limite pour les avis, par nom pour les organismes.
  bool _sorted = false;

  @override
  void initState() {
    super.initState();
    if (widget.account.signedIn) _load();
  }

  Future<void> _load() async {
    setState(() => _failure = null);
    try {
      final (favorites, followed) = await (
        widget.account.favorites(),
        widget.account.followedOrganizations(),
      ).wait;
      if (!mounted) return;
      setState(() {
        _favorites = favorites;
        _followed = followed;
      });
    } on ParallelWaitError catch (error) {
      final failure = failureOf(error);
      if (!mounted) return;
      // Une liste déjà affichée reste lisible hors ligne.
      if (_favorites != null && widget.account.signedIn) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(
            content: Text(failureText(AppLocalizations.of(context), failure)),
          ),
        );
      } else {
        setState(() {
          _favorites = null;
          _failure = failure;
        });
      }
    }
  }

  /// Un avis qui n'est plus publié ne pourrait pas être ajouté de nouveau : il quitte aussitôt la liste.
  Future<bool> _remove(Favorite favorite) async {
    final removed = await changeFavorite(
      context,
      widget.account,
      favorite.noticeId,
      false,
    );
    if (removed && mounted) {
      setState(
        () => _favorites = [
          for (final other in _favorites ?? const <Favorite>[])
            if (other.noticeId != favorite.noticeId) other,
        ],
      );
    }
    return removed;
  }

  Future<void> _removeClosed() async {
    for (final favorite in _closed) {
      if (!await _remove(favorite) || !mounted) return;
    }
  }

  List<Favorite> get _closed => [
    for (final favorite in _favorites ?? const <Favorite>[])
      if (!favorite.open) favorite,
  ];

  Future<void> _follow() async {
    final organization = await Navigator.of(context).push<Organization>(
      MaterialPageRoute(builder: (_) => OrganizationPickerPage(widget.api)),
    );
    if (organization == null || !mounted) return;
    if (await changeFollowed(context, widget.account, organization.id, true) &&
        mounted) {
      await _load();
    }
  }

  void _onMenu(_MenuAction action) {
    if (action == _MenuAction.clean) {
      _removeClosed();
    } else {
      setState(() => _sorted = action == _MenuAction.other);
    }
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return Scaffold(
      appBar: AppBar(
        leading: BackButton(onPressed: widget.onBack),
        title: Text(l10n.favorites),
        actions: [if (_favorites != null) _buildMenu(l10n)],
      ),
      body: _buildBody(l10n),
    );
  }

  Widget _buildMenu(AppLocalizations l10n) => PopupMenuButton<_MenuAction>(
    tooltip: l10n.favoritesMenu,
    icon: const JkIcon(JkIcons.dots, size: 26, strokeWidth: 2.2),
    onSelected: _onMenu,
    itemBuilder: (_) => [
      CheckedPopupMenuItem(
        value: _MenuAction.added,
        checked: !_sorted,
        child: Text(l10n.favoritesSortAdded),
      ),
      CheckedPopupMenuItem(
        value: _MenuAction.other,
        checked: _sorted,
        child: Text(
          _organizations ? l10n.favoritesSortName : l10n.favoritesSortDeadline,
        ),
      ),
      if (!_organizations && _closed.isNotEmpty)
        PopupMenuItem(
          value: _MenuAction.clean,
          child: Text(l10n.favoritesClean),
        ),
    ],
  );

  Widget _buildBody(AppLocalizations l10n) {
    if (!widget.account.signedIn) {
      return MessageView(
        icon: JkIcons.heart,
        text: l10n.favoritesGuest,
        actionLabel: l10n.registerTitle,
        onAction: () => askToSignIn(context, widget.account),
      );
    }
    if (_failure case final failure?) {
      return FailureView(failure: failure, onRetry: _load);
    }
    final favorites = _favorites;
    if (favorites == null) {
      return const Center(child: CircularProgressIndicator());
    }
    return Column(
      children: [
        // Un cœur vidé par erreur reste dans la liste, mais ne compte plus.
        ListenableBuilder(
          listenable: widget.account,
          builder: (context, _) => Padding(
            padding: const EdgeInsets.fromLTRB(18, 10, 18, 16),
            child: Row(
              spacing: 11,
              children: [
                _buildPill(
                  l10n.favoritesNotices(
                    favorites
                        .where(
                          (item) => widget.account.isFavorite(item.noticeId),
                        )
                        .length,
                  ),
                  organizations: false,
                ),
                _buildPill(
                  l10n.favoritesOrganizations(
                    _followed
                        .where(
                          (item) =>
                              widget.account.isFollowed(item.organization.id),
                        )
                        .length,
                  ),
                  organizations: true,
                ),
              ],
            ),
          ),
        ),
        Expanded(
          child: _organizations
              ? _buildOrganizations(l10n)
              : _buildNotices(l10n, favorites),
        ),
      ],
    );
  }

  Widget _buildPill(String label, {required bool organizations}) => Expanded(
    child: TabPill(
      label: label,
      selected: _organizations == organizations,
      padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 13),
      onTap: () => setState(() => _organizations = organizations),
    ),
  );

  Widget _buildNotices(AppLocalizations l10n, List<Favorite> favorites) {
    if (favorites.isEmpty) {
      return MessageView(
        icon: JkIcons.heart,
        title: l10n.favoritesNone,
        text: l10n.favoritesNoneHint,
      );
    }
    final shown = _sorted ? _byDeadline(favorites) : favorites;
    return RefreshIndicator(
      onRefresh: _load,
      child: ListView.builder(
        physics: const AlwaysScrollableScrollPhysics(),
        itemCount: shown.length,
        itemBuilder: (_, index) => ListCard(
          key: ValueKey(shown[index].noticeId),
          child: _buildNotice(l10n, shown[index]),
        ),
      ),
    );
  }

  /// Les avis sans date, puis ceux qui ne sont plus ouverts, viennent à la fin.
  static List<Favorite> _byDeadline(List<Favorite> favorites) {
    DateTime rank(Favorite favorite) => favorite.open
        ? favorite.notice?.deadline ?? DateTime(9998)
        : DateTime(9999);
    return [...favorites]..sort((a, b) => rank(a).compareTo(rank(b)));
  }

  Widget _buildNotice(AppLocalizations l10n, Favorite favorite) {
    final notice = favorite.notice;
    final removeButton = IconButton(
      tooltip: l10n.favoriteRemove,
      icon: const JkIcon(JkIcons.trash),
      onPressed: () => _remove(favorite),
    );
    if (notice == null) {
      return ListTile(
        contentPadding: const EdgeInsetsDirectional.only(start: 20, end: 8),
        title: Text(l10n.favoriteWithdrawn),
        trailing: removeButton,
      );
    }
    return NoticeCard(
      notice: notice,
      expired: !favorite.open,
      // Retiré par erreur, un avis ouvert peut être remis d'un second toucher.
      action: favorite.open
          ? FavoriteButton(account: widget.account, noticeId: notice.id)
          : removeButton,
      onTap: favorite.open ? () => widget.onNotice(notice.id) : null,
    );
  }

  Widget _buildOrganizations(AppLocalizations l10n) {
    if (_followed.isEmpty) {
      return MessageView(
        icon: JkIcons.bank,
        title: l10n.followedNone,
        text: l10n.followedNoneHint,
        actionLabel: l10n.organizationFollow,
        onAction: _follow,
      );
    }
    final shown = _sorted
        ? ([..._followed]..sort(
            (a, b) => a.organization.label.toLowerCase().compareTo(
              b.organization.label.toLowerCase(),
            ),
          ))
        : _followed;
    return RefreshIndicator(
      onRefresh: _load,
      child: ListView(
        physics: const AlwaysScrollableScrollPhysics(),
        children: [
          for (final followed in shown)
            ListCard(
              key: ValueKey(followed.organization.id),
              child: _OrganizationTile(
                followed: followed,
                account: widget.account,
                onTap: () => widget.onOrganization(followed.organization),
              ),
            ),
          Padding(
            padding: const EdgeInsets.all(16),
            child: OutlinedButton.icon(
              onPressed: _follow,
              icon: const JkIcon(
                JkIcons.plus,
                size: 22,
                color: JobKibarColors.primary,
              ),
              label: Text(l10n.organizationFollow),
            ),
          ),
        ],
      ),
    );
  }
}

class _OrganizationTile extends StatelessWidget {
  const _OrganizationTile({
    required this.followed,
    required this.account,
    required this.onTap,
  });

  final FollowedOrganization followed;
  final AccountController account;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final theme = Theme.of(context);
    return InkWell(
      onTap: onTap,
      child: Padding(
        padding: const EdgeInsetsDirectional.fromSTEB(20, 16, 8, 16),
        child: Row(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Padding(
              padding: const EdgeInsets.only(top: 4),
              child: switch (followed.country) {
                final country? => CountryFlag.round(country.code, size: 46),
                null => const SizedBox.square(
                  dimension: 46,
                  child: JkIcon(JkIcons.bank, size: 34),
                ),
              },
            ),
            const SizedBox(width: 18),
            Expanded(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    followed.organization.label,
                    maxLines: 3,
                    overflow: TextOverflow.ellipsis,
                    style: theme.textTheme.titleMedium,
                  ),
                  if (followed.sector case final sector?) ...[
                    const SizedBox(height: 2),
                    Text(
                      sectorLabel(l10n, sector),
                      style: theme.textTheme.bodyMedium?.copyWith(
                        fontSize: 14.5,
                        color: JobKibarColors.text,
                      ),
                    ),
                  ],
                  const SizedBox(height: 9),
                  Row(
                    children: [
                      const JkIcon(JkIcons.briefcase, size: 21),
                      const SizedBox(width: 9),
                      Flexible(
                        child: Text(
                          l10n.openNotices(followed.openNotices),
                          style: const TextStyle(fontSize: 15),
                        ),
                      ),
                    ],
                  ),
                ],
              ),
            ),
            FollowHeart(
              account: account,
              organizationId: followed.organization.id,
            ),
          ],
        ),
      ),
    );
  }
}
