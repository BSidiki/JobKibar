import 'dart:math';

import 'package:material_ui/material_ui.dart';

import '../data/network_ads.dart';
import '../l10n/app_localizations.dart';
import 'theme.dart';

/// Hauteur d'une annonce de la régie : tous ses textes y tiennent, même en grands caractères. Les marges et les tailles sont
/// celles de `android/app/src/main/res/layout/native_ad.xml`.
double networkAdHeight(TextScaler scaler) {
  const line = 1.3;
  return 36 +
      max(120, 36 + 6 + line * 3 * scaler.scale(15.5)) +
      10 +
      max(44, line * 2 * scaler.scale(13.5)) +
      14;
}

/// Annonce de la régie. Sa place est réservée dès la demande : une annonce qui repousserait les offres en arrivant se
/// ferait toucher par erreur.
class NetworkAdCard extends StatelessWidget {
  const NetworkAdCard({super.key, required this.slots, required this.slot});

  final NetworkAdSlots slots;
  final int slot;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    slots.load(slot, badge: l10n.adBadge, label: l10n.adLabel);
    return SizedBox(
      height: networkAdHeight(MediaQuery.textScalerOf(context)),
      child: ListenableBuilder(
        listenable: slots,
        builder: (context, _) {
          final ad = slots.ad(slot);
          // Sous la page de démarrage ou dans un onglet masqué, elle serait comptée sans avoir été vue.
          return ad != null && Visibility.of(context)
              ? ad.view
              : DecoratedBox(
                  decoration: const BoxDecoration(
                    color: JobKibarColors.adLight,
                    borderRadius: BorderRadius.all(Radius.circular(14)),
                  ),
                  child: Center(
                    child: Text(
                      l10n.adLabel,
                      style: Theme.of(context).textTheme.bodySmall,
                    ),
                  ),
                );
        },
      ),
    );
  }
}
