import 'package:material_ui/material_ui.dart';

import '../l10n/app_localizations.dart';

/// Ouvre une adresse hors de l'application ; renvoie `false` si aucune application ne le peut.
typedef OpenLink = Future<bool> Function(Uri uri);

/// Propose à la personne de partager un texte avec une autre application.
typedef ShareText = Future<void> Function(String text);

/// Ouvre un lien, uniquement en http ou https, et prévient en cas d'échec. Renvoie vrai s'il s'est ouvert.
Future<bool> openNoticeLink(
  BuildContext context,
  OpenLink openLink,
  String address,
) async {
  final messenger = ScaffoldMessenger.of(context);
  final message = AppLocalizations.of(context).linkFailed;
  final uri = Uri.tryParse(address);
  var opened = false;
  if (uri != null && (uri.isScheme('https') || uri.isScheme('http'))) {
    try {
      opened = await openLink(uri);
    } on Exception {
      opened = false;
    }
  }
  if (!opened) messenger.showSnackBar(SnackBar(content: Text(message)));
  return opened;
}
