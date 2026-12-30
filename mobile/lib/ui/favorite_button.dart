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
  });

  final AccountController account;
  final String noticeId;

  @override
  Widget build(BuildContext context) => _Toggle(
    account: account,
    isOn: () => account.isFavorite(noticeId),
    change: (on) => changeFavorite(context, account, noticeId, on),
    builder: (favorite, onPressed) => _heart(context, favorite, onPressed),
  );
}

/// Marque-page d'un avis dans une liste. Il ajoute aux mêmes favoris que le cœur.
class SaveButton extends StatelessWidget {
  const SaveButton({super.key, required this.account, required this.noticeId});

  final AccountController account;
  final String noticeId;

  @override
  Widget build(BuildContext context) => _Toggle(
    account: account,
    isOn: () => account.isFavorite(noticeId),
    change: (on) => changeFavorite(context, account, noticeId, on),
    builder: (saved, onPressed) {
      final l10n = AppLocalizations.of(context);
      return IconButton(
        tooltip: saved ? l10n.favoriteRemove : l10n.favoriteAdd,
        isSelected: saved,
        icon: JkIcon(
          JkIcons.bookmark,
          size: 30,
          filled: saved,
          color: saved ? context.jk.primary : context.jk.ink,
          strokeWidth: 1.7,
        ),
        onPressed: onPressed,
      );
    },
  );
}

/// Cœur d'un avis avec son nom, dans la barre du bas de sa fiche.
class FavoriteAction extends StatelessWidget {
  const FavoriteAction({
    super.key,
    required this.account,
    required this.noticeId,
    required this.builder,
  });

  final AccountController account;
  final String noticeId;
  final Widget Function(bool favorite, VoidCallback onPressed) builder;

  @override
  Widget build(BuildContext context) => _Toggle(
    account: account,
    isOn: () => account.isFavorite(noticeId),
    change: (on) => changeFavorite(context, account, noticeId, on),
    builder: builder,
  );
}

/// Cœur d'un organisme, dans la liste de ceux que l'on suit.
class FollowHeart extends StatelessWidget {
  const FollowHeart({
    super.key,
    required this.account,
    required this.organizationId,
  });

  final AccountController account;
  final String organizationId;

  @override
  Widget build(BuildContext context) => _Toggle(
    account: account,
    isOn: () => account.isFollowed(organizationId),
    change: (on) => changeFollowed(context, account, organizationId, on),
    builder: (followed, onPressed) => _heart(context, followed, onPressed),
  );
}

/// « Suivre cet organisme », sur la fiche d'un avis.
class FollowButton extends StatelessWidget {
  const FollowButton({
    super.key,
    required this.account,
    required this.organizationId,
  });

  final AccountController account;
  final String organizationId;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return _Toggle(
      account: account,
      isOn: () => account.isFollowed(organizationId),
      change: (on) => changeFollowed(context, account, organizationId, on),
      builder: (followed, onPressed) => TextButton.icon(
        onPressed: onPressed,
        // Aligné sur le texte de la page.
        style: TextButton.styleFrom(
          padding: const EdgeInsetsDirectional.only(end: 12),
          minimumSize: const Size(48, 48),
        ),
        icon: JkIcon(
          JkIcons.heart,
          size: 22,
          filled: followed,
          color: followed ? context.jk.red : context.jk.primary,
        ),
        label: Text(followed ? l10n.followedThis : l10n.followThis),
      ),
    );
  }
}

Widget _heart(BuildContext context, bool on, VoidCallback onPressed) =>
    IconButton(
      tooltip: on
          ? AppLocalizations.of(context).favoriteRemove
          : AppLocalizations.of(context).favoriteAdd,
      isSelected: on,
      icon: JkIcon(
        JkIcons.heart,
        size: 29,
        filled: on,
        color: on ? context.jk.red : context.jk.ink,
        strokeWidth: 1.7,
      ),
      onPressed: onPressed,
    );

class _Toggle extends StatelessWidget {
  const _Toggle({
    required this.account,
    required this.isOn,
    required this.change,
    required this.builder,
  });

  final AccountController account;
  final bool Function() isOn;
  final Future<void> Function(bool on) change;
  final Widget Function(bool on, VoidCallback onPressed) builder;

  Future<void> _toggle(BuildContext context) async {
    final adding = !isOn();
    if (!account.signedIn && !await askToSignIn(context, account)) return;
    if (context.mounted) await change(adding);
  }

  @override
  Widget build(BuildContext context) => ListenableBuilder(
    listenable: account,
    builder: (context, _) => builder(isOn(), () => _toggle(context)),
  );
}

/// Ajoute ou retire un favori et explique un échec. Renvoie `true` si le changement est enregistré.
Future<bool> changeFavorite(
  BuildContext context,
  AccountController account,
  String noticeId,
  bool favorite,
) => _attempt(
  context,
  () => account.setFavorite(noticeId, favorite),
  AppLocalizations.of(context).favoritesFull,
);

/// Suit un organisme ou cesse de le suivre, comme [changeFavorite].
Future<bool> changeFollowed(
  BuildContext context,
  AccountController account,
  String organizationId,
  bool followed,
) => _attempt(
  context,
  () => account.setFollowed(organizationId, followed),
  AppLocalizations.of(context).followedFull,
);

Future<bool> _attempt(
  BuildContext context,
  Future<void> Function() change,
  String full,
) async {
  final messenger = ScaffoldMessenger.of(context);
  final l10n = AppLocalizations.of(context);
  try {
    await change();
    return true;
  } on ApiException catch (error) {
    messenger
      ..hideCurrentSnackBar()
      ..showSnackBar(
        SnackBar(
          content: Text(
            error.failure == ApiFailure.conflict
                ? full
                : failureText(l10n, error.failure),
          ),
        ),
      );
    return false;
  }
}
