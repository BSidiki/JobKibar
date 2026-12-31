import 'package:intl/date_symbol_data_local.dart';
import 'package:material_ui/material_ui.dart';

import '../data/account_controller.dart';
import '../data/api_client.dart';
import '../data/letter.dart';
import '../l10n/app_localizations.dart';
import 'brand/icons.dart';
import 'message_view.dart';
import 'theme.dart';

/// État commun aux pages où une intelligence artificielle rédige : aide disponible, accord, demande en cours.
mixin WritingHelpState<T extends StatefulWidget> on State<T> {
  WritingHelp? help;
  ApiFailure? loadFailure;
  bool busy = false;
  bool writing = false;

  /// Refus ou panne de la dernière demande.
  String? problem;

  AccountController get account;

  Future<void> Function() get onPremium;

  /// Relit ce qui a déjà été reçu : lisible même sans réseau ni abonnement.
  Future<void> loadKept();

  @override
  void initState() {
    super.initState();
    load();
  }

  Future<void> load() async {
    setState(() => loadFailure = null);
    // Les dates du CV s'écrivent dans sa langue, qui peut différer de celle de l'application.
    await initializeDateFormatting();
    await loadKept();
    try {
      final (help, _) = await (account.writingHelp(), account.premium()).wait;
      if (mounted) setState(() => this.help = help);
    } on ParallelWaitError<Object?, Object?> catch (error) {
      if (mounted) setState(() => loadFailure = failureOf(error));
    }
  }

  Future<void> openPremium() async {
    await onPremium();
    if (mounted) await load();
  }

  Future<void> setConsent(bool given) async {
    final l10n = AppLocalizations.of(context);
    final messenger = ScaffoldMessenger.of(context);
    setState(() => busy = true);
    try {
      await account.setWritingConsent(given);
      final help = await account.writingHelp();
      if (mounted) setState(() => this.help = help);
      if (!given) {
        messenger.showSnackBar(SnackBar(content: Text(l10n.letterWithdrawn)));
      }
    } on ApiException catch (error) {
      messenger.showSnackBar(
        SnackBar(content: Text(failureText(l10n, error.failure))),
      );
    }
    if (mounted) setState(() => busy = false);
  }

  /// Envoie une demande et garde la réponse. `null` si rien n'est arrivé : [problem] ou la page relue dit pourquoi.
  Future<R?> write<R>(
    Future<R> Function() request, {
    required Future<void> Function(R) keep,
    required int Function(WritingHelp) left,
    required String refused,
  }) async {
    final l10n = AppLocalizations.of(context);
    setState(() {
      busy = writing = true;
      problem = null;
    });
    R? result;
    ApiFailure? failure;
    try {
      result = await request();
      // Gardé même si la page a été quittée entre-temps : la demande est déjà comptée.
      await keep(result as R);
    } on ApiException catch (error) {
      failure = error.failure;
    } on Object {
      // Mémoire pleine : le résultat s'affiche quand même.
    }
    if (!mounted) return result;
    setState(() => busy = writing = false);
    await _refresh();
    if (failure == ApiFailure.premium) await account.loadPremium();
    if (!mounted || result != null) return result;
    final help = this.help;
    setState(
      () => problem = switch (failure) {
        // Limite du mois ou accord retiré ailleurs : la page relue le montre déjà.
        ApiFailure.busy when help != null && left(help) <= 0 => null,
        ApiFailure.conflict when help?.consent == false => null,
        ApiFailure.premium => null,
        ApiFailure.conflict => refused,
        ApiFailure.offline => l10n.letterLost,
        ApiFailure.server => l10n.letterClosed,
        final failure => failureText(l10n, failure ?? ApiFailure.server),
      },
    );
    return null;
  }

  /// Ce qui empêche une demande : page non lue, abonnement, fermeture ou accord. `null` si elle est possible.
  Widget? gate(String title, String text) {
    final l10n = AppLocalizations.of(context);
    final help = this.help;
    if (help == null) {
      return loadFailure == null
          ? const Center(child: CircularProgressIndicator())
          : InlineFailure(failure: loadFailure!, onRetry: load);
    }
    if (!account.subscriber) {
      return WritingLocked(title: title, text: text, onPremium: openPremium);
    }
    if (!help.open) {
      return Text(
        l10n.letterClosed,
        style: Theme.of(context).textTheme.bodyLarge,
      );
    }
    if (!help.consent) {
      return WritingConsent(
        recipient: help.recipient(l10n.localeName),
        onAccept: busy ? null : () => setConsent(true),
      );
    }
    return null;
  }

  List<Widget> buildProblem() => [
    if (problem case final text?) ...[
      Semantics(
        liveRegion: true,
        child: Text(
          text,
          style: Theme.of(context).textTheme.bodyLarge
              ?.copyWith(color: context.jk.red),
        ),
      ),
      const SizedBox(height: 12),
    ],
  ];

  List<Widget> buildWithdraw() => [
    if (help?.consent ?? false) ...[
      const SizedBox(height: 18),
      TextButton(
        onPressed: busy ? null : () => setConsent(false),
        child: Text(
          AppLocalizations.of(context).letterWithdraw,
          textAlign: TextAlign.center,
        ),
      ),
    ],
  ];

  /// Un échec laisse les derniers nombres connus.
  Future<void> _refresh() async {
    try {
      final help = await account.writingHelp();
      if (mounted) setState(() => this.help = help);
    } on ApiException {
      return;
    }
  }
}

/// Texte du CV tel qu'il part, à dérouler.
class SentText extends StatelessWidget {
  const SentText(this.text, {super.key});

  final String text;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return ExpansionTile(
      tilePadding: EdgeInsets.zero,
      childrenPadding: const EdgeInsets.only(bottom: 12),
      shape: const Border(),
      trailing: JkIcon(JkIcons.chevronDown, color: context.jk.muted),
      title: Text(
        AppLocalizations.of(context).letterSeeSent,
        style: theme.textTheme.bodyLarge,
      ),
      children: [
        Container(
          width: double.infinity,
          padding: const EdgeInsets.all(14),
          decoration: BoxDecoration(
            color: context.jk.chip,
            borderRadius: BorderRadius.circular(12),
          ),
          child: Text(text, style: theme.textTheme.bodySmall),
        ),
      ],
    );
  }
}

/// Fonction réservée aux abonnés.
class WritingLocked extends StatelessWidget {
  const WritingLocked({
    super.key,
    required this.title,
    required this.text,
    required this.onPremium,
  });

  final String title;
  final String text;
  final VoidCallback onPremium;

  @override
  Widget build(BuildContext context) => Column(
    crossAxisAlignment: CrossAxisAlignment.stretch,
    children: [
      Semantics(
        header: true,
        child: Text(title, style: Theme.of(context).textTheme.titleLarge),
      ),
      const SizedBox(height: 8),
      Text(text, style: Theme.of(context).textTheme.bodyLarge),
      const SizedBox(height: 18),
      FilledButton.icon(
        onPressed: onPremium,
        icon: const JkIcon(
          JkIcons.crown,
          filled: true,
          color: JobKibarColors.white,
        ),
        label: Text(
          AppLocalizations.of(context).candidacyPremiumMore,
          textAlign: TextAlign.center,
        ),
      ),
    ],
  );
}

/// Demande d'accord avant le premier envoi. Son texte porte la version `letterConsentVersion`.
class WritingConsent extends StatelessWidget {
  const WritingConsent({
    super.key,
    required this.recipient,
    required this.onAccept,
  });

  final String recipient;
  final VoidCallback? onAccept;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final theme = Theme.of(context);
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Semantics(
          header: true,
          child: Text(
            l10n.letterConsentTitle,
            style: theme.textTheme.titleLarge,
          ),
        ),
        const SizedBox(height: 6),
        for (final (icon, text) in [
          (JkIcons.share, l10n.letterConsentSent(recipient)),
          (JkIcons.lock, l10n.letterConsentKept),
          (JkIcons.phone, l10n.letterConsentStored),
          (JkIcons.eye, l10n.letterConsentCheck),
          (JkIcons.info, l10n.letterConsentWithdraw),
        ])
          Padding(
            padding: const EdgeInsets.symmetric(vertical: 8),
            child: Row(
              crossAxisAlignment: CrossAxisAlignment.start,
              spacing: 12,
              children: [
                JkIcon(icon, size: 24, color: context.jk.primary),
                Expanded(child: Text(text, style: theme.textTheme.bodyLarge)),
              ],
            ),
          ),
        const SizedBox(height: 14),
        FilledButton(onPressed: onAccept, child: Text(l10n.letterConsentGive)),
      ],
    );
  }
}

class WritingWait extends StatelessWidget {
  const WritingWait(this.text, {super.key});

  final String text;

  @override
  Widget build(BuildContext context) => Center(
    child: Padding(
      padding: const EdgeInsets.all(32),
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          const CircularProgressIndicator(),
          const SizedBox(height: 24),
          Semantics(
            liveRegion: true,
            child: Text(
              text,
              textAlign: TextAlign.center,
              style: Theme.of(context).textTheme.bodyLarge,
            ),
          ),
        ],
      ),
    ),
  );
}

Future<bool> confirm(
  BuildContext context,
  String title,
  String text,
  String action,
) async =>
    await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: Text(title),
        content: Text(text),
        actions: [
          TextButton(
            onPressed: () => Navigator.of(context).pop(false),
            child: Text(AppLocalizations.of(context).cancel),
          ),
          TextButton(
            onPressed: () => Navigator.of(context).pop(true),
            style: TextButton.styleFrom(foregroundColor: context.jk.red),
            child: Text(action),
          ),
        ],
      ),
    ) ??
    false;
