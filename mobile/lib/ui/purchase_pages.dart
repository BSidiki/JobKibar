import 'dart:async';

import 'package:flutter/services.dart';
import 'package:intl/intl.dart';
import 'package:material_ui/material_ui.dart';

import '../data/account_controller.dart';
import '../data/api_client.dart';
import '../data/personal_files.dart';
import '../data/phone.dart';
import '../data/proof_image.dart';
import '../data/purchase.dart';
import '../l10n/app_localizations.dart';
import 'account_form.dart';
import 'brand/icons.dart';
import 'choice_sheet.dart';
import 'formats.dart';
import 'message_view.dart';
import 'theme.dart';

/// Achat de Premium dans l'application : opérateur, formule, code à composer, preuve, puis suivi de la demande.
///
/// Ces pages ne s'ouvrent que dans un APK distribué hors de Google Play, qui impose sinon sa propre facturation.
class PurchaseFlow {
  PurchaseFlow({
    required this.account,
    required this.files,
    required this.onExplore,
  });

  final AccountController account;
  final PersonalFiles files;

  /// Quitte l'achat pour la liste des offres.
  final VoidCallback onExplore;

  /// Prévient la page Premium quand la personne quitte une demande envoyée.
  final left = ValueNotifier(0);

  Future<void> choose(BuildContext context, PremiumOffer offer) =>
      _push(context, _OperatorPage(flow: this, offer: offer));

  /// Rouvre une demande là où elle en est.
  Future<void> resume(BuildContext context, Purchase purchase) => _push(
    context,
    purchase.state == PurchaseState.toPay
        ? _PaymentPage(flow: this, purchase: purchase)
        : _RequestPage(flow: this, purchase: purchase),
  );

  Future<void> _push(BuildContext context, Widget page) =>
      Navigator.of(context).push<void>(MaterialPageRoute(builder: (_) => page));

  /// Remplace les étapes déjà faites : le retour ramène à la page Premium, pas à un formulaire déjà envoyé.
  Future<void> _follow(BuildContext context, Purchase purchase) async {
    await Navigator.of(context).pushAndRemoveUntil<void>(
      MaterialPageRoute(
        builder: (_) => _RequestPage(flow: this, purchase: purchase),
      ),
      (route) => route.settings.name == premiumRoute || route.isFirst,
    );
    left.value++;
  }
}

/// Nom de la page Premium, où l'achat commence et se termine.
const premiumRoute = 'premium';

/// Prix en francs CFA, sans coupure de ligne.
String formatPrice(AppLocalizations l10n, int amount) =>
    '${NumberFormat.decimalPattern(l10n.localeName).format(amount)} FCFA'
        .replaceAll(RegExp(r'\s'), '\u00a0');

/// Prix ramené à trente jours, pour comparer les formules.
Future<void> comparePlans(BuildContext context, List<PremiumPlan> plans) {
  final l10n = AppLocalizations.of(context);
  final theme = Theme.of(context);
  return showModalBottomSheet<void>(
    context: context,
    isScrollControlled: true,
    useSafeArea: true,
    showDragHandle: true,
    builder: (context) => SafeArea(
      top: false,
      child: ListView(
        shrinkWrap: true,
        padding: const EdgeInsets.fromLTRB(20, 0, 20, 20),
        children: [
          Text(l10n.comparePlans, style: theme.textTheme.titleLarge),
          const SizedBox(height: 6),
          Text(l10n.compareSame),
          for (final plan in plans)
            ListTile(
              contentPadding: EdgeInsets.zero,
              title: Text(l10n.planName(plan.name(l10n.localeName))),
              subtitle: Text(
                l10n.planPerMonth(
                  formatPrice(
                    l10n,
                    (plan.price * 30 / plan.durationDays).round(),
                  ),
                ),
              ),
              trailing: Text(
                formatPrice(l10n, plan.price),
                style: theme.textTheme.titleMedium?.copyWith(
                  color: context.jk.red,
                ),
              ),
            ),
        ],
      ),
    ),
  );
}

/// Page d'une étape : contenu qui défile, bouton toujours visible en bas.
class _StepPage extends StatelessWidget {
  const _StepPage({required this.title, required this.children, this.action});

  final String title;
  final List<Widget> children;
  final Widget? action;

  @override
  Widget build(BuildContext context) => Scaffold(
    appBar: AppBar(title: Text(title)),
    body: SafeArea(
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Expanded(
            child: SingleChildScrollView(
              padding: const EdgeInsets.fromLTRB(20, 12, 20, 16),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: children,
              ),
            ),
          ),
          if (action case final action?)
            Padding(
              padding: const EdgeInsets.fromLTRB(20, 8, 20, 16),
              child: action,
            ),
        ],
      ),
    ),
  );
}

class _InfoBox extends StatelessWidget {
  const _InfoBox(this.text);

  final String text;

  @override
  Widget build(BuildContext context) => Container(
    padding: const EdgeInsets.all(14),
    decoration: BoxDecoration(
      color: context.jk.info.withValues(alpha: .12),
      borderRadius: BorderRadius.circular(12),
    ),
    child: Row(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        JkIcon(JkIcons.info, color: context.jk.info),
        const SizedBox(width: 12),
        Expanded(child: Text(text)),
      ],
    ),
  );
}

/// Carré aux couleurs de l'opérateur, avec son nom.
class _MethodTile extends StatelessWidget {
  const _MethodTile(this.method, {this.size = 48});

  final String method;
  final double size;

  @override
  Widget build(BuildContext context) {
    final (background, label) = switch (method) {
      'ORANGE_MONEY' => (const Color(0xFFFF6A00), 'Orange\nMoney'),
      'MOOV_MONEY' => (const Color(0xFF1E88E5), 'Moov\nMoney'),
      'CORIS_MONEY' => (const Color(0xFF123FA8), 'Coris\nMoney'),
      'WAVE' => (const Color(0xFF1DC8FF), 'Wave'),
      _ => (context.jk.muted, methodName(method)),
    };
    // Le nom est écrit à côté ou dans le titre de la page.
    return ExcludeSemantics(
      child: Container(
        width: size,
        height: size,
        padding: EdgeInsets.all(size * .12),
        decoration: BoxDecoration(
          color: background,
          borderRadius: BorderRadius.circular(size * .2),
        ),
        child: FittedBox(
          child: Text(
            label,
            textAlign: TextAlign.center,
            textScaler: TextScaler.noScaling,
            style: TextStyle(
              fontFamily: 'Poppins',
              fontWeight: FontWeight.w600,
              height: 1.1,
              color: method == 'WAVE'
                  ? JobKibarColors.ink
                  : JobKibarColors.white,
            ),
          ),
        ),
      ),
    );
  }
}

/// Choix unique, entouré et coloré quand il est retenu.
class _ChoiceCard extends StatelessWidget {
  const _ChoiceCard({
    required this.selected,
    required this.accent,
    required this.background,
    required this.onTap,
    required this.children,
  });

  final bool selected;
  final Color accent;
  final Color background;
  final VoidCallback onTap;
  final List<Widget> children;

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.only(bottom: 12),
    child: Semantics(
      inMutuallyExclusiveGroup: true,
      checked: selected,
      child: Material(
        color: selected ? background : context.jk.surface,
        clipBehavior: Clip.antiAlias,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(14),
          side: BorderSide(
            color: selected ? accent : context.jk.line,
            width: 1.5,
          ),
        ),
        child: InkWell(
          onTap: onTap,
          child: Padding(
            padding: const EdgeInsets.all(14),
            child: Row(children: children),
          ),
        ),
      ),
    ),
  );
}

/// Étape 1 : l'opérateur, dans le pays du compte Mobile Money.
class _OperatorPage extends StatefulWidget {
  const _OperatorPage({required this.flow, required this.offer});

  final PurchaseFlow flow;
  final PremiumOffer offer;

  @override
  State<_OperatorPage> createState() => _OperatorPageState();
}

class _OperatorPageState extends State<_OperatorPage> {
  late DepositOption _chosen = _firstOf(
    splitPhone(widget.flow.account.phone).$1,
  );

  DepositOption _firstOf(String country) => widget.offer.options.firstWhere(
    (option) => option.countryCode == country,
    orElse: () => widget.offer.options.first,
  );

  Future<void> _chooseCountry(Map<String, String> countries) async {
    final code = await chooseOne(
      context,
      title: AppLocalizations.of(context).payCountry,
      choices: [
        for (final MapEntry(:key, :value) in countries.entries) (key, value),
      ],
      selected: _chosen.countryCode,
    );
    if (code != null && code != _chosen.countryCode && mounted) {
      setState(() => _chosen = _firstOf(code));
    }
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final theme = Theme.of(context);
    final countries = {
      for (final option in widget.offer.options)
        option.countryCode: option.country(l10n.localeName),
    };
    return _StepPage(
      title: l10n.payOperatorTitle,
      action: FilledButton(
        onPressed: () => widget.flow._push(
          context,
          _PlanPage(
            flow: widget.flow,
            plans: widget.offer.plans,
            option: _chosen,
          ),
        ),
        child: Text(l10n.payContinue),
      ),
      children: [
        Text(
          l10n.payOperatorChoose,
          textAlign: TextAlign.center,
          style: theme.textTheme.bodyLarge,
        ),
        const SizedBox(height: 16),
        if (countries.length > 1)
          Padding(
            padding: const EdgeInsets.only(bottom: 12),
            child: OutlinedButton.icon(
              onPressed: () => _chooseCountry(countries),
              icon: const JkIcon(JkIcons.chevronDown, size: 20),
              iconAlignment: IconAlignment.end,
              label: Text(
                l10n.payCountryValue(countries[_chosen.countryCode]!),
              ),
            ),
          ),
        for (final option in widget.offer.options)
          if (option.countryCode == _chosen.countryCode)
            _ChoiceCard(
              selected: option == _chosen,
              accent: JobKibarColors.gold,
              background: context.jk.notice,
              onTap: () => setState(() => _chosen = option),
              children: [
                _MethodTile(option.method),
                const SizedBox(width: 14),
                Expanded(
                  child: Text(
                    methodName(option.method),
                    style: theme.textTheme.titleMedium,
                  ),
                ),
                _Dot(selected: option == _chosen),
              ],
            ),
        const SizedBox(height: 4),
        _InfoBox(l10n.payManualInfo),
      ],
    );
  }
}

class _Dot extends StatelessWidget {
  const _Dot({required this.selected});

  final bool selected;

  @override
  Widget build(BuildContext context) => selected
      ? JkIcon(JkIcons.check, filled: true, color: context.jk.verified)
      : Container(
          width: 22,
          height: 22,
          margin: const EdgeInsets.all(1),
          decoration: BoxDecoration(
            shape: BoxShape.circle,
            border: Border.all(color: context.jk.border, width: 1.6),
          ),
        );
}

/// Étape 2 : la formule. Continuer enregistre la demande.
class _PlanPage extends StatefulWidget {
  const _PlanPage({
    required this.flow,
    required this.plans,
    required this.option,
  });

  final PurchaseFlow flow;
  final List<PremiumPlan> plans;
  final DepositOption option;

  @override
  State<_PlanPage> createState() => _PlanPageState();
}

class _PlanPageState extends State<_PlanPage> {
  late PremiumPlan _chosen = widget.plans.first;

  /// Demandes déjà commencées ici : revenir en arrière n'en crée pas une autre.
  final Map<PremiumPlan, Purchase> _ordered = {};
  bool _sending = false;
  String? _error;

  Future<void> _continue() async {
    final l10n = AppLocalizations.of(context);
    final plan = _chosen;
    setState(() {
      _sending = true;
      _error = null;
    });
    try {
      final purchase = _ordered[plan] ??= await widget.flow.account.order(
        plan,
        widget.option,
      );
      if (mounted) {
        unawaited(
          widget.flow._push(
            context,
            _PaymentPage(flow: widget.flow, purchase: purchase),
          ),
        );
      }
    } on ApiException catch (error) {
      if (mounted) {
        setState(
          () => _error = switch (error.failure) {
            ApiFailure.notFound || ApiFailure.conflict => l10n.payOfferChanged,
            _ => failureText(l10n, error.failure),
          },
        );
      }
    } finally {
      if (mounted) setState(() => _sending = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final theme = Theme.of(context);
    return _StepPage(
      title: l10n.payPlansTitle,
      action: FilledButton(
        onPressed: _sending ? null : _continue,
        child: Text(l10n.payContinue),
      ),
      children: [
        for (final (index, plan) in widget.plans.indexed)
          _ChoiceCard(
            selected: plan == _chosen,
            accent: context.jk.verified,
            background: context.jk.primarySoft,
            onTap: () => setState(() => _chosen = plan),
            children: [
              SizedBox(
                width: 36,
                child: Center(
                  heightFactor: 1,
                  child: plan == _chosen
                      ? JkIcon(
                          JkIcons.check,
                          filled: true,
                          size: 26,
                          color: context.jk.verified,
                        )
                      : JkIcon(
                          JkIcons.crown,
                          filled: true,
                          size: 32,
                          // La plus longue ressort en rouge, comme sur la maquette.
                          color: index > 0 && index == widget.plans.length - 1
                              ? context.jk.red
                              : JobKibarColors.gold,
                        ),
                ),
              ),
              const SizedBox(width: 14),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      l10n.planName(plan.name(l10n.localeName)),
                      style: theme.textTheme.bodyLarge,
                    ),
                    Text(
                      formatPrice(l10n, plan.price),
                      style: theme.textTheme.titleLarge?.copyWith(
                        color: context.jk.red,
                      ),
                    ),
                  ],
                ),
              ),
            ],
          ),
        if (_error case final error?)
          Semantics(
            liveRegion: true,
            child: Text(
              error,
              style: TextStyle(color: theme.colorScheme.error),
            ),
          ),
        const SizedBox(height: 4),
        Text(l10n.payTerms, style: theme.textTheme.bodySmall),
      ],
    );
  }
}

/// Étape 3 : le code à composer, ou le numéro à créditer si l'opérateur n'a pas de code.
class _PaymentPage extends StatefulWidget {
  const _PaymentPage({required this.flow, required this.purchase});

  final PurchaseFlow flow;
  final Purchase purchase;

  @override
  State<_PaymentPage> createState() => _PaymentPageState();
}

class _PaymentPageState extends State<_PaymentPage> {
  bool _copied = false;

  Future<void> _copy(String text) async {
    await Clipboard.setData(ClipboardData(text: text));
    if (mounted) setState(() => _copied = true);
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final theme = Theme.of(context);
    final purchase = widget.purchase;
    final name = methodName(purchase.method);
    final code = purchase.ussdCode;
    final plan =
        '${purchase.plan(l10n.localeName)} – ${formatPrice(l10n, purchase.amount)}';
    return _StepPage(
      title: l10n.payTitle(name),
      action: FilledButton(
        onPressed: () => widget.flow._push(
          context,
          _ProofPage(flow: widget.flow, purchase: purchase),
        ),
        child: Text(l10n.paySendProof, textAlign: TextAlign.center),
      ),
      children: [
        Center(child: _MethodTile(purchase.method, size: 92)),
        const SizedBox(height: 18),
        Text(
          code == null
              ? l10n.payWithNumber(plan, name)
              : l10n.payWithCode(plan),
          textAlign: TextAlign.center,
          style: theme.textTheme.bodyLarge,
        ),
        const SizedBox(height: 16),
        Container(
          padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 16),
          decoration: BoxDecoration(
            color: context.jk.selected,
            borderRadius: BorderRadius.circular(12),
          ),
          child: FittedBox(
            fit: BoxFit.scaleDown,
            child: SelectableText(
              code ?? purchase.accountNumber,
              style: theme.textTheme.titleLarge,
            ),
          ),
        ),
        const SizedBox(height: 12),
        Center(
          child: OutlinedButton.icon(
            onPressed: () => _copy(
              code ?? purchase.accountNumber.replaceAll(RegExp(r'\s'), ''),
            ),
            icon: JkIcon(
              _copied ? JkIcons.check : JkIcons.copy,
              size: 20,
              color: context.jk.primary,
            ),
            label: Text(
              _copied
                  ? l10n.payCopied
                  : code == null
                  ? l10n.payCopyNumber
                  : l10n.payCopyCode,
            ),
          ),
        ),
        const SizedBox(height: 16),
        for (final (index, step)
            in (code == null
                    ? [
                        l10n.payNumberStep1(name),
                        l10n.payNumberStep2,
                        l10n.payStepPin,
                        l10n.payStepBack,
                      ]
                    : [
                        l10n.payCodeStep1,
                        l10n.payCodeStep2(name),
                        l10n.payStepPin,
                        l10n.payStepBack,
                      ])
                .indexed)
          Padding(
            padding: const EdgeInsets.only(bottom: 8),
            child: Row(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                CircleAvatar(
                  radius: 12,
                  backgroundColor: JobKibarColors.primary,
                  child: Text(
                    '${index + 1}',
                    textScaler: TextScaler.noScaling,
                    style: const TextStyle(
                      fontSize: 13,
                      fontWeight: FontWeight.w600,
                      color: JobKibarColors.white,
                    ),
                  ),
                ),
                const SizedBox(width: 10),
                Expanded(child: Text(step)),
              ],
            ),
          ),
        const SizedBox(height: 8),
        _InfoBox(l10n.payHolder(purchase.accountHolder)),
      ],
    );
  }
}

/// Étape 4 : numéro, transaction et capture.
class _ProofPage extends StatefulWidget {
  const _ProofPage({required this.flow, required this.purchase});

  final PurchaseFlow flow;
  final Purchase purchase;

  @override
  State<_ProofPage> createState() => _ProofPageState();
}

class _ProofPageState extends State<_ProofPage> {
  late final _phone = PhoneInput(widget.flow.account.phone);
  late final _transaction = TextEditingController(
    text: widget.purchase.transactionId,
  );
  final _proofField = GlobalKey<FormFieldState<Uint8List>>();
  bool _picking = false;

  @override
  void dispose() {
    _phone.dispose();
    _transaction.dispose();
    super.dispose();
  }

  Future<void> _pick() async {
    final messenger = ScaffoldMessenger.of(context);
    final unreadable = AppLocalizations.of(context).proofUnreadable;
    setState(() => _picking = true);
    try {
      final picked = await widget.flow.files.pickProof();
      if (picked == null) return;
      final proof = await prepareProof(picked);
      if (proof == null) {
        messenger.showSnackBar(SnackBar(content: Text(unreadable)));
      } else {
        _proofField.currentState
          ?..didChange(proof)
          ..validate();
      }
    } on PlatformException {
      messenger.showSnackBar(SnackBar(content: Text(unreadable)));
    } finally {
      if (mounted) setState(() => _picking = false);
    }
  }

  Future<void> _send() async {
    final sent = await widget.flow.account.declarePayment(
      widget.purchase.reference,
      phone: _phone.value!,
      transactionId: _transaction.text.replaceAll(RegExp(r'\s'), ''),
      proof: _proofField.currentState!.value!,
    );
    if (mounted) unawaited(widget.flow._follow(context, sent));
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final theme = Theme.of(context);
    return Scaffold(
      appBar: AppBar(title: Text(l10n.proofTitle)),
      body: SafeArea(
        child: AccountForm(
          header: Padding(
            padding: const EdgeInsets.only(top: 8, bottom: 20),
            child: Column(
              children: [
                JkIcon(JkIcons.phone, size: 64, color: context.jk.verified),
                const SizedBox(height: 8),
                Semantics(
                  header: true,
                  child: Text(
                    l10n.proofQuestion,
                    style: theme.textTheme.headlineSmall,
                  ),
                ),
              ],
            ),
          ),
          fields: [
            PhoneField(
              input: _phone,
              label: l10n.proofPhone(methodName(widget.purchase.method)),
              required: true,
            ),
            TextFormField(
              controller: _transaction,
              autocorrect: false,
              textCapitalization: TextCapitalization.characters,
              validator: (value) => _isTransaction(value ?? '')
                  ? null
                  : l10n.proofTransactionInvalid,
              decoration: InputDecoration(
                labelText: l10n.proofTransaction,
                hintText: l10n.proofTransactionExample,
                helperText: l10n.proofTransactionHint,
                helperMaxLines: 3,
                errorMaxLines: 3,
              ),
            ),
            FormField<Uint8List>(
              key: _proofField,
              validator: (proof) => proof == null ? l10n.proofMissing : null,
              builder: _buildProof,
            ),
          ],
          action: l10n.proofSend,
          onSubmit: _send,
          describe: (error) => switch ((error.failure, error.reason)) {
            (ApiFailure.conflict, _) => l10n.proofAlreadySent,
            (ApiFailure.invalid, 'NotJpeg') => l10n.proofUnreadable,
            (ApiFailure.invalid, _) => l10n.proofInvalid,
            _ => null,
          },
        ),
      ),
    );
  }

  Widget _buildProof(FormFieldState<Uint8List> field) {
    final l10n = AppLocalizations.of(context);
    final theme = Theme.of(context);
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Text(l10n.proofImage, style: theme.textTheme.titleSmall),
        const SizedBox(height: 8),
        if (field.value case final proof?)
          Row(
            mainAxisAlignment: MainAxisAlignment.center,
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              ClipRRect(
                borderRadius: BorderRadius.circular(8),
                child: Image.memory(
                  proof,
                  height: 170,
                  semanticLabel: l10n.proofImage,
                ),
              ),
              IconButton(
                tooltip: l10n.proofRemove,
                onPressed: () => field.didChange(null),
                icon: const JkIcon(JkIcons.close, size: 20),
              ),
            ],
          ),
        const SizedBox(height: 8),
        Center(
          child: OutlinedButton.icon(
            onPressed: _picking ? null : _pick,
            icon: JkIcon(JkIcons.camera, size: 20, color: context.jk.primary),
            label: Text(l10n.proofPick),
          ),
        ),
        const SizedBox(height: 6),
        Text(
          field.errorText ?? l10n.proofPrivacy,
          textAlign: TextAlign.center,
          style: theme.textTheme.bodySmall?.copyWith(
            color: field.hasError ? theme.colorScheme.error : null,
          ),
        ),
      ],
    );
  }

  /// Même règle que le serveur.
  static bool _isTransaction(String typed) =>
      RegExp(r'^(?=.*\d)[A-Za-z0-9][A-Za-z0-9._/-]{4,38}[A-Za-z0-9]$')
          .hasMatch(typed.replaceAll(RegExp(r'\s'), ''));
}

/// Étape 5 : l'état de la demande, relu tout seul tant qu'il peut changer.
class _RequestPage extends StatefulWidget {
  const _RequestPage({required this.flow, required this.purchase});

  final PurchaseFlow flow;
  final Purchase purchase;

  @override
  State<_RequestPage> createState() => _RequestPageState();
}

class _RequestPageState extends State<_RequestPage> {
  static const _delay = Duration(seconds: 20);

  late Purchase _purchase = widget.purchase;
  late final Timer _timer;
  late final AppLifecycleListener _lifecycle;
  bool _reading = false;

  @override
  void initState() {
    super.initState();
    _timer = Timer.periodic(_delay, (_) => _refresh());
    _lifecycle = AppLifecycleListener(onResume: _refresh);
    _syncPremium();
  }

  @override
  void dispose() {
    _timer.cancel();
    _lifecycle.dispose();
    super.dispose();
  }

  /// Renvoie l'erreur éventuelle : une lecture automatique la tait, la suivante réussira peut-être.
  Future<ApiFailure?> _refresh() async {
    if (_reading || _purchase.state != PurchaseState.waiting) return null;
    _reading = true;
    try {
      final read = await widget.flow.account.purchase(_purchase.reference);
      if (mounted) {
        setState(() => _purchase = read);
        _syncPremium();
      }
      return null;
    } on ApiException catch (error) {
      return error.failure;
    } finally {
      _reading = false;
    }
  }

  /// Dès l'activation, les publicités disparaissent et les avantages s'ouvrent dans toute l'application.
  void _syncPremium() {
    if (_purchase.state == PurchaseState.active) {
      unawaited(widget.flow.account.loadPremium());
    }
  }

  Future<void> _check() async {
    final l10n = AppLocalizations.of(context);
    final messenger = ScaffoldMessenger.of(context);
    final failure = await _refresh();
    if (!mounted || _purchase.state != PurchaseState.waiting) return;
    messenger
      ..hideCurrentSnackBar()
      ..showSnackBar(
        SnackBar(
          content: Text(
            failure == null
                ? l10n.requestStillWaiting
                : failureText(l10n, failure),
          ),
        ),
      );
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final theme = Theme.of(context);
    final purchase = _purchase;
    final plan = l10n.planName(purchase.plan(l10n.localeName));
    final price = formatPrice(l10n, purchase.amount);
    final active = purchase.state == PurchaseState.active;
    final (icon, color, title, text) = switch (purchase.state) {
      PurchaseState.active => (
        JkIcons.checkPlain,
        JobKibarColors.verified,
        l10n.requestActive,
        l10n.requestActiveText,
      ),
      PurchaseState.refused => (
        JkIcons.close,
        JobKibarColors.red,
        l10n.requestRefused,
        purchase.refusalReason ?? '',
      ),
      PurchaseState.expired => (
        JkIcons.close,
        JobKibarColors.muted,
        l10n.requestExpired,
        l10n.requestExpiredText,
      ),
      PurchaseState.waiting || PurchaseState.toPay => (
        JkIcons.hourglass,
        JobKibarColors.gold,
        l10n.requestWaiting,
        l10n.requestSent('$plan, $price'),
      ),
    };
    return _StepPage(
      title: active ? l10n.requestActiveTitle : l10n.requestTitle,
      action: switch (purchase.state) {
        PurchaseState.active => FilledButton(
          onPressed: widget.flow.onExplore,
          child: Text(l10n.requestExplore),
        ),
        PurchaseState.refused => FilledButton(
          onPressed: () => widget.flow._push(
            context,
            _ProofPage(flow: widget.flow, purchase: purchase),
          ),
          child: Text(l10n.requestCorrect),
        ),
        PurchaseState.waiting => OutlinedButton(
          onPressed: _check,
          child: Text(l10n.requestFollow),
        ),
        _ => null,
      },
      children: [
        const SizedBox(height: 8),
        Center(
          child: Container(
            width: 104,
            height: 104,
            alignment: Alignment.center,
            decoration: BoxDecoration(color: color, shape: BoxShape.circle),
            child: JkIcon(icon, size: 58, color: JobKibarColors.white),
          ),
        ),
        const SizedBox(height: 18),
        Semantics(
          header: true,
          liveRegion: true,
          child: Text(
            title,
            textAlign: TextAlign.center,
            style: theme.textTheme.headlineSmall,
          ),
        ),
        const SizedBox(height: 8),
        Text(
          text,
          textAlign: TextAlign.center,
          style: theme.textTheme.bodyLarge,
        ),
        const SizedBox(height: 20),
        Container(
          padding: const EdgeInsets.all(16),
          decoration: BoxDecoration(
            borderRadius: BorderRadius.circular(14),
            border: Border.all(color: context.jk.line, width: 1.5),
          ),
          child: Column(
            children: [
              if (active) ...[
                _Line(l10n.linePlan, plan),
                _Line(l10n.lineAmount, price),
                if (purchase.startsAt case final date?)
                  _Line(l10n.lineStart, formatDate(l10n, date)),
                if (purchase.endsAt case final date?)
                  _Line(l10n.lineEnd, formatDate(l10n, date)),
              ] else ...[
                _Line(l10n.lineReference, purchase.reference),
                _Line(l10n.lineOperator, methodName(purchase.method)),
                _Line(l10n.lineAmount, price),
                if (purchase.transactionId case final id?)
                  _Line(l10n.lineTransaction, id),
                _Line(
                  l10n.lineStatus,
                  title,
                  highlight: purchase.state == PurchaseState.waiting,
                ),
              ],
            ],
          ),
        ),
        const SizedBox(height: 16),
        if (purchase.state == PurchaseState.waiting) _InfoBox(l10n.requestInfo),
      ],
    );
  }
}

class _Line extends StatelessWidget {
  const _Line(this.label, this.value, {this.highlight = false});

  final String label;
  final String value;
  final bool highlight;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final text = Text(
      value,
      style: theme.textTheme.bodyMedium?.copyWith(fontWeight: FontWeight.w600),
    );
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 4),
      child: Row(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Expanded(
            flex: 2,
            child: Text(label, style: TextStyle(color: context.jk.muted)),
          ),
          const SizedBox(width: 10),
          Expanded(
            flex: 4,
            child: Align(
              alignment: AlignmentDirectional.centerStart,
              child: highlight
                  ? Container(
                      padding: const EdgeInsets.symmetric(
                        horizontal: 10,
                        vertical: 3,
                      ),
                      decoration: BoxDecoration(
                        color: context.jk.selected,
                        borderRadius: BorderRadius.circular(8),
                      ),
                      child: text,
                    )
                  : text,
            ),
          ),
        ],
      ),
    );
  }
}
