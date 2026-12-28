import 'package:material_ui/material_ui.dart';

import 'data/api_client.dart';
import 'l10n/app_localizations.dart';
import 'ui/links.dart';
import 'ui/message_view.dart';
import 'ui/notice_list_page.dart';
import 'ui/theme.dart';

class JobKibarApp extends StatefulWidget {
  const JobKibarApp({
    super.key,
    required this.api,
    required this.openLink,
    this.initialLanguage,
    this.onLanguageChanged,
  });

  /// `null` : l'application a été construite sans adresse d'API valable.
  final ApiClient? api;
  final OpenLink openLink;
  final String? initialLanguage;
  final ValueChanged<String>? onLanguageChanged;

  @override
  State<JobKibarApp> createState() => _JobKibarAppState();
}

class _JobKibarAppState extends State<JobKibarApp> {
  // Le français est la langue initiale, quelle que soit celle du téléphone (docs/specifications/MVP.md).
  late String _language = widget.initialLanguage == 'en' ? 'en' : 'fr';

  void _toggleLanguage() {
    setState(() => _language = _language == 'fr' ? 'en' : 'fr');
    widget.onLanguageChanged?.call(_language);
  }

  @override
  Widget build(BuildContext context) {
    final api = widget.api;
    return MaterialApp(
      title: 'JobKibar',
      debugShowCheckedModeBanner: false,
      theme: jobKibarTheme(),
      locale: Locale(_language),
      supportedLocales: AppLocalizations.supportedLocales,
      localizationsDelegates: AppLocalizations.localizationsDelegates,
      home: api == null
          ? const _ConfigurationErrorPage()
          : NoticeListPage(
              api: api,
              openLink: widget.openLink,
              onToggleLanguage: _toggleLanguage,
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
        icon: Icons.settings_outlined,
        text: AppLocalizations.of(context).configurationError,
      ),
    ),
  );
}
