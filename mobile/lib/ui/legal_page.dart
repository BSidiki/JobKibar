import 'package:flutter/services.dart';
import 'package:material_ui/material_ui.dart';

import '../l10n/app_localizations.dart';
import 'theme.dart';

/// Version des deux textes, conservée par le serveur avec la date d'acceptation. À changer avec leur contenu.
const legalVersion = 'provisoire-2026-12-29-2';

enum LegalDocument {
  terms,
  privacy;

  String titleOf(AppLocalizations l10n) => switch (this) {
    terms => l10n.termsTitle,
    privacy => l10n.privacyTitle,
  };
}

/// Conditions d'utilisation ou politique de confidentialité, lisibles sans réseau (assets/legal/).
class LegalPage extends StatefulWidget {
  const LegalPage({super.key, required this.document});

  final LegalDocument document;

  static Future<void> open(BuildContext context, LegalDocument document) =>
      Navigator.of(context).push<void>(
        MaterialPageRoute(builder: (_) => LegalPage(document: document)),
      );

  @override
  State<LegalPage> createState() => _LegalPageState();
}

class _LegalPageState extends State<LegalPage> {
  Future<String>? _text;

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    final language = Localizations.localeOf(context).languageCode;
    _text = rootBundle.loadString(
      'assets/legal/${widget.document.name}_$language.txt',
    );
  }

  @override
  Widget build(BuildContext context) {
    final l10n = AppLocalizations.of(context);
    final theme = Theme.of(context);
    return Scaffold(
      appBar: AppBar(title: Text(widget.document.titleOf(l10n))),
      body: SafeArea(
        child: FutureBuilder(
          future: _text,
          builder: (context, snapshot) => ListView(
            padding: const EdgeInsets.fromLTRB(20, 8, 20, 28),
            children: [
              Container(
                padding: const EdgeInsets.all(14),
                decoration: BoxDecoration(
                  color: JobKibarColors.adLight,
                  borderRadius: BorderRadius.circular(12),
                ),
                child: Text(l10n.legalDraft, style: theme.textTheme.bodyMedium),
              ),
              // Chaque paragraphe est séparé par une ligne vide ; un titre commence par « # ».
              for (final block in (snapshot.data ?? '').split('\n\n'))
                if (block.trim() case final text when text.isNotEmpty)
                  text.startsWith('# ')
                      ? Padding(
                          padding: const EdgeInsets.only(top: 24),
                          child: Semantics(
                            header: true,
                            child: Text(
                              text.substring(2),
                              style: theme.textTheme.titleMedium,
                            ),
                          ),
                        )
                      : Padding(
                          padding: const EdgeInsets.only(top: 10),
                          child: Text(text, style: theme.textTheme.bodyMedium),
                        ),
            ],
          ),
        ),
      ),
    );
  }
}
