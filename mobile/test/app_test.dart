import 'package:flutter_test/flutter_test.dart';
import 'package:jobkibar/app.dart';
import 'package:material_ui/material_ui.dart';

import 'fake_api.dart';

void main() {
  late FakeApi api;
  late List<Uri> opened;
  String? savedLanguage;

  setUp(() {
    api = FakeApi();
    opened = [];
    savedLanguage = null;
  });

  Future<void> pumpApp(
    WidgetTester tester, {
    bool configured = true,
    String? language,
    bool linkOpens = true,
  }) async {
    await tester.pumpWidget(
      JobKibarApp(
        api: configured ? api.client : null,
        initialLanguage: language,
        onLanguageChanged: (code) => savedLanguage = code,
        openLink: (uri) async {
          opened.add(uri);
          return linkOpens;
        },
      ),
    );
    await tester.pumpAndSettle();
  }

  FilterChip chip(WidgetTester tester, String label) =>
      tester.widget<FilterChip>(find.widgetWithText(FilterChip, label));

  testWidgets('accueil en français, trois pays choisis, avis listés', (
    tester,
  ) async {
    await pumpApp(tester);
    for (final country in ['Burkina Faso', 'Mali', 'Niger']) {
      expect(chip(tester, country).selected, isTrue);
    }
    expect(find.text('3 avis'), findsOneWidget);
    expect(find.text('Avis numéro 0'), findsOneWidget);
    expect(find.text('Date limite non communiquée'), findsOneWidget);
  });

  testWidgets('le changement de langue traduit l’interface et est mémorisé', (
    tester,
  ) async {
    await pumpApp(tester);
    await tester.tap(find.text('English'));
    await tester.pumpAndSettle();
    expect(savedLanguage, 'en');
    expect(find.text('3 notices'), findsOneWidget);
    expect(find.text('Deadline not given'), findsOneWidget);
  });

  testWidgets('la langue mémorisée est reprise', (tester) async {
    await pumpApp(tester, language: 'en');
    expect(find.text('3 notices'), findsOneWidget);
  });

  testWidgets('la recherche attend la fin de la saisie', (tester) async {
    await pumpApp(tester);
    final before = api.noticeSearches.length;
    await tester.enterText(find.byType(TextField), 'infir');
    await tester.pump(const Duration(milliseconds: 200));
    await tester.enterText(find.byType(TextField), 'infirmier ');
    await tester.pump(const Duration(milliseconds: 600));
    await tester.pumpAndSettle();
    expect(api.noticeSearches.length, before + 1);
    expect(api.lastSearch['q'], ['infirmier']);
  });

  testWidgets('retirer un pays filtre la liste ; le dernier reste choisi', (
    tester,
  ) async {
    await pumpApp(tester);
    await tester.tap(find.widgetWithText(FilterChip, 'Mali'));
    await tester.pumpAndSettle();
    expect(api.lastSearch['country'], ['BF', 'NE']);
    await tester.tap(find.widgetWithText(FilterChip, 'Niger'));
    await tester.pumpAndSettle();
    await tester.tap(find.widgetWithText(FilterChip, 'Burkina Faso'));
    await tester.pumpAndSettle();
    expect(chip(tester, 'Burkina Faso').selected, isTrue);
    expect(find.text('Gardez au moins un pays.'), findsOneWidget);
  });

  testWidgets('les filtres ne s’appliquent qu’avec « Voir les avis »', (
    tester,
  ) async {
    await pumpApp(tester);
    final before = api.noticeSearches.length;
    await tester.tap(find.text('Filtres'));
    await tester.pumpAndSettle();
    await tester.tap(find.widgetWithText(FilterChip, 'Stage'));
    await tester.tap(find.text('Tous les organismes'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Clinique Exemple (CE)'));
    await tester.pumpAndSettle();
    await tester.scrollUntilVisible(
      find.text('Santé et action sociale'),
      300,
      scrollable: find.byType(Scrollable).first,
    );
    await tester.tap(find.text('Santé et action sociale'));
    expect(api.noticeSearches.length, before);
    await tester.tap(find.text('Voir les avis'));
    await tester.pumpAndSettle();
    expect(api.lastSearch['type'], ['STAGE']);
    expect(api.lastSearch['organizationId'], ['org-1']);
    expect(api.lastSearch['category'], ['SANTE_SOCIAL']);
    expect(find.text('Filtres (3)'), findsOneWidget);
  });

  testWidgets('la suite se charge en défilant', (tester) async {
    api.noticeCount = 45;
    await pumpApp(tester);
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
    await tester.enterText(find.byType(TextField), 'introuvable');
    await tester.pump(const Duration(milliseconds: 600));
    await tester.pumpAndSettle();
    api.noticeCount = 3;
    await tester.tap(find.text('Tout réinitialiser'));
    await tester.pumpAndSettle();
    expect(find.text('introuvable'), findsNothing);
    expect(find.text('3 avis'), findsOneWidget);
    expect(api.lastSearch.containsKey('q'), isFalse);
  });

  testWidgets('hors ligne : message clair, puis nouvel essai', (tester) async {
    api.forcedStatus = 0;
    await pumpApp(tester);
    expect(find.textContaining('Impossible de joindre'), findsOneWidget);
    api.forcedStatus = null;
    await tester.tap(find.text('Réessayer'));
    await tester.pumpAndSettle();
    expect(find.text('3 avis'), findsOneWidget);
    expect(find.widgetWithText(FilterChip, 'Mali'), findsOneWidget);
  });

  testWidgets('le détail n’affiche que ce que la source communique', (
    tester,
  ) async {
    await pumpApp(tester);
    await tester.tap(find.text('Avis numéro 0'));
    await tester.pumpAndSettle();
    expect(find.text('Site officiel'), findsOneWidget);
    expect(find.text('Date limite non communiquée'), findsOneWidget);
    expect(find.text('Lieu'), findsNothing);
    expect(find.text('Nombre de postes'), findsNothing);
    expect(find.text('Postuler sur le site'), findsNothing);
    await tester.tap(find.text('Voir l’avis d’origine'));
    await tester.pumpAndSettle();
    expect(opened, [Uri.parse('https://exemple.test/avis/0')]);
    await tester.scrollUntilVisible(
      find.text('Texte original <b>brut</b>'),
      200,
      scrollable: find.byType(Scrollable).first,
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

  testWidgets('un avis retiré entre-temps est expliqué', (tester) async {
    await pumpApp(tester);
    api.forcedStatus = 404;
    await tester.tap(find.text('Avis numéro 0'));
    await tester.pumpAndSettle();
    expect(find.textContaining('n’est plus disponible'), findsOneWidget);
    expect(find.text('Réessayer'), findsNothing);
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
    await tester.tap(find.text('Filtres'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Voir les avis'));
    await tester.pumpAndSettle();
    await tester.scrollUntilVisible(
      find.text('Avis numéro 1'),
      200,
      scrollable: find.byType(Scrollable).first,
    );
    await tester.tap(find.text('Avis numéro 1'));
    await tester.pumpAndSettle();
    expect(find.text('Clinique Exemple'), findsOneWidget);
  });

  testWidgets('une version construite sans adresse le dit', (tester) async {
    await pumpApp(tester, configured: false);
    expect(find.textContaining('JOBKIBAR_API_URL'), findsOneWidget);
  });
}
