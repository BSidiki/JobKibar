import 'package:flutter_test/flutter_test.dart';
import 'package:jobkibar/app.dart';
import 'package:jobkibar/data/account_controller.dart';
import 'package:jobkibar/data/models.dart';
import 'package:jobkibar/data/notice_query.dart';
import 'package:material_ui/material_ui.dart';

import 'fake_api.dart';
import 'screen.dart';

const _email = 'awa@exemple.test';
const _password = 'motdepas';

void main() {
  late FakeApi api;
  late MemorySessionStore store;

  setUp(() {
    api = FakeApi();
    store = MemorySessionStore();
  });

  Future<AccountController> signIn() async {
    final account = AccountController(api.client, store);
    await account.register(_email, _password);
    return account;
  }

  test('tous les critères, sauf les dates, reviennent du serveur', () async {
    final account = await signIn();
    final query = NoticeQuery(
      keywords: 'infirmier',
      countries: const {'ML'},
      filters: NoticeFilters(
        categories: const {'SANTE_SOCIAL'},
        types: const {NoticeType.cdd},
        sectors: const {OrganizationSector.ngo},
        organization: const Organization(id: 'org-1', name: 'Clinique'),
        educationLevel: 'Licence',
        locality: 'Bamako',
        deadlineFrom: DateTime(2027),
      ),
    );
    await account.saveSearch('Santé', query, alert: true, language: 'en');
    final saved = (await account.savedSearches()).single;
    expect(saved.name, 'Santé');
    expect(saved.alert, isTrue);
    expect(api.alertLanguages, ['en']);
    expect(saved.query.toParameters(), query.withoutDates().toParameters());
    expect(saved.query.hasDates, isFalse);
  });

  test('une recherche dans tous les pays le reste', () async {
    final account = await signIn();
    await account.saveSearch(
      'Tous',
      const NoticeQuery(keywords: 'chauffeur'),
      alert: false,
      language: 'fr',
    );
    final saved = (await account.savedSearches()).single;
    expect(saved.query.countries, isNull);
    expect(saved.alert, isFalse);
  });

  group('écrans', () {
    Future<void> pumpApp(WidgetTester tester, {String language = 'fr'}) async {
      usePhone(tester);
      await tester.pumpWidget(
        JobKibarApp(
          api: api.client,
          sessionStore: store,
          initialLanguage: language,
          share: (_) async {},
          openLink: (_) async => true,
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

    Future<void> fill(WidgetTester tester, List<String> values) async {
      for (final (index, value) in values.indexed) {
        await tester.enterText(find.byType(TextFormField).at(index), value);
      }
      await tester.pumpAndSettle();
    }

    Future<void> search(WidgetTester tester, String keywords) async {
      await tap(tester, find.text('Accueil'));
      await tester.enterText(find.byType(TextField).first, keywords);
      await tester.testTextInput.receiveAction(TextInputAction.search);
      await tester.pumpAndSettle();
    }

    testWidgets('la cloche compte les nouveautés jusqu’à leur ouverture', (
      tester,
    ) async {
      await signIn();
      api
        ..unseenNews = 3
        ..newsCount = 7;
      await pumpApp(tester);
      expect(find.byTooltip('Alertes : 3 nouvelles offres'), findsOneWidget);
      await tap(tester, find.byTooltip('Alertes : 3 nouvelles offres'));
      expect(find.text('Nouvelles offres pour vous'), findsOneWidget);
      expect(find.text('Avis numéro 0'), findsOneWidget);
      expect(api.unseenNews, 0);
      await tester.scrollUntilVisible(
        find.text('Voir tout'),
        200,
        scrollable: find.byType(Scrollable).first,
      );
      await tap(tester, find.text('Voir tout'));
      await tester.scrollUntilVisible(
        find.text('Avis numéro 6'),
        200,
        scrollable: find.byType(Scrollable).first,
      );
      await tap(tester, find.text('Accueil'));
      expect(find.byTooltip('Alertes'), findsOneWidget);
    });

    testWidgets('sans critère, rien n’est à enregistrer', (tester) async {
      await pumpApp(tester);
      expect(find.text('Créer une alerte'), findsNothing);
      await search(tester, 'infirmier');
      expect(find.text('Créer une alerte'), findsOneWidget);
    });

    testWidgets(
      'créer un compte, enregistrer, vérifier l’adresse, puis relancer',
      (tester) async {
        await pumpApp(tester);
        await search(tester, 'infirmier');
        await tap(tester, find.byTooltip('Filtres de recherche'));
        await tap(tester, find.text('BF'));
        await tap(tester, find.text('ML'));
        await tap(tester, find.text('Appliquer les filtres'));
        await tap(tester, find.text('Créer une alerte'));
        await fill(tester, ['', _email, _password]);
        await tap(tester, find.text('Créer mon compte'));

        const criteria = 'infirmier · Burkina Faso · Mali';
        expect(find.text(criteria), findsNWidgets(2));
        final save = find.widgetWithText(FilledButton, 'Enregistrer');
        await fill(tester, [' ']);
        await tap(tester, save);
        expect(find.text('Donnez un nom à cette recherche.'), findsOneWidget);
        await fill(tester, ['Soins']);
        await tap(tester, save);

        // La liste s'ouvre et explique que l'alerte attend la vérification.
        expect(find.text('Soins'), findsOneWidget);
        expect(find.text(criteria), findsOneWidget);
        await tap(tester, find.text('Vérifier mon adresse'));
        await tap(tester, find.text('Recevoir un code'));
        await fill(tester, [FakeApi.emailCode]);
        await tap(
          tester,
          find.widgetWithText(FilledButton, 'Vérifier mon adresse'),
        );
        expect(find.textContaining('pour recevoir vos alertes'), findsNothing);

        await tap(tester, find.text('Accueil'));
        await tap(tester, find.text('Voir tout'));
        expect(api.lastSearch, isNot(contains('q')));
        expect(api.lastSearch, isNot(contains('country')));
        await tap(tester, find.text('Alertes'));
        await tap(tester, find.text('Soins'));
        expect(find.text('3 offres trouvées'), findsOneWidget);
        expect(api.lastSearch['q'], ['infirmier']);
        expect(api.lastSearch['country'], ['BF', 'ML']);
        expect(find.text('infirmier'), findsOneWidget);
      },
    );

    testWidgets('couper une alerte, puis supprimer la recherche', (
      tester,
    ) async {
      final account = await signIn();
      await account.saveSearch(
        'Santé',
        const NoticeQuery(keywords: 'santé'),
        alert: true,
        language: 'fr',
      );
      await pumpApp(tester, language: 'en');
      await tap(tester, find.text('Alerts'));
      final alert = find.byType(Switch);
      await tap(tester, alert);
      expect(api.searches.single['alertEnabled'], isFalse);
      expect(api.alertLanguages.last, 'en');
      expect(find.textContaining('Verify your email'), findsNothing);

      api.forcedStatus = 0;
      await tap(tester, alert);
      expect(tester.widget<Switch>(alert).value, isFalse);
      expect(find.byType(SnackBar), findsOneWidget);
      api.forcedStatus = null;

      await tap(tester, find.byTooltip('Delete'));
      await tap(tester, find.text('Cancel'));
      expect(api.searches, hasLength(1));
      await tap(tester, find.byTooltip('Delete'));
      await tap(tester, find.text('Delete'));
      expect(api.searches, isEmpty);
      expect(find.text('No saved searches'), findsOneWidget);
    });

    testWidgets('une recherche supprimée ailleurs quitte la liste', (
      tester,
    ) async {
      final account = await signIn();
      await account.saveSearch(
        'Santé',
        const NoticeQuery(keywords: 'santé'),
        alert: false,
        language: 'fr',
      );
      await pumpApp(tester);
      await tap(tester, find.text('Alertes'));
      api.searches.clear();
      await tap(tester, find.byType(Switch));
      expect(find.text('Aucune recherche enregistrée'), findsOneWidget);
    });

    testWidgets('au-delà de dix recherches, l’application l’explique', (
      tester,
    ) async {
      final account = await signIn();
      for (var index = 0; index < 10; index++) {
        await account.saveSearch(
          'Recherche $index',
          const NoticeQuery(keywords: 'santé'),
          alert: false,
          language: 'fr',
        );
      }
      await pumpApp(tester);
      await search(tester, 'chauffeur');
      await tap(tester, find.text('Créer une alerte'));
      await tap(tester, find.widgetWithText(FilledButton, 'Enregistrer'));
      expect(
        find.textContaining('nombre maximal de recherches'),
        findsOneWidget,
      );
    });

    testWidgets('petit écran et grands caractères : rien ne déborde', (
      tester,
    ) async {
      tester.view.physicalSize = const Size(320, 568);
      tester.view.devicePixelRatio = 1;
      tester.platformDispatcher.textScaleFactorTestValue = 2;
      addTearDown(tester.view.reset);
      addTearDown(tester.platformDispatcher.clearTextScaleFactorTestValue);
      await signIn();
      await pumpApp(tester);
      await search(tester, 'infirmier diplômé d’État expérimenté');
      await tap(tester, find.text('Créer une alerte'));
      await tap(tester, find.widgetWithText(FilledButton, 'Enregistrer'));
      expect(find.text('Vérifier mon adresse'), findsOneWidget);
      await tester.scrollUntilVisible(
        find.byTooltip('Supprimer'),
        100,
        scrollable: find.byType(Scrollable).first,
      );
      await tap(tester, find.byTooltip('Supprimer'));
      expect(find.byType(AlertDialog), findsOneWidget);
    });
  });
}
