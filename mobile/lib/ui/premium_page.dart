import 'package:material_ui/material_ui.dart';

import '../data/account_controller.dart';
import '../data/api_client.dart';
import '../data/premium_status.dart';
import '../l10n/app_localizations.dart';
import 'brand/icons.dart';
import 'formats.dart';
import 'links.dart';
import 'message_view.dart';
import 'theme.dart';

/// État de l'abonnement et contenu de Premium.
///
/// Jamais de prix. Le bouton vers la page d'achat n'existe que dans l'APK distribué hors de Google Play : Google interdit de mener
/// vers un autre moyen de paiement que le sien. Dire que l'achat se fait sur le site est admis partout.
class PremiumPage extends StatefulWidget {
  const PremiumPage({
    super.key,
    required this.account,
    required this.openLink,
    this.purchaseUrl,
  });

  final AccountController account;
  final OpenLink openLink;

  /// Page d'achat ; `null` dans une version destinée à Google Play.
  final Uri? purchaseUrl;

  @override
  State<PremiumPage> createState() => _PremiumPageState();
}

class _PremiumPageState extends State<PremiumPage> {
  late Future<PremiumStatus> _status = widget.account.premium();
  late final AppLifecycleListener _lifecycle;

  /// Vrai entre l'ouverture de la page d'achat et le retour dans l'application.
  bool _buying = false;

  @override
  void initState() {
    super.initState();
    _lifecycle = AppLifecycleListener(
      onResume: () {
        if (!_buying) return;
        _buying = false;
        setState(() {
          _status = widget.account.premium();
        });
      },
    );
  }

  @override
  void dispose() {
    _lifecycle.dispose();
    super.dispose();
  }

  Future<void> _buy(Uri page) async {
    _buying = await openNoticeLink(context, widget.openLink, '$page');
  }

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
                JkIcon(
                  JkIcons.check,
                  filled: true,
                  size: 30,
                  color: context.jk.verified,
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
            color: context.jk.selected,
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
        if (widget.purchaseUrl case final page? when status.onSale) ...[
          const SizedBox(height: 18),
          FilledButton(
            onPressed: () => _buy(page),
            child: Text(
              status.until == null ? l10n.premiumBuy : l10n.premiumExtend,
              textAlign: TextAlign.center,
            ),
          ),
        ],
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
  Widget build(BuildContext context) => FittedBox(
    fit: BoxFit.scaleDown,
    child: Text.rich(
      TextSpan(
        children: [
          const TextSpan(text: 'Job'),
          TextSpan(
            text: 'Kibar',
            style: TextStyle(color: context.jk.red),
          ),
          const TextSpan(text: ' Premium'),
        ],
      ),
      style: TextStyle(
        fontFamily: 'Montserrat',
        fontWeight: FontWeight.w700,
        fontSize: 29,
        letterSpacing: -.5,
        color: context.jk.primary,
      ),
    ),
  );
}
