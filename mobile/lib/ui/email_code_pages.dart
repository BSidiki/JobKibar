import 'package:flutter/services.dart';
import 'package:material_ui/material_ui.dart';

import '../data/account_controller.dart';
import '../data/api_client.dart';
import '../l10n/app_localizations.dart';
import 'account_form.dart';
import 'brand/icons.dart';
import 'message_view.dart';
import 'theme.dart';

/// Mot de passe oublié : l'adresse, puis le code reçu et le nouveau mot de passe. Se ferme avec `true` une fois la
/// personne connectée.
class PasswordResetPage extends StatefulWidget {
  const PasswordResetPage({
    super.key,
    required this.account,
    required this.email,
    this.remember = true,
  });

  final AccountController account;
  final String email;

  /// Choix « Se souvenir de moi » de la page de connexion.
  final bool remember;

  @override
  State<PasswordResetPage> createState() => _PasswordResetPageState();
}

class _PasswordResetPageState extends State<PasswordResetPage> {
  final _form = GlobalKey<AccountFormState>();
  late final _email = TextEditingController(text: widget.email);
  final _code = TextEditingController();
  final _password = TextEditingController();

  /// Adresse à laquelle un code a été demandé.
  String? _sentTo;

  @override
  void dispose() {
    _email.dispose();
    _code.dispose();
    _password.dispose();
    super.dispose();
  }

  Future<void> _request() async {
    final email = _email.text.trim();
    await widget.account.requestPasswordReset(
      email,
      Localizations.localeOf(context).languageCode,
    );
    if (mounted) setState(() => _sentTo = email);
  }

  Future<void> _reset() async {
    await widget.account.resetPassword(
      _sentTo!,
      _code.text.trim(),
      _password.text,
      remember: widget.remember,
    );
    TextInput.finishAutofillContext();
    if (mounted) Navigator.of(context).pop(true);
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final sentTo = _sentTo;
    return Scaffold(
      appBar: AppBar(toolbarHeight: 44),
      body: SafeArea(
        child: sentTo == null
            ? AccountForm(
                key: const ValueKey('adresse'),
                header: FormHeader(
                  mark: const _Mark(JkIcons.lock),
                  title: l10n.passwordForgottenTitle,
                ),
                intro: l10n.passwordForgottenInfo,
                action: l10n.codeSend,
                onSubmit: _request,
                fields: [EmailField(controller: _email, example: true)],
                footer: Padding(
                  padding: const EdgeInsets.only(top: 24),
                  child: LinkButton(
                    label: l10n.backToSignIn,
                    onPressed: () => Navigator.of(context).pop(),
                  ),
                ),
              )
            : AccountForm(
                key: _form,
                header: FormHeader(
                  mark: const _Mark(JkIcons.mail),
                  title: l10n.passwordCodeTitle,
                ),
                intro: l10n.passwordCodeSent(sentTo),
                action: l10n.passwordSave,
                onSubmit: _reset,
                fields: [
                  CodeField(controller: _code),
                  PasswordField(
                    controller: _password,
                    label: l10n.passwordNew,
                    isNew: true,
                    onSubmitted: () => _form.currentState?.submit(),
                  ),
                ],
                footer: _Resend(onPressed: _request),
              ),
      ),
    );
  }
}

/// Grand pictogramme vert en haut de la page.
class _Mark extends StatelessWidget {
  const _Mark(this.icon);

  final JkIconData icon;

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.only(top: 14, bottom: 4),
    child: JkIcon(
      icon,
      size: 104,
      color: JobKibarColors.primary,
      strokeWidth: 1.7,
    ),
  );
}

/// Vérification de l'adresse du compte connecté. Se ferme avec `true` une fois l'adresse vérifiée.
class EmailVerificationPage extends StatefulWidget {
  const EmailVerificationPage({super.key, required this.account});

  final AccountController account;

  @override
  State<EmailVerificationPage> createState() => _EmailVerificationPageState();
}

class _EmailVerificationPageState extends State<EmailVerificationPage> {
  final _form = GlobalKey<AccountFormState>();
  final _code = TextEditingController();
  bool _sent = false;

  @override
  void dispose() {
    _code.dispose();
    super.dispose();
  }

  Future<void> _request() async {
    final sent = await widget.account.requestEmailVerification(
      Localizations.localeOf(context).languageCode,
    );
    if (!mounted) return;
    if (sent) {
      setState(() => _sent = true);
    } else {
      Navigator.of(context).pop(true);
    }
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final email = widget.account.email ?? '';
    return Scaffold(
      appBar: AppBar(title: Text(l10n.emailLabel)),
      body: SafeArea(
        child: _sent
            ? AccountForm(
                key: _form,
                intro: l10n.emailCodeSent(email),
                action: l10n.emailVerify,
                onSubmit: () async {
                  await widget.account.verifyEmail(_code.text.trim());
                  if (context.mounted) Navigator.of(context).pop(true);
                },
                fields: [
                  CodeField(
                    controller: _code,
                    onSubmitted: () => _form.currentState?.submit(),
                  ),
                ],
                footer: _Resend(onPressed: _request),
              )
            : AccountForm(
                key: const ValueKey('envoi'),
                intro: l10n.emailVerifyInfo(email),
                action: l10n.codeRequest,
                onSubmit: _request,
                fields: const [],
              ),
      ),
    );
  }
}

class _Resend extends StatefulWidget {
  const _Resend({required this.onPressed});

  final Future<void> Function() onPressed;

  @override
  State<_Resend> createState() => _ResendState();
}

class _ResendState extends State<_Resend> {
  bool _sending = false;

  Future<void> _send() async {
    final l10n = AppLocalizations.of(context);
    final messenger = ScaffoldMessenger.of(context);
    setState(() => _sending = true);
    String result;
    try {
      await widget.onPressed();
      result = l10n.codeResent;
    } on ApiException catch (error) {
      result = error.failure == ApiFailure.busy
          ? l10n.codeTooSoon
          : failureText(l10n, error.failure);
    }
    if (!mounted) return;
    setState(() => _sending = false);
    messenger
      ..clearSnackBars()
      ..showSnackBar(SnackBar(content: Text(result)));
  }

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.only(top: 8),
    child: TextButton(
      onPressed: _sending ? null : _send,
      child: Text(
        AppLocalizations.of(context).codeResend,
        textAlign: TextAlign.center,
      ),
    ),
  );
}
