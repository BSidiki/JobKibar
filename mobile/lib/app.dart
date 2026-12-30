import 'dart:async';

import 'package:flutter/services.dart';
import 'package:material_ui/material_ui.dart';

import 'data/account_controller.dart';
import 'data/api_client.dart';
import 'data/network_ads.dart';
import 'data/personal_files.dart';
import 'data/session_store.dart';
import 'l10n/app_localizations.dart';
import 'ui/brand/icons.dart';
import 'ui/links.dart';
import 'ui/message_view.dart';
import 'ui/shell_page.dart';
import 'ui/splash_page.dart';
import 'ui/theme.dart';
import 'ui/welcome_page.dart';

class JobKibarApp extends StatefulWidget {
  const JobKibarApp({
    super.key,
    required this.api,
    required this.openLink,
    required this.share,
    required this.sessionStore,
    required this.deviceFiles,
    this.initialLanguage,
    this.onLanguageChanged,
    this.initialTheme,
    this.onThemeChanged,
    this.initialCountries = const {},
    this.onCountriesChanged,
    this.splashDuration = Duration.zero,
    this.showWelcome = false,
    this.onWelcomed,
    this.onServerChanged,
    this.adNetwork,
    this.purchaseLink = false,
  });

  /// `null` : l'application a été construite sans adresse d'API valable.
  final ApiClient? api;
  final OpenLink openLink;
  final ShareText share;
  final SessionStore sessionStore;
  final DeviceFiles deviceFiles;
  final String? initialLanguage;
  final ValueChanged<String>? onLanguageChanged;

  /// Nom d'un [ThemeMode] ; clair sans choix.
  final String? initialTheme;
  final ValueChanged<String>? onThemeChanged;

  /// Pays choisis dans les paramètres ; aucun : tous.
  final Set<String> initialCountries;
  final ValueChanged<Set<String>>? onCountriesChanged;

  /// Durée de la page de démarrage, pendant laquelle les offres se chargent déjà.
  final Duration splashDuration;

  /// Vrai à la première ouverture.
  final bool showWelcome;
  final VoidCallback? onWelcomed;

  /// Change l'adresse de l'API ; `null` en version de production.
  final ValueChanged<Uri>? onServerChanged;

  /// Régie publicitaire extérieure ; `null` : aucune.
  final AdNetwork? adNetwork;

  /// Propose d'ouvrir la page d'achat de Premium. Jamais dans une version destinée à Google Play.
  final bool purchaseLink;

  @override
  State<JobKibarApp> createState() => _JobKibarAppState();
}

class _JobKibarAppState extends State<JobKibarApp> {
  // Le français est la langue initiale, quelle que soit celle du téléphone (docs/specifications/MVP.md).
  late String _language = widget.initialLanguage == 'en' ? 'en' : 'fr';

  late bool _welcome = widget.showWelcome;
  late bool _splash = widget.splashDuration > Duration.zero;
  Timer? _splashEnd;
  AccountController? _account;
  // Clair, comme les maquettes, tant que la personne ne choisit pas autre chose.
  late final _theme = ValueNotifier(
    ThemeMode.values.asNameMap()[widget.initialTheme] ?? ThemeMode.light,
  );
  late final _files = PersonalFiles(widget.deviceFiles);
  late final _countries = ValueNotifier(widget.initialCountries);

  @override
  void initState() {
    super.initState();
    if (widget.api case final api?) {
      _account = AccountController(api, widget.sessionStore)
        ..addListener(_openFiles)
        ..start();
    }
    if (_splash) {
      _splashEnd = Timer(
        widget.splashDuration,
        () => setState(() => _splash = false),
      );
    }
  }

  @override
  void dispose() {
    _splashEnd?.cancel();
    _account?.dispose();
    _files.dispose();
    _countries.dispose();
    _theme.dispose();
    super.dispose();
  }

  /// La photo et le CV suivent le compte ouvert.
  void _openFiles() => _files.open(_account?.email);

  void _changeCountries(Set<String> countries) {
    _countries.value = countries;
    widget.onCountriesChanged?.call(countries);
  }

  void _toggleLanguage() {
    setState(() => _language = _language == 'fr' ? 'en' : 'fr');
    widget.onLanguageChanged?.call(_language);
  }

  void _changeTheme(ThemeMode theme) {
    setState(() => _theme.value = theme);
    widget.onThemeChanged?.call(theme.name);
  }

  void _finishWelcome() {
    setState(() => _welcome = false);
    widget.onWelcomed?.call();
  }

  @override
  Widget build(BuildContext context) {
    final api = widget.api;
    final account = _account;
    return MaterialApp(
      title: 'JobKibar',
      debugShowCheckedModeBanner: false,
      theme: jobKibarTheme(),
      darkTheme: jobKibarTheme(Brightness.dark),
      themeMode: _theme.value,
      locale: Locale(_language),
      supportedLocales: AppLocalizations.supportedLocales,
      localizationsDelegates: AppLocalizations.localizationsDelegates,
      builder: (context, child) => AnnotatedRegion(
        value:
            (Theme.of(context).brightness == Brightness.dark
                    ? SystemUiOverlayStyle.light
                    : SystemUiOverlayStyle.dark)
                .copyWith(
                  statusBarColor: Colors.transparent,
                  systemNavigationBarColor: context.jk.surface,
                ),
        child: child!,
      ),
      home: api == null || account == null
          ? const _ConfigurationErrorPage()
          : Stack(
              fit: StackFit.expand,
              children: [
                // Une publicité sous la page de démarrage n'a pas été vue.
                Visibility.maintain(
                  visible: !_splash,
                  child: _welcome
                      ? WelcomePage(account: account, onDone: _finishWelcome)
                      : ShellPage(
                          api: api,
                          account: account,
                          openLink: widget.openLink,
                          share: widget.share,
                          onToggleLanguage: _toggleLanguage,
                          files: _files,
                          countries: _countries,
                          onCountries: _changeCountries,
                          theme: _theme,
                          onTheme: _changeTheme,
                          onServerChanged: widget.onServerChanged,
                          adNetwork: widget.adNetwork,
                          purchaseLink: widget.purchaseLink,
                        ),
                ),
                AnimatedSwitcher(
                  duration: const Duration(milliseconds: 300),
                  child: _splash ? const SplashPage() : const SizedBox.shrink(),
                ),
              ],
            ),
    );
  }
}

class _ConfigurationErrorPage extends StatelessWidget {
  const _ConfigurationErrorPage();

  @override
  Widget build(BuildContext context) => Scaffold(
    body: SafeArea(
      child: MessageView(
        icon: JkIcons.alert,
        text: AppLocalizations.of(context).configurationError,
      ),
    ),
  );
}
