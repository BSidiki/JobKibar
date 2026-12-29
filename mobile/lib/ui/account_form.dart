import 'package:material_ui/material_ui.dart';

import '../data/api_client.dart';
import '../l10n/app_localizations.dart';
import 'brand/icons.dart';
import 'message_view.dart';

/// Formulaire de compte : explication, champs, erreur et bouton d'envoi.
class AccountForm extends StatefulWidget {
  const AccountForm({
    super.key,
    required this.intro,
    required this.fields,
    required this.action,
    required this.onSubmit,
    this.destructive = false,
    this.footer,
    this.describe,
  });

  final String intro;
  final List<Widget> fields;
  final String action;

  /// Appelé une fois tous les champs valides. Une [ApiException] s'affiche au-dessus du bouton.
  final Future<void> Function() onSubmit;
  final bool destructive;
  final Widget? footer;

  /// Explication propre à cette page, ou `null` pour le message habituel.
  final String? Function(ApiException error)? describe;

  @override
  State<AccountForm> createState() => AccountFormState();
}

class AccountFormState extends State<AccountForm> {
  final _form = GlobalKey<FormState>();
  bool _sending = false;
  ApiException? _error;

  Future<void> submit() async {
    if (_sending) return;
    setState(() => _error = null);
    if (!_form.currentState!.validate()) return;
    setState(() => _sending = true);
    try {
      await widget.onSubmit();
    } on ApiException catch (error) {
      if (mounted) setState(() => _error = error);
    } finally {
      if (mounted) setState(() => _sending = false);
    }
  }

  String _describe(AppLocalizations l10n, ApiException error) =>
      widget.describe?.call(error) ??
      switch (error.reason) {
        'WrongPassword' => l10n.passwordWrong,
        'PasswordPolicy' => l10n.passwordInvalid,
        'Unchanged' => l10n.passwordSame,
        'Email' => l10n.emailInvalid,
        'InvalidCode' => l10n.codeInvalid,
        _ => failureText(l10n, error.failure),
      };

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final theme = Theme.of(context);
    return SingleChildScrollView(
      padding: const EdgeInsets.all(16),
      child: Form(
        key: _form,
        child: AutofillGroup(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Text(widget.intro, style: theme.textTheme.bodyLarge),
              const SizedBox(height: 20),
              for (final field in widget.fields) ...[
                field,
                const SizedBox(height: 16),
              ],
              if (_error case final error?)
                Semantics(
                  liveRegion: true,
                  child: Padding(
                    padding: const EdgeInsets.only(bottom: 12),
                    child: Text(
                      _describe(l10n, error),
                      style: theme.textTheme.bodyMedium?.copyWith(
                        color: theme.colorScheme.error,
                      ),
                    ),
                  ),
                ),
              FilledButton(
                onPressed: _sending ? null : submit,
                style: widget.destructive
                    ? FilledButton.styleFrom(
                        backgroundColor: theme.colorScheme.error,
                      )
                    : null,
                child: _sending
                    ? const SizedBox.square(
                        dimension: 20,
                        child: CircularProgressIndicator(strokeWidth: 2),
                      )
                    : Text(widget.action, textAlign: TextAlign.center),
              ),
              ?widget.footer,
            ],
          ),
        ),
      ),
    );
  }
}

/// Prénom facultatif.
class NameField extends StatelessWidget {
  const NameField({super.key, required this.controller, this.onSubmitted});

  final TextEditingController controller;
  final VoidCallback? onSubmitted;

  @override
  Widget build(BuildContext context) {
    final onSubmitted = this.onSubmitted;
    return TextFormField(
      controller: controller,
      maxLength: 60,
      textCapitalization: TextCapitalization.words,
      textInputAction: onSubmitted == null
          ? TextInputAction.next
          : TextInputAction.done,
      onFieldSubmitted: onSubmitted == null ? null : (_) => onSubmitted(),
      autofillHints: const [AutofillHints.givenName],
      decoration: InputDecoration(
        labelText: AppLocalizations.of(context).nameLabel,
        counterText: '',
      ),
    );
  }
}

class EmailField extends StatelessWidget {
  const EmailField({super.key, required this.controller, this.onSubmitted});

  final TextEditingController controller;
  final VoidCallback? onSubmitted;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final onSubmitted = this.onSubmitted;
    return TextFormField(
      controller: controller,
      keyboardType: TextInputType.emailAddress,
      textInputAction: onSubmitted == null
          ? TextInputAction.next
          : TextInputAction.done,
      onFieldSubmitted: onSubmitted == null ? null : (_) => onSubmitted(),
      autocorrect: false,
      autofillHints: const [AutofillHints.email],
      validator: (value) =>
          RegExp(r'^[^@\s]+@[^@\s]+\.[^@\s]+$').hasMatch(value?.trim() ?? '')
          ? null
          : l10n.emailInvalid,
      decoration: InputDecoration(labelText: l10n.emailLabel, errorMaxLines: 3),
    );
  }
}

/// Code à six chiffres reçu par e-mail.
class CodeField extends StatelessWidget {
  const CodeField({super.key, required this.controller, this.onSubmitted});

  final TextEditingController controller;
  final VoidCallback? onSubmitted;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final onSubmitted = this.onSubmitted;
    return TextFormField(
      controller: controller,
      keyboardType: TextInputType.number,
      textInputAction: onSubmitted == null
          ? TextInputAction.next
          : TextInputAction.done,
      onFieldSubmitted: onSubmitted == null ? null : (_) => onSubmitted(),
      autofillHints: const [AutofillHints.oneTimeCode],
      validator: (value) =>
          RegExp(r'^\d{6}$')
              .hasMatch((value ?? '').replaceAll(RegExp(r'\s'), ''))
          ? null
          : l10n.codeMissing,
      decoration: InputDecoration(labelText: l10n.codeLabel, errorMaxLines: 3),
    );
  }
}

class PasswordField extends StatefulWidget {
  const PasswordField({
    super.key,
    required this.controller,
    required this.label,
    this.isNew = false,
    this.onSubmitted,
  });

  final TextEditingController controller;
  final String label;

  /// Mot de passe à choisir : sa longueur est expliquée et contrôlée.
  final bool isNew;
  final VoidCallback? onSubmitted;

  @override
  State<PasswordField> createState() => _PasswordFieldState();
}

class _PasswordFieldState extends State<PasswordField> {
  bool _visible = false;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final onSubmitted = widget.onSubmitted;
    return TextFormField(
      controller: widget.controller,
      obscureText: !_visible,
      autocorrect: false,
      enableSuggestions: false,
      autofillHints: [
        widget.isNew ? AutofillHints.newPassword : AutofillHints.password,
      ],
      textInputAction: onSubmitted == null
          ? TextInputAction.next
          : TextInputAction.done,
      onFieldSubmitted: onSubmitted == null ? null : (_) => onSubmitted(),
      validator: (value) {
        if (value == null || value.isEmpty) return l10n.passwordMissing;
        return widget.isNew && value.length < 8 ? l10n.passwordInvalid : null;
      },
      decoration: InputDecoration(
        labelText: widget.label,
        helperText: widget.isNew ? l10n.passwordHint : null,
        helperMaxLines: 3,
        errorMaxLines: 4,
        suffixIcon: IconButton(
          tooltip: _visible ? l10n.passwordHide : l10n.passwordShow,
          icon: JkIcon(_visible ? JkIcons.eyeOff : JkIcons.eye),
          onPressed: () => setState(() => _visible = !_visible),
        ),
      ),
    );
  }
}
