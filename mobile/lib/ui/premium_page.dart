import 'dart:async';

import 'package:material_ui/material_ui.dart';

import '../data/account_controller.dart';
import '../data/api_client.dart';
import '../data/premium_status.dart';
import '../data/purchase.dart';
import '../l10n/app_localizations.dart';
import 'brand/icons.dart';
import 'formats.dart';
import 'links.dart';
import 'message_view.dart';
import 'purchase_pages.dart';
import 'theme.dart';

/// État de l'abonnement et contenu de Premium.
///
/// Ni prix ni achat par défaut. [purchase] et [purchaseUrl] n'existent que dans l'APK distribué hors de Google Play : Google
/// interdit de mener vers un autre moyen de paiement que le sien. Dire que l'achat se fait sur le site est admis partout.
class PremiumPage extends StatefulWidget {
  const PremiumPage({
    super.key,
    required this.account,
    required this.api,
    required this.openLink,
    this.purchase,
    this.purchaseUrl,
  });

  final AccountController account;
  final ApiClient api;
  final OpenLink openLink;

  /// Achat dans l'application ; `null` dans une version destinée à Google Play.
  final PurchaseFlow? purchase;

  /// Page web d'achat, pour qui ne peut pas payer par dépôt ; `null` dans une version destinée à Google Play.
  final Uri? purchaseUrl;

  @override
  State<PremiumPage> createState() => _PremiumPageState();
}

class _PremiumPageState extends State<PremiumPage> {
  late Future<_Premium> _status = _read();
  late final AppLifecycleListener _lifecycle;

  /// Vrai entre l'ouverture de la page d'achat et le retour dans l'application.
  bool _buying = false;

  Future<_Premium> _read() async {
    await widget.account.loadWritingOffer();
    if (widget.purchase == null) {
      return (
        status: await widget.account.premium(),
        offer: null,
        ongoing: null,
      );
    }
    try {
      final (status, offer, purchases) = await (
        widget.account.premium(),
        widget.api.premiumOffer(),
        widget.account.purchases(),
      ).wait;
      return (
        status: status,
        offer: offer.isOpen ? offer : null,
        ongoing: Purchase.ongoing(purchases),
      );
    } on ParallelWaitError catch (error) {
      final (a, b, c) = error.errors as (AsyncError?, AsyncError?, AsyncError?);
      final cause = (a ?? b ?? c)?.error;
      throw cause is ApiException
          ? cause
          : const ApiException(ApiFailure.server);
    }
  }

  void _reload() {
    if (!mounted) return;
    setState(() {
      _status = _read();
    });
  }

  /// Ouvre une étape de l'achat, puis relit l'état au retour.
  Future<void> _enter(Future<void> step) async {
    await step;
    _reload();
  }

  @override
  void initState() {
    super.initState();
    widget.purchase?.left.addListener(_reload);
    _lifecycle = AppLifecycleListener(
      onResume: () {
        if (!_buying) return;
        _buying = false;
        _reload();
      },
    );
  }

  @override
  void dispose() {
    widget.purchase?.left.removeListener(_reload);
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
          final premium = snapshot.data;
          if (premium == null) {
            final error = snapshot.error;
            return FailureView(
              failure: error is ApiException
                  ? error.failure
                  : ApiFailure.server,
              onRetry: _reload,
            );
          }
          return _buildContent(AppLocalizations.of(context), premium);
        },
      ),
    ),
  );

  Widget _buildContent(AppLocalizations l10n, _Premium premium) {
    final (:status, :offer, :ongoing) = premium;
    final theme = Theme.of(context);
    return ListView(
      padding: const EdgeInsets.fromLTRB(20, 0, 20, 24),
      children: [
        const Center(
          child: JkIcon(
            JkIcons.bigCrown,
            filled: true,
            size: 68,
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
        const SizedBox(height: 14),
        for (final benefit in [
          l10n.premiumCv,
          if (widget.account.improvesCv) l10n.premiumCvReview,
          if (widget.account.writesLetters) l10n.premiumLetters,
          l10n.premiumAlerts,
          l10n.premiumSearches,
          l10n.premiumCandidacies,
          if (widget.account.simulatesInterviews) l10n.premiumPractice,
          l10n.premiumInterviews,
          l10n.premiumNoAds,
        ])
          Padding(
            padding: const EdgeInsets.fromLTRB(12, 5, 0, 5),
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
              if (status.until == null && status.onSale && offer == null) ...[
                const SizedBox(height: 6),
                Text(l10n.premiumWhere),
              ],
            ],
          ),
        ),
        if (widget.purchase case final purchase?)
          ..._buildPurchase(l10n, purchase, premium),
        if (widget.purchaseUrl case final page?
            when status.onSale && offer == null) ...[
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

  List<Widget> _buildPurchase(
    AppLocalizations l10n,
    PurchaseFlow purchase,
    _Premium premium,
  ) {
    final (:status, :offer, :ongoing) = premium;
    final waiting = ongoing?.state == PurchaseState.waiting;
    return [
      if (ongoing != null) ...[
        const SizedBox(height: 18),
        FilledButton(
          onPressed: () => _enter(purchase.resume(context, ongoing)),
          child: Text(switch (ongoing.state) {
            PurchaseState.toPay => l10n.requestResume,
            PurchaseState.refused => l10n.requestSeeRefusal,
            _ => l10n.requestFollow,
          }, textAlign: TextAlign.center),
        ),
      ],
      // Une demande en cours de vérification est déjà payée.
      if (offer != null && !waiting) ...[
        SizedBox(height: ongoing == null ? 18 : 12),
        if (ongoing == null)
          FilledButton.icon(
            onPressed: () => _enter(purchase.choose(context, offer)),
            icon: const JkIcon(
              JkIcons.crown,
              filled: true,
              color: JobKibarColors.white,
            ),
            label: Text(
              status.until == null ? l10n.subscribeNow : l10n.subscribeExtend,
            ),
          )
        else
          OutlinedButton(
            onPressed: () => _enter(purchase.choose(context, offer)),
            child: Text(l10n.subscribeAgain),
          ),
        const SizedBox(height: 12),
        OutlinedButton(
          onPressed: () => comparePlans(context, offer.plans),
          child: Text(l10n.comparePlans),
        ),
      ],
    ];
  }
}

/// Ce que la page montre. [offer] est `null` si l'achat ne se fait pas dans l'application.
typedef _Premium = ({
  PremiumStatus status,
  PremiumOffer? offer,
  Purchase? ongoing,
});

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
