import 'package:material_ui/material_ui.dart';

import '../data/account_controller.dart';
import '../l10n/app_localizations.dart';
import 'account_form.dart';
import 'email_code_pages.dart';
import 'premium_page.dart';

/// Compte connecté : mot de passe, déconnexion et suppression.
class AccountPage extends StatelessWidget {
  const AccountPage({super.key, required this.account});

  final AccountController account;

  Future<void> _open(BuildContext context, Widget page, String done) async {
    final messenger = ScaffoldMessenger.of(context);
    final navigator = Navigator.of(context);
    final succeeded = await navigator.push<bool>(
      MaterialPageRoute(builder: (_) => page),
    );
    if (!(succeeded ?? false)) return;
    messenger.showSnackBar(SnackBar(content: Text(done)));
    if (!account.signedIn && context.mounted) navigator.pop();
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final colors = Theme.of(context).colorScheme;
    return Scaffold(
      appBar: AppBar(title: Text(l10n.account)),
      body: SafeArea(
        child: ListenableBuilder(
          listenable: account,
          builder: (context, _) => ListView(
            children: [
              ListTile(
                leading: const Icon(Icons.account_circle_outlined),
                title: Text(account.email ?? l10n.sessionExpired),
                subtitle: account.signedIn
                    ? Text(
                        account.emailVerified
                            ? l10n.emailVerified
                            : l10n.emailNotVerified,
                      )
                    : null,
              ),
              const Divider(height: 1),
              if (account.signedIn) ...[
                if (!account.emailVerified)
                  ListTile(
                    leading: const Icon(Icons.mark_email_read_outlined),
                    title: Text(l10n.emailVerify),
                    onTap: () => _open(
                      context,
                      EmailVerificationPage(account: account),
                      l10n.emailVerified,
                    ),
                  ),
                ListTile(
                  leading: const Icon(Icons.workspace_premium_outlined),
                  title: Text(l10n.premium),
                  onTap: () => Navigator.of(context).push(
                    MaterialPageRoute<void>(
                      builder: (_) => PremiumPage(account: account),
                    ),
                  ),
                ),
                ListTile(
                  leading: const Icon(Icons.password),
                  title: Text(l10n.passwordChange),
                  onTap: () => _open(
                    context,
                    ChangePasswordPage(account: account),
                    l10n.passwordChanged,
                  ),
                ),
                ListTile(
                  leading: const Icon(Icons.logout),
                  title: Text(l10n.signOut),
                  onTap: () {
                    account.signOut();
                    Navigator.of(context).pop();
                  },
                ),
                ListTile(
                  leading: const Icon(Icons.delete_outline),
                  iconColor: colors.error,
                  textColor: colors.error,
                  title: Text(l10n.accountDelete),
                  onTap: () => _open(
                    context,
                    DeleteAccountPage(account: account),
                    l10n.accountDeleted,
                  ),
                ),
              ],
            ],
          ),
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
