import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:image/image.dart' as img;
import 'package:jobkibar/data/account_controller.dart';
import 'package:jobkibar/data/personal_files.dart';
import 'package:jobkibar/data/proof_image.dart';
import 'package:jobkibar/l10n/app_localizations.dart';
import 'package:jobkibar/ui/premium_page.dart';
import 'package:jobkibar/ui/purchase_pages.dart';
import 'package:material_ui/material_ui.dart';

import 'fake_api.dart';

void main() {
  late FakeApi api;
  late MemoryDeviceFiles device;
  late int explored;
  late List<String> copied;

  setUp(() {
    api = FakeApi()..depositOptions = ['BF/ORANGE_MONEY', 'BF/WAVE'];
    device = MemoryDeviceFiles()
      ..proof = img.encodePng(img.Image(width: 40, height: 80, numChannels: 4));
    explored = 0;
    copied = [];
  });

  Future<void> open(WidgetTester tester, {String phone = ''}) async {
    tester.view.physicalSize = const Size(390, 844);
    tester.view.devicePixelRatio = 1;
    addTearDown(tester.view.reset);
    tester.binding.defaultBinaryMessenger.setMockMethodCallHandler(
      SystemChannels.platform,
      (call) async {
        if (call.method == 'Clipboard.setData') {
          copied.add((call.arguments as Map)['text'] as String);
        }
        return null;
      },
    );
    final account = AccountController(api.client, MemorySessionStore());
    await account.register(
      'awa@exemple.test',
      'motdepas',
      termsVersion: 'essai',
      phone: phone,
    );
    final flow = PurchaseFlow(
      account: account,
      files: PersonalFiles(device),
      onExplore: () => explored++,
    );
    await tester.pumpWidget(
      MaterialApp(
        locale: const Locale('fr'),
        supportedLocales: AppLocalizations.supportedLocales,
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        onGenerateRoute: (_) => MaterialPageRoute<void>(
          settings: const RouteSettings(name: premiumRoute),
          builder: (_) => PremiumPage(
            account: account,
            api: api.client,
            openLink: (_) async => true,
            purchase: flow,
            purchaseUrl: api.client.premiumPage,
          ),
        ),
      ),
    );
    await tester.pumpAndSettle();
  }

  /// L'état et les boutons de la page Premium sont sous la liste des avantages.
  Future<void> scrollDown(WidgetTester tester) async {
    await tester.drag(find.byType(ListView), const Offset(0, -400));
    await tester.pumpAndSettle();
  }

  Future<void> tap(WidgetTester tester, String label) async {
    final target = find.text(label);
    if (target.evaluate().isEmpty) {
      await tester.scrollUntilVisible(
        target,
        150,
        scrollable: find.byType(Scrollable).first,
      );
    }
    await tester.ensureVisible(target);
    await tester.pumpAndSettle();
    await tester.tap(target);
    await tester.pumpAndSettle();
  }

  Future<void> pickProof(WidgetTester tester) async {
    await tester.ensureVisible(find.text('Choisir une image'));
    await tester.pumpAndSettle();
    await tester.runAsync(() async {
      await tester.tap(find.text('Choisir une image'));
      await Future<void>.delayed(const Duration(milliseconds: 800));
    });
    await tester.pumpAndSettle();
  }

  testWidgets('de l’opérateur à l’activation, sans quitter l’application', (
    tester,
  ) async {
    await open(tester, phone: '+22670123456');
    expect(find.text('Acheter Premium sur le site'), findsNothing);
    await tap(tester, 'S’abonner maintenant');
    expect(find.text('Wave'), findsWidgets);
    await tap(tester, 'Continuer');
    await tap(tester, 'Premium (3 mois)');
    await tap(tester, 'Continuer');

    expect(find.text('Paiement Orange Money'), findsOneWidget);
    expect(find.text('*144*2*1*70000000*1200#'), findsOneWidget);
    expect(find.textContaining('« JobKibar »'), findsOneWidget);
    await tap(tester, 'Copier le code');
    expect(copied, ['*144*2*1*70000000*1200#']);

    await tap(tester, 'J’ai payé, envoyer la preuve');
    await tap(tester, 'Envoyer pour validation');
    expect(
      find.text('Ajoutez la capture d’écran du paiement.'),
      findsOneWidget,
    );
    expect(find.textContaining('6 à 40 lettres'), findsOneWidget);
    expect(api.declarations, isEmpty);

    await tester.enterText(find.byType(TextFormField).last, ' 9487 563210 ');
    await pickProof(tester);
    expect(find.byType(Image), findsOneWidget);
    await tap(tester, 'Envoyer pour validation');
    expect(api.declarations.single, contains('+22670123456'));
    expect(api.declarations.single, contains('9487563210'));
    expect(api.declarations.single, contains('capture.jpg'));

    expect(find.text('En attente de validation'), findsNWidgets(2));
    await tap(tester, 'Suivre ma demande');
    expect(find.textContaining('toujours en attente'), findsOneWidget);

    // L'administrateur valide : la page le voit sans que la personne y touche.
    api.decide('VALIDE');
    await tester.pump(const Duration(seconds: 21));
    await tester.pumpAndSettle();
    expect(find.text('Félicitations !'), findsOneWidget);
    expect(find.text('30 déc. 2026'), findsOneWidget);
    await tap(tester, 'Explorer les offres');
    expect(explored, 1);

    // Le retour mène à Premium, pas au formulaire déjà envoyé.
    await tester.tap(find.byType(BackButton));
    await tester.pumpAndSettle();
    await scrollDown(tester);
    expect(find.textContaining('Premium jusqu’au'), findsOneWidget);
    expect(find.text('Prolonger mon abonnement'), findsOneWidget);
  });

  testWidgets('Wave n’a pas de code : la personne reçoit le numéro', (
    tester,
  ) async {
    await open(tester);
    await tap(tester, 'S’abonner maintenant');
    await tester.tap(find.text('Wave').last);
    await tester.pumpAndSettle();
    await tap(tester, 'Continuer');
    await tap(tester, 'Continuer');
    expect(find.text('70 00 00 00'), findsOneWidget);
    expect(find.textContaining('#'), findsNothing);
    await tap(tester, 'Copier le numéro');
    expect(copied, ['70000000']);

    // Revenir en arrière ne crée pas une seconde demande.
    await tester.tap(find.byType(BackButton));
    await tester.pumpAndSettle();
    await tap(tester, 'Continuer');
    expect(api.purchases, hasLength(1));
  });

  testWidgets('demande rejetée : la personne lit le motif et la corrige', (
    tester,
  ) async {
    await open(tester);
    await tap(tester, 'S’abonner maintenant');
    await tap(tester, 'Continuer');
    await tap(tester, 'Continuer');
    api.decide('REFUSE', reason: 'Paiement non reçu.');
    for (var step = 0; step < 3; step++) {
      await tester.tap(find.byType(BackButton));
      await tester.pumpAndSettle();
    }
    await tap(tester, 'Corriger ma demande rejetée');
    expect(find.text('Paiement non reçu.'), findsOneWidget);
    await tap(tester, 'Corriger ma demande');
    expect(find.text('9487563210'), findsOneWidget);
    await tester.enterText(find.byType(TextFormField).first, '70 12 34 56');
    await pickProof(tester);
    api.declarationStatus = 409;
    await tap(tester, 'Envoyer pour validation');
    expect(find.textContaining('déjà été envoyé'), findsOneWidget);
    api.declarationStatus = null;
    await tap(tester, 'Envoyer pour validation');
    await tester.tap(find.byType(BackButton));
    await tester.pumpAndSettle();
    await scrollDown(tester);
    expect(find.text('Suivre ma demande'), findsOneWidget);
    // Déjà payée : rien n'invite à payer une seconde fois.
    expect(find.text('S’abonner maintenant'), findsNothing);
    expect(find.text('Faire une nouvelle demande'), findsNothing);
  });

  testWidgets('plusieurs pays : celui du téléphone est choisi d’abord', (
    tester,
  ) async {
    api.depositOptions = ['BF/ORANGE_MONEY', 'ML/WAVE'];
    await open(tester, phone: '+22370123456');
    await tap(tester, 'S’abonner maintenant');
    expect(find.text('Pays : Mali'), findsOneWidget);
    expect(find.text('Orange Money'), findsNothing);
    await tap(tester, 'Pays : Mali');
    await tap(tester, 'Burkina Faso');
    expect(find.text('Orange Money'), findsOneWidget);
  });

  testWidgets('aucun opérateur réglé : l’achat reste sur le site', (
    tester,
  ) async {
    api.depositOptions = [];
    await open(tester);
    expect(find.text('S’abonner maintenant'), findsNothing);
    await tester.scrollUntilVisible(
      find.text('Acheter Premium sur le site'),
      150,
      scrollable: find.byType(Scrollable).first,
    );
  });

  testWidgets('petit écran et grands caractères : rien ne déborde', (
    tester,
  ) async {
    await open(tester);
    tester.view.physicalSize = const Size(320, 568);
    tester.platformDispatcher.textScaleFactorTestValue = 1.6;
    addTearDown(tester.platformDispatcher.clearTextScaleFactorTestValue);
    await tester.pumpAndSettle();
    await tap(tester, 'Comparer les formules');
    expect(find.textContaining('Seule la durée change'), findsOneWidget);
    await tester.binding.handlePopRoute();
    await tester.pumpAndSettle();
    await tester.drag(find.byType(Scrollable).first, const Offset(0, 400));
    await tester.pumpAndSettle();
    await tap(tester, 'S’abonner maintenant');
    await tap(tester, 'Continuer');
    await tap(tester, 'Continuer');
    await tap(tester, 'J’ai payé, envoyer la preuve');
    expect(find.text('Paiement effectué ?'), findsOneWidget);
  });

  test(
    'la capture part en JPEG, réduite ; un autre fichier est refusé',
    () async {
      final heavy = img.encodePng(img.Image(width: 900, height: 2400));
      final proof = (await prepareProof(heavy))!;
      expect(proof.take(3), [0xFF, 0xD8, 0xFF]);
      expect(proof.length, lessThanOrEqualTo(maxProofSize));
      expect(img.decodeJpg(proof)!.height, 1600);
      expect(await prepareProof(Uint8List.fromList([1, 2, 3, 4])), isNull);
    },
  );
}
