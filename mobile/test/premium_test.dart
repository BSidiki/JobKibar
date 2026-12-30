import 'package:flutter_test/flutter_test.dart';
import 'package:jobkibar/data/account_controller.dart';
import 'package:jobkibar/l10n/app_localizations.dart';
import 'package:jobkibar/ui/premium_page.dart';
import 'package:material_ui/material_ui.dart';

import 'fake_api.dart';
import 'screen.dart';

void main() {
  late FakeApi api;
  late List<Uri> opened;

  setUp(() {
    api = FakeApi();
    opened = [];
  });

  Future<void> openPremium(
    WidgetTester tester, {
    String language = 'fr',
    bool link = false,
  }) async {
    final account = AccountController(api.client, MemorySessionStore());
    await account.register(
      'awa@exemple.test',
      'motdepas',
      termsVersion: 'essai',
    );
    await tester.pumpWidget(
      MaterialApp(
        locale: Locale(language),
        supportedLocales: AppLocalizations.supportedLocales,
        localizationsDelegates: AppLocalizations.localizationsDelegates,
        home: PremiumPage(
          account: account,
          api: api.client,
          purchaseUrl: link ? api.client.premiumPage : null,
          openLink: (uri) async {
            opened.add(uri);
            return true;
          },
        ),
      ),
    );
    await tester.pumpAndSettle();
  }

  testWidgets('sans abonnement, dit où acheter, sans prix ni bouton', (
    tester,
  ) async {
    await openPremium(tester);
    expect(find.textContaining('pas d’abonnement'), findsOneWidget);
    expect(find.textContaining('site web de JobKibar'), findsOneWidget);
    // Exigence de Google Play : rien ne mène vers un autre moyen de paiement.
    expect(find.textContaining('FCFA'), findsNothing);
    expect(find.textContaining('http'), findsNothing);
    expect(
      find.descendant(
        of: find.byType(ListView),
        matching: find.bySubtype<ButtonStyleButton>(),
      ),
      findsNothing,
    );
  });

  testWidgets(
    'hors de Google Play, ouvre la page d’achat puis relit l’abonnement',
    (tester) async {
      usePhone(tester);
      await openPremium(tester, link: true);
      await tester.tap(find.text('Acheter Premium sur le site'));
      await tester.pumpAndSettle();
      expect(opened, [Uri.parse('https://api.exemple.test/premium/')]);
      expect(find.textContaining('FCFA'), findsNothing);

      api.premiumUntil = '2099-02-15T12:00:00Z';
      for (final state in [
        AppLifecycleState.inactive,
        AppLifecycleState.hidden,
        AppLifecycleState.paused,
        AppLifecycleState.hidden,
        AppLifecycleState.inactive,
        AppLifecycleState.resumed,
      ]) {
        tester.binding.handleAppLifecycleStateChanged(state);
      }
      await tester.pumpAndSettle();
      expect(find.textContaining('Premium jusqu’au'), findsOneWidget);
      expect(find.text('Prolonger Premium sur le site'), findsOneWidget);
    },
  );

  testWidgets('pas encore en vente : rien n’annonce le site', (tester) async {
    api.premiumOnSale = false;
    await openPremium(tester, link: true);
    expect(find.textContaining('site web'), findsNothing);
    expect(find.byType(FilledButton), findsNothing);
  });

  testWidgets('abonné, affiche la date de fin', (tester) async {
    api.premiumUntil = '2099-02-15T12:00:00Z';
    await openPremium(tester, language: 'en');
    expect(find.text('You are Premium until Feb 15, 2099.'), findsOneWidget);
    expect(find.textContaining('website'), findsNothing);
  });

  testWidgets('hors ligne, propose de réessayer', (tester) async {
    api.gate = (uri) async {
      if (uri.path.endsWith('/premium')) api.forcedStatus = 0;
    };
    await openPremium(tester);
    api.gate = null;
    api.forcedStatus = null;
    await tester.tap(find.text('Réessayer'));
    await tester.pumpAndSettle();
    expect(find.textContaining('pas d’abonnement'), findsOneWidget);
  });

  testWidgets('petit écran et grands caractères : rien ne déborde', (
    tester,
  ) async {
    tester.view.physicalSize = const Size(320, 568);
    tester.view.devicePixelRatio = 1;
    tester.platformDispatcher.textScaleFactorTestValue = 2;
    addTearDown(tester.view.reset);
    addTearDown(tester.platformDispatcher.clearTextScaleFactorTestValue);
    await openPremium(tester);
    await tester.scrollUntilVisible(
      find.textContaining('pas d’abonnement'),
      100,
      scrollable: find.byType(Scrollable).first,
    );
  });
}
