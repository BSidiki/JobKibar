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
    api = FakeApi()..premiumUntil = '2099-02-15T12:00:00Z';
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

  Map<String, Object?> application(
    String id,
    String status, {
    bool open = true,
    String? note,
  }) => {
    'noticeId': id,
    'title': 'Candidature $id',
    'organizationName': 'Clinique Exemple',
    'open': open,
    'status': status,
    'sentOn': status == 'A_ENVOYER' ? null : '2026-12-20',
    'interviewOn': null,
    'answeredOn': status == 'REFUSEE' ? '2026-12-28' : null,
    'note': note,
  };

  Future<void> openList(WidgetTester tester, {String language = 'fr'}) async {
    await pumpApp(tester, language: language);
    await tester.tap(find.text(language == 'fr' ? 'Profil' : 'Profile'));
    await tester.pumpAndSettle();
    await tap(
      tester,
      find.descendant(
        of: find.byType(AccountPage),
        matching: find.text(
          language == 'fr' ? 'Mes candidatures' : 'My applications',
        ),
      ),
    );
  }

  testWidgets('depuis une offre, enregistre l’étape, la date et la note', (
    tester,
  ) async {
    await pumpApp(tester);
    await tester.tap(find.text('Avis numéro 1').first);
    await tester.pumpAndSettle();
    await tap(tester, find.text('Suivre ma candidature'));
    expect(find.text('Où en êtes-vous ?'), findsOneWidget);
    expect(find.textContaining('Envoyée le'), findsOneWidget);

    await tester.tap(find.text('À envoyer'));
    await tester.pumpAndSettle();
    expect(find.textContaining('Envoyée le'), findsNothing);
    await tester.tap(find.text('Entretien'));
    await tester.pumpAndSettle();
    await tester.tap(find.textContaining('Entretien le'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('OK'));
    await tester.pumpAndSettle();
    await tester.enterText(find.byType(TextField), 'Apporter le diplôme');
    await tap(tester, find.text('Enregistrer'));

    expect(find.text('Suivi enregistré.'), findsOneWidget);
    expect(api.applications.single['status'], 'ENTRETIEN');
    expect(api.applications.single['note'], 'Apporter le diplôme');
    final today = DateTime.now();
    expect(
      api.applications.single['interviewOn'],
      DateTime.utc(
        today.year,
        today.month,
        today.day,
      ).toIso8601String().substring(0, 10),
    );
  });

  testWidgets('la liste sépare les candidatures en cours et terminées', (
    tester,
  ) async {
    api.applications.addAll([
      application('1', 'ENVOYEE'),
      application('2', 'REFUSEE', open: false),
      {...application('3', 'ENVOYEE'), 'status': 'ETAPE_FUTURE'},
    ]);
    await openList(tester);
    expect(find.text('En cours (1)'), findsOneWidget);
    expect(find.text('Candidature 1'), findsOneWidget);
    expect(find.text('20 déc. 2026'), findsOneWidget);
    expect(find.text('Candidature 2'), findsNothing);

    await tester.tap(find.text('Terminées (1)'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Candidature 2'));
    await tester.pumpAndSettle();
    expect(find.text('Cette offre n’est plus publiée.'), findsOneWidget);
    expect(find.text('Voir l’offre'), findsNothing);
    // Date de l'étape précédente.
    expect(find.text('20 déc. 2026'), findsOneWidget);

    await tap(tester, find.text('Ne plus suivre cette candidature'));
    await tester.tap(find.text('Effacer'));
    await tester.pumpAndSettle();
    expect(find.text('Suivi effacé.'), findsOneWidget);
    expect(find.text('Terminées (0)'), findsOneWidget);
    expect(api.applications, hasLength(2));
  });

  testWidgets('hors ligne, la liste déjà affichée reste lisible', (
    tester,
  ) async {
    api.applications.add(application('1', 'ENVOYEE'));
    await openList(tester);
    api.forcedStatus = 0;
    await tester.fling(find.text('Candidature 1'), const Offset(0, 400), 1000);
    await tester.pumpAndSettle();
    expect(find.text('Candidature 1'), findsOneWidget);
    expect(find.byType(SnackBar), findsOneWidget);
  });

  testWidgets('sans Premium, présente le suivi sans prix ni lien d’achat', (
    tester,
  ) async {
    api.premiumUntil = null;
    await openList(tester);
    expect(find.text('Suivez vos candidatures'), findsOneWidget);
    expect(find.textContaining('FCFA'), findsNothing);
    await tester.tap(find.text('Voir Premium'));
    await tester.pumpAndSettle();
    expect(find.text('Suivi complet de vos candidatures'), findsOneWidget);
    // Abonnement ouvert entre-temps : la page se met à jour au retour.
    api.premiumUntil = '2099-02-15T12:00:00Z';
    await tester.tap(find.byType(BackButton).last);
    await tester.pumpAndSettle();
    expect(find.text('Aucune candidature suivie'), findsOneWidget);
  });

  testWidgets('après l’abonnement, le suivi se lit et s’efface seulement', (
    tester,
  ) async {
    api
      ..premiumUntil = null
      ..applications.add(application('1', 'ENVOYEE', note: 'Rappeler lundi'));
    await openList(tester);
    await tester.tap(find.text('Candidature 1'));
    await tester.pumpAndSettle();
    expect(find.text('Rappeler lundi'), findsOneWidget);
    expect(find.text('Enregistrer'), findsNothing);
    await tester.tap(find.text('Refusée'));
    await tester.pumpAndSettle();
    expect(find.textContaining('Réponse reçue'), findsNothing);
    await tap(tester, find.text('Ne plus suivre cette candidature'));
    await tester.tap(find.text('Effacer'));
    await tester.pumpAndSettle();
    expect(api.applications, isEmpty);
  });

  testWidgets('abonnement terminé pendant la saisie : l’explique', (
    tester,
  ) async {
    api.applications.add(application('1', 'ENVOYEE'));
    await openList(tester);
    await tester.tap(find.text('Candidature 1'));
    await tester.pumpAndSettle();
    api.premiumUntil = null;
    await tap(tester, find.text('Enregistrer'));
    expect(find.textContaining('abonnement Premium'), findsNWidgets(2));
    expect(find.text('Enregistrer'), findsNothing);
  });

  testWidgets('petit écran, grands caractères, anglais : rien ne déborde', (
    tester,
  ) async {
    tester.view.physicalSize = const Size(320, 568);
    tester.view.devicePixelRatio = 1;
    tester.platformDispatcher.textScaleFactorTestValue = 2;
    addTearDown(tester.view.reset);
    addTearDown(tester.platformDispatcher.clearTextScaleFactorTestValue);
    api.applications.add(application('1', 'ENVOYEE', open: false));
    await openList(tester, language: 'en');
    await tap(tester, find.text('Candidature 1'));
    expect(find.text('Where do you stand?'), findsOneWidget);
    await tester.scrollUntilVisible(
      find.text('Stop tracking this application'),
      150,
      scrollable: find.byType(Scrollable).hitTestable().first,
    );
  });
}
