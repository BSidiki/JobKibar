import 'package:material_ui/material_ui.dart';

import '../data/api_client.dart';
import '../data/phone.dart';
import '../l10n/app_localizations.dart';
import 'brand/flag.dart';
import 'brand/icons.dart';
import 'choice_sheet.dart';
import 'message_view.dart';
import 'theme.dart';

/// Formulaire de compte : explication, champs, erreur et bouton d'envoi.
class AccountForm extends StatefulWidget {
  const AccountForm({
    super.key,
    this.header,
    this.intro,
    required this.fields,
    required this.action,
    required this.onSubmit,
    this.destructive = false,
    this.footer,
    this.describe,
    this.actionIcon,
  });

  /// Logo ou pictogramme et titre, au-dessus de l'explication.
  final Widget? header;
  final String? intro;
  final List<Widget> fields;
  final String action;

  /// Pictogramme après le texte du bouton.
  final JkIconData? actionIcon;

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
      primary: false,
      padding: widget.header == null
          ? const EdgeInsets.all(16)
          : const EdgeInsets.fromLTRB(22, 0, 22, 24),
      child: Form(
        key: _form,
        child: AutofillGroup(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              ?widget.header,
              if (widget.intro case final intro?) ...[
                Text(
                  intro,
                  textAlign: widget.header == null ? null : TextAlign.center,
                  style: theme.textTheme.bodyLarge,
                ),
                const SizedBox(height: 20),
              ],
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
                    : widget.header == null
                    ? null
                    : FilledButton.styleFrom(
                        shape: const RoundedRectangleBorder(
                          borderRadius: BorderRadius.all(Radius.circular(16)),
                        ),
                      ),
                child: _sending
                    ? const SizedBox.square(
                        dimension: 20,
                        child: CircularProgressIndicator(strokeWidth: 2),
                      )
                    : Row(
                        mainAxisSize: MainAxisSize.min,
                        children: [
                          Flexible(
                            child: Text(
                              widget.action,
                              textAlign: TextAlign.center,
                            ),
                          ),
                          if (widget.actionIcon case final icon?) ...[
                            const SizedBox(width: 14),
                            JkIcon(icon, color: JobKibarColors.white),
                          ],
                        ],
                      ),
              ),
              ?widget.footer,
            ],
          ),
        ),
      ),
    );
  }
}

/// Logo ou pictogramme centré, puis titre, en haut d'un formulaire.
class FormHeader extends StatelessWidget {
  const FormHeader({super.key, required this.mark, required this.title});

  final Widget mark;
  final String title;

  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.only(bottom: 22),
    child: Column(
      children: [
        mark,
        const SizedBox(height: 20),
        Semantics(
          header: true,
          child: Text(
            title,
            textAlign: TextAlign.center,
            style: Theme.of(context).textTheme.headlineSmall
                ?.copyWith(fontSize: 26),
          ),
        ),
      ],
    ),
  );
}

/// Lien bleu et centré, sous le bouton d'un formulaire.
class LinkButton extends StatelessWidget {
  const LinkButton({super.key, required this.label, required this.onPressed});

  final String label;
  final VoidCallback onPressed;

  @override
  Widget build(BuildContext context) => TextButton(
    onPressed: onPressed,
    style: TextButton.styleFrom(
      foregroundColor: context.jk.link,
      minimumSize: const Size(48, 48),
      padding: const EdgeInsets.symmetric(horizontal: 6),
      textStyle: TextStyle(
        fontFamily: 'Poppins',
        fontWeight: FontWeight.w500,
        fontSize: 14.5,
        decoration: TextDecoration.underline,
        decorationColor: context.jk.link,
      ),
    ),
    child: Text(label, textAlign: TextAlign.center),
  );
}

/// Pictogramme au début d'un champ.
Widget _fieldIcon(JkIconData icon) => Padding(
  padding: const EdgeInsets.symmetric(horizontal: 14),
  // Sans ce cadre, le champ étire le pictogramme.
  child: Align(
    widthFactor: 1,
    heightFactor: 1,
    child: Builder(
      builder: (context) =>
          JkIcon(icon, size: 26, strokeWidth: 1.8, color: context.jk.ink),
    ),
  ),
);

/// Nom et prénoms, exigés à l'inscription seulement.
class NameField extends StatelessWidget {
  const NameField({super.key, required this.controller, this.required = false});

  final TextEditingController controller;
  final bool required;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return TextFormField(
      controller: controller,
      maxLength: 100,
      textCapitalization: TextCapitalization.words,
      textInputAction: TextInputAction.next,
      autofillHints: const [AutofillHints.name],
      validator: (value) =>
          required && (value ?? '').trim().isEmpty ? l10n.nameMissing : null,
      decoration: InputDecoration(
        labelText: l10n.nameLabel,
        prefixIcon: _fieldIcon(JkIcons.user),
        counterText: '',
      ),
    );
  }
}

/// Saisie d'un numéro de téléphone : un pays, qui donne l'indicatif, et un numéro.
class PhoneInput {
  PhoneInput([String? stored]) {
    final (country, number) = splitPhone(stored);
    this.country = ValueNotifier(country);
    this.number = TextEditingController(text: number);
  }

  late final ValueNotifier<String> country;
  late final TextEditingController number;

  /// Vide sans numéro, `null` s'il est incorrect.
  String? get value => internationalPhone(country.value, number.text);

  void dispose() {
    country.dispose();
    number.dispose();
  }
}

/// Numéro, facultatif sauf si [required], avec le drapeau et l'indicatif du pays.
class PhoneField extends StatelessWidget {
  const PhoneField({
    super.key,
    required this.input,
    this.onSubmitted,
    this.label,
    this.required = false,
  });

  final PhoneInput input;

  /// Remplace le nom habituel du champ.
  final String? label;
  final bool required;
  final VoidCallback? onSubmitted;

  Future<void> _chooseCountry(BuildContext context) async {
    final chosen = await chooseOne(
      context,
      title: AppLocalizations.of(context).phoneCountry,
      choices: [
        for (final MapEntry(key: country, value: code) in dialCodes.entries)
          (country, '$country  $code'),
      ],
      selected: input.country.value,
    );
    if (chosen != null) input.country.value = chosen;
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final onSubmitted = this.onSubmitted;
    return TextFormField(
      controller: input.number,
      keyboardType: TextInputType.phone,
      textInputAction: onSubmitted == null
          ? TextInputAction.next
          : TextInputAction.done,
      onFieldSubmitted: onSubmitted == null ? null : (_) => onSubmitted(),
      autofillHints: const [AutofillHints.telephoneNumber],
      validator: (_) => switch (input.value) {
        null => l10n.phoneInvalid,
        '' when required => l10n.phoneInvalid,
        _ => null,
      },
      decoration: InputDecoration(
        labelText: label ?? l10n.phoneLabel,
        errorMaxLines: 3,
        prefixIcon: Row(
          mainAxisSize: MainAxisSize.min,
          children: [
            _fieldIcon(JkIcons.phone),
            Tooltip(
              message: l10n.phoneCountry,
              child: InkWell(
                onTap: () => _chooseCountry(context),
                child: Padding(
                  padding: const EdgeInsets.fromLTRB(2, 14, 8, 14),
                  child: ValueListenableBuilder(
                    valueListenable: input.country,
                    builder: (context, country, _) => Row(
                      children: [
                        CountryFlag(country, width: 27, height: 18),
                        const SizedBox(width: 8),
                        Text(
                          dialCodes[country]!,
                          style: Theme.of(context).textTheme.bodyLarge,
                        ),
                      ],
                    ),
                  ),
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class EmailField extends StatelessWidget {
  const EmailField({super.key, required this.controller, this.example = false});

  final TextEditingController controller;

  /// Montre un exemple d'adresse à la place du nom du champ.
  final bool example;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final field = TextFormField(
      controller: controller,
      keyboardType: TextInputType.emailAddress,
      textInputAction: TextInputAction.next,
      autocorrect: false,
      autofillHints: const [AutofillHints.email],
      validator: (value) =>
          isEmailAddress(value?.trim() ?? '') ? null : l10n.emailInvalid,
      decoration: InputDecoration(
        labelText: example ? null : l10n.emailLabel,
        hintText: example ? l10n.emailExample : null,
        prefixIcon: _fieldIcon(JkIcons.mail),
        errorMaxLines: 3,
      ),
    );
    return example ? Semantics(label: l10n.emailLabel, child: field) : field;
  }
}

/// Adresse e-mail ou téléphone, pour se connecter.
class IdentifierField extends StatelessWidget {
  const IdentifierField({super.key, required this.controller});

  final TextEditingController controller;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return TextFormField(
      controller: controller,
      keyboardType: TextInputType.emailAddress,
      textInputAction: TextInputAction.next,
      autocorrect: false,
      autofillHints: const [AutofillHints.username, AutofillHints.email],
      validator: (value) =>
          signInIdentifier(value ?? '') == null ? l10n.identifierInvalid : null,
      decoration: InputDecoration(
        labelText: l10n.identifierLabel,
        prefixIcon: _fieldIcon(JkIcons.mail),
        errorMaxLines: 3,
      ),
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
    this.repeats,
    this.onSubmitted,
  });

  final TextEditingController controller;
  final String label;

  /// Mot de passe déjà saisi, que ce champ doit répéter.
  final TextEditingController? repeats;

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
        widget.isNew || widget.repeats != null
            ? AutofillHints.newPassword
            : AutofillHints.password,
      ],
      textInputAction: onSubmitted == null
          ? TextInputAction.next
          : TextInputAction.done,
      onFieldSubmitted: onSubmitted == null ? null : (_) => onSubmitted(),
      validator: (value) {
        if (widget.repeats case final first?) {
          return value == first.text ? null : l10n.passwordMismatch;
        }
        if (value == null || value.isEmpty) return l10n.passwordMissing;
        return widget.isNew && value.length < 8 ? l10n.passwordInvalid : null;
      },
      decoration: InputDecoration(
        labelText: widget.label,
        prefixIcon: _fieldIcon(JkIcons.lock),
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
