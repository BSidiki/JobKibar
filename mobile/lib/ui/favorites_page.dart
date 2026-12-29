import 'package:material_ui/material_ui.dart';

import '../data/account_controller.dart';
import '../data/api_client.dart';
import '../data/models.dart';
import '../l10n/app_localizations.dart';
import 'brand/icons.dart';
import 'favorite_button.dart';
import 'message_view.dart';
import 'notice_card.dart';
import 'sign_in_page.dart';

/// Avis favoris, du plus récemment ajouté au plus ancien.
class FavoritesPage extends StatefulWidget {
  const FavoritesPage({
    super.key,
    required this.account,
    required this.onBack,
    required this.onNotice,
  });

  final AccountController account;
  final VoidCallback onBack;

  /// Ouvre l'avis qui porte cet identifiant.
  final ValueChanged<String> onNotice;

  @override
  State<FavoritesPage> createState() => _FavoritesPageState();
}

class _FavoritesPageState extends State<FavoritesPage> {
  List<Favorite>? _favorites;
  ApiFailure? _failure;

  @override
  void initState() {
    super.initState();
    if (widget.account.signedIn) _load();
  }

  Future<void> _load() async {
    setState(() => _failure = null);
    try {
      final favorites = await widget.account.favorites();
      if (mounted) setState(() => _favorites = favorites);
    } on ApiException catch (error) {
      if (!mounted) return;
      // Une liste déjà affichée reste lisible hors ligne.
      if (_favorites != null && widget.account.signedIn) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(
            content: Text(
              failureText(AppLocalizations.of(context), error.failure),
            ),
          ),
        );
      } else {
        setState(() {
          _favorites = null;
          _failure = error.failure;
        });
      }
    }
  }

  /// Un avis qui n'est plus publié ne pourrait pas être ajouté de nouveau : il quitte aussitôt la liste.
  Future<void> _remove(Favorite favorite) async {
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
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final favorites = _favorites;
    final failure = _failure;
    return Scaffold(
      appBar: AppBar(
        leading: BackButton(onPressed: widget.onBack),
        title: Text(l10n.favorites),
      ),
      body: SafeArea(
        child: !widget.account.signedIn
            ? MessageView(
                icon: JkIcons.heart,
                text: l10n.favoritesGuest,
                actionLabel: l10n.registerTitle,
                onAction: () => askToSignIn(context, widget.account),
              )
            : failure != null
            ? FailureView(failure: failure, onRetry: _load)
            : favorites == null
            ? const Center(child: CircularProgressIndicator())
            : favorites.isEmpty
            ? MessageView(
                icon: JkIcons.heart,
                title: l10n.favoritesNone,
                text: l10n.favoritesNoneHint,
              )
            : RefreshIndicator(
                onRefresh: _load,
                child: ListView.separated(
                  physics: const AlwaysScrollableScrollPhysics(),
                  itemCount: favorites.length,
                  separatorBuilder: (_, _) =>
                      const Divider(indent: 16, endIndent: 16),
                  itemBuilder: (_, index) => _buildItem(l10n, favorites[index]),
                ),
              ),
      ),
    );
  }

  Widget _buildItem(AppLocalizations l10n, Favorite favorite) {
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
}
