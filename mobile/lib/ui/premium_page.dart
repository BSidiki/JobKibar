import 'package:material_ui/material_ui.dart';

import '../data/account_controller.dart';
import '../data/api_client.dart';
import '../data/premium_status.dart';
import '../l10n/app_localizations.dart';
import 'brand/icons.dart';
import 'formats.dart';
import 'message_view.dart';
import 'theme.dart';

/// État de l'abonnement et contenu de Premium.
///
/// Ni prix, ni bouton, ni lien d'achat : Google Play interdit de mener vers un autre moyen de paiement que le sien.
/// Dire que l'achat se fait sur le site est admis.
class PremiumPage extends StatefulWidget {
  const PremiumPage({super.key, required this.account});

  final AccountController account;

  @override
  State<PremiumPage> createState() => _PremiumPageState();
}

class _PremiumPageState extends State<PremiumPage> {
  late Future<PremiumStatus> _status = widget.account.premium();

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return Scaffold(
      appBar: AppBar(title: Text(l10n.premium)),
      body: SafeArea(
        child: FutureBuilder(
          future: _status,
          builder: (context, snapshot) {
            if (snapshot.connectionState != ConnectionState.done) {
              return const Center(child: CircularProgressIndicator());
            }
            final status = snapshot.data;
            if (status == null) {
              final error = snapshot.error;
              return FailureView(
                failure: error is ApiException
                    ? error.failure
                    : ApiFailure.server,
                onRetry: () => setState(() {
                  _status = widget.account.premium();
                }),
              );
            }
            return ListView(
              children: [
                ListTile(
                  leading: const JkIcon(
                    JkIcons.crown,
                    filled: true,
                    size: 30,
                    color: JobKibarColors.gold,
                  ),
                  title: Text(switch (status.until) {
                    final until? => l10n.premiumUntil(formatDate(l10n, until)),
                    null => l10n.premiumNone,
                  }),
                  subtitle: status.until == null && status.onSale
                      ? Text(l10n.premiumWhere)
                      : null,
                ),
                const Divider(height: 1),
                for (final benefit in [
                  l10n.premiumNoAds,
                  l10n.premiumSearches,
                  l10n.premiumAlerts,
                ])
                  ListTile(
                    leading: const JkIcon(
                      JkIcons.check,
                      filled: true,
                      color: JobKibarColors.verified,
                    ),
                    title: Text(benefit),
                  ),
                Padding(
                  padding: const EdgeInsets.all(16),
                  child: Text(l10n.premiumFree),
                ),
              ],
            );
          },
        ),
      ),
    );
  }
}
