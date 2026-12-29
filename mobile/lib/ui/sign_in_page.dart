import 'package:flutter/gestures.dart';
import 'package:flutter/services.dart';
import 'package:material_ui/material_ui.dart';

import '../data/account_controller.dart';
import '../data/api_client.dart';
import '../data/phone.dart';
import '../l10n/app_localizations.dart';
import 'account_form.dart';
import 'brand/decor.dart';
import 'brand/icons.dart';
import 'brand/logo.dart';
import 'email_code_pages.dart';
import 'legal_page.dart';
import 'theme.dart';

/// Ouvre l'inscription, ou la connexion si [registering] est faux ; renvoie `true` une fois la personne connectée.
Future<bool> askToSignIn(
  BuildContext context,
  AccountController account, {
  bool registering = true,
}) async =>
    await openSignIn(context, account, registering: registering) ?? false;

/// Comme [askToSignIn], mais distingue « Continuer sans compte », `false`, d'un simple retour, `null`.
Future<bool?> openSignIn(
  BuildContext context,
  AccountController account, {
  required bool registering,
}) => Navigator.of(context).push<bool>(
  MaterialPageRoute(
    fullscreenDialog: true,
    builder: (_) => SignInPage(account: account, registering: registering),
  ),
);

/// Inscription ou connexion d'un candidat. Se ferme avec `true` en cas de succès, `false` pour continuer sans compte.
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
  final _signInForm = GlobalKey<AccountFormState>();
  final _email = TextEditingController();
  final _identifier = TextEditingController();
  final _password = TextEditingController();
  final _confirmation = TextEditingController();
  final _name = TextEditingController();
  final _phone = PhoneInput();
  bool _remember = true;
  late bool _registering = widget.registering;

  @override
  void dispose() {
    _email.dispose();
    _identifier.dispose();
    _password.dispose();
    _confirmation.dispose();
    _name.dispose();
    _phone.dispose();
    super.dispose();
  }

  Future<void> _submit() async {
    await (_registering
        ? widget.account.register(
            _email.text.trim(),
            _password.text,
            termsVersion: legalVersion,
            name: _name.text.trim(),
            phone: _phone.value!,
          )
        : widget.account.signIn(
            signInIdentifier(_identifier.text)!,
            _password.text,
            remember: _remember,
          ));
    TextInput.finishAutofillContext();
    if (mounted) Navigator.of(context).pop(true);
  }

  Future<void> _recover() async {
    final navigator = Navigator.of(context);
    final typed = _identifier.text.trim();
    final recovered = await navigator.push<bool>(
      MaterialPageRoute(
        builder: (_) => PasswordResetPage(
          account: widget.account,
          // Le code part toujours par e-mail, même pour qui se connecte avec son téléphone.
          email: isEmailAddress(typed) ? typed : '',
          remember: _remember,
        ),
      ),
    );
    if ((recovered ?? false) && mounted) navigator.pop(true);
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return Scaffold(
      // La connexion se quitte par « Continuer sans compte » ou le retour d'Android.
      appBar: _registering ? AppBar(toolbarHeight: 44) : null,
      body: LayoutBuilder(
        builder: (context, constraints) => SingleChildScrollView(
          child: ConstrainedBox(
            constraints: BoxConstraints(minHeight: constraints.maxHeight),
            child: Column(
              mainAxisAlignment: MainAxisAlignment.spaceBetween,
              children: [
                SafeArea(
                  bottom: _registering,
                  child: _registering
                      ? _buildRegister(l10n)
                      : _buildSignIn(l10n),
                ),
                if (!_registering)
                  SizedBox(
                    width: double.infinity,
                    height: constraints.maxWidth * .17,
                    child: const CustomPaint(painter: ValleyPainter()),
                  ),
              ],
            ),
          ),
        ),
      ),
    );
  }

  void _switchMode() {
    if (_registering) {
      if (_email.text.trim() case final email when email.isNotEmpty) {
        _identifier.text = email;
      }
    } else if (_identifier.text.trim() case final typed
        when isEmailAddress(typed)) {
      _email.text = typed;
    }
    setState(() => _registering = !_registering);
  }

  Widget _buildRegister(AppLocalizations l10n) => AccountForm(
    key: _form,
    header: FormHeader(
      mark: const JobKibarLogo(width: 126),
      title: l10n.registerTitle,
    ),
    action: l10n.registerAction,
    onSubmit: _submit,
    describe: (error) =>
        error.failure == ApiFailure.conflict ? l10n.emailTaken : null,
    fields: [
      NameField(controller: _name, required: true),
      EmailField(controller: _email),
      PhoneField(input: _phone),
      PasswordField(
        controller: _password,
        label: l10n.passwordLabel,
        isNew: true,
      ),
      PasswordField(
        controller: _confirmation,
        label: l10n.passwordConfirm,
        repeats: _password,
      ),
      const _TermsField(),
    ],
    footer: Padding(
      padding: const EdgeInsets.only(top: 14),
      child: LinkButton(label: l10n.signInInstead, onPressed: _switchMode),
    ),
  );

  Widget _buildSignIn(AppLocalizations l10n) => AccountForm(
    key: _signInForm,
    header: Padding(
      padding: const EdgeInsets.only(top: 22),
      child: FormHeader(mark: const _Slogan(), title: l10n.signInHeading),
    ),
    action: l10n.signInAction,
    actionIcon: JkIcons.arrowRight,
    onSubmit: _submit,
    describe: (error) => error.failure == ApiFailure.unauthorized
        ? signInIdentifier(_identifier.text)?.startsWith('+') ?? false
              ? l10n.signInPhoneRefused
              : l10n.signInRefused
        : null,
    fields: [
      IdentifierField(controller: _identifier),
      PasswordField(
        controller: _password,
        label: l10n.passwordLabel,
        onSubmitted: () => _signInForm.currentState?.submit(),
      ),
      Wrap(
        alignment: WrapAlignment.spaceBetween,
        crossAxisAlignment: WrapCrossAlignment.center,
        children: [
          MergeSemantics(
            child: InkWell(
              onTap: () => setState(() => _remember = !_remember),
              child: Row(
                mainAxisSize: MainAxisSize.min,
                children: [
                  Checkbox(
                    value: _remember,
                    visualDensity: const VisualDensity(horizontal: -4),
                    onChanged: (value) => setState(() => _remember = value!),
                  ),
                  const SizedBox(width: 4),
                  Flexible(child: Text(l10n.rememberMe)),
                ],
              ),
            ),
          ),
          LinkButton(label: l10n.passwordForgotten, onPressed: _recover),
        ],
      ),
    ],
    footer: Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Padding(
          padding: const EdgeInsets.symmetric(vertical: 14),
          child: Row(
            children: [
              const Expanded(child: Divider(color: JobKibarColors.border)),
              Padding(
                padding: const EdgeInsets.symmetric(horizontal: 18),
                child: Text(l10n.signInOr),
              ),
              const Expanded(child: Divider(color: JobKibarColors.border)),
            ],
          ),
        ),
        OutlinedButton(
          onPressed: () => Navigator.of(context).pop(false),
          style: OutlinedButton.styleFrom(
            minimumSize: const Size(64, 56),
            backgroundColor: const Color(0xFFEAF6EC),
            foregroundColor: JobKibarColors.primaryDark,
            side: const BorderSide(color: JobKibarColors.primary, width: 1.6),
            shape: const RoundedRectangleBorder(
              borderRadius: BorderRadius.all(Radius.circular(16)),
            ),
          ),
          child: Row(
            mainAxisSize: MainAxisSize.min,
            children: [
              const JkIcon(
                JkIcons.user,
                size: 28,
                color: JobKibarColors.primary,
              ),
              const SizedBox(width: 14),
              Flexible(
                child: Text(l10n.signInGuest, textAlign: TextAlign.center),
              ),
            ],
          ),
        ),
        const SizedBox(height: 12),
        Wrap(
          alignment: WrapAlignment.center,
          crossAxisAlignment: WrapCrossAlignment.center,
          children: [
            Text(l10n.registerPrompt),
            const SizedBox(width: 4),
            LinkButton(label: l10n.registerLink, onPressed: _switchMode),
          ],
        ),
      ],
    ),
  );
}

/// Logo, slogan et trait doré.
class _Slogan extends StatelessWidget {
  const _Slogan();

  @override
  Widget build(BuildContext context) => Column(
    children: [
      const JobKibarLogo(width: 214),
      const SizedBox(height: 8),
      FittedBox(
        fit: BoxFit.scaleDown,
        child: Text(
          AppLocalizations.of(context).tagline,
          style: const TextStyle(
            fontSize: 15,
            fontWeight: FontWeight.w600,
            fontStyle: FontStyle.italic,
            color: JobKibarColors.ink,
          ),
        ),
      ),
      const SizedBox(height: 6),
      const Padding(
        padding: EdgeInsets.only(left: 90),
        child: CustomPaint(size: Size(210, 10), painter: SwooshPainter()),
      ),
    ],
  );
}

/// Case à cocher des conditions, avec un lien vers chaque texte.
class _TermsField extends StatefulWidget {
  const _TermsField();

  @override
  State<_TermsField> createState() => _TermsFieldState();
}

class _TermsFieldState extends State<_TermsField> {
  late final _terms = TapGestureRecognizer()
    ..onTap = () => LegalPage.open(context, LegalDocument.terms);
  late final _privacy = TapGestureRecognizer()
    ..onTap = () => LegalPage.open(context, LegalDocument.privacy);

  @override
  void dispose() {
    _terms.dispose();
    _privacy.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final theme = Theme.of(context);
    const link = TextStyle(
      color: JobKibarColors.primary,
      fontWeight: FontWeight.w600,
    );
    return FormField<bool>(
      initialValue: false,
      validator: (accepted) => accepted! ? null : l10n.termsMissing,
      builder: (field) => Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              // Case et liens restent séparés pour un lecteur d'écran.
              Semantics(
                container: true,
                child: Checkbox(
                  value: field.value,
                  semanticLabel:
                      '${l10n.termsBefore}${l10n.termsLink}'
                      '${l10n.termsBetween}${l10n.privacyLink}',
                  isError: field.hasError,
                  onChanged: field.didChange,
                ),
              ),
              Expanded(
                child: Padding(
                  padding: const EdgeInsets.only(top: 11),
                  child: Text.rich(
                    TextSpan(
                      children: [
                        TextSpan(text: l10n.termsBefore),
                        TextSpan(
                          text: l10n.termsLink,
                          style: link,
                          recognizer: _terms,
                        ),
                        TextSpan(text: l10n.termsBetween),
                        TextSpan(
                          text: l10n.privacyLink,
                          style: link,
                          recognizer: _privacy,
                        ),
                        TextSpan(text: l10n.termsAfter),
                      ],
                    ),
                    style: theme.textTheme.bodyMedium,
                  ),
                ),
              ),
            ],
          ),
          if (field.errorText case final error?)
            Padding(
              padding: const EdgeInsets.only(left: 14, top: 4),
              child: Text(
                error,
                style: theme.textTheme.bodySmall?.copyWith(
                  color: theme.colorScheme.error,
                ),
              ),
            ),
        ],
      ),
    );
  }
}
