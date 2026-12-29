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
  Widget build(BuildContext context) => Scaffold(
    // Le titre de la page est le nom de l'offre, sous la couronne.
    appBar: AppBar(toolbarHeight: 48),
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
          return _buildContent(AppLocalizations.of(context), status);
        },
      ),
    ),
  );

  Widget _buildContent(AppLocalizations l10n, PremiumStatus status) {
    final theme = Theme.of(context);
    return ListView(
      padding: const EdgeInsets.fromLTRB(20, 0, 20, 24),
      children: [
        const Center(
          child: JkIcon(
            JkIcons.bigCrown,
            filled: true,
            size: 84,
            color: JobKibarColors.gold,
          ),
        ),
        const SizedBox(height: 4),
        Semantics(header: true, child: const _PremiumTitle()),
        const SizedBox(height: 8),
        Text(
          l10n.premiumTagline,
          textAlign: TextAlign.center,
          style: theme.textTheme.bodyLarge,
        ),
        const SizedBox(height: 24),
        for (final benefit in [
          l10n.premiumAlerts,
          l10n.premiumSearches,
          l10n.premiumCandidacies,
          l10n.premiumNoAds,
        ])
          Padding(
            padding: const EdgeInsets.fromLTRB(12, 7, 0, 7),
            child: Row(
              children: [
                const JkIcon(
                  JkIcons.check,
                  filled: true,
                  size: 30,
                  color: JobKibarColors.verified,
                ),
                const SizedBox(width: 14),
                Expanded(
                  child: Text(benefit, style: theme.textTheme.bodyLarge),
                ),
              ],
            ),
          ),
        const SizedBox(height: 22),
        Container(
          padding: const EdgeInsets.all(18),
          decoration: BoxDecoration(
            color: JobKibarColors.selected,
            borderRadius: BorderRadius.circular(14),
            border: Border.all(color: JobKibarColors.gold, width: 1.5),
          ),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(switch (status.until) {
                final until? => l10n.premiumUntil(formatDate(l10n, until)),
                null => l10n.premiumNone,
              }, style: theme.textTheme.titleMedium),
              if (status.until == null && status.onSale) ...[
                const SizedBox(height: 6),
                Text(l10n.premiumWhere),
              ],
            ],
          ),
        ),
        const SizedBox(height: 18),
        Text(l10n.premiumFree, style: theme.textTheme.bodySmall),
      ],
    );
  }
}

/// « JobKibar Premium » aux couleurs du logo.
class _PremiumTitle extends StatelessWidget {
  const _PremiumTitle();

  @override
  Widget build(BuildContext context) => const FittedBox(
    fit: BoxFit.scaleDown,
    child: Text.rich(
      TextSpan(
        children: [
          TextSpan(text: 'Job'),
          TextSpan(
            text: 'Kibar',
            style: TextStyle(color: JobKibarColors.red),
          ),
          TextSpan(text: ' Premium'),
        ],
      ),
      style: TextStyle(
        fontFamily: 'Montserrat',
        fontWeight: FontWeight.w700,
        fontSize: 29,
        letterSpacing: -.5,
        color: JobKibarColors.primary,
      ),
    ),
  );
}
