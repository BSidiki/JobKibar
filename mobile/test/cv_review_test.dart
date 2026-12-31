import 'dart:convert';

import 'package:flutter_test/flutter_test.dart';
import 'package:jobkibar/app.dart';
import 'package:jobkibar/data/account_controller.dart';
import 'package:jobkibar/data/cv.dart';
import 'package:jobkibar/data/cv_review.dart';
import 'package:jobkibar/data/personal_files.dart';
import 'package:material_ui/material_ui.dart';

import 'cv_sample.dart';
import 'fake_api.dart';
import 'screen.dart';

const _owner = 'awa@exemple.test';

typedef _Json = Map<String, Object?>;

List<_Json> _partsOf(CvReviewOrder order, Cv cv) =>
    (order.toJson(cv.name)['parts']! as List).cast<_Json>();

CvReview _answer(CvReviewOrder order, List<_Json> suggestions) =>
    order.read({'suggestions': suggestions, 'advice': const <String>[]});

void main() {
  group('demande et réponse', () {
    test('l’identité est cachée, puis remise dans la proposition', () {
      final cv = Cv(name: 'Awa Ouédraogo')
        ..summary = CvText('Awa, joignable au 70 00 00 00. serieuse')
        ..experiences = [
          entry(
            title: CvText('Vendeuse'),
            organization: 'Boutique Ouédraogo',
            start: const CvDate(2022),
            details: CvText('acceuil'),
          ),
        ]
        ..personal = CvText('Célibataire')
        ..references = CvText('M. Traoré');
      final order = CvReviewOrder(cv);
      final parts = _partsOf(order, cv);
      expect(parts.first['text'], '⟦2⟧, joignable au ⟦1⟧. serieuse');
      expect(parts.last['label'], contains('Vendeuse, Boutique …, 2022'));
      expect(
        jsonEncode(parts),
        allOf(isNot(contains('Célibataire')), isNot(contains('Traoré'))),
      );

      final id = parts.first['id'];
      final good = _answer(order, [
        {'id': id, 'text': '⟦2⟧, joignable au ⟦1⟧. Sérieuse.', 'reason': ''},
      ]);
      expect(
        good.suggestions.single.after,
        'Awa, joignable au 70 00 00 00. Sérieuse.',
      );
      // Un repère perdu ou répété effacerait ou doublerait ce que la personne a écrit.
      for (final text in ['Sérieuse.', '⟦2⟧ ⟦2⟧ ⟦1⟧']) {
        final bad = _answer(order, [
          {'id': id, 'text': text, 'reason': ''},
        ]);
        expect(bad.suggestions, isEmpty);
      }
    });

    test('titre sur une ligne, texte trop long ou inconnu écarté', () {
      final cv = Cv()..headline = CvText('comptable');
      final order = CvReviewOrder(cv);
      List<String> read(String id, String text) => [
        for (final one in _answer(order, [
          {'id': id, 'text': text, 'reason': ''},
        ]).suggestions)
          one.after,
      ];
      expect(read('t0', 'Comptable\nen ONG'), ['Comptable en ONG']);
      expect(read('t0', 'x' * 101), isEmpty);
      expect(read('t9', 'Comptable'), isEmpty);
      expect(read('autre', 'Comptable'), isEmpty);
    });

    test('un CV très long est relu en partie, et c’est dit', () {
      final cv = Cv()
        ..experiences = [
          for (var i = 0; i < 20; i++)
            entry(
              title: CvText('Poste'),
              start: CvDate(2000 + i),
              details: CvText('mot ' * 250),
            ),
        ];
      final order = CvReviewOrder(cv);
      final parts = _partsOf(order, cv);
      expect(order.complete, isFalse);
      expect(
        parts.fold(
          0,
          (sum, part) =>
              sum +
              (part['text']! as String).length +
              (part['label']! as String).length,
        ),
        lessThanOrEqualTo(9000),
      );
      expect(jsonEncode(parts), contains('2019'));
    });

    test('une proposition ne vaut plus si le texte a changé', () {
      final cv = Cv()..headline = CvText('comptable', 'accountant');
      final order = CvReviewOrder(cv);
      final review = _answer(order, [
        {'id': 't0', 'text': 'Comptable', 'reason': ''},
      ]);
      final kept = CvReview.fromJson(jsonDecode(jsonEncode(review)) as _Json);
      final one = kept.suggestions.single;
      cv.language = CvLanguage.en;
      expect(kept.target(cv, one)!.text, same(cv.headline));
      cv.headline.fr = 'Infirmière';
      expect(kept.target(cv, one), isNull);
    });
  });

  group('dans l’application', () {
    late FakeApi api;
    late MemorySessionStore store;
    late MemoryDeviceFiles device;

    setUp(() async {
      api = FakeApi()
        ..lettersOffered = true
        ..letterConsent = true
        ..premiumUntil = '2099-02-15T12:00:00Z'
        ..cvSuggestions = (parts) => [
          {'id': 't0', 'text': 'Comptable en ONG', 'reason': 'Plus précis.'},
          {'id': 't1', 'text': 'Nouveau profil', 'reason': 'Plus court.'},
        ];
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

    Cv kept() => Cv.fromJson(
      jsonDecode(utf8.decode(device.stored['$_owner/cv-saisi.json']!)) as _Json,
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

    Future<void> openCv(WidgetTester tester, {String language = 'fr'}) async {
      usePhone(tester);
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
      await tester.tap(
        find.text(language == 'fr' ? 'Profil' : 'Profile').hitTestable(),
      );
      await tester.pumpAndSettle();
      await tap(tester, find.text(language == 'fr' ? 'Mon CV' : 'My CV'));
      await tap(
        tester,
        find.text(language == 'fr' ? 'Modifier mon CV' : 'Edit my CV'),
      );
    }

    testWidgets('accepter, annuler, ignorer, retrouver plus tard', (
      tester,
    ) async {
      api.letterConsent = false;
      await openCv(tester);
      await tap(tester, find.text('Améliorer mon CV'));
      await tap(tester, find.text('J’accepte'));
      expect(
        find.text('Il vous reste 2 relectures ce mois-ci.'),
        findsOneWidget,
      );
      await tap(tester, find.text('Relire mon CV'));
      expect(jsonEncode(api.cvOrders.single), isNot(contains('OUÉDRAOGO')));
      expect(find.text('2 propositions'), findsOneWidget);
      expect(kept().headline.fr, 'Comptable');

      await tap(tester, find.text('Accepter').first);
      expect(kept().headline.fr, 'Comptable en ONG');
      expect(kept().headline.en, 'Accountant');
      expect(find.text('1 proposition'), findsOneWidget);
      await tester.tap(find.text('Annuler'));
      await tester.pumpAndSettle();
      expect(kept().headline.fr, 'Comptable');
      expect(find.text('2 propositions'), findsOneWidget);
      await tap(tester, find.text('Accepter').first);

      await tester.tap(find.byType(BackButton));
      await tester.pumpAndSettle();
      await tap(tester, find.text('Améliorer mon CV'));
      expect(find.text('1 proposition'), findsOneWidget);
      await tap(tester, find.text('Ignorer'));
      expect(kept().summary.fr, startsWith('Comptable avec cinq ans'));
      expect(find.text('Aucun changement à valider'), findsOneWidget);
      expect(
        find.text('• Précisez la taille de votre équipe.'),
        findsOneWidget,
      );
      expect(api.cvOrders, hasLength(1));
    });

    testWidgets('nouvelle relecture confirmée, puis limite du mois', (
      tester,
    ) async {
      await openCv(tester);
      await tap(tester, find.text('Améliorer mon CV'));
      await tap(tester, find.text('Relire mon CV'));
      await tap(tester, find.text('Relire à nouveau'));
      await tester.tap(find.text('Annuler'));
      await tester.pumpAndSettle();
      expect(api.cvOrders, hasLength(1));
      await tap(tester, find.text('Relire à nouveau'));
      await tester.tap(find.text('Relire à nouveau').last);
      await tester.pumpAndSettle();
      expect(api.cvOrders, hasLength(2));
      await tester.scrollUntilVisible(
        find.textContaining('utilisé toutes vos relectures'),
        120,
        scrollable: find.byType(Scrollable).hitTestable().first,
      );
    });

    testWidgets('sans abonnement : présentation, sans prix', (tester) async {
      api.premiumUntil = null;
      await openCv(tester);
      await tap(tester, find.text('Améliorer mon CV'));
      expect(find.text('Un CV relu et mieux écrit'), findsOneWidget);
      expect(find.textContaining('FCFA'), findsNothing);
      expect(find.text('Relire mon CV'), findsNothing);
      await tap(tester, find.text('Voir Premium'));
      expect(
        find.text('Votre CV relu et amélioré, proposition par proposition'),
        findsOneWidget,
      );
    });

    testWidgets('refus expliqué ; rien de proposé si le serveur ne relit pas', (
      tester,
    ) async {
      api.letterStatus = 409;
      await openCv(tester);
      await tap(tester, find.text('Améliorer mon CV'));
      await tap(tester, find.text('Relire mon CV'));
      expect(find.textContaining('a refusé cette demande'), findsOneWidget);

      await tester.pumpWidget(const SizedBox());
      api.lettersOffered = false;
      await openCv(tester);
      expect(find.text('Améliorer mon CV'), findsNothing);
    });

    testWidgets('en anglais, petit écran et grands caractères', (tester) async {
      await openCv(tester, language: 'en');
      await tap(tester, find.text('Improve my CV'));
      tester.view
        ..physicalSize = const Size(320, 640)
        ..devicePixelRatio = 1;
      tester.platformDispatcher.textScaleFactorTestValue = 1.6;
      addTearDown(tester.view.reset);
      addTearDown(tester.platformDispatcher.clearTextScaleFactorTestValue);
      await tester.pumpAndSettle();
      await tap(tester, find.text('See what is sent from my CV'));
      await tap(tester, find.text('Review my CV'));
      await tap(tester, find.text('Ignore').first);
      expect(find.text('Suggestion ignored.'), findsOneWidget);
      expect(tester.takeException(), isNull);
    });
  });

  test('supprimer le CV efface aussi les propositions', () async {
    final device = MemoryDeviceFiles();
    final files = PersonalFiles(device);
    await files.open(_owner);
    final cv = files.startCv()..headline = CvText('comptable');
    await files.saveCv();
    await files.saveCvReview(
      _answer(CvReviewOrder(cv), [
        {'id': 't0', 'text': 'Comptable', 'reason': ''},
      ]),
    );
    expect((await files.cvReview())!.suggestions, hasLength(1));
    await files.removeCv();
    expect(await files.cvReview(), isNull);
    expect(device.stored, isEmpty);
  });
}
