import 'dart:convert';

import 'package:flutter_test/flutter_test.dart';
import 'package:jobkibar/app.dart';
import 'package:jobkibar/data/account_controller.dart';
import 'package:jobkibar/data/interview_practice.dart';
import 'package:material_ui/material_ui.dart';

import 'cv_sample.dart';
import 'fake_api.dart';
import 'screen.dart';

const _owner = 'awa@exemple.test';
const _path = '$_owner/entretien-simule.json';

void main() {
  late FakeApi api;
  late MemorySessionStore store;
  late MemoryDeviceFiles device;

  setUp(() async {
    api = FakeApi()
      ..lettersOffered = true
      ..letterConsent = true
      ..premiumUntil = '2099-02-15T12:00:00Z';
    store = MemorySessionStore();
    device = MemoryDeviceFiles();
    device.stored['$_owner/cv-saisi.json'] = utf8.encode(
      jsonEncode(sampleCv()),
    );
    await AccountController(
      api.client,
      store,
    ).register(_owner, 'motdepas', termsVersion: 'essai');
  });

  InterviewPractice kept() => InterviewPractice.fromJson(
    jsonDecode(utf8.decode(device.stored[_path]!)) as Map<String, Object?>,
  );

  Future<void> tap(WidgetTester tester, Finder target) async {
    await tester.scrollUntilVisible(
      target,
      120,
      scrollable: find.byType(Scrollable).hitTestable().first,
    );
    await tester.ensureVisible(target);
    await tester.pumpAndSettle();
    await tester.tap(target);
    await tester.pumpAndSettle();
  }

  Future<void> openGuides(WidgetTester tester, {String language = 'fr'}) async {
    await tester.pumpWidget(
      JobKibarApp(
        api: api.client,
        sessionStore: store,
        deviceFiles: device,
        initialLanguage: language,
        share: (_) async {},
        openLink: (_) async => true,
      ),
    );
    await tester.pumpAndSettle();
    final french = language == 'fr';
    await tester.tap(find.text(french ? 'Profil' : 'Profile').hitTestable());
    await tester.pumpAndSettle();
    await tap(
      tester,
      find.text(french ? 'Préparer un entretien' : 'Prepare for an interview'),
    );
  }

  testWidgets('répondre, passer, recevoir un bilan, retravailler', (
    tester,
  ) async {
    usePhone(tester);
    await openGuides(tester);
    await tap(tester, find.text('Simuler un entretien'));
    final start = find.widgetWithText(FilledButton, 'Commencer');
    expect(tester.widget<FilledButton>(start).enabled, isFalse);
    await tester.enterText(find.byType(TextField), 'Caissière');
    await tester.pumpAndSettle();
    await tap(tester, start);
    expect(api.interviewOrders.single, {
      'noticeId': null,
      'jobTitle': 'Caissière',
      'language': 'FR',
      'cv': isA<String>().having(
        (cv) =>
            cv.contains('Assistante comptable') && !cv.contains('OUÉDRAOGO'),
        'parcours sans nom',
        isTrue,
      ),
    });

    expect(find.text('Question 1 sur 3'), findsOneWidget);
    await tester.enterText(
      find.byType(TextField),
      'Je suis Awa, appelez le 70 00 00 00',
    );
    await tester.pump();
    await tap(tester, find.text('Suivant'));
    expect(kept().questions.first.answer, startsWith('Je suis Awa'));
    expect(find.text('Question 2 sur 3'), findsOneWidget);
    await tap(tester, find.text('Passer cette question'));
    expect(find.text('Ce que le recruteur veut savoir'), findsNothing);
    await tester.enterText(find.byType(TextField), 'Je recompte');
    // Quitter aussitôt après une frappe ne perd rien ; on reprend à la question sans réponse.
    await tester.pump();
    await tester.tap(find.byType(BackButton));
    await tester.pumpAndSettle();
    expect(kept().questions.last.answer, 'Je recompte');
    await tap(tester, find.text('Reprendre mon entretien'));
    expect(find.text('Question 2 sur 3'), findsOneWidget);
    await tap(tester, find.text('Passer cette question'));
    expect(find.text('Il vous reste 2 bilans ce mois-ci.'), findsOneWidget);
    await tap(tester, find.text('Recevoir mon bilan'));

    expect(api.interviewReviews.single['answers'], [
      {'question': 'Présentez-vous.', 'answer': 'Je suis …, appelez le …'},
      {'question': 'Pourquoi ce poste ?', 'answer': ''},
      {
        'question': 'Une caisse est fausse : que faites-vous ?',
        'answer': 'Je recompte',
      },
    ]);
    expect(find.text('Bon début, bilan 1.'), findsOneWidget);
    await tester.scrollUntilVisible(
      find.text('Question passée'),
      120,
      scrollable: find.byType(Scrollable).hitTestable().first,
    );

    await tap(tester, find.text('Retravailler mes réponses'));
    await tester.enterText(find.byType(TextField), 'Comptable depuis 2019');
    await tester.pump(const Duration(seconds: 1));
    // Le bilan garde la réponse qu'il commente.
    expect(kept().review!.comments.first.answer, startsWith('Je suis Awa'));
    await tap(tester, find.text('Suivant'));
    await tap(tester, find.text('Passer cette question'));
    await tap(tester, find.text('Recevoir mon bilan'));
    expect(find.text('Bon début, bilan 2.'), findsOneWidget);
    await tap(tester, find.text('Préparer un autre entretien'));
    expect(find.text('Revoir mon dernier bilan'), findsOneWidget);
    expect(find.textContaining('utilisé tous vos entretiens'), findsOneWidget);
  });

  testWidgets('sans CV ni accord, puis panne pendant le bilan', (tester) async {
    usePhone(tester);
    device.stored.clear();
    api.letterConsent = false;
    await openGuides(tester);
    await tap(tester, find.text('Simuler un entretien'));
    await tap(tester, find.text('J’accepte'));
    expect(find.textContaining('CV n’est pas rempli'), findsOneWidget);
    await tester.enterText(find.byType(TextField), 'Vendeur');
    await tester.pumpAndSettle();
    await tap(tester, find.text('Commencer'));
    await tester.enterText(find.byType(TextField), 'Bonjour');
    await tester.pumpAndSettle();
    await tap(tester, find.text('Suivant'));
    await tap(tester, find.text('Passer cette question'));
    api.letterStatus = 503;
    await tap(tester, find.text('Recevoir mon bilan'));
    expect(find.textContaining('momentanément fermée'), findsOneWidget);
    expect(kept().questions.first.answer, 'Bonjour');
    api
      ..letterStatus = 409
      ..letterConsent = false;
    await tap(tester, find.text('Recevoir mon bilan'));
    expect(find.text('J’accepte'), findsOneWidget);
  });

  testWidgets('depuis une candidature, l’offre et le poste sont repris', (
    tester,
  ) async {
    usePhone(tester);
    api.applications.add({
      'noticeId': '1',
      'title': 'Infirmier',
      'organizationName': 'Clinique Exemple',
      'open': false,
      'status': 'ENTRETIEN',
      'sentOn': '2026-12-20',
      'interviewOn': null,
      'answeredOn': null,
      'note': null,
    });
    await openGuides(tester);
    await tester.tap(find.byType(BackButton));
    await tester.pumpAndSettle();
    await tap(tester, find.text('Mes candidatures'));
    await tap(tester, find.text('Infirmier'));
    await tap(tester, find.text('Préparer mon entretien'));
    await tap(tester, find.text('Simuler un entretien'));
    await tap(tester, find.widgetWithText(FilledButton, 'Commencer'));
    expect(api.interviewOrders.single['noticeId'], '1');
    expect(api.interviewOrders.single['jobTitle'], 'Infirmier');
  });

  testWidgets('sans abonnement ni prestataire', (tester) async {
    usePhone(tester);
    api.premiumUntil = null;
    await openGuides(tester);
    await tap(tester, find.text('Simuler un entretien'));
    expect(find.text('Un entretien pour s’entraîner'), findsOneWidget);
    expect(find.text('Commencer'), findsNothing);
    expect(find.textContaining('FCFA'), findsNothing);
    await tap(tester, find.text('Voir Premium'));
    expect(
      find.text('Entretiens simulés, avec un bilan de vos réponses'),
      findsOneWidget,
    );

    await tester.pumpWidget(const SizedBox());
    api.lettersOffered = false;
    await openGuides(tester);
    expect(find.text('Simuler un entretien'), findsNothing);
  });

  testWidgets('en anglais, petit écran et grands caractères', (tester) async {
    usePhone(tester);
    await openGuides(tester, language: 'en');
    await tap(tester, find.text('Practise an interview'));
    tester.view
      ..physicalSize = const Size(320, 640)
      ..devicePixelRatio = 1;
    tester.platformDispatcher.textScaleFactorTestValue = 1.6;
    addTearDown(tester.view.reset);
    addTearDown(tester.platformDispatcher.clearTextScaleFactorTestValue);
    await tester.pumpAndSettle();
    await tap(tester, find.byType(TextField));
    await tester.enterText(find.byType(TextField), 'Nurse');
    await tester.pumpAndSettle();
    await tap(tester, find.text('Start'));
    expect(api.interviewOrders.single['language'], 'EN');
    await tap(tester, find.byType(TextField));
    await tester.enterText(find.byType(TextField), 'Hello');
    await tester.pumpAndSettle();
    await tap(tester, find.text('Next'));
    await tap(tester, find.text('Skip this question'));
    await tap(tester, find.text('Get my feedback'));
    await tap(tester, find.text('Rework my answers'));
    expect(tester.takeException(), isNull);
  });
}
