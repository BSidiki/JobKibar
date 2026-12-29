import 'package:flutter_test/flutter_test.dart';
import 'package:jobkibar/app.dart';
import 'package:material_ui/material_ui.dart';
import 'package:pdfrx/pdfrx.dart';

import 'fake_api.dart';
import 'screen.dart';

void main() {
  late FakeApi api;
  late List<Uri> opened;
  late List<String> shared;
  late MemorySessionStore store;
  String? savedLanguage;

  setUp(() {
    api = FakeApi();
    opened = [];
    shared = [];
    store = MemorySessionStore();
    savedLanguage = null;
  });

  Future<void> pumpApp(
    WidgetTester tester, {
    bool configured = true,
    String? language,
    bool linkOpens = true,
    bool welcome = false,
    VoidCallback? onWelcomed,
    Duration splash = Duration.zero,
  }) async {
    usePhone(tester);
    await tester.pumpWidget(
      JobKibarApp(
        api: configured ? api.client : null,
        sessionStore: store,
        deviceFiles: MemoryDeviceFiles(),
        initialLanguage: language,
        share: (text) async => shared.add(text),
        showWelcome: welcome,
        onWelcomed: onWelcomed,
        splashDuration: splash,
        onLanguageChanged: (code) => savedLanguage = code,
        openLink: (uri) async {
          opened.add(uri);
          return linkOpens;
        },
      ),
    );
    await tester.pumpAndSettle();
  }

  Future<void> tap(WidgetTester tester, Finder target) async {
    await tester.ensureVisible(target);
    await tester.pumpAndSettle();
    await tester.tap(target);
    await tester.pumpAndSettle();
  }

  Future<void> openList(WidgetTester tester) =>
      tap(tester, find.text('Offres'));

  testWidgets('la page de démarrage laisse place à l’accueil', (tester) async {
    await pumpApp(tester, splash: const Duration(seconds: 2));
    expect(find.textContaining('portée de main'), findsOneWidget);
    await tester.pump(const Duration(seconds: 2));
    await tester.pumpAndSettle();
    expect(find.textContaining('portée de main'), findsNothing);
    expect(find.text('Offres récentes'), findsOneWidget);
  });

  testWidgets('la bienvenue ne se montre qu’une fois', (tester) async {
    var welcomed = 0;
    await pumpApp(tester, welcome: true, onWelcomed: () => welcomed++);
    expect(find.text('Offres récentes'), findsNothing);
    expect(find.text('Trouvez des opportunités'), findsOneWidget);
    await tap(tester, find.text('Suivant'));
    expect(find.text('Restez informé'), findsOneWidget);
    await tester.binding.handlePopRoute();
    await tester.pumpAndSettle();
    expect(find.text('Trouvez des opportunités'), findsOneWidget);
    await tap(tester, find.text('Suivant'));
    await tap(tester, find.text('Suivant'));
    await tap(tester, find.text('Commencer'));
    expect(find.text('Connexion'), findsOneWidget);
    await tester.binding.handlePopRoute();
    await tester.pumpAndSettle();
    expect(welcomed, 0);
    await tap(tester, find.text('Commencer'));
    await tap(tester, find.text('Continuer sans compte'));
    expect(welcomed, 1);
    expect(find.text('Offres récentes'), findsOneWidget);
  });

  testWidgets('« Passer » mène à la connexion, puis à l’inscription', (
    tester,
  ) async {
    await pumpApp(tester, welcome: true);
    await tap(tester, find.text('Passer'));
    expect(find.text('Connexion'), findsOneWidget);
    expect(find.text('Nom et Prénoms'), findsNothing);
    await tap(tester, find.text('Créer un compte'));
    expect(find.text('Nom et Prénoms'), findsOneWidget);
  });

  testWidgets('l’accueil montre les offres récentes ; la liste, le détail', (
    tester,
  ) async {
    await pumpApp(tester);
    expect(find.text('Bienvenue 👋'), findsOneWidget);
    expect(find.text('Avis numéro 0'), findsOneWidget);
    await openList(tester);
    expect(find.text('Offres d’emploi (3)'), findsOneWidget);
    expect(find.text('Non communiquée'), findsOneWidget);
  });

  testWidgets('chaque tuile ouvre la liste de son type', (tester) async {
    await pumpApp(tester);
    for (final (tile, types) in [
      ('Emplois', ['CDI', 'CDD']),
      ('Concours', ['CONCOURS']),
      ('Stages', ['STAGE']),
      ('Bourses', ['BOURSE']),
      ('Formations', ['FORMATION']),
      ('Autres', ['CONSULTANCE']),
    ]) {
      await tap(tester, find.text(tile));
      expect(api.lastSearch['type'], types);
      await tap(tester, find.text('Accueil'));
    }
    await tap(tester, find.text('Tout voir'));
    expect(api.lastSearch.containsKey('type'), isFalse);
  });

  testWidgets('le retour d’Android ramène à l’accueil', (tester) async {
    await pumpApp(tester);
    await openList(tester);
    await tester.binding.handlePopRoute();
    await tester.pumpAndSettle();
    expect(find.text('Offres récentes'), findsOneWidget);
  });

  testWidgets('le changement de langue traduit l’interface et est mémorisé', (
    tester,
  ) async {
    await pumpApp(tester);
    await tap(tester, find.text('Profil'));
    await tap(tester, find.text('Paramètres'));
    await tap(tester, find.text('Langue'));
    expect(savedLanguage, 'en');
    await tap(tester, find.byType(BackButton));
    await tap(tester, find.text('Home'));
    expect(find.text('Latest offers'), findsOneWidget);
  });

  testWidgets('la langue mémorisée est reprise', (tester) async {
    await pumpApp(tester, language: 'en');
    expect(find.text('Latest offers'), findsOneWidget);
  });

  Future<void> search(WidgetTester tester, String keywords) async {
    await tester.enterText(find.byType(TextField), keywords);
    await tap(tester, find.byTooltip('Rechercher'));
  }

  testWidgets('la recherche ouvre la liste ; ses mots-clés se retirent', (
    tester,
  ) async {
    await pumpApp(tester);
    await search(tester, ' infirmier ');
    expect(api.lastSearch['q'], ['infirmier']);
    expect(find.text('infirmier'), findsOneWidget);
    await tap(tester, find.byTooltip('Filtres'));
    await tap(tester, find.text('Autres critères'));
    await tap(tester, find.text('Plus récentes'));
    await tap(tester, find.text('Plus pertinentes'));
    await tap(tester, find.textContaining('Appliquer'));
    expect(api.lastSearch['sort'], ['relevance']);
    await tap(tester, find.byTooltip('Effacer la recherche'));
    expect(api.lastSearch.containsKey('q'), isFalse);
    expect(api.lastSearch['sort'], ['publishedAt,desc']);
  });

  testWidgets('les filtres ne s’appliquent qu’à la validation', (tester) async {
    await pumpApp(tester);
    await openList(tester);
    final before = api.noticeSearches.length;
    await tap(tester, find.byTooltip('Filtres'));
    await tap(tester, find.text('Burkina Faso (BF)'));
    await tap(tester, find.text('Stage'));
    await tap(tester, find.text('Autres critères'));
    await tap(tester, find.text('Tous les secteurs'));
    await tap(tester, find.text('ONG et associations'));
    await tap(tester, find.text('Valider'));
    await tap(tester, find.text('Tous les niveaux'));
    await tap(tester, find.text('Licence (Bac +3)'));
    await tap(tester, find.text('Tous les domaines'));
    await tap(tester, find.text('Santé et action sociale'));
    await tap(tester, find.text('Valider'));
    await tap(tester, find.text('Toutes les dates').first);
    await tap(tester, find.text('7 derniers jours'));
    await tap(tester, find.text('Tous les organismes'));
    await tap(tester, find.text('Clinique Exemple (CE)'));
    expect(api.noticeSearches.length, before);
    await tap(tester, find.textContaining('Appliquer'));
    expect(api.lastSearch['country'], ['BF']);
    expect(api.lastSearch['sector'], ['ONG']);
    expect(api.lastSearch['type'], ['STAGE']);
    expect(api.lastSearch['educationLevel'], ['LICENCE']);
    expect(api.lastSearch['category'], ['SANTE_SOCIAL']);
    expect(api.lastSearch['organizationId'], ['org-1']);
    expect(api.lastSearch, contains('publishedFrom'));
    expect(find.text('7'), findsOneWidget);

    await tap(tester, find.byTooltip('Filtres'));
    expect(find.text('7 derniers jours'), findsOneWidget);
    await tap(tester, find.text('Réinitialiser'));
    await tap(tester, find.textContaining('Appliquer'));
    expect(api.lastSearch.keys, unorderedEquals(['sort', 'page', 'size']));
  });

  testWidgets('choisir les trois pays revient à n’en filtrer aucun', (
    tester,
  ) async {
    await pumpApp(tester);
    await openList(tester);
    await tap(tester, find.byTooltip('Filtres'));
    for (final code in ['BF', 'ML', 'NE']) {
      await tap(tester, find.textContaining('($code)'));
    }
    await tap(tester, find.textContaining('Appliquer'));
    expect(api.lastSearch.containsKey('country'), isFalse);
  });

  testWidgets('le bouton des filtres annonce le nombre d’offres', (
    tester,
  ) async {
    await pumpApp(tester);
    await openList(tester);
    await tap(tester, find.byTooltip('Filtres'));
    expect(find.text('Appliquer (3)'), findsOneWidget);
    api.noticeCount = 1;
    await tester.tap(find.text('Formation'));
    await tester.pump();
    expect(find.text('Appliquer'), findsOneWidget);
    await tester.pump(const Duration(milliseconds: 400));
    await tester.pumpAndSettle();
    expect(find.text('Appliquer (1)'), findsOneWidget);
    expect(api.requests.last.queryParametersAll['type'], ['FORMATION']);

    // Hors ligne, le bouton sert encore, sans nombre.
    api.forcedStatus = 0;
    await tap(tester, find.text('Bourse'));
    await tester.pump(const Duration(milliseconds: 400));
    await tester.pumpAndSettle();
    expect(find.text('Appliquer'), findsOneWidget);
  });

  testWidgets('« PDF » ouvre l’avis d’origine, et reste gris sans fichier', (
    tester,
  ) async {
    await pumpApp(tester);
    await tap(tester, find.text('Avis numéro 0'));
    await tester.tap(find.text('PDF'));
    await tester.pumpAndSettle();
    expect(find.text('Détail de l’offre'), findsOneWidget);
    await tap(tester, find.byType(BackButton));
    await tap(tester, find.text('Avis numéro 1'));
    await tester.tap(find.text('PDF'));
    await tester.pump();
    await tester.runAsync(() => pumpEventQueue());
    await tester.pump(const Duration(milliseconds: 500));
    expect(find.text('Avis d’origine (PDF)'), findsOneWidget);
  });

  testWidgets('la suite se charge en défilant', (tester) async {
    api.noticeCount = 45;
    await pumpApp(tester);
    await openList(tester);
    api.requests.clear();
    await tester.binding.handlePopRoute();
    await tester.pumpAndSettle();
    await tap(tester, find.text('Tout voir'));
    await tester.scrollUntilVisible(
      find.text('Avis numéro 44'),
      400,
      scrollable: find.byType(Scrollable).first,
    );
    expect(api.noticeSearches.map((uri) => uri.queryParameters['page']), [
      '0',
      '1',
      '2',
    ]);
  });

  testWidgets('aucun résultat : réinitialiser efface aussi les mots-clés', (
    tester,
  ) async {
    await pumpApp(tester);
    api.noticeCount = 0;
    await search(tester, 'introuvable');
    api.noticeCount = 3;
    await tap(tester, find.text('Tout réinitialiser'));
    expect(find.text('introuvable'), findsNothing);
    expect(find.text('Offres d’emploi (3)'), findsOneWidget);
    expect(api.lastSearch.containsKey('q'), isFalse);
  });

  testWidgets('hors ligne : message clair, puis nouvel essai', (tester) async {
    api.forcedStatus = 0;
    await pumpApp(tester);
    expect(find.textContaining('Impossible de joindre'), findsOneWidget);
    api.forcedStatus = null;
    await tester.tap(find.text('Réessayer'));
    await tester.pumpAndSettle();
    expect(find.text('Avis numéro 0'), findsOneWidget);
  });

  testWidgets('le détail n’affiche que ce que la source communique', (
    tester,
  ) async {
    await pumpApp(tester);
    await tester.tap(find.text('Avis numéro 0'));
    await tester.pumpAndSettle();
    expect(find.text('Site officiel'), findsOneWidget);
    expect(find.text('Offre vérifiée'), findsOneWidget);
    expect(find.text('Date limite non communiquée'), findsOneWidget);
    expect(find.text('Pièces (0)'), findsOneWidget);
    expect(find.text('Lieu'), findsNothing);
    expect(find.text('Lieu : Burkina Faso'), findsOneWidget);
    expect(find.textContaining('Niveau'), findsNothing);
    expect(find.text('Nombre de postes'), findsNothing);
    expect(find.text('Postuler / Candidater'), findsNothing);
    await tester.tap(find.text('Voir l’avis d’origine'));
    await tester.pumpAndSettle();
    expect(opened, [Uri.parse('https://exemple.test/avis/0')]);
    expect(find.text('Texte original <b>brut</b>'), findsOneWidget);
  });

  testWidgets('postuler, partager, télécharger et contacter', (tester) async {
    await pumpApp(tester);
    await tap(tester, find.text('Avis numéro 2'));
    await tap(tester, find.text('Postuler / Candidater'));
    expect('${opened.last}', 'https://exemple.test/postuler');
    await tap(tester, find.text('Partager'));
    expect(shared.single, contains('Avis numéro 2'));
    expect(shared.single, contains('https://exemple.test/avis/2'));
    await tap(tester, find.text('Télécharger l’avis (1 Ko)'));
    expect('${opened.last}', endsWith('/notices/2/documents/doc-1'));
    await tap(tester, find.text('Contact'));
    expect(find.text('Ouagadougou, Burkina Faso'), findsOneWidget);
    await tap(tester, find.text('Voir l’avis d’origine'));
    expect('${opened.last}', 'https://exemple.test/avis/2');
  });

  Future<void> scrollTo(WidgetTester tester, String text) =>
      tester.scrollUntilVisible(
        find.text(text),
        200,
        scrollable: find.byType(Scrollable).first,
      );

  testWidgets(
    'en anglais, la traduction s’affiche ; l’original reste lisible',
    (tester) async {
      api.translated = true;
      await pumpApp(tester, language: 'en');
      expect(find.text('Avis numéro 0'), findsNothing);
      expect(find.text('Title translated from French'), findsOneWidget);
      await tester.tap(find.text('Notice number 0'));
      await tester.pumpAndSettle();
      expect(find.text('Notice number 0'), findsOneWidget);
      expect(find.textContaining('checked by JobKibar'), findsOneWidget);
      await tester.tap(find.text('Show the original text'));
      await tester.pumpAndSettle();
      expect(find.text('Avis numéro 0'), findsOneWidget);
      expect(find.text('Notice number 0'), findsNothing);
      expect(find.text('Original text, in French.'), findsOneWidget);
      await scrollTo(tester, 'Texte original <b>brut</b>');
      expect(find.text('Translated <b>text</b>'), findsNothing);
    },
  );

  testWidgets('en français, l’original d’abord ; la traduction sur demande', (
    tester,
  ) async {
    api.translated = true;
    await pumpApp(tester);
    expect(find.text('Notice number 0'), findsNothing);
    await tester.tap(find.text('Avis numéro 0'));
    await tester.pumpAndSettle();
    expect(find.text('Avis numéro 0'), findsOneWidget);
    await tester.tap(find.text('Lire la traduction en anglais'));
    await tester.pumpAndSettle();
    expect(find.text('Notice number 0'), findsOneWidget);
    expect(find.textContaining('fait foi'), findsOneWidget);
    await scrollTo(tester, 'Translated <b>text</b>');
  });

  testWidgets('sans traduction, l’application le dit et montre l’original', (
    tester,
  ) async {
    await pumpApp(tester, language: 'en');
    expect(find.textContaining('translated'), findsNothing);
    await tester.tap(find.text('Avis numéro 0'));
    await tester.pumpAndSettle();
    expect(find.text('Show the original text'), findsNothing);
    await scrollTo(
      tester,
      'Original text, in French. No translation is available.',
    );
  });

  testWidgets('un lien que le téléphone ne peut pas ouvrir est signalé', (
    tester,
  ) async {
    await pumpApp(tester, linkOpens: false);
    await tester.tap(find.text('Avis numéro 0'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Voir l’avis d’origine'));
    await tester.pumpAndSettle();
    expect(find.textContaining('Impossible d’ouvrir ce lien'), findsOneWidget);
  });

  Future<void> openDocument(WidgetTester tester) async {
    await pumpApp(tester);
    await tester.tap(find.text('Avis numéro 1'));
    await tester.pumpAndSettle();
    await tap(tester, find.text('Pièces (1)'));
    await tester.tap(find.text('Avis d’origine (PDF)'));
    await tester.pump();
    // La fin d'un flux HTTP passe par la vraie boucle d'événements, pas par l'horloge du test.
    await tester.runAsync(() => pumpEventQueue());
    await tester.pump(const Duration(milliseconds: 500));
  }

  testWidgets('un PDF s’ouvre dans l’application et peut être téléchargé', (
    tester,
  ) async {
    await openDocument(tester);
    // Le rendu lui-même relève de pdfrx.
    final viewer = tester.widget<PdfViewer>(find.byType(PdfViewer));
    expect((viewer.documentRef as PdfDocumentRefData).data, api.document);
    await tester.tap(find.byTooltip('Partager').first);
    expect(shared.single, endsWith('/notices/1/documents/doc-1'));
    await tester.tap(find.text('Télécharger'));
    expect(opened, [
      Uri.parse(
        'https://api.exemple.test/api/v1/public/notices/1/documents/doc-1',
      ),
    ]);
  });

  testWidgets('un PDF coupé par le réseau n’est pas affiché', (tester) async {
    api.documentSize = 9000;
    await openDocument(tester);
    await tester.pumpAndSettle();
    expect(find.byType(PdfViewer), findsNothing);
    expect(find.text('Réessayer'), findsOneWidget);
  });

  testWidgets('un avis retiré entre-temps est expliqué', (tester) async {
    await pumpApp(tester);
    api.forcedStatus = 404;
    await tester.tap(find.text('Avis numéro 0'));
    await tester.pumpAndSettle();
    expect(find.textContaining('n’est plus disponible'), findsOneWidget);
    expect(find.text('Réessayer'), findsNothing);
  });

  Future<void> openReport(WidgetTester tester) async {
    await tester.tap(find.text('Avis numéro 0'));
    await tester.pumpAndSettle();
    await tester.scrollUntilVisible(
      find.text('Signaler une information incorrecte'),
      100,
      scrollable: find.byType(Scrollable).first,
    );
    await tester.tap(find.text('Signaler une information incorrecte'));
    await tester.pumpAndSettle();
  }

  Future<void> tapVisible(WidgetTester tester, String text) async {
    await tester.ensureVisible(find.text(text));
    await tester.pumpAndSettle();
    await tester.tap(find.text(text));
    await tester.pumpAndSettle();
  }

  testWidgets('un signalement est envoyé sans précision, puis confirmé', (
    tester,
  ) async {
    await pumpApp(tester);
    await openReport(tester);
    await tapVisible(tester, 'Envoyer le signalement');
    expect(find.text('Choisissez le problème.'), findsOneWidget);
    await tapVisible(tester, 'La date limite est fausse');
    await tapVisible(tester, 'Envoyer le signalement');
    expect(api.requests.last.path, '/api/v1/public/notices/0/reports');
    expect(api.reports, [
      {'reason': 'DATE_LIMITE', 'message': null},
    ]);
    expect(find.textContaining('Votre signalement a été'), findsOneWidget);
    expect(find.text('Signaler une erreur'), findsNothing);
  });

  testWidgets('« Autre problème » exige une explication', (tester) async {
    await pumpApp(tester);
    await openReport(tester);
    await tapVisible(tester, 'Autre problème');
    await tapVisible(tester, 'Envoyer le signalement');
    expect(find.textContaining('Expliquez le problème'), findsOneWidget);
    expect(api.reports, isEmpty);
    await tester.enterText(find.byType(TextField), ' Mauvais organisme ');
    await tapVisible(tester, 'Envoyer le signalement');
    expect(api.reports, [
      {'reason': 'AUTRE', 'message': 'Mauvais organisme'},
    ]);
  });

  testWidgets('un signalement refusé garde la saisie et dit pourquoi', (
    tester,
  ) async {
    await pumpApp(tester);
    await openReport(tester);
    await tapVisible(tester, 'Un lien ne fonctionne pas');
    await tester.enterText(find.byType(TextField), 'Page introuvable');
    api.forcedStatus = 0;
    await tapVisible(tester, 'Envoyer le signalement');
    expect(find.textContaining('Impossible de joindre'), findsOneWidget);
    api.forcedStatus = 409;
    await tapVisible(tester, 'Envoyer le signalement');
    expect(find.textContaining('déjà été signalé'), findsOneWidget);
    expect(find.text('Page introuvable'), findsOneWidget);
  });

  testWidgets('petit écran et grands caractères : rien ne déborde', (
    tester,
  ) async {
    tester.view.physicalSize = const Size(320, 568);
    tester.view.devicePixelRatio = 1;
    tester.platformDispatcher.textScaleFactorTestValue = 2;
    addTearDown(tester.view.reset);
    addTearDown(tester.platformDispatcher.clearTextScaleFactorTestValue);
    await pumpApp(tester);
    await openList(tester);
    await tap(tester, find.byTooltip('Filtres'));
    await tap(tester, find.text('Autres critères'));
    await tap(tester, find.text('Tous les secteurs'));
    await tap(tester, find.text('Valider'));
    await tap(tester, find.textContaining('Appliquer'));
    await tester.scrollUntilVisible(
      find.text('Avis numéro 1'),
      200,
      scrollable: find.byType(Scrollable).first,
    );
    await tester.tap(find.text('Avis numéro 1'));
    await tester.pumpAndSettle();
    expect(find.text('Clinique Exemple'), findsOneWidget);
    await tester.scrollUntilVisible(
      find.text('Signaler une information incorrecte'),
      100,
      scrollable: find.byType(Scrollable).first,
    );
    await tapVisible(tester, 'Signaler une information incorrecte');
    await tapVisible(tester, 'Envoyer le signalement');
    expect(find.text('Choisissez le problème.'), findsOneWidget);
  });

  testWidgets('petit écran et grands caractères : la traduction tient aussi', (
    tester,
  ) async {
    tester.view.physicalSize = const Size(320, 568);
    tester.view.devicePixelRatio = 1;
    tester.platformDispatcher.textScaleFactorTestValue = 2;
    addTearDown(tester.view.reset);
    addTearDown(tester.platformDispatcher.clearTextScaleFactorTestValue);
    api.translated = true;
    await pumpApp(tester, language: 'en');
    await tap(tester, find.text('Jobs').last);
    await scrollTo(tester, 'Title translated from French');
    await tapVisible(tester, 'Notice number 0');
    await scrollTo(tester, 'Show the original text');
    await tapVisible(tester, 'Show the original text');
    // La note, plus courte, est remontée au-dessus de l'écran.
    await tester.drag(find.byType(Scrollable).first, const Offset(0, 300));
    await tester.pumpAndSettle();
    await tapVisible(tester, 'Read the English translation');
    await scrollTo(tester, 'Translated <b>text</b>');
  });

  testWidgets('une version construite sans adresse le dit', (tester) async {
    await pumpApp(tester, configured: false);
    expect(find.textContaining('JOBKIBAR_API_URL'), findsOneWidget);
  });
}
