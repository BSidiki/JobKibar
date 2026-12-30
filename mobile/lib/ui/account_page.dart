import 'package:material_ui/material_ui.dart';

import '../data/account_controller.dart';
import '../data/personal_files.dart';
import '../data/phone.dart';
import '../l10n/app_localizations.dart';
import 'account_form.dart';
import 'brand/icons.dart';
import 'email_code_pages.dart';
import 'message_view.dart';
import 'resume_page.dart';
import 'settings_page.dart';
import 'sign_in_page.dart';
import 'theme.dart';

/// Ouvre une page qui se ferme avec `true` en cas de succès, puis confirme en bas de l'écran.
Future<void> _openAndConfirm(
  BuildContext context,
  Widget page,
  String done,
) async {
  final messenger = ScaffoldMessenger.of(context);
  final succeeded = await Navigator.of(context)
      .push<bool>(MaterialPageRoute(builder: (_) => page));
  if (succeeded ?? false) {
    messenger.showSnackBar(SnackBar(content: Text(done)));
  }
}

/// Profil : identité, informations, CV, candidatures, entretiens, recherches, abonnement et paramètres.
class AccountPage extends StatelessWidget {
  const AccountPage({
    super.key,
    required this.account,
    required this.files,
    required this.onBack,
    required this.onPremium,
    required this.onCandidacies,
    required this.onInterviews,
    required this.onSearches,
    required this.onSettings,
  });

  final AccountController account;
  final PersonalFiles files;
  final VoidCallback onBack;
  final Future<void> Function() onPremium;
  final VoidCallback onCandidacies;
  final VoidCallback onInterviews;
  final VoidCallback onSearches;
  final VoidCallback onSettings;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final settings = SettingLine(
      icon: JkIcons.settings,
      filled: true,
      title: l10n.settings,
      chevron: true,
      onTap: onSettings,
    );
    return Scaffold(
      appBar: AppBar(
        leading: BackButton(onPressed: onBack),
        title: Text(l10n.profileTitle),
      ),
      body: ListenableBuilder(
        listenable: account,
        builder: (context, _) => ListView(
          padding: const EdgeInsets.fromLTRB(14, 0, 14, 16),
          children: account.signedIn
              ? [..._buildAccount(context, l10n), settings]
              : [
                  MessageView(
                    icon: JkIcons.user,
                    text: l10n.profileGuest,
                    actionLabel: l10n.registerTitle,
                    onAction: () => askToSignIn(context, account),
                  ),
                  const Divider(),
                  settings,
                ],
        ),
      ),
    );
  }

  List<Widget> _buildAccount(BuildContext context, AppLocalizations l10n) => [
    _Identity(account: account, files: files),
    const SizedBox(height: 18),
    const Divider(),
    if (!account.emailVerified)
      SettingLine(
        icon: JkIcons.mail,
        color: context.jk.primary,
        title: l10n.emailVerify,
        chevron: true,
        onTap: () => _openAndConfirm(
          context,
          EmailVerificationPage(account: account),
          l10n.emailVerified,
        ),
      ),
    SettingLine(
      icon: JkIcons.user,
      title: l10n.nameEdit,
      chevron: true,
      onTap: () => _openAndConfirm(
        context,
        DetailsPage(account: account, files: files),
        l10n.nameSaved,
      ),
    ),
    SettingLine(
      icon: JkIcons.fileCv,
      title: l10n.resume,
      chevron: true,
      onTap: () => Navigator.of(context).push<void>(
        MaterialPageRoute(
          builder: (_) =>
              ResumePage(files: files, account: account, onPremium: onPremium),
        ),
      ),
    ),
    SettingLine(
      icon: JkIcons.clipboard,
      title: l10n.candidacies,
      chevron: true,
      onTap: onCandidacies,
    ),
    SettingLine(
      icon: JkIcons.school,
      title: l10n.interviewGuides,
      chevron: true,
      onTap: onInterviews,
    ),
    SettingLine(
      icon: JkIcons.search,
      title: l10n.searches,
      chevron: true,
      onTap: onSearches,
    ),
    SettingLine(
      icon: JkIcons.crown,
      title: l10n.mySubscription,
      trailing: account.subscriber ? _PremiumTag(l10n.premium) : null,
      chevron: true,
      onTap: onPremium,
    ),
  ];
}

class _PremiumTag extends StatelessWidget {
  const _PremiumTag(this.label);

  final String label;

  @override
  Widget build(BuildContext context) => Container(
    padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 5),
    decoration: BoxDecoration(
      color: JobKibarColors.gold,
      borderRadius: BorderRadius.circular(10),
    ),
    child: Text(
      label,
      style: const TextStyle(
        fontFamily: 'Poppins',
        fontWeight: FontWeight.w600,
        fontSize: 13.5,
        color: JobKibarColors.ink,
      ),
    ),
  );
}

/// Photo, nom, adresse et téléphone, centrés.
class _Identity extends StatelessWidget {
  const _Identity({required this.account, required this.files});

  final AccountController account;
  final PersonalFiles files;

  Future<void> _changePhoto(BuildContext context) async {
    final l10n = AppLocalizations.of(context);
    var remove = false;
    if (files.photo != null) {
      final choice = await showModalBottomSheet<bool>(
        context: context,
        useSafeArea: true,
        showDragHandle: true,
        builder: (context) => Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            ListTile(
              leading: const JkIcon(JkIcons.camera),
              title: Text(l10n.photoChange),
              onTap: () => Navigator.of(context).pop(false),
            ),
            ListTile(
              leading: const JkIcon(JkIcons.trash),
              title: Text(l10n.photoRemove),
              onTap: () => Navigator.of(context).pop(true),
            ),
            const SizedBox(height: 12),
          ],
        ),
      );
      if (choice == null || !context.mounted) return;
      remove = choice;
    }
    await tryWithFile(context, remove ? files.removePhoto : files.choosePhoto);
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final theme = Theme.of(context);
    const size = 116.0;
    final placeholder = Center(
      child: JkIcon(
        JkIcons.user,
        size: 64,
        filled: true,
        color: context.jk.muted,
      ),
    );
    return Column(
      children: [
        const SizedBox(height: 4),
        Semantics(
          button: true,
          label: l10n.profilePhoto,
          child: GestureDetector(
            key: const ValueKey('photo'),
            onTap: () => _changePhoto(context),
            child: Stack(
              children: [
                Container(
                  width: size,
                  height: size,
                  clipBehavior: Clip.antiAlias,
                  decoration: BoxDecoration(
                    color: context.jk.chip,
                    shape: BoxShape.circle,
                  ),
                  child: ListenableBuilder(
                    listenable: files,
                    builder: (context, _) => switch (files.photo) {
                      final photo? => Image.memory(
                        photo,
                        fit: BoxFit.cover,
                        gaplessPlayback: true,
                        excludeFromSemantics: true,
                        errorBuilder: (_, _, _) => placeholder,
                      ),
                      null => placeholder,
                    },
                  ),
                ),
                Positioned(
                  right: 0,
                  bottom: 4,
                  child: Container(
                    padding: const EdgeInsets.all(7),
                    decoration: BoxDecoration(
                      color: JobKibarColors.primary,
                      shape: BoxShape.circle,
                      border: Border.all(color: context.jk.surface, width: 2),
                    ),
                    child: const JkIcon(
                      JkIcons.camera,
                      size: 18,
                      filled: true,
                      color: JobKibarColors.white,
                    ),
                  ),
                ),
              ],
            ),
          ),
        ),
        const SizedBox(height: 14),
        if (account.name case final name?)
          Text(
            name,
            textAlign: TextAlign.center,
            style: theme.textTheme.headlineSmall,
          ),
        const SizedBox(height: 4),
        Text(
          account.email ?? '',
          textAlign: TextAlign.center,
          style: theme.textTheme.bodyMedium,
        ),
        if (account.phone case final phone?)
          Padding(
            padding: const EdgeInsets.only(top: 4),
            child: Row(
              mainAxisAlignment: MainAxisAlignment.center,
              children: [
                const JkIcon(JkIcons.phone, size: 20),
                const SizedBox(width: 10),
                Text(displayPhone(phone), style: theme.textTheme.bodyMedium),
              ],
            ),
          ),
        const SizedBox(height: 4),
        Text(
          account.emailVerified ? l10n.emailVerified : l10n.emailNotVerified,
          style: theme.textTheme.bodySmall?.copyWith(
            color: account.emailVerified ? context.jk.verified : context.jk.red,
          ),
        ),
      ],
    );
  }
}

/// Nom et téléphone de la personne, puis mot de passe et suppression du compte. Se ferme avec `true` une fois enregistrés.
class DetailsPage extends StatefulWidget {
  const DetailsPage({super.key, required this.account, required this.files});

  final AccountController account;
  final PersonalFiles files;

  @override
  State<DetailsPage> createState() => _DetailsPageState();
}

class _DetailsPageState extends State<DetailsPage> {
  final _form = GlobalKey<AccountFormState>();
  late final _name = TextEditingController(text: widget.account.name);
  late final _phone = PhoneInput(widget.account.phone);

  @override
  void dispose() {
    _name.dispose();
    _phone.dispose();
    super.dispose();
  }

  /// Sans compte, cette page n'a plus d'objet.
  Future<void> _delete() async {
    final navigator = Navigator.of(context);
    await _openAndConfirm(
      context,
      DeleteAccountPage(account: widget.account, files: widget.files),
      AppLocalizations.of(context).accountDeleted,
    );
    if (mounted && !widget.account.signedIn) navigator.pop();
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return Scaffold(
      appBar: AppBar(title: Text(l10n.nameEdit)),
      body: SafeArea(
        child: AccountForm(
          key: _form,
          intro: l10n.nameInfo,
          action: l10n.nameSave,
          onSubmit: () async {
            await widget.account.setProfile(
              name: _name.text,
              phone: _phone.value!,
            );
            if (context.mounted) Navigator.of(context).pop(true);
          },
          footer: Column(
            children: [
              const SizedBox(height: 20),
              const Divider(),
              SettingLine(
                icon: JkIcons.lock,
                title: l10n.passwordChange,
                chevron: true,
                onTap: () => _openAndConfirm(
                  context,
                  ChangePasswordPage(account: widget.account),
                  l10n.passwordChanged,
                ),
              ),
              SettingLine(
                icon: JkIcons.trash,
                title: l10n.accountDelete,
                color: context.jk.red,
                chevron: true,
                onTap: _delete,
              ),
            ],
          ),
          fields: [
            NameField(controller: _name),
            PhoneField(
              input: _phone,
              onSubmitted: () => _form.currentState?.submit(),
            ),
          ],
        ),
      ),
    );
  }
}

class ChangePasswordPage extends StatefulWidget {
  const ChangePasswordPage({super.key, required this.account});

  final AccountController account;

  @override
  State<ChangePasswordPage> createState() => _ChangePasswordPageState();
}

class _ChangePasswordPageState extends State<ChangePasswordPage> {
  final _form = GlobalKey<AccountFormState>();
  final _current = TextEditingController();
  final _replacement = TextEditingController();

  @override
  void dispose() {
    _current.dispose();
    _replacement.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return Scaffold(
      appBar: AppBar(title: Text(l10n.passwordLabel)),
      body: SafeArea(
        child: AccountForm(
          key: _form,
          intro: l10n.passwordChangeInfo,
          action: l10n.passwordChange,
          onSubmit: () async {
            await widget.account.changePassword(
              _current.text,
              _replacement.text,
            );
            if (context.mounted) Navigator.of(context).pop(true);
          },
          fields: [
            PasswordField(controller: _current, label: l10n.passwordCurrent),
            PasswordField(
              controller: _replacement,
              label: l10n.passwordNew,
              isNew: true,
              onSubmitted: () => _form.currentState?.submit(),
            ),
          ],
        ),
      ),
    );
  }
}

class DeleteAccountPage extends StatefulWidget {
  const DeleteAccountPage({
    super.key,
    required this.account,
    required this.files,
  });

  final AccountController account;
  final PersonalFiles files;

  @override
  State<DeleteAccountPage> createState() => _DeleteAccountPageState();
}

class _DeleteAccountPageState extends State<DeleteAccountPage> {
  final _password = TextEditingController();

  @override
  void dispose() {
    _password.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return Scaffold(
      appBar: AppBar(title: Text(l10n.accountDelete)),
      body: SafeArea(
        child: AccountForm(
          intro: l10n.accountDeleteInfo,
          action: l10n.accountDelete,
          destructive: true,
          onSubmit: () async {
            final owner = widget.account.email;
            await widget.account.deleteAccount(_password.text);
            if (owner != null) await widget.files.forget(owner);
            if (context.mounted) Navigator.of(context).pop(true);
          },
          fields: [
            PasswordField(controller: _password, label: l10n.passwordCurrent),
          ],
        ),
      ),
    );
  }
}
