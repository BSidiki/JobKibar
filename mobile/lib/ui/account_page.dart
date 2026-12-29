import 'package:material_ui/material_ui.dart';

import '../data/account_controller.dart';
import '../l10n/app_localizations.dart';
import 'account_form.dart';
import 'brand/icons.dart';
import 'email_code_pages.dart';
import 'message_view.dart';
import 'sign_in_page.dart';
import 'theme.dart';

/// Profil : informations, adresse, langue, Premium, mot de passe, déconnexion et suppression du compte.
class AccountPage extends StatelessWidget {
  const AccountPage({
    super.key,
    required this.account,
    required this.onBack,
    required this.onToggleLanguage,
    required this.onPremium,
    required this.onCandidacies,
    required this.onSearches,
    required this.serverAddress,
    this.onServer,
  });

  final AccountController account;
  final VoidCallback onBack;
  final VoidCallback onToggleLanguage;
  final VoidCallback onPremium;
  final VoidCallback onCandidacies;
  final VoidCallback onSearches;
  final String serverAddress;

  /// Change l'adresse de l'API ; `null` en version de production.
  final VoidCallback? onServer;

  Future<void> _open(BuildContext context, Widget page, String done) async {
    final messenger = ScaffoldMessenger.of(context);
    final succeeded = await Navigator.of(context)
        .push<bool>(MaterialPageRoute(builder: (_) => page));
    if (succeeded ?? false) {
      messenger.showSnackBar(SnackBar(content: Text(done)));
    }
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return Scaffold(
      appBar: AppBar(
        leading: BackButton(onPressed: onBack),
        title: Text(l10n.tabProfile),
      ),
      body: ListenableBuilder(
        listenable: account,
        builder: (context, _) => account.signedIn
            ? _buildAccount(context, l10n)
            : ListView(
                children: [
                  MessageView(
                    icon: JkIcons.user,
                    text: l10n.profileGuest,
                    actionLabel: l10n.registerTitle,
                    onAction: () => askToSignIn(context, account),
                  ),
                  const Divider(),
                  _buildLanguage(context, l10n),
                  ?_buildServer(l10n),
                ],
              ),
      ),
    );
  }

  Widget _buildLanguage(BuildContext context, AppLocalizations l10n) => _Item(
    icon: JkIcons.language,
    title: l10n.languageLabel,
    subtitle: l10n.languageName,
    // Un seul autre choix : le toucher suffit.
    trailing: Text(
      l10n.changeLanguage,
      style: Theme.of(context).textTheme.labelLarge
          ?.copyWith(color: JobKibarColors.primary),
    ),
    onTap: onToggleLanguage,
  );

  Widget? _buildServer(AppLocalizations l10n) => switch (onServer) {
    final onServer? => _Item(
      icon: JkIcons.settings,
      filled: true,
      title: l10n.trialServer,
      subtitle: serverAddress,
      onTap: onServer,
    ),
    null => null,
  };

  Widget _buildAccount(BuildContext context, AppLocalizations l10n) => ListView(
    children: [
      _Identity(account: account),
      const SizedBox(height: 8),
      if (!account.emailVerified)
        _Item(
          icon: JkIcons.mail,
          title: l10n.emailVerify,
          onTap: () => _open(
            context,
            EmailVerificationPage(account: account),
            l10n.emailVerified,
          ),
        ),
      _Item(
        icon: JkIcons.pencil,
        title: l10n.nameEdit,
        onTap: () =>
            _open(context, DetailsPage(account: account), l10n.nameSaved),
      ),
      _Item(
        icon: JkIcons.clipboardCheck,
        title: l10n.candidacies,
        onTap: onCandidacies,
      ),
      _Item(icon: JkIcons.bell, title: l10n.searches, onTap: onSearches),
      _Item(
        icon: JkIcons.crown,
        color: JobKibarColors.gold,
        filled: true,
        title: l10n.premium,
        onTap: onPremium,
      ),
      _buildLanguage(context, l10n),
      _Item(
        icon: JkIcons.lock,
        title: l10n.passwordChange,
        onTap: () => _open(
          context,
          ChangePasswordPage(account: account),
          l10n.passwordChanged,
        ),
      ),
      _Item(icon: JkIcons.logout, title: l10n.signOut, onTap: account.signOut),
      _Item(
        icon: JkIcons.trash,
        title: l10n.accountDelete,
        color: JobKibarColors.red,
        textColor: JobKibarColors.red,
        onTap: () => _open(
          context,
          DeleteAccountPage(account: account),
          l10n.accountDeleted,
        ),
      ),
      ?_buildServer(l10n),
    ],
  );
}

class _Identity extends StatelessWidget {
  const _Identity({required this.account});

  final AccountController account;

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final theme = Theme.of(context);
    final email = account.email ?? '';
    final verified = account.emailVerified;
    return Container(
      margin: const EdgeInsets.fromLTRB(16, 8, 16, 8),
      padding: const EdgeInsets.all(18),
      decoration: const BoxDecoration(
        color: JobKibarColors.primary,
        borderRadius: BorderRadius.all(Radius.circular(18)),
      ),
      child: Row(
        children: [
          Container(
            padding: const EdgeInsets.all(12),
            decoration: const BoxDecoration(
              color: JobKibarColors.white,
              shape: BoxShape.circle,
            ),
            child: const JkIcon(
              JkIcons.user,
              size: 30,
              filled: true,
              color: JobKibarColors.primary,
            ),
          ),
          const SizedBox(width: 16),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                if (account.name case final name?)
                  Text(
                    name,
                    style: theme.textTheme.titleLarge?.copyWith(
                      color: JobKibarColors.white,
                    ),
                  ),
                Text(
                  email,
                  style: theme.textTheme.bodyMedium?.copyWith(
                    color: JobKibarColors.white,
                  ),
                ),
                const SizedBox(height: 2),
                Text(
                  verified ? l10n.emailVerified : l10n.emailNotVerified,
                  style: theme.textTheme.bodySmall?.copyWith(
                    color: verified
                        ? JobKibarColors.white
                        : JobKibarColors.gold,
                  ),
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }
}

class _Item extends StatelessWidget {
  const _Item({
    required this.icon,
    required this.title,
    required this.onTap,
    this.subtitle,
    this.trailing = const JkIcon(JkIcons.chevronRight, size: 20),
    this.color = JobKibarColors.primary,
    this.textColor = JobKibarColors.ink,
    this.filled = false,
  });

  final JkIconData icon;
  final String title;
  final String? subtitle;
  final Widget trailing;
  final Color color;
  final Color textColor;
  final bool filled;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) => ListTile(
    contentPadding: const EdgeInsets.symmetric(horizontal: 22, vertical: 2),
    leading: JkIcon(icon, size: 26, color: color, filled: filled),
    title: Text(
      title,
      style: Theme.of(context).textTheme.labelLarge
          ?.copyWith(fontSize: 15, color: textColor),
    ),
    subtitle: switch (subtitle) {
      final text? => Text(text),
      null => null,
    },
    trailing: trailing,
    onTap: onTap,
  );
}

/// Nom et téléphone de la personne. Se ferme avec `true` une fois enregistrés.
class DetailsPage extends StatefulWidget {
  const DetailsPage({super.key, required this.account});

  final AccountController account;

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
  const DeleteAccountPage({super.key, required this.account});

  final AccountController account;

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
            await widget.account.deleteAccount(_password.text);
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
