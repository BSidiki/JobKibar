import 'dart:convert';

import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:jobkibar/app.dart';
import 'package:jobkibar/cv/letter_pdf.dart';
import 'package:jobkibar/data/account_controller.dart';
import 'package:jobkibar/data/cv.dart';
import 'package:jobkibar/data/letter.dart';
import 'package:jobkibar/data/personal_files.dart';
import 'package:material_ui/material_ui.dart';

import 'cv_sample.dart';
import 'fake_api.dart';
import 'screen.dart';

const _owner = 'awa@exemple.test';

void main() {
  group('ce qui quitte le téléphone', () {
    setUpAll(initializeDateFormatting);

    test('ni identité, ni coordonnées, ni références', () {
      final cv = sampleCv()
        ..personal = CvText('Célibataire, deux enfants')
        ..references = CvText('M. Traoré, +226 71 11 11 11')
        ..summary = CvText(
          'Awa Ouédraogo, joignable au 70 00 00 00 ou awa@exemple.test. Rigoureuse.',
        );
      final sent = cvForLetter(cv, CvLanguage.fr);
      expect(sent, contains('Comptable'));
      expect(sent, contains('Rigoureuse.'));
      for (final secret in [
        'Awa',
        'ouédraogo',
        '@',
        '70 00',
        'Patte',
        'Célibataire',
        'Traoré',
      ]) {
        expect(sent.toLowerCase(), isNot(contains(secret.toLowerCase())));
      }
    });

    test('les dates et les montants restent, les numéros disparaissent', () {
      const kept =
          '2019 - 2022, 01/02/2020, 12 000 000 FCFA, 40 agents, Sage 100';
      expect(withoutIdentity(kept, ''), kept);
      for (final phone in [
        '+226 70 00 00 00',
        '0022670000000',
        '70000000',
        '70-00-00-00',
        '+22670000000',
      ]) {
        expect(withoutIdentity('Tél. $phone.', ''), 'Tél. ….');
      }
      expect(withoutIdentity('Voir https://exemple.test/awa', ''), 'Voir …');
      expect(withoutIdentity('Malika et ali', 'Ali Ba'), 'Malika et …');
    });

    test('un CV très long est coupé à la limite du serveur', () {
      final cv = Cv()
        ..experiences = [
          for (var i = 0; i < 20; i++)
            entry(title: CvText('Poste $i'), details: CvText('mot ' * 250)),
        ];
      expect(cvForLetter(cv, CvLanguage.fr), hasLength(LetterLimits.cv));
    });
  });

  test('le PDF accepte une très longue lettre et un nom absent', () async {
    final letter = Letter.fromJson({
      'subject': 'Candidature 🙂',
      'body': 'Madame,\n\n${'Une phrase assez longue. ' * 240}\n\nCordialement',
      'missing': const <String>[],
      'language': 'fr',
    });
    TestWidgetsFlutterBinding.ensureInitialized();
    for (final cv in [sampleCv(), Cv()]) {
      final pdf = await layOutLetter(
        letter,
        cv,
        testFonts(),
        organization: 'ONG Exemple',
        date: DateTime(2026, 12, 30),
      );
      expect(ascii.decode(pdf.sublist(0, 4)), '%PDF');
    }
  });

  group('dans l’application', () {
    late FakeApi api;
    late MemorySessionStore store;
    late MemoryDeviceFiles device;

    setUp(() async {
      api = FakeApi()
        ..lettersOffered = true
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

    Future<void> pumpApp(WidgetTester tester, {String language = 'fr'}) async {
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
    }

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

    Future<void> openLetter(
      WidgetTester tester, {
      String language = 'fr',
    }) async {
      await pumpApp(tester, language: language);
      await tap(tester, find.text('Avis numéro 1'));
      await tap(
        tester,
        find.text(
          language == 'fr'
              ? 'Préparer ma lettre de motivation'
              : 'Prepare my cover letter',
        ),
      );
    }

    Letter? kept() {
      final content = device.stored['$_owner/lettre-1.json'];
      return content == null
          ? null
          : Letter.fromJson(
              jsonDecode(utf8.decode(content)) as Map<String, Object?>,
            );
    }

    testWidgets('accord, rédaction, correction gardée, texte copié', (
      tester,
    ) async {
      await openLetter(tester);
      expect(find.textContaining('un prestataire d’essai.'), findsOneWidget);
      expect(find.text('Rédiger ma lettre'), findsNothing);
      await tap(tester, find.text('J’accepte'));
      expect(api.letterConsent, isTrue);
      expect(find.text('Il vous reste 3 lettres ce mois-ci.'), findsOneWidget);

      await tap(tester, find.text('Moderne'));
      await tester.enterText(
        find.byType(TextField),
        'Disponible, appelez Awa au 70 00 00 00',
      );
      await tap(tester, find.text('Rédiger ma lettre'));
      expect(api.letterOrders.single, {
        'noticeId': '1',
        'language': 'FR',
        'style': 'MODERNE',
        'cv': isA<String>().having(
          (cv) => cv.contains('OUÉDRAOGO'),
          'nom',
          isFalse,
        ),
        'note': 'Disponible, appelez … au …',
      });
      expect(find.text('• Permis de conduire'), findsOneWidget);

      await tester.enterText(
        find.byType(TextField).last,
        'Madame,\n\nMon texte corrigé.',
      );
      await tester.pump(const Duration(seconds: 1));
      expect(kept()!.body, 'Madame,\n\nMon texte corrigé.');

      String? copied;
      tester.binding.defaultBinaryMessenger.setMockMethodCallHandler(
        SystemChannels.platform,
        (call) async {
          if (call.method == 'Clipboard.setData') {
            copied = (call.arguments as Map)['text'] as String;
          }
          return null;
        },
      );
      await tap(tester, find.text('Copier le texte'));
      expect(copied, 'Madame,\n\nMon texte corrigé.\n\nAwa OUÉDRAOGO');

      // Quitter aussitôt après une frappe ne perd rien.
      await tester.enterText(find.byType(TextField).last, 'Dernier mot');
      await tester.tap(find.byType(BackButton));
      await tester.pumpAndSettle();
      expect(kept()!.body, 'Dernier mot');
      expect(find.text('Il vous reste 2 lettres ce mois-ci.'), findsOneWidget);
    });

    testWidgets('une nouvelle lettre demande confirmation', (tester) async {
      api.letterConsent = true;
      await openLetter(tester);
      await tap(tester, find.text('Rédiger ma lettre'));
      await tester.tap(find.byType(BackButton));
      await tester.pumpAndSettle();
      await tap(tester, find.text('Rédiger une nouvelle lettre'));
      await tester.tap(find.text('Annuler'));
      await tester.pumpAndSettle();
      expect(api.letterOrders, hasLength(1));
      await tap(tester, find.text('Rédiger une nouvelle lettre'));
      await tester.tap(find.text('Rédiger une nouvelle lettre').last);
      await tester.pumpAndSettle();
      expect(kept()!.body, contains('Texte reçu 2.'));

      await tester.tap(find.byTooltip('Supprimer cette lettre'));
      await tester.pumpAndSettle();
      await tester.tap(find.text('Supprimer cette lettre'));
      await tester.pumpAndSettle();
      expect(kept(), isNull);
      expect(find.text('Ma lettre pour cette offre'), findsNothing);
    });

    testWidgets('sans abonnement, la lettre déjà reçue reste lisible', (
      tester,
    ) async {
      api.premiumUntil = null;
      device.stored['$_owner/lettre-1.json'] = utf8.encode(
        jsonEncode({
          'subject': 'Objet gardé',
          'body': 'Texte gardé',
          'missing': const <String>[],
          'language': 'fr',
        }),
      );
      await openLetter(tester);
      expect(find.text('Une lettre pour cette offre'), findsOneWidget);
      expect(find.textContaining('FCFA'), findsNothing);
      expect(find.text('J’accepte'), findsNothing);
      await tap(tester, find.text('Ma lettre pour cette offre'));
      expect(find.text('Texte gardé'), findsOneWidget);
      await tester.tap(find.byType(BackButton));
      await tester.pumpAndSettle();

      await tap(tester, find.text('Voir Premium'));
      expect(
        find.text('Lettres de motivation préparées pour chaque offre'),
        findsOneWidget,
      );
      api.premiumUntil = '2099-02-15T12:00:00Z';
      await tester.tap(find.byType(BackButton).last);
      await tester.pumpAndSettle();
      expect(find.text('J’accepte'), findsOneWidget);
    });

    testWidgets('chaque refus est expliqué', (tester) async {
      api.letterConsent = true;
      await openLetter(tester);
      for (final (status, text) in [
        (409, 'Le prestataire a refusé'),
        (503, 'momentanément fermée'),
      ]) {
        api.letterStatus = status;
        await tap(tester, find.text('Rédiger ma lettre'));
        expect(find.textContaining(text), findsOneWidget);
      }
      // Accord retiré depuis un autre téléphone.
      api
        ..letterStatus = 409
        ..letterConsent = false;
      await tap(tester, find.text('Rédiger ma lettre'));
      expect(find.text('J’accepte'), findsOneWidget);
      // Dernière lettre du mois utilisée ailleurs.
      await tap(tester, find.text('J’accepte'));
      api
        ..letterStatus = 429
        ..lettersUsed = 3;
      await tap(tester, find.text('Rédiger ma lettre'));
      expect(find.textContaining('utilisé toutes vos lettres'), findsOneWidget);
      expect(
        tester
            .widget<FilledButton>(
              find.widgetWithText(FilledButton, 'Rédiger ma lettre'),
            )
            .enabled,
        isFalse,
      );
      await tap(tester, find.text('Retirer mon accord'));
      expect(api.letterConsent, isFalse);
    });

    testWidgets('le CV est demandé d’abord', (tester) async {
      device.stored.clear();
      api.letterConsent = true;
      await openLetter(tester);
      expect(find.textContaining('s’appuie sur votre CV'), findsOneWidget);
      await tap(tester, find.text('Créer mon CV'));
      expect(find.text('Coordonnées'), findsOneWidget);
    });

    testWidgets('rien n’est proposé si le serveur ne rédige pas', (
      tester,
    ) async {
      api.lettersOffered = false;
      await pumpApp(tester);
      await tap(tester, find.text('Avis numéro 1'));
      await tester.scrollUntilVisible(
        find.text('Suivre ma candidature'),
        120,
        scrollable: find.byType(Scrollable).hitTestable().first,
      );
      expect(find.text('Préparer ma lettre de motivation'), findsNothing);
    });

    testWidgets('en anglais, petit écran et grands caractères', (tester) async {
      tester.view
        ..physicalSize = const Size(320, 640)
        ..devicePixelRatio = 1;
      tester.platformDispatcher.textScaleFactorTestValue = 1.6;
      addTearDown(tester.view.reset);
      addTearDown(tester.platformDispatcher.clearTextScaleFactorTestValue);
      await openLetter(tester, language: 'en');
      expect(find.textContaining('a test provider.'), findsOneWidget);
      await tap(tester, find.text('I agree'));
      await tap(tester, find.text('Short'));
      await tap(tester, find.text('See what is sent from my CV'));
      await tester.tap(find.text('See what is sent from my CV'));
      await tester.pumpAndSettle();
      await tap(tester, find.text('Write my letter'));
      await tester.scrollUntilVisible(
        find.text('See the PDF'),
        120,
        scrollable: find.byType(Scrollable).hitTestable().first,
      );
      expect(tester.takeException(), isNull);
    });
  });

  test('les lettres s’écrivent dans l’ordre', () async {
    final device = MemoryDeviceFiles();
    final files = PersonalFiles(device);
    await files.open(_owner);
    final letter = Letter.fromJson({
      'subject': 'a',
      'body': 'b',
      'missing': const <String>[],
      'language': 'en',
    });
    final first = files.saveLetter('1', letter);
    final second = files.saveLetter('1', null);
    await (first, second).wait;
    expect(await files.letter('1'), isNull);
  });
}
