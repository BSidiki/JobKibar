import 'package:flutter/services.dart';
import 'package:material_ui/material_ui.dart';

import '../data/account_controller.dart';
import '../data/api_client.dart';
import '../l10n/app_localizations.dart';
import 'account_form.dart';
import 'email_code_pages.dart';

/// Ouvre l'inscription, ou la connexion si [registering] est faux ; renvoie `true` une fois la personne connectée.
Future<bool> askToSignIn(
  BuildContext context,
  AccountController account, {
  bool registering = true,
}) async =>
    await Navigator.of(context).push<bool>(
      MaterialPageRoute(
        fullscreenDialog: true,
        builder: (_) => SignInPage(account: account, registering: registering),
      ),
    ) ??
    false;

/// Inscription ou connexion d'un candidat. Se ferme avec `true` en cas de succès.
class SignInPage extends StatefulWidget {
  const SignInPage({super.key, required this.account, this.registering = true});

  final AccountController account;

  /// Mode affiché en premier ; la personne peut en changer.
  final bool registering;

  @override
  State<SignInPage> createState() => _SignInPageState();
}

class _SignInPageState extends State<SignInPage> {
  final _form = GlobalKey<AccountFormState>();
  final _email = TextEditingController();
  final _password = TextEditingController();
  final _name = TextEditingController();
  late bool _registering = widget.registering;

  @override
  void dispose() {
    _email.dispose();
    _password.dispose();
    _name.dispose();
    super.dispose();
  }

  Future<void> _submit() async {
    final email = _email.text.trim();
    final name = _name.text.trim();
    await (_registering
        ? widget.account.register(
            email,
            _password.text,
            name: name.isEmpty ? null : name,
          )
        : widget.account.signIn(email, _password.text));
    TextInput.finishAutofillContext();
    if (mounted) Navigator.of(context).pop(true);
  }

  Future<void> _recover() async {
    final navigator = Navigator.of(context);
    final recovered = await navigator.push<bool>(
      MaterialPageRoute(
        builder: (_) => PasswordResetPage(
          account: widget.account,
          email: _email.text.trim(),
        ),
      ),
    );
    if ((recovered ?? false) && mounted) navigator.pop(true);
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return Scaffold(
      appBar: AppBar(
        title: Text(_registering ? l10n.registerTitle : l10n.signInTitle),
      ),
      body: SafeArea(
        child: AccountForm(
          key: _form,
          intro: l10n.registerIntro,
          action: _registering ? l10n.registerAction : l10n.signInAction,
          onSubmit: _submit,
          describe: (error) => switch (error.failure) {
            ApiFailure.conflict => l10n.emailTaken,
            ApiFailure.unauthorized => l10n.signInRefused,
            _ => null,
          },
          fields: [
            if (_registering) NameField(controller: _name),
            EmailField(controller: _email),
            PasswordField(
              // Le message d'erreur d'un mode ne doit pas rester dans l'autre.
              key: ValueKey(_registering),
              controller: _password,
              label: l10n.passwordLabel,
              isNew: _registering,
              onSubmitted: () => _form.currentState?.submit(),
            ),
            if (!_registering)
              Align(
                alignment: AlignmentDirectional.centerStart,
                child: TextButton(
                  onPressed: _recover,
                  child: Text(l10n.passwordForgotten),
                ),
              ),
          ],
          footer: Padding(
            padding: const EdgeInsets.only(top: 8),
            child: TextButton(
              onPressed: () => setState(() => _registering = !_registering),
              child: Text(
                _registering ? l10n.signInInstead : l10n.registerInstead,
                textAlign: TextAlign.center,
              ),
            ),
          ),
        ),
      ),
    );
  }
}
