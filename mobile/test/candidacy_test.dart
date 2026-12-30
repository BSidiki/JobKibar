import 'dart:convert';

import 'package:flutter_test/flutter_test.dart';
import 'package:jobkibar/app.dart';
import 'package:jobkibar/data/account_controller.dart';
import 'package:jobkibar/data/candidacy.dart';
import 'package:jobkibar/data/personal_files.dart';
import 'package:jobkibar/ui/account_page.dart';
import 'package:material_ui/material_ui.dart';

import 'fake_api.dart';
import 'screen.dart';

void main() {
  late FakeApi api;
  late MemorySessionStore store;

  late MemoryDeviceFiles files;
  final note = find.byKey(const ValueKey('note'));
  final place = find.byKey(const ValueKey('place'));

  setUp(() async {
    files = MemoryDeviceFiles();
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
        deviceFiles: files,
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
    // Le jour d'un entretien ne se devine pas : il faut le choisir.
    await tap(tester, find.text('Enregistrer'));
    expect(find.textContaining('Choisissez la date'), findsOneWidget);
    expect(api.applications, isEmpty);
    await tester.scrollUntilVisible(
      find.text('Choisir la date de l’entretien'),
      -120,
      scrollable: find.byType(Scrollable).hitTestable().first,
    );
    await tester.tap(find.text('Choisir la date de l’entretien'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('OK'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Ajouter l’heure'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('OK'));
    await tester.pumpAndSettle();
    expect(find.text('Heure : 09:00'), findsOneWidget);
    await tester.enterText(place, 'Siège, salle 2');
    await tester.scrollUntilVisible(
      note,
      120,
      scrollable: find.byType(Scrollable).hitTestable().first,
    );
    await tester.enterText(note, 'Apporter le diplôme');
    await tap(tester, find.text('Enregistrer'));

    expect(find.text('Suivi enregistré.'), findsOneWidget);
    expect(api.applications.single['status'], 'ENTRETIEN');
    expect(api.applications.single['note'], 'Apporter le diplôme');
    expect(api.applications.single['interviewTime'], '09:00');
    expect(api.applications.single['interviewPlace'], 'Siège, salle 2');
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

  PersonalFile pdf(String name) =>
      (name: name, content: utf8.encode('%PDF-1.4 $name'));

  testWidgets('les documents envoyés restent sur le téléphone', (tester) async {
    api.applications.add(application('1', 'ENVOYEE'));
    await openList(tester);
    await tester.tap(find.text('Candidature 1'));
    await tester.pumpAndSettle();
    files.pdf = pdf('lettre.pdf');
    await tap(tester, find.text('Ajouter un document'));
    expect(find.text('lettre.pdf'), findsOneWidget);
    expect(files.stored, isEmpty, reason: 'rien avant « Enregistrer »');
    await tap(tester, find.text('Enregistrer'));
    expect(files.stored, hasLength(2));
    expect(files.stored.keys, everyElement(contains('/candidature-1')));
    // Le serveur n'en reçoit même pas le nom.
    expect('${api.applications}', isNot(contains('lettre')));

    // Le message de confirmation couvre le bas de l'écran.
    await tester.pump(const Duration(seconds: 5));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Avis numéro 1'));
    await tester.pumpAndSettle();
    await tester.scrollUntilVisible(
      find.text('lettre.pdf'),
      120,
      scrollable: find.byType(Scrollable).hitTestable().first,
    );
    await tap(tester, find.text('Ne plus suivre cette candidature'));
    await tester.tap(find.text('Effacer'));
    await tester.pumpAndSettle();
    expect(files.stored, isEmpty);
  });

  test('retirer un document efface son fichier et garde les autres', () async {
    final personal = PersonalFiles(files);
    await personal.open('awa@exemple.test');
    SentFile sent(String name) => SentFile(name, pdf(name).content);
    await personal.saveSentFiles('1', [sent('cv.pdf'), sent('lettre.pdf')]);
    await personal.saveSentFiles('2', [sent('autre.pdf')]);
    final kept = await personal.sentFiles('1');
    await personal.saveSentFiles('1', [kept.last]);
    final left = (await personal.sentFiles('1')).single;
    expect(left.name, 'lettre.pdf');
    expect(
      (await personal.readSentFile('1', left)).content,
      pdf('lettre.pdf').content,
    );
    expect(files.stored, hasLength(4));
    await personal.open('autre@exemple.test');
    expect(await personal.sentFiles('1'), isEmpty);
  });

  testWidgets('une réponse reçue se note et fait avancer l’étape', (
    tester,
  ) async {
    api.applications.add(application('1', 'ENVOYEE'));
    await openList(tester);
    await tester.tap(find.text('Candidature 1'));
    await tester.pumpAndSettle();
    await tap(tester, find.text('Ajouter une réponse'));
    await tester.tap(find.text('Choisir la nature de la réponse'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Candidature refusée'));
    await tester.pumpAndSettle();
    await tester.enterText(find.byType(TextField), 'Poste pourvu');
    await tester.tap(find.text('Valider'));
    await tester.pumpAndSettle();
    expect(find.textContaining('Poste pourvu'), findsOneWidget);
    await tap(tester, find.text('Enregistrer'));
    final saved = api.applications.single;
    expect(saved['status'], 'REFUSEE');
    expect((saved['replies']! as List).single, containsPair('kind', 'REFUS'));
    expect(find.text('Terminées (1)'), findsOneWidget);
  });

  testWidgets('quitter avec des changements demande confirmation', (
    tester,
  ) async {
    api.applications.add(application('1', 'ENVOYEE'));
    await openList(tester);
    await tester.tap(find.text('Candidature 1'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Refusée'));
    await tester.pumpAndSettle();
    await tester.tap(find.byType(BackButton));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Annuler'));
    await tester.pumpAndSettle();
    expect(find.text('Ma candidature'), findsOneWidget);
    await tester.tap(find.byType(BackButton));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Quitter'));
    await tester.pumpAndSettle();
    expect(find.text('Mes candidatures'), findsOneWidget);
    expect(api.applications.single['status'], 'ENVOYEE');
  });

  testWidgets('la liste met les prochaines échéances en premier', (
    tester,
  ) async {
    String day(int days) =>
        calendarDay(DateTime.now().toUtc().add(Duration(days: days)));
    api.applications.addAll([
      application('1', 'ENVOYEE'),
      {...application('2', 'A_ENVOYER'), 'deadline': day(5)},
      {
        ...application('3', 'ENTRETIEN'),
        'interviewOn': day(2),
        'interviewTime': '14:30',
      },
      {...application('4', 'A_ENVOYER', open: false), 'deadline': day(-1)},
    ]);
    await openList(tester);
    double top(String id) => tester.getTopLeft(find.text('Candidature $id')).dy;
    expect(top('3'), lessThan(top('2')));
    expect(top('2'), lessThan(top('1')));
    expect(top('1'), lessThan(top('4')));
    expect(find.textContaining('à 14:30'), findsOneWidget);
    expect(find.textContaining('Plus que 5 jours'), findsOneWidget);
    expect(find.textContaining('Date limite passée'), findsOneWidget);
  });
}
