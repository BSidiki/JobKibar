import 'package:flutter_test/flutter_test.dart';
import 'package:jobkibar/app.dart';
import 'package:jobkibar/data/account_controller.dart';
import 'package:jobkibar/ui/account_page.dart';
import 'package:material_ui/material_ui.dart';

import 'fake_api.dart';
import 'screen.dart';

void main() {
  late FakeApi api;
  late MemorySessionStore store;

  setUp(() async {
    api = FakeApi();
    store = MemorySessionStore();
    await AccountController(
      api.client,
      store,
    ).register('awa@exemple.test', 'motdepas', termsVersion: 'essai');
  });

  Future<void> pumpApp(WidgetTester tester, {String language = 'fr'}) async {
    usePhone(tester);
    await tester.pumpWidget(
      JobKibarApp(
        api: api.client,
        sessionStore: store,
        deviceFiles: MemoryDeviceFiles(),
        initialLanguage: language,
        share: (_) async {},
        openLink: (_) async => true,
      ),
    );
    await tester.pumpAndSettle();
  }

  Future<void> tap(WidgetTester tester, Finder target) async {
    await tester.scrollUntilVisible(
      target,
      120,
      scrollable: find.byType(Scrollable).hitTestable().first,
    );
    await tester.pumpAndSettle();
    await tester.tap(target);
    await tester.pumpAndSettle();
  }

  Future<void> openGuides(WidgetTester tester, {String language = 'fr'}) async {
    await pumpApp(tester, language: language);
    await tester.tap(find.text(language == 'fr' ? 'Profil' : 'Profile'));
    await tester.pumpAndSettle();
    await tap(
      tester,
      find.descendant(
        of: find.byType(AccountPage),
        matching: find.text(
          language == 'fr'
              ? 'Préparer un entretien'
              : 'Prepare for an interview',
        ),
      ),
    );
  }

  testWidgets('la fiche générale est gratuite et cache d’abord les réponses', (
    tester,
  ) async {
    await openGuides(tester);
    await tester.tap(find.text('Tous les métiers'));
    await tester.pumpAndSettle();
    expect(find.text('Relisez l’avis.'), findsOneWidget);
    expect(find.text('Réponse GENERAL'), findsNothing);
    await tester.tap(find.text('Question GENERAL ?'));
    await tester.pumpAndSettle();
    expect(find.text('Conseil GENERAL'), findsOneWidget);
    expect(find.text('Réponse GENERAL'), findsOneWidget);
  });

  testWidgets('la fiche d’un métier mène à Premium, puis s’ouvre', (
    tester,
  ) async {
    await openGuides(tester);
    await tester.tap(find.text('Administration'));
    await tester.pumpAndSettle();
    expect(
      find.textContaining('Fiches d’entretien par métier'),
      findsOneWidget,
    );
    expect(find.textContaining('FCFA'), findsNothing);
    api.premiumUntil = '2099-02-15T12:00:00Z';
    await tester.tap(find.byType(BackButton).last);
    await tester.pumpAndSettle();
    expect(find.textContaining('s’ouvrent avec Premium'), findsNothing);
    await tester.tap(find.text('Administration'));
    await tester.pumpAndSettle();
    expect(find.text('Question ADMINISTRATION ?'), findsOneWidget);
  });

  testWidgets('hors ligne, les fiches déjà reçues se relisent', (tester) async {
    await openGuides(tester);
    await tester.tap(find.byType(BackButton));
    await tester.pumpAndSettle();
    api.forcedStatus = 0;
    await tester.tap(find.text('Préparer un entretien'));
    await tester.pumpAndSettle();
    expect(find.text('Tous les métiers'), findsOneWidget);
  });

  testWidgets('depuis un entretien, propose d’abord la fiche de l’offre', (
    tester,
  ) async {
    api
      ..premiumUntil = '2099-02-15T12:00:00Z'
      ..applications.add({
        'noticeId': '1',
        'title': 'Infirmier',
        'organizationName': 'Clinique Exemple',
        'open': false,
        'categoryCode': 'SANTE_SOCIAL',
        'status': 'ENTRETIEN',
        'interviewOn': '2026-12-20',
      });
    await pumpApp(tester);
    await tester.tap(find.text('Profil'));
    await tester.pumpAndSettle();
    await tap(tester, find.text('Mes candidatures'));
    await tester.tap(find.text('Infirmier'));
    await tester.pumpAndSettle();
    await tap(tester, find.text('Préparer mon entretien'));
    expect(find.text('Pour cette offre'), findsOneWidget);
    expect(find.text('Santé et action sociale'), findsOneWidget);
    expect(
      tester.getTopLeft(find.text('Santé et action sociale')).dy,
      lessThan(tester.getTopLeft(find.text('Tous les métiers')).dy),
    );
  });

  testWidgets('petit écran, grands caractères, anglais : rien ne déborde', (
    tester,
  ) async {
    tester.view.physicalSize = const Size(320, 568);
    tester.view.devicePixelRatio = 1;
    tester.platformDispatcher.textScaleFactorTestValue = 2;
    addTearDown(tester.view.reset);
    addTearDown(tester.platformDispatcher.clearTextScaleFactorTestValue);
    await openGuides(tester, language: 'en');
    await tap(tester, find.text('All occupations'));
    await tap(tester, find.text('Question GENERAL ?'));
    await tester.scrollUntilVisible(
      find.text('Réponse GENERAL'),
      120,
      scrollable: find.byType(Scrollable).hitTestable().first,
    );
  });
}
