import 'dart:convert';
import 'dart:io';

import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:image/image.dart' as img;
import 'package:intl/date_symbol_data_local.dart';
import 'package:jobkibar/app.dart';
import 'package:jobkibar/cv/cv_pdf.dart';
import 'package:jobkibar/cv/cv_sheet.dart';
import 'package:jobkibar/data/account_controller.dart';
import 'package:jobkibar/data/cv.dart';
import 'package:jobkibar/data/personal_files.dart';
import 'package:jobkibar/ui/cv_page.dart';
import 'package:material_ui/material_ui.dart';
import 'package:pdfrx/pdfrx.dart';

import 'cv_sample.dart';
import 'fake_api.dart';
import 'screen.dart';

const _email = 'awa@exemple.test';
const _path = '$_email/cv-saisi.json';

void main() {
  setUpAll(initializeDateFormatting);

  group('contenu', () {
    test('un CV relu est identique', () {
      final json = jsonEncode(sampleCv());
      expect(jsonEncode(Cv.fromJson(jsonDecode(json))), json);
      // Un fichier d'une autre version ne fait pas perdre le reste.
      final partial = Cv.fromJson({'name': 'Awa', 'template': 'inconnu'});
      expect(partial.name, 'Awa');
      expect(partial.template, CvTemplate.simple);
    });

    test('expériences de la plus récente à la plus ancienne', () {
      final sheet = CvSheet(sampleCv(), CvLanguage.fr);
      expect(
        [for (final block in sheet.experiences) (block.title, block.period)],
        [
          ('Comptable principale', 'Depuis janv. 2021'),
          ('Assistante comptable', 'févr. 2019 – déc. 2020'),
        ],
      );
      expect(sheet.educations.single.period, '2015 – 2018');
      // Les puces tapées ne s'ajoutent pas à celles du modèle.
      expect(sheet.experiences.last.details.first, startsWith('Saisie'));
      expect(cvLines('• un\n\n-5 °C\n*  deux'), ['un', '-5 °C', 'deux']);
      final undated = entry(title: CvText('Sans date'));
      final old = entry(end: const CvDate(1999));
      final now = entry(ongoing: true);
      expect(CvEntry.sorted([undated, old, now]), [now, old, undated]);
    });

    test('une fin avant le début est signalée, pas une année seule', () {
      CvEntry dates(CvDate start, CvDate end) => entry(start: start, end: end);
      expect(
        dates(const CvDate(2020, 5), const CvDate(2020, 4)).endsBeforeStart,
        isTrue,
      );
      expect(
        dates(const CvDate(2020, 5), const CvDate(2020)).endsBeforeStart,
        isFalse,
      );
    });

    test('en anglais, un texte absent reste en français et est compté', () {
      final cv = sampleCv();
      final sheet = CvSheet(cv, CvLanguage.en);
      expect(sheet.labels.experiences, 'Work experience');
      expect(sheet.headline, 'Accountant');
      expect(sheet.experiences.first.period, 'Since Jan 2021');
      expect(sheet.languages.first, ('French', 'fluent'));
      expect(sheet.personal, ['Nationalité burkinabè', 'Permis de conduire B']);
      expect(cv.untranslated(CvLanguage.en), 2);
      expect(cv.untranslated(CvLanguage.fr), 0);
    });

    test('émojis retirés, lettres nationales gardées, arabe signalé', () {
      expect(printable('Kɔnɛ 🎉 ŋ\u202Fé'), 'Kɔnɛ  ŋ é');
      expect(losesLetters(Cv(name: 'Kɔnɛ 🎉')), isFalse);
      expect(losesLetters(Cv(name: 'عائشة')), isTrue);
    });
  });

  group('PDF', () {
    final photo = img.encodePng(img.Image(width: 30, height: 40));

    for (final template in CvTemplate.values) {
      test('${template.name} : court, vide, très long', () async {
        Future<int> pages(Cv cv, {bool watermark = false}) async {
          final pdf = await printCv((
            sheet: CvSheet(cv, CvLanguage.fr),
            template: template,
            fonts: testFonts(),
            photo: photo,
            watermark: watermark,
          ));
          final text = latin1.decode(pdf);
          expect(text, startsWith('%PDF'));
          return RegExp(r'/Type\s*/Page\b').allMatches(text).length;
        }

        expect(await pages(sampleCv()), 1);
        expect(await pages(Cv(), watermark: true), 1);
        final long = sampleCv()
          ..email = '${'a' * 60}@exemple.test'
          ..name = 'N' * CvLimits.line
          ..skills = CvText('x\n' * (CvLimits.lines ~/ 2))
          ..experiences = [
            for (var i = 0; i < 12; i++)
              entry(
                title: CvText('Poste $i'),
                details: CvText('mot ' * (CvLimits.details ~/ 4)),
              ),
          ];
        expect(await pages(long), greaterThan(2));
      });
    }

    test('une photo illisible n’empêche pas le CV', () async {
      final pdf = await printCv((
        sheet: CvSheet(sampleCv(), CvLanguage.fr),
        template: CvTemplate.modern,
        fonts: testFonts(),
        photo: ascii.encode('pas une image'),
        watermark: false,
      ));
      expect(ascii.decode(pdf.sublist(0, 4)), '%PDF');
    });
  });

  group('application', () {
    late FakeApi api;
    late MemoryDeviceFiles device;

    setUp(() {
      api = FakeApi();
      device = MemoryDeviceFiles();
      // Le lecteur de PDF demande un dossier temporaire ; le rendu lui-même relève de pdfrx.
      final messenger =
          TestDefaultBinaryMessengerBinding.instance.defaultBinaryMessenger;
      const channel = MethodChannel('plugins.flutter.io/path_provider');
      messenger.setMockMethodCallHandler(
        channel,
        (_) async => Directory.systemTemp.path,
      );
      addTearDown(() => messenger.setMockMethodCallHandler(channel, null));
    });

    Future<void> tap(WidgetTester tester, Finder target) async {
      await tester.ensureVisible(target);
      await tester.pumpAndSettle();
      await tester.tap(target);
      await tester.pumpAndSettle();
    }

    Future<void> openCv(WidgetTester tester) async {
      usePhone(tester);
      final store = MemorySessionStore();
      final account = AccountController(api.client, store);
      await account.register(
        _email,
        'motdepasse',
        termsVersion: 'essai',
        name: 'Awa OUÉDRAOGO',
      );
      account.dispose();
      await tester.pumpWidget(
        JobKibarApp(
          api: api.client,
          sessionStore: store,
          deviceFiles: device,
          share: (_) async {},
          openLink: (_) async => true,
        ),
      );
      await tester.pumpAndSettle();
      await tap(tester, find.text('Profil'));
      await tester.scrollUntilVisible(find.text('Mon CV'), 100);
      await tap(tester, find.text('Mon CV'));
    }

    Cv stored() => Cv.fromJson(jsonDecode(utf8.decode(device.stored[_path]!)));

    /// Attend la mise en page, faite hors du fil de l'interface.
    Future<void> waitForPdf(WidgetTester tester) async {
      for (var i = 0; i < 100; i++) {
        await tester.runAsync(
          () => Future<void>.delayed(const Duration(milliseconds: 50)),
        );
        await tester.pump();
        if (find.byType(PdfViewer).evaluate().isNotEmpty) {
          // Fin du passage d'une page à l'autre.
          await tester.pump(const Duration(seconds: 1));
          return;
        }
      }
      fail('PDF absent');
    }

    Future<void> choose(WidgetTester tester, String label) async {
      final choice = find.widgetWithText(CvChoice, label);
      await tester.ensureVisible(choice);
      await tester.pump();
      await tester.tap(choice);
      await tester.pump();
      await waitForPdf(tester);
    }

    testWidgets(
      'le parcours guidé enregistre chaque réponse sur le téléphone',
      (tester) async {
        await openCv(tester);
        await tap(tester, find.text('Créer mon CV'));
        final requests = api.requests.length;
        await tap(tester, find.text('Coordonnées'));
        expect(find.text('Étape 1 sur 7'), findsOneWidget);
        // Le compte donne déjà le nom et l'adresse.
        expect(find.text('Awa OUÉDRAOGO'), findsOneWidget);
        expect(find.text(_email), findsOneWidget);
        await tester.enterText(
          find.widgetWithText(TextFormField, 'Métier ou poste recherché'),
          'Comptable',
        );
        await tap(tester, find.text('Suivant'));
        expect(find.text('Étape 2 sur 7'), findsOneWidget);
        await tap(tester, find.text('Suivant'));

        await tap(tester, find.text('Ajouter une expérience'));
        await tester.enterText(
          find.widgetWithText(TextFormField, 'Poste occupé'),
          'Caissière',
        );
        await tap(tester, find.text('J’occupe encore ce poste'));
        await tap(tester, find.text('Valider'));
        expect(find.text('Caissière'), findsOneWidget);
        // Une fiche laissée vide ne reste pas dans la liste.
        await tap(tester, find.text('Ajouter une expérience'));
        await tap(tester, find.text('Valider'));
        expect(find.text('Sans titre'), findsNothing);
        await tap(tester, find.text('Suivant'));
        await tap(tester, find.text('Suivant'));
        await tap(tester, find.text('Suivant'));

        await tap(tester, find.text('Mooré'));
        await tap(tester, find.text('courant'));
        await tap(tester, find.text('langue maternelle').last);

        final cv = stored();
        expect(cv.headline.fr, 'Comptable');
        expect(cv.experiences.single.title.fr, 'Caissière');
        expect(cv.experiences.single.ongoing, isTrue);
        expect(cv.languages.single.level, SpokenLevel.native);
        expect(
          api.requests.length,
          requests,
          reason: 'rien ne part au serveur',
        );

        await tester.binding.handlePopRoute();
        await tester.pumpAndSettle();
        expect(find.text('1 élément'), findsNWidgets(2));
      },
    );

    testWidgets('en anglais, le texte français reste sous les yeux', (
      tester,
    ) async {
      device.stored[_path] = utf8.encode(jsonEncode(sampleCv()));
      await openCv(tester);
      await tap(tester, find.text('Modifier mon CV'));
      await tap(tester, find.text('English'));
      await tap(tester, find.text('Profil').last);
      expect(find.textContaining('En français : Comptable'), findsOneWidget);
      await tester.enterText(find.byType(TextFormField), 'New profile');
      await tester.pumpAndSettle();
      expect(stored().summary.en, 'New profile');
      expect(stored().summary.fr, startsWith('Comptable'));
    });

    testWidgets('modèle Simple en français : gratuit, enregistré ou partagé', (
      tester,
    ) async {
      device.stored[_path] = utf8.encode(jsonEncode(sampleCv()));
      await openCv(tester);
      await tap(tester, find.text('Modifier mon CV'));
      await tester.ensureVisible(find.text('Voir mon CV'));
      await tester.tap(find.text('Voir mon CV'));
      await tester.pump();
      await waitForPdf(tester);
      device.saveRefused = true;
      await tester.tap(find.text('Enregistrer le PDF'));
      await tester.pump();
      expect(find.text('CV enregistré.'), findsNothing);
      device.saveRefused = false;
      await tester.tap(find.text('Enregistrer le PDF'));
      await tester.pump();
      expect(find.text('CV enregistré.'), findsWidgets);
      expect(device.saved.single.name, 'CV Awa OUÉDRAOGO.pdf');
      await tester.tap(find.byTooltip('Partager'));
      await tester.pump();
      expect(device.shared, ['CV Awa OUÉDRAOGO.pdf']);
    });

    testWidgets(
      'sans Premium, les autres modèles et l’anglais sont en aperçu',
      (tester) async {
        device.stored[_path] = utf8.encode(jsonEncode(sampleCv()));
        await openCv(tester);
        await tap(tester, find.text('Modifier mon CV'));
        await tester.ensureVisible(find.text('Voir mon CV'));
        await tester.tap(find.text('Voir mon CV'));
        await tester.pump();
        await waitForPdf(tester);
        await choose(tester, 'Moderne');
        expect(find.text('Enregistrer le PDF'), findsNothing);
        expect(find.byTooltip('Partager'), findsNothing);
        expect(find.text('Voir Premium'), findsOneWidget);
        await choose(tester, 'Simple');
        expect(find.text('Enregistrer le PDF'), findsOneWidget);
        await choose(tester, 'English');
        expect(find.textContaining('2 textes ne sont pas'), findsOneWidget);
        expect(find.text('Voir Premium'), findsOneWidget);

        // L'abonnement pris entre-temps ouvre l'enregistrement au retour.
        api.premiumUntil = '2099-02-15T12:00:00Z';
        await tester.tap(find.text('Voir Premium'));
        for (var i = 0; i < 10; i++) {
          await tester.pump(const Duration(milliseconds: 100));
        }
        expect(find.textContaining('Premium jusqu’au'), findsOneWidget);
        await tester.binding.handlePopRoute();
        await tester.pump(const Duration(seconds: 1));
        await waitForPdf(tester);
        await tester.tap(find.text('Enregistrer le PDF'));
        await tester.pump();
        expect(device.saved.single.name, 'CV Awa OUÉDRAOGO (English).pdf');
      },
    );

    testWidgets('supprimer le CV l’efface du téléphone', (tester) async {
      device.stored[_path] = utf8.encode(jsonEncode(sampleCv()));
      await openCv(tester);
      await tap(tester, find.text('Modifier mon CV'));
      await tap(tester, find.byTooltip('Supprimer'));
      await tap(tester, find.widgetWithText(TextButton, 'Supprimer'));
      expect(device.stored, isEmpty);
      expect(find.text('Créer mon CV'), findsOneWidget);
    });

    testWidgets('petit écran et grands caractères : rien ne déborde', (
      tester,
    ) async {
      tester.view.physicalSize = const Size(320, 568);
      tester.view.devicePixelRatio = 1;
      tester.platformDispatcher.textScaleFactorTestValue = 1.6;
      addTearDown(tester.view.reset);
      addTearDown(tester.platformDispatcher.clearTextScaleFactorTestValue);
      device.stored[_path] = utf8.encode(
        jsonEncode(sampleCv()..template = CvTemplate.modern),
      );
      await openCv(tester);
      await tester.scrollUntilVisible(find.text('Modifier mon CV'), 100);
      await tap(tester, find.text('Modifier mon CV'));
      await tester.scrollUntilVisible(find.text('Coordonnées'), 100);
      await tap(tester, find.text('Coordonnées'));
      for (var i = 0; i < 6; i++) {
        await tap(tester, find.text('Suivant'));
      }
      await tester.tap(find.text('Voir mon CV'));
      await tester.pump();
      await waitForPdf(tester);
    });

    test('des frappes rapprochées gardent la dernière', () async {
      final files = PersonalFiles(device);
      await files.open(_email);
      final cv = files.startCv(name: 'A');
      final first = files.saveCv();
      cv.name = 'Awa';
      await Future.wait([first, files.saveCv()]);
      expect(stored().name, 'Awa');
      final reopened = PersonalFiles(device);
      await reopened.open('autre@exemple.test');
      expect(reopened.cv, isNull);
      await reopened.open(_email);
      expect(reopened.cv?.name, 'Awa');
    });
  });
}
