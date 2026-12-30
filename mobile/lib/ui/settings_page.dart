import 'package:material_ui/material_ui.dart';

import '../data/account_controller.dart';
import '../data/network_ads.dart';
import '../data/notice_list_controller.dart';
import '../l10n/app_localizations.dart';
import 'brand/icons.dart';
import 'brand/logo.dart';
import 'choice_sheet.dart';
import 'legal_page.dart';
import 'theme.dart';

/// Version affichée, la même que dans pubspec.yaml : un test le vérifie.
const appVersion = '0.1.0';

/// Langue, pays, textes légaux, version et déconnexion.
class SettingsPage extends StatelessWidget {
  const SettingsPage({
    super.key,
    required this.account,
    required this.ads,
    required this.references,
    required this.countries,
    required this.onCountries,
    required this.onToggleLanguage,
    required this.onPreferences,
    required this.serverAddress,
    this.onServer,
  });

  final AccountController account;
  final NetworkAds ads;

  /// Noms des pays.
  final NoticeListController references;

  /// Codes des pays proposés d'abord ; aucun code : tous les pays.
  final ValueNotifier<Set<String>> countries;
  final ValueChanged<Set<String>> onCountries;
  final VoidCallback onToggleLanguage;
  final VoidCallback onPreferences;
  final String serverAddress;

  /// Change l'adresse de l'API ; `null` en version de production.
  final VoidCallback? onServer;

  Future<void> _chooseCountries(BuildContext context) async {
    final l10n = AppLocalizations.of(context);
    final picked = await chooseMany(
      context,
      title: l10n.settingCountries,
      any: l10n.settingCountriesAll,
      choices: [
        for (final country in references.countries)
          (country.code, country.name(l10n.localeName)),
      ],
      selected: countries.value,
    );
    if (picked == null) return;
    // Les choisir tous ou aucun revient au même.
    onCountries(picked.length == references.countries.length ? {} : picked);
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    return Scaffold(
      appBar: AppBar(
        title: Text(l10n.settings),
        bottom: const PreferredSize(
          preferredSize: Size.fromHeight(1),
          child: Divider(),
        ),
      ),
      body: ListenableBuilder(
        listenable: Listenable.merge([account, ads, references, countries]),
        builder: (context, _) => ListView(
          padding: const EdgeInsets.symmetric(horizontal: 14),
          children: [
            SettingLine(
              icon: JkIcons.language,
              title: l10n.languageLabel,
              value: l10n.languageName,
              // Un seul autre choix : le toucher suffit.
              hint: l10n.changeLanguage,
              onTap: onToggleLanguage,
            ),
            SettingLine(
              icon: JkIcons.world,
              title: l10n.settingCountries,
              value: countries.value.isEmpty
                  ? null
                  : (countries.value.toList()..sort()).join(', '),
              chevron: true,
              onTap: references.countries.isEmpty
                  ? null
                  : () => _chooseCountries(context),
            ),
            // Un seul thème existe : la ligne informe, sans rien ouvrir.
            SettingLine(
              icon: JkIcons.sun,
              title: l10n.settingTheme,
              value: l10n.settingThemeLight,
            ),
            if (account.signedIn)
              SettingLine(
                icon: JkIcons.bell,
                title: l10n.notifications,
                chevron: true,
                onTap: onPreferences,
              ),
            SettingLine(
              icon: JkIcons.lock,
              title: l10n.settingPrivacy,
              chevron: true,
              onTap: () => LegalPage.open(context, LegalDocument.privacy),
            ),
            if (ads.privacyOptions)
              SettingLine(
                icon: JkIcons.lock,
                title: l10n.settingAds,
                chevron: true,
                onTap: ads.changePrivacy,
              ),
            SettingLine(
              icon: JkIcons.fileText,
              title: l10n.termsTitle,
              chevron: true,
              onTap: () => LegalPage.open(context, LegalDocument.terms),
            ),
            SettingLine(
              icon: JkIcons.info,
              title: l10n.about,
              value: 'v$appVersion',
              chevron: true,
              onTap: () => Navigator.of(context).push<void>(
                MaterialPageRoute(builder: (_) => const _AboutPage()),
              ),
            ),
            if (onServer case final onServer?)
              SettingLine(
                icon: JkIcons.settings,
                filled: true,
                title: l10n.trialServer,
                subtitle: serverAddress,
                chevron: true,
                onTap: onServer,
              ),
            if (account.signedIn)
              Padding(
                padding: const EdgeInsets.fromLTRB(6, 28, 6, 24),
                child: FilledButton.icon(
                  onPressed: () {
                    account.signOut();
                    Navigator.of(context).pop();
                  },
                  style: FilledButton.styleFrom(
                    backgroundColor: const Color(0xFFFFE3E3),
                    foregroundColor: JobKibarColors.red,
                    shape: const RoundedRectangleBorder(
                      borderRadius: BorderRadius.all(Radius.circular(14)),
                    ),
                  ),
                  icon: const JkIcon(
                    JkIcons.logout,
                    size: 24,
                    color: JobKibarColors.red,
                  ),
                  label: Text(l10n.signOut),
                ),
              ),
          ],
        ),
      ),
    );
  }
}

/// Ligne du profil ou des paramètres : pictogramme, nom, puis valeur ou flèche.
class SettingLine extends StatelessWidget {
  const SettingLine({
    super.key,
    required this.icon,
    required this.title,
    this.value,
    this.subtitle,
    this.hint,
    this.trailing,
    this.chevron = false,
    this.filled = false,
    this.color = JobKibarColors.ink,
    this.onTap,
  });

  final JkIconData icon;
  final String title;
  final String? value;
  final String? subtitle;

  /// Ce que fait le toucher, pour un lecteur d'écran.
  final String? hint;
  final Widget? trailing;
  final bool chevron;
  final bool filled;
  final Color color;

  /// `null` : la ligne informe seulement.
  final VoidCallback? onTap;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return DecoratedBox(
      decoration: const BoxDecoration(
        border: Border(bottom: BorderSide(color: JobKibarColors.line)),
      ),
      child: Semantics(
        hint: hint,
        child: ListTile(
          minTileHeight: 64,
          contentPadding: const EdgeInsets.symmetric(horizontal: 8),
          leading: JkIcon(icon, size: 27, color: color, filled: filled),
          title: Text(
            title,
            style: theme.textTheme.bodyLarge?.copyWith(color: color),
          ),
          subtitle: switch (subtitle) {
            final text? => Text(text),
            null => null,
          },
          trailing: Row(
            mainAxisSize: MainAxisSize.min,
            spacing: 8,
            children: [
              if (value case final value?)
                Text(value, style: theme.textTheme.bodyMedium),
              ?trailing,
              if (chevron) const JkIcon(JkIcons.chevronRight, size: 22),
            ],
          ),
          onTap: onTap,
        ),
      ),
    );
  }
}

class _AboutPage extends StatelessWidget {
  const _AboutPage();

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final theme = Theme.of(context);
    return Scaffold(
      appBar: AppBar(title: Text(l10n.about)),
      body: ListView(
        padding: const EdgeInsets.fromLTRB(24, 24, 24, 24),
        children: [
          const Center(child: JobKibarLogo(width: 190)),
          const SizedBox(height: 18),
          Text(
            l10n.aboutVersion(appVersion),
            textAlign: TextAlign.center,
            style: theme.textTheme.bodyMedium,
          ),
          const SizedBox(height: 18),
          Text(
            l10n.aboutText,
            textAlign: TextAlign.center,
            style: theme.textTheme.bodyLarge,
          ),
          const SizedBox(height: 24),
          OutlinedButton(
            onPressed: () => showLicensePage(
              context: context,
              applicationName: 'JobKibar',
              applicationVersion: appVersion,
            ),
            child: Text(l10n.aboutLicences),
          ),
        ],
      ),
    );
  }
}
