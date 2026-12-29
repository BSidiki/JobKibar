import 'package:material_ui/material_ui.dart';

import '../data/account_controller.dart';
import '../data/api_client.dart';
import '../l10n/app_localizations.dart';
import 'brand/icons.dart';
import 'message_view.dart';
import 'sign_in_page.dart';
import 'theme.dart';

/// Cœur d'un avis. Sans compte, propose d'abord d'en créer un, puis ajoute l'avis.
class FavoriteButton extends StatelessWidget {
  const FavoriteButton({
    super.key,
    required this.account,
    required this.noticeId,
    this.outline = JobKibarColors.ink,
  });

  final AccountController account;
  final String noticeId;

  /// Contour du cœur vide.
  final Color outline;

  Future<void> _toggle(BuildContext context) async {
    final adding = !account.isFavorite(noticeId);
    if (!account.signedIn && !await askToSignIn(context, account)) return;
    if (context.mounted) {
      await changeFavorite(context, account, noticeId, adding);
    }
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return ListenableBuilder(
      listenable: account,
      builder: (context, _) {
        final favorite = account.isFavorite(noticeId);
        return IconButton(
          tooltip: favorite ? l10n.favoriteRemove : l10n.favoriteAdd,
          isSelected: favorite,
          icon: JkIcon(
            JkIcons.heart,
            size: 29,
            filled: favorite,
            color: favorite ? JobKibarColors.red : outline,
            strokeWidth: 1.7,
          ),
          onPressed: () => _toggle(context),
        );
      },
    );
  }
}

/// Ajoute ou retire un favori et explique un échec. Renvoie `true` si le changement est enregistré.
Future<bool> changeFavorite(
  BuildContext context,
  AccountController account,
  String noticeId,
  bool favorite,
) async {
  final messenger = ScaffoldMessenger.of(context);
  final l10n = AppLocalizations.of(context);
  try {
    await account.setFavorite(noticeId, favorite);
    return true;
  } on ApiException catch (error) {
    messenger
      ..hideCurrentSnackBar()
      ..showSnackBar(
        SnackBar(
          content: Text(
            error.failure == ApiFailure.conflict
                ? l10n.favoritesFull
                : failureText(l10n, error.failure),
          ),
        ),
      );
    return false;
  }
}
